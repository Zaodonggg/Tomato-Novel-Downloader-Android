# 第三方元件與上游專案聲明

本專案（番茄下載器 / Tomato Downloader）本身不含下列專案的程式碼或二進位檔，
只在建置期使用其函式庫、或在執行期下載／呼叫其發佈的執行檔。以下依各專案授權聲明。

## Tomato-Novel-Downloader（上游專案，MIT）

- 專案：https://github.com/zhongbai2333/Tomato-Novel-Downloader
- 授權：MIT License
- 關係：本 App 是它的 Android 啟動器。App 內**不包含**其程式碼；使用時由 App 從
  GitHub Releases（或作者的加速源）下載 `TomatoNovelDownloader-Android_arm64` 執行檔，
  以子行程方式啟動，並以其 HTTP 服務作為 App 內建 WebView 的介面。
- MIT 授權要求保留其著作權與授權聲明；本專案在此聲明上游專案與作者的所有權利。

## Miuix（Compose Multiplatform UI 元件庫，Apache-2.0）

- 專案：https://github.com/compose-miuix-ui/miuix
- 授權：Apache License 2.0
- 版本：0.9.5-rc08。
- 用途：預設、HyperOS 3 / 4 樣式的元件、設定列、圖標、模糊、玻璃與導航（`miuix-ui`、`miuix-preference`、`miuix-icons-symbol`、`miuix-blur`、`miuix-glass`、`miuix-nav`）。

## COUI（Compose Multiplatform UI 元件庫，Apache-2.0）

- 專案：https://github.com/suqi8/coui
- 版本：2.3.0。
- 著作權：compose-coui-ui contributors。
- 授權：https://github.com/suqi8/coui/blob/main/LICENSE
- 用途：ColorOS 17 樣式的元件、設定列、圖標、材質模糊與浮動底欄（`coui-ui`、`coui-preference`、`coui-icons`、`coui-blur`）。

## Jetpack Compose / AndroidX（Apache-2.0）

- 專案：https://developer.android.com/jetpack/androidx
- 授權：Apache License 2.0
- 用途：`androidx.activity:activity-compose`、`androidx.compose.ui`、`androidx.compose.foundation` 等。

## Kotlin / kotlinx.coroutines（Apache-2.0）

- 專案：https://kotlinlang.org
- 授權：Apache License 2.0
- 用途：程式語言與協程執行環境。

## 授權全文

- Apache License 2.0：https://www.apache.org/licenses/LICENSE-2.0
- MIT License：https://opensource.org/licenses/MIT

## Backdrop / AndroidLiquidGlass

Liquid glass bottom bar ported from Kyant0/AndroidLiquidGlass (Apache License 2.0).
Source: https://github.com/Kyant0/AndroidLiquidGlass
Files: `com/caspion/tomato/liquid/*` (LiquidBottomTabs, LiquidBottomTab, DampedDragAnimation,
InteractiveHighlight, DragGestureInspector, Coroutines).
Artifacts: io.github.kyant0:backdrop:2.0.2, io.github.kyant0:shapes:1.2.1
