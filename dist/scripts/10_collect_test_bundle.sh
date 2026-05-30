#!/bin/bash
# 10_collect_test_bundle.sh
# captures/ 以下のログ・スクリーンショットをタイムスタンプ付きで tar.gz にまとめる。
# 破壊的操作なし (元ファイルは残す)。

set -u

ADB="${ADB:-$HOME/Library/Android/sdk/platform-tools/adb}"
APK_PATH="${APK_PATH:-$(cd "$(dirname "$0")/.." && pwd)/app-debug.apk}"
PACKAGE_NAME="${PACKAGE_NAME:-com.example.airplayreceiver.debug}"
MAIN_ACTIVITY="${MAIN_ACTIVITY:-com.example.airplayreceiver.MainActivity}"
GOOGLE_TV_IP="${GOOGLE_TV_IP:-}"
OUTPUT_DIR="${OUTPUT_DIR:-$(cd "$(dirname "$0")/.." && pwd)/captures}"

if [ ! -d "$OUTPUT_DIR" ]; then
  echo "NG: $OUTPUT_DIR が存在しません"
  exit 1
fi

count=$(find "$OUTPUT_DIR" -type f | wc -l | tr -d ' ')
if [ "$count" -eq 0 ]; then
  echo "captures/ にファイルがありません。先にテストを実施してください"
  exit 1
fi

TS=$(date +%Y%m%d_%H%M%S)
DIST_DIR=$(cd "$(dirname "$0")/.." && pwd)
BUNDLE="$DIST_DIR/test_bundle_${TS}.tar.gz"

# meta 情報を作成 (再現用)
META_FILE="$OUTPUT_DIR/bundle_meta_${TS}.txt"
{
  echo "Test Bundle Meta"
  echo "================"
  echo "Date: $(date)"
  echo "Host Mac: $(sw_vers -productName 2>/dev/null) $(sw_vers -productVersion 2>/dev/null)"
  echo "Mac arch: $(uname -m)"
  if [ -x "$ADB" ]; then
    "$ADB" devices -l 2>/dev/null | sed 's/^/adb: /'
  fi
  echo "captures count: $count files"
  ls -la "$OUTPUT_DIR" 2>/dev/null | tail -n +2
} > "$META_FILE"

echo "===== tar.gz 作成 → $BUNDLE ====="
tar -czf "$BUNDLE" -C "$DIST_DIR" "captures/" 2>&1 | head
rc=$?

if [ "$rc" -ne 0 ]; then
  echo "tar 失敗 (rc=$rc)"
  exit "$rc"
fi

size_mb=$(($(stat -f%z "$BUNDLE") / 1048576))
echo "  $size_mb MB"
echo "  $BUNDLE"
echo
echo "中身プレビュー:"
tar -tzf "$BUNDLE" | head -30
echo
echo "実機テスト報告時はこの bundle を共有してください"
