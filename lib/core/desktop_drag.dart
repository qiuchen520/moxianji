import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

import 'desktop_layout.dart';
import 'desktop_metrics.dart';

enum DragMode { move, resize }

class DragHit {
  const DragHit({
    required this.item,
    required this.page,
    required this.rect,
    this.mode = DragMode.move,
  });

  final HomeItem item;
  final int page;
  final Rect rect;
  final DragMode mode;
}

class DragSession {
  DragSession({
    required this.item,
    required this.itemId,
    required this.kind,
    required this.moduleId,
    required this.sourcePage,
    required this.fromDock,
    required this.spanX,
    required this.spanY,
    required this.grabOffset,
  });

  final HomeItem? item; // dock 拖出来的为 null
  final String? itemId; // null 表示从 dock 拖出来的
  final String kind; // app / widget
  final String moduleId;
  final int sourcePage;
  final bool fromDock;
  final int spanX;
  final int spanY;
  final Offset grabOffset; // 手指相对原图左上角

  Size footprint(DesktopMetrics metrics) => Size(
        spanX * metrics.cell + (spanX - 1) * metrics.gap,
        spanY * metrics.cell + (spanY - 1) * metrics.gap,
      );
}

/// 指针拖拽控制器：状态放在桌面根节点，不依赖页面存活，翻页时拖拽不断。
class DesktopDragController extends ChangeNotifier {
  static const Duration longPressDelay = Duration(milliseconds: 380);
  static const double touchSlop = 10;
  static const double edgeWidth = 56;
  static const Duration edgeDwell = Duration(milliseconds: 300);

  final ValueNotifier<Offset> pointer = ValueNotifier<Offset>(Offset.zero);

  DragSession? session;
  bool editing = false;
  bool overDock = false;
  bool overTrash = false;

  // 拉伸预览
  String? resizeItemId;
  int resizeSpanX = 1;
  int resizeSpanY = 1;
  Rect? _resizeRect;
  Offset? _resizeDown;
  int _resizeCol = 0;
  int _resizeRow = 0;

  // 桌面每帧同步进来的几何
  Size screenSize = Size.zero;
  Offset gridOrigin = Offset.zero;
  double cell = 0;
  double gap = 0;
  double gridHeight = 0;
  Rect? pageAreaRect;
  Rect? dockRect;
  Rect? trashRect;
  int currentPage = 0;
  int pageCount = 1;
  int columns = 4;
  int rows = 6;

  // 桌面注入的回调
  DragHit? Function(Offset local)? hitTest;
  void Function()? onEnterEdit;
  void Function()? onExitEdit;
  void Function(int page)? requestPage;
  void Function(DragSession session, int col, int row)? onDropGrid;
  void Function(DragSession session)? onDropDock;
  void Function(DragSession session)? onDropTrash;
  void Function(String itemId, int spanX, int spanY)? onResizeCommit;
  void Function(String moduleId, String? itemId, bool fromDock)? onItemMenu;

  Offset? _downAt;
  Timer? _pressTimer;
  Timer? _edgeTimer;
  int _edgeDir = 0;
  bool _pointerDown = false;
  bool _suppressExitOnUp = false;
  bool _dragMoved = false;

  bool get dragging => session != null;
  bool get resizing => resizeItemId != null;

  int _clampInt(int v, int min, int max) => v < min ? min : (v > max ? max : v);

  void pointerDown(Offset local) {
    if (session != null || resizing) return;
    _pointerDown = true;
    _downAt = local;
    final hit = hitTest?.call(local);
    if (hit != null && editing && hit.mode == DragMode.resize) {
      _beginResize(hit);
      return;
    }
    if (hit != null && editing) {
      _startFromHit(hit, local);
      return;
    }
    if (hit != null) {
      _pressTimer = Timer(longPressDelay, () {
        if (!_pointerDown || session != null) return;
        _startFromHit(hit, _downAt ?? local);
      });
      return;
    }
    if (!editing && (pageAreaRect?.contains(local) ?? false)) {
      _pressTimer = Timer(longPressDelay, () {
        if (!_pointerDown || session != null) return;
        editing = true;
        _suppressExitOnUp = true;
        onEnterEdit?.call();
        HapticFeedback.selectionClick();
      });
    }
  }

  void pointerMove(Offset local) {
    if (resizing) {
      _updateResize(local);
      return;
    }
    final down = _downAt;
    if (down != null && (local - down).distance > touchSlop) {
      _pressTimer?.cancel();
      _pressTimer = null;
    }
    if (session == null) return;
    final start = _downAt;
    if (start != null && (local - start).distance > touchSlop) {
      _dragMoved = true;
    }
    pointer.value = local;
    _updateHover(local);
    _updateEdge(local);
    notifyListeners();
  }

  void pointerUp(Offset local) {
    _pointerDown = false;
    _pressTimer?.cancel();
    _pressTimer = null;
    _edgeTimer?.cancel();
    _edgeTimer = null;
    _edgeDir = 0;

    if (resizing) {
      final id = resizeItemId!;
      final spanX = resizeSpanX;
      final spanY = resizeSpanY;
      _clearResize();
      onResizeCommit?.call(id, spanX, spanY);
      HapticFeedback.selectionClick();
      return;
    }

    final current = session;
    if (current == null) {
      if (_suppressExitOnUp) {
        _suppressExitOnUp = false;
        _downAt = null;
        return;
      }
      final down = _downAt;
      final isTap = down != null && (local - down).distance <= touchSlop;
      final hit = hitTest?.call(local);
      if (editing &&
          hit == null &&
          isTap &&
          (pageAreaRect?.contains(local) ?? false)) {
        editing = false;
        onExitEdit?.call();
      }
      _downAt = null;
      return;
    }
    _resolveDrop(local, current);
  }

  void pointerCancel() {
    _pointerDown = false;
    _suppressExitOnUp = false;
    _downAt = null;
    _pressTimer?.cancel();
    _pressTimer = null;
    _clearResize();
    clear();
  }

  void clear() {
    _pressTimer?.cancel();
    _pressTimer = null;
    _edgeTimer?.cancel();
    _edgeTimer = null;
    _edgeDir = 0;
    session = null;
    overDock = false;
    overTrash = false;
    _clearResize();
    notifyListeners();
  }

  void _clearResize() {
    resizeItemId = null;
    _resizeRect = null;
  }

  void _beginResize(DragHit hit) {
    _pressTimer?.cancel();
    _pressTimer = null;
    resizeItemId = hit.item.id;
    resizeSpanX = hit.item.spanX;
    resizeSpanY = hit.item.spanY;
    _resizeRect = hit.rect;
    _resizeDown = null;
    _resizeCol = hit.item.col;
    _resizeRow = hit.item.row;
    HapticFeedback.selectionClick();
    notifyListeners();
  }

  void _updateResize(Offset local) {
    final rect = _resizeRect;
    if (rect == null || cell <= 0) return;
    // 死区：刚按下没移动时不要跳动
    _resizeDown ??= local;
    if ((local - _resizeDown!).distance < 8) return;
    final step = cell + gap;
    final spanX = _clampInt(
      ((local.dx - rect.left) / step).round(),
      1,
      columns - _resizeCol,
    );
    final spanY = _clampInt(
      ((local.dy - rect.top) / step).round(),
      1,
      rows - _resizeRow,
    );
    if (spanX == resizeSpanX && spanY == resizeSpanY) return;
    resizeSpanX = spanX;
    resizeSpanY = spanY;
    notifyListeners();
  }

  void _startFromHit(DragHit hit, Offset local) {
    _pressTimer?.cancel();
    _pressTimer = null;
    if (session != null) return;
    if (!editing) {
      editing = true;
      onEnterEdit?.call();
    }
    HapticFeedback.mediumImpact();
    _dragMoved = false;
    session = DragSession(
      item: hit.item,
      itemId: hit.item.id,
      kind: hit.item.kind,
      moduleId: hit.item.moduleId,
      sourcePage: hit.page,
      fromDock: false,
      spanX: hit.item.spanX,
      spanY: hit.item.spanY,
      grabOffset: local - hit.rect.topLeft,
    );
    pointer.value = local;
    notifyListeners();
  }

  void beginDockDrag({
    required String moduleId,
    required Offset local,
    required Offset grabOffset,
  }) {
    if (session != null || resizing) return;
    if (!editing) {
      editing = true;
      onEnterEdit?.call();
    }
    HapticFeedback.mediumImpact();
    _dragMoved = false;
    session = DragSession(
      item: null,
      itemId: null,
      kind: 'app',
      moduleId: moduleId,
      sourcePage: -1,
      fromDock: true,
      spanX: 1,
      spanY: 1,
      grabOffset: grabOffset,
    );
    pointer.value = local;
    notifyListeners();
  }

  void externalMove(Offset local) {
    if (session == null) return;
    final start = _downAt;
    if (start != null && (local - start).distance > touchSlop) {
      _dragMoved = true;
    }
    pointer.value = local;
    _updateHover(local);
    _updateEdge(local);
    notifyListeners();
  }

  void externalUp(Offset local) {
    final current = session;
    if (current == null) return;
    _resolveDrop(local, current);
  }

  void _updateHover(Offset local) {
    overDock = dockRect?.contains(local) ?? false;
    overTrash = trashRect?.contains(local) ?? false;
  }

  void _updateEdge(Offset local) {
    if (cell <= 0 || screenSize.width <= 0) return;
    int dir = 0;
    if (local.dx < edgeWidth) {
      dir = -1;
    } else if (local.dx > screenSize.width - edgeWidth) {
      dir = 1;
    }
    if (dir == 0) {
      _edgeTimer?.cancel();
      _edgeTimer = null;
      _edgeDir = 0;
      return;
    }
    final target = currentPage + dir;
    if (target < 0 || target >= pageCount) {
      _edgeTimer?.cancel();
      _edgeTimer = null;
      _edgeDir = 0;
      return;
    }
    if (_edgeDir == dir && _edgeTimer != null) return;
    _edgeTimer?.cancel();
    _edgeDir = dir;
    _edgeTimer = Timer(edgeDwell, () {
      _edgeTimer = null;
      _edgeDir = 0;
      if (session == null) return;
      HapticFeedback.selectionClick();
      requestPage?.call(target);
    });
  }

  void _resolveDrop(Offset local, DragSession s) {
    // 长按后没拖动：当成长按菜单，而不是放下去
    if (!_dragMoved) {
      final menu = onItemMenu;
      clear();
      menu?.call(s.moduleId, s.itemId, s.fromDock);
      return;
    }
    final trash = trashRect;
    final dock = dockRect;
    if (trash != null && trash.contains(local)) {
      onDropTrash?.call(s);
    } else if (dock != null && dock.contains(local) && s.kind == 'app') {
      onDropDock?.call(s);
    } else if (_insideGrid(local)) {
      final col = _clampInt(
        ((local.dx - gridOrigin.dx) / (cell + gap)).floor(),
        0,
        columns - 1,
      );
      final row = _clampInt(
        ((local.dy - gridOrigin.dy) / (cell + gap)).floor(),
        0,
        rows - 1,
      );
      onDropGrid?.call(s, col, row);
    }
    clear();
  }

  bool _insideGrid(Offset local) =>
      local.dx >= gridOrigin.dx &&
      local.dy >= gridOrigin.dy &&
      local.dy <= gridOrigin.dy + gridHeight;

  void updateGeometry({
    required Size screen,
    required Offset origin,
    required double cellSize,
    required double gapSize,
    required double height,
    required Rect? pageRect,
    required Rect? dock,
    required Rect? trash,
    required int page,
    required int pages,
    required bool isEditing,
    required int columnCount,
    required int rowCount,
  }) {
    screenSize = screen;
    gridOrigin = origin;
    cell = cellSize;
    gap = gapSize;
    gridHeight = height;
    pageAreaRect = pageRect;
    dockRect = dock;
    trashRect = trash;
    currentPage = page;
    pageCount = pages;
    editing = isEditing;
    columns = columnCount;
    rows = rowCount;
  }
}
