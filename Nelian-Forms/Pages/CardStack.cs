using Nelian.Forms;

namespace Nelian.Pages;

/// <summary>
/// The cards at the top centre of a page (the old pages' dlRender/dlInfo): the game launching, downloads and their
/// results. One card per id, the newest on top; "ok" goes after 3.5 s and "err" after 6 s, the others stay until
/// <see cref="Hide"/>. Use on the UI thread.
/// </summary>
public sealed class CardStack
{
    private const int CardWidth = 340;
    private readonly Form _form;
    private readonly Dictionary<string, Entry> _cards = new();
    private StackPanel? _host;
    private static int _seq;

    private sealed class Entry { public ToastCard Card = null!; public int Turn; }

    public CardStack(Form form) => _form = form;

    /// <summary>state: "info", "run" (pct 0-100), "ok", "err" or "hide".</summary>
    public void Show(string id, string state, string title, string text, int pct = 0)
    {
        if (state == "hide") { Hide(id); return; }
        if (!_cards.TryGetValue(id, out var e))
        {
            e = new Entry { Card = new ToastCard("toast" + ++_seq) };
            _cards[id] = e;
            e.Card.SetShown(false);
            e.Card.Show(state, title, text, pct);
            Host().Controls.Add(e.Card, 0);
            _ = AppearAsync(e);
        }
        else e.Card.Show(state, title, text, pct);
        int turn = ++e.Turn;
        if (state is "ok" or "err") _ = ExpireAsync(id, e, turn, state == "err" ? 6000 : 3500);
    }

    public void Hide(string id)
    {
        if (!_cards.Remove(id, out var e)) return;
        e.Turn++;
        _ = LeaveAsync(e.Card);
    }

    private StackPanel Host()
    {
        if (_host != null) return _host;
        _host = new StackPanel("toasts") { Spacing = 8, X = (_form.DesignWidth - CardWidth) / 2.0, Y = 16, Width = CardWidth, Anchor = "top" };
        _host.SetStyle("zIndex", "400");
        _host.SetStyle("pointerEvents", "none");
        _form.Controls.Add(_host);
        return _host;
    }

    // the page has to draw the card once in its hidden state, or there is nothing to animate from
    private async Task AppearAsync(Entry e)
    {
        await Task.Delay(40);
        if (_cards.ContainsValue(e)) e.Card.SetShown(true);
    }

    private async Task ExpireAsync(string id, Entry e, int turn, int ms)
    {
        await Task.Delay(ms);
        if (e.Turn == turn) Hide(id);
    }

    private async Task LeaveAsync(ToastCard card)
    {
        card.SetShown(false);
        await Task.Delay(500);
        _host?.Controls.Remove(card);
    }
}
