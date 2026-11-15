namespace MoTu.Core;

public sealed record ReaderSettings(int ContentScalePercent = 100, bool DiagramZoomEnabled = true);

public sealed class SettingsStore(string filePath)
{
    public static readonly IReadOnlyList<int> ScaleSteps = [85, 100, 115, 130];

    public ReaderSettings Load()
    {
        var stored = JsonFile.TryRead<StoredSettings>(filePath);
        return stored is null
            ? new ReaderSettings()
            : new ReaderSettings(NormalizeScale(stored.ContentScalePercent), stored.DiagramZoomEnabled);
    }

    public void Save(ReaderSettings settings)
    {
        JsonFile.TryWrite(
            filePath,
            new StoredSettings
            {
                ContentScalePercent = NormalizeScale(settings.ContentScalePercent),
                DiagramZoomEnabled = settings.DiagramZoomEnabled,
            });
    }

    public static int NormalizeScale(int value) => ScaleSteps.Contains(value) ? value : 100;

    private sealed class StoredSettings
    {
        public int ContentScalePercent { get; init; } = 100;
        public bool DiagramZoomEnabled { get; init; } = true;
    }
}
