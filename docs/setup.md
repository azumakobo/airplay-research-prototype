# Setup / 開発環境セットアップ

開発機: macOS (Apple Silicon / arm64) を前提とする。Intel Mac の場合は system image を `x86_64` に読み替える。

このドキュメントは Phase 0.5 として作成。Phase 1 着手前にこの手順が完了している必要がある。

---

## 0. 前提

| 項目 | 値 / 確認方法 |
|---|---|
| アーキテクチャ | `uname -m` → `arm64` |
| macOS バージョン | 26.x 系 |
| Homebrew | `brew --version` |
| 既存 JDK | `/usr/libexec/java_home -V`（Corretto 11 は残す） |
| ディスク空き | 最低 30 GB（IDE 1.5G + SDK 数 G + AVD 2 個 ×10〜30G） |

## 1. Android Studio のインストール

```bash
brew install --cask android-studio
```

- 配置先: `/Applications/Android Studio.app`
- Apple Silicon ネイティブ版が自動選択される。
- アンインストール: `brew uninstall --cask android-studio`

## 2. JDK 17 の扱い

**方針**: 別途 JDK 17 を入れず、**Android Studio 同梱の JBR (JetBrains Runtime, JDK 17 ベース)** を `JAVA_HOME` で指定する。

理由:
- `zulu@17` / `temurin@17` などの cask は pkg installer 経由で `sudo` が必要。自動化に不向き。
- AGP 8.x 系は JDK 17 を要求するが、IDE 同梱 JBR で要件を満たせる。
- Corretto 11 を温存できる（他用途のため）。

同梱 JBR のパス:
```
/Applications/Android Studio.app/Contents/jbr/Contents/Home
```

`~/.zshrc` で `JAVA_HOME` をこのパスに向ける（§5 参照）。

> 補足: 後日 CI 等で別環境を組む場合は、その時点で改めて JDK 17 (`brew install openjdk@17` の formula、sudo 不要) を選び直すこと。

## 3. SDK コンポーネント取得（GUI）

Android Studio を初回起動 → **Standard セットアップ** を選択。
SDK 取得先はデフォルトの `~/Library/Android/sdk` のまま。

追加で SDK Manager から取得すべきもの:

**SDK Platforms タブ** (`Show Package Details` 有効化):
- 最新安定版（暫定: API 34 または 35）の配下:
  - Android SDK Platform
  - **Android TV ARM 64 v8a System Image**

**SDK Tools タブ** (`Show Package Details` 有効化):
- Android SDK Build-Tools（最新）
- Android SDK Command-line Tools (latest)
- Android Emulator
- Android SDK Platform-Tools

## 4. AVD 作成（GUI）

`Tools > Device Manager` → `Create Device`。

### 4.1 AVD #1: 1080p Android TV

| 項目 | 値 |
|---|---|
| Category | TV |
| Device | Television (1080p) |
| System Image | Android TV ARM64（取得した API レベル） |
| AVD Name | `AndroidTV_1080p_API<NN>` |
| Graphics | Hardware - GLES 2.0 |
| Cores | 4+ |
| RAM | 2048 MB+ |

### 4.2 AVD #2: 4K Android TV

| 項目 | 値 |
|---|---|
| Category | TV |
| Device | Television (4K)。なければ `New Hardware Profile` で 3840×2160 / xxxhdpi を作成 |
| System Image | Android TV ARM64（同上） |
| AVD Name | `AndroidTV_4K_API<NN>` |
| Graphics | Hardware - GLES 2.0 |
| Cores | 4+ |
| RAM | 4096 MB+ |

**注意**: 4K AVD はホスト GPU 負荷が大きい。表示確認は十分可能だが、低遅延の実測は実機が必要（[limitations.md](limitations.md) §4 参照）。

## 5. 環境変数（~/.zshrc 追記）

```bash
# --- Android SDK ---
export ANDROID_HOME="$HOME/Library/Android/sdk"
export ANDROID_SDK_ROOT="$ANDROID_HOME"
export PATH="$PATH:$ANDROID_HOME/platform-tools"
export PATH="$PATH:$ANDROID_HOME/emulator"
export PATH="$PATH:$ANDROID_HOME/cmdline-tools/latest/bin"

# --- JDK 17 (Android Studio 同梱 JBR) ---
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
export PATH="$JAVA_HOME/bin:$PATH"
```

追記前に `~/.zshrc` のバックアップを取る (`cp ~/.zshrc ~/.zshrc.bak.YYYYMMDD`)。

## 6. 完了確認コマンド

新しいターミナル（または `source ~/.zshrc`）で:

```bash
adb version
emulator -list-avds
sdkmanager --list_installed
java -version
echo $ANDROID_HOME
```

期待値:
- `adb version` → Android Debug Bridge version 1.0.41 以上
- `emulator -list-avds` → `AndroidTV_1080p_API<NN>`, `AndroidTV_4K_API<NN>` が表示
- `java -version` → `17.x` ("openjdk version 17.x")
- `echo $ANDROID_HOME` → `/Users/<user>/Library/Android/sdk`

## 7. 既知のハマりポイント

- **`sudo` を要求する cask は自動化困難**: zulu@17 / temurin@17 などの pkg installer 系 cask は `sudo` 必須。IDE 同梱 JBR で代替する。
- **arm64 system image を選ぶ**: Apple Silicon で `x86_64` イメージは超低速。
- **Android TV 用 system image は別パッケージ**: `Google Play` や `Google APIs` の system image とは別。
- **エミュレータの GPU 設定**: `Software - Swiftshader` を選ぶと 4K で著しく遅い。
- **オーバースキャン**: AVD はオーバースキャン無しだが、実機 TV ではあり得る。Safe area 5% を守る理由。

## 8. 変更履歴

| 日付 | 変更内容 |
|---|---|
| 2026-05-18 | 初版作成（Phase 0.5）。JDK 17 は IDE 同梱 JBR を採用する方針。 |
