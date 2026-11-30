# 墨线机 · 原生版（Flutter）

一台装在你手机里的“小手机”。微内核 + 插件化，白/浅灰、干净圆角。

## 技术栈

- Flutter（stable）+ Material 3
- 数据：Hive（每插件一个 Box，互不污染）
- 图片：`image_picker` + 应用私有目录
- 模型：OpenAI 兼容 `/chat/completions`，流式
- 构建：GitHub Actions 自动出 Android APK / iOS 无签名包，发布到 Releases

## 架构

```
lib/core/       微内核：Kernel、MoXianPlugin、PluginRegistry、ExtensionSlot、ModuleStore、LlmStream
lib/modules/    插件：chat / characters / album / diary / settings / phrase(扩展示例)
lib/main.dart   注册插件（一行一个）
docs/           开发日记、插件接入指南
```

- 桌面图标、dock、小组件全部由注册表遍历渲染，不写死。
- 插槽：`ExtensionSlot(slotId: 'chat_input')`，扩展按注册顺序插入。
- 数据隔离：插件只能用 `ModuleStore('<id>')`，内核数据走 `Kernel` 接口，别的插件数据走契约（如 `CharactersService`）。

接入新插件看 [`docs/插件接入指南.md`](docs/插件接入指南.md)。

## 出包

推 `main` 或手动触发 `build` 工作流：

- `moxianji-arm64.apk`：64 位手机，体积小
- `moxianji-universal.apk`：通用包
- `moxianji-ios-unsigned.zip`：iOS 无签名，装机需自己重签

平台目录 `android/`、`ios/` 不提交，CI 用 `tool/scaffold.sh` 生成。
