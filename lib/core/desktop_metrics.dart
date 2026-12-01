import 'dart:math' as math;
import 'dart:ui';

import 'desktop_layout.dart';

/// 桌面所有尺寸的唯一出处：排版、拖拽命中、dock 都从这里算，
/// 保证「看到的」和「点到的」是同一套几何。列数/行数随屏幕自适应。
class DesktopMetrics {
  const DesktopMetrics({
    required this.screenWidth,
    required this.screenHeight,
    required this.margin,
    required this.gap,
    required this.cell,
    required this.iconSize,
    required this.labelSize,
    required this.dockHeight,
    required this.columns,
    required this.rows,
    required this.gridWidth,
    required this.gridHeight,
  });

  final double screenWidth;
  final double screenHeight;
  final double margin;
  final double gap;
  final double cell;
  final double iconSize;
  final double labelSize;
  final double dockHeight;
  final int columns;
  final int rows;
  final double gridWidth;
  final double gridHeight;

  /// 列/行跟着屏幕走：手机竖 4 列、手机横/小平板 6 列、大平板 8 列。
  static int columnsFor(double width) {
    if (width < 600) return 4;
    if (width < 900) return 6;
    return 8;
  }

  static int rowsFor(double height) {
    if (height < 500) return 4;
    if (height < 700) return 5;
    return 6;
  }

  static DesktopMetrics of(Size screen, {double? availableHeight}) {
    final width = screen.width;
    final height = availableHeight ?? 720;
    final columns = columnsFor(width);
    final rows = rowsFor(height);
    final margin = (width * 0.04).clamp(16.0, 56.0).toDouble();
    final gap = (width * 0.035).clamp(10.0, 22.0).toDouble();
    var cell = (width - margin * 2 - gap * (columns - 1)) / columns;
    final cellByHeight = (height - gap * (rows - 1)) / rows;
    if (cellByHeight > 0 && cell > cellByHeight) cell = cellByHeight;
    final iconSize = (cell * 0.72).clamp(40.0, 68.0).toDouble();
    final labelSize = (iconSize * 0.185).clamp(10.0, 12.5).toDouble();
    return DesktopMetrics(
      screenWidth: width,
      screenHeight: height,
      margin: margin,
      gap: gap,
      cell: cell,
      iconSize: iconSize,
      labelSize: labelSize,
      dockHeight: 80,
      columns: columns,
      rows: rows,
      gridWidth: width - margin * 2,
      gridHeight: cell * rows + gap * (rows - 1),
    );
  }

  /// 网格左上角在页面内的偏移（水平居中）。
  Offset get gridOffset =>
      Offset((screenWidth - (gridWidth + margin * 2)) / 2 + margin, 0);

  Rect itemRect(HomeItem item, Offset gridOriginGlobal) {
    final left = gridOriginGlobal.dx + item.col * (cell + gap);
    final top = gridOriginGlobal.dy + item.row * (cell + gap);
    return Rect.fromLTWH(
      left,
      top,
      item.spanX * cell + (item.spanX - 1) * gap,
      item.spanY * cell + (item.spanY - 1) * gap,
    );
  }

  int columnAt(double dx, Offset gridOriginGlobal) => math
      .max(0, math.min(columns - 1,
          ((dx - gridOriginGlobal.dx) / (cell + gap)).floor()));

  int rowAt(double dy, Offset gridOriginGlobal) => math.max(
      0,
      math.min(rows - 1, ((dy - gridOriginGlobal.dy) / (cell + gap)).floor()));
}
