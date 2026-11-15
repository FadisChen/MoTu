namespace MoTu.Core.Tests;

public class SettingsStoreTests
{
    [Fact]
    public void Load_MissingFile_ReturnsDefaults()
    {
        using var dir = new TempDir();

        var settings = new SettingsStore(dir.File("settings.json")).Load();

        Assert.Equal(100, settings.ContentScalePercent);
        Assert.True(settings.DiagramZoomEnabled);
    }

    [Fact]
    public void SaveThenLoad_RoundTrips()
    {
        using var dir = new TempDir();
        var path = dir.File("nested/settings.json");

        new SettingsStore(path).Save(new ReaderSettings(130, false));
        var loaded = new SettingsStore(path).Load();

        Assert.Equal(130, loaded.ContentScalePercent);
        Assert.False(loaded.DiagramZoomEnabled);
    }

    [Theory]
    [InlineData(85)]
    [InlineData(100)]
    [InlineData(115)]
    [InlineData(130)]
    public void SupportedScales_ArePreserved(int percent)
    {
        using var dir = new TempDir();
        var store = new SettingsStore(dir.File("settings.json"));

        store.Save(new ReaderSettings(percent));

        Assert.Equal(percent, store.Load().ContentScalePercent);
    }

    [Theory]
    [InlineData(99)]
    [InlineData(0)]
    [InlineData(-5)]
    [InlineData(500)]
    public void UnsupportedScale_OnSave_FallsBackTo100(int percent)
    {
        using var dir = new TempDir();
        var store = new SettingsStore(dir.File("settings.json"));

        store.Save(new ReaderSettings(percent, false));

        Assert.Equal(100, store.Load().ContentScalePercent);
    }

    [Fact]
    public void UnsupportedScale_OnDisk_FallsBackTo100_AndKeepsOtherField()
    {
        using var dir = new TempDir();
        var path = dir.Write("settings.json", "{\"ContentScalePercent\": 99, \"DiagramZoomEnabled\": false}");

        var loaded = new SettingsStore(path).Load();

        Assert.Equal(100, loaded.ContentScalePercent);
        Assert.False(loaded.DiagramZoomEnabled);
    }

    [Fact]
    public void CorruptFile_ReturnsDefaults()
    {
        using var dir = new TempDir();
        var path = dir.Write("settings.json", "{{{");

        Assert.Equal(new ReaderSettings(), new SettingsStore(path).Load());
    }
}
