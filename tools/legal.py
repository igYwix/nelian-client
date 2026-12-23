"""Copies the Terms of Use and Privacy Policy from the website into Setup (Assets/legal/*.txt), word for word.
Run it after the site's texts change, before building Setup:  python tools/legal.py [site folder]
Lines: "# " document title, "## " section, "- " list item, "= " date line, everything else a paragraph."""
import os, re, sys
from html.parser import HTMLParser

SITE = sys.argv[1] if len(sys.argv) > 1 else r"E:\d-yedek\mrowsh-sucks-main"
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "Assets", "legal")
SKIP = {"nav", "footer"}

class Doc(HTMLParser):
    def __init__(self, lang):
        super().__init__(convert_charrefs=True)
        self.lang, self.on, self.skip, self.out, self.buf, self.kind = lang, False, 0, [], "", None
        self.href, self.cells, self.heads, self.anchor = None, [], [], False
        self.title = False

    def flush(self):
        t = re.sub(r"\s+", " ", self.buf).strip()
        self.buf = ""
        return t

    def handle_starttag(self, tag, attrs):
        a = dict(attrs)
        if tag == "article" and a.get("data-lang-block") == self.lang: self.on = True
        if not self.on: return
        if tag in SKIP or (tag == "p" and "legal-eyebrow" in (a.get("class") or "")): self.skip += 1; self.skiptag = tag
        if self.skip: return
        self.title = tag == "p" and "legal-summary-title" in (a.get("class") or "")
        if tag in ("h1", "h2", "p", "li", "dt", "th", "td"): self.buf = ""
        if tag == "a":
            self.anchor = "legal-anchor" in (a.get("class") or "")
            self.href = a.get("href")
        if tag == "tr": self.cells = []

    def handle_endtag(self, tag):
        if not self.on: return
        if tag == "article": self.on = False
        if self.skip:
            if tag == self.skiptag: self.skip -= 1
            return
        if tag == "a":
            if not self.anchor and self.href and self.href.startswith("http") and self.href not in self.buf: self.buf += f" ({self.href})"
            self.anchor, self.href = False, None
        elif tag == "h1": self.out.append("# " + self.flush())
        elif tag == "h2": self.out.append("## " + self.flush())
        elif tag == "dt": self.buf += ": "
        elif tag == "dd": self.out.append("= " + self.flush())
        elif tag == "li": self.out.append("- " + self.flush())
        elif tag == "p":
            t = self.flush()
            if t: self.out.append(("## " if self.title else "") + t)
        elif tag in ("td", "th"): self.cells.append((tag, self.flush()))
        elif tag == "tr":
            row = [c for _, c in self.cells]
            if all(k == "th" for k, _ in self.cells): self.heads = row
            else: self.out.append("- " + row[0] + ": " + "; ".join(f"{h}: {c}" for h, c in zip(self.heads[1:], row[1:])))

    def handle_data(self, d):
        if self.on and not self.skip and not self.anchor: self.buf += d

os.makedirs(OUT, exist_ok=True)
for folder, name in (("terms-of-use", "terms"), ("privacy-policy", "privacy")):
    html = open(os.path.join(SITE, folder, "index.html"), encoding="utf-8").read()
    for lang in ("en", "tr"):
        d = Doc(lang); d.feed(html)
        assert d.out and d.out[0].startswith("# ") and sum(l.startswith("## ") for l in d.out) >= 5, (name, lang)
        with open(os.path.join(OUT, f"{name}-{lang}.txt"), "w", encoding="utf-8", newline="\n") as f: f.write("\n".join(d.out) + "\n")
        print(name, lang, len(d.out), "lines")
