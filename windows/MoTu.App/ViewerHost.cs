using System.ComponentModel;
using System.Diagnostics;
using System.IO;
using System.Runtime.InteropServices;
using System.Text.Json;
using Microsoft.Web.WebView2.Core;
using Microsoft.Web.WebView2.Wpf;
using MoTu.Core;

namespace MoTu.App;

/// <summary>
/// 包住唯一一個 WebView2：負責載入共用 viewer、橋接訊息、排隊渲染與安全導覽規則。
/// WebView2 在視窗生命週期內只建立一次，切換畫面只會顯示／隱藏它。
/// </summary>
internal sealed class ViewerHost(WebView2 webView)
{
    private const string Host = "appassets.motu.local";
    private const string TrustedOrigin = "https://" + Host + "/";
    private const string ViewerPage = TrustedOrigin + "viewer.html";

    private CoreWebView2? _core;
    private bool _pageReady;
    private bool _rendering;
    private ReaderSettings _settings = new();
    private MarkdownDocument? _pending;
    private string? _renderedPath;
    private int _renderVersion;

    public event Action<IReadOnlyList<Heading>>? HeadingsChanged;
    public event Action<bool>? ZoomStateChanged;
    public event Action<string>? FatalError;
    public event Action<string>? Command;
    public event Action<string>? FileDropped;
    public event Action<string>? DocumentLinkRequested;

    public async Task InitializeAsync()
    {
        var userData = Path.Combine(
            Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "MoTu", "WebView2");
        var environment = await CoreWebView2Environment.CreateAsync(null, userData);
        await webView.EnsureCoreWebView2Async(environment);
        var core = webView.CoreWebView2;
        _core = core;

        // WebView2 會吃掉落在它上面的拖放，WPF 視窗收不到（實測 AllowExternalDrop=false 也一樣）。
        // 所以文件頁的拖放交給頁面內的 shim，經 postMessageWithAdditionalObjects 取得檔案路徑。
        webView.DefaultBackgroundColor = System.Drawing.Color.FromArgb(0xFB, 0xFA, 0xF6);

        var settings = core.Settings;
        settings.AreHostObjectsAllowed = false;
        settings.IsPasswordAutosaveEnabled = false;
        settings.IsGeneralAutofillEnabled = false;
#if !DEBUG
        settings.AreDevToolsEnabled = false;
        settings.AreDefaultContextMenusEnabled = false;
        settings.IsStatusBarEnabled = false;
        settings.IsZoomControlEnabled = false;
        settings.AreBrowserAcceleratorKeysEnabled = false;
#endif

        core.SetVirtualHostNameToFolderMapping(
            Host,
            Path.Combine(AppContext.BaseDirectory, "viewer"),
            CoreWebView2HostResourceAccessKind.Deny);

        var shim = await File.ReadAllTextAsync(Path.Combine(AppContext.BaseDirectory, "ViewerHost", "shim.js"));
        await core.AddScriptToExecuteOnDocumentCreatedAsync(shim);

        core.NavigationStarting += OnNavigationStarting;
        core.NewWindowRequested += OnNewWindowRequested;
        core.NavigationCompleted += OnNavigationCompleted;
        core.WebMessageReceived += OnWebMessageReceived;

        core.Navigate(ViewerPage);
    }

    /// <summary>渲染文件；頁面尚未載入完成或上一份還在渲染時先排隊，只保留最新一份。</summary>
    public void Show(MarkdownDocument document)
    {
        _pending = document;
        Flush();
    }

    public void ApplySettings(ReaderSettings settings)
    {
        _settings = settings;
        if (_pageReady)
        {
            _ = Execute(ApplySettingsScript());
        }
    }

    public void CloseZoom()
    {
        if (_pageReady)
        {
            _ = Execute("window.MoTu.closeZoom();");
        }
    }

    public void ScrollToHeading(int index)
    {
        if (_pageReady)
        {
            _ = Execute($"window.__motuScrollToHeading({index});");
        }
    }

    private string ApplySettingsScript() =>
        $"window.MoTu.applySettings({_settings.ContentScalePercent}, {(_settings.DiagramZoomEnabled ? "true" : "false")});";

    private void Flush()
    {
        if (!_pageReady || _rendering || _pending is not { } document)
        {
            return;
        }

        _pending = null;
        _rendering = true;
        var literal = JsonSerializer.Serialize(document.Markdown);
        var newDocument = !string.Equals(_renderedPath, document.FullPath, StringComparison.OrdinalIgnoreCase);
        _renderedPath = document.FullPath;
        _renderVersion++;
        _ = Execute(
            $"window.__motuMarkdown = {literal}; window.__motuRenderVersion = {_renderVersion}; window.MoTu.closeZoom(); " +
            (newDocument ? "window.scrollTo(0, 0); " : string.Empty) +
            $"window.MoTu.renderDocument({(newDocument ? "false" : "true")});"); // 參數：重新整理同一份文件時保留捲動位置
    }

    private async Task Execute(string script)
    {
        try
        {
            await _core!.ExecuteScriptAsync(script);
        }
        catch (Exception ex) when (ex is InvalidOperationException or COMException or ObjectDisposedException)
        {
            // WebView2 已被關閉（視窗結束中）。
        }
    }

    private void OnNavigationCompleted(object? sender, CoreWebView2NavigationCompletedEventArgs e)
    {
        if (_pageReady)
        {
            return; // 之後被取消的連結導覽不影響已載入的頁面。
        }

        if (!e.IsSuccess)
        {
            FatalError?.Invoke("WebView 主頁載入失敗");
            return;
        }

        _pageReady = true;
        _ = Execute(ApplySettingsScript());
        Flush();
    }

    private void OnWebMessageReceived(object? sender, CoreWebView2WebMessageReceivedEventArgs e)
    {
        if (!IsViewerPage(e.Source))
        {
            return;
        }

        using var message = JsonDocument.Parse(e.WebMessageAsJson);
        var root = message.RootElement;
        if (root.ValueKind != JsonValueKind.Object || !root.TryGetProperty("type", out var typeElement))
        {
            return;
        }

        switch (typeElement.GetString())
        {
            case "zoom":
                ZoomStateChanged?.Invoke(root.GetProperty("open").GetBoolean());
                break;
            case "rendered":
                _rendering = false;
                if (root.TryGetProperty("headings", out var headings) && headings.ValueKind == JsonValueKind.Array)
                {
                    HeadingsChanged?.Invoke(headings.EnumerateArray()
                        .Select((h, i) => new Heading(i, h.GetProperty("level").GetInt32(), h.GetProperty("text").GetString() ?? string.Empty))
                        .ToList());
                }

                Flush();
                break;
            case "fatal":
                _rendering = false;
                FatalError?.Invoke(root.GetProperty("message").GetString() ?? string.Empty);
                Flush();
                break;
            case "drop":
                if (e.AdditionalObjects.OfType<CoreWebView2File>().FirstOrDefault() is { } file)
                {
                    FileDropped?.Invoke(file.Path);
                }

                break;
            case "command":
                Command?.Invoke(root.GetProperty("name").GetString() ?? string.Empty);
                break;
            case "documentLink":
                if (_renderedPath is { } sourcePath
                    && root.TryGetProperty("renderVersion", out var version)
                    && version.ValueKind == JsonValueKind.Number
                    && version.TryGetInt32(out var renderVersion) && renderVersion == _renderVersion
                    && root.TryGetProperty("href", out var href) && href.ValueKind == JsonValueKind.String
                    && href.GetString() is { } link
                    && MarkdownFileReader.ResolveRelativeMarkdownLink(sourcePath, link) is { } targetPath)
                {
                    DocumentLinkRequested?.Invoke(targetPath);
                }

                break;
        }
    }

    private static bool IsViewerPage(string url) =>
        url.Equals(ViewerPage, StringComparison.OrdinalIgnoreCase)
        || url.StartsWith(ViewerPage + "#", StringComparison.OrdinalIgnoreCase);

    private void OnNavigationStarting(object? sender, CoreWebView2NavigationStartingEventArgs e)
    {
        if (IsViewerPage(e.Uri) && (!_pageReady || e.Uri.Contains('#')))
        {
            return;
        }

        e.Cancel = true;
        OpenExternal(e.Uri);
    }

    private void OnNewWindowRequested(object? sender, CoreWebView2NewWindowRequestedEventArgs e)
    {
        e.Handled = true;
        OpenExternal(e.Uri);
    }

    /// <summary>只有 http／https／mailto 交給系統，其餘 scheme 一律阻擋。</summary>
    private static void OpenExternal(string url)
    {
        if (!Uri.TryCreate(url, UriKind.Absolute, out var uri)
            || uri.Scheme is not ("http" or "https" or "mailto")
            || uri.Host.Equals(Host, StringComparison.OrdinalIgnoreCase))
        {
            return;
        }

        try
        {
            Process.Start(new ProcessStartInfo(uri.AbsoluteUri) { UseShellExecute = true });
        }
        catch (Win32Exception)
        {
            // 沒有可處理的應用程式。
        }
    }
}
