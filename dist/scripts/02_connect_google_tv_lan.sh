#!/bin/bash
# 02_connect_google_tv_lan.sh
# adb connect <IP>:5555 で Google TV にネットワーク接続。
# Google TV 側で「ネットワーク経由のデバッグ」が ON である必要がある。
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
  exit 1
fi

if [ -z "$GOOGLE_TV_IP" ]; then
  echo "GOOGLE_TV_IP を引数または環境変数で指定してください"
  echo "  例: ./scripts/02_connect_google_tv_lan.sh 192.168.1.42"
  echo "  または: GOOGLE_TV_IP=192.168.1.42 ./scripts/02_connect_google_tv_lan.sh"
  if [ "$#" -ge 1 ]; then
    GOOGLE_TV_IP="$1"
  else
    exit 1
  fi
fi

PORT="${PORT:-5555}"

echo "===== adb connect $GOOGLE_TV_IP:$PORT ====="
"$ADB" connect "$GOOGLE_TV_IP:$PORT"
result=$?
echo

echo "===== 接続後の状態 ====="
"$ADB" devices -l
echo

if [ "$result" -ne 0 ]; then
  echo "対処候補:"
  echo "  - IP アドレスが正しいか (Google TV の 設定 > ネットワーク とインターネット で確認)"
  echo "  - Google TV と Mac が同じネットワークか"
  echo "  - Google TV 設定 > システム > 開発者向けオプション > ネットワーク経由のデバッグ が ON か"
  echo "  - ポート 5555 が他で使われていないか"
  echo "  - 初回接続時は TV 画面の許可ダイアログで「許可」を選択してください"
  exit "$result"
fi

# 接続が成立しても device 状態が unauthorized の場合がある
unauth=$("$ADB" devices | grep "$GOOGLE_TV_IP" | grep -c "unauthorized")
if [ "$unauth" -gt 0 ]; then
  echo "unauthorized 状態:"
  echo "  - Google TV 画面の adb 接続許可ダイアログで「許可」を選んでください"
  echo "  - 「常に許可」のチェックを推奨"
fi
