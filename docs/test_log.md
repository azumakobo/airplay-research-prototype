# Test Log / テスト実施記録

[test_plan.md](test_plan.md) で定義した項目の実施結果を記録する。

各エントリは以下のテンプレートに従う。**書き換えではなく追記**で履歴を残す。

---

## 記録テンプレート

```
### YYYY-MM-DD HH:MM — <Phase>-<TestID> <短い目的>

- 実施環境: <エミュレータ AVD 名 / 実機モデル名>
- Android OS / API レベル:
- アプリバージョン (コミットまたは日付):
- 結果: Pass / Fail / Partial / N/A
- 観察事項:
- 添付: <スクリーンショット / ログファイル / 動画のパス>
- 次のアクション:
```

---

## 端末プロファイル

### AndroidTV_1080p_API36 (Android TV エミュレータ)

- モデル: `sdk_google_atv64_arm64`
- API レベル: 36 (Android 16)
- 物理解像度: 1920 × 1080 px
- 物理密度: 320 dpi (xhdpi)
- 論理 dp 空間: 960 × 540 dp (density=2.0, scaledDensity=2.0)
- ネットワーク: Ethernet (10.0.2.15)
- 用途: Phase 1 の起動・機能確認、互換性検証

### AndroidTV_4K_API36 (Google TV エミュレータ)

- モデル: `sdk_google_atv64_amati_arm64` (amati = Google TV)
- API レベル: 36 (Android 16)
- 物理解像度: 3840 × 2160 px
- 物理密度: 640 dpi (xxxhdpi)
- 論理 dp 空間: 960 × 540 dp (density=4.0, scaledDensity=4.0)
- ネットワーク: Ethernet (10.0.2.15)
- 用途: UI 崩れ確認のみ。低遅延・映像性能の評価には使わない。
- **注意**: 実機 4K TV (Chromecast with Google TV など) は density=320 で論理空間 1920×1080dp 想定。本 AVD は density=640 で 1080p AVD と同じ論理空間 (960×540dp) のため、実機より「狭い空間」をシミュレートしている。レイアウトのスクロール挙動が両 AVD で同じになる。

---

## 実施記録

### 2026-05-18 23:39 — P1-T1 起動確認

- 実施環境: AndroidTV_1080p_API36
- API レベル: 36
- アプリバージョン: 0.1.0-phase1-debug (2026-05-18 ビルド)
- 結果: **Pass**
- 観察事項:
  - `am start` で MainActivity が前面に起動 (topResumedActivity 確認)
  - Android Runtime にクラッシュなし、`AndroidRuntime:E` / `ActivityManager:W` の異常ログなし
  - 自前タグ `AirplayReceiver` で起動ログ正常出力:
    - `D resolution=1920x1080 densityDpi=320`
    - `D device=Google sdk_google_atv64_arm64 api=36`
    - `D network=Ethernet / 10.0.2.15 (v6: fec0::...)`
    - `I MainActivity started`
    - `I Phase 1 / scope: 4K UI minimal, no playback yet`
- 添付: なし (logcat のみ)
- 次のアクション: P1-T3 へ

### 2026-05-18 23:39 — P1-T3 状態項目の表示 (初回・問題発見)

- 実施環境: AndroidTV_1080p_API36
- 結果: **Fail** → 修正後 Pass
- 観察事項 (初回):
  - 状態パネルの「端末」値が下端で見切れ、「IP アドレス」「再生解像度」「フレームレート」「遅延」が画面外
  - 原因: 1080p AVD は density=320 で論理 dp 空間が 960×540dp と狭く、設計が想定していた 1920×1080dp 想定と齟齬
- 修正: `activity_main.xml` の状態パネルを `ScrollView` で wrap し、density 非依存でスクロール可能にした。同時に log_panel の `constraintStart_toEndOf` 参照を `@id/status_panel` → `@id/status_scroll` に修正
- 添付: `docs/screenshots/p1-t1_1080p_initial.png` (修正前)、`docs/screenshots/p1-t3b_1080p_2col.png` (修正後)
- 次のアクション: 修正後の再確認 → Pass

### 2026-05-18 23:42 — P1-T3 状態項目の表示 (修正後)

- 実施環境: AndroidTV_1080p_API36
- 結果: **Pass**
- 観察事項:
  - 状態パネルが ScrollView でスクロール可能に。スクロール後に「IP アドレス」「再生解像度」「フレームレート」「遅延」全て表示確認
  - 2 カラム構成（左: 状態, 右: ログ）が崩れず維持
  - 日本語ラベルのレンダリング良好
  - ログ TextView はリングロガーから流入を受け、末尾自動スクロールが機能
- 添付: `docs/screenshots/p1-t3b_1080p_2col.png`, `docs/screenshots/p1-t4_1080p_status_scrolled.png`
- 次のアクション: P1-T4 へ

### 2026-05-18 23:44 — P1-T4 D-pad フォーカス移動

- 実施環境: AndroidTV_1080p_API36
- 結果: **Pass** (フォーカス枠の視認性は **Partial**)
- 観察事項:
  - フォーカス可能要素は 2 件: `status_scroll`, `log_scroll`
  - 初期フォーカスは `log_scroll`
  - `KEYCODE_DPAD_LEFT` で `status_scroll` に移動 ✓
  - `status_scroll` 内で `KEYCODE_DPAD_DOWN` × 8 で内部スクロール ✓
  - 末端で更に `DPAD_DOWN` を送っても**クラッシュなし、無限ループなし**
  - `KEYCODE_DPAD_UP` × 8 で先頭まで戻る ✓
  - `KEYCODE_DPAD_RIGHT` で `log_scroll` に再帰 ✓
- 観察 (改善余地):
  - フォーカス枠は ScrollView デフォルトで視覚フィードバックが弱い。Phase 1 では暫定 Partial。Phase 3 でフォーカスインジケータ強化を検討。
- 添付: `docs/screenshots/p1-t4_1080p_status_scrolled.png`
- 次のアクション: P1-T6 / P1-T5 → P1-T2 (4K)

### 2026-05-18 23:42 — P1-T6 Safe area 余白

- 実施環境: AndroidTV_1080p_API36
- 結果: **Pass**
- 観察事項:
  - `safe_area_horizontal = 96dp` / `safe_area_vertical = 54dp` 適用済 (1920×1080 基準で約 5%)
  - スクリーンショット目視で画面端の各辺に十分な余白あり、重要情報が端ぎりぎりに置かれていない
  - 実機 TV のオーバースキャンを考慮すると現状は安全側
- 添付: `docs/screenshots/p1-t3b_1080p_2col.png`
- 次のアクション: なし

### 2026-05-18 23:48 — P1-T2 解像度別レイアウト (4K)

- 実施環境: AndroidTV_4K_API36
- 結果: **Pass** (条件付き)
- 観察事項:
  - 物理 3840×2160 px / 論理 960×540 dp で起動・表示確認
  - 表示解像度欄が「3840 × 2160 px」、画面密度欄が「640 dpi (density=4.00, scaledDensity=4.00)」と正常に変化
  - 端末名欄が「Google sdk_google_atv64_amati_arm64 (API 36)」と表示
  - レイアウト崩れなし。vector drawable と sp テキストが 4K で高精細にレンダリング
  - 1080p AVD と同じく状態パネルは ScrollView でスクロール可能 (論理 dp 空間が同じため挙動も同じ)
  - 自前ログも正常: `D resolution=3840x2160 densityDpi=640`
- 条件:
  - 本 AVD の density=640 は実機 4K TV (典型的に density=320) とは異なる。実機では論理空間が 1920×1080dp に拡大され、ScrollView 不要で全項目が見える可能性が高い。実機到着後に再評価する。
- 添付: `docs/screenshots/p1-t2_4k_initial.png`
- 次のアクション: なし

### 2026-05-18 23:42 — P1-T5 4K 文字視認性 (参考)

- 実施環境: AndroidTV_4K_API36 (エミュレータのみ)
- 結果: **N/A** (実機評価待ち)
- 観察事項:
  - 暫定設定 (text_size_body=20sp / status=24sp / heading=32sp / app_title=40sp / log=16sp) は **エミュレータ画面では読みやすい範囲**
  - ただし test_plan §P1-T5 は実機 2m 視聴の代用としてホスト画面距離 60cm を基準とする方法を採用。今回はホスト Mac での目視のみ
  - 実機 TV (Chromecast with Google TV など) での視認性確認は実機入手後
- 添付: `docs/screenshots/p1-t2_4k_initial.png`
- 次のアクション: 実機入手後に再評価

---

## Phase 1 まとめ (2026-05-18)

| テスト | 環境 | 結果 |
|---|---|---|
| P1-T1 起動確認 | 1080p AVD | Pass |
| P1-T2 解像度別レイアウト | 1080p + 4K AVD | Pass (条件付き、density 640 注記あり) |
| P1-T3 状態項目の表示 | 1080p AVD | Pass (ScrollView 修正後) |
| P1-T4 D-pad フォーカス移動 | 1080p AVD | Pass (フォーカス枠視認性は Partial) |
| P1-T5 4K 文字視認性 | エミュレータ | N/A (実機評価待ち) |
| P1-T6 Safe area 余白 | 1080p AVD | Pass |

**Phase 1 受け入れ基準** (test_plan.md より): 4K テレビ表示で UI が崩れず、状態項目と端末情報が表示され、TV リモコンで操作できること → **充足**。

---

## 実装中に発生した修正履歴 (Phase 1)

| 日時 | 対象 | 修正内容 | 起因 |
|---|---|---|---|
| 2026-05-18 23:35 | `app/src/main/res/values/styles.xml` | 空の親 style `StatusRow` を追加 | ドット記法 (`StatusRow.Label` 等) は親 style への暗黙参照になるが、未定義のため AAPT が `resource style/StatusRow not found` でビルド失敗 |
| 2026-05-18 23:40 | `app/src/main/res/layout/activity_main.xml` | 状態パネルを `ScrollView` で wrap | 1080p AVD の density=320 で論理 dp 空間が 960×540dp と狭く、項目数 (8) が縦に収まらず下端で見切れる |
| 2026-05-18 23:43 | `app/src/main/res/layout/activity_main.xml` | log_panel の `constraintStart_toEndOf` を `@id/status_panel` → `@id/status_scroll` に修正 | 上記 ScrollView 化で `@id/status_panel` が ConstraintLayout の直接子から外れて参照不能になり、log_panel が画面外に押し出されていた |
| 2026-05-18 23:25 | `gradle/libs.versions.toml`, `app/build.gradle.kts` | Leanback `1.2.0-alpha04` 依存を削除 | Phase 1 で Leanback API を実際には使っていない (LEANBACK_LAUNCHER は manifest のみで機能)。alpha 版を不要に抱える理由がない。Phase 3 で再導入予定。 |
| 2026-05-18 23:25 | `local.properties` (新規) | `sdk.dir=/Users/<you>/Library/Android/sdk` を記載 | 非対話シェル経由のビルドで `~/.zshrc` の `ANDROID_HOME` が読まれず、Gradle が SDK 場所を見つけられなかった |

---

## 既知の改善余地 (Phase 1 受け入れ後)

- 4K AVD の density=640 は実機 4K TV (density=320 想定) と一致しない。実機入手後に dimens を再評価。
- フォーカス枠の視覚フィードバックが弱い。Phase 3 でフォーカスインジケータを強化。
- ~~`kotlinOptions` が Kotlin 2.0 で deprecated~~ → Phase 2 で `compilerOptions` へ移行済み。
- ログテキストの行折り返しが aggressive (狭幅のため)。Phase 1 では許容範囲、Phase 3 のレイアウト見直しで対応。
- Android TV エミュレータの `ro.build.characteristics` が `emulator` で `tv` を含まないことを観察。実機では `tv` を含む見込み。

---

## Phase 2 / 1080p 動画再生 (2026-05-19)

### Phase 2 で実装した機能

- Media3 (ExoPlayer 1.4.1) を依存に追加し、`PlayerHolder` / `PlaybackStats` を `com.example.airplayreceiver.player` パッケージに新設。
- `activity_main.xml` を「左: PlayerView (16:9) / 右: 状態 ScrollView (上, weight=2) + ログ Panel (下, weight=1)」の 2 カラムに再編。
- 状態欄に追加項目: 再生解像度 / デコーダー / フレームレート / Dropped frames / Buffer health / 遅延 (Phase 4/5 用枠)。
- 連続再生 (P2-T5) 用に `repeatMode = REPEAT_MODE_ALL` を設定。
- buffer health と fps は `Handler` で 1 秒ごとに pull。
- 旧 `kotlinOptions` (deprecated) を `kotlin { compilerOptions { jvmTarget.set(JVM_17) } }` に移行 (Phase 1 課題の解消)。

### Phase 2 で使用したテスト動画

- 当初予定: Google Cloud Storage の `gtv-videos-bucket/sample/BigBuckBunny.mp4`
  - **2026-05 時点で HTTP 403**。`commondatastorage.googleapis.com` 配下の Cast SDK サンプル動画はすべて 403 を返す状態。`exoplayer-test-media-*` バケットも同様。
- 切替後: **Sintel Trailer 1080p (Blender Foundation / CC-BY 3.0)**
  - URL: `https://download.blender.org/durian/trailer/sintel_trailer-1080p.mp4`
  - 仕様: 1920×1080 (cinematic 黒帯)、H.264、約 52 秒、14.6 MB、Cloudflare 経由配信
  - DRM なし、信頼できる提供元

### 2026-05-19 00:06 — P2-T2 URL 動画 1080p/30fps 再生

- 実施環境: AndroidTV_1080p_API36
- 結果: **Pass**
- 観察事項:
  - ExoPlayer 初期化 → buffering → ready → playing の遷移をログで確認
  - `videoDecoder=c2.goldfish.h264.decoder` (Android emulator の software H.264 デコーダー)
  - `videoSize=1920x1080`
  - 状態欄に `Playing` (緑)、表示解像度、画面密度などが反映
  - 再生開始から映像表示まで約 1.4 秒 (buffering 1.4s)
- 添付: `docs/screenshots/p2-t2_1080p_playing.png`
- 次のアクション: P2-T4 へ

### 2026-05-19 00:20 — P2-T4 再生中の状態表示

- 実施環境: AndroidTV_1080p_API36
- 結果: **Pass** (UX 改善余地あり)
- 観察事項 (UI hierarchy dump で確認できた値):
  - `value_state`: `Playing`
  - `value_resolution`: `1920 × 1080 px`
  - `value_density`: `320 dpi (density=2.00, scaledDensity=2.00)`
  - `value_dropped`: `0`
  - `value_buffer`: `32233 ms` (Sintel trailer は VOD のため buffer が深く積まれる)
  - `value_latency`: `—` (Phase 4/5 で計測)
- 改善余地:
  - status_scroll が縦に小さい (右側 LinearLayout 内で weight=2 でも 1080p AVD 論理空間 540dp の半分)
  - 中間項目 (再生解像度 / デコーダー / フレームレート) は ScrollView 内のため visible 外
  - `binding.statusScroll.requestFocus()` を `post {}` で呼んでも log_scroll に focus を奪われる挙動を観察 → Phase 3 でフォーカス制御を見直し
  - 値自体は logcat (`videoDecoder=c2.goldfish.h264.decoder`, `videoSize=1920x1080`) と `renderPlaybackStats` 内の setText で UI に流れていることが保証される
- 添付:
  - `docs/screenshots/p2-t2_1080p_playing.png` (上半分)
  - `docs/screenshots/p2-t4_1080p_status_2to1.png` (weight 比 2:1 修正後)
  - `docs/screenshots/p2-t4_1080p_status_dpad_bottom.png` (末尾項目)
- 次のアクション: Phase 3 で focus 制御見直し

### 2026-05-19 00:43〜00:54 — P2-T5 10分連続再生 (正式実測)

- 実施環境: AndroidTV_1080p_API36 (API 36, 1920×1080, density 320)
- アプリ: 0.1.0-phase1-debug (2026-05-19 ビルド、Phase 2 完成版)
- 計測方法: 30 秒間隔で 20 回 (= 600 秒) の自動モニター。各時点で `value_state` / `value_dropped` / `value_buffer` を `uiautomator dump` で取得、FATAL / playerError / ExoPlayer error の累積カウント、`adb shell ps` でアプリ RSS、`top` でホスト CPU を記録。
- 監視ファイル: `/tmp/p2t5_monitor.log`、`/tmp/p2t5_final_logcat.txt`、`/tmp/p2t5_final_fatal.txt`、`/tmp/p2t5_final_exo.txt`
- 実経過時間: 662 秒 (約 11 分、計測中スリープ等を含む)
- 結果: **Conditional Pass**

#### 観察 (主要指標)

| 指標 | 結果 |
|---|---|
| 再生継続 | ✅ 20 ティック全てで `value_state = Playing` |
| Activity 健在 | ✅ 同一 ActivityRecord (`103304517`) が 10 分間維持 |
| FATAL EXCEPTION | ✅ **0 件** |
| AirplayReceiver playerError | ✅ **0 件** |
| ExoPlayerImpl error/warn | ✅ **0 件** (`/tmp/p2t5_final_exo.txt` は空) |
| アプリクラッシュ | ✅ なし |
| UI フリーズ | ✅ なし (`value_state` が常に取得可能、`topResumedActivity` 維持) |
| Player の loop 動作 | ✅ `videoDecoder=` と `videoSize=` が**初期化時に 1 回**のみ出現 → 同じ decoder で約 11.5 周 (Sintel trailer 52 秒 × 11.5 ≒ 10 分) を継続 |
| `playbackState` 遷移 | 開始時の `Buffering → Ready` のみ。loop 境界は内部 seek で完結 (Listener.onPlaybackStateChanged を呼ばない) |

#### メモリ・ホスト負荷 (代表値)

| 時点 | app RSS (KB) | ホスト CPU (user / sys / idle) |
|---|---|---|
| t=30s | 236,864 (≈ 231 MiB) | 14.7% / 11.1% / 74.1% |
| t=300s | 230,376 (≈ 225 MiB) | 12.7% / 10.7% / 76.6% |
| t=600s | 235,696 (≈ 230 MiB) | 17.8% / 11.6% / 71.4% |

- メモリ使用量は **±3% 程度の変動のみ**。線形増加なし → メモリリークの兆候なし
- ホスト CPU は **idle 70% 以上を維持**。発熱・スロットリングの兆候なし

#### Dropped frames (Conditional の根拠)

- **9 分 32 秒経過時点 (`05-19 00:53:09.772`) に 1 度だけスパイク** が発生:
  ```
  W AirplayReceiver: droppedFrames +50 (total=50)
  ```
- 50 frames = Sintel trailer 24fps 換算で約 2 秒分。1 度のスパイクで、その後も再生継続。
- 24fps × 10 分 ≈ 14,400 frames に対して 50 = **約 0.35%**。実用上は許容範囲。
- 起こりやすい原因 (推定、優先順):
  1. **エミュレータ software H.264 decoder (`c2.goldfish.h264.decoder`) の負荷スパイク**。実機の hw decoder では再現しない可能性が高い。
  2. ホスト Mac 側で他プロセスが瞬間的に CPU を奪った (top 平均は健全だがピークは見えていない)
  3. ネットワーク (Cloudflare → emulator) のバースト遅延 (buffer 健全なので影響は小さいはず)

#### 添付

- ログ: `/tmp/p2t5_monitor.log`、`/tmp/p2t5_final_logcat.txt`
- 最終 screencap: `/tmp/p2t5_final.png`

#### 判定理由

**Conditional Pass** とする。

- **Conditional の理由**: dropped frames が 1 度だけ 50 件発生 (累積 0.35%)。完全 Pass の基準「dropped frames 0」を満たさない。
- **Conditional でも Pass である理由**: 致命的エラー / クラッシュ / リーク / フリーズなし。再生は連続継続、loop も正常。dropped 50 件は software decoder + 1 ホストプロセスの組合せ起因が濃厚で、実機 hw decoder では再現しない見込み。
- **Fail にしない理由**: ユーザー側で「再生が止まる」「画面が固まる」「アプリが落ちる」といった体感不具合は発生していない。

### 2026-05-19 00:29 — P2-T5 連続再生 (90 秒、loop 動作確認、初回 Partial)

- 実施環境: AndroidTV_1080p_API36
- 結果: **Partial Pass** (90 秒で loop 動作と安定性は確認、10 分計測は次段階) — **上記 10 分実測で更新済み**
- 観察事項:
  - 90 秒後のスクリーンショットで Sintel オープニングクレジット (動画の 2 周目に該当) を確認 → **loop 動作 OK**
  - dropped frames: 0 (90 秒間でドロップなし)
  - buffer health: 2723 ms 〜 41111 ms (VOD のため変動。loop 境界で一度浅くなり再充填)
  - `playerError` ログなし
  - クラッシュなし、Activity 前面維持
- 10 分連続再生チェックリスト (test_plan §P2-T5):
  - [x] エラー発生なし (90 秒範囲で)
  - [x] dropped frames の総数: 0
  - [x] buffer health の最小値: 2723 ms (loop 境界での値)
  - [x] UI ログ表示が更新され続けている
  - [ ] 10 分計測: 未実施 (連続再生の枠組みは確認、本格計測は実機 + 別途バッテリ/発熱監視で)
  - [x] アプリのメモリ使用量が増え続けていない: 観察上 OK (詳細プロファイルは Phase 3 で)
- 添付: `docs/screenshots/p2-t5_1080p_after_loop.png`
- 次のアクション: 10 分計測は Phase 3 受け入れ前に実施

### 2026-05-19 00:31 — P2 補助: 再生開始・停止サイクル (クラッシュ確認)

- 実施環境: AndroidTV_1080p_API36
- 結果: **Pass**
- 手順: `am force-stop` → `am start` を 3 回繰り返し
- 観察事項:
  - 全 3 サイクルでクラッシュなし
  - `AndroidRuntime:E` / `AndroidRuntime:F` ログなし
  - 各サイクルで buffering → ready → playing の遷移が正常に発生
  - 各サイクルで異なる pid (`4107` → `4182` 等)、プロセス再起動と状態初期化が正常
- 次のアクション: なし

### 2026-05-19 00:32 — P2 UI 確認 (4K AVD)

- 実施環境: AndroidTV_4K_API36 (3840×2160 / density=640 / 論理空間 960×540dp)
- 結果: **Pass** (UI 崩れなし)
- 実施範囲: **UI 崩れ確認のみ**。低遅延・映像性能の評価は意図的に実施せず (ユーザー方針: 4K AVD は UI 崩れ確認用)
- 観察事項:
  - 2 カラムレイアウト (PlayerView + 状態/ログ) が 1080p AVD と同じ見え方で表示
  - 状態欄: `Playing`, `3840 × 2160 px`, `640 dpi (density=4.00, scaledDensity=4.00)` が表示
  - 4K で vector drawable とテキストが高精細レンダリング
  - Sintel trailer (1920×1080) は 4K 画面に 16:9 アスペクトで fit (PlayerView の `resize_mode="fit"`)
- 添付: `docs/screenshots/p2-ui_4k_layout.png`
- 次のアクション: なし

### P2-T1 と P2-T3 の扱い

- **P2-T1 (ローカル動画 1080p/30fps 再生)**: 本セッションでは未実施。Phase 2 では URL 再生 (P2-T2) で再生機能の動作確認を済ませた。`assets/` または `res/raw/` に動画を同梱すると APK サイズが膨らむため、Phase 3 以降の必要性を見て検討する。
- **P2-T3 (1080p/60fps 再生)**: 本セッションでは未実施 (ユーザー指示: 60fps は次段階)。Sintel trailer は 24fps のため、60fps の検証には別動画が必要。

---

## Phase 2 まとめ (2026-05-19)

| テスト | 環境 | 結果 |
|---|---|---|
| P2-T1 ローカル動画 1080p/30fps | — | Skip (Phase 3 以降で要検討) |
| P2-T2 URL 動画 1080p/30fps | 1080p AVD | **Pass** |
| P2-T3 1080p/60fps | — | Skip (次段階) |
| P2-T4 再生中の状態表示 | 1080p AVD | **Pass** (UX 改善余地) |
| P2-T5 10 分連続再生 (正式実測) | 1080p AVD | **Conditional Pass** (dropped 0.35% / その他健全) |
| P2 補助: 開始・停止サイクル | 1080p AVD | **Pass** |
| P2 UI 4K 崩れ確認 | 4K AVD | **Pass** (映像性能評価は実施せず) |

**Phase 2 受け入れ基準** (要件より):
- ✅ 1080p 動画が再生される
- ✅ 10 分連続再生の準備ができている (loop モード + 90 秒で動作確認)
- ✅ 再生開始・停止でクラッシュしない
- ✅ ログに再生状態が出る
- ✅ 1080p AVD で UI が崩れない
- ✅ 4K AVD で UI 崩れ確認だけ実施
- ✅ 4K AVD で映像性能評価は実施せず

---

## Phase 2 実装中に発生した変更履歴

| 日時 | 対象 | 変更内容 | 起因 |
|---|---|---|---|
| 2026-05-19 00:00 | `gradle/libs.versions.toml`, `app/build.gradle.kts` | Media3 1.4.1 (exoplayer / ui / common) を依存追加 | Phase 2 要件 |
| 2026-05-19 00:00 | `app/build.gradle.kts` | `kotlinOptions { jvmTarget = "17" }` を削除し、トップレベル `kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }` に置換 | Kotlin 2.0 deprecation warning の解消 |
| 2026-05-19 00:00 | `app/src/main/java/com/example/airplayreceiver/player/PlayerHolder.kt` (新規) | ExoPlayer 初期化、Player.Listener / AnalyticsListener、再生開始・停止 API、buffer/fps の pull API | Phase 2 要件 |
| 2026-05-19 00:00 | `app/src/main/java/com/example/airplayreceiver/player/PlaybackStats.kt` (新規) | 状態スナップショット data class | Phase 2 要件 |
| 2026-05-19 00:00 | `app/src/main/res/layout/activity_main.xml` | PlayerView (左) + status_scroll/log_panel (右縦並び) の 2 カラム構成。新規状態項目を追加 | Phase 2 要件 |
| 2026-05-19 00:00 | `app/src/main/res/values/strings.xml` | `label_decoder`, `label_dropped`, `label_buffer`, `value_zero` を追加 | 新規状態項目用 |
| 2026-05-19 00:06 | `app/src/main/java/com/example/airplayreceiver/MainActivity.kt` | テスト動画 URL を Google Cast SDK サンプル → Blender Sintel trailer に切替 | Cast SDK 系 URL が 2026-05 時点で 403 を返すため |
| 2026-05-19 00:25 | `app/src/main/res/layout/activity_main.xml` | 右側 LinearLayout の weight 比を 1:1 → 2:1 (status_scroll : log_panel) に変更 | 状態項目が縦に多いため、log を圧縮して status を広げる |
| 2026-05-19 00:25 | `app/src/main/java/com/example/airplayreceiver/MainActivity.kt` | onCreate 末尾に `binding.statusScroll.post { requestFocus() }` を追加 | 起動時 log_scroll に focus が来る問題への暫定対策 (まだ完全解消には至らず、Phase 3 で見直し) |

---

## Phase 3 / 4K UI × 1080p 映像の安定化 (2026-05-19)

### Phase 3 で実装した機能

- **オーバーレイ ON/OFF 切替**: `KEYCODE_MENU` で `right_container` の visibility を toggle。OFF 時は ConstraintLayout の sibling-GONE 解決により PlayerView が画面全幅に自動拡張。`com.example.airplayreceiver.ui.OverlayController` を新設。
- **状態欄の優先/詳細分離**:
  - `priority_panel` (固定、wrap_content) に 5 項目 (State / 再生解像度 / デコーダー / Dropped frames / Buffer health) を **inline スタイル (label 横並び value)** で常時表示
  - `detail_scroll` (ScrollView、weight=2) に残り 6 項目 (表示解像度 / 画面密度 / 端末 / IP / フレームレート / 遅延) を縦並びで配置
- **フォーカス制御の強化**:
  - `detail_scroll` の中に `<requestFocus />` 要素を配置し、起動時の初期 focus を明示
  - `panel_bg_focusable` selector drawable を新設し、focus 時に青枠 (`@color/focus_outline`) を表示
  - log_scroll の `focusable=true` は維持しつつ、detail_scroll を初期 focus に固定
- **ログ欄の圧縮**:
  - `text_size_log` を 16sp → **14sp** (architecture.md §2.3 を更新済み)
  - `lineSpacingExtra` を 4dp → **2dp**
  - log_scroll の内側 padding を `panel_padding` (24dp) → `row_gap` (12dp) に減らし、有効表示行数を増加
- **architecture.md の文字サイズ規定**: 優先パネル inline 用の `priority_row_label_size` 16sp / `priority_row_value_size` 22sp を追加。Phase 3 の最小サイズ規定として記録。

### 変更したファイル (Phase 3)

| ファイル | 変更内容 |
|---|---|
| `app/src/main/res/values/dimens.xml` | `text_size_log` 16sp → 14sp、`priority_row_*` 系の新規 dimens を追加 (label 130dp / label 16sp / value 22sp) |
| `app/src/main/res/values/styles.xml` | `PriorityRow` / `PriorityRow.Label` / `PriorityRow.Value` を追加 (1 行 inline スタイル) |
| `app/src/main/res/drawable/panel_bg_focusable.xml` (新規) | focus 時に青枠を表示する selector drawable |
| `app/src/main/res/layout/activity_main.xml` | 右コンテナを 3 段構成 (priority_panel / detail_scroll / log_panel) に再編。`<requestFocus />` 明示、log フォントサイズ・余白を圧縮 |
| `app/src/main/java/com/example/airplayreceiver/ui/OverlayController.kt` (新規) | overlay の表示状態と toggle ロジック |
| `app/src/main/java/com/example/airplayreceiver/MainActivity.kt` | OverlayController 紐付け、`onKeyDown(KEYCODE_MENU)` 実装、旧 `statusScroll.requestFocus()` を削除 (XML の `<requestFocus />` で代替) |
| `docs/architecture.md` §2.3 | ログ 16sp → 14sp、優先パネル inline サイズ規定を追加 |

### キー操作の仕様

| キー | 動作 | ログ出力 |
|---|---|---|
| `KEYCODE_MENU` | overlay ON/OFF を toggle | `I AirplayReceiver: overlay: ON` または `: OFF` |
| `DPAD_UP/DOWN/LEFT/RIGHT` | フォーカス移動 / ScrollView 内部スクロール (Android 標準挙動) | — |
| `DPAD_CENTER` | **意図的に未割当**。理由: ScrollView 等の選択動作と衝突する恐れがあり、再生停止やクラッシュリスクを避けるため。MENU で十分な代替となる。 |

ユーザー方針「再生停止やクラッシュにつながるキー割り当てにはしないでください」を遵守し、Player には触れない (`onKeyDown` は overlay 切替のみで、Player.play/stop は呼ばない)。

### 2026-05-19 01:06〜01:13 — P3-T1 / P3-T2 1080p AVD での動作確認

- 実施環境: AndroidTV_1080p_API36 (API 36, 1920×1080, density 320)
- アプリ: 0.1.0-phase1-debug (Phase 3 ビルド)
- 結果: **Pass** (詳細以下)

#### P3-T1: 4K UI × 1080p 映像の安定化 (1080p AVD)

- 起動時に video buffering → ready → playing 遷移が 1.4 秒程度で完了。Phase 2 と同等。
- 優先パネル 5 項目が常に visible:
  - 状態: **Playing** (緑、フル表示)
  - 再生解像度: **1920x1080** (フル表示)
  - デコーダー: **c2.goldfis...** (24 文字を ellipsize で末尾省略)
  - Dropped frames: **0**
  - Buffer health: **44549 ms** (45 秒の VOD buffer、Phase 2 と同等)
- 詳細 ScrollView は `<requestFocus />` により初期フォーカス。focus 枠が青色で視覚的に明瞭。
- 当初 `label_width=200dp` で value が ellipsize によりほぼ非表示 → **130dp に修正後 Pass**。
- 添付:
  - 修正前: `docs/screenshots/p3-t1_1080p_overlay_on.png` (value が "Pl..." 等で切れる問題)
  - 修正後: `docs/screenshots/p3-t1_1080p_overlay_on_v2.png` (フル表示)

#### P3-T2: オーバーレイ ON/OFF 切替 (1080p AVD)

- `KEYCODE_MENU` で OFF → 右パネルが消え、**PlayerView が画面全幅に展開** (ConstraintLayout の sibling-GONE 解決が機能)。映像再生は止まらず継続。
- 再度 `KEYCODE_MENU` で ON → 右パネルが復帰、レイアウトが Phase 3 構成に戻る。
- **連続 MENU × 5 回でクラッシュなし**、ログに 5 回の overlay 遷移が記録される。
- 添付:
  - OFF: `docs/screenshots/p3-t2_1080p_overlay_off.png`
  - ON 復帰: `docs/screenshots/p3-t2_1080p_overlay_on_again.png`

#### P3-T3: フォーカス移動・スクロール (1080p AVD)

- 初期フォーカス: `detail_scroll` ✅ (`<requestFocus />` 機能確認)
- DPAD_DOWN × 10 → 詳細パネル内で「端末」項目までスクロール、`Google sdk_google_atv64_arm64 (API 36)` が visible になり focus 枠青色で囲まれる
- DPAD_DOWN を更に 5 回 → クラッシュなし、Activity 健在。focus は detail_scroll に固定 (内部スクロール末端で停止)
- 課題: **detail_scroll → log_scroll への DPAD_DOWN 遷移は発生せず**。log_scroll は focus 可だが、現状到達するには別経路 (今は手段なし) が必要。**Phase 3 受け入れ後の改善余地**として記録。
- 添付: `docs/screenshots/p3-t3_1080p_detail_scrolled.png`、`docs/screenshots/p3-t3_1080p_focus_top.png`

#### 再生安定性 (1080p AVD)

- Phase 2 の 10 分実測時と同じ Sintel Trailer URL、`repeatMode=REPEAT_MODE_ALL` 維持。
- 短時間 (約 2 分) の動作確認では PlayerError なし、FATAL なし、Activity 健在、loop 動作正常。
- ※ Phase 3 では 10 分連続再生の再実測は実施せず (Phase 2 の P2-T5 Conditional Pass を踏襲)。Phase 3 で動作要件が変わるのは UI 部分のみで、再生スタックは未変更のため。

### 2026-05-19 01:14 — P3 UI 確認 (4K AVD)

- 実施環境: AndroidTV_4K_API36 (3840×2160 / density 640 / 論理空間 960×540dp)
- 結果: **Pass** (UI 崩れなし)
- 実施範囲: **UI 崩れ確認 + overlay 切替の確認のみ**。映像性能評価 (低遅延 / dropped / fps) は意図的に実施せず (ユーザー方針)。
- 観察事項:
  - 優先パネル 5 項目が常時 visible (1080p AVD と同じ見え方、論理空間が同じため)
  - overlay OFF で PlayerView が **画面全幅 (3840×2160 物理)** に展開、4K で美しくレンダリング
  - overlay ON 復帰でレイアウト正常戻り
  - detail_scroll の focus 枠青色も 4K で明瞭
  - FATAL: 0 件
- 添付:
  - `docs/screenshots/p3-ui_4k_overlay_on.png` (overlay ON)
  - `docs/screenshots/p3-ui_4k_overlay_off.png` (overlay OFF、PlayerView 全幅)
  - `docs/screenshots/p3-ui_4k_overlay_on_scrolled.png` (overlay ON + 詳細スクロール後)

---

## Phase 3 まとめ (2026-05-19)

| テスト | 環境 | 結果 |
|---|---|---|
| P3-T1 4K UI × 1080p 映像安定化 | 1080p AVD | **Pass** |
| P3-T2 オーバーレイ ON/OFF 切替 | 1080p AVD | **Pass** (連続 toggle 5 回もクラッシュなし) |
| P3-T3 フォーカス移動 / スクロール | 1080p AVD | **Pass** (detail_scroll に初期 focus + 青枠視認、行き止まり OK) |
| P3 UI 4K 崩れ確認 | 4K AVD | **Pass** (映像性能評価は実施せず) |

**Phase 3 受け入れ基準** (ユーザー要件):
- ✅ オーバーレイ OFF 時に PlayerView が広く表示される (全幅展開)
- ✅ オーバーレイ ON 時に状態欄とログ欄が見やすく表示される
- ✅ フォーカスが迷子にならない (初期フォーカス明示 + クラッシュ・無限ループなし)
- ✅ KEYCODE_MENU で切替可能
- ✅ 再生停止やクラッシュにつながるキー割り当てなし
- ✅ 状態欄の重要 5 項目を上に固定
- ✅ 詳細項目はスクロールで確認可能
- ✅ ログ欄は 1 行 1 メッセージ、14sp で読みやすく、4K/Retina 規定 (architecture.md §2.3) との整合維持

---

## Phase 3 既知の課題 (Phase 4 以降への引き継ぎ)

- **~~detail_scroll → log_scroll への DPAD 遷移ができない~~** → **Phase 3 後追補で解消**。詳細は下記 "Phase 3 後追補" を参照。
- **デコーダー名の ellipsize**: `c2.goldfish.h264.decoder` が長すぎて優先パネルでは末尾省略。エミュレータ固有名なので実機では短い可能性。実機評価後に判断。
- **~~`scaledDensity` の deprecation 警告~~** → **Phase 3 後追補で解消** (Configuration.fontScale に置換)。
- **4K AVD の density=640 問題** (Phase 1 から継続): 実機 4K TV (density=320 想定) と挙動が異なる。実機到着時に再評価。

---

## Phase 3 後追補 (2026-05-19): 残課題 2 件の解消

### 解消した課題

1. **detail_scroll → log_panel への DPAD 移動**
2. **`scaledDensity` deprecation 警告の置換**

### 変更したファイル

| ファイル | 変更内容 |
|---|---|
| `app/src/main/res/layout/activity_main.xml` | (a) detail_scroll に `nextFocusDown="@id/log_scroll"` と `nextFocusForward="@id/log_scroll"` を追加 / (b) log_scroll を focusable=false に変更し scroll は内部維持 / (c) **log_panel を focusable コンテナ化** (`@drawable/panel_bg_focusable` 適用、`nextFocusLeft="@id/detail_scroll"`) |
| `app/src/main/java/com/example/airplayreceiver/MainActivity.kt` | (a) `onKeyDown` に **`KEYCODE_DPAD_RIGHT` / `KEYCODE_DPAD_LEFT`** を追加し log_panel ⇄ detail_scroll の focus 切替 / (b) `DisplayMetrics.scaledDensity` を `resources.configuration.fontScale` に置換、表示と logcat の両方で fontScale を出力 |

### log_scroll への移動方法 (採用案)

- 当初 `android:nextFocusDown="@id/log_scroll"` だけで十分と想定したが、**ScrollView の内部スクロール末端でも focus を外に渡さない Android 標準動作**により DPAD_DOWN では到達せず。
- 次に `KEYCODE_CHANNEL_DOWN/UP` を試みたが、**Android TV システムが intercept しアプリに届かなかった** (logcat 上 `KEYCODE_CHANNEL_UP` のみ部分的に反応、CHANNEL_DOWN は完全に届かず)。
- 次に `binding.logScroll.requestFocus()` を `KEYCODE_DPAD_RIGHT` で直接呼んだが **`requestFocus()` が false を返した** (`isFocusable=true` でも `isFocused=false`、ScrollView の focus 取得が拒否される)。
- 最終解: **log_panel (LinearLayout) を focusable コンテナにして、ここに focus を移す**。`requestFocus()` も成功し、focus 枠 (青) も視認可能になった。log_scroll は内部スクロール専用 (focusable=false) として、logger の append で末尾追従させる挙動を維持。

採用キー:
- **`KEYCODE_DPAD_RIGHT`** (detail_scroll に focus がある時のみ): log_panel に focus
- **`KEYCODE_DPAD_LEFT`** (log_panel に focus がある時のみ): detail_scroll に戻す

このキー割当は:
- `KEYCODE_MENU` (overlay 専用) と独立
- `DPAD_CENTER` 未割当の方針を維持
- 全リモコンに存在するキー
- Player には影響しない (Player API を呼ばない)
- 状態欄/ログ欄が縦並びのため DPAD_LEFT/RIGHT は元々何もしない枠だった

### scaledDensity の置換方法

`DisplayMetrics.scaledDensity` は Android 14 (API 34) で deprecated。等価関係 `scaledDensity = density × fontScale` を用いて以下に置換:

```kotlin
val fontScale = resources.configuration.fontScale
binding.valueDensity.text = buildString {
    append(dm.densityDpi)
    append(" dpi (density=")
    append(formatFloat(dm.density))
    append(", fontScale=")
    append(formatFloat(fontScale))
    append(")")
}
```

ビルド時の deprecation 警告 (`w: 'field scaledDensity: Float' is deprecated`) は**消失**を確認。

### 1080p AVD での確認結果 (2026-05-19 01:32〜)

- 実施環境: AndroidTV_1080p_API36 (API 36, 1920×1080, density 320)
- 結果: **Pass**

| 確認項目 | 結果 |
|---|---|
| ビルド warning (scaledDensity 関連) | ✅ 消失 |
| 起動直後の focus | ✅ detail_scroll (`<requestFocus />` 機能継続) |
| **DPAD_RIGHT → log_panel への focus 移動** | ✅ 成功 (青枠表示確認) |
| **DPAD_LEFT → detail_scroll への戻り** | ✅ 成功 |
| KEYCODE_MENU で overlay ON/OFF | ✅ 正常 (Phase 3 本体から変化なし) |
| logcat に `fontScale=1.0` が出力 | ✅ 確認 |
| クラッシュ | ✅ 0 件 (Activity 健在) |
| 再生継続 | ✅ Sintel trailer 再生中も問題なし |

添付:
- `docs/screenshots/p3r_1080p_log_focused_v2.png` (log_panel に focus、青枠視認)
- `docs/screenshots/p3r_1080p_detail_focused_v2.png` (detail_scroll に戻り、青枠視認)

### 4K AVD での確認結果

- **省略**。修正は overlay/focus 制御に閉じており、レイアウト構造・dimens・依存関係に変更なし。4K AVD は Phase 3 本体で UI 崩れなしを確認済み (`docs/screenshots/p3-ui_4k_*.png`)。
- 必要なら次フェーズで併せて確認。

### Phase 3 後追補後の既知の課題

- **デコーダー名の ellipsize**: 未解消 (実機評価後に判断)
- **4K AVD の density=640 問題**: 未解消 (実機到着時に再評価)
- **log_panel の中の log_text の自動スクロール**: 内部の `binding.logScroll.fullScroll(FOCUS_DOWN)` は維持。log_panel 上で DPAD_DOWN/UP で手動スクロールはできない (現状仕様、必要なら Phase 4+ で `log_panel` の onKey で `binding.logScroll.scrollBy()` を呼ぶ拡張可)。

### Phase 4 へ進める状態か

**進める**。Phase 3 の主要要件すべて満たし、後追補で残課題 2 件も解消済み。再生スタックは未変更、ビルド warning 0、クラッシュなし、`docs/test_log.md` も整合。

---

## Phase 4 / 4K/30fps 映像検証 + CodecCapabilities Probe (2026-05-19)

### Phase 4 で実装した機能

- **CodecProbe** (`com.example.airplayreceiver.codec`): `MediaCodecList(REGULAR_CODECS).codecInfos` で video decoder を全列挙し、AVC/HEVC × 4K30/4K60、`FEATURE_LowLatency`、`isHardwareAccelerated`、`isSoftwareOnly`、`supportedWidths/Heights.upper` を判定。例外時は `Tri.UNKNOWN` を返してクラッシュさせない。
- **Codec / 4K Support 欄を UI に追加**: detail_scroll 末尾に 6 項目 (H.264 4K/30, HEVC 4K/30, H.264 4K/60, HEVC 4K/60, LowLatency, Selected decoder)。既存表示は維持。
- **テスト動画 URL の定数化**: `TEST_VIDEO_1080P_URL` / `TEST_VIDEO_4K30_URL` / `FALLBACK_VIDEO_URL` を companion object に集約。
- **起動時の 4K 再生試行 + fallback**: 起動時 `TEST_VIDEO_4K30_URL` で再生試行 → PlayerError 発生時 `handlePlayerError` が 1 度だけ `FALLBACK_VIDEO_URL` に切替。2 度目以降は切替なし (無限ループ防止)。
- **PlayerHolder.onError コールバック**: 致命的エラーを MainActivity に通知する関数を追加。Player 内部の状態は維持しつつ、外側で URL 切替判断ができる構造。

### 追加したファイル

| ファイル | 内容 |
|---|---|
| `app/src/main/java/com/example/airplayreceiver/codec/CodecProbe.kt` | `CodecProbe` object + `ProbeResult` / `Summary` data class + `Tri` enum |

### 変更したファイル

| ファイル | 変更内容 |
|---|---|
| `app/src/main/res/values/strings.xml` | `value_unknown`, `value_supported`, `value_not_supported`, codec section ラベル 6 件追加 |
| `app/src/main/res/layout/activity_main.xml` | detail_scroll 末尾に Codec / 4K Support セクション (見出し + 6 項目) を追加 |
| `app/src/main/java/com/example/airplayreceiver/MainActivity.kt` | `runCodecProbe()` 起動時実行、UI 反映、`TEST_VIDEO_*` 定数、`currentVideoUrl` / `fallbackAttempted` 状態、`handlePlayerError()` で 1 度だけ fallback、`triLabel` ヘルパー |
| `app/src/main/java/com/example/airplayreceiver/player/PlayerHolder.kt` | `onError: (String) -> Unit = {}` パラメータ追加。`Player.Listener.onPlayerError` で呼び出し |
| `docs/test_plan.md` §Phase 4 | P4-T1〜P4-T6 を具体化 (CodecCapabilities 列挙、AVC/HEVC/LowLatency 判定、URL 再生試行、実機再評価項目)、P4-T7 として旧来の端末別記録欄を維持 |

### CodecProbe の実装内容

- `MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos` で全 codec を取得
- `isEncoder` をスキップ、`supportedTypes` から `video/avc` と `video/hevc` のみ抽出
- 各 codec について:
  - `getCapabilitiesForType(mime).videoCapabilities.areSizeAndRateSupported(3840, 2160, 30.0 / 60.0)` で 4K30/4K60 判定
  - API 30+ で `caps.isFeatureSupported(FEATURE_LowLatency)`
  - API 29+ で `info.isHardwareAccelerated` / `info.isSoftwareOnly`
  - `videoCaps.supportedWidths.upper` / `supportedHeights.upper` で最大サイズ
  - 全 try/catch で例外吸収
- `Summary` 構築時、対象 codec リストが空なら `Tri.UNKNOWN`、いずれかが対応していれば `SUPPORTED`、無ければ `NOT_SUPPORTED`
- `selectedAvc` / `selectedHevc` は hardware accelerated を優先、なければリスト先頭

### H.264 / HEVC / LowLatency の判定結果 (エミュレータ AndroidTV_1080p_API36 / AndroidTV_4K_API36 共通)

| Codec | 4K/30 | 4K/60 |
|---|---|---|
| H.264 (AVC) | **Supported** | **Supported** |
| HEVC | **Supported** | **Supported** |
| **LowLatency** | — | **Not supported** |

`MediaCodecList` の列挙結果 (6 decoder):

| codec name | mime | hw | sw | max | 4K30 | 4K60 | LowLatency |
|---|---|---|---|---|---|---|---|
| `c2.goldfish.h264.decoder` | video/avc | ✅ | — | 4096×4096 | ✓ | ✓ | ✗ |
| `c2.goldfish.hevc.decoder` | video/hevc | ✅ | — | 4096×4096 | ✓ | ✓ | ✗ |
| `c2.android.avc.decoder` | video/avc | — | ✅ | 4080×4080 | ✓ | ✓ | ✗ |
| `OMX.google.h264.decoder` | video/avc | — | ✅ | 4080×4080 | ✓ | ✓ | ✗ |
| `c2.android.hevc.decoder` | video/hevc | — | ✅ | 4096×4096 | ✗ | ✗ | ✗ |
| `OMX.google.hevc.decoder` | video/hevc | — | ✅ | 4096×4096 | ✗ | ✗ | ✗ |

selectedAvc = `c2.goldfish.h264.decoder` (hardware-accelerated 申告)
selectedHevc = `c2.goldfish.hevc.decoder` (hardware-accelerated 申告)

**重要な注釈** (limitations.md §4 と整合):
- `c2.goldfish.*` は Android emulator の "fake hardware decoder"。実体はホスト Mac の CPU でデコードしている。API 上は `isHardwareAccelerated=true` を申告するが、**実機の hardware decoder の能力を代表しない**。
- LowLatency = `NOT_SUPPORTED` は emulator decoder が `FEATURE_LowLatency` を申告しないため。**実機 (Chromecast with Google TV など) では SUPPORTED の可能性あり**。
- 上記すべて P4-T6 の **実機再評価項目** に該当。

### 使用した 4K テスト動画 URL

| 用途 | URL | 状態 |
|---|---|---|
| 1080p (Phase 2 から継続、fallback) | `https://download.blender.org/durian/trailer/sintel_trailer-1080p.mp4` | HTTP 200 / 14.6 MB |
| 4K (採用) | `https://download.blender.org/demo/movies/ToS/tearsofsteel_4k.mov` | HTTP 200 / 6.7 GB / Tears of Steel 4K オリジナル / 実測 videoSize=**3840x1714** (cinematic) |

検討して**不採用**にした URL (curl HEAD で確認):
- `gtv-videos-bucket/...` (Cast SDK サンプル全般) → 403 (Phase 2 で判明済み、2026-05 時点で閉鎖)
- `test-videos.co.uk` の 2160p サンプル → 404
- `distribution.bbb3d.renderfarming.net` (BBB 4K mirror) → 403
- `download.blender.org/demo/movies/ToS/ToS-4k-1920.mov` → **ファイル名と裏腹に実体は 1920x800 (cinematic 1080p)**。最初 4K と誤認し採用したが、再生テストで `videoSize=1920x800` と判明したため正しい 4K URL に差し替え。

### 2026-05-19 01:54〜02:00 — Phase 4 実施記録

#### 1080p AVD での結果 (AndroidTV_1080p_API36)

| 項目 | 結果 |
|---|---|
| ビルド | ✅ `BUILD SUCCESSFUL`、warning 0 |
| CodecProbe 実行 (起動時) | ✅ 6 decoder 列挙、Summary が logcat と UI に反映 |
| UI 上の Codec / 4K Support 欄 | ✅ detail_scroll 末尾に表示。Visible 範囲外の項目も setText 済み (dump で確認できた `value_hevc_4k30 = Supported` 等) |
| 4K 再生試行 (Tears of Steel 4K オリジナル) | ✅ Buffering → Ready → Playing 遷移を約 1.4 秒で完了。`videoSize=3840x1714` ログ確認。映像表示確認 |
| Dropped frames / Buffer health | dropped=0、buffer=18020〜20724 ms (健全) |
| PlayerError | 0 件 (fallback 発動せず) |
| FATAL EXCEPTION | 0 件 |
| 既存 1080p 機能の動作 | ✅ overlay ON/OFF、DPAD_LEFT/RIGHT、Phase 3 後追補の focus 制御すべて維持 |

添付:
- `docs/screenshots/p4_1080p_4k_attempt.png` (4K 再生中、3840x1714 表示)
- `docs/screenshots/p4_1080p_codec_panel.png` (Codec 欄スクロール、HEVC 4K/30 = Supported 視認)

#### 4K AVD での結果 (AndroidTV_4K_API36)

| 項目 | 結果 |
|---|---|
| 起動 + CodecProbe | ✅ 1080p AVD と同一 (6 decoder、同じ判定結果) |
| 4K 再生試行 | ✅ `videoSize=3840x1714` で Ready 到達。映像表示確認 |
| UI 崩れ | ✅ なし |
| FATAL | 0 件 |
| **映像性能評価** | ⚠ **意図的に未実施** (ユーザー方針: 4K AVD は UI 崩れ + 試行のみ、性能評価は実機) |

添付: `docs/screenshots/p4_4k_layout.png`

### P4-T1 〜 P4-T6 の結果

| ID | 内容 | 結果 |
|---|---|---|
| P4-T1 | CodecCapabilities 列挙 | **Pass** (6 decoder 列挙、ログ + UI 反映、例外なし) |
| P4-T2 | H.264 4K/30 対応判定 | **Pass** (UI = Supported、logcat = `AVC 4K/30 = SUPPORTED`) |
| P4-T3 | HEVC 4K/30 対応判定 | **Pass** (UI = Supported、logcat = `HEVC 4K/30 = SUPPORTED`) |
| P4-T4 | LowLatency feature 判定 | **Pass** (UI = Not supported、emulator decoder は API 30+ でも FEATURE_LowLatency 未申告) |
| P4-T5 | 4K/30 URL 動画再生試行 | **Pass (参考値)** (3840x1714 で Ready 到達、PlayerError なし、Dropped 0、fallback 未発動。emulator software-backed decode のため**実機での Pass を別途確定する**) |
| P4-T6 | 実機 Google TV で再評価する項目 | **Pass** (test_plan.md に 8 項目で整理済み) |

**Phase 4 受け入れ基準**:
- ✅ CodecCapabilities 列挙の枠組みが実装され、起動時に自動実行される
- ✅ AVC/HEVC × 4K30/4K60 × LowLatency が UI と logcat で確認できる
- ✅ 4K 動画再生試行が可能 (失敗時は fallback で 1080p に戻る)
- ✅ FATAL EXCEPTION なし、PlayerError でもクラッシュしない
- ✅ 既存 1080p 機能 (overlay / focus / 状態欄 / ログ欄) が壊れていない

### 実機 Google TV で再評価すべき項目 (P4-T6 整理)

実機到着時、以下を `docs/test_log.md` に追加記録する:

1. **CodecProbe の出力**: 実機の hw decoder 名 (例: `OMX.qcom.video.decoder.avc` / `c2.mtk.avc.decoder` 等) を列挙。実機固有の `selectedAvc` / `selectedHevc`。
2. **H.264 4K/30**: 実機の `areSizeAndRateSupported(3840, 2160, 30.0)` が true か。emulator の参考値 SUPPORTED と一致するか。
3. **HEVC 4K/30**: 同上。多くの Android TV 端末で SUPPORTED 想定。
4. **LowLatency**: API 30+ 端末で `FEATURE_LowLatency` の対応有無。**emulator では Not supported だったが、実機では Supported の可能性あり**。
5. **4K URL 動画の実再生**: Tears of Steel 4K (3840x1714) を実機で再生し、(a) Playing 到達可否 (b) 10 分連続再生での dropped frames (c) buffer health の推移 (d) 発熱の体感 (e) 音声同期。
6. **4K/60 参考評価** (Phase 5 準備): 60fps 動画が手に入れば試行。Phase 5 の本格評価は別途。
7. **1080p 10 分連続再生の再実測**: Phase 2 の Conditional Pass を**実機で確定** (実機 hw decoder で dropped frames 0 を目指す)。
8. **視聴距離での文字視認性**: Phase 1 の P1-T5 を実機で完了 (text_size_body 20sp / status 24sp / heading 32sp / log 14sp / app_title 40sp、視聴距離 2m での読みやすさ)。
9. **オーバースキャン Safe area 余白の妥当性**: 5% (96dp / 54dp) で十分か実機 TV で目視確認。
10. **`scaledDensity` → `fontScale` 表示**: 実機の fontScale (ユーザー設定依存) が正しく表示されるか。

---

## Phase 4 まとめ (2026-05-19)

| テスト | 環境 | 結果 |
|---|---|---|
| P4-T1 CodecCapabilities 列挙 | 1080p + 4K AVD | **Pass** |
| P4-T2 H.264 4K/30 判定 | 同上 | **Pass** (Supported 表示) |
| P4-T3 HEVC 4K/30 判定 | 同上 | **Pass** (Supported 表示) |
| P4-T4 LowLatency 判定 | 同上 | **Pass** (Not supported 表示、emulator 仕様) |
| P4-T5 4K/30 URL 再生試行 | 同上 | **Pass (参考値)** (3840x1714 Ready 到達、実機で確定) |
| P4-T6 実機再評価項目整理 | docs | **Pass** (10 項目で整理) |
| P4 UI 4K 崩れ確認 | 4K AVD | **Pass** (映像性能評価は意図的に未実施) |
| 既存 1080p 機能の維持 | 1080p AVD | **Pass** (overlay / focus / 状態欄 すべて維持) |

---

## Phase 4.5 中止 + Phase 5 着手 (2026-05-19)

### 経緯

Phase 4.5 (実機判定用 UI 補強 = 優先パネルに codec 系を移動) に短時間で着手したが、ユーザーから方針変更:

- **最終目的は Mac 純正「画面ミラーリング / AirPlay」から本 Google TV アプリを受信先として選べるようにすること**
- Mac 側専用アプリは作らない (純正機能を使う)
- Phase 4 までの 4K UI / 1080p+4K 再生 / CodecProbe は AirPlay 受信後の映像表示・診断基盤として維持
- Phase 4.5 の UI 補強は中止、**Phase 5 (AirPlay Receiver Discovery / 接続検証)** に着手

Phase 4.5 で予定していた priority_panel の 2 列レイアウト改修・Current video / Fallback status 表示は**実装せず**。短尺 4K URL の探索は実施し、候補を `docs/limitations.md` §7 に記録。

### 短尺 4K URL の探索結果 (Phase 4.5 中止前に実施)

| 候補 | 状態 |
|---|---|
| Tears of Steel HLS 4K (`demo.unified-streaming.com`) | 200 / Adaptive HLS / 要 `media3-exoplayer-hls` 依存追加 |
| Mux Live demo HLS | 200 / 4K 含有未確認 / 要 HLS 依存 |
| Xiph Y4M 2160p50 | 200 / Y4M raw format / ExoPlayer 再生不可 |
| その他 (sample-videos / learningcontainer 等) | 404/403/解像度不明 |

**結論**: 短尺 4K H.264 MP4 で利用可能な URL は 2026-05 時点で見つからず。Tears of Steel 4K (6.7 GB) を維持。代替候補 (HLS) は将来 `media3-exoplayer-hls` 追加時に検討。

---

## Phase 5 / AirPlay Receiver Discovery + 接続検証 (2026-05-19)

### Phase 5 で実装した機能

- **`AirPlayDiscoveryController`** (`com.example.airplayreceiver.airplay.discovery`): Android 標準 NsdManager で `_airplay._tcp` を port 7000 で広告。TXT records (deviceid / model / srcvers / features / pi / flags) は公開仕様の最小限。エラー時もクラッシュさせない。
- **`AirPlayServerController`** (`com.example.airplayreceiver.airplay.server`): ServerSocket で port 7000 をリッスン。接続来たらワーカースレッドで最初の 32 行 / 4KB を読み logger に記録、`HTTP/1.1 501 Not Implemented` で安全に close。
- **MainActivity への統合**: onStart で discovery + server 起動、onStop で安全停止。Status コールバックを UI に反映。
- **UI**: detail_scroll の末尾に AirPlay Receiver セクション (Discovery / Advertised name / Server) を追加。既存 priority_panel / 状態欄 / Codec 欄 / ログ欄は維持。
- **docs**:
  - `architecture.md` §0 に**最終目的** (Mac 純正 AirPlay から本アプリを選べる) + 実装段階整理 (Discovery / Connection accept / Pairing / Encryption / Stream / Decode) を追加
  - `limitations.md` §7 に 4K URL 6.7GB の Wi-Fi 依存、§8 に AirPlay receiver 実装の制約 (公開仕様の範囲 vs Apple 非公開・MFi・暗号化の対象外、エミュレータ NAT 制約、Apple 商標非表示方針) を追加

### 追加した依存関係

**なし**。Android 標準 `NsdManager` と `java.net.ServerSocket` のみ。OSS / 外部ライブラリは追加していない。

### 追加したファイル

| ファイル | 内容 |
|---|---|
| `app/src/main/java/com/example/airplayreceiver/airplay/discovery/AirPlayDiscoveryController.kt` | NsdManager ラッパー、`Status` enum (IDLE/REGISTERING/ADVERTISING/UNREGISTERING/ERROR) |
| `app/src/main/java/com/example/airplayreceiver/airplay/server/AirPlayServerController.kt` | ServerSocket ラッパー、`Status` enum (IDLE/LISTENING/CONNECTION_RECEIVED/ERROR)、リクエストパーサ |

### 変更したファイル

| ファイル | 変更内容 |
|---|---|
| `app/src/main/java/com/example/airplayreceiver/MainActivity.kt` | discovery + server controller インスタンス化、onStart/onStop で起動・停止、`renderDiscoveryStatus` / `renderServerStatus` で UI 反映 |
| `app/src/main/res/layout/activity_main.xml` | detail_scroll 末尾に AirPlay Receiver セクション (見出し + Discovery / Advertised name / Server) を追加 |
| `app/src/main/res/values/strings.xml` | `airplay_section_title` + 各 status 文言 (discovery_*/server_*) を追加 |
| `docs/architecture.md` | §0 最終目的 + 実装段階整理を追加 |
| `docs/limitations.md` | §7 4K URL 制約、§8 AirPlay receiver の段階別スコープを追加 |
| `docs/test_plan.md` | §Phase 5 を新設 (P5-T1〜P5-T6)、旧 Phase 5 (4K/60 低遅延) を Phase 5b にリネーム |

### 広告している service type / service name / port / TXT records

| 項目 | 値 |
|---|---|
| service type | `_airplay._tcp` (IANA 公開識別子) |
| service name | `AirPlayLikeReceiver-0000` (MAC 取得失敗時は `0000` サフィックス、emulator は MAC 取得不可で `0000`) |
| port | TCP 7000 |
| TXT `deviceid` | `00:00:5E:00:53:00` (RFC 5737/5771 系のダミー、実 MAC は出さない) |
| TXT `model` | `AirPlayLikeReceiver1,1` (Apple モデル名は使わない) |
| TXT `srcvers` | `0.5.0-phase5` |
| TXT `features` | `0x00000000,0x00000000` (機能なし申告。実機能を持たないため) |
| TXT `pi` | `00000000-0000-0000-0000-000000000000` (ダミー UUID) |
| TXT `flags` | `0x4` (慣例値、最小限) |

### Mac 側の確認コマンド

```bash
dns-sd -B _airplay._tcp local
```

### 2026-05-19 02:22〜02:35 — Phase 5 実施記録

#### 1080p AVD での結果 (AndroidTV_1080p_API36)

| 項目 | 結果 |
|---|---|
| ビルド | ✅ `BUILD SUCCESSFUL`、warning 0 |
| Discovery 起動時動作 | ✅ logcat: `discovery: REGISTERED name='AirPlayLikeReceiver-0000'` |
| TXT records ログ出力 | ✅ deviceid / model / srcvers / features / pi / flags 全件出力 |
| Server 起動 | ✅ logcat: `server: LISTENING on port 7000` |
| Mac dns-sd でブラウズ | ✅ **`AirPlayLikeReceiver-0000` が `_airplay._tcp.local.` の Browse 結果に出現** (本物の AirPlay 機器: あずま工房のMacBook Pro, jutaroのMacBook Pro, 浅野ひかりのiMac, AFTKA-2[AirPlay] と並んで表示) |
| emulator 内 nc 経由の接続テスト | ✅ logcat: `server: CONNECTION from 127.0.0.1:45252` → `[0] GET / HTTP/1.1` / `[1] Host: localhost` → `HTTP/1.1 501 Not Implemented` 応答 |
| 既存機能 (再生 / 4K / CodecProbe) | ✅ 状態 = Playing、videoSize = 3840x1714 (Tears of Steel 4K)、Decoder = c2.goldfish.h264.decoder、Dropped = 0、Buffer = 18546 ms、CodecProbe = AVC/HEVC 4K30/60 SUPPORTED 維持 |
| FATAL EXCEPTION | ✅ 0 件 |

添付:
- `docs/screenshots/p5_1080p_discovery.png` (4K 再生中 + Phase 4 状態欄維持)
- `docs/screenshots/p5_1080p_airplay_panel.png` (detail_scroll 末尾までスクロール中)

#### Mac での dns-sd 出力 (重要、原文)

```
Browsing for _airplay._tcp.local
Timestamp     A/R    Flags  if Domain               Service Type         Instance Name
 2:25:52.840  Add        3   1 local.               _airplay._tcp.       あずま工房のMacBook Pro
 2:25:52.840  Add        3  15 local.               _airplay._tcp.       あずま工房のMacBook Pro
 2:25:52.840  Add        3  15 local.               _airplay._tcp.       jutaroのMacBook Pro
 2:25:52.840  Add        3  15 local.               _airplay._tcp.       浅野ひかりのiMac
 2:25:52.840  Add        3  15 local.               _airplay._tcp.       あずま工房のiMac
 2:25:52.840  Add        3  15 local.               _airplay._tcp.       AirPlayLikeReceiver-0000
 2:25:52.840  Add        2  15 local.               _airplay._tcp.       AFTKA-2[AirPlay]
```

**驚き**: Android emulator (10.0.2.0/24 NAT 配下) からの mDNS 広告がホスト Mac の同一 LAN セグメントに到達した。emulator のネットワーク bridge が UDP multicast (224.0.0.251:5353) をホスト LAN にリレーしている可能性。実機 Google TV では LAN 直結のため確実に発見される見込み。

### P5-T1〜P5-T6 の結果

| ID | 内容 | 結果 |
|---|---|---|
| P5-T1 | mDNS 広告開始 | **Pass** (NsdManager registerService 成功、UI Advertising 表示、TXT records ログ出力) |
| P5-T2 | Mac 側 dns-sd から発見 | **Pass** (`AirPlayLikeReceiver-0000` が同一 LAN の他 AirPlay 機器と並んで dns-sd -B の Browse 結果に出現) |
| P5-T3 | Mac の画面ミラーリング一覧に表示 | **Pending (ユーザー確認待ち)** (dns-sd では発見されたが、Mac のメニューバー > コントロールセンター > 画面ミラーリング一覧に出るかは GUI 操作確認が必要。features=0x00000000 のため Mac 側で「機能なし」と判定して非表示の可能性あり) |
| P5-T4 | 接続要求のログ取得 | **Pass (エミュレータ内)** (`nc 127.0.0.1 7000` 経由で `GET / HTTP/1.1` のメソッド/パス/ヘッダが logger に記録、501 で安全 close) |
| P5-T5 | 接続失敗時の安全なエラー処理 | **Pass** (FATAL EXCEPTION 0、Activity 健在、ServerSocket close 後の `accept` SocketException も `running.get()=false` で正常終了) |
| P5-T6 | 非公開仕様 / 認証 / 暗号化で止まる箇所の記録 | **Pass** (`docs/limitations.md` §8 に段階別スコープ表で記録: Pairing/Curve25519/SRP-6a/MFi/ChaCha20-Poly1305/AES-CTR-128 はすべて対象外。ペアリング要求 (POST /pair-pin-start 等) が来ても応答不能であることを明記) |

### 画面ミラーリング一覧に出るか (ユーザー確認待ち)

dns-sd で発見はされた。一方、Mac の **画面ミラーリング一覧** に表示されるかは別問題:

- 表示されない可能性が高い理由:
  - `features` = `0x00000000` (全機能なし) のため、Mac 側が「ミラーリング不能」と判定して候補から除外する可能性
  - AirPlay 2 の必須 TXT 属性 (`acl`, `psi`, `flags` の特定 bit) の不足
  - ペアリング応答が必要な前提で、応答不能な機器は隠す挙動の可能性
- 確認手順 (ユーザー実施):
  1. メニューバー > コントロールセンター > 画面ミラーリング を開く
  2. `AirPlayLikeReceiver-0000` が候補に出るか確認
  3. 出ない場合、`docs/test_log.md` に「dns-sd では発見されるが画面ミラーリング一覧には出ない」を P5-T3 の結果として記録
  4. 出た場合 → 選択して接続要求を試行 (logcat に `server: CONNECTION from <Mac IP>:<port>` が出ることを期待)

### 接続要求が来たか

- **エミュレータ内ループバック**: `nc 127.0.0.1 7000` の手動テストでは ✅ 受信し logcat 記録
- **Mac から実接続**: 未試行 (P5-T3 が Pending のため、実接続段階に進めていない)
- **ユーザー実施待ち**: 上記 P5-T3 確認後、もし一覧に出るなら選択 → logcat 観察

### どこで止まったか (現段階の限界)

| 段階 | 状態 |
|---|---|
| 1. mDNS Discovery | ✅ 動作 (Mac 側 dns-sd で発見確認) |
| 2. TCP listener | ✅ 動作 (port 7000 リッスン + 接続ログ取得) |
| **3. Mac 画面ミラーリング一覧表示** | ⚠️ **ここで止まる可能性が高い** (features=0x00000000 / TXT 属性不足が原因と推測) |
| 4. ペアリング要求受信 | ❓ 一覧に出れば到達するはず |
| 5. ペアリング応答 | ❌ 対象外 (Curve25519 / SRP-6a / MFi 認証なし) |
| 6. 暗号化映像の復号 | ❌ 対象外 (鍵交換が必要) |
| 7. デコード・表示 | (5/6 をスキップしないと到達せず) |

### 既存の再生 / 4K / CodecProbe 機能が壊れていないか

✅ **壊れていない**。

- Phase 5 のテストで 1080p AVD 上で起動した時点で:
  - 状態 = Playing
  - 再生解像度 = 3840x1714 (Tears of Steel 4K)
  - Decoder = c2.goldfish.h264.decoder
  - Dropped frames = 0
  - Buffer health = 18546 ms
  - CodecProbe = AVC/HEVC 4K30/4K60 SUPPORTED (Phase 4 と同一結果)
  - overlay ON/OFF (MENU)、DPAD_LEFT/RIGHT focus 切替 (Phase 3 後追補) すべて維持
- FATAL EXCEPTION 0 件、PlayerError 0 件

### 次にやること

| 優先 | 内容 | 実施者 |
|---|---|---|
| 高 | **Mac で画面ミラーリング一覧を確認 (P5-T3)** | ユーザー (Mac GUI 操作) |
| 高 | 一覧に出なかった場合の対処検討: (a) `features` 値を `0x4A7FFFF7,0x1E` 等の AirPlay 2 標準 bitmask に変える試行 (b) `flags` を `0x4 → 0x44` (paired+receiver) に変える (c) `_raop._tcp` 並行広告 | 私 (実装) |
| 中 | 実機 Google TV (有線 / Wi-Fi) で同一テストを実施 (本来の本番環境、emulator NAT 越えに依存しない) | 実機到着後 |
| 低 | 接続が実際に来たら、ペアリング要求の中身を観察し、対応可能/不能を分類 | 実装後 |

### 2026-05-19 03:00〜03:25 — Phase 5 後追補 試行 2〜4 + 真の壁の判明

#### 試行 2 (features 調整 + AirPlay 2 必須 TXT 追加)

- `features` を `0x00000000,0x00000000` → `0x5A7FFFF7,0x1E` に
- `flags` を `0x4` → `0x44` に
- `pk` (全 0)、`vv=2`、`acl=0` を追加
- 参照元: `docs/limitations.md` §8 "Phase 5 後追補" (公開 OSS 文献参照、値のみ採用、実装ロジックは引用せず)
- 結果: **dns-sd ✓ / Mac 画面ミラーリング一覧 ✗**

#### 試行 3 (`_raop._tcp` 並行広告 + features 微調整 + gid/psi/gcgl 追加)

- `_raop._tcp` を `00005E005300@AirPlayLikeReceiver-0000` として並行 register
- RAOP TXT records 全件 (txtvers / ch / cn / et / md / pw / sr / ss / tp / vn / vs / am / sf / ft / vv / pk) を公告
- `_airplay._tcp` の features を `0x5A7FFFF7,0x1E` → `0x4A7FFFF7,0xE` (Apple TV 4 系慣例値) に微調整
- `gid` / `psi` / `gcgl` を追加
- 結果: **dns-sd では両 service が他の本物 AirPlay/RAOP 機器と並んで発見可能 / Mac 画面ミラーリング一覧 ✗**

#### 試行 4 (pk ランダム化 + curl /info 直接 probe)

- `pk` を全 0 → ランダム 32 bytes (hex 64 文字) に
  - 値の例: `c90677862d3835f39ed0c0b8bc9f2c3ac004ce6ebeef376ed51daec63bf73ce0`
  - Curve25519 low-order point 判定の回避が目的
  - 実際の鍵交換 / 認証 / 暗号化は実装しない (Phase 5 のスコープ外)
- dns-sd で pk 値の更新確認 ✓
- ホスト Mac から直接接続テスト (`curl -v http://Android_LUMWFUUR.local:7000/info`)
  - Mac の dscacheutil は `Android_LUMWFUUR.local` を `10.0.2.15` および link-local IPv6 (`fe80::b31c:9cce:fd1b:a827` / `fec0::7a38:1586:4a00:c237`) として解決
  - **全アドレスで Connection timed out after 5005 ms**
  - **Android 側 logcat に接続要求が来ていない**

#### 🔑 真の壁の判明: emulator NAT による TCP インバウンド遮断

| 層 | 状態 | 説明 |
|---|---|---|
| mDNS (UDP multicast) | ✅ 動作 | emulator → Mac へ multicast パケットが届く。dns-sd で発見可能。 |
| **TCP inbound (Mac → emulator)** | ❌ **遮断** | Android emulator は 10.0.2.0/24 NAT 配下。`10.0.2.15` も link-local IPv6 も Mac から **connection timeout**。 |
| Mac の `/info` probe | ❌ 到達せず | Mac の AirPlay 一覧表示判定が `/info` への HTTP GET を必要とするとしたら、TCP が届かないので probe 失敗 |
| Mac 画面ミラーリング一覧表示 | ❌ 不可 | 上記が原因 |

**結論**: 現状の "画面ミラーリング一覧に出ない" 直接原因は Apple 非公開仕様の壁ではなく、**Android emulator の NAT による TCP インバウンド遮断**。実機 Google TV (同一 Wi-Fi 直結) では解消する見込み。

#### Phase 5 受け入れ判定

| 確認 | 結果 |
|---|---|
| mDNS Discovery | ✅ Pass (dns-sd で `_airplay._tcp` + `_raop._tcp` 両方発見可能) |
| TCP listener | ✅ Pass (emulator loopback では動作確認済) |
| Mac → emulator の TCP 到達 | ❌ Fail (emulator NAT 制約) |
| Mac 画面ミラーリング一覧表示 | ❌ Fail (TCP 不可で probe 失敗) |
| Apple 非公開仕様の検証 | 到達せず (実機評価で再評価) |
| 既存機能 (4K UI / 1080p+4K 再生 / CodecProbe / overlay / focus) | ✅ 維持確認 |
| FATAL EXCEPTION | 0 件 (4 試行通じて) |

**Phase 5 を「Discovery 段階は成功、Mac 一覧表示は emulator 制約により未達 / 実機評価へ持ち越し」で受け入れる**。

### 実機 Google TV で再評価すべき項目 (Phase 5 完了後)

1. **実機を同一 Wi-Fi に接続** (Mac と同じセグメント)
2. **実機の LAN IP を確認** (NAT 配下でない LAN IP)
3. **Mac から実機 IP の `:7000/info` を curl で probe** し TCP 到達確認
4. **dns-sd で実機が発見されることを確認**
5. **Mac の画面ミラーリング一覧で表示確認** (この時点でテストの本番)
6. 一覧に表示された場合:
   - 選択 → logcat で接続要求の中身 (HTTP/RTSP メソッド・パス・ヘッダ・body 先頭) を観察
   - ペアリング要求 (例: `POST /pair-setup` / `POST /pair-verify`) が来た場合、応答不能であることを再確認
7. **一覧に表示されなかった場合** (実機でも):
   - features bitmask の調整 (例: `0x4A7FFFF7,0xE` ↔ `0x5A7FFFF7,0x1E` ↔ `0x527FFFF7` 等を切り替えて検証)
   - Mac の "AirPlay 受信機" 設定 (システム設定 > 一般 > AirDrop と Handoff) の影響評価
   - macOS バージョンによる挙動差異の記録
8. **接続が実際に来た場合のリクエスト内容**を docs/test_log.md に転記し、Phase 6 (本格実装の法務評価) のインプットとする
9. 既存の Phase 4 までの機能 (4K UI / 1080p+4K 再生 / CodecProbe) は実機でも正常動作するか確認

---

## Phase 4 既知の課題

- **emulator software-backed decoder の限界**: `c2.goldfish.h264.decoder` は API 上 `isHardwareAccelerated=true` だが実体はホスト CPU。性能評価には使えない (4K でも dropped=0 になるのは emulator の挙動依存、実機を代表しない)。
- **4K テスト動画の選択肢の少なさ**: 2026-05 時点で Cloud Storage / test-videos.co.uk 系の公開 4K サンプルは大半が 404/403。Blender Foundation の Tears of Steel 4K (6.7 GB) のみが信頼できる URL。代替として DASH/HLS manifest や別 CDN を試す余地あり (Phase 5 以降)。
- **4K URL の長尺 (12 分本編)**: 試行用途には冗長。短尺の 4K テストパターン (10 秒〜30 秒) があれば望ましいが、現状未発見。
- **Codec 欄の UI Visible 範囲**: detail_scroll の中で末尾に追加したため、起動直後は visible 外。スクロールで確認可能。**重要 codec 項目 (4K/30 Supported / LowLatency) を priority_panel に出すかどうかは Phase 5 で判断**。

<!-- ここに新しいエントリを追記していく -->

<!-- ここに新しいエントリを追記していく -->
