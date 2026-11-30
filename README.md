# 墨线机 · 原生版（Flutter）

从零重写的原生 Android / iOS 版本。旧网页、ref2-run、React 全部不碰。

## 技术栈

- Flutter（stable）+ Dart，Material 3
- 图片选择：`image_picker`（相册）
- 构建：全部交给 GitHub Actions，本机不装 Flutter/Android SDK

## 平台目录由 CI 生成

`android/`、`ios/` 不提交，由 `tool/scaffold.sh` 调 `flutter create` 生成平台壳，
因此本仓库只有 `lib/` 里的业务代码。改了 `pubspec.yaml` 的包名/依赖后照常提交即可。

## 出包

推送到 `main` 或手动触发 `build` 工作流：

- `moxianji-android`：`app-release.apk`
- `moxianji-ios-unsigned`：无签名 `Runner.app`（装 iPhone 需要自己的 Apple 账号重签）

## 目录

```
lib/
  main.dart                 入口
  theme.dart                白/浅灰 + 圆角
  home/home_screen.dart     第一屏
  home/widgets/             个人卡 / 图片位 / dock
tool/scaffold.sh            生成 android、ios 平台壳
.github/workflows/build.yml Android + iOS 构建
```

## 已定目标（逐项做）

第一屏 → 聊天 → 角色 → 日记 → 相册；白/浅灰、干净、圆角；底部 dock 带应用名；
图片位白底圆角 + 加号可换图；个人卡自定义圆滑样式。
