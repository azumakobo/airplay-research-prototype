# Field Test Package — 実機 Google TV 検証手順

このパッケージは Phase 5.6 の成果物です (前 Phase 5.5 の APK は本ファイルで置き換え)。**実機 Google TV (または Android TV) を Mac と同じ Wi-Fi/LAN に接続し、AirPlay receiver 候補として認識されるか、そして既存の 4K UI / 1080p+4K 再生 / CodecProbe 機能が壊れていないか**を短時間で検証することを目的とします。

> **重要 (スコープ確認)**:
> - 本パッケージは **検証用** であり、Apple 公式 AirPlay 互換を名乗りません。
> - **認証 (Curve25519 / SRP-6a / MFi) / 暗号化 (ChaCha20-Poly1305) / DRM 解除は実装しません**。
> - Mac の画面ミラーリング一覧に表示されても、選択後に「ペアリング失敗」となるのが正常動作です。`POST /pair-setup` / `POST /fp-setup` 等は引き続き 501 を返します。
> - 詳細は `../docs/limitations.md` §8、設計は `../docs/airplay_info_response_plan.md` 参照。

## Phase 5.6 で変わった点

- `GET /info` の応答が **501 Not Implemented → 200 OK + XML plist** に変更。
- Content-Type は `application/x-apple-binary-plist` (本文は XML plist、第一段試行)。
- 含まれる主要キー: `deviceid` / `features` / `flags` / `statusFlags` / `model` / `name` / `pi` / `pk` (data, base64 32 bytes) / `protovers` / `srcvers` / `vv` / `audioFormats` / `displays`。
- mDNS TXT と /info plist の `pk` は同一 (起動毎ランダム)。
- バージョン文字列: `0.5.0-phase5` → `0.5.0-phase5.6` (TXT `srcvers` と HTTP `Server:` ヘッダ)。
- **評価対象**: Mac の画面ミラーリング一覧に `AirPlayLikeReceiver-XXXX` が**出るかどうか**。出ても出なくても観測価値あり (反証可能な実験)。
- 既存の `_airplay._tcp` / `_raop._tcp` 広告、4K UI、再生、CodecProbe は維持。

---

## 0. パッケージ構成

```
dist/
├── app-debug.apk                # インストール対象 APK (約 6.7 MB)
├── README_FIELD_TEST.md         # 本ドキュメント
├── CHECKLIST_GOOGLE_TV.md       # 短縮版チェックリスト
├── scripts/
│   ├── 00_check_mac_env.sh       # Mac 環境チェック
│   ├── 01_list_adb_devices.sh    # adb 接続状態
│   ├── 02_connect_google_tv_lan.sh  # adb connect <IP>:5555
│   ├── 03_install_apk.sh         # APK インストール
│   ├── 04_launch_app.sh          # アプリ起動
│   ├── 05_dns_sd_check.sh        # Mac から dns-sd 発見テスト
│   ├── 06_curl_info_check.sh     # Mac から /info への TCP 到達テスト
│   ├── 07_capture_logcat.sh      # logcat 採取
│   ├── 08_take_screenshot.sh     # スクリーンショット
│   ├── 09_uninstall_app.sh       # アンインストール (確認プロンプト付き)
│   └── 10_collect_test_bundle.sh # captures/ を tar.gz にまとめる
└── captures/                    # 実行結果 (ログ、スクショ) の保存先
```

### スクリプトの共通変数 (環境変数で上書き可)

| 変数 | デフォルト |
|---|---|
| `ADB` | `$HOME/Library/Android/sdk/platform-tools/adb` |
| `APK_PATH` | `dist/app-debug.apk` |
| `PACKAGE_NAME` | `com.example.airplayreceiver.debug` |
| `MAIN_ACTIVITY` | `com.example.airplayreceiver.MainActivity` |
| `GOOGLE_TV_IP` | (未設定、引数または環境変数で指定) |
| `OUTPUT_DIR` | `dist/captures` |

---

## 1. 最初に確認すること (10 分)

### 1.1 Mac と Google TV のネットワーク

- [ ] **Mac と Google TV が同じ Wi-Fi (SSID) または同じ LAN セグメントにいる**
- [ ] Mac の IP: `ifconfig | grep 'inet ' | grep -v 127`
- [ ] Google TV の IP: Google TV 画面で 設定 > ネットワーク とインターネット > 接続中のネットワーク を選択 → IP を控える (例: `192.168.1.42`)
- [ ] 双方が **NAT を挟んでいない** (Mac と Google TV が同一サブネット `/24` 等)。VPN 経由・社内 VLAN 越えは mDNS が届かないことがある

### 1.2 Google TV の開発者向け設定

1. Google TV: **設定 > システム > 端末情報** を開く
2. **Android TV OS ビルド** (または「ビルド番号」) を**連続 7 回タップ**
3. 「開発者になりました」のトーストが出たら戻る
4. **設定 > システム > 開発者向けオプション** が出現
5. その中の **ネットワーク経由のデバッグ** を **ON**
6. (USB 経由なら) **USB デバッグ** を **ON**

### 1.3 Mac 側の事前チェック

```bash
cd dist/
./scripts/00_check_mac_env.sh
```

`adb` / `dns-sd` / `curl` / APK の存在を確認します。NG が出たら対処案内が出ます。

---

## 2. 純正 AirPlay 確認 (5 分、最重要)

**本アプリを入れる前に、Google TV 自体が純正 AirPlay 対応かを確認**してください。Google TV の一部モデル (Sony Bravia 等) は組み込みで AirPlay 2 receiver を持ち、その場合は本アプリ不要です。

1. Mac のメニューバー右上 → コントロールセンター → **画面ミラーリング** を開く
2. **Google TV 自体の名前** (例: `<部屋名>のSony BRAVIA`) が候補に出るか確認
3. **出る場合**: まず純正機能を使ってミラーリングを試す。本アプリは検証不要かもしれません。
4. **出ない場合**: 本アプリで AirPlay receiver 候補を増やす検証に進む (§3 以降)。

> 純正 AirPlay 対応モデル例 (2026 時点): Sony Bravia (X80K 以降の一部)、LG WebOS は別系統、Chromecast with Google TV 4K は**非対応** など。型番別の対応は公式サイトで都度確認。

---

## 3. APK インストール (5 分)

### 3.1 adb 接続

```bash
# Google TV の IP を控えてから:
./scripts/02_connect_google_tv_lan.sh 192.168.1.42
```

初回は Google TV 画面に「USB デバッグを許可しますか?」ダイアログが出るので **許可** を選択。「常に許可」のチェックを推奨。

### 3.2 接続確認

```bash
./scripts/01_list_adb_devices.sh
```

`device` 状態で 1 台 (またはそれ以上) 表示されれば OK。`unauthorized` なら §3.1 のダイアログ許可を再確認。

### 3.3 APK インストール

```bash
./scripts/03_install_apk.sh
```

`Success` が出ればインストール完了。

### 3.4 アプリ起動

```bash
./scripts/04_launch_app.sh
```

8 秒待機後に自前ログを表示します。`discovery[airplay]: REGISTERED` と `discovery[raop]: REGISTERED` と `server: LISTENING on port 7000` が出ていれば動作中。

---

## 4. AirPlay discovery 確認 (3 分)

```bash
./scripts/05_dns_sd_check.sh
```

このスクリプトは以下を 8 秒間 browse + 5 秒間 lookup します:

- `dns-sd -B _airplay._tcp local`
- `dns-sd -B _raop._tcp local`
- `dns-sd -L AirPlayLikeReceiver-XXXX _airplay._tcp local`
- `dns-sd -L XXXXXXXXXXXX@AirPlayLikeReceiver-XXXX _raop._tcp local`

**期待結果**:
- `AirPlayLikeReceiver-XXXX` (XXXX は実機 MAC 末尾 2 バイト) が、本物の Apple TV / Mac と並んで `_airplay._tcp` の Browse 結果に出る
- TXT records が公告される: `features=0x4A7FFFF7,0xE` `flags=0x44` `pk=...64hex` `vv=2` `acl=0` ...

ログは `captures/dnssd_*.log` に保存。

---

## 5. TCP 到達確認 (5 分、emulator では失敗、実機での本番)

```bash
./scripts/06_curl_info_check.sh 192.168.1.42
```

このスクリプトは以下を試みます:

1. `curl -v http://192.168.1.42:7000/info` (IP 直)
2. `curl -v http://Android_XXXXX.local:7000/info` (hostname 経由)
3. 並行で `adb logcat -d -s AirplayReceiver:V` を採取

**期待結果**:
- (1) IP 直の curl が **HTTP/1.1 501 Not Implemented** を返す (応答が来れば TCP 到達 OK)
- Android 側 logcat に `server: CONNECTION from <Mac IP>:<port>` および `server: [0] GET /info HTTP/1.1` が出る
- もし Mac/curl が `/info` を投げているなら、`server: >>>>>> AIRPLAY PROBE DETECTED: GET /info <<<<<<` のマーカーが出る

**エラー時**:
- `timeout` → Google TV の Wi-Fi 設定、ルーターの client isolation、Mac / Google TV の firewall を疑う
- `Connection refused` → アプリ未起動。`./scripts/04_launch_app.sh` を再実行

---

## 6. Mac 画面ミラーリング一覧確認 (5 分、Phase 5.5 本番)

1. Mac で **コントロールセンター > 画面ミラーリング** を開く
2. `AirPlayLikeReceiver-XXXX` が候補に出るか目視確認
3. **出ない場合の対処**:
   - `sudo killall -HUP mDNSResponder` で Mac の DNS-SD キャッシュをクリア (sudo password 入力)
   - 開き直して再確認
   - それでも出ない場合 → §9 トラブルシュート

### 6.1 一覧に出た場合: 接続要求のログ取得

クリック**前に** logcat 採取を別ターミナルで開始:

```bash
# ターミナル A (継続実行):
ADB=$HOME/Library/Android/sdk/platform-tools/adb
$ADB logcat -c
$ADB logcat -s AirplayReceiver:V

# ターミナル B で:
./scripts/08_take_screenshot.sh before_select
```

その後 Mac 側で候補をクリック。

クリック後の Android logcat に以下が出る想定:
```
server: CONNECTION from <Mac IP>:<port>
server:   [0] GET /info HTTP/1.1
server:   [1] Host: ...
server:   [2] User-Agent: AirPlay/...
server: >>>>>> AIRPLAY PROBE DETECTED: GET /info <<<<<<
```

その後、Mac は**ペアリング要求** (`POST /pair-setup` / `POST /pair-pin-start`) を投げてくる可能性。本アプリは応答不能なので、Mac 側でエラーになるのが正常動作です (Phase 5.5 のスコープ)。

ターミナル A の logcat を保存:
```bash
./scripts/07_capture_logcat.sh self
```

---

## 7. 既存アプリ機能の実機確認 (10〜15 分)

実機でも Phase 1〜4 の機能が壊れていないことを確認します。

| 項目 | 確認方法 | 期待結果 |
|---|---|---|
| 4K UI 表示 | アプリ起動 → タイトル「AirPlay-like Receiver」と状態欄が見える | レイアウト崩れなし |
| 1920×1080 表示 | (もし実機が 1080p 端末なら) UI が崩れない | OK |
| 3840×2160 表示 | (もし実機が 4K TV なら) UI が大きく表示される | OK |
| Tears of Steel 4K 再生 | 起動時に自動再生 (URL: `https://download.blender.org/demo/movies/ToS/tearsofsteel_4k.mov`) | `videoSize=3840x1714` 表示、Playing 状態 |
| 1080p fallback | 4K で PlayerError が出たら自動 fallback | Sintel trailer 再生に切替 |
| CodecProbe | アプリ起動時に実行 | `H.264 4K/30`, `HEVC 4K/30`, `H.264 4K/60`, `HEVC 4K/60`, `LowLatency` の判定が UI と logcat に出る |
| overlay ON/OFF | リモコンで MENU キー (TV リモコンに無い場合は `adb shell input keyevent 82`) | PlayerView 全幅 ⇄ 通常 |
| focus 移動 | DPAD_LEFT / DPAD_RIGHT | detail_scroll ⇄ log_panel の focus 切替、青枠視認 |

実機の logcat と screencap を採取:
```bash
./scripts/08_take_screenshot.sh phase1to4_check
./scripts/07_capture_logcat.sh self
```

---

## 8. 実機テストの短縮版

### 8.1 5 分テスト (最小限の起動確認)

```
1. ./scripts/00_check_mac_env.sh
2. ./scripts/02_connect_google_tv_lan.sh <IP>
3. ./scripts/03_install_apk.sh
4. ./scripts/04_launch_app.sh
5. ./scripts/05_dns_sd_check.sh
6. Mac で画面ミラーリング一覧を目視
7. ./scripts/08_take_screenshot.sh five_min
8. ./scripts/07_capture_logcat.sh self
9. ./scripts/10_collect_test_bundle.sh
```

### 8.2 15 分テスト (TCP 到達 + 接続要求観察)

5 分テスト + 以下:
```
10. ./scripts/06_curl_info_check.sh <IP>
11. (一覧に出れば) クリック → logcat 別ターミナルで観察
12. ./scripts/07_capture_logcat.sh all     # 全タグでクラッシュ確認
13. ./scripts/10_collect_test_bundle.sh
```

### 8.3 30 分テスト (10 分再生 + 各機能ループ)

15 分テスト + 以下:
```
14. アプリを 10 分以上動作させ続け、状態欄 (Dropped frames / Buffer health) を 5 分間隔で screencap
    - ./scripts/08_take_screenshot.sh playback_t05min
    - ./scripts/08_take_screenshot.sh playback_t10min
15. overlay ON/OFF を 3 回ずつ繰り返してクラッシュ確認
16. ./scripts/07_capture_logcat.sh crash   # FATAL EXCEPTION の有無
17. ./scripts/10_collect_test_bundle.sh
```

---

## 9. トラブルシュート

### 9.1 adb 系

| 症状 | 原因候補 | 対処 |
|---|---|---|
| `adb: unauthorized` | TV 画面で許可ダイアログを承認していない | TV 画面の許可ダイアログで「常に許可」 |
| `adb connect` がタイムアウト | TV が同一 LAN にいない / ネットワーク経由デバッグ未有効 | §1.2 を再確認 / `ping <TV IP>` で疎通確認 |
| `Install failed` | 既存の別署名 APK / ストレージ不足 | `./scripts/09_uninstall_app.sh` で削除後に再 install / TV のストレージを確認 |
| `device offline` | adb キャッシュ古い | `adb kill-server && adb start-server` でリセット |

### 9.2 mDNS / dns-sd 系

| 症状 | 原因候補 | 対処 |
|---|---|---|
| dns-sd で見える、画面ミラーリング一覧に出ない | TXT records 値 / Apple 側判定 / mDNSResponder キャッシュ | `sudo killall -HUP mDNSResponder` 後に一覧を開き直す |
| dns-sd でも見えない | mDNS が LAN に届いていない / Wi-Fi client isolation / VLAN 分離 | ルーターの client isolation / multicast 設定を確認 |
| **iPhone では見えるが Mac では見えない** | Mac の AirPlay 検出フィルター | システム設定 > 一般 > AirDrop と Handoff > AirPlay 受信機 を ON、許可対象を「全員」に |

### 9.3 TCP 到達系

| 症状 | 原因候補 | 対処 |
|---|---|---|
| `curl /info` timeout | 別マシン経路 / Mac か TV の firewall / TV 側 SeLinux | 同一 LAN を再確認、TV を再起動して再試行 |
| curl 通る、画面一覧に出ない | TXT records の features bit 不整合 / Mac 側 AirPlay 検出ロジック | features 値の試行: `0x4A7FFFF7,0xE` ↔ `0x5A7FFFF7,0x1E` ↔ `0x527FFFF7` 等を本アプリで切替 (要再ビルド) |
| 接続要求は来るが 501 で止まる | Phase 5.5 のスコープ (応答不能) | 想定動作。Phase 6 (本格応答実装) はまだ着手しない |

### 9.4 アプリ動作系

| 症状 | 原因候補 | 対処 |
|---|---|---|
| アプリが落ちる | FATAL EXCEPTION | `./scripts/07_capture_logcat.sh crash` で詳細採取 |
| 動画が再生されない | URL 不通 / 端末コーデック非対応 / 帯域不足 | logcat の `playerError` 確認、fallback 動作確認 |
| overlay 切替できない | リモコンに MENU キーがない | `adb shell input keyevent 82` で代用 |
| focus 移動が止まる | ScrollView 内部スクロール末端 | 反対方向に DPAD で戻す |

### 9.5 ログのまとめ送付

```bash
./scripts/10_collect_test_bundle.sh
# → dist/test_bundle_YYYYMMDD_HHMMSS.tar.gz が生成
```

---

## 10. 検証完了後

```bash
./scripts/09_uninstall_app.sh
```

(任意) アプリを削除します。データも消えますが本アプリにユーザーデータは保存しません。

---

## 参考

- 本プロジェクトのスコープ: `../README.md`
- アーキテクチャ: `../docs/architecture.md`
- 制約事項 (重要): `../docs/limitations.md`
- テスト計画: `../docs/test_plan.md`
- 過去のテスト結果: `../docs/test_log.md`
