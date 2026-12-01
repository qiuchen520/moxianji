/// 桌面布局：仿 Android Launcher 的 CellLayout —— 自适应列数、占位检测、
/// 拖动换位、长按编辑、小组件拉伸、竖横屏自动重排。
class HomeItem {
  HomeItem({
    required this.id,
    required this.kind,
    required this.moduleId,
    required this.col,
    required this.row,
    this.spanX = 1,
    this.spanY = 1,
  });

  final String id;
  final String kind; // app / widget
  final String moduleId; // 应用=插件 id；小组件=插件 id 或 clock / profile
  int col;
  int row;
  int spanX;
  int spanY;

  Map<String, dynamic> toJson() => {
        'id': id,
        'kind': kind,
        'moduleId': moduleId,
        'col': col,
        'row': row,
        'spanX': spanX,
        'spanY': spanY,
      };

  factory HomeItem.fromJson(Map<String, dynamic> json) => HomeItem(
        id: json['id'] as String,
        kind: json['kind'] as String? ?? 'app',
        moduleId: json['moduleId'] as String? ?? '',
        col: json['col'] as int? ?? 0,
        row: json['row'] as int? ?? 0,
        spanX: json['spanX'] as int? ?? 1,
        spanY: json['spanY'] as int? ?? 1,
      );

  HomeItem copy() => HomeItem(
        id: id,
        kind: kind,
        moduleId: moduleId,
        col: col,
        row: row,
        spanX: spanX,
        spanY: spanY,
      );
}

class HomePage {
  HomePage({List<HomeItem>? items}) : items = items ?? <HomeItem>[];

  final List<HomeItem> items;

  Map<String, dynamic> toJson() => {'items': items.map((e) => e.toJson()).toList()};

  factory HomePage.fromJson(Map<String, dynamic> json) => HomePage(
        items: (json['items'] as List<dynamic>? ?? [])
            .whereType<Map>()
            .map((e) => HomeItem.fromJson(Map<String, dynamic>.from(e)))
            .toList(),
      );
}

class DesktopLayout {
  DesktopLayout({
    required this.pages,
    List<String>? dock,
    this.columns = defaultColumns,
    this.rows = defaultRows,
  }) : dock = dock ?? <String>[];

  static const int defaultColumns = 4;
  static const int defaultRows = 6;
  static const int maxDock = 4;

  final List<HomePage> pages;

  /// 底部 dock 成员（moduleId，最多 4 个）。
  final List<String> dock;

  /// 当前网格列数/行数（随屏幕方向和尺寸变化）。
  int columns;
  int rows;

  Map<String, dynamic> toJson() => {
        'pages': pages.map((p) => p.toJson()).toList(),
        'dock': dock,
        'columns': columns,
        'rows': rows,
      };

  factory DesktopLayout.fromJson(Map<String, dynamic> json) {
    final pages = (json['pages'] as List<dynamic>? ?? [])
        .whereType<Map>()
        .map((e) => HomePage.fromJson(Map<String, dynamic>.from(e)))
        .toList();
    final dock = (json['dock'] as List<dynamic>? ?? [])
        .whereType<String>()
        .toList();
    return DesktopLayout(
      pages: pages.isEmpty ? [HomePage()] : pages,
      dock: dock,
      columns: (json['columns'] as int? ?? defaultColumns).clamp(3, 10).toInt(),
      rows: (json['rows'] as int? ?? defaultRows).clamp(3, 10).toInt(),
    );
  }

  bool get dockFull => dock.length >= maxDock;

  bool dockHas(String moduleId) => dock.contains(moduleId);

  /// 返回 false 表示重复或已满，调用方负责提示。
  bool addDock(String moduleId) {
    if (dockHas(moduleId) || dockFull) return false;
    dock.add(moduleId);
    return true;
  }

  bool removeDock(String moduleId) => dock.remove(moduleId);

  int? pageOf(String itemId) {
    for (var i = 0; i < pages.length; i++) {
      if (pages[i].items.any((e) => e.id == itemId)) return i;
    }
    return null;
  }

  bool removeItem(String itemId) {
    for (final page in pages) {
      final before = page.items.length;
      page.items.removeWhere((e) => e.id == itemId);
      if (page.items.length != before) return true;
    }
    return false;
  }

  HomeItem? itemAt(HomePage page, int col, int row, {String? ignoreId}) {
    for (final item in page.items) {
      if (ignoreId != null && item.id == ignoreId) continue;
      if (col >= item.col &&
          col < item.col + item.spanX &&
          row >= item.row &&
          row < item.row + item.spanY) {
        return item;
      }
    }
    return null;
  }

  bool fits(HomePage page, int col, int row, int spanX, int spanY,
      {String? ignoreId}) {
    if (col < 0 || row < 0) return false;
    if (col + spanX > columns) return false;
    for (var x = col; x < col + spanX; x++) {
      for (var y = row; y < row + spanY; y++) {
        if (itemAt(page, x, y, ignoreId: ignoreId) != null) return false;
      }
    }
    return true;
  }

  /// 从指定格子开始找最近的空位（距离平方最小）。
  List<int>? nearestFree(HomePage page, int col, int row, int spanX, int spanY,
      {String? ignoreId}) {
    if (fits(page, col, row, spanX, spanY, ignoreId: ignoreId)) {
      return [col, row];
    }
    List<int>? best;
    var bestDistance = 1 << 30;
    for (var y = 0; y < rows; y++) {
      for (var x = 0; x < columns; x++) {
        if (!fits(page, x, y, spanX, spanY, ignoreId: ignoreId)) continue;
        final distance = (x - col) * (x - col) + (y - row) * (y - row);
        if (distance < bestDistance) {
          bestDistance = distance;
          best = [x, y];
        }
      }
    }
    return best;
  }

  List<int>? firstFree(HomePage page, int spanX, int spanY) {
    for (var y = 0; y < rows; y++) {
      for (var x = 0; x <= columns - spanX; x++) {
        if (fits(page, x, y, spanX, spanY)) return [x, y];
      }
    }
    return null;
  }

  int pageIndexOf(String itemId) => pageOf(itemId) ?? 0;

  HomeItem? find(String itemId) {
    for (final page in pages) {
      for (final item in page.items) {
        if (item.id == itemId) return item;
      }
    }
    return null;
  }

  /// 屏幕方向/尺寸变化后：改列行数，并把所有条目按阅读顺序重排（溢出的挪到新页）。
  void setGrid(int newColumns, int newRows) {
    if (newColumns == columns && newRows == rows) return;
    columns = newColumns;
    rows = newRows;
    _reflowAll();
  }

  void _reflowAll() {
    final ordered = <HomeItem>[];
    for (final page in pages) {
      page.items.sort((a, b) {
        final byRow = a.row.compareTo(b.row);
        return byRow != 0 ? byRow : a.col.compareTo(b.col);
      });
      ordered.addAll(page.items);
      page.items.clear();
    }
    var pageIndex = 0;
    for (final item in ordered) {
      item.spanX = item.spanX.clamp(1, columns).toInt();
      item.spanY = item.spanY.clamp(1, rows).toInt();
      var placed = false;
      for (var p = pageIndex; p < pages.length; p++) {
        final spot = firstFree(pages[p], item.spanX, item.spanY);
        if (spot == null) continue;
        item.col = spot[0];
        item.row = spot[1];
        pages[p].items.add(item);
        pageIndex = p;
        placed = true;
        break;
      }
      if (!placed) {
        final page = HomePage();
        pages.add(page);
        item.col = 0;
        item.row = 0;
        page.items.add(item);
        pageIndex = pages.length - 1;
      }
    }
  }
}
