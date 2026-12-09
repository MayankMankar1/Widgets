"""Makes the black-background versions of the 50 motion widgets for V2.

The owner's rule (9 Dec): every widget sits on the same black (#000000). Reads
design/motion-widgets/widgets/NN-slug/static.svg and writes design/motion-widgets/black/NN-slug.svg:

- the full-size background rect (rx 72) becomes #000000;
- shapes drawn in the old background colour (cut-outs) become #000000 too;
- on widgets designed for a light background (luminance > 0.25), dark ink (luminance < 0.35)
  turns light, keeping its hue (near-greys become #EDEDEA); faint black shadows stay black.

Run from the repo root:  py tools/v2/make_black_svgs.py
"""
import colorsys
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SRC = ROOT / "design" / "motion-widgets" / "widgets"
OUT = ROOT / "design" / "motion-widgets" / "black"
BG_RECT = re.compile(r'(<rect x="0" y="0" width="\d+" height="340" rx="72" fill=")([^"]+)("\s*/>)')


def rgb(h):
    h = h.lstrip("#")
    h = "".join(c * 2 for c in h) if len(h) == 3 else h
    return tuple(int(h[i:i + 2], 16) / 255 for i in (0, 2, 4))


def hexs(c):
    return "#" + "".join(f"{round(max(0, min(1, v)) * 255):02X}" for v in c)


def lum(c):
    return 0.2126 * c[0] + 0.7152 * c[1] + 0.0722 * c[2]


def dist(a, b):
    return max(abs(x - y) for x, y in zip(a, b))


def convert(s: str) -> str:
    m = BG_RECT.search(s)
    if not m:
        raise ValueError("no background rect")
    fill = m.group(2)
    ref = re.match(r"url\(#([^)]+)\)", fill)
    if ref:
        block = re.search(r'id="%s".*?</(?:linear|radial)Gradient>' % re.escape(ref.group(1)), s, re.S).group(0)
        bgcols = [rgb(c) for c in re.findall(r'stop-color="(#[0-9A-Fa-f]{3,6})"', block)]
    else:
        bgcols = [rgb(fill)]
    light_bg = max(lum(c) for c in bgcols) > 0.25
    s = s[:m.start()] + m.group(1) + "#000000" + m.group(3) + s[m.end():]

    def tag(mt):
        t = mt.group(0)
        op = re.search(r'(?:fill-opacity|stroke-opacity|opacity)="([\d.]+)"', t)
        faint = op is not None and float(op.group(1)) < 0.35

        def remap(mo):
            attr, col = mo.group(1), mo.group(2)
            c = rgb(col)
            if any(dist(c, b) < 0.06 for b in bgcols):
                return f'{attr}="#000000"'
            if light_bg and lum(c) < 0.35:
                if faint and lum(c) < 0.05:
                    return f'{attr}="#000000"'
                h, l, sat = colorsys.rgb_to_hls(*c)
                new = "#EDEDEA" if sat < 0.18 else hexs(colorsys.hls_to_rgb(h, max(0.74, 1 - l), min(sat, 0.85)))
                return f'{attr}="{new}"'
            return mo.group(0)

        return re.sub(r'(fill|stroke|stop-color)="(#[0-9A-Fa-f]{6}|#[0-9A-Fa-f]{3})"', remap, t)

    keep = re.compile(r'<rect x="0" y="0" width="\d+" height="340" rx="72" fill="#000000"')
    return re.sub(r"<[^>]+>", lambda mt: mt.group(0) if keep.match(mt.group(0)) else tag(mt), s)


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    n = 0
    for svg in sorted(SRC.glob("*/static.svg")):
        (OUT / f"{svg.parent.name}.svg").write_text(convert(svg.read_text(encoding="utf-8")), encoding="utf-8")
        n += 1
    print(f"{n} black SVGs in {OUT.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
