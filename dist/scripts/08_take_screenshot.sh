#!/bin/bash
# 08_take_screenshot.sh
# adb exec-out screencap で Google TV のスクリーンショットを取得。
# 破壊的操作なし。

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

mkdir -p "$OUTPUT_DIR"
TS=$(date +%Y%m%d_%H%M%S)
LABEL="${1:-screen}"
OUT="$OUTPUT_DIR/${LABEL}_${TS}.png"

echo "===== screencap → $OUT ====="
# shellcheck disable=SC2086
"$ADB" $TARGET exec-out screencap -p > "$OUT"
rc=$?

if [ "$rc" -ne 0 ] || [ ! -s "$OUT" ]; then
  echo "失敗: 出力ファイルが空または rc=$rc"
  echo "対処候補:"
  echo "  - 端末が接続中か確認 (./scripts/01_list_adb_devices.sh)"
  echo "  - エミュレータ/実機で画面 ON か確認"
  exit 1
fi

size_kb=$(($(stat -f%z "$OUT") / 1024))
echo "  $size_kb KB"
echo "  $OUT"
