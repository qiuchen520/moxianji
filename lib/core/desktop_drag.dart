import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

import 'desktop_layout.dart';
import 'desktop_metrics.dart';

class DragHit {
  const DragHit({required this.item, required this.page, required this.rect});

  final HomeItem item;
  final int page;
  final Rect rect;
}

class DragSession {
  DragSession({
    required this.itemId,
    required this.kind,
    required this.moduleId,
    required this.sourcePage,
    required this.fromDock,
    required this.footprint,
    required this.grabOffset,
  });

  final String? itemId; // null 表示从 dock 拖出来的
  final String kind; // app / widget
  final String moduleId;
  final int sourcePage;
  final bool fromDock;
  final Size footprint;
  final Offset grabOffset;
}

/// 自研的指针拖拽控制器：状态放在桌面根节点，不依赖页面存活，
/// 所以拖到边缘翻页时拖拽不会断。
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

  // 桌面注入的回调
  DragHit? Function(Offset local)? hitTest;
  void Function()? onEnterEdit;
  void Function()? onExitEdit;
  void Function(int page)? requestPage;
  void Function(DragSession session, int col, int row)? onDropGrid;
  void Function(DragSession session)? onDropDock;
  void Function(DragSession session)? onDropTrash;
  void Function()? onInvalidDrop;

  Offset? _downAt;
  Timer? _pressTimer;
  Timer? _edgeTimer;
  int _edgeDir = 0;
  bool _pointerDown = false;
  bool _suppressExitOnUp = false;

  bool get dragging => session != null;

  int _clampInt(int v, int min, int max) => v < min ? min : (v > max ? max : v);

  void pointerDown(Offset local) {
    if (session != null) return;
    _pointerDown = true;
    _downAt = local;
    final hit = hitTest?.call(local);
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
    final down = _downAt;
    if (down != null && (local - down).distance > touchSlop) {
      _pressTimer?.cancel();
      _pressTimer = null;
    }
    if (session == null) return;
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
    session = DragSession(
      itemId: hit.item.id,
      kind: hit.item.kind,
      moduleId: hit.item.moduleId,
      sourcePage: hit.page,
      fromDock: false,
      footprint: hit.rect.size,
      grabOffset: local - hit.rect.topLeft,
    );
    pointer.value = local;
    notifyListeners();
  }

  /// 从 dock 图标开始拖（dock 在 PageView 之外，不会因为翻页被回收）。
  void beginDockDrag({
    required String moduleId,
    required Offset local,
    required Size footprint,
    required Offset grabOffset,
  }) {
    if (session != null) return;
    if (!editing) {
      editing = true;
      onEnterEdit?.call();
    }
    HapticFeedback.mediumImpact();
    session = DragSession(
      itemId: null,
      kind: 'app',
      moduleId: moduleId,
      sourcePage: -1,
      fromDock: true,
      footprint: footprint,
      grabOffset: grabOffset,
    );
    pointer.value = local;
    notifyListeners();
  }

  void externalMove(Offset local) {
    if (session == null) return;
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
    final dock = dockRect;
    final trash = trashRect;
    overDock = dock?.contains(local) ?? false;
    overTrash = trash?.contains(local) ?? false;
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
        DesktopMetrics.columns - 1,
      );
      final row = _clampInt(
        ((local.dy - gridOrigin.dy) / (cell + gap)).floor(),
        0,
        DesktopMetrics.rows - 1,
      );
      onDropGrid?.call(s, col, row);
    } else {
      onInvalidDrop?.call();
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
  }
}
