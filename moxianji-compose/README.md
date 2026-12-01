# 墨线机 · Compose Multiplatform 版

Kotlin + Compose Multiplatform 重写，目标 Android + iOS（Windows/网页后续按需加）。

- 旧 Flutter 版存档在 `moxianji` 仓库的 `flutter-archive` 分支。
- 网页版继续用旧的单文件 HTML。
- 桌面视觉规范见 `../moxianji/docs/设计规范.md`（颜色/圆角/间距/手势）。

## 构建

CI：`.github/workflows/compose.yml`

- Android：`gradle :composeApp:assembleRelease`（CI 注入固定签名），发布到公开仓库。
- iOS：`gradle :composeApp:compileKotlinIosSimulatorArm64` 编译检查（真机包仍需 Apple 签名）。

## 目录

```
composeApp/src/commonMain   共享 UI（桌面 + 应用）
composeApp/src/androidMain  Android 入口
composeApp/src/iosMain      iOS 入口
```
