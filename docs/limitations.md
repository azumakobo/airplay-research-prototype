# Limitations / 制約・対象外事項

本プロジェクトで**意図的に実装しない**領域、**実装できない**領域、**法務確認が必要な**領域を整理する。

このドキュメントは後続フェーズでの「どこまでやるか」の境界を決める拘束力を持つ。範囲を広げる必要が生じた場合、本ファイルを更新したうえで実装に着手する。

---

## 1. 対象外（スコープ外）— やらない

| 項目 | 対象外の理由 |
|---|---|
| Apple 公式 AirPlay 互換 | 公式プロトコル仕様は Apple が非公開。完全互換は本 MVP のスコープ外。 |
| MFi (Made for iPhone) 認証 | Apple のライセンスプログラム。取得しない。 |
| FairPlay / Widevine 等の DRM 付きコンテンツ再生 | 保護コンテンツの復号は対象外。 |
| Netflix / Apple TV+ / Disney+ / Amazon Prime Video など保護コンテンツ | 上記 DRM の制約。表示・受信ともに対象外。 |
| Apple 非公開仕様のリバースエンジニアリングによる再現 | 法的・倫理的に行わない。 |
| DRM 解除 | 行わない。 |
| 認証バイパス | 行わない。 |
| iOS デバイスからの実 AirPlay 受信を本物として動作させること | 互換性を装うことはしない。 |

## 2. 法務確認が必要な領域（実装着手前に判断保留）

以下は **「やらない」と決めたわけではないが、実装着手前に法務・知財上の確認が必要**な領域。本 MVP では当面**保留**とする。

- mDNS / Bonjour による「`_airplay._tcp`」サービス公告
  - 単にサービス名を発するだけで侵害になるかは状況依存。仕様に基づく相互運用性目的の利用は地域の法制度（米国 DMCA §1201(f)、EU の相互運用例外など）で扱いが異なる。
- Apple の商標 / ロゴの表示
  - 「AirPlay」「Apple」「iPhone」等の名称・ロゴは商標。UI 上での使用は商標法の問題になり得る。
  - 本 MVP では `AirPlay-like Receiver` のような自前名称を用い、Apple 商標を UI に出さないことを基本方針とする。
- RTSP/RTP ベースのストリーム受信実装
  - 一般的な RTSP/RTP は公開規格だが、Apple 独自拡張部分は別問題。一般規格の範囲のみを実装する。
- 公開仕様や OSS の既存研究プロジェクトの参照
  - 参照する場合、参照元のライセンスと法的位置づけを個別確認する。

**判断: Phase 6 着手前に上記を改めて整理し、実装可否を確定する。**

## 3. 技術的に保証しない事項

| 項目 | 保証しない理由 |
|---|---|
| 4K/60fps の安定再生 | 端末のハードウェアデコーダー性能、HEVC 対応、Wi-Fi 性能、発熱によって変動する。 |
| 4K の低遅延（300ms 以下） | 同上。送受信側両方の性能と通信路次第。 |
| 1080p の低遅延（100〜200ms） | 目標値であり、達成は端末・ネットワーク依存。 |
| 任意の Android TV 端末での同一動作 | 端末ごとにコーデック対応・OS バージョン・ベンダーカスタマイズが異なる。 |
| HEVC Main10 / 10bit の再生 | 端末のデコーダー対応に依存。 |
| HDR 表示 | 本 MVP では検証対象外（必要なら別途）。 |

## 4. エミュレータ利用時の制約（重要）

本プロジェクトは当面、Android TV エミュレータ（Android Studio 同梱）で開発を進める。**以下の検証はエミュレータでは原則信頼できない**点に留意する。

| 項目 | エミュレータでの扱い |
|---|---|
| 4K UI のレイアウト崩れ確認 | **可能**。4K AVD (3840×2160) を作れる。ホスト GPU の描画性能に依存。 |
| `dp` / `sp` の見え方 | **可能だが参考値**。テレビ視聴距離での視認性は実機でしか確認できない。 |
| 1080p 動画再生 | **可能**。ただしホスト性能依存。 |
| 4K H.264 / HEVC のハードウェアデコード可否 | **不可**。エミュレータのコーデックはホスト側 (ffmpeg / libstagefright 経由) で、実機のハードウェアデコーダー特性とは別物。 |
| `CodecCapabilities.FEATURE_LowLatency` の対応可否 | **不可**。エミュレータでの結果は実機を代表しない。 |
| エンドツーエンド遅延の実測 | **不可**。エミュレータの描画パイプラインは実機 HDMI 出力と挙動が異なる。 |
| 発熱 / サーマルスロットリング | **不可**。 |
| Wi-Fi 6 / 有線 LAN の影響 | **不可**。 |
| HDMI 出力時のフレームレート整合性 | **不可**。 |

**結論**: エミュレータは Phase 0〜3 までの**UI 設計と機能確認**には十分。Phase 4 以降の**端末能力・低遅延検証は実機が必須**。

## 5. 開発環境の現時点での制約

- 開発機: macOS
- Android Studio: 未インストール（セットアップ手順を別途提示予定）
- Android SDK: 未インストール
- 実機: 未所有
- JDK: OpenJDK 11 (Corretto)
  - **注意**: 最新の Android Gradle Plugin (8.x 系) は JDK 17 を推奨。Phase 1 着手前に JDK 17 への切り替えまたは Android Studio 同梱 JBR の利用を検討する。

## 6. 表記・命名上の制約

- アプリ名・パッケージ名に Apple 商標を含めない。
- UI 上に Apple ロゴ・「AirPlay」ロゴを表示しない。
- ドキュメント上で参照する場合は `AirPlay-like` / `AirPlay 風` のように区別する。

## 7. 4K テスト動画 URL の制約 (Phase 4 / 4.5 で判明)

- 採用: `https://download.blender.org/demo/movies/ToS/tearsofsteel_4k.mov`
  - **6.7 GB** の Tears of Steel 4K オリジナル (MOV、`videoSize=3840x1714` cinematic)
  - ExoPlayer の HTTP Range Request で再生開始までの DL は最初の数十 MB だが、**実機評価時の Wi-Fi 速度に強く依存**する。Wi-Fi 5 で実効 100 Mbps 程度の環境では buffering スパイクが起きる可能性。
- 短尺の 4K H.264 MP4 候補は 2026-05 時点で軒並み利用不能 (`gtv-videos-bucket` 系 403、`test-videos.co.uk` 系 404、`bbb3d.renderfarming.net` 系 403)。
- 代替候補 (Phase 4.5 で発見、未採用):
  - Tears of Steel HLS 4K (Adaptive): `https://demo.unified-streaming.com/k8s/features/stable/video/tears-of-steel/tears-of-steel.ism/.m3u8` (要 `media3-exoplayer-hls` 依存追加)
  - Mux Live demo HLS: `https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8` (要 `media3-exoplayer-hls`、4K 含有は未確認)
  - Xiph Y4M 2160p50: `https://media.xiph.org/video/derf/y4m/in_to_tree_2160p50.y4m` (Y4M raw format で ExoPlayer 再生不可)
- 実機評価時の対策:
  - 有線 LAN 接続可能な実機で評価
  - もしくは Wi-Fi 6 環境
  - 短尺 4K サンプルが必要になれば HLS 依存追加を検討

## 8. AirPlay receiver 実装の制約 (Phase 5 着手時)

### 公開仕様の範囲で実装する部分

以下は mDNS / Bonjour の公開仕様 (IETF DNS-SD、IANA service registry) の範囲。本プロジェクトで実装する:

- `_airplay._tcp.local.` service type の広告 (IANA 登録済みの service type)
- mDNS TXT record の最小限の attribute (deviceid, model, srcvers, features 等の慣例的キー)
- TCP port 7000 でのリッスン
- HTTP / RTSP 風メソッドの受信ログ取得 (TCP socket level)

### Apple 非公開仕様 / 認証 / 暗号化部分 (対象外)

以下は Apple 非公開仕様、または MFi ライセンスを必要とする領域。**本プロジェクトでは実装しない**:

- **Pairing / Authentication**:
  - Curve25519 + SRP-6a によるペアリング
  - MFi (Made for iPhone) 認証チップとの ECDSA-P256 challenge-response
  - PIN / Passcode による pairing
- **Encryption**:
  - ChaCha20-Poly1305 (AirPlay 2)
  - AES-CTR-128 (AirPlay 1)
- **AirPlay 2 のフル仕様**:
  - HomeKit との連携
  - マルチルームオーディオ同期
  - PTPv2 (Precision Time Protocol) 経由のクロック同期

### Phase 5 後追補 (2026-05-19): TXT records 値の意味と参照元

AirPlay receiver の Mac 画面ミラーリング一覧表示には、最小限の TXT records を超えて、`features` / `flags` / `pk` / `vv` などが実機相当の値である必要があると報告されている (公開された OSS 文献より)。本プロジェクトでは以下を**値そのものとしてのみ引用**し、実装ロジック (認証/暗号化/復号) は引き継がない:

| TXT key | 採用値 | 意味解釈の参照元 (公開 OSS, ライセンス確認済) |
|---|---|---|
| `features` | `0x5A7FFFF7,0x1E` | shairport-sync (BSD-like)、OpenAirPlay、RPiPlay (GPLv3) 等の公開研究で広く流通する Apple TV 4 系の features bitmask 慣例値。公式仕様は非公開だが、値の構成は IEEE / IETF / Wireshark dissector でも参照される。 |
| `flags` | `0x44` | bit 0x40 = receiver、bit 0x4 = device。本プロジェクトでは「ペアリング応答不能の機器」だが、Mac 側に "AirPlay-capable" として認識させるため設定。 |
| `pk` | 64 文字 hex 全 0 | Curve25519 公開鍵領域 (32 bytes hex)。本プロジェクトでは**実際のペアリングは行わない**ため、ダミー全 0 を公告。Mac 側が pk の有無で AirPlay 2 受信機器か判定する報告がある。 |
| `vv` | `2` | "version"。AirPlay 2 として識別される値。 |
| `acl` | `0` | "Access Control Level" = 0 (allow all)。AirPlay 2 受信機器の慣例値。 |

**ライセンス上の確認**:
- 上記値は OSS のソースコードからの literal コピーではなく、複数の公開研究で報告された値の「採用」に留まる。
- 認証 (Curve25519 + SRP-6a 鍵交換、MFi authentication coprocessor)、暗号化 (ChaCha20-Poly1305)、復号、ペアリング応答といった**実装ロジックは一切コピーしない**。Phase 5 のスコープを越える要素は本プロジェクトに取り込まない。
- pk = 64 文字全 0 はダミー値であり、実際の鍵交換には使えない。Mac が pair を要求してきた段階で「応答不能」になる想定。

**注意 (本プロジェクトの倫理的姿勢)**:
- 公式 AirPlay 互換を名乗らない (UI / ストア説明文 / 配布ドキュメントで明示維持)
- MFi 認証を回避しない (認証段階で停止する設計)
- DRM 解除しない
- Apple 商標を出さない (アプリ名・ID には含めない、サービス名は自前ベース)

### 段階別の見込み (Phase 5 着手前の評価)

| 段階 | 実装スコープ | 見込み | 対象外要素で止まる可能性 |
|---|---|---|---|
| 1. mDNS Discovery | ✅ 実装 (Android NsdManager) | 動く見込み | エミュレータの NAT 問題で host から見えない可能性あり |
| 2. TCP listener (port 7000) | ✅ 実装 (ServerSocket) | 動く見込み | 同上 |
| 3. Mac の AirPlay 一覧表示 | TXT record と features 値の整合性に依存 | 不明 | features bitmask の意味解釈が必要 |
| 4. 接続要求の受信 | ✅ 受信ログ取得は可能 | 動く見込み | ペアリング要求が来ても応答不能 |
| 5. ペアリング応答 | ❌ 対象外 | 不可 | Curve25519 / SRP-6a / MFi が必要 |
| 6. 暗号化された映像の復号 | ❌ 対象外 | 不可 | ペアリング後の鍵交換が必要 |
| 7. デコード・表示 | 既存 PlayerHolder 流用 | (5/6 をスキップしないと到達せず) | — |

**Phase 5 の現実的ゴール**: 段階 1〜4 (Discovery + 接続要求のログ取得まで)。段階 5 以降は別途法務 / 技術評価のうえ、必要なら OSS 仕様文献 (公開ライセンス下) を参照。

### エミュレータでの制約 (mDNS / NAT)

- Android emulator は 10.0.2.0/24 の独自 NAT 内にあり、ホスト Mac の同一 LAN ではない。
- mDNS は IP multicast (224.0.0.251:5353) のため、NAT 越えは原理的に難しい。
- **本格的な dns-sd / 画面ミラーリング検証は実機 Google TV (同一 Wi-Fi 上) が必須**。
- エミュレータでは「アプリが NsdManager.registerService を呼び、エラーなく完了するか」「ServerSocket がリッスンするか」「内部 logcat に状態が出るか」までを確認する。

### Apple 商標 / 名称

- アプリ名・パッケージ名・UI 文言に **「AirPlay」「Apple」「iPhone」を出さない** (限定的な「AirPlay-like」「AirPlay 風」表記は許容、ただし最小限)。
- mDNS の service type `_airplay._tcp` は IANA 登録された技術的識別子であり商標表示ではない (技術仕様の参照範囲)。
- 起動時の Discovery service name は自前名 (例: `AirPlayLikeReceiver-<device-suffix>`) を採用する。

### Phase 5.6 追補 (2026-05-19): GET /info への最小 plist 応答

実機 Google TV 上で TCP/7000 への到達と `GET /info HTTP/1.1` の完了は確認できたが、`501 Not Implemented` を返している間は Mac の AirPlay 候補一覧に出ないことが観測された (`reports/field_tests/20260519_170701/analysis_report.md`)。仮説検証のために、`GET /info` のみ最小限の XML plist 応答を返すよう実装する。

**実装範囲**:
- `GET /info` (および `GET /info?...`) に対して `200 OK` + XML plist 本文を返す
- 含めるキー: `deviceid` / `features` / `flags` / `statusFlags` / `model` / `name` / `pi` / `pk` (data, base64 32 bytes ダミー) / `protovers` / `srcvers` / `vv` / `audioFormats` (空配列) / `displays` (実機 DisplayMetrics 由来)
- Content-Type: `application/x-apple-binary-plist` を名乗りつつ本文は XML plist (CFPropertyList の形式自動判定挙動に賭けた第一段試行)
- TXT 値と /info plist 値は `AirPlayIdentity` で 1 ヶ所に集約し、起動毎の `pk` は両者で一致

**実装しないこと (継続)**:
- `POST /pair-setup` / `POST /pair-verify` / `POST /pair-pin-start` への正規応答 → 引き続き 501
- `POST /fp-setup` (FairPlay) への challenge レスポンス生成 → 引き続き 501
- RTSP (`OPTIONS` / `ANNOUNCE` / `SETUP` / `RECORD` / `PLAY` / `TEARDOWN` / `SET_PARAMETER` / `GET_PARAMETER`) → 引き続き 501
- Curve25519 / SRP-6a / ChaCha20-Poly1305 / AES-CTR-128
- MFi 認証コプロセッサとの ECDSA-P256 challenge-response
- 暗号化映像の復号 / DRM 解除

**評価対象は次の 1 点のみ**:
- 上記実装後、Mac の画面ミラーリング一覧に `AirPlayLikeReceiver-XXXX` が**列挙されるかどうか**。
- 列挙され、Mac が選択 → `POST /pair-setup` を要求してきても、本機は `501` で応答し**そこで停止する**。これは設計通り。本機は依然として「ペアリング・暗号化・復号は不可」のままで、画面ミラーリングそのものは完成していない。

**形式選定の段階方針**:
1. XML plist + `application/x-apple-binary-plist` で Mac UI に出るかを観測
2. 出なければ Content-Type を `application/xml` に変更
3. それでも出なければ別 PR で bplist00 シリアライザに移行 (外部依存 / APK サイズ / ライセンスを事前評価)

**rollback**:
- 本機能の追加コミットは 1 PR / 1 コミット粒度に保ち、`git revert` 一発で 501 一律に戻せる構成にする。

**公開メッセージ上の境界 (継続)**:
- 「AirPlay 互換」を名乗らない / Apple 商標を UI に出さない / MFi 回避や DRM 解除を行わない

## 9. 変更履歴

| 日付 | 変更内容 |
|---|---|
| 2026-05-18 | 初版作成（Phase 0）。エミュレータ前提の制約を明記。 |
| 2026-05-19 | Phase 4 後追補: 4K テスト動画 URL の制約 (§7)、Phase 5 着手: AirPlay receiver 実装の段階別スコープ (§8) を追記。 |
| 2026-05-19 | Phase 5.6: GET /info への最小 XML plist 応答を実装するスコープを §8 に追記。 |
