using System.Text;

namespace MoTu.Core.Tests;

public class MarkdownFileReaderTests
{
    private readonly MarkdownFileReader _reader = new();

    [Theory]
    [InlineData("a.md", true)]
    [InlineData("a.MD", true)]
    [InlineData("a.Markdown", true)]
    [InlineData("a.markdown", true)]
    [InlineData("  a.md  ", true)]
    [InlineData("a.txt", false)]
    [InlineData("a.md.txt", false)]
    [InlineData("md", false)]
    [InlineData("", false)]
    [InlineData(null, false)]
    public void IsSupportedMarkdownName_ChecksExtensionCaseInsensitively(string? name, bool expected)
    {
        Assert.Equal(expected, MarkdownFileReader.IsSupportedMarkdownName(name));
    }

    [Fact]
    public void Read_RemovesBomAndBuildsPreview()
    {
        using var dir = new TempDir();
        var path = dir.WriteBytes(
            "readme.MD",
            [.. Encoding.UTF8.GetPreamble(), .. Encoding.UTF8.GetBytes("# 標題\n\n這是一段 *預覽* 文字")]);

        var result = Assert.IsType<OpenFileResult.Success>(_reader.Read(path));

        Assert.Equal("# 標題\n\n這是一段 *預覽* 文字", result.Document.Markdown);
        Assert.Equal("標題 這是一段 預覽 文字", result.Document.Preview);
        Assert.Equal("readme.MD", result.Document.DisplayName);
        Assert.Equal(Path.GetFullPath(path), result.Document.FullPath);
    }

    [Fact]
    public void Read_InvalidUtf8_ReturnsInvalidUtf8()
    {
        using var dir = new TempDir();
        var path = dir.WriteBytes("bad.md", [0xC3, 0x28]);

        var result = Assert.IsType<OpenFileResult.Failure>(_reader.Read(path));

        Assert.Equal(OpenFailureReason.InvalidUtf8, result.Reason);
        Assert.Equal("bad.md", result.DisplayName);
    }

    [Fact]
    public void Read_UnsupportedExtension_DoesNotReadFile()
    {
        using var dir = new TempDir();
        var path = dir.Write("readme.txt", "plain");

        var result = Assert.IsType<OpenFileResult.Failure>(_reader.Read(path));

        Assert.Equal(OpenFailureReason.UnsupportedExtension, result.Reason);
        Assert.Equal("readme.txt", result.DisplayName);
    }

    [Fact]
    public void Read_MissingFile_ReturnsNotFound()
    {
        using var dir = new TempDir();

        var result = Assert.IsType<OpenFileResult.Failure>(_reader.Read(dir.File("missing.md")));

        Assert.Equal(OpenFailureReason.NotFound, result.Reason);
    }

    [Fact]
    public void Read_MissingDirectory_ReturnsNotFound()
    {
        using var dir = new TempDir();

        var result = Assert.IsType<OpenFileResult.Failure>(_reader.Read(Path.Combine(dir.Path, "nope", "a.md")));

        Assert.Equal(OpenFailureReason.NotFound, result.Reason);
    }

    [Fact]
    public void Read_DirectoryNamedLikeMarkdown_ReturnsPermissionDenied()
    {
        using var dir = new TempDir();
        Directory.CreateDirectory(dir.File("folder.md"));

        var result = Assert.IsType<OpenFileResult.Failure>(_reader.Read(dir.File("folder.md")));

        Assert.Equal(OpenFailureReason.PermissionDenied, result.Reason);
    }

    [Fact]
    public void Read_LockedFile_ReturnsIoError()
    {
        using var dir = new TempDir();
        var path = dir.Write("locked.md", "# hi");
        using var handle = new FileStream(path, FileMode.Open, FileAccess.ReadWrite, FileShare.None);

        var result = Assert.IsType<OpenFileResult.Failure>(_reader.Read(path));

        Assert.Equal(OpenFailureReason.IoError, result.Reason);
    }

    [Fact]
    public void CreatePreview_StripsHeadingMarkersFenceLinesAndEmphasis()
    {
        var preview = MarkdownFileReader.CreatePreview(
            "# 標題\n\n```mermaid\ngraph TD\n```\n~~~\n## 第二段 **粗體** `code`\n\n");

        Assert.Equal("標題 graph TD 第二段 粗體 code", preview);
    }

    [Fact]
    public void CreatePreview_HandlesCrLfLineEndings()
    {
        Assert.Equal("a b", MarkdownFileReader.CreatePreview("a\r\n\r\nb"));
    }

    [Fact]
    public void CreatePreview_TruncatesTo160CharactersWithEllipsis()
    {
        var preview = MarkdownFileReader.CreatePreview(new string('字', 400));

        Assert.Equal(160, preview.Length);
        Assert.EndsWith("…", preview);
        Assert.Equal(new string('字', 159), preview[..159]);
    }

    [Fact]
    public void CreatePreview_KeepsExactly160CharactersUntouched()
    {
        var text = new string('字', 160);

        Assert.Equal(text, MarkdownFileReader.CreatePreview(text));
    }
}
