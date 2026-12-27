namespace Nelian.Pages;

/// <summary>A card to pick one of several things (quick setup: language, Nelian version).</summary>
public partial class ChoiceCard
{
    private const string DotOff = "data:image/svg+xml;utf8,<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 16 16' fill='none'><circle cx='8' cy='8' r='7.25' stroke='rgba%28255,255,255,.22%29' stroke-width='1.5'/></svg>";
    private const string DotOn = "data:image/svg+xml;utf8,<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 16 16' fill='none'><circle cx='8' cy='8' r='7.25' stroke='%23fff' stroke-width='1.5'/><circle cx='8' cy='8' r='3' fill='%23fff'/></svg>";

    public string Value { get; private set; } = "";

    public event Action<string>? Picked;

    /// <param name="mark">The short text in the square: "EN", "1.8".</param>
    public void Show(string value, string mark, string name, string description)
    {
        Value = value;
        lblMark.Text = mark;
        lblName.Text = name;
        lblDesc.Text = description;
    }

    public void SetSelected(bool on)
    {
        btnCard.SetStyle("borderColor", on ? "rgba(255,255,255,.55)" : null);
        btnCard.SetStyle("background", on ? "rgba(255,255,255,.08)" : null);
        picDot.Image = on ? DotOn : DotOff;
    }

    private void OnCard() => Picked?.Invoke(Value);
}
