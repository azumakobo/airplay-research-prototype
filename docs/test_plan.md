# Test Plan / テスト計画

各フェーズで満たすべきテスト項目、判定基準、記録方法を定義する。
実施結果は [test_log.md](test_log.md) に記録する。

---

## 共通: テスト記録の単位

各テスト 1 件につき、最低限以下を `test_log.md` に記録する：

- 実施日時
- 実施環境（エミュレータ AVD 名 / 実機モデル名）
- Android OS バージョン
- アプリのコミットハッシュ（または日付）
- テスト項目 ID
- 判定結果: Pass / Fail / Partial / N/A
- 観察事項（自由記述）
- スクリーンショット / 動画 / ログファイルへのパス（あれば）

---

## Phase 1: 4K 対応 UI の最小実装

### P1-T1. 起動確認
| 項目 | 内容 |
|---|---|
| 目的 | アプリが Android TV エミュレータ上で起動し、ホーム画面が表示される。 |
| 手順 | (1) AVD を起動 (2) アプリを `adb install` (3) ランチャーから起動 |
| 判定 | クラッシュせずに状態 `Idle` が表示される。 |

### P1-T2. 解像度別レイアウト確認
| 項目 | 内容 |
|---|---|
| 目的 | 1920×1080 と 3840×2160 の両方でレイアウトが崩れない。 |
| 手順 | (1) 1080p AVD で起動・全項目表示確認 (2) 4K AVD で同じ確認 |
| 判定 | テキスト切れ、画面外はみ出し、要素重なりがない。 |

### P1-T3. 状態項目の表示
| 項目 | 内容 |
|---|---|
| 目的 | architecture.md §4 の項目が全て表示される。 |
| 手順 | UI を目視確認。 |
| 判定 | アプリ名 / 状態 / 表示解像度 / 画面密度 / 端末名 / IP / 再生解像度 / フレームレート / 遅延欄 / ログエリアが表示される（値が空欄でもよい）。 |

### P1-T4. リモコンフォーカス移動
| 項目 | 内容 |
|---|---|
| 目的 | D-pad で全てのフォーカス可能要素を辿れる。 |
| 手順 | エミュレータの方向キーで上下左右に移動。 |
| 判定 | 行き止まりや無限ループがない。フォーカス枠が視認できる。 |

### P1-T5. 4K 文字視認性（参考、実機推奨）
| 項目 | 内容 |
|---|---|
| 目的 | 4K テレビ視聴距離で文字が読める想定の最小サイズを満たす。 |
| 手順 | 4K AVD でホスト 100% 表示し、画面と目を約 60cm 離して読めるか確認（実機 2m 視聴の代用、参考値）。 |
| 判定 | 通常テキスト 20sp、ステータス 24sp、見出し 32sp 以上で破綻がない。 |
| 備考 | エミュレータでは参考値。実機到着後に再評価する。 |

### P1-T6. オーバースキャン余白
| 項目 | 内容 |
|---|---|
| 目的 | 画面端 5% に重要情報を置いていない。 |
| 手順 | レイアウト目視。 |
| 判定 | 上下左右に Safe area 余白がある。 |

---

## Phase 2: 1080p 動画再生

### P2-T1. ローカル動画の 1080p/30fps 再生
| 項目 | 内容 |
|---|---|
| 目的 | 1080p/30fps の H.264 動画を再生できる。 |
| 手順 | サンプル動画を assets または adb push し、ExoPlayer で再生。 |
| 判定 | 再生開始 → 終了までエラーなし。dropped frames が極小。 |

### P2-T2. URL 動画の 1080p/30fps 再生
| 項目 | 内容 |
|---|---|
| 目的 | HTTP(S) URL 経由で 1080p/30fps を再生できる。 |
| 手順 | 公開サンプル URL を指定して再生。 |
| 判定 | バッファリング起点を除き安定再生。 |

### P2-T3. 1080p/60fps 再生
| 項目 | 内容 |
|---|---|
| 目的 | 1080p/60fps を再生できる。 |
| 手順 | 1080p/60fps サンプルで P2-T1 と同手順。 |
| 判定 | dropped frames が記録される場合、その値をログに残す。 |

### P2-T4. 再生中の状態表示
| 項目 | 内容 |
|---|---|
| 目的 | 再生中に以下が UI に表示される: 入力解像度 / デコード方式 / フレームレート / dropped frames / buffer health / playback state / error log。 |
| 手順 | 再生中に値を目視確認。 |
| 判定 | 全項目に値が入る。 |

### P2-T5. 10 分連続再生チェックリスト
10 分以上連続再生し、以下を観察する。

- [ ] エラー発生なし
- [ ] dropped frames の総数（記録）
- [ ] buffer health の最小値（記録）
- [ ] 映像と音声の同期ずれを感じない
- [ ] UI ログ表示が更新され続けている
- [ ] アプリのメモリ使用量が増え続けていない（Android Studio Profiler で確認）
- [ ] エミュレータの場合: ホスト CPU 使用率が暴走していない

---

## Phase 3: 4K UI × 1080p 映像の安定化

### P3-T1. 4K テレビ表示での 1080p アップスケール
| 項目 | 内容 |
|---|---|
| 目的 | 4K 表示上で 1080p 映像が拡大されて表示され、UI が崩れない。 |
| 手順 | 4K AVD で 1080p 動画再生。 |
| 判定 | 映像のアスペクト比が維持され、UI 要素と映像表示領域が重ならない（または半透明オーバーレイとして意図通り）。 |

### P3-T2. オーバーレイ ON/OFF 切り替え
| 項目 | 内容 |
|---|---|
| 目的 | リモコン操作で UI オーバーレイの表示切替ができる。 |
| 手順 | 指定ボタンで toggle。 |
| 判定 | 切替時に映像が止まらない / フリーズしない。 |

### P3-T3. 10 分以上の安定再生（4K UI × 1080p 映像）
- P2-T5 と同様のチェックリストを 4K UI 上で実施。

---

## Phase 4: 4K/30fps 映像検証 + CodecCapabilities Probe

### P4-T1. CodecCapabilities 列挙

| 項目 | 内容 |
|---|---|
| 目的 | 端末上の video decoder を全列挙し、各 codec の能力をログとして取得する。 |
| 実装 | `com.example.airplayreceiver.codec.CodecProbe`。`MediaCodecList(REGULAR_CODECS).codecInfos` を全 iterate。 |
| 手順 | アプリ起動時に 1 回だけ実行。結果を UI (Codec / 4K Support 欄) + logcat に出力。 |
| 判定 | 以下が記録できる:<br>- `video/avc` / `video/hevc` の decoder 名<br>- `isHardwareAccelerated` / `isSoftwareOnly` (API 29+)<br>- 4K (3840×2160) `areSizeAndRateSupported(30.0)` の結果<br>- 4K (3840×2160) `areSizeAndRateSupported(60.0)` の結果<br>- `FEATURE_LowLatency` の対応有無 (API 30+)<br>- supportedWidths / supportedHeights の最大値 |
| エラー処理 | 例外時は Tri.UNKNOWN として返す。クラッシュさせない。 |

### P4-T2. H.264 4K/30fps 対応判定

| 項目 | 内容 |
|---|---|
| 目的 | 端末が `video/avc` で 4K@30 をデコード可能と申告するか確認する。 |
| 手順 | P4-T1 結果の `avc4k30` を確認。UI の `H.264 4K/30` 欄に Supported/Not supported/Unknown が表示される。 |
| 判定 | UI 値が 3 状態のいずれかで表示され、logcat にも該当 codec の `4K30=true/false` が記録されること。 |
| 注記 | エミュレータでは software decoder の能力が表示される。実機では hardware decoder ベースで再評価。 |

### P4-T3. HEVC 4K/30fps 対応判定

| 項目 | 内容 |
|---|---|
| 目的 | 端末が `video/hevc` で 4K@30 をデコード可能と申告するか確認する。 |
| 手順 | P4-T1 結果の `hevc4k30` を確認。UI の `HEVC 4K/30` 欄を確認。 |
| 判定 | P4-T2 と同様。HEVC 非対応端末では Not supported / Unknown が表示されること。 |

### P4-T4. LowLatency feature 判定

| 項目 | 内容 |
|---|---|
| 目的 | API 30+ で `FEATURE_LowLatency` を申告する decoder の有無を確認する。 |
| 手順 | P4-T1 結果の `lowLatency` を確認。UI の `LowLatency` 欄を確認。 |
| 判定 | Supported / Not supported / Unknown のいずれか。API 30 未満では常に Not supported (実装上の挙動)。 |

### P4-T5. 4K/30 URL 動画再生試行

| 項目 | 内容 |
|---|---|
| 目的 | 4K H.264 動画を URL から実際に再生できるか試行する。 |
| 手順 | 起動時 `TEST_VIDEO_4K30_URL` で再生試行。Buffering → Ready → Playing の遷移と `videoSize=...` ログを確認。 |
| 判定 | (a) **Pass**: Playing 状態到達 + 映像表示。 (b) **Fail (allowed)**: PlayerError → fallback URL (1080p) に自動切替して 1080p で再生継続。 |
| 注記 | エミュレータでの再生成功 / 失敗は**確定判断しない** (software decoder + ホスト性能依存)。実機で再評価。 |

### P4-T6. 実機 Google TV で再評価する項目

実機到着時に必ず再評価する項目を `docs/test_log.md` に整理する。最低限以下:

1. `CodecProbe` の出力 (実機の hardware decoder ベース)
2. `H.264 4K/30` / `HEVC 4K/30` の実 UI 値
3. `LowLatency` の対応 (実機が API 30+ なら確認)
4. 4K URL 動画の実再生 (Pass/Fail/Conditional Pass、dropped frames、buffer health、発熱)
5. 4K/60 の参考評価 (Phase 5 の準備)
6. 1080p 10 分連続再生の再実測 (Phase 2 の Conditional Pass を実機で確定)
7. 視聴距離での文字視認性 (Phase 1 の P1-T5 を実機で完了)
8. オーバースキャンによる Safe area 余白の妥当性

### P4-T7. 端末別記録

端末 1 件につき以下のセクションを `test_log.md` に追加する：

```
### 端末: <モデル名>
- メーカー / モデル:
- Android バージョン / API レベル:
- 4K H.264 対応 (CodecCapabilities):
- 4K HEVC 対応 (CodecCapabilities):
- FEATURE_LowLatency 対応:
- 4K/30fps H.264 10 分再生可否:
- 4K/30fps HEVC 10 分再生可否:
- dropped frames (H.264):
- dropped frames (HEVC):
- 発熱 (体感 / 計測):
- 音声同期:
- 遅延 (測定方法と値):
- 備考:
```

---

## Phase 5: AirPlay Receiver Discovery / 接続検証

**目的**: Mac の純正「画面ミラーリング / AirPlay」一覧から、本アプリが受信先として見えるかを検証する。Phase 5 のゴールは「Discovery が動作 + 接続要求のログ取得」まで。映像復号 / 認証 / 暗号化は対象外 ([limitations.md](limitations.md) §8 参照)。

### P5-T1. mDNS 広告開始 (Discovery)

| 項目 | 内容 |
|---|---|
| 目的 | アプリ起動時に `AirPlayDiscoveryController` が NsdManager で `_airplay._tcp` を port 7000 で広告開始する。 |
| 手順 | アプリ起動 → logcat で `discovery: REGISTERED name='...' type='_airplay._tcp.' port=7000` を確認 |
| 判定 | (a) **Pass**: logcat に REGISTERED + UI の Discovery 欄 = `Advertising` (b) **Fail**: REGISTERED 出ず or UI = `Error` |

### P5-T2. Mac 側 dns-sd から発見

| 項目 | 内容 |
|---|---|
| 目的 | ホスト Mac (同一 Wi-Fi 上の実機 Google TV) で `dns-sd -B _airplay._tcp` を実行し、本アプリの service name が発見されること |
| 手順 | (1) **実機 Google TV** をホスト Mac と同一 Wi-Fi に接続 (2) アプリ起動 (3) ホスト Mac ターミナルで `dns-sd -B _airplay._tcp` を 10 秒程度実行 (4) `Add` 行に `AirPlayLikeReceiver-*` が出るか確認 |
| 判定 | (a) **Pass**: Mac で発見 (b) **Conditional**: emulator 環境で見えないのは仕様 (NAT 配下) として記録 (c) **Fail**: 実機環境で 60 秒以内に見えない |

### P5-T3. Mac の画面ミラーリング一覧に表示

| 項目 | 内容 |
|---|---|
| 目的 | Mac のメニューバー > コントロールセンター > 画面ミラーリング に本アプリが候補として出る |
| 手順 | P5-T2 と同じ条件で、Mac の AirPlay 一覧を開く |
| 判定 | (a) **Pass**: 候補に表示 (b) **Conditional**: 表示されない場合、原因候補を整理 (TXT records の features 値、AirPlay 2 必須属性の不足、Mac 側のサーバー要件 mismatch) |

### P5-T4. 接続要求のログ取得

| 項目 | 内容 |
|---|---|
| 目的 | Mac から接続要求 (HTTP/RTSP リクエスト) が到来した場合、メソッド / パス / ヘッダを logcat に記録できる |
| 手順 | (1) P5-T3 で一覧に表示後、選択 (2) または別途 `curl -v http://<receiver-ip>:7000/` でテスト (3) logcat で `server: CONNECTION from ...` と `server:   [0] GET / HTTP/1.1` 等を確認 |
| 判定 | (a) **Pass**: メソッド / パス / ヘッダがログに出る (b) **Conditional**: 接続そのものが届かないが、curl では届く場合は AirPlay 認証段階の壁 |

### P5-T5. 接続失敗時の安全なエラー処理

| 項目 | 内容 |
|---|---|
| 目的 | ServerSocket bind 失敗 / 接続中 IOException / 不正リクエストでアプリがクラッシュしない |
| 手順 | (1) 同一 port 7000 で別プロセスを動かしてバインド失敗を起こす (2) アプリが `server: Error` 状態になりクラッシュしない (3) 不正データを送り、`HTTP/1.1 501 Not Implemented` で安全に close することを確認 |
| 判定 | FATAL EXCEPTION なし、Activity 健在 |

### P5-T6. 非公開仕様 / 認証 / 暗号化で止まる箇所の記録

| 項目 | 内容 |
|---|---|
| 目的 | Mac が接続要求を投げてきた場合、ペアリング / 認証 / 暗号化のどのステップで本アプリが応答不能になるかを明確に記録する |
| 手順 | P5-T4 で取得したリクエスト内容を `docs/test_log.md` に転記し、限界点 (例: `POST /pair-pin-start` で MFi/Curve25519 必要 → 対応不能) を整理 |
| 判定 | 限界点が 1 つ以上明確に記録される |

### Phase 5 着手前チェック (Phase 6 までで法務確認したもの)

- [ ] `_airplay._tcp` の使用は IANA service registry 上の公開識別子 (技術仕様の参照) と確認
- [ ] Apple 商標 (AirPlay / Apple / iPhone) を UI / アプリ名・パッケージ名に出さない
- [ ] MFi 認証チップは使用しない
- [ ] DRM 解除は実装しない
- [ ] 認証 / 暗号化の実装は別途法務評価後に判断
- [ ] OSS 参照する場合はライセンスを記録 (Phase 5 では外部依存追加なし)

---

## Phase 5b: 4K/60fps 低遅延検証（実験、旧 Phase 5）

進入条件: Phase 4 の 4K/30fps が安定すること。

### P5-T1. 4K/60fps 再生
- P4-T2 / T3 を 60fps サンプルで実施。

### P5-T2. 遅延測定（カメラ撮影法）
| 項目 | 内容 |
|---|---|
| 目的 | エンドツーエンド遅延を実測する。 |
| 手順 | (1) 送信側画面と TV 画面を同一フレーム内に収めて高速度カメラ / スマホスローモーションで撮影 (2) 同一イベント（タイマーカウントなど）の表示時刻差をフレーム単位で計測 |
| 判定 | 1080p で 100〜200ms、4K で 300ms 以下が目標。未達でも値を記録。 |

### P5-T3. ネットワーク条件の比較
- Wi-Fi 6 環境
- 5GHz Wi-Fi 5 環境
- 有線 LAN (対応端末のみ)
それぞれで P5-T2 を実施し、値を比較記録する。

---

## Phase 6: AirPlay 風レシーバー検証

着手前に [limitations.md](limitations.md) §2 の法務確認事項を再評価する。

### P6 着手前チェック
- [ ] limitations.md §2 を読み返し、現時点の判断を更新した
- [ ] Apple 商標を UI に出さないことを再確認した
- [ ] 実装する各サブ機能（mDNS / 接続 / セッション / 映像受信 / 音声同期）について、参照する仕様または OSS のライセンス・法的位置づけを記録した

### P6-T1. mDNS / Bonjour による発見（自前サービス名）
- 自前のサービスタイプ名で mDNS 公告 → 別端末から発見できる。

（以下は P6 着手時に追記）

---

## Phase 5.6: GET /info への最小 plist 応答テスト

`reports/field_tests/20260519_170701/analysis_report.md` および `docs/airplay_info_response_plan.md` を前提とする。本フェーズは反証可能な観測としての位置付け。Mac UI 表示の成功は保証しない。

### P5.6-T1. ビルド検証 (ホスト)

| 項目 | 内容 |
|---|---|
| 目的 | 既存の build を壊さず Phase 5.6 のコード追加を導入できることを確認 |
| 手順 | `./gradlew assembleDebug` |
| 判定 | exit 0 / `app-debug.apk` が生成される |

### P5.6-T2. curl /info の応答内容 (エミュ可)

| 項目 | 内容 |
|---|---|
| 目的 | アプリが 501 ではなく XML plist を返すこと、Content-Type / Content-Length が正しいことを確認 |
| 前提 | エミュレータは `adb forward tcp:7000 tcp:7000` を使う。実機なら同一 LAN 内 |
| 手順 | (1) アプリ起動 (2) `curl -v http://127.0.0.1:7000/info -o /tmp/info.bin -D /tmp/info.headers` (3) `cat /tmp/info.headers` で `HTTP/1.1 200 OK` と `Content-Type: application/x-apple-binary-plist` を確認 (4) `head -c 200 /tmp/info.bin` で `<?xml ... <plist version="1.0">` を確認 (5) `plutil -p /tmp/info.bin` がパースできること (オプション) |
| 判定 | 200 + plist + 主要キー (`deviceid` / `features` / `pi` / `pk` / `srcvers` / `displays`) が含まれる |

### P5.6-T3. mDNS 広告の維持

| 項目 | 内容 |
|---|---|
| 目的 | /info 応答追加で discovery が壊れていないこと |
| 手順 | Mac 側で `dns-sd -B _airplay._tcp local.` と `dns-sd -B _raop._tcp local.` |
| 判定 | `AirPlayLikeReceiver-XXXX` と `00005E005300@AirPlayLikeReceiver-XXXX` が両方列挙 |

### P5.6-T4. 既存機能の非リグレッション

| 項目 | 内容 |
|---|---|
| 目的 | 4K UI / 再生 / CodecProbe / overlay / focus が壊れていない |
| 手順 | アプリ起動 → 1080p または 4K 自動再生、CodecProbe 反映、MENU トグル、LEFT/RIGHT focus を目視確認 |
| 判定 | FATAL EXCEPTION なし。Phase 4 / Phase 5 と同等挙動 |

### P5.6-T5. Mac AirPlay 一覧表示 (実機、評価対象の主目的)

| 項目 | 内容 |
|---|---|
| 目的 | /info 応答により Mac の画面ミラーリング一覧に列挙されるかを観測 |
| 前提 | 実機 (Google TV) と Mac を同一 Wi-Fi |
| 手順 | (1) APK 実機インストール → 起動 (2) Mac でコントロールセンター > 画面ミラーリングを開く (3) 5 秒以内に `AirPlayLikeReceiver-XXXX` が出るか確認 (4) 出れば screencapture で記録、選択しても `pair-setup` は 501 のため**画面ミラーリングは開始しない** (5) 出なければ Content-Type 変更 / bplist 化を別 PR で検討 |
| 判定 | 出る/出ないどちらも観測価値あり。Mac UI 表示は保証されない |

### P5.6-T6. 採取スクリプト改善 (派生)

| 項目 | 内容 |
|---|---|
| 目的 | 前回 0 byte だった logcat 取得失敗の解消 |
| 手順 | `adb logcat -c` 直後の起動、`-s <serial>` 指定、kill 前 sleep を確認 |
| 判定 | 次回 bundle の `logcat_during_curl_*.log` がゼロバイトでない |

---

## 変更履歴

| 日付 | 変更内容 |
|---|---|
| 2026-05-18 | 初版作成（Phase 0）。エミュレータ前提の注記を追加。 |
| 2026-05-19 | Phase 5.6: GET /info への最小 plist 応答テスト項目 (P5.6-T1〜T6) を追加。 |
