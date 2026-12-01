"""CI 用：给 flutter create 生成的 Android 工程打上固定签名配置。

keystore 路径 / 密码 / alias 从环境变量来，写死进 build.gradle.kts（只存在于 CI 工作区）。
"""
import os
import pathlib
import sys

KEYSTORE = os.environ['KEYSTORE_PATH']
STORE_PASS = os.environ['KEYSTORE_PASSWORD']
KEY_ALIAS = os.environ['KEY_ALIAS']
KEY_PASS = os.environ.get('KEY_PASSWORD', STORE_PASS)

path = pathlib.Path('android/app/build.gradle.kts')
if not path.exists():
    path = pathlib.Path('android/app/build.gradle')
if not path.exists():
    sys.exit('找不到 android/app/build.gradle(.kts)')

s = path.read_text()

if 'signingConfigs {' not in s:
    marker = 'android {'
    i = s.index(marker) + len(marker)
    block = f"""
    signingConfigs {{
        create("release") {{
            storeFile = file("{KEYSTORE}")
            storePassword = "{STORE_PASS}"
            keyAlias = "{KEY_ALIAS}"
            keyPassword = "{KEY_PASS}"
        }}
    }}
"""
    s = s[:i] + block + s[i:]

if 'signingConfigs.getByName("release")' not in s:
    s = s.replace(
        'signingConfig = signingConfigs.getByName("debug")',
        'signingConfig = signingConfigs.getByName("release")',
    )

path.write_text(s)
print('签名配置已写入', path)
