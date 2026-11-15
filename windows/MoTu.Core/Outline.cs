namespace MoTu.Core;

/// <summary>文件中的一個標題；Index 是它在文件所有標題中的順序（用來捲動定位）。</summary>
public sealed record Heading(int Index, int Level, string Text);

/// <summary>大綱的一列；Depth 是縮排層級（0 為最上層）。</summary>
public sealed record OutlineEntry(int Index, string Text, int Depth);

public static class Outline
{
    /// <summary>
    /// 由標題清單建立大綱。文件只有一個 H1 時視為文件標題（側欄頂端已顯示檔名），不列入；
    /// 其餘標題以最淺的層級為最上層。
    /// </summary>
    public static IReadOnlyList<OutlineEntry> Build(IReadOnlyList<Heading> headings)
    {
        var named = headings.Where(h => !string.IsNullOrWhiteSpace(h.Text)).ToList();
        if (named.Count(h => h.Level == 1) == 1)
        {
            named.RemoveAll(h => h.Level == 1);
        }

        if (named.Count == 0)
        {
            return [];
        }

        var top = named.Min(h => h.Level);
        return named.Select(h => new OutlineEntry(h.Index, h.Text.Trim(), h.Level - top)).ToList();
    }
}
