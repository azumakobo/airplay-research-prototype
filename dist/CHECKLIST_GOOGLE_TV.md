# Field Test Checklist — Google TV 実機検証 (Phase 5.6)

実機到着後、上から順に消し込んでください。各ステップに対応するスクリプトを括弧内に記載。

> Phase 5.6 で `GET /info` の応答が **501 → 200 + XML plist** に変わりました。
> 検証主目的: **Mac の画面ミラーリング一覧に出るか** (出ても出なくても観測価値あり)。
> ペアリング以降は引き続き 501 で停止する設計です (`docs/limitations.md §8`)。

## 環境準備 (10 分)

- [ ] Mac と Google TV が同じ Wi-Fi / 同一サブネット
- [ ] Google TV の IP を確認 (例: `_______________`)
- [ ] Google TV の hostname (mDNS) を確認 (例: `Android_______.local`)
- [ ] Google TV の開発者向けオプション有効化 (端末情報 > ビルド番号 7 回タップ)
- [ ] **ネットワーク経由のデバッグ** ON
- [ ] Mac 環境チェック OK (`./scripts/00_check_mac_env.sh`)

## 純正 AirPlay 事前確認 (5 分)

- [ ] Mac の画面ミラーリング一覧を開く
- [ ] **Google TV 自体が純正 AirPlay 対応で出るか** 確認: `[出る / 出ない]`
- [ ] 出る場合 → 純正で先にテスト、本アプリ検証は補助

## adb 接続 + インストール + 起動 (5 分)

- [ ] `./scripts/02_connect_google_tv_lan.sh <IP>` で接続
- [ ] TV 画面の許可ダイアログを承認
- [ ] `./scripts/01_list_adb_devices.sh` で `device` 状態確認
- [ ] `./scripts/03_install_apk.sh` で Success
- [ ] `./scripts/04_launch_app.sh` でアプリ起動
- [ ] logcat に `discovery[airplay]: REGISTERED` 確認
- [ ] logcat に `discovery[raop]: REGISTERED` 確認
- [ ] logcat に `server: LISTENING on port 7000` 確認

## mDNS 発見テスト (3 分)

- [ ] `./scripts/05_dns_sd_check.sh` 実行
- [ ] `_airplay._tcp` の Browse 結果に `AirPlayLikeReceiver-XXXX` 出現: `[出る / 出ない]`
- [ ] `_raop._tcp` の Browse 結果に対応 service 出現: `[出る / 出ない]`
- [ ] TXT records の lookup で `features=0x4A7FFFF7,0xE` `flags=0x44` `pk=...` 確認

## TCP 到達テスト + /info 応答内容 (5 分、Phase 5.6 の差)

- [ ] `./scripts/06_curl_info_check.sh <IP>` で curl 実行
- [ ] IP 直 curl: 期待 = **HTTP/1.1 200 OK** + `application/x-apple-binary-plist` + XML plist 本文
- [ ] `Server: AirPlayLikeReceiver/0.5.0-phase5.6` ヘッダ確認
- [ ] (任意) `plutil -p captures/curl_info_ip_*.log` で plist パース成功 (curl 出力は raw 混じりのため、必要なら `curl -o /tmp/info.bin` で本文だけ取り直して `plutil -p` する)
- [ ] Android logcat に `server: CONNECTION from <Mac IP>` 出現: `[出る / 出ない]`
- [ ] `server: AIRPLAY PROBE DETECTED: GET /info` 出現: `[出る / 出ない]`
- [ ] `server: -> 200 plist (<N> bytes)` 出現: `[出る / 出ない]`

## Mac 画面ミラーリング一覧表示 (Phase 5.6 本番、5 分)

- [ ] (任意) `sudo killall -HUP mDNSResponder` で Mac mDNS キャッシュをクリア
- [ ] メニューバー > コントロールセンター > 画面ミラーリング を開く
- [ ] `AirPlayLikeReceiver-XXXX` が候補に出現: `[出る / 出ない]`

### 出た場合

- [ ] クリック前に別ターミナルで `adb logcat -s AirplayReceiver:V` を継続採取開始
- [ ] `./scripts/08_take_screenshot.sh before_select` で事前 screencap
- [ ] 候補をクリック
- [ ] logcat に来た HTTP/RTSP メソッド・パス・ヘッダを記録:
  - `_______________________________________`
- [ ] Mac 側で「ペアリングが必要」「失敗」等のエラー表示が出る (Phase 5.6 のスコープなので正常動作、`pair-setup` は 501)
- [ ] `./scripts/07_capture_logcat.sh self` で保存

### 出ない場合

- [ ] 9 トラブルシュート §9.2 を確認 (mDNSResponder キャッシュクリア、Mac AirPlay 受信機設定)
- [ ] curl /info が通っているなら、features bit の試行を検討 (要再ビルド)
- [ ] 現状の `AirPlayLikeReceiver-XXXX` の TXT 値を `captures/dnssd_lookup_*.log` から記録

## 既存機能の実機確認 (15 分)

- [ ] アプリ起動時のタイトル「AirPlay-like Receiver」表示
- [ ] 状態欄: `State = Playing` 表示 (緑)
- [ ] 状態欄: `再生解像度 = 3840x1714` 表示 (Tears of Steel 4K)
- [ ] 状態欄: `Decoder = OMX.qcom.video.decoder.avc` 等 (端末固有) 表示
- [ ] 状態欄: `Dropped frames` の値 (0 が理想、増えていく場合は端末性能)
- [ ] 状態欄: `Buffer health` の値 (>1000ms)
- [ ] Codec / 4K Support 欄: `H.264 4K/30 = Supported` 表示
- [ ] Codec / 4K Support 欄: `HEVC 4K/30 = Supported / Not supported / Unknown` 表示
- [ ] Codec / 4K Support 欄: `LowLatency = Supported / Not supported` 表示
- [ ] AirPlay Receiver 欄: `Discovery = Advertising` 表示
- [ ] AirPlay Receiver 欄: `Server = Listening` 表示
- [ ] リモコン MENU で overlay ON/OFF 切替動作確認
- [ ] リモコン DPAD_RIGHT で focus が log_panel に移動、青枠視認
- [ ] リモコン DPAD_LEFT で focus が detail_scroll に戻る、青枠視認

## 10 分連続再生 (P2-T5 実機確定、30 分テスト時のみ)

- [ ] 0 分時点 screencap: `./scripts/08_take_screenshot.sh playback_t00`
- [ ] 5 分時点 screencap: `./scripts/08_take_screenshot.sh playback_t05`
- [ ] 10 分時点 screencap: `./scripts/08_take_screenshot.sh playback_t10`
- [ ] 10 分間で `Dropped frames` の累積を記録 (実機 hw decoder で 0 を目指す)
- [ ] FATAL EXCEPTION 0 確認: `./scripts/07_capture_logcat.sh crash`

## 結果まとめ (5 分)

- [ ] `./scripts/10_collect_test_bundle.sh` で bundle 作成
- [ ] 生成された `dist/test_bundle_YYYYMMDD_HHMMSS.tar.gz` を共有

---

## 検証分岐 (出る/出ないで次の手が決まる)

| 観察 | 次の手 |
|---|---|
| 純正 AirPlay で Google TV が出る | 本アプリ不要、純正でテスト |
| dns-sd で出る、画面一覧で出ない、curl /info で 200 plist が返る | Content-Type を `application/xml` に変更 → 反応なければ bplist 化 (別 PR) |
| dns-sd で出る、画面一覧で出ない、curl で 501 が返る | APK が前バージョン (Phase 5.5) の可能性 → `./scripts/03_install_apk.sh` で更新 |
| dns-sd で出る、curl timeout | LAN / firewall 問題、別ルーターで試行 |
| dns-sd でも出ない | 同一 LAN 確認、client isolation 確認 |
| 画面一覧に出る、接続でペアリング要求 | リクエスト内容を Phase 6 のインプットとして記録 |
| 接続要求が `POST /pair-setup` で来る | Curve25519/SRP-6a 必要、本プロジェクトでは対応不能 (記録のみ) |
| 既存機能が壊れている | FATAL ログ採取 → 修正のための bundle 共有 |

---

## Phase 6 (本格 AirPlay receiver) に進む判断条件

実機で**以下のすべて**が確認されたら Phase 6 の法務評価に進める:

- [ ] dns-sd で発見できる (mDNS layer OK)
- [ ] Mac から curl で TCP 到達 (TCP inbound OK)
- [ ] Mac 画面ミラーリング一覧に出る (Apple 判定通過)
- [ ] クリックで接続要求が実際に来る (probe 受信 OK)
- [ ] 接続要求の内容が `POST /pair-setup` 等の認証系であることを確認 (ペアリングの壁を実物で確認)
- [ ] 既存機能 (4K UI / 再生 / CodecProbe) が壊れていない

これらが揃わない場合、**Phase 6 の本格実装着手前に再評価**が必要 (シナリオによっては Phase 6 自体を保留)。
