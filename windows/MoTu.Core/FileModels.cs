namespace MoTu.Core;

public enum OpenFailureReason
{
    UnsupportedExtension,
    PermissionDenied,
    NotFound,
    InvalidUtf8,
    IoError,
}

public enum OpenSource
{
    /// <summary>檔案對話框、拖放、命令列。</summary>
    Direct,

    /// <summary>最近清單，或重新整理目前文件。</summary>
    Recent,
}

public sealed record MarkdownDocument(string DisplayName, string FullPath, string Markdown, string Preview);

public abstract record OpenFileResult
{
    private OpenFileResult() { }

    public sealed record Success(MarkdownDocument Document) : OpenFileResult;

    public sealed record Failure(OpenFailureReason Reason, string? DisplayName) : OpenFileResult;
}
