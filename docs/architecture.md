# Architecture / 設計方針

本ドキュメントは Phase 0 の成果物として、4K / Retina 対応方針と全体アーキテクチャを示す。

実装に入る前の **方針合意のための文書** であり、コードに対する拘束力を持つ。後続フェーズで方針を変える場合は本ドキュメントを更新する。

---

## 0. 最終目的 (Phase 5 で明確化)

**Mac の純正「画面ミラーリング / AirPlay」から、本 Google TV アプリを受信先として選べるようにする**こと。

つまり:

- Mac 側の専用アプリは**作らない**。Mac の純正 AirPlay 機能をそのまま使う。
- 本プロジェクトは **Android TV / Google TV アプリのみ**で完結する。
- このアプリが mDNS / Bonjour 上で AirPlay receiver 候補として公告し、Mac から発見・接続できる状態を目指す。
- 公式 AirPlay 互換 / MFi 認証 / DRM 解除は対象外 ([limitations.md](limitations.md) §1 §2 維持)。

### 実装段階の整理

| 段階 | 内容 | 本プロジェクトのスコープ |
|---|---|---|
| 1. Discovery | mDNS で `_airplay._tcp` をローカルネットに広告 | **Phase 5 で実装** (Android NsdManager) |
| 2. Connection accept | HTTP/RTSP 風の TCP listener (port 7000) | **Phase 5 で実装** (ServerSocket、応答は最小限) |
| 3. Pairing / Authentication | Curve25519 / SRP-6a / MFi 認証 | **対象外** (非公開仕様 / ライセンス壁) |
| 4. Encryption | ChaCha20-Poly1305 / AES-CTR-128 | **対象外** (認証なしでは復号不能) |
| 5. Video stream parsing | H.264 NAL Units の受信・解凍 | **対象外** (認証経由でないと届かない) |
| 6. Audio stream parsing | AAC / ALAC の受信 | **対象外** (同上) |
| 7. Decode and display | デコード後の映像表示 | 既存 PlayerHolder / Media3 を活用予定 |

**3〜6 が壁**になる見込み。Phase 5 のゴールは「1 (Discovery) と 2 (Connection accept の検知のみ) が動作する」こと。3 以降は別途法務 / 技術評価。

---

## 1. 用語の定義

| 用語 | 本プロジェクトにおける意味 |
|---|---|
| 4K UI 対応 | 3840×2160 表示でも文字・ボタン・ログ・余白・状態表示が粗く見えず、要素が画面外にはみ出さず、レイアウトが崩れない。 |
| Retina 対応 | Android における高密度表示対応。`dp` / `sp` / vector drawable / 解像度別画像リソースを適切に使い、px 固定の UI を避ける。 |
| 4K 映像対応 | 3840×2160 の H.264 または HEVC/H.265 動画を Google TV 上でハードウェアデコードし、安定再生できる**可能性を検証**する。 |
| 低遅延 (Low Latency) | エンドツーエンド遅延の実測値。1080p で 100〜200ms 程度、4K で 300ms 以下を**目標**とする。端末依存・通信依存のため、未達でも即「失敗」とは見なさない。 |

## 2. 4K / Retina 対応の基本ルール

以下は**コーディングルール**として強制する。Phase 1 以降のコードレビューで違反があれば指摘する。

### 2.1 単位

- 文字サイズは **`sp`** を使う。
- レイアウト寸法（width, height, padding, margin, 余白）は **`dp`** を使う。
- **`px` 固定は禁止**。ただし、`1px` の細い区切り線など、意図的な物理ピクセル指定は例外（その場合はコメントで意図を残す）。

### 2.2 画像 / アイコン

- アイコン・図形は **vector drawable (`*.xml`, `<vector>`)** を第一候補とする。
- ラスター画像が必要な場合は、以下の **解像度別リソース** を用意する：
  - `drawable-mdpi/`   (×1.0, 160dpi)
  - `drawable-hdpi/`   (×1.5)
  - `drawable-xhdpi/`  (×2.0)
  - `drawable-xxhdpi/` (×3.0)
  - `drawable-xxxhdpi/`(×4.0, 4K テレビ向けに必須)
- Google TV / Android TV はテレビ画面の物理サイズと視聴距離の関係で、論理 dpi が PC や手元端末と異なる。**実機での見え方を必ず確認**する。

### 2.3 文字サイズ

- 4K テレビは典型的に 2〜3m の視聴距離。手元のスマホと同じ感覚で `12sp` などを使うと**読めない**。
- 本プロジェクトの最小許容文字サイズ（Phase 3 で更新）：
  - 通常テキスト: `20sp` 以上
  - ステータス表示 (詳細パネル): `24sp` 以上
  - 優先パネルの label inline: `18sp` 以上
  - 優先パネルの value inline: `22sp` 以上
  - 見出し: `32sp` 以上
  - ログ表示: `14sp` 以上 (Phase 2 までは 16sp としていたが、Phase 3 で 1080p AVD 論理空間 960×540dp の制約から 14sp に下げる。monospace を維持)
- 実機 (4K TV 視聴距離) では論理空間がより広くなる想定。実機到着後にログサイズの再評価を行う ([limitations.md](limitations.md) §4 参照)。

### 2.4 レイアウト

- 1920×1080 と 3840×2160 の**両方で崩れない**ことが必須。
- 画面端には情報を詰め込まない。**Safe area 相当の余白**（左右 5%、上下 5% 程度）を確保する。
- TV はオーバースキャンがあり得るため、重要情報を端ぎりぎりに置かない。
- 横長レイアウトを前提に設計する（Android TV は landscape 固定）。

### 2.5 フォーカス制御

- TV リモコンの D-pad で全てのインタラクティブ要素にフォーカスが移動できること。
- フォーカスの可視性を高くする（背景色変化、輪郭線、スケール変化のいずれか）。
- `android:focusable="true"`、`nextFocusDown` などの明示指定が必要な箇所はレビュー時に確認。

## 3. UI と映像表示の分離

- **映像表示レイヤー** (`SurfaceView` または `TextureView`、Media3 が選択) と **UI オーバーレイレイヤー**を明確に分ける。
- UI オーバーレイは ON / OFF 切り替え可能とする（リモコンの特定ボタンで toggle）。
- オーバーレイ表示時にも映像のフレームレートを落とさない設計にする。
- 映像の上に半透明オーバーレイを乗せる場合、視認性のためのコントラスト確保が必要（黒帯背景 + 白文字など）。

## 4. 表示する状態情報（Phase 1 で実装する画面項目）

ホーム画面に常時表示する項目：

- アプリ名
- 現在の状態: `Idle` / `Waiting` / `Connected` / `Playing` / `Error`
- 表示解像度（端末から取得）
- 画面密度 (`densityDpi`, `density`, `scaledDensity`)
- 端末名 (`Build.MODEL`, `Build.MANUFACTURER`)
- IP アドレス（Wi-Fi / Ethernet）
- 再生解像度（再生中のみ）
- フレームレート（再生中のみ）
- 遅延測定欄（Phase 4 以降で値が入る）
- ログ表示エリア（直近 N 行のリングバッファ表示）

## 5. 映像再生スタックの選定

### 5.1 第一候補: Media3 (ExoPlayer)

- 理由:
  - Google 公式・継続メンテナンス。
  - Android TV / Google TV 向けに最も実績がある。
  - `MediaCodec` のラッパーで、ハードウェアデコーダー自動選択。
  - `setVideoFrameMetadataListener` 等でフレーム単位の計測が可能。
  - 低遅延モード (`MediaCodec` の `KEY_LOW_LATENCY`) も内部的に扱える。
- バージョン: Phase 1 着手時点で安定版を採用（要確認）。

### 5.2 第二候補: MediaCodec を直接扱う低レイヤー実装

- 採用条件: Media3 で 4K 低遅延が要求水準に届かず、かつ端末側に対応の余地がある場合のみ。
- 低レイヤー化のコスト（音声同期、エラー処理、デバイス差吸収）を踏まえ、**最初からは選ばない**。

### 5.3 端末能力の取得

Phase 4 以降で以下を取得し、`docs/test_log.md` に記録する。

- `MediaCodecList.getCodecInfos()` から各コーデックの `CodecCapabilities` を列挙
- 4K H.264 (`video/avc`) の対応プロファイル・レベル
- 4K HEVC (`video/hevc`) の対応プロファイル・レベル
- `CodecCapabilities.FEATURE_LowLatency` の対応可否
- ハードウェアアクセラレーションの有無 (`isHardwareAccelerated`、API 29+)

## 6. アプリのモジュール構成（暫定）

```
app/
  src/main/
    java/com/example/airplayreceiver/
      MainActivity.kt            // 起動・状態表示
      ui/
        StatusPanel.kt           // 状態表示パネル
        LogView.kt               // ログ表示
        OverlayController.kt     // オーバーレイ ON/OFF
      player/
        PlayerHolder.kt          // Media3 ExoPlayer ラッパー
        CodecProbe.kt            // 端末コーデック能力の取得
      net/
        NetworkInfoProvider.kt   // IP, Wi-Fi/Ethernet 判別
      logging/
        RingLogger.kt            // 画面表示用リングバッファ logger
    res/
      layout/                    // dp 指定のレイアウト
      values/                    // dimens.xml, strings.xml, themes.xml
      drawable/                  // vector drawable 中心
```

- Phase 1 では `MainActivity` + `ui/` + `net/` + `logging/` のみで足りる。
- Phase 2 で `player/` を追加。
- Phase 4 で `CodecProbe` を追加。

## 7. 4K 映像 × 低遅延の前提（保証ではなく検証）

以下は**端末依存**である。コードだけでは保証できない：

- ハードウェアデコーダーの有無と性能（特に HEVC Main10）
- Wi-Fi 性能（理想は Wi-Fi 6 以上、または有線 LAN）
- 端末の発熱とサーマルスロットリング
- ディスプレイのリフレッシュレート対応 (`Display.getSupportedModes()`)
- HDMI 出力時のフレームレート整合性

このため、4K/60fps 低遅延は**必達ではなく検証項目**として扱う（[README.md](../README.md) の Phase 5）。

## 8. 開発・検証の前提条件

- 開発機: macOS
- IDE: Android Studio (推奨)
- 最低 minSdk: API 26 (Android 8.0、Android TV の対象範囲)
- targetSdk / compileSdk: 最新安定版（Phase 1 着手時点）
- 第一の検証手段: Android TV エミュレータ
- 後続の検証手段: 実機 (未所有のため後日決定)

エミュレータの制約は [limitations.md](limitations.md) に記録する。

## 9. 変更履歴

| 日付 | 変更内容 |
|---|---|
| 2026-05-18 | 初版作成（Phase 0） |
