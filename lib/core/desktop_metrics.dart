import 'dart:math' as math;
import 'dart:ui';

import 'desktop_layout.dart';

/// 桌面所有尺寸的唯一出处：桌面排版、拖拽命中、dock 都从这里算，
/// 保证「看到的」和「点到的」是同一套几何。
class DesktopMetrics {
  const DesktopMetrics({
    required this.screenWidth,
    required this.contentWidth,
    required this.margin,
    required this.gap,
    required this.cell,
    required this.iconSize,
    required this.labelSize,
    required this.dockIconSize,
    required this.dockHeight,
    required this.gridWidth,
    required this.gridHeight,
  });

  final double screenWidth;
  final double contentWidth;
  final double margin;
  final double gap;
  final double cell;
  final double iconSize;
  final double labelSize;
  final double dockIconSize;
  final double dockHeight;
  final double gridWidth;
  final double gridHeight;

  static const int rows = DesktopLayout.rows;
  static const int columns = DesktopLayout.columns;

  static DesktopMetrics of(Size screen, {double? availableHeight}) {
    final contentWidth = math.min(screen.width, 600.0);
    final margin =
        (contentWidth * 0.055).clamp(16.0, 40.0).toDouble();
    final gap = (contentWidth * 0.04).clamp(12.0, 22.0).toDouble();
    var cell = (contentWidth - margin * 2 - gap * 3) / columns;
    if (availableHeight != null && availableHeight > 0) {
      final cellByHeight = (availableHeight - gap * (rows - 1)) / rows;
      if (cellByHeight > 0 && cell > cellByHeight) cell = cellByHeight;
    }
    final iconSize = (cell * 0.72).clamp(44.0, 68.0).toDouble();
    final labelSize = (iconSize * 0.185).clamp(10.0, 12.5).toDouble();
    final dockIconSize = (screen.width * 0.142).clamp(44.0, 60.0).toDouble();
    return DesktopMetrics(
      screenWidth: screen.width,
      contentWidth: contentWidth,
      margin: margin,
      gap: gap,
      cell: cell,
      iconSize: iconSize,
      labelSize: labelSize,
      dockIconSize: dockIconSize,
      dockHeight: 84,
      gridWidth: contentWidth - margin * 2,
      gridHeight: cell * rows + gap * (rows - 1),
    );
  }

  /// 网格左上角在页面内的偏移（水平居中）。
  Offset get gridOffset =>
      Offset((screenWidth - contentWidth) / 2 + margin, 0);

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

  Size itemSize(HomeItem item) => Size(
        item.spanX * cell + (item.spanX - 1) * gap,
        item.spanY * cell + (item.spanY - 1) * gap,
      );

  int columnAt(double dx, Offset gridOriginGlobal) => ((dx -
                  gridOriginGlobal.dx) /
              (cell + gap))
          .floor()
          .clamp(0, columns - 1)
          .toInt();

  int rowAt(double dy, Offset gridOriginGlobal) => ((dy -
                  gridOriginGlobal.dy) /
              (cell + gap))
          .floor()
          .clamp(0, rows - 1)
          .toInt();
}
