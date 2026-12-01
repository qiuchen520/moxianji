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

    test('nearestFree：不忽略自己时会避开被占格子', () {
      final page = HomePage(items: [app('a', 1, 1)]);
      final layout = DesktopLayout(pages: [page]);
      final spot = layout.nearestFree(page, 1, 1, 1, 1);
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
      final layout = DesktopLayout(pages: [HomePage()]);
      final items = <HomeItem>[];
      for (var r = 0; r < layout.rows; r++) {
        for (var c = 0; c < layout.columns; c++) {
          items.add(app('i${c}_$r', c, r));
        }
      }
      final page = HomePage(items: items);
      layout.pages[0] = page;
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

  group('方向/尺寸自适应', () {
    test('列数按宽度切：手机 4、横屏/小平板 6、大平板 8', () {
      expect(DesktopMetrics.columnsFor(390), 4);
      expect(DesktopMetrics.columnsFor(700), 6);
      expect(DesktopMetrics.columnsFor(1000), 8);
    });

    test('setGrid 重排：所有条目保留、不重叠、不超界', () {
      final layout = DesktopLayout(pages: [
        HomePage(items: [
          app('a', 0, 0),
          app('b', 1, 0),
          app('c', 2, 0),
          app('d', 3, 0),
        ]),
      ]);
      layout.setGrid(6, 4);
      expect(layout.columns, 6);
      final all = layout.pages.expand((p) => p.items).toList();
      expect(all.length, 4);
      for (final item in all) {
        expect(item.col + item.spanX, lessThanOrEqualTo(layout.columns));
        expect(item.row + item.spanY, lessThanOrEqualTo(layout.rows));
        expect(
          all.where((other) =>
              other != item &&
              other.col < item.col + item.spanX &&
              other.col + other.spanX > item.col &&
              other.row < item.row + item.spanY &&
              other.row + other.spanY > item.row),
          isEmpty,
        );
      }
    });

    test('列数变少时溢出条目会挪到新页', () {
      final layout = DesktopLayout(pages: [HomePage()]);
      final items = <HomeItem>[];
      for (var r = 0; r < layout.rows; r++) {
        for (var c = 0; c < layout.columns; c++) {
          items.add(app('i${c}_$r', c, r));
        }
      }
      final expected = items.length;
      layout.pages[0] = HomePage(items: List<HomeItem>.of(items));
      layout.setGrid(4, 3);
      final total = layout.pages.fold<int>(0, (n, p) => n + p.items.length);
      expect(total, expected);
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
