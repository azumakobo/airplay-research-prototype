#!/bin/bash
# 07_capture_logcat.sh
# Android 側 logcat を保存。デフォルトは AirplayReceiver tag、
# 第 1 引数 "all" を指定すると全タグ、"crash" を指定すると AndroidRuntime/Crash 系。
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
MODE="${1:-self}"

case "$MODE" in
  self)
    OUT="$OUTPUT_DIR/logcat_self_${TS}.log"
    echo "===== AirplayReceiver tag のみ → $OUT ====="
    # shellcheck disable=SC2086
    "$ADB" $TARGET logcat -d -s AirplayReceiver:V > "$OUT"
    ;;
  all)
    OUT="$OUTPUT_DIR/logcat_all_${TS}.log"
    echo "===== 全タグ (-d) → $OUT ====="
    # shellcheck disable=SC2086
    "$ADB" $TARGET logcat -d > "$OUT"
    ;;
  crash)
    OUT="$OUTPUT_DIR/logcat_crash_${TS}.log"
    echo "===== AndroidRuntime:E + ActivityManager:W → $OUT ====="
    # shellcheck disable=SC2086
    "$ADB" $TARGET logcat -d -s AndroidRuntime:E AndroidRuntime:F ActivityManager:W > "$OUT"
    ;;
  *)
    echo "Usage: $0 [self|all|crash]"
    echo "  self  (default): AirplayReceiver タグのみ"
    echo "  all:             全タグ (大きい)"
    echo "  crash:           AndroidRuntime / ActivityManager 警告"
    exit 1
    ;;
esac

lines=$(wc -l < "$OUT")
echo "  $lines 行を保存"
echo
echo "===== 末尾 30 行のプレビュー ====="
tail -30 "$OUT"
