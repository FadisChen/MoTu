// Windows 版橋接層：在每個文件建立時由 WebView2 注入，早於共用的 viewer.js 執行。
// 共用 viewer.js 期待 Android 的 window.NativeBridge；這裡用同名物件接上 WebView2 的 postMessage。
(function () {
  "use strict";

  function post(message) {
    if (window.chrome && window.chrome.webview) {
      window.chrome.webview.postMessage(message);
    }
  }

  // 原生端在呼叫 renderDocument() 之前，先把內容以 JSON 字串字面值指派到這個變數。
  window.__motuMarkdown = "";

  window.NativeBridge = {
    getMarkdownContent: function () { return window.__motuMarkdown; },
    onZoomStateChanged: function (open) { post({ type: "zoom", open: Boolean(open) }); },
    onRenderFinished: function (diagramErrorCount) {
      var headings = Array.prototype.map.call(
        document.querySelectorAll("#content h1, #content h2, #content h3, #content h4, #content h5, #content h6"),
        function (heading) { return { level: Number(heading.tagName.charAt(1)), text: heading.textContent.trim() }; });
      post({ type: "rendered", errorCount: diagramErrorCount | 0, headings: headings });
    },
    onFatalRenderError: function (message) { post({ type: "fatal", message: String(message) }); }
  };

  // 大綱側欄點選：捲到第 index 個標題；index < 0 回到頁首。
  window.__motuScrollToHeading = function (index) {
    var headings = document.querySelectorAll("#content h1, #content h2, #content h3, #content h4, #content h5, #content h6");
    if (index >= 0 && headings[index]) {
      headings[index].scrollIntoView({ block: "start" });
    } else {
      window.scrollTo(0, 0);
    }
  };

  document.addEventListener("click", function (event) {
    if (event.defaultPrevented || !(event.target instanceof Element)) return;
    var link = event.target.closest("#content a[href]");
    if (!link) return;

    // 保留原始相對路徑，避免瀏覽器以內建閱讀器的網址解析。
    var href = link.getAttribute("href");
    if (!href || /^(?:[#/\\]|[a-z][a-z0-9+.-]*:)/i.test(href)) return;
    event.preventDefault();
    post({ type: "documentLink", href: href, renderVersion: window.__motuRenderVersion });
  });

  // 瀏覽器快捷鍵關閉後，焦點在頁面內時由這裡轉交給 WPF。
  document.addEventListener("keydown", function (event) {
    if (event.key === "F5") {
      event.preventDefault();
      post({ type: "command", name: "refresh" });
    } else if (event.ctrlKey && !event.altKey && !event.shiftKey && (event.key === "o" || event.key === "O")) {
      event.preventDefault();
      post({ type: "command", name: "open" });
    }
  });

  // 拖放檔案到文件頁：WebView2 會攔下拖放，這裡把檔案交給原生端（由 CoreWebView2File 取得路徑）。
  function hasFiles(event) {
    return event.dataTransfer && Array.prototype.indexOf.call(event.dataTransfer.types, "Files") >= 0;
  }
  function acceptDrag(event) {
    if (!hasFiles(event)) return;
    event.preventDefault();
    event.dataTransfer.dropEffect = "copy";
  }
  document.addEventListener("dragenter", acceptDrag);
  document.addEventListener("dragover", acceptDrag);
  document.addEventListener("drop", function (event) {
    if (!hasFiles(event)) return;
    event.preventDefault();
    var files = event.dataTransfer.files;
    if (files.length > 0 && window.chrome && window.chrome.webview) {
      window.chrome.webview.postMessageWithAdditionalObjects({ type: "drop" }, [files[0]]);
    }
  });

  // 桌面版版面覆寫：內文置中、限制行寬；放大檢視的畫布放寬。
  document.addEventListener("DOMContentLoaded", function () {
    var style = document.createElement("style");
    style.textContent =
      ".prose-wrap { margin: 0 auto; max-width: 860px; padding: 24px 32px 64px; }" +
      ".zoom-canvas { width: min(88vw, 1100px); }";
    document.head.appendChild(style);
  });
}());
