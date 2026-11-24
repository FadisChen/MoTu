using System.Text;
using System.Text.RegularExpressions;

namespace MoTu.Core;

public sealed partial class MarkdownFileReader
{
    private const int PreviewLimit = 160;

    private static readonly UTF8Encoding StrictUtf8 = new(false, throwOnInvalidBytes: true);

    public OpenFileResult Read(string path)
    {
        var displayName = Path.GetFileName(path ?? string.Empty);
        if (!IsSupportedMarkdownName(displayName))
        {
            return new OpenFileResult.Failure(OpenFailureReason.UnsupportedExtension, displayName);
        }

        string fullPath;
        byte[] bytes;
        try
        {
            fullPath = Path.GetFullPath(path!);
            bytes = File.ReadAllBytes(fullPath);
        }
        catch (UnauthorizedAccessException)
        {
            return new OpenFileResult.Failure(OpenFailureReason.PermissionDenied, displayName);
        }
        catch (Exception ex) when (ex is FileNotFoundException or DirectoryNotFoundException
                                       or ArgumentException or NotSupportedException)
        {
            return new OpenFileResult.Failure(OpenFailureReason.NotFound, displayName);
        }
        catch (IOException)
        {
            return new OpenFileResult.Failure(OpenFailureReason.IoError, displayName);
        }

        string markdown;
        try
        {
            markdown = StrictUtf8.GetString(bytes);
            if (markdown.StartsWith('﻿'))
            {
                markdown = markdown[1..];
            }
        }
        catch (DecoderFallbackException)
        {
            return new OpenFileResult.Failure(OpenFailureReason.InvalidUtf8, displayName);
        }

        return new OpenFileResult.Success(
            new MarkdownDocument(displayName, fullPath, markdown, CreatePreview(markdown)));
    }

    public static bool IsSupportedMarkdownName(string? name)
    {
        var value = name?.Trim();
        return value is not null
            && (value.EndsWith(".md", StringComparison.OrdinalIgnoreCase)
                || value.EndsWith(".markdown", StringComparison.OrdinalIgnoreCase));
    }

    public static string? ResolveRelativeMarkdownLink(string documentFullPath, string href)
    {
        var suffix = href.IndexOfAny(['?', '#']);
        var path = Uri.UnescapeDataString(suffix < 0 ? href : href[..suffix]).Replace('\\', '/');
        if (Path.IsPathRooted(path) || path.IndexOfAny([':', '*', '?']) >= 0
            || path.IndexOfAny(Path.GetInvalidPathChars()) >= 0
            || !IsSupportedMarkdownName(Path.GetFileName(path)))
        {
            return null;
        }

        try
        {
            return Path.GetFullPath(path, Path.GetDirectoryName(documentFullPath)!);
        }
        catch (Exception ex) when (ex is ArgumentException or NotSupportedException or PathTooLongException)
        {
            return null;
        }
    }

    public static string CreatePreview(string markdown)
    {
        var lines = LineBreak().Split(markdown)
            .Select(line => line.Trim())
            .Where(line => line.Length > 0)
            .Where(line => !line.StartsWith("```", StringComparison.Ordinal)
                           && !line.StartsWith("~~~", StringComparison.Ordinal))
            .Select(line => HeadingMarker().Replace(line, string.Empty))
            .Select(line => EmphasisMarkers().Replace(line, string.Empty));
        var preview = Whitespace().Replace(string.Join(' ', lines), " ").Trim();
        return preview.Length > PreviewLimit ? preview[..(PreviewLimit - 1)].TrimEnd() + "…" : preview;
    }

    [GeneratedRegex(@"\r\n|\n|\r")]
    private static partial Regex LineBreak();

    [GeneratedRegex(@"^#{1,6}\s+")]
    private static partial Regex HeadingMarker();

    [GeneratedRegex(@"[*_`~]")]
    private static partial Regex EmphasisMarkers();

    [GeneratedRegex(@"\s+")]
    private static partial Regex Whitespace();
}
