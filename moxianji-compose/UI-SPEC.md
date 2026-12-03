# 墨线机 UI 规范（v0.11.0，Miuix 0.9.4）

目标：应用内部界面 = MIUI 原生风（Miuix），跟桌面（自绘图标网格）统一。桌面不改。

## 硬约束

1. **桌面（DesktopScreen.kt）不动**，只允许它继续用现在的视觉。
2. **业务逻辑一行不改**：Store 调用、字段、编解码、正则、世界书触发、聊天发送流程、函数签名全部保留。
3. 用 **Miuix 0.9.4** 的组件和文字样式；不要用 `Scaffold` / `OverlayDialog` / `Overlay*`（需要 overlay 宿主，风险大），弹窗继续用「全屏 Box 遮罩 + MxCard」的本地写法。
4. 颜色不硬编码：`MiuixTheme.colorScheme` 里的 `primary / onPrimary / background / onBackground / onBackgroundVariant / surface / onSurface / secondaryContainer / onSecondaryContainer / error`。唯一例外：`Ink`（#16181B）和 `Muted`（#7C7C7C）两个历史常量可以继续用。
5. 字号不硬编码理想值：用 `MiuixText`（`top.yukonga.miuix.kmp.basic.Text`）默认样式，或显式 `style = MiuixTheme.textStyles.body2 / footnote2 / subtitle`。列表主行 17sp 由组件自带，不要在 preference 里再写字号。

## 页面骨架（所有应用内页面统一）

```
Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
    SmallTopAppBar(
        title = "标题",
        color = Color.Transparent,
        defaultWindowInsetsPadding = false,
        navigationIcon = { TextButton(text = "返回", onClick = onBack) },
        actions = { /* 右上的新建按钮 */ },
    )
    LazyColumn(Modifier.fillMaxSize()) {
        item { SmallTitle("分组名") }        // 13sp 灰字，自带左右边距
        item {                              // 一个分组 = 一张 Card
            Card(
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                cornerRadius = 16.dp,
                insideMargin = PaddingValues(0.dp),
            ) {
                ArrowPreference(
                    title = "行标题",
                    summary = "行说明（可空）",
                    onClick = { ... },
                )                                  // 行内自带 16dp 边距
            }
        }
        item { /* 操作按钮放底部一行的 MxButton */ }
    }
}
```

- 分组之间间距 12.dp，页面左右统一 16.dp。
- 列表行优先用 `ArrowPreference`（可点）/ `SwitchPreference`（开关）/ `RadioButtonPreference`（单选）/ `CheckboxPreference`。
- 需要自定义行内容时用 `BasicComponent(title = ..., summary = ..., onClick = ..., endActions = { ... })`。
- 空状态：`MxCard { MiuixText("还没有…", color = MiuixTheme.colorScheme.onBackgroundVariant) }`。

## 聊天页

- 顶栏：`SmallTopAppBar`，`title` = 角色名/群名，`subtitle` = 「群聊 / 有记忆 / 模型名」，`navigationIcon` = 返回，`actions` = 深度思考、联网两个 `Switch` 或 `IconButton`（选中变色 primary）。
- 功能行（记忆 / 继续 / 重新生成 / 清空 / 设定命中）用 `MxChip`，可横向滚动。
- 消息气泡：
  - 对方：白底 `Card`（`CardDefaults.defaultColors()`），圆角 18，内边距 14×10，字号 17sp。
  - 自己：`primary` 底 + `onPrimary` 字，圆角 18。
  - 旁白：居中 `footnote2` + 斜体 + `onBackgroundVariant`，无气泡。
  - 时间：气泡下方 `footnote2`，变淡。
- 输入区：底部一行，`TextField(cornerRadius = 22.dp, label = "发消息…", useLabelAsPlaceholder = true, singleLine = true)` + 发送按钮（`Button`，圆角 22，最小宽 64）。
- 长按菜单：`Card` 浮层，里面用 `TextButton` 横排（复制 / 删除 / 关闭）。

## 收尾自查

- 文件里不再出现：`RoundedCornerShape(10.dp)` 按钮、`border(1.dp, Color(0xFFE4E4E4))` 手写描边、`fontSize = 10.sp / 11.sp` 当正文用。
- 所有可点元素至少 44dp 高（preference 行自带）。
- Kotlin 语法/括号平衡自查；本机不能编译，CI 会编译。
