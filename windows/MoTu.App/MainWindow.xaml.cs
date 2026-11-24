using System.IO;
using System.Reflection;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Input;
using Microsoft.Win32;
using MoTu.Core;

namespace MoTu.App;

public partial class MainWindow : Window
{
    private enum Screen
    {
        Home,
        Viewer,
        Settings,
        Error,
    }

    private enum DocumentNavigation
    {
        New,
        Link,
        Refresh,
    }

    private readonly string? _startupPath;
    private readonly RecentFilesStore _recentFiles;
    private readonly SettingsStore _settingsStore;
    private readonly FileOpener _opener;
    private readonly ViewerHost _viewer;
    private readonly RadioButton[] _scaleButtons;
    private readonly Stack<MarkdownDocument> _documentHistory = new();

    private ReaderSettings _settings;
    private MarkdownDocument? _document;
    private Screen _screen = Screen.Home;
    private Screen _screenBeforeSettings = Screen.Home;
    private bool _zoomOpen;
    private int _openSequence;

    internal MainWindow(string? startupPath)
    {
        InitializeComponent();
        _startupPath = startupPath;

        var dataDirectory = Path.Combine(
            Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "MoTu");
        _recentFiles = new RecentFilesStore(Path.Combine(dataDirectory, "recent.json"));
        _settingsStore = new SettingsStore(Path.Combine(dataDirectory, "settings.json"));
        _opener = new FileOpener(new MarkdownFileReader(), _recentFiles);
        _settings = _settingsStore.Load();

        _viewer = new ViewerHost(Web);
        _viewer.HeadingsChanged += headings =>
            OutlineList.ItemsSource = Outline.Build(headings).Select(entry => new OutlineItem(entry)).ToList();
        _viewer.ZoomStateChanged += open => _zoomOpen = open;
        _viewer.FatalError += message => ShowError(OpenFailureReason.IoError, _document?.DisplayName, message);
        // 不在 WebView2 的事件處理常式內直接開模態對話框，延後到訊息處理完再執行。
        _viewer.Command += name => Dispatcher.BeginInvoke(() => OnViewerCommand(name));
        _viewer.FileDropped += path => _ = OpenPathAsync(path, OpenSource.Direct);
        _viewer.DocumentLinkRequested += path =>
        {
            if (_screen == Screen.Viewer)
            {
                _ = OpenPathAsync(path, OpenSource.Direct, DocumentNavigation.Link);
            }
        };
        _viewer.ApplySettings(_settings);

        _scaleButtons = [Scale85, Scale100, Scale115, Scale130];
        VersionText.Text = "版本 " + Assembly.GetExecutingAssembly().GetName().Version?.ToString(3);
        SyncSettingsControls();
        RefreshRecentList();
        Navigate(Screen.Home);
    }

    private async void Window_Loaded(object sender, RoutedEventArgs e)
    {
        try
        {
            await _viewer.InitializeAsync();
        }
        catch (Exception ex)
        {
            MessageBox.Show(
                this,
                "無法啟動內建的 WebView2 檢視元件，請確認已安裝 Microsoft Edge WebView2 Runtime。\n\n" + ex.Message,
                "墨圖",
                MessageBoxButton.OK,
                MessageBoxImage.Error);
            Close();
            return;
        }

        if (_startupPath is not null)
        {
            await OpenPathAsync(_startupPath, OpenSource.Direct);
        }
    }

    // ---- 開檔 ----

    private async Task OpenPathAsync(string path, OpenSource source, DocumentNavigation navigation = DocumentNavigation.New)
    {
        var sequence = ++_openSequence;
        var previous = _document;
        OpenFileResult result;
        try
        {
            result = await Task.Run(() => _opener.Open(path, source));
        }
        catch (Exception)
        {
            result = new OpenFileResult.Failure(OpenFailureReason.IoError, Path.GetFileName(path));
        }

        if (sequence != _openSequence)
        {
            return; // 已有較新的開檔要求。
        }

        if (navigation == DocumentNavigation.New)
        {
            _documentHistory.Clear();
        }
        else if (navigation == DocumentNavigation.Link && previous is not null
                 && (result is not OpenFileResult.Success linked
                     || !string.Equals(previous.FullPath, linked.Document.FullPath, StringComparison.OrdinalIgnoreCase)))
        {
            _documentHistory.Push(previous);
        }

        RefreshRecentList();
        switch (result)
        {
            case OpenFileResult.Success success:
                ShowDocument(success.Document);
                break;
            case OpenFileResult.Failure failure:
                _document = null;
                ShowError(failure.Reason, failure.DisplayName, null);
                break;
        }
    }

    private void ShowDocument(MarkdownDocument document)
    {
        _document = document;
        OutlineRootText.Text = document.DisplayName;
        _viewer.Show(document);
        Navigate(Screen.Viewer);
    }

    private bool _dialogOpen;

    private void ShowOpenDialog()
    {
        if (_dialogOpen)
        {
            return;
        }

        _dialogOpen = true;
        try
        {
            var dialog = new OpenFileDialog
            {
                Title = "開啟檔案",
                Filter = "Markdown 文件 (*.md;*.markdown)|*.md;*.markdown",
            };
            if (dialog.ShowDialog(this) == true)
            {
                _ = OpenPathAsync(dialog.FileName, OpenSource.Direct);
            }
        }
        finally
        {
            _dialogOpen = false;
        }
    }

    private void RefreshDocument()
    {
        if (_screen == Screen.Viewer && _document is not null)
        {
            _ = OpenPathAsync(_document.FullPath, OpenSource.Recent, DocumentNavigation.Refresh);
        }
    }

    private void OnViewerCommand(string name)
    {
        switch (name)
        {
            case "refresh":
                RefreshDocument();
                break;
            case "open":
                ShowOpenDialog();
                break;
        }
    }

    // ---- 畫面切換 ----

    private void Navigate(Screen screen)
    {
        if (screen == Screen.Home)
        {
            _openSequence++;
            _documentHistory.Clear();
        }

        _screen = screen;
        HomeView.Visibility = VisibleIf(screen == Screen.Home);
        ViewerView.Visibility = VisibleIf(screen == Screen.Viewer);
        SettingsView.Visibility = VisibleIf(screen == Screen.Settings);
        ErrorView.Visibility = VisibleIf(screen == Screen.Error);

        BackButton.Visibility = VisibleIf(screen != Screen.Home);
        RefreshButton.Visibility = VisibleIf(screen == Screen.Viewer);
        SettingsButton.Visibility = VisibleIf(screen != Screen.Settings);
        TitleText.Text = screen switch
        {
            Screen.Viewer => _document?.DisplayName ?? "墨圖",
            Screen.Settings => "設定",
            Screen.Error => "開啟檔案",
            _ => "墨圖",
        };
        // 工作列與 Alt+Tab 顯示的是視窗標題；開著文件時以檔名為先，多開才分辨得出是哪一份。
        Title = screen == Screen.Viewer && _document is not null ? $"{_document.DisplayName} - 墨圖 MoTu" : "墨圖 MoTu";
    }

    private static Visibility VisibleIf(bool condition) => condition ? Visibility.Visible : Visibility.Collapsed;

    private void ShowError(OpenFailureReason reason, string? displayName, string? renderMessage)
    {
        var renderFailure = renderMessage is not null;
        ErrorTitle.Text = renderFailure
            ? "文件渲染失敗"
            : reason == OpenFailureReason.UnsupportedExtension ? "不支援的檔案類型" : "無法開啟這個檔案";
        ErrorDescription.Text = renderFailure
            ? "Markdown 或 Mermaid 內容無法完成離線渲染，請修正內容後再試一次。"
            : reason switch
            {
                OpenFailureReason.UnsupportedExtension => "墨圖目前只支援 .md 與 .markdown 檔案。",
                OpenFailureReason.InvalidUtf8 => "檔案不是有效的 UTF-8 編碼，請轉換編碼後再試一次。",
                OpenFailureReason.PermissionDenied or OpenFailureReason.NotFound =>
                    "檔案可能已被移動、刪除，或目前沒有存取權限。請確認檔案仍存在後再試一次。",
                _ => "讀取檔案時發生錯誤，請確認檔案仍可存取後再試一次。",
            };
        ErrorName.Text = displayName ?? string.Empty;
        ErrorNameChip.Visibility = VisibleIf(!string.IsNullOrWhiteSpace(displayName));
        var detail = renderMessage is null ? string.Empty : Truncate(renderMessage, 240);
        ErrorDetail.Text = renderFailure ? (detail.Length > 0 ? detail : "未知渲染錯誤") : string.Empty;
        ErrorDetail.Visibility = VisibleIf(renderFailure);
        Navigate(Screen.Error);
    }

    private static string Truncate(string value, int length) => value.Length <= length ? value : value[..length];

    private void RefreshRecentList()
    {
        var now = DateTimeOffset.Now;
        var items = _recentFiles.Load().Select(file => new RecentItem(file, now)).ToList();
        RecentList.ItemsSource = items;
        RecentScroll.Visibility = VisibleIf(items.Count > 0);
        EmptyState.Visibility = VisibleIf(items.Count == 0);
    }

    // ---- 設定 ----

    private void SyncSettingsControls()
    {
        foreach (var button in _scaleButtons)
        {
            button.IsChecked = (string)button.Tag == _settings.ContentScalePercent.ToString();
        }

        ZoomOn.IsChecked = _settings.DiagramZoomEnabled;
        ZoomOff.IsChecked = !_settings.DiagramZoomEnabled;
    }

    private void UpdateSettings(ReaderSettings settings)
    {
        _settings = settings;
        _settingsStore.Save(settings);
        _viewer.ApplySettings(settings);
    }

    // Checked 也會在程式同步控制項時觸發；值與目前設定相同就略過。
    private void Scale_Checked(object sender, RoutedEventArgs e)
    {
        var percent = int.Parse((string)((RadioButton)sender).Tag);
        if (percent != _settings.ContentScalePercent)
        {
            UpdateSettings(_settings with { ContentScalePercent = percent });
        }
    }

    private void ZoomOn_Checked(object sender, RoutedEventArgs e)
    {
        if (!_settings.DiagramZoomEnabled)
        {
            UpdateSettings(_settings with { DiagramZoomEnabled = true });
        }
    }

    private void ZoomOff_Checked(object sender, RoutedEventArgs e)
    {
        if (_settings.DiagramZoomEnabled)
        {
            UpdateSettings(_settings with { DiagramZoomEnabled = false });
        }
    }

    // ---- 事件 ----

    private void Back_Click(object sender, RoutedEventArgs e)
    {
        switch (_screen)
        {
            case Screen.Viewer when _zoomOpen:
                _viewer.CloseZoom();
                break;
            case Screen.Settings:
                Navigate(_screenBeforeSettings == Screen.Viewer && _document is not null ? Screen.Viewer : Screen.Home);
                break;
            case Screen.Viewer or Screen.Error when _documentHistory.TryPop(out var previous):
                _openSequence++;
                ShowDocument(previous);
                break;
            default:
                Navigate(Screen.Home);
                break;
        }
    }

    private void OutlineItem_Click(object sender, RoutedEventArgs e)
    {
        if (((FrameworkElement)sender).DataContext is OutlineItem item)
        {
            _viewer.ScrollToHeading(item.Index);
        }
    }

    private void OutlineRoot_Click(object sender, RoutedEventArgs e) => _viewer.ScrollToHeading(-1);

    // 視窗太窄時收起大綱，把空間留給內文。
    private void ViewerView_SizeChanged(object sender, SizeChangedEventArgs e) =>
        OutlinePanel.Visibility = VisibleIf(e.NewSize.Width >= 760);

    private void Refresh_Click(object sender, RoutedEventArgs e) => RefreshDocument();

    private void Open_Click(object sender, RoutedEventArgs e) => ShowOpenDialog();

    private void Settings_Click(object sender, RoutedEventArgs e)
    {
        _screenBeforeSettings = _screen;
        Navigate(Screen.Settings);
    }

    private void ErrorHome_Click(object sender, RoutedEventArgs e) => Navigate(Screen.Home);

    private void RecentItem_Click(object sender, RoutedEventArgs e)
    {
        if (((FrameworkElement)sender).DataContext is RecentItem item)
        {
            _ = OpenPathAsync(item.FullPath, OpenSource.Recent);
        }
    }

    private void RemoveRecent_Click(object sender, RoutedEventArgs e)
    {
        if (((FrameworkElement)sender).DataContext is RecentItem item)
        {
            _recentFiles.Remove(item.FullPath);
            RefreshRecentList();
        }
    }

    private void Window_PreviewKeyDown(object sender, KeyEventArgs e)
    {
        if (e.Key == Key.Escape && _screen == Screen.Viewer && _zoomOpen)
        {
            _viewer.CloseZoom();
            e.Handled = true;
        }
        else if (e.Key == Key.F5)
        {
            RefreshDocument();
            e.Handled = true;
        }
        else if (e.Key == Key.O && Keyboard.Modifiers == ModifierKeys.Control)
        {
            ShowOpenDialog();
            e.Handled = true;
        }
    }

    private void Window_PreviewDragOver(object sender, DragEventArgs e)
    {
        e.Effects = e.Data.GetDataPresent(DataFormats.FileDrop) ? DragDropEffects.Copy : DragDropEffects.None;
        e.Handled = true;
    }

    private void Window_Drop(object sender, DragEventArgs e)
    {
        if (e.Data.GetData(DataFormats.FileDrop) is string[] { Length: > 0 } files)
        {
            _ = OpenPathAsync(files[0], OpenSource.Direct);
        }
    }
}
