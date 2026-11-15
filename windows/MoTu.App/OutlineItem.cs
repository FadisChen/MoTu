using System.Windows;
using MoTu.Core;

namespace MoTu.App;

/// <summary>大綱側欄一列的顯示用資料；每深一層向右縮排 14。</summary>
internal sealed class OutlineItem(OutlineEntry entry)
{
    public int Index { get; } = entry.Index;
    public string Text { get; } = entry.Text;
    public Thickness Indent { get; } = new(entry.Depth * 14, 0, 0, 0);
}
