namespace MoTu.Core;

public sealed class FileOpener(MarkdownFileReader reader, RecentFilesStore recentFiles)
{
    public OpenFileResult Open(string path, OpenSource source)
    {
        var result = reader.Read(path);
        switch (result)
        {
            case OpenFileResult.Success success:
                recentFiles.Save(success.Document);
                break;
            case OpenFileResult.Failure { Reason: OpenFailureReason.NotFound } when source == OpenSource.Recent:
                recentFiles.Remove(SafeFullPath(path));
                break;
        }

        return result;
    }

    private static string SafeFullPath(string path)
    {
        try
        {
            return Path.GetFullPath(path);
        }
        catch (Exception ex) when (ex is ArgumentException or NotSupportedException or PathTooLongException)
        {
            return path;
        }
    }
}
