"""Makes the Binary clock's two dot fonts (app-v2/src/main/res/font/v2w_binary_dot.ttf and _halo.ttf).

A home-screen widget can't redraw every second, but a TextClock can tick on its own and draw
digits in any bundled font. In these fonts each digit 0-9 is a column of lit dots: the bits
8, 4, 2 and 1 of the digit, bottom to top, at the design's row positions. A TextClock showing
"HH", "mm" or "ss" over the dark dots drawn in the widget's face then lights exactly the right
dots, live. One font draws the dots, the other their soft halo (drawn at 20 % opacity).

Units: 1 em = 1000 = one 46 px column of the design (340 px canvas), baseline at design y 243.
Run from the repo root:  py tools/v2/make_binary_font.py
"""
import math
from pathlib import Path

from fontTools.fontBuilder import FontBuilder
from fontTools.pens.ttGlyphPen import TTGlyphPen

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "app-v2" / "src" / "main" / "res" / "font"
EM = 1000
PX = EM / 46                       # font units per design px
ROWS = {1: 21, 2: 71, 4: 121, 8: 171}  # bit -> design px above the baseline (rows at y 222, 172, 122, 72)
NAMES = ["zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine"]


def circle(pen, cx, cy, r):
    """A clockwise circle from eight quadratic arcs."""
    k = r / math.cos(math.pi / 8)
    pen.moveTo((cx + r, cy))
    for i in range(8):
        a_mid = -(i + 0.5) * math.pi / 4
        a_end = -(i + 1) * math.pi / 4
        pen.qCurveTo((cx + k * math.cos(a_mid), cy + k * math.sin(a_mid)), (cx + r * math.cos(a_end), cy + r * math.sin(a_end)))
    pen.closePath()


def build(radius_px, family, path):
    glyphs, metrics = {}, {}
    for name in [".notdef", "space"] + NAMES:
        pen = TTGlyphPen(None)
        if name in NAMES:
            digit = NAMES.index(name)
            for bit, above in ROWS.items():
                if digit & bit:
                    circle(pen, EM / 2, above * PX, radius_px * PX)
        glyphs[name] = pen.glyph()
        metrics[name] = (EM, 0)
    fb = FontBuilder(EM, isTTF=True)
    fb.setupGlyphOrder(list(glyphs))
    cmap = {ord(str(d)): NAMES[d] for d in range(10)}
    cmap[ord(" ")] = "space"
    fb.setupCharacterMap(cmap)
    fb.setupGlyf(glyphs)
    # The left side bearing must equal each glyph's real left edge: renderers place outlines
    # by it, and a bearing of 0 shifted every dot 0.17 em to the left (checked on the phone).
    glyf = fb.font["glyf"]
    for name in metrics:
        g = glyf[name]
        metrics[name] = (EM, getattr(g, "xMin", 0) if g.numberOfContours else 0)
    fb.setupHorizontalMetrics(metrics)
    ascent = int((ROWS[8] + 22) * PX)
    fb.setupHorizontalHeader(ascent=ascent, descent=-60)
    fb.setupNameTable({"familyName": family, "styleName": "Regular"})
    fb.setupOS2(sTypoAscender=ascent, sTypoDescender=-60, usWinAscent=ascent, usWinDescent=60)
    fb.setupPost()
    fb.save(str(path))


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    build(15, "V2 Binary Dot", OUT / "v2w_binary_dot.ttf")
    build(21, "V2 Binary Halo", OUT / "v2w_binary_halo.ttf")
    print("binary fonts written")


if __name__ == "__main__":
    main()
