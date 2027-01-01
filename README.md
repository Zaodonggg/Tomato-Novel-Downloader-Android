# 番茄下載器（Tomato Downloader）

一個給 [Tomato-Novel-Downloader](https://github.com/zhongbai2333/Tomato-Novel-Downloader) 用的 Android 啟動器：
不用 Termux、不用 MT 管理器，安裝後直接開 App，就會在本機起服務、用系統 WebView 開網頁介面。

介面以 [Miuix](https://github.com/compose-miuix-ui/miuix)（Compose Multiplatform）與 [COUI](https://github.com/suqi8/coui)（ColorOS 17）元件庫打造，提供預設／HyperOS 3／HyperOS 4／ColorOS 17 四種風格，並遵循各元件庫的設計規範。

> ⚠️ 本專案**不是**上游官方 App，與上游作者無關。本專案也**不包含**上游任何程式碼或二進位檔，
> 只是在執行時從上游 Releases 下載對應的 arm64 執行檔來跑。

目前版本：**1.7.4**（versionCode 149）。

## 功能

- 首次啟動自動從 GitHub Releases 下載 `TomatoNovelDownloader-Android_arm64`，也可在 App 內「更新主程式」手動更新
- 在 App 內用**系統 WebView** 開啟 `http://127.0.0.1:<port>/`
- 連接埠可自訂，含完整驗證（純數字、1024–65535、不能 0 開頭、啟動前實測能否 bind）
- 網頁密碼（對應上游 `TOMATO_WEB_PASSWORD`）
- 儲存路徑可自訂：系統檔案管理器（SAF）選擇，或手動輸入路徑（含可寫性檢查）
- **內建下載器**：貼書號／連結或直接搜尋，支援 TXT／EPUB，顯示章節進度、可取消；切換頁面時保留搜尋內容、結果與捲動位置
- **自動儲存**：下載完成後自動存入設定的儲存目錄，只匯出完成的 TXT／EPUB，不複製封面快取；同名檔案自動加序號，取消後清理本次未完成內容
- **實況通知**：下載與更新主程式時顯示原生進度通知（Android 16+ 使用 Live Updates，可上島），
  下載任務可直接在通知列取消
- 首次啟動依序引導通知、所有檔案存取與安裝未知應用權限；拒絕後仍可繼續使用，特殊權限需在系統設定確認
- **底部導航**：主頁／內建下載器／設定；底欄樣式可選 預設／HyperOS 3／HyperOS 4／ColorOS 17，另可開啟液態玻璃底欄
- 主題：跟隨系統／淺色／深色；支援**預測性返回手勢**（前頁預覽）
- 語言：跟隨系統／簡體中文／繁體中文／English（非中文系統一律英文）
- **日誌**：兩級輸出（一般／詳細）、保留 24 小時、可在 App 內檢視與匯出
- 程式本體放在 App 私有目錄，透過 `/system/bin/linker64` 載入，繞過 Android 對 App 資料目錄的 exec 限制
- Release 版啟用 R8 混淆與資源縮減，APK 約 4.3 MB

## 運作方式

```
App（啟動器 + WebView）
  ├─ 檢查/下載  TomatoNovelDownloader-Android_arm64  →  filesDir
  ├─ 啟動子行程：linker64 <bin> --server --data-dir <小說目錄>
  │    環境變數 TOMATO_WEB_ADDR=127.0.0.1:<port>
  │             TOMATO_WEB_PASSWORD=<密碼>（可選）
  └─ WebView 載入 http://127.0.0.1:<port>/
```

App 本身不含任何原生程式碼，只是一層殼。

## 建置

需求：

- JDK 21
- Android SDK：`platforms;android-37.2`、`build-tools;36.0.0`
- Gradle 9.9.3（AGP 9.5.3 / Kotlin 2.5.0 / Compose 1.13.0 / Miuix 0.9.5-rc08 / COUI 2.3.0）

```bash
export ANDROID_HOME=/path/to/android-sdk
gradle assembleDebug
gradle assembleRelease
```

產物：`app/build/outputs/apk/debug/app-debug.apk`（Debug）、`app/build/outputs/apk/release/app-release.apk`（Release）

### 在 aarch64 主機上建置（例如 Termux / Android 容器）

Google 提供的 `aapt2` 只有 x86-64，在 arm64 主機會 `cannot execute`。
解法是改用 Termux 編的 arm64 版 aapt2，並在 `gradle.properties` 指定：

不要把它寫進專案的 `gradle.properties`（那是機器專屬設定），改用使用者層級的
`~/.gradle/gradle.properties`，或建置時用 `-P` 傳：

```bash
gradle -Pandroid.aapt2FromMavenOverride=/path/to/aapt2 assembleRelease
```

該 aapt2 需要 `libfmt.so`、`libc++_shared.so` 等 Termux 依賴，建議用一個包裝腳本設定 `LD_LIBRARY_PATH`：

```sh
#!/bin/sh
BASE=/path/to/termux-root/data/data/com.termux/files/usr
export LD_LIBRARY_PATH="$BASE/lib"
exec "$BASE/bin/aapt2" "$@"
```

### 中國大陸網路

Maven 依賴可改用阿里雲鏡像（`settings.gradle.kts` 已預設優先）：

- `https://maven.aliyun.com/repository/google`
- `https://maven.aliyun.com/repository/public`

Android SDK 可用 `https://mirrors.cloud.tencent.com/AndroidSDK/` 下載。

## 授權

本專案以 [GPL-3.0](LICENSE) 授權（GPL-3.0-or-later）。

第三方元件與上游專案的授權聲明見 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。

## 免責

本 App 僅作為上游程式的啟動器與網頁外殼。小說內容的取得、儲存與使用請自行確認符合當地法規與
網站服務條款；作者不對使用本工具造成的任何後果負責。


## Buy me a coffee
<img width="1126" height="1126" alt="mm_reward_qrcode_1797082756413" src="https://github.com/user-attachments/assets/a168416c-9e55-46cf-a0d9-ca45b6a497d3" />
