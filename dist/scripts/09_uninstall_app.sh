#!/bin/bash
# 09_uninstall_app.sh
# Google TV からアプリをアンインストール。
# ⚠ 破壊的操作: アプリのデータ・キャッシュも消える。実行前に確認プロンプトを出す。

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

echo "⚠️  破壊的操作: $PACKAGE_NAME をアンインストールします (データも消えます)"
echo "  端末: ${TARGET:-(auto)}"
echo

if [ "${YES:-}" != "1" ]; then
  read -r -p "続行しますか? [y/N]: " ans
  if [ "$ans" != "y" ] && [ "$ans" != "Y" ]; then
    echo "中止しました"
    exit 0
  fi
fi

echo
echo "===== uninstall ====="
# shellcheck disable=SC2086
"$ADB" $TARGET uninstall "$PACKAGE_NAME"
rc=$?

if [ "$rc" -ne 0 ]; then
  echo "uninstall 失敗 (rc=$rc)"
  echo "対処候補:"
  echo "  - インストールされていない: pm list packages で確認"
  echo "  - 端末未接続: ./scripts/01_list_adb_devices.sh"
  exit "$rc"
fi

echo
echo "===== 確認 ====="
# shellcheck disable=SC2086
remaining=$("$ADB" $TARGET shell pm list packages | grep -c "$PACKAGE_NAME")
if [ "$remaining" -eq 0 ]; then
  echo "✓ $PACKAGE_NAME はもう存在しません"
else
  echo "⚠ まだ残っています:"
  # shellcheck disable=SC2086
  "$ADB" $TARGET shell pm list packages | grep "$PACKAGE_NAME"
fi
