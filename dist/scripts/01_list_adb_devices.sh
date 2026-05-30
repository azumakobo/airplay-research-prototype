#!/bin/bash
# 01_list_adb_devices.sh
# adb devices で接続中の Android 端末を列挙。
# 破壊的操作なし。

set -u

ADB="${ADB:-$HOME/Library/Android/sdk/platform-tools/adb}"
APK_PATH="${APK_PATH:-$(cd "$(dirname "$0")/.." && pwd)/app-debug.apk}"
PACKAGE_NAME="${PACKAGE_NAME:-com.example.airplayreceiver.debug}"
MAIN_ACTIVITY="${MAIN_ACTIVITY:-com.example.airplayreceiver.MainActivity}"
GOOGLE_TV_IP="${GOOGLE_TV_IP:-}"
OUTPUT_DIR="${OUTPUT_DIR:-$(cd "$(dirname "$0")/.." && pwd)/captures}"

if [ ! -x "$ADB" ]; then
  echo "NG: $ADB が見つかりません"
  echo "    00_check_mac_env.sh を先に実行してください"
  exit 1
fi

echo "===== adb devices ====="
"$ADB" devices -l
echo

# 接続中 + offline でない端末がいるか確認
count=$("$ADB" devices | tail -n +2 | grep -c "device$")
offline=$("$ADB" devices | tail -n +2 | grep -c "offline$")
unauth=$("$ADB" devices | tail -n +2 | grep -c "unauthorized$")

echo "接続済み (device): $count"
echo "offline:           $offline"
echo "unauthorized:      $unauth"
echo

if [ "$count" -eq 0 ]; then
  echo "対処候補:"
  echo "  - Google TV と Mac が同じ Wi-Fi / LAN にいるか確認"
  echo "  - Google TV の設定 > システム > 端末情報 > Android TV OS ビルド を 7 回タップ → 開発者向けオプション有効化"
  echo "  - 開発者向けオプション > USB デバッグ または ネットワーク経由のデバッグ を ON"
  echo "  - ./scripts/02_connect_google_tv_lan.sh で adb connect を試す"
fi

if [ "$unauth" -gt 0 ]; then
  echo "unauthorized が出ています:"
  echo "  - Google TV 画面の adb 接続許可ダイアログで「許可」を選んでください"
  echo "  - 「常に許可」にチェックを入れると次回以降スキップされます"
fi
