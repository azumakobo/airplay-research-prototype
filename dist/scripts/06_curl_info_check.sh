#!/bin/bash
# 06_curl_info_check.sh
# Mac から Google TV の TCP 7000 / /info への到達性をテスト。
# 結果は OUTPUT_DIR にタイムスタンプ付きで保存。
# 並行で Android 側 logcat を採取し、Mac からの接続要求が来たか確認。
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

if [ -z "$GOOGLE_TV_IP" ]; then
  if [ "$#" -ge 1 ]; then
    GOOGLE_TV_IP="$1"
  else
    echo "GOOGLE_TV_IP を引数または環境変数で指定してください"
    echo "  例: ./scripts/06_curl_info_check.sh 192.168.1.42"
    exit 1
  fi
fi

mkdir -p "$OUTPUT_DIR"
TS=$(date +%Y%m%d_%H%M%S)
OUT_BY_IP="$OUTPUT_DIR/curl_info_ip_${TS}.log"
OUT_BY_HOSTNAME="$OUTPUT_DIR/curl_info_hostname_${TS}.log"
INFO_HEADERS_IP="$OUTPUT_DIR/curl_info_ip_${TS}.headers"
INFO_BODY_IP="$OUTPUT_DIR/curl_info_ip_${TS}.body"
INFO_HEADERS_HOST="$OUTPUT_DIR/curl_info_hostname_${TS}.headers"
INFO_BODY_HOST="$OUTPUT_DIR/curl_info_hostname_${TS}.body"
LOGCAT_OUT="$OUTPUT_DIR/logcat_during_curl_${TS}.log"

CURL_TIMEOUT="${CURL_TIMEOUT:-5}"
HOSTNAME=$(grep -oE "Android_[A-Z0-9]+\.local" "$OUTPUT_DIR"/dnssd_lookup_airplay_*.log 2>/dev/null | head -1)

# Phase 5.6: 期待ヘッダ・先頭マーカー
EXPECTED_STATUS="HTTP/1.1 200 OK"
EXPECTED_CONTENT_TYPE="application/x-apple-binary-plist"
EXPECTED_BODY_HEAD='<?xml version="1.0"'

# Android 側 logcat をクリアして取得開始
if [ -x "$ADB" ]; then
  # shellcheck disable=SC2086
  "$ADB" $TARGET logcat -c 2>/dev/null || true
fi

echo "===== 1) curl -v http://$GOOGLE_TV_IP:7000/info ====="
echo "  timeout: ${CURL_TIMEOUT}s"
echo
# verbose 全文 (旧仕様互換) は OUT_BY_IP に保存。
# Phase 5.6 では同時にヘッダとボディを別ファイルに分離して保存し、検査する。
curl -v -m "$CURL_TIMEOUT" \
  -D "$INFO_HEADERS_IP" \
  -o "$INFO_BODY_IP" \
  "http://$GOOGLE_TV_IP:7000/info" > "$OUT_BY_IP" 2>&1
ip_rc=$?
echo "  rc=$ip_rc"
echo "  verbose log → $OUT_BY_IP"
echo "  headers     → $INFO_HEADERS_IP"
echo "  body        → $INFO_BODY_IP"
echo
echo "----- response headers (IP) -----"
[ -s "$INFO_HEADERS_IP" ] && cat "$INFO_HEADERS_IP" || echo "(no headers captured)"
echo
echo "----- body first 400 bytes (IP) -----"
[ -s "$INFO_BODY_IP" ] && head -c 400 "$INFO_BODY_IP" && echo || echo "(no body captured)"
echo

if [ -n "$HOSTNAME" ]; then
  echo "===== 2) curl -v http://${HOSTNAME}:7000/info (hostname 経由) ====="
  echo
  curl -v -m "$CURL_TIMEOUT" \
    -D "$INFO_HEADERS_HOST" \
    -o "$INFO_BODY_HOST" \
    "http://${HOSTNAME}:7000/info" > "$OUT_BY_HOSTNAME" 2>&1
  host_rc=$?
  echo "  rc=$host_rc"
  echo "  verbose log → $OUT_BY_HOSTNAME"
  echo "  headers     → $INFO_HEADERS_HOST"
  echo "  body        → $INFO_BODY_HOST"
  echo
  echo "----- response headers (hostname) -----"
  [ -s "$INFO_HEADERS_HOST" ] && cat "$INFO_HEADERS_HOST" || echo "(no headers captured)"
  echo
else
  echo "(hostname 不明: dnssd_lookup_airplay_*.log がないため hostname 経由テストはスキップ)"
fi

sleep 2

if [ -x "$ADB" ]; then
  echo
  echo "===== Android 側 logcat (AirplayReceiver tag) ====="
  # shellcheck disable=SC2086
  "$ADB" $TARGET logcat -d -s AirplayReceiver:V > "$LOGCAT_OUT" 2>/dev/null || true
  if [ -s "$LOGCAT_OUT" ]; then
    grep -E "(server:|CONNECTION|AIRPLAY PROBE)" "$LOGCAT_OUT" | head -25
  else
    echo "(logcat 取得失敗、または出力なし)"
  fi
  echo
  echo "  → $LOGCAT_OUT"
fi

echo
echo "===== 結果判定 (Phase 5.6) ====="
if [ "$ip_rc" -eq 0 ]; then
  ok_status=0; ok_ctype=0; ok_clen=0; ok_body=0
  content_length=""
  if [ -s "$INFO_HEADERS_IP" ]; then
    grep -q "^$EXPECTED_STATUS" "$INFO_HEADERS_IP" && ok_status=1
    grep -qi "^Content-Type: $EXPECTED_CONTENT_TYPE" "$INFO_HEADERS_IP" && ok_ctype=1
    content_length=$(grep -i "^Content-Length:" "$INFO_HEADERS_IP" | awk '{print $2}' | tr -d '\r')
    [ -n "$content_length" ] && [ "$content_length" -gt 0 ] 2>/dev/null && ok_clen=1
  fi
  if [ -s "$INFO_BODY_IP" ]; then
    head -c 25 "$INFO_BODY_IP" | grep -q "$EXPECTED_BODY_HEAD" && ok_body=1
    body_size=$(wc -c < "$INFO_BODY_IP" | tr -d ' ')
  else
    body_size=0
  fi

  echo "  status line ($EXPECTED_STATUS)               : $([ $ok_status -eq 1 ] && echo PASS || echo FAIL)"
  echo "  Content-Type ($EXPECTED_CONTENT_TYPE) : $([ $ok_ctype -eq 1 ] && echo PASS || echo FAIL)"
  echo "  Content-Length (>0, header=${content_length:-?}, body=${body_size}B) : $([ $ok_clen -eq 1 ] && [ "$content_length" = "$body_size" ] && echo PASS || echo FAIL/MISMATCH)"
  echo "  body head ($EXPECTED_BODY_HEAD ...)         : $([ $ok_body -eq 1 ] && echo PASS || echo FAIL)"
  echo
  if [ $ok_status -eq 1 ] && [ $ok_ctype -eq 1 ] && [ $ok_clen -eq 1 ] && [ $ok_body -eq 1 ]; then
    echo "✓ Phase 5.6 /info 応答: PASS (200 + plist 本文)"
    echo "  Android 側 logcat に 'server: -> 200 plist (<N> bytes)' が出ているか §07 で裏取り"
  else
    echo "✗ Phase 5.6 期待値と不一致 — 501 が出ているなら前バージョン APK の可能性"
    echo "  → ./scripts/09_uninstall_app.sh で削除 → ./scripts/03_install_apk.sh で更新"
  fi
else
  echo "✗ IP 経由 curl が失敗 (rc=$ip_rc):"
  echo "  - rc 28: timeout → TCP インバウンド遮断 (emulator NAT、もしくは LAN 経路問題)"
  echo "  - rc 7:  Connection refused → ServerSocket が立っていない (アプリ未起動?)"
  echo "  - rc 6:  名前解決失敗 (hostname のみ、IP 直なら別問題)"
fi
