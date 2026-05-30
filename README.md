# airplay-research-prototype

> **Overview (EN):** A work-in-progress research prototype, for Android TV / Google TV, that explores how far an "AirPlay-like" media receiver can be built using only public, standards-based interfaces (DNS-SD/mDNS `_airplay._tcp`, a TCP listener, and an HTTP `GET /info` plist). It is written in Kotlin with Media3/ExoPlayer and focuses on 4K-resilient leanback UI, 1080p playback, and codec / low-latency capability probing. It **deliberately stops at the legal boundary**: pairing, MFi authentication, encryption, and DRM are *not* implemented and the server returns `501` for them. It is **not** AirPlay-compatible, does not bypass MFi, and plays no DRM-protected content. **Not affiliated with Apple.** Useful as a reference for Android TV UI/codec validation and for studying the public-interface surface of AirPlay-style discovery. **Status: work in progress (Phase 5.6).**

Google TV / Android TV 上で動作する「AirPlay 風レシーバーアプリ」の技術検証 MVP。
（GitHub リポジトリ名: `airplay-research-prototype`）

本リポジトリは **MVP（最小実証）** であり、製品化を前提とした完成品ではありません。

---

## 目的

- 4K テレビでも崩れない受信側 UI を持つ Android TV アプリの基盤を作る。
- 1080p 動画を Google TV 上で安定再生できる映像再生基盤を作る。
- 端末ごとの 4K H.264 / HEVC 対応、低遅延デコーダー対応可否を**ログとして取得できる**ようにする。
- 最終的に AirPlay 風の受信ロジック（mDNS 発見 → 接続 → 映像/音声ストリーム受信）を**法的に許容される範囲**で検証する。

## 対象外 (Out of Scope)

| 項目 | 理由 |
|---|---|
| Apple 公式 AirPlay 互換 | 公式仕様は非公開。完全互換は本 MVP のスコープ外。 |
| MFi 認証 | Made for iPhone は Apple のライセンスプログラム。本 MVP では取得しない。 |
| DRM 付き映像再生 | FairPlay / Widevine などの保護コンテンツは対象外。 |
| Netflix / Apple TV+ / Disney+ などの保護コンテンツ再生 | 上記 DRM の制約により対象外。 |
| Apple 非公開仕様の違法な回避 | 法的・倫理的に行わない。 |
| DRM 解除 / 認証バイパス | 行わない。 |

詳細は [docs/limitations.md](docs/limitations.md) を参照。

## 検証環境（現時点）

- 開発機: macOS (Darwin 25.3.0)
- 言語 / フレームワーク: Kotlin + Android Gradle Plugin + Jetpack (Leanback or Compose for TV)
- 映像再生: Media3 (ExoPlayer) を第一候補
- 検証手段:
  - **当面はエミュレータ**（Android TV / Google TV エミュレータ）
  - 後日、実機 (Chromecast with Google TV / Nvidia Shield など) で検証予定
- **重要**: 低遅延の実測は実機を前提とする。エミュレータでの低遅延数値は参考値に留める（[docs/limitations.md](docs/limitations.md) 参照）。

## 開発フェーズ

| Phase | 内容 | 完了判定 |
|---|---|---|
| Phase 0 | 4K / Retina 対応方針の文書化 | このリポジトリの `docs/` 一式 |
| Phase 1 | 4K 対応 UI の最小実装 | Google TV 上で 4K 表示 UI が起動する |
| Phase 2 | 1080p 動画再生（ローカル/URL） | 1080p/30fps、次に 60fps が再生できる |
| Phase 3 | 4K UI × 1080p 映像の安定化 | 10 分以上の安定再生 |
| Phase 4 | 4K/30fps 映像検証 | H.264 / HEVC の端末別対応状況をログ取得 |
| Phase 5 | 4K/60fps 低遅延検証（端末依存） | 必達条件ではない |
| Phase 6 | AirPlay 風レシーバー検証 | mDNS, セッション, 映像/音声受信を切り分けて検証 |

## 成果物（予定）

- `README.md`（本ファイル）
- `docs/architecture.md`
- `docs/limitations.md`
- `docs/test_plan.md`
- `docs/test_log.md`
- 4K テレビ対応 UI を持つ Android TV アプリ（Phase 1 以降）
- 1080p / 4K 映像再生機能（Phase 2 以降）
- `MediaCodecInfo.CodecCapabilities` 確認機能（Phase 4 以降）
- 低遅延対応可否 (`FEATURE_LowLatency`) のログ出力機能（Phase 4 以降）
- テスト結果記録フォーマット（`docs/test_log.md`）

## 判断基準（タイムライン目安）

| 経過 | 達成すべきこと |
|---|---|
| 1 日目 | 設計ドキュメント、4K/Retina 対応方針が存在する |
| 3 日目 | Google TV / エミュレータ上で 4K 対応 UI の最小アプリが起動する |
| 1 週間目 | 1080p 動画を安定再生できる |
| 2 週間目 | 4K テレビ表示で UI が崩れず、1080p 映像とログが見られる |
| 1 か月目 | 4K/30fps の可否、端末依存、低遅延対応の整理ができている |
| 2 か月目以降 | AirPlay 風レシーバー検証へ進む |

## 禁止事項

- AirPlay 完全互換をいきなり作ろうとしない。
- 4K/60fps 低遅延を最初から保証しない（端末依存の検証項目）。
- DRM 解除 / 認証バイパスを行わない。
- Apple 非公開仕様を違法に再現しない。
- px 固定 UI を作らない。
- 既存ファイルを勝手に破壊しない。
- 端末依存の問題をコードだけで解決できると仮定しない。

## ビルドと実行 / Installation & Usage

前提: Android Studio (Giraffe 以降) または Android SDK + JDK 17。Android TV / Google TV エミュレータ、もしくは実機 (Chromecast with Google TV / Nvidia Shield 等)。

```bash
# クローン後、プロジェクトルートで
./gradlew assembleDebug                 # APK をビルド
adb install -r app/build/outputs/apk/debug/app-debug.apk   # 端末/エミュレータへ導入
adb shell monkey -p com.example.airplayreceiver -c android.intent.category.LEANBACK_LAUNCHER 1  # 起動
```

- 初回は `local.properties` に SDK パスが必要（Android Studio が自動生成。手動の場合は `sdk.dir=/Users/<you>/Library/Android/sdk`）。本ファイルは `.gitignore` 済み。
- 詳細なセットアップ手順は [docs/setup.md](docs/setup.md)、エミュレータの制約は [docs/limitations.md](docs/limitations.md) を参照。
- mDNS 公告・画面ミラーリング一覧表示の検証は**実機 + 同一 Wi-Fi が必須**（エミュレータの NAT では不可）。

## 現在の状態 (Current status)

**Work in progress (進行中)** — Phase 5.6 時点の検証 MVP。製品ではありません。

### 現状動くもの (What currently works)
- 4K (3840×2160) でも崩れない Android TV / Leanback 向け UI の起動と D-pad 操作。
- Media3 (ExoPlayer) による 1080p 動画再生と再生統計の取得。
- `MediaCodecInfo` によるコーデック対応・`FEATURE_LowLatency` 対応可否のログ出力。
- `_airplay._tcp` の mDNS 公告 (NsdManager) と TCP/7000 リッスン、`GET /info` への最小 XML plist 応答。

### 未実装 / 対象外 (What is not implemented yet)
- ペアリング / 認証 (Curve25519・SRP-6a・MFi) — **実装せず 501 を返す**。
- 暗号化 / 復号 (ChaCha20-Poly1305・AES-CTR-128)、FairPlay、DRM。
- 実 AirPlay ストリームの受信・デコード・表示 (上記が前提のため到達しない)。
- 実機での 4K/60fps 低遅延の保証。

### 既知の制約 (Known limitations)
- エミュレータでは mDNS の NAT 越え・ハードウェアデコード特性・低遅延実測は信頼できない (実機が必須)。
- 詳細は [docs/limitations.md](docs/limitations.md) を参照。

### 今後の予定 (Roadmap)
- Phase 6: 法務・技術評価の上で、相互運用可能な範囲の受信ロジック検証。

## ライセンス / 法務 (License)

ソースコードは MIT License — [LICENSE](LICENSE) を参照。

**免責・非提携 (Disclaimer):** 本プロジェクトは独立した研究プロトタイプであり、Apple Inc. とは一切提携・関連・承認関係にありません。「AirPlay」「Apple」等は Apple Inc. の商標であり、本リポジトリでは相互運用の検証対象を示す記述的用途でのみ言及します。アプリ名・パッケージ ID・UI には Apple 商標を使用していません。本ソフトウェアは Apple の独自ペアリング・認証 (MFi)・暗号化・DRM を実装・回避・突破しません。

本プロジェクトは技術検証目的であり、配布や商用利用には別途検討が必要です。法務上の判断保留領域は [docs/limitations.md](docs/limitations.md) に記録します。

## 開発コンテキスト (Development context)

個人による研究・学習目的の Android TV / Google TV 検証 MVP です。実機テストの記録 (`reports/`)・キャプチャ・ビルド成果物 (APK/zip) はローカルネットワーク情報を含むため公開リポジトリから除外しています。
