#!/bin/bash
# 00_check_mac_env.sh
# Mac 側で必要なツール (adb, dns-sd, curl) の存在と版を確認する。
# 破壊的操作なし。

set -u

ADB="${ADB:-$HOME/Library/Android/sdk/platform-tools/adb}"
APK_PATH="${APK_PATH:-$(cd "$(dirname "$0")/.." && pwd)/app-debug.apk}"
PACKAGE_NAME="${PACKAGE_NAME:-com.example.airplayreceiver.debug}"
MAIN_ACTIVITY="${MAIN_ACTIVITY:-com.example.airplayreceiver.MainActivity}"
GOOGLE_TV_IP="${GOOGLE_TV_IP:-}"
OUTPUT_DIR="${OUTPUT_DIR:-$(cd "$(dirname "$0")/.." && pwd)/captures}"

echo "===== Mac 環境チェック ====="
echo

fail=0

echo "[1/5] adb"
if [ -x "$ADB" ]; then
  echo "  OK: $ADB"
  "$ADB" version | head -2 | sed 's/^/    /'
else
  echo "  NG: adb が見つかりません"
  echo "       期待パス: $ADB"
  echo "       brew install --cask android-platform-tools か Android Studio の SDK Manager で入手してください"
  fail=$((fail+1))
fi
echo

echo "[2/5] dns-sd"
if command -v dns-sd > /dev/null 2>&1; then
  echo "  OK: $(command -v dns-sd) (macOS 標準)"
else
  echo "  NG: dns-sd が見つかりません (macOS 標準のはず)"
  fail=$((fail+1))
fi
echo

echo "[3/5] curl"
if command -v curl > /dev/null 2>&1; then
  echo "  OK: $(command -v curl)"
  curl --version | head -1 | sed 's/^/    /'
else
  echo "  NG: curl が見つかりません"
  fail=$((fail+1))
fi
echo

echo "[4/5] APK の存在"
if [ -f "$APK_PATH" ]; then
  size_mb=$(($(stat -f%z "$APK_PATH") / 1048576))
  echo "  OK: $APK_PATH (${size_mb} MB)"
else
  echo "  NG: $APK_PATH が見つかりません"
  echo "       プロジェクトルートで ./gradlew assembleDebug を実行し dist/app-debug.apk にコピーしてください"
  fail=$((fail+1))
fi
echo

echo "[5/5] 出力ディレクトリ"
if [ -d "$OUTPUT_DIR" ]; then
  echo "  OK: $OUTPUT_DIR"
else
  echo "  作成: $OUTPUT_DIR"
  mkdir -p "$OUTPUT_DIR"
fi
echo

if [ "$fail" -gt 0 ]; then
  echo "===== 失敗: $fail 件のチェックで NG ====="
  exit 1
else
  echo "===== すべてのチェック OK ====="
  echo "次: ./scripts/01_list_adb_devices.sh または ./scripts/02_connect_google_tv_lan.sh"
fi
