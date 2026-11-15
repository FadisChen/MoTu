namespace MoTu.Core.Tests;

public class RecentFilesStoreTests
{
    private static MarkdownDocument Doc(string path, string preview = "p") =>
        new(Path.GetFileName(path), path, "# x", preview);

    private sealed class Clock
    {
        private DateTimeOffset _now = new(2026, 1, 1, 0, 0, 0, TimeSpan.Zero);

        public DateTimeOffset Next() => _now = _now.AddMinutes(1);
    }

    private static RecentFilesStore NewStore(TempDir dir) =>
        new(dir.File("recent.json"), new Clock().Next);

    [Fact]
    public void Load_MissingFile_IsEmpty()
    {
        using var dir = new TempDir();

        Assert.Empty(NewStore(dir).Load());
    }

    [Theory]
    [InlineData("not json at all")]
    [InlineData("{\"oops\": 1}")]
    [InlineData("[null, {\"FullPath\": \"\"}]")]
    [InlineData("")]
    public void Load_CorruptJson_IsEmptyAndDoesNotThrow(string content)
    {
        using var dir = new TempDir();
        dir.Write("recent.json", content);

        Assert.Empty(NewStore(dir).Load());
    }

    [Fact]
    public void Save_CorruptFile_IsReplacedWithValidList()
    {
        using var dir = new TempDir();
        dir.Write("recent.json", "garbage");
        var store = NewStore(dir);

        store.Save(Doc(@"C:\docs\a.md"));

        Assert.Single(store.Load());
    }

    [Fact]
    public void Save_UpsertsByPathIgnoringCase_AndUpdatesFields()
    {
        using var dir = new TempDir();
        var store = NewStore(dir);

        store.Save(Doc(@"C:\Docs\A.md", "old"));
        store.Save(Doc(@"c:\docs\a.MD", "new"));

        var item = Assert.Single(store.Load());
        Assert.Equal("new", item.Preview);
        Assert.Equal(@"c:\docs\a.MD", item.FullPath);
    }

    [Fact]
    public void Load_OrdersByLastOpenedNewestFirst_AndReopenMovesToTop()
    {
        using var dir = new TempDir();
        var store = NewStore(dir);

        store.Save(Doc(@"C:\a.md"));
        store.Save(Doc(@"C:\b.md"));
        store.Save(Doc(@"C:\c.md"));
        store.Save(Doc(@"C:\a.md"));

        Assert.Equal(["a.md", "c.md", "b.md"], store.Load().Select(f => f.DisplayName));
    }

    [Fact]
    public void Save_KeepsAtMost20_DroppingOldest()
    {
        using var dir = new TempDir();
        var store = NewStore(dir);

        for (var i = 1; i <= 25; i++)
        {
            store.Save(Doc($@"C:\f{i}.md"));
        }

        var items = store.Load();
        Assert.Equal(20, items.Count);
        Assert.Equal("f25.md", items[0].DisplayName);
        Assert.Equal("f6.md", items[^1].DisplayName);
    }

    [Fact]
    public void Remove_DeletesSingleEntryIgnoringCase()
    {
        using var dir = new TempDir();
        var store = NewStore(dir);
        store.Save(Doc(@"C:\a.md"));
        store.Save(Doc(@"C:\b.md"));

        store.Remove(@"c:\A.MD");

        Assert.Equal(["b.md"], store.Load().Select(f => f.DisplayName));
    }

    [Fact]
    public void Remove_UnknownPath_IsNoOp()
    {
        using var dir = new TempDir();
        var store = NewStore(dir);
        store.Save(Doc(@"C:\a.md"));

        store.Remove(@"C:\zzz.md");

        Assert.Single(store.Load());
    }

    [Fact]
    public void Data_SurvivesNewStoreInstance_WithChineseText()
    {
        using var dir = new TempDir();
        var path = dir.File("sub/recent.json");
        new RecentFilesStore(path).Save(new MarkdownDocument("說明.md", @"C:\文件\說明.md", "x", "預覽 文字"));

        var item = Assert.Single(new RecentFilesStore(path).Load());

        Assert.Equal("說明.md", item.DisplayName);
        Assert.Equal("預覽 文字", item.Preview);
    }
}
