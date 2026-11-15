namespace MoTu.Core;

public sealed class RecentFile
{
    public string FullPath { get; init; } = string.Empty;
    public string DisplayName { get; init; } = string.Empty;
    public string Preview { get; init; } = string.Empty;
    public DateTimeOffset LastOpenedAt { get; init; }
}

public sealed class RecentFilesStore(string filePath, Func<DateTimeOffset>? clock = null)
{
    public const int MaxEntries = 20;

    private readonly Func<DateTimeOffset> _clock = clock ?? (() => DateTimeOffset.Now);
    private readonly object _gate = new();

    /// <summary>依最後開啟時間新到舊；檔案不存在或損毀時回傳空清單。</summary>
    public IReadOnlyList<RecentFile> Load()
    {
        lock (_gate)
        {
            return ReadAll();
        }
    }

    public void Save(MarkdownDocument document)
    {
        lock (_gate)
        {
            var entry = new RecentFile
            {
                FullPath = document.FullPath,
                DisplayName = document.DisplayName,
                Preview = document.Preview,
                LastOpenedAt = _clock(),
            };
            var list = ReadAll()
                .Where(item => !SamePath(item.FullPath, document.FullPath))
                .Prepend(entry)
                .OrderByDescending(item => item.LastOpenedAt)
                .Take(MaxEntries)
                .ToList();
            JsonFile.TryWrite(filePath, list);
        }
    }

    public void Remove(string fullPath)
    {
        lock (_gate)
        {
            var list = ReadAll();
            var kept = list.Where(item => !SamePath(item.FullPath, fullPath)).ToList();
            if (kept.Count != list.Count)
            {
                JsonFile.TryWrite(filePath, kept);
            }
        }
    }

    private List<RecentFile> ReadAll()
    {
        var items = JsonFile.TryRead<List<RecentFile?>>(filePath);
        if (items is null)
        {
            return [];
        }

        return items
            .Where(item => item is { FullPath.Length: > 0 })
            .Select(item => item!)
            .GroupBy(item => item.FullPath, StringComparer.OrdinalIgnoreCase)
            .Select(group => group.OrderByDescending(item => item.LastOpenedAt).First())
            .OrderByDescending(item => item.LastOpenedAt)
            .Take(MaxEntries)
            .ToList();
    }

    private static bool SamePath(string a, string b) => string.Equals(a, b, StringComparison.OrdinalIgnoreCase);
}
