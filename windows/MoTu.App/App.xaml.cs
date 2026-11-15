using System.Windows;

namespace MoTu.App;

public partial class App : Application
{
    protected override void OnStartup(StartupEventArgs e)
    {
        base.OnStartup(e);
        // 命令列第一個參數為檔案路徑（供檔案總管「開啟檔案」使用）。
        var startupPath = e.Args.Length > 0 ? e.Args[0] : null;
        new MainWindow(startupPath).Show();
    }
}
