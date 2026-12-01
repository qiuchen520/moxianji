#!/usr/bin/env bash
# 平台目录不提交：CI 每次用 flutter create 生成 android/ios，只取平台壳，不覆盖 lib/。
set -euo pipefail

ORG="dev.ink"
NAME="moxianji"
CN_NAME="墨线机"
TMP=".scaffold"

rm -rf "$TMP"
flutter create --project-name "$NAME" --org "$ORG" --platforms=android,ios "$TMP"
cp -r "$TMP/android" .
cp -r "$TMP/ios" .
rm -rf "$TMP"

# release 构建时 AGP lint 会报 NoSuchMethodError（JavaDocParser），跳过 release lint
python3 - <<'PY'
import pathlib
for name in ("android/app/build.gradle.kts", "android/app/build.gradle"):
    p = pathlib.Path(name)
    if not p.exists():
        continue
    s = p.read_text()
    marker = "android {"
    if "checkReleaseBuilds" in s or marker not in s:
        continue
    i = s.index(marker) + len(marker)
    s = s[:i] + "\n    lint {\n        checkReleaseBuilds = false\n        abortOnError = false\n    }" + s[i:]
    p.write_text(s)
    print("patched", name)
PY

# 应用名用中文
python3 - "$CN_NAME" <<'PY'
import pathlib, sys
name = sys.argv[1]
manifest = pathlib.Path('android/app/src/main/AndroidManifest.xml')
s = manifest.read_text()
s = s.replace('android:label="moxianji"', f'android:label="{name}"')
manifest.write_text(s)
PY

if [[ "$(uname)" == "Darwin" && -f ios/Runner/Info.plist ]]; then
  # iOS 相册权限说明：image_picker 选图需要
  /usr/libexec/PlistBuddy -c "Add :NSPhotoLibraryUsageDescription string 选择相册里的图片用作墨线机图片位" ios/Runner/Info.plist \
    || /usr/libexec/PlistBuddy -c "Set :NSPhotoLibraryUsageDescription 选择相册里的图片用作墨线机图片位" ios/Runner/Info.plist
  /usr/libexec/PlistBuddy -c "Set :CFBundleDisplayName 墨线机" ios/Runner/Info.plist \
    || /usr/libexec/PlistBuddy -c "Add :CFBundleDisplayName string 墨线机" ios/Runner/Info.plist
fi
