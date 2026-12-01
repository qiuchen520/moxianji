import 'package:flutter/widgets.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:moxianji/core/desktop_layout.dart';
import 'package:moxianji/core/desktop_metrics.dart';

HomeItem app(String id, int col, int row, {int sx = 1, int sy = 1}) =>
    HomeItem(id: id, kind: 'app', moduleId: id, col: col, row: row, spanX: sx, spanY: sy);

void main() {
  group('网格占位', () {
    test('fits：越界 / 被占 都不行', () {
      final page = HomePage(items: [app('a', 0, 0)]);
      final layout = DesktopLayout(pages: [page]);
      expect(layout.fits(page, 0, 0, 1, 1), isFalse);
      expect(layout.fits(page, 1, 0, 1, 1), isTrue);
      expect(layout.fits(page, 3, 0, 2, 1), isFalse); // 超列
    });

    test('nearestFree：占用的格子就近找空位', () {
      final page = HomePage(items: [app('a', 1, 1)]);
      final layout = DesktopLayout(pages: [page]);
      final spot = layout.nearestFree(page, 1, 1, 1, 1, ignoreId: 'a');
      expect(spot, isNotNull);
      expect(spot![0] == 1 && spot[1] == 1, isFalse);
    });

    test('nearestFree：自己可以被忽略（原地不动）', () {
      final page = HomePage(items: [app('a', 2, 2)]);
      final layout = DesktopLayout(pages: [page]);
      final spot = layout.nearestFree(page, 2, 2, 1, 1, ignoreId: 'a');
      expect(spot, [2, 2]);
    });

    test('firstFree：满页返回 null', () {
      final items = <HomeItem>[];
      for (var r = 0; r < DesktopLayout.rows; r++) {
        for (var c = 0; c < DesktopLayout.columns; c++) {
          items.add(app('i${c}_$r', c, r));
        }
      }
      final page = HomePage(items: items);
      final layout = DesktopLayout(pages: [page]);
      expect(layout.firstFree(page, 1, 1), isNull);
    });
  });

  group('dock', () {
    test('最多 4 个、不重复', () {
      final layout = DesktopLayout(pages: [HomePage()]);
      expect(layout.addDock('a'), isTrue);
      expect(layout.addDock('a'), isFalse);
      expect(layout.addDock('b'), isTrue);
      expect(layout.addDock('c'), isTrue);
      expect(layout.addDock('d'), isTrue);
      expect(layout.addDock('e'), isFalse);
      expect(layout.dock, ['a', 'b', 'c', 'd']);
    });

    test('移除后可以再添', () {
      final layout = DesktopLayout(pages: [HomePage()], dock: ['a', 'b']);
      expect(layout.removeDock('a'), isTrue);
      expect(layout.addDock('c'), isTrue);
      expect(layout.dock, ['b', 'c']);
    });
  });

  group('查找与删除', () {
    test('pageOf 找到条目所在页', () {
      final layout = DesktopLayout(pages: [
        HomePage(items: [app('a', 0, 0)]),
        HomePage(items: [app('b', 0, 0)]),
      ]);
      expect(layout.pageOf('b'), 1);
      expect(layout.pageOf('nope'), isNull);
    });

    test('removeItem 跨页删除', () {
      final layout = DesktopLayout(pages: [
        HomePage(items: [app('a', 0, 0)]),
        HomePage(items: [app('b', 0, 0)]),
      ]);
      expect(layout.removeItem('b'), isTrue);
      expect(layout.removeItem('b'), isFalse);
      expect(layout.pages[1].items, isEmpty);
    });
  });

  group('JSON', () {
    test('往返保留 dock 与条目', () {
      final source = DesktopLayout(
        pages: [
          HomePage(items: [app('a', 1, 2, sx: 2, sy: 1)]),
        ],
        dock: ['a', 'b'],
      );
      final copy = DesktopLayout.fromJson(source.toJson());
      expect(copy.dock, ['a', 'b']);
      expect(copy.pages.single.items.single.spanX, 2);
      expect(copy.pages.single.items.single.col, 1);
    });

    test('旧数据没有 dock 字段也能读', () {
      final layout = DesktopLayout.fromJson({
        'pages': [
          {
            'items': [
              {'id': 'x', 'kind': 'app', 'moduleId': 'chat', 'col': 0, 'row': 0},
            ],
          },
        ],
      });
      expect(layout.dock, isEmpty);
      expect(layout.pages.single.items.single.moduleId, 'chat');
    });
  });

  group('自适应尺寸', () {
    test('小屏/普通屏/大屏图标都夹在 44–68', () {
      for (final width in [320.0, 390.0, 430.0, 800.0]) {
        final metrics = DesktopMetrics.of(Size(width, 800));
        expect(metrics.iconSize, greaterThanOrEqualTo(44));
        expect(metrics.iconSize, lessThanOrEqualTo(68));
        expect(metrics.cell, greaterThan(0));
      }
    });

    test('高度不够时按高度缩格子，不溢出', () {
      final metrics = DesktopMetrics.of(const Size(360, 800), availableHeight: 420);
      expect(
        metrics.gridHeight,
        lessThanOrEqualTo(420 + 0.01),
      );
    });
  });
}
