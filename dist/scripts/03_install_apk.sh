#!/bin/bash
# 03_install_apk.sh
# Google TV に APK をインストール (既存があれば -r で上書き、データは保持)。
# 破壊的操作なし (uninstall は 09 のみ)。

set -u

ADB="${ADB:-$HOME/Library/Android/sdk/platform-tools/adb}"
APK_PATH="${APK_PATH:-$(cd "$(dirname "$0")/.." && pwd)/app-debug.apk}"
PACKAGE_NAME="${PACKAGE_NAME:-com.example.airplayreceiver.debug}"
MAIN_ACTIVITY="${MAIN_ACTIVITY:-com.example.airplayreceiver.MainActivity}"
GOOGLE_TV_IP="${GOOGLE_TV_IP:-}"
OUTPUT_DIR="${OUTPUT_DIR:-$(cd "$(dirname "$0")/.." && pwd)/captures}"

if [ ! -x "$ADB" ]; then
  echo "NG: $ADB が見つかりません"
  exit 1
fi
if [ ! -f "$APK_PATH" ]; then
  echo "NG: APK が見つかりません: $APK_PATH"
  exit 1
fi

# 端末を 1 台に絞る
TARGET=""
if [ -n "$GOOGLE_TV_IP" ]; then
  TARGET="-s ${GOOGLE_TV_IP}:5555"
fi

dev_count=$("$ADB" devices | tail -n +2 | grep -c "device$")
if [ "$dev_count" -eq 0 ]; then
  echo "NG: 接続中の端末がありません"
  echo "    ./scripts/01_list_adb_devices.sh で確認、./scripts/02_connect_google_tv_lan.sh で接続"
  exit 1
fi
if [ "$dev_count" -gt 1 ] && [ -z "$GOOGLE_TV_IP" ]; then
  echo "警告: 複数端末が接続されています。GOOGLE_TV_IP を指定するか、不要な端末を切断してください"
  "$ADB" devices
fi

echo "===== APK install ====="
echo "  APK: $APK_PATH"
echo "  package: $PACKAGE_NAME"
echo "  target: ${TARGET:-(auto)}"
echo

# shellcheck disable=SC2086
"$ADB" $TARGET install -r "$APK_PATH"
rc=$?
echo

if [ "$rc" -ne 0 ]; then
  echo "install 失敗 (rc=$rc) の対処候補:"
  echo "  - 既存の別 ABI / 別署名がインストールされていないか確認 (./scripts/09_uninstall_app.sh)"
  echo "  - 端末ストレージ空き不足"
  echo "  - 端末が unauthorized (./scripts/01_list_adb_devices.sh で確認)"
  exit "$rc"
fi

echo "===== install 後の確認 ====="
# shellcheck disable=SC2086
"$ADB" $TARGET shell pm list packages | grep "$PACKAGE_NAME" || echo "(installed package not found in pm list)"
