namespace MoTu.Core.Tests;

public class FileOpenerTests
{
    private static (FileOpener Opener, RecentFilesStore Recent) Create(TempDir dir)
    {
        var recent = new RecentFilesStore(dir.File("recent.json"));
        return (new FileOpener(new MarkdownFileReader(), recent), recent);
    }

    [Fact]
    public void Open_Success_RecordsRecentFile()
    {
        using var dir = new TempDir();
        var (opener, recent) = Create(dir);
        var path = dir.Write("ok.md", "# hello");

        Assert.IsType<OpenFileResult.Success>(opener.Open(path, OpenSource.Direct));

        var item = Assert.Single(recent.Load());
        Assert.Equal("ok.md", item.DisplayName);
        Assert.Equal(Path.GetFullPath(path), item.FullPath);
    }

    [Fact]
    public void Open_Failure_DoesNotRecord()
    {
        using var dir = new TempDir();
        var (opener, recent) = Create(dir);

        opener.Open(dir.Write("note.txt", "x"), OpenSource.Direct);
        opener.Open(dir.File("missing.md"), OpenSource.Direct);
        opener.Open(dir.WriteBytes("bad.md", [0xC3, 0x28]), OpenSource.Direct);

        Assert.Empty(recent.Load());
    }

    [Fact]
    public void Open_FromRecent_NotFound_RemovesEntry()
    {
        using var dir = new TempDir();
        var (opener, recent) = Create(dir);
        var keep = dir.Write("keep.md", "# keep");
        var gone = dir.Write("gone.md", "# gone");
        opener.Open(keep, OpenSource.Direct);
        opener.Open(gone, OpenSource.Direct);
        File.Delete(gone);

        var result = Assert.IsType<OpenFileResult.Failure>(opener.Open(gone, OpenSource.Recent));

        Assert.Equal(OpenFailureReason.NotFound, result.Reason);
        Assert.Equal(["keep.md"], recent.Load().Select(f => f.DisplayName));
    }

    [Fact]
    public void Open_FromRecent_OtherFailure_KeepsEntry()
    {
        using var dir = new TempDir();
        var (opener, recent) = Create(dir);
        var path = dir.Write("a.md", "# a");
        opener.Open(path, OpenSource.Direct);
        File.WriteAllBytes(path, [0xC3, 0x28]);

        var result = Assert.IsType<OpenFileResult.Failure>(opener.Open(path, OpenSource.Recent));

        Assert.Equal(OpenFailureReason.InvalidUtf8, result.Reason);
        Assert.Single(recent.Load());
    }

    [Fact]
    public void Open_Direct_NotFound_DoesNotTouchRecent()
    {
        using var dir = new TempDir();
        var (opener, recent) = Create(dir);
        var path = dir.Write("a.md", "# a");
        opener.Open(path, OpenSource.Direct);
        File.Delete(path);

        opener.Open(path, OpenSource.Direct);

        Assert.Single(recent.Load());
    }
}
