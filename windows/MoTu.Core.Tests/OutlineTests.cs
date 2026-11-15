namespace MoTu.Core.Tests;

public class OutlineTests
{
    private static Heading H(int index, int level, string text) => new(index, level, text);

    [Fact]
    public void Build_SingleH1_IsDroppedAndChildrenPromoted()
    {
        var entries = Outline.Build([H(0, 1, "標題"), H(1, 2, "A"), H(2, 3, "A-1"), H(3, 2, "B")]);

        Assert.Equal(["A", "A-1", "B"], entries.Select(e => e.Text));
        Assert.Equal([0, 1, 0], entries.Select(e => e.Depth));
        Assert.Equal([1, 2, 3], entries.Select(e => e.Index));
    }

    [Fact]
    public void Build_MultipleH1_KeepsAllAtTopLevel()
    {
        var entries = Outline.Build([H(0, 1, "一"), H(1, 2, "一.1"), H(2, 1, "二")]);

        Assert.Equal([0, 1, 0], entries.Select(e => e.Depth));
    }

    [Fact]
    public void Build_NoH1_UsesShallowestLevelAsTop()
    {
        var entries = Outline.Build([H(0, 2, "A"), H(1, 4, "deep")]);

        Assert.Equal([0, 2], entries.Select(e => e.Depth));
    }

    [Fact]
    public void Build_SkipsBlankHeadings_AndHandlesEmpty()
    {
        Assert.Empty(Outline.Build([]));
        Assert.Empty(Outline.Build([H(0, 1, "only title")]));
        Assert.Equal(["A"], Outline.Build([H(0, 2, "  "), H(1, 2, " A ")]).Select(e => e.Text));
    }
}
