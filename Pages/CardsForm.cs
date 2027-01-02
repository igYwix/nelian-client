using Nelian.Forms;

namespace Nelian.Pages;

/// <summary>
/// The launcher's only place for progress, results and errors: the cards at the top centre, above every page. One card
/// per id, the newest on top. Only the UI: use it through Platform/Cards.cs, on the UI thread.
/// </summary>
public partial class CardsForm
{
    private const int MaxCards = 5;
    private readonly Dictionary<string, Entry> _cards = new();
    private int _seq;

    private sealed class Entry { public ToastCard Card = null!; public int Turn, Order; public bool Stays; }

    /// <summary>state: see <see cref="ToastCard"/>. "ok", "err" and "note" go by themselves, "info" and "run" stay until
    /// <see cref="Done"/> or the next state of the same id.</summary>
    public void Show(string id, string state, string title, string text, int pct)
    {
        if (!_cards.TryGetValue(id, out var e))
        {
            e = new Entry { Card = new ToastCard("card" + ++_seq), Order = _seq };
            _cards[id] = e;
            e.Card.SetShown(false);
            e.Card.Show(state, title, text, pct);
            stack.Controls.Add(e.Card, 0);
            _ = AppearAsync(e);
        }
        else e.Card.Show(state, title, text, pct);

        e.Stays = state is "info" or "run";
        int turn = ++e.Turn;
        // a long message needs longer to read
        if (!e.Stays) _ = ExpireAsync(id, e, turn, (state == "err" ? 6000 : 3500) + Math.Min(6000, Math.Max(0, text.Length - 60) * 40));

        // running work is never pushed out, only old messages
        while (_cards.Count > MaxCards && _cards.Where(c => !c.Value.Stays && c.Key != id).OrderBy(c => c.Value.Order).FirstOrDefault() is { Key: { } old })
            Close(old);
    }

    /// <summary>The job is over: its progress goes, a result or error it already turned into stays its time.</summary>
    public void Done(string id)
    {
        if (_cards.TryGetValue(id, out var e) && e.Stays) Close(id);
    }

    private void Close(string id)
    {
        if (!_cards.Remove(id, out var e)) return;
        e.Turn++;
        _ = LeaveAsync(e.Card);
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
        if (e.Turn == turn) Close(id);
    }

    private async Task LeaveAsync(ToastCard card)
    {
        card.SetShown(false);
        await Task.Delay(500);
        stack.Controls.Remove(card);
    }
}
