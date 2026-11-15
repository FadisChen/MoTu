# 墨圖 MoTu

墨圖（MoTu）是一個離線優先的 Android Markdown 閱讀器，支援 Markdown 內容與 Mermaid 圖表渲染。使用者可以從檔案選擇器、檔案管理器或分享表單開啟 `.md`／`.markdown` 文件，並在應用程式內閱讀與縮放圖表。

## 目前版本

- Version name：`0.1.0`
- Application ID：`tw.motu.app`
- Min SDK：`26`
- Compile／Target SDK：`35`
- 主題：僅淺色暖白紙感介面

## 功能

- 最近開啟文件：Room 儲存最近 20 筆，成功讀取後才建立紀錄。
- 檔案輸入：支援 SAF `OpenDocument`、`ACTION_VIEW`、`ACTION_SEND` 的 `EXTRA_STREAM`，以及單筆 `ClipData` fallback。
- 安全檔案驗證：不信任 Intent MIME，會重新查詢實際檔名，只接受不分大小寫的 `.md`／`.markdown`。
- 文字處理：嚴格 UTF-8 解碼、移除 BOM，檔案上限 5 MB（以有上限的方式讀取，超過即中止），區分副檔名、權限、檔案不存在、編碼、檔案過大與 I/O 錯誤。
- 離線渲染：APK 內建 markdown-it 14.3.0 與 Mermaid 11.16.0，不使用 CDN 或執行期網路。Mermaid 只在文件含圖表時才載入，純文字文件不會載入它。
- Mermaid 圖表：支援點擊放大、1x–4x 按鈕縮放（以畫面中心為錨點）、拖曳、滾輪縮放（以游標為錨點）、雙指 pinch、重置與系統返回關閉。
- 閱讀設定：內文比例 `85%`／`100%`／`115%`／`130%`，以及圖表點擊放大開關。
- 重新整理同一份文件時保留捲動位置；進入設定再返回時沿用同一個 WebView，不重新載入頁面。
- 外部連結：HTTP、HTTPS、mailto 交給外部應用程式，其他 scheme 阻擋。

## Icon

目前 App 使用與設定頁「關於」一致的「墨」字 launcher icon，不需要另外生成 bitmap。Manifest 使用 adaptive icon：

- `app/src/main/res/mipmap-anydpi/ic_launcher.xml`
- `app/src/main/res/mipmap-anydpi/ic_launcher_round.xml`
- `app/src/main/res/drawable/ic_launcher_background.xml`
- `app/src/main/res/drawable/ic_launcher_foreground.xml`

圖示是墨綠底搭配白色「墨」字的原生 Vector Drawable，適合直接隨 adaptive icon 在不同 Android launcher 顯示。

## 技術架構

```text
MainActivity (singleTop)
  └─ MainViewModel (Activity-scoped + SavedStateHandle)
      ├─ FileRepository
      │   ├─ MarkdownFileReader
      │   ├─ UriPermissionManager
      │   └─ Room / RecentFilesRepository
      ├─ SettingsRepository (DataStore Preferences)
      └─ Compose NavHost
          ├─ home
          ├─ viewer
          │   └─ WebView + WebViewAssetLoader + NativeBridge
          ├─ settings
          └─ error
```

Markdown Viewer 使用可信的 APK 內部資產載入：

```text
https://appassets.androidplatform.net/assets/viewer/viewer.html
```

WebView 關閉 file/content access、混合內容、彈出視窗與任意頁面導覽，並套用 CSP。Markdown 原始 HTML、iframe 與遠端圖片不載入；圖片會顯示 alt text placeholder。橋接介面只公開必要的內容讀取、渲染完成、縮放狀態與錯誤回報方法。

## 離線資產與授權

資產位於 `app/src/main/assets/viewer/`：

- `lib/markdown-it.min.js` — markdown-it 14.3.0，MIT
- `lib/mermaid.min.js` — Mermaid 11.16.0，MIT
- `fonts/JetBrainsMono-Regular.woff2` — JetBrains Mono，OFL-1.1

版本、來源與 SHA-256 記錄在 [`NOTICE.md`](app/src/main/assets/viewer/lib/NOTICE.md)。

## 建置需求

- JDK 17
- Android SDK Platform 35
- Gradle Wrapper 8.7（不需要另外安裝 Gradle）
- Android Studio 可使用相同的 Gradle／JDK 設定

Windows PowerShell 建置：

```powershell
.\gradlew.bat :app:compileDebugKotlin
.\gradlew.bat :app:assembleDebug
```

Debug APK 輸出於：

```text
app/build/outputs/apk/debug/app-debug.apk
```

Release 變體啟用 R8 縮減與資源縮減（規則見 `app/src/main/keepRules/rules.keep`），`.\gradlew.bat :app:assembleRelease` 輸出未簽章的 `app/build/outputs/apk/release/app-release-unsigned.apk`。

## 測試與驗證

JVM／Robolectric 測試涵蓋 Intent 解析、副檔名、UTF-8／BOM、預覽、Room 最近檔案裁切與 DataStore 設定：

```powershell
.\gradlew.bat :app:testDebugUnitTest
```

完整本機驗證：

```powershell
.\gradlew.bat :app:compileDebugKotlin `
    :app:testDebugUnitTest `
    :app:assembleDebug `
    :app:lintDebug
```

實機驗收可確認：

1. 從 SAF、檔案管理器與分享表單開啟 `.md`。
2. 重啟 App 後重新開啟最近文件，以及失效 URI 的錯誤／重選流程。
3. Markdown 標題、段落、清單、引用、程式碼、表格、連結與 Mermaid 圖表。
4. 圖表按鈕縮放、拖曳、滾輪、雙指 pinch、重置與系統返回。
5. 設定變更在 Viewer 即時同步，關閉圖表放大後互動與提示消失。

## 安全與範圍

- 不要求儲存空間或 `INTERNET` 權限。
- 關閉自動備份，避免文件 URI 與預覽被雲端備份。
- 外部 URI 會嘗試保存讀取權限；若無法保存，仍允許當次閱讀並在最近檔案標示可能失效。
- 本版不包含深色主題、多語系、相對／遠端圖片、渲染快取、`SEND_MULTIPLE`、複製圖表、發布簽章或商店上架。
- `docs/android-implementation-plan.md` 與 `docs/motu-prototype.html` 是參考文件，實作不修改它們。

## Windows 桌面版

`windows/` 內是墨圖的 Windows 桌面版（WPF + WebView2），功能與 Android 版對等：最近開啟、嚴格 UTF-8 讀檔、Markdown／Mermaid 離線渲染、圖表點擊放大、內文比例與圖表放大設定。渲染層直接連結使用 `app/src/main/assets/viewer/`，不複製資產；Windows 專屬的橋接與樣式覆寫在 `windows/MoTu.App/ViewerHost/shim.js`。

```text
windows/
  MoTu.sln
  MoTu.Core/        讀檔、最近清單、設定、FileOpener（net10.0，無 UI 相依）
  MoTu.Core.Tests/  xUnit 測試
  MoTu.App/         WPF 視窗與 WebView2（net10.0-windows）
```

需求：Windows 10/11、.NET SDK 10、Microsoft Edge WebView2 Runtime。

```powershell
dotnet build windows\MoTu.sln -c Release
dotnet test windows\MoTu.sln
windows\MoTu.App\bin\Release\net10.0-windows\MoTu.App.exe [檔案路徑]
```

- 開檔方式：Ctrl+O、拖放檔案到視窗、命令列第一個參數、首頁最近清單；F5 重新整理目前文件，Esc 關閉圖表放大。
- 資料位置：`%LOCALAPPDATA%\MoTu\recent.json`、`settings.json`，WebView2 使用者資料在 `%LOCALAPPDATA%\MoTu\WebView2`。
- 外部連結（http／https／mailto）交給系統預設程式；App 本身不發出任何網路請求。
- 本版不含單一執行個體、檔案關聯、安裝程式與檔案變更自動監看。
