#!/bin/bash
# 04_launch_app.sh
# Google TV 上で MainActivity を起動。既存の起動状態は force-stop で初期化。
# 破壊的操作なし (アプリの起動・停止のみ、データは保持)。

set -u

ADB="${ADB:-$HOME/Library/Android/sdk/platform-tools/adb}"
APK_PATH="${APK_PATH:-$(cd "$(dirname "$0")/.." && pwd)/app-debug.apk}"
PACKAGE_NAME="${PACKAGE_NAME:-com.example.airplayreceiver.debug}"
MAIN_ACTIVITY="${MAIN_ACTIVITY:-com.example.airplayreceiver.MainActivity}"
GOOGLE_TV_IP="${GOOGLE_TV_IP:-}"
OUTPUT_DIR="${OUTPUT_DIR:-$(cd "$(dirname "$0")/.." && pwd)/captures}"

TARGET=""
if [ -n "$GOOGLE_TV_IP" ]; then
  TARGET="-s ${GOOGLE_TV_IP}:5555"
fi

if [ ! -x "$ADB" ]; then
  echo "NG: $ADB が見つかりません"
  exit 1
fi

echo "===== App launch ====="
echo "  package: $PACKAGE_NAME"
echo "  activity: $MAIN_ACTIVITY"

# 既存起動を停止 + logcat クリア (破壊的ではなく一時的)
# shellcheck disable=SC2086
"$ADB" $TARGET shell am force-stop "$PACKAGE_NAME"
# shellcheck disable=SC2086
"$ADB" $TARGET logcat -c

# 起動
# shellcheck disable=SC2086
"$ADB" $TARGET shell am start -n "$PACKAGE_NAME/$MAIN_ACTIVITY"
rc=$?
echo

if [ "$rc" -ne 0 ]; then
  echo "起動失敗 (rc=$rc) の対処候補:"
  echo "  - アプリが install されていない (./scripts/03_install_apk.sh)"
  echo "  - package / activity 名が違う"
  exit "$rc"
fi

echo "起動 OK。8 秒待機して discovery 状態を確認します..."
sleep 8

echo
echo "===== 自前ログ (AirplayReceiver tag) ====="
# shellcheck disable=SC2086
"$ADB" $TARGET logcat -d -s AirplayReceiver:V | tail -25
echo

echo "===== topResumedActivity ====="
# shellcheck disable=SC2086
"$ADB" $TARGET shell dumpsys activity activities | grep ResumedActivity | head -1
