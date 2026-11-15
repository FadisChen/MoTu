using System.IO;
using System.Windows;
using MoTu.Core;

namespace MoTu.App;

/// <summary>首頁最近清單的顯示用資料。</summary>
internal sealed class RecentItem(RecentFile file, DateTimeOffset now)
{
    public string FullPath { get; } = file.FullPath;
    public string DisplayName { get; } = file.DisplayName;
    public string Folder { get; } = Path.GetDirectoryName(file.FullPath) ?? string.Empty;
    public string Preview { get; } = file.Preview;
    public Visibility PreviewVisibility { get; } = file.Preview.Length > 0 ? Visibility.Visible : Visibility.Collapsed;
    public string TimeText { get; } = FormatRelative(file.LastOpenedAt, now);

    public static string FormatRelative(DateTimeOffset time, DateTimeOffset now)
    {
        var elapsed = now - time;
        if (elapsed < TimeSpan.FromMinutes(1))
        {
            return "剛剛";
        }

        if (elapsed < TimeSpan.FromHours(1))
        {
            return $"{(int)elapsed.TotalMinutes} 分鐘前";
        }

        var days = (now.LocalDateTime.Date - time.LocalDateTime.Date).Days;
        if (days == 0)
        {
            return $"{(int)elapsed.TotalHours} 小時前";
        }

        if (days == 1)
        {
            return "昨天";
        }

        return days < 7 ? $"{days} 天前" : time.LocalDateTime.ToString("yyyy/M/d");
    }
}
