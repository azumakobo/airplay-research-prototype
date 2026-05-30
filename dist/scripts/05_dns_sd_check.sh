#!/bin/bash
# 05_dns_sd_check.sh
# Mac から dns-sd で _airplay._tcp と _raop._tcp を browse + lookup。
# 結果は OUTPUT_DIR にタイムスタンプ付きで保存。
# 破壊的操作なし。

set -u

ADB="${ADB:-$HOME/Library/Android/sdk/platform-tools/adb}"
APK_PATH="${APK_PATH:-$(cd "$(dirname "$0")/.." && pwd)/app-debug.apk}"
PACKAGE_NAME="${PACKAGE_NAME:-com.example.airplayreceiver.debug}"
MAIN_ACTIVITY="${MAIN_ACTIVITY:-com.example.airplayreceiver.MainActivity}"
GOOGLE_TV_IP="${GOOGLE_TV_IP:-}"
OUTPUT_DIR="${OUTPUT_DIR:-$(cd "$(dirname "$0")/.." && pwd)/captures}"

if ! command -v dns-sd > /dev/null 2>&1; then
  echo "NG: dns-sd が見つかりません (macOS 標準のはず)"
  exit 1
fi

mkdir -p "$OUTPUT_DIR"
TS=$(date +%Y%m%d_%H%M%S)
BROWSE_AIR="$OUTPUT_DIR/dnssd_browse_airplay_${TS}.log"
BROWSE_RAOP="$OUTPUT_DIR/dnssd_browse_raop_${TS}.log"
LOOKUP_AIR="$OUTPUT_DIR/dnssd_lookup_airplay_${TS}.log"
LOOKUP_RAOP="$OUTPUT_DIR/dnssd_lookup_raop_${TS}.log"

BROWSE_SEC="${BROWSE_SEC:-8}"
LOOKUP_SEC="${LOOKUP_SEC:-5}"

echo "===== dns-sd -B _airplay._tcp local (${BROWSE_SEC} 秒) ====="
dns-sd -B _airplay._tcp local > "$BROWSE_AIR" 2>&1 &
PID=$!
sleep "$BROWSE_SEC"
kill "$PID" 2>/dev/null
wait 2>/dev/null
cat "$BROWSE_AIR"
echo

echo "===== dns-sd -B _raop._tcp local (${BROWSE_SEC} 秒) ====="
dns-sd -B _raop._tcp local > "$BROWSE_RAOP" 2>&1 &
PID=$!
sleep "$BROWSE_SEC"
kill "$PID" 2>/dev/null
wait 2>/dev/null
cat "$BROWSE_RAOP"
echo

# AirPlayLikeReceiver-XXXX を探す
NAME=$(grep -o "AirPlayLikeReceiver-[0-9A-F]*" "$BROWSE_AIR" | head -1)
RAOP_NAME=$(grep -o "[0-9A-F]*@AirPlayLikeReceiver-[0-9A-F]*" "$BROWSE_RAOP" | head -1)

echo "==========================================="
if [ -n "$NAME" ]; then
  echo "✓ _airplay._tcp で発見: $NAME"
else
  echo "✗ _airplay._tcp で AirPlayLikeReceiver-* が見つからず"
fi
if [ -n "$RAOP_NAME" ]; then
  echo "✓ _raop._tcp   で発見: $RAOP_NAME"
else
  echo "✗ _raop._tcp で見つからず"
fi
echo "==========================================="
echo

if [ -n "$NAME" ]; then
  echo "===== dns-sd -L $NAME _airplay._tcp local (${LOOKUP_SEC} 秒) ====="
  dns-sd -L "$NAME" _airplay._tcp local > "$LOOKUP_AIR" 2>&1 &
  PID=$!
  sleep "$LOOKUP_SEC"
  kill "$PID" 2>/dev/null
  wait 2>/dev/null
  cat "$LOOKUP_AIR"
  echo
fi

if [ -n "$RAOP_NAME" ]; then
  echo "===== dns-sd -L $RAOP_NAME _raop._tcp local (${LOOKUP_SEC} 秒) ====="
  dns-sd -L "$RAOP_NAME" _raop._tcp local > "$LOOKUP_RAOP" 2>&1 &
  PID=$!
  sleep "$LOOKUP_SEC"
  kill "$PID" 2>/dev/null
  wait 2>/dev/null
  cat "$LOOKUP_RAOP"
  echo
fi

echo
echo "保存ファイル:"
echo "  $BROWSE_AIR"
echo "  $BROWSE_RAOP"
[ -n "$NAME" ] && echo "  $LOOKUP_AIR"
[ -n "$RAOP_NAME" ] && echo "  $LOOKUP_RAOP"
