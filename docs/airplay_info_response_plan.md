# GET /info 応答実装プラン (Phase 5.6 / Phase 6-lite 候補)

- 起票日: 2026-05-19
- 起点となる証拠: `reports/field_tests/20260519_170701/analysis_report.md`
- ステータス: **設計案 / 実装未着手 / 法務観点の事前合意が必要**

本書は実装着手の Go/No-Go 判断のための設計文書。実装には踏み込まない。

---

## 1. なぜ /info 応答が必要と考えるか

### 1.1 実測ベースの根拠 (この bundle から)

`analysis_report.md §3` で確認した通り:

- mDNS `_airplay._tcp` / `_raop._tcp` の広告は実機・同一 Wi-Fi で **届いている**
- Mac → Receiver の TCP/7000 への到達も **届いている**
- `GET /info HTTP/1.1` に対し Receiver は `HTTP/1.1 501 Not Implemented` を返している
- それでも Mac の AirPlay 一覧 (画面ミラーリングメニュー) には **出ない**

### 1.2 公開 OSS 文献に基づく仮説

shairport-sync / OpenAirPlay / RPiPlay 等の公開リサーチで報告されている挙動:

- macOS は mDNS の存在だけでは AirPlay 候補に表示しない
- mDNS 検出後、receiver の TCP ポート (典型的に 7000) に対して `GET /info` などの probe を発行
- レスポンスを binary plist (`application/x-apple-binary-plist`) としてパースし、`features` / `model` / `name` / `deviceid` / `pi` / `pk` / `srcvers` / `vv` / `statusFlags` などのキーを検査
- 期待形と整合すれば候補として UI に列挙する

→ 現状の 501 はパース対象すら存在しないため、ここで弾かれている可能性が最も高い。

### 1.3 想定される到達点

仮に `/info` に最小 plist 応答を返した場合の現実的シナリオ:

1. **(楽観)** Mac UI に `AirPlayLikeReceiver-XXXX` が候補として現れる。ユーザが選択 → `POST /pair-setup` が来る → アプリは引き続き 501 を返す → Mac は「ペアリング失敗」を出して切断。**画面ミラーリングは始まらない**が、UI 上に出るところまでは到達できる。
2. **(現実的)** UI には出るが、選択時に追加の probe (例えば `GET /info` リトライ、`POST /fp-setup`) を要求され、その応答が無いため UI から外される。
3. **(悲観)** plist の特定キー (例: `pk` の妥当性、`features` の screen mirroring bit) が満たされず、UI には依然として出ない。

いずれの場合も、現状の「TCP は通っているのに UI 上完全に黒」よりも**観測点が増える**。これが /info 応答実装の主目的。

---

## 2. 現在の 501 Not Implemented が「出ない原因」である可能性

### 2.1 整合する事実

- Mac は dns-sd で `_airplay._tcp` の receiver を**認識している** (§analysis 3.1)
- それでも UI に出ないということは、Discovery 後の何らかの **secondary check** で落とされている
- そのチェックが /info の plist 応答である、というのが本プロジェクトの作業仮説

### 2.2 反証可能性

実装後に以下が観測されれば仮説は支持される:

- /info に 200 + plist を返した瞬間に Mac UI に出る
- Receiver のログに `POST /pair-setup` の probe が記録される (現状は `GET /info` の 1 回だけで終わっていた)

逆に観測されなければ:

- 仮説 H2 (TXT 値の問題) や別段階の判定が混在していると更新する

### 2.3 結論 (本書時点)

**「501 を返している限り Mac UI に出ない」は強く推定される**。確定までは至っていない。実装は反証可能な実験として位置付ける。

---

## 3. GET /info に返す候補フィールド

OSS 文献から繰り返し言及されているキーのうち、**値そのものとして引用するだけで実装ロジック (暗号化/認証/復号) を伴わないもの**を選別する。本表は採用候補であり、確定ではない。

| key | 型 | 候補値 | 由来 |
|---|---|---|---|
| `deviceid` | string | `00:00:5E:00:53:00` (mDNS と一致) | 既存 TXT |
| `features` | integer (or uint64) | `0x4A7FFFF7` (lo) + `0xE` (hi) | 既存 TXT、ただし `docs/limitations.md §8` 記載 `0x5A7FFFF7,0x1E` との齟齬は §6 で扱う |
| `flags` / `statusFlags` | integer | `0x44` | 既存 TXT |
| `model` | string | `AirPlayLikeReceiver1,1` | 既存 TXT |
| `name` | string | `AirPlayLikeReceiver-<suffix>` | mDNS service name |
| `srcvers` | string | `0.5.0-phase5` | 既存 TXT |
| `pi` | string (UUID) | `00000000-0000-0000-0000-000000000000` | 既存 TXT (ダミー) |
| `pk` | data (32 bytes) | 起動時ランダム (現状 hex を bytes 化) | 既存 TXT |
| `vv` | integer | `2` | 既存 TXT |
| `protovers` | string | `1.1` | OSS 文献の慣例値 |
| `audioFormats` / `audioLatencies` | array | 空配列 or 最小限 | 受信側は実際に再生しないので空でも可 |
| `displays` | array of dict | 1 要素 `{width, height, refreshRate}` | 画面ミラーリング判定で参照されると報告 |

**重要**: pairing / token / fp-setup challenge を返す必要はないし、返さない。`/info` 応答は静的に組めるメタ情報のみで構成する。

---

## 4. binary plist が必要か、XML plist でよいか

### 4.1 仕様面

- Apple 系クライアントは `application/x-apple-binary-plist` を期待することが多い、と OSS 文献では報告される
- ただし XML plist (`application/xml`) でもパースは通る、という報告もある (CFPropertyList の自動判定)

### 4.2 実装難易度

| 形式 | Kotlin/Android での実装難易度 | 外部依存 |
|---|---|---|
| XML plist | 低 (素朴な文字列組み立てで OK) | なし |
| binary plist (bplist00) | 中〜高 (バイト列のシリアライザを自前 or OSS 依存で書く) | dd-plist (MIT, Maven Central) 等 |

### 4.3 提案

**第一段階は XML plist で試す**。Content-Type は二段で実験する:

1. `application/x-apple-binary-plist` を名乗りつつ XML を返す → 失敗するかもしれないが現象観測が目的なので可
2. 1 が NG なら `application/xml` で正直に返す
3. 2 も NG なら bplist00 シリアライズに進む (dd-plist の Android 互換性 / ライセンス確認 / APK サイズ影響を事前評価)

→ XML で UI に出れば、bplist 化のコストを回避できる。出なければ bplist にエスカレートする条件分岐が明確になる。

---

## 5. 実装時の法務・仕様上の限界

### 5.1 既存 `docs/limitations.md §1, §8` から継承される禁止事項

- Apple 公式 AirPlay 互換を名乗らない
- MFi 認証を回避しない
- DRM 解除しない / 復号しない
- FairPlay / `fp-setup` の正規応答を作らない
- Curve25519 / SRP-6a の本格認証を実装しない
- Apple 商標を UI に出さない

### 5.2 本プランで追加で守る境界

- /info で返す値は**識別子・形式値のみ**。鍵交換に使える秘密値や応答ロジック (challenge-response) は含まない
- `pk` はダミー (ランダム 32 bytes)。Mac が pair 要求した時点で破綻するのは設計通り (Phase 5 のスコープ通り)
- 既存 OSS のソース文字列・コードをコピーしない。「値の慣例的構成は公知」という範囲に留める
- ライセンス: 外部依存を入れる場合 (dd-plist 等)、Apache-2.0 / MIT / BSD のみ採用。GPL/LGPL は本 MVP のスコープから外す
- 公開メッセージ (README / Play Store 等) で「AirPlay 互換」と書かない。「AirPlay 風受信実装の研究」「相互運用性に関する技術調査」程度の表現に留める

### 5.3 仕様面の限界

- /info に 200 を返しても、Mac UI に出るかは**実験**でしか確認できない (Apple 公式仕様は非公開)
- 出たとしても、選択された瞬間に pairing が要求されるため画面ミラーリングそのものは始まらない。これは設計通り

---

## 6. 実装する場合の最小変更ファイル

実装することが決まった場合の変更範囲 (見積もり):

| ファイル | 変更内容 | 行数目安 |
|---|---|---|
| `app/src/main/java/com/example/airplayreceiver/airplay/server/AirPlayServerController.kt` | `handleClient()` の応答生成を分岐。`GET /info` に対し plist 200 を返す。他は従来通り 501 | +60〜120 |
| `app/src/main/java/com/example/airplayreceiver/airplay/server/InfoPlistBuilder.kt` (新規) | XML plist (および後段で必要なら bplist) のシリアライザ | 新規 100〜200 |
| `app/src/test/java/com/example/airplayreceiver/airplay/server/InfoPlistBuilderTest.kt` (新規) | 出力の安定性テスト (要素数・型・必須キー存在) | 新規 60 |
| `app/src/main/java/com/example/airplayreceiver/airplay/discovery/AirPlayDiscoveryController.kt` | `features` 値をコード上 `0x4A7FFFF7,0xE` と `docs/limitations.md` 記載 `0x5A7FFFF7,0x1E` のどちらに統一するかを決定 (§7 で扱う) | 最小 1 行 / 最大 数行 |
| `docs/limitations.md` | §8 に「Phase 5.6 で /info に最小 plist 応答を返す。pairing 以降は引き続き対象外」を追記 | +20〜40 |
| `app/build.gradle.kts` | (bplist にエスカレートした場合のみ) dd-plist 依存追加 | 1 行 |

**範囲を広げない原則**: PlayerHolder / OverlayController / ネットワーク以外の UI は変更しない。

---

## 7. features 値の齟齬について (派生課題)

- コード: `AirPlayDiscoveryController.kt:140` で `0x4A7FFFF7,0xE`
- ドキュメント: `docs/limitations.md §8` の表で `0x5A7FFFF7,0x1E`

bit 28 (`0x10000000`) と、上位 nibble の `0x1E` vs `0xE` の差は screen mirroring 関連 feature bit を含む可能性がある。/info plist 内の `features` も同値を返すべきなので、**実装の前に値を統一する判断**が必要。判断方針:

- 方針 A: コードを `0x5A7FFFF7,0x1E` に揃える (ドキュメントが先に書かれた値だった想定)
- 方針 B: ドキュメントを `0x4A7FFFF7,0xE` に揃える (コードが先で意図的に bit を落とした想定)

どちらかは「いつ・なぜ値が変わったか」の git log で根拠を取って決める。これは /info 応答実装と同じ PR で同梱して構わない。

---

## 8. 失敗時の rollback 方法

### 8.1 rollback トリガー

実装後に以下のいずれかが観測された場合は rollback:

- Mac UI には出るが、選択時に Mac 側が**異常 (フリーズ・再起動・ペアリングモーダルがハング)** を起こす
- 同一 LAN 上の他の正規 AirPlay receiver (Apple TV 実機) が UI から消える / 動作不安定になる
- Receiver 側アプリで Crash / ANR / FD リーク
- 何らかの法的フィードバック (Apple からの通告等)

### 8.2 rollback 手順

1. `AirPlayServerController.handleClient()` の /info 分岐を削除 (501 一律に戻す)
2. `InfoPlistBuilder.kt` を削除
3. `features` 値が齟齬解消のために変更されていた場合は元値に戻す
4. `docs/limitations.md` の §8 追記を revert
5. (依存追加していれば) `dd-plist` を build.gradle から除去
6. APK を再ビルドして実機に再インストール
7. Mac UI から消えることを確認

git 的には Phase 5.6 を 1 PR / 1 コミットに保ち、`git revert` 一発で戻せる粒度にする。

### 8.3 rollback 可能であることのテスト

実装着手前に「revert のドライラン」を簡易に確認する。

---

## 9. 次 APK での実機テスト手順

実装が入った想定で。

### 9.1 事前

- アプリビルド: `srcvers=0.5.0-phase5.6` 程度にバージョン文字列を上げる
- 実機 (PHILIPS_4K_SMART_TV) と Mac を同一 Wi-Fi に置く
- Mac で `dns-sd -B _airplay._tcp local.` を別ターミナルで起動しておく

### 9.2 取得項目

1. `dns-sd -B _airplay._tcp local.` → AirPlayLikeReceiver が見える
2. `dns-sd -L AirPlayLikeReceiver-XXXX _airplay._tcp local.` → TXT が想定通り
3. `curl -v http://<receiver-ip>:7000/info -o info.bin -D info.headers` → **200** と Content-Type と plist が取れる
4. `xxd info.bin | head` で plist のマジック (`bplist00` または `<?xml`) を確認
5. `plutil -p info.bin` で macOS にパースさせて成功するか確認
6. Mac のコントロールセンター > 画面ミラーリングを開く → `AirPlayLikeReceiver-XXXX` が出ているかをスクショで撮る (Mac 側で `screencapture -i ...`)
7. 一覧に出たら選択 → PIN モーダル等が出ることを確認 (出なくても良い)。Receiver 側 logcat に `POST /pair-setup` または `POST /fp-setup` の probe が記録されることを確認
8. すべての出力を bundle 化して `reports/field_tests/<次回タイムスタンプ>/` に保存

### 9.3 評価判定

| 観測 | 判定 |
|---|---|
| Mac UI に出る + pair-setup が来る | 仮説 H1 支持。Phase 6 着手判断材料として有効 |
| Mac UI に出ない + plutil で plist パース成功 | 仮説 H2 (TXT/値) の追加調査。features 値や displays の構成を変えて再実験 |
| Mac UI に出ない + plutil でパース失敗 | plist 形式 (XML vs bplist) または Content-Type を変えて再実験 |
| Mac UI に出るが選択で Mac が異常 | §8 の rollback トリガー、即座に revert |

### 9.4 採取スクリプト側の修正 (本 bundle で判明した課題)

- logcat 0 byte 問題の解消 (§analysis 4)
- Mac の AirPlay メニューを撮るスクショ手順の固定化

---

## 10. 本書時点の Go/No-Go 推奨

- **設計の合意取り**: 本書をレビューし、§5 の境界 (鍵交換/復号/Apple 互換主張を行わない) を改めて確認できれば、**実装着手 (Phase 5.6) は許容範囲**と判断する
- **実装着手前にユーザの明示的 Go が必要**。本書はあくまで設計案である
- **着手する場合の最初の PR**: §6 の最小変更ファイル + XML plist + 既存 501 を /info 以外には残す。bplist エスカレートは別 PR

---

## 11. 仮定と限界 (まとめ)

- macOS が /info を見て候補列挙する、という挙動は公開 OSS 文献に基づく**仮定**。確証はない
- XML plist で通るか bplist が必要かは**実験でしか判明しない**
- 実装後の Mac UI 表示は**保証されない**。表示されなくても本書の検証価値は失われない (反証データになる)
- 本書は Apple 公式仕様への互換性を約束しない。`docs/limitations.md §1, §8` の禁止事項を本書も継承する
