# 墨圖 (MoTu) — Android 實作計畫

這份文件是「墨圖 MoTu」Android App 的實作計畫，對應已核准的高保真 HTML 原型（原型涵蓋 首頁／文件檢視／圖表放大彈窗／設定／錯誤狀態 5 個畫面，發布為 Claude Artifact 供先前討論參考，未存進本 repo）。App 一律只做淺色主題，不做深/淺色切換。

## 目標

一個 Kotlin + Jetpack Compose 的 Android App「墨圖 MoTu」：

- 可作為 `.md` 檔案的「以此開啟／分享」目標（檔案關聯）
- 開啟後把 Markdown（含 Mermaid 圖表語法）渲染成排版好的 HTML 呈現
- 點擊 Mermaid 圖表可全螢幕放大，支援拖曳平移＋縮放（滾輪／雙指）
- 只有淺色主題，視覺沿用原型的暖白紙感 + 墨綠文字 + 青綠 accent（`#12897a`）配色與 Noto Sans TC / Noto Serif TC / JetBrains Mono 字體分工

## 架構決策

**畫面分工**：首頁、設定、錯誤狀態 → 原生 Jetpack Compose（結構簡單、Compose 可直接套用淺色 MaterialTheme、原生返回鍵/選單行為）。**文件檢視頁** → Compose TopAppBar（返回鍵、檔名、重新整理/選單 icon）包一個 `AndroidView { WebView }` 承載內容本體，因為 Markdown→HTML 與 Mermaid 圖表渲染需要真正的 JS 引擎，原生沒有成熟的 Mermaid 渲染器可用。

**圖表放大彈窗**：**在同一個 WebView 頁面內用 JS 實作**，直接沿用原型已經寫好、測試過的拖曳平移（pointer events）＋滾輪縮放＋雙指 pinch（touchmove 距離計算）程式碼，用 CSS transform（translate + scale，1x–4x）套用在包裹 Mermaid 輸出 SVG 的容器上。放棄「把圖表點陣化成 native ZoomableImageView」的做法，因為那樣在高縮放倍率下會模糊，且 Mermaid 輸出本來就是向量 SVG，直接用 JS 縮放才能維持清晰度，也不用多開一個 WebView/Dialog。系統返回鍵在彈窗開啟時要改成關閉彈窗而非導覽返回（透過 `@JavascriptInterface` 讓 JS 回報彈窗開關狀態給 `ViewerViewModel`，`BackHandler` 依此判斷）。

**檔案關聯（AndroidManifest intent-filter）**：因為不同來源 App 對 `.md` 檔案標記的 MIME type 不一致（`text/markdown` / `text/plain` / `application/octet-stream`，甚至沒有），單一 filter 抓不全，需要在 `MainActivity` 註冊多組 `ACTION_VIEW`（`text/markdown`、`text/plain`、`application/octet-stream` 三種 mimeType filter，外加 `file://` scheme + `pathPattern=".*\\.md"` / `.markdown` 的副檔名比對）與一組 `ACTION_SEND`（分享目標）。**且不能信任宣稱的 MIME type**：收到 Intent 後一律用 `ContentResolver` 查真正的檔名，副檔名不是 `.md`/`.markdown` 就導去錯誤畫面，而不是硬渲染。

**檔案存取與「最近檔案」**：

- 自家「開啟檔案」FAB 用 SAF `ActivityResultContracts.OpenDocument()`，拿到的 Uri 立刻 `takePersistableUriPermission`，可長期保存於「最近檔案」。
- 從別的 App「以此開啟／分享」進來的 Uri，權限通常是暫時的（不保證重開 App 後還能讀）——一樣嘗試 `takePersistableUriPermission`（`try/catch SecurityException`），失敗就把該筆「最近檔案」標記為「可能失效」。
- 使用者點開一筆最近檔案時，讀取前用 `try/catch` 保護 `openInputStream`，失敗就導向**錯誤畫面**（原型 05 已經是為這個情境設計的：「無法開啟這個檔案」+ 檔名 + 「返回首頁」/「重新選擇檔案」）。
- 「最近檔案」清單用 **Room**（結構化、需要 `ORDER BY lastOpenedAt DESC LIMIT 20` 查詢），設定頁的字級/圖表放大開關等小型鍵值用 **DataStore Preferences**。

**Markdown + Mermaid 渲染管線**：在 `app/src/main/assets/viewer/lib/` 內建（vendor）`markdown-it.min.js`（Markdown→HTML，用 fence-token hook 攔截 ```` ```mermaid ```` 區塊）與 `mermaid.min.js`（`theme:'base'` + `themeVariables` 對齊原型配色），不依賴任何 CDN。原生端透過 `androidx.webkit.WebViewAssetLoader`（`https://appassets.androidx.local/...`，避開 `file://` 的限制）載入 `viewer.html`，內容本體用 `@JavascriptInterface`（`NativeBridge.getMarkdownContent()`）在 `onPageFinished` 後由 JS 主動拉取；原生→JS 的單向指令（重新整理、套用設定變更、關閉放大彈窗）用 `evaluateJavascript`。設定頁的字級調整比照原型機制，改一個 CSS 變數 `--content-scale`。CJK 字型（Noto Sans/Serif TC）不內嵌以免 APK 過大，依賴系統內建的 CJK 字型 fallback；只內嵌體積小的 `JetBrainsMono`（Latin-only，用於程式碼區塊/mono 標籤）。

## 專案骨架

- `settings.gradle.kts` + 根 `build.gradle.kts`：AGP 8.6.x、Kotlin 2.0.21、`org.jetbrains.kotlin.plugin.compose`、KSP（Room codegen）
- `app/build.gradle.kts`：`applicationId = "tw.motu.app"`，`minSdk = 26`（`WebViewAssetLoader` 與現代 WebView JS module 支援門檻，涵蓋約 99% 現役機型），`compileSdk`/`targetSdk = 35`；依賴：Compose BOM、Navigation-Compose、Lifecycle、`androidx.webkit:webkit`、Room（runtime+ktx+ksp compiler）、DataStore Preferences
- 原始碼樹（節錄關鍵檔案）：
  - `app/src/main/AndroidManifest.xml` — intent-filter 設計見上
  - `app/src/main/java/tw/motu/app/MainActivity.kt` — 處理 `onCreate`/`onNewIntent`，把解析出的檔案 Uri 丟進 `StateFlow<Uri?>` 供導覽圖使用
  - `navigation/MoTuNavHost.kt`、`navigation/Routes.kt`（`home` / `viewer/{uri}` / `settings` / `error`）
  - `data/local/{MoTuDatabase, RecentFileEntity, RecentFilesDao}.kt`
  - `data/settings/SettingsRepository.kt`（DataStore）
  - `data/MarkdownFileReader.kt`（Uri → 文字內容 + 權限處理，UTF-8 + BOM 去除）
  - `ui/home/{HomeScreen, HomeViewModel, RecentFileCard}.kt`
  - `ui/viewer/{ViewerScreen, ViewerViewModel, MarkdownWebView, NativeBridge}.kt`
  - `ui/settings/{SettingsScreen, SettingsViewModel}.kt`（**移除**原型中的主題切換 row，只保留字級、圖表點擊放大開關、關於）
  - `ui/error/ErrorScreen.kt`
  - `ui/theme/{Color, Type, Theme}.kt` — 只做淺色 `MaterialTheme`，token 直接對應原型的 `--app-*` 淺色變數
  - `assets/viewer/{viewer.html, viewer.css, viewer.js, lib/markdown-it.min.js, lib/mermaid.min.js, lib/NOTICE.md, fonts/JetBrainsMono-Regular.woff2}` — `viewer.css`/`viewer.js` 直接把原型的 prose / diagram-frame / zoom-modal 樣式與拖曳縮放邏輯移植過來（去掉 app-theme 切換相關程式碼）
  - `res/values/strings.xml` 預設 zh-Hant

## 驗證方式

開發機（筆電）上有完整 Android SDK 與模擬器/實機時，建議的驗證順序：

- **建置**：`./gradlew :app:compileDebugKotlin`、`./gradlew :app:assembleDebug`、`./gradlew :app:lintDebug`
- **不依賴裝置的邏輯**：JVM 單元測試涵蓋 Uri/副檔名判斷、DataStore 鍵值、Room DAO（可用記憶體內資料庫或 Robolectric）
- **需要真機或模擬器**：WebView 實際渲染 Markdown+Mermaid 的畫面、`.md` 檔案關聯的「以此開啟/分享」端到端行為（可用 `adb shell am start -a android.intent.action.VIEW -d file:///.../test.md` 測試）、拖曳/縮放手勢、與原型的視覺比對

## 不在本次範圍

- 深色主題（已明確表示不需要）
- 真正的多語系（先只做 zh-Hant 字串資源）
- CJK 字型子集內嵌（先依賴系統字型 fallback）
