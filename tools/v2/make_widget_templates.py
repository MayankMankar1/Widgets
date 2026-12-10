"""Makes the home-screen widget templates V2 draws at runtime (app-v2/src/main/assets/widgets/).

Each template is the widget's black SVG (design/motion-widgets/black/, from make_black_svgs.py)
with three kinds of edit, listed per widget below:

- parts that become live system views (TextClock, AnalogClock hands, Chronometer) are removed,
  because the launcher draws those itself and keeps them ticking;
- parts the app changes (battery level, water level, texts, torch beam) get an `id`, which
  `SvgOverrides` in the app targets;
- the design's own rounded 340 px clip is dropped: the app clips to the real widget's shape,
  so content can fill a widget that is a little wider or taller than the design.

Run from the repo root after adding a widget:  py tools/v2/make_widget_templates.py
"""
import re
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SRC = ROOT / "design" / "motion-widgets" / "black"
OUT = ROOT / "app-v2" / "src" / "main" / "assets" / "widgets"
NS = "http://www.w3.org/2000/svg"
ET.register_namespace("", NS)


def q(tag):
    return f"{{{NS}}}{tag}"


def parents(root):
    return {child: parent for parent in root.iter() for child in parent}


def one(items, what):
    items = list(items)
    if len(items) != 1:
        raise SystemExit(f"expected one {what}, found {len(items)}")
    return items[0]


def text_el(root, content):
    return one((t for t in root.iter(q("text")) if "".join(t.itertext()).strip() == content), f"text '{content}'")


def remove(root, el):
    parents(root)[el].remove(el)


def drop_outer_clips(root):
    """Removes clip-paths that only cut to the design's 340 px frame (with or without corners)."""
    frames = set()
    for cp in root.iter(q("clipPath")):
        kids = list(cp)
        if len(kids) == 1 and kids[0].tag == q("rect") and kids[0].get("x") == "0" and kids[0].get("y") == "0" \
                and kids[0].get("width") == root.get("width") and kids[0].get("height") == root.get("height"):
            frames.add(cp.get("id"))
    for g in root.iter(q("g")):
        ref = re.fullmatch(r"url\(#(.+)\)", g.get("clip-path", ""))
        if ref and ref.group(1) in frames:
            del g.attrib["clip-path"]


# --- per-widget edits -------------------------------------------------------------------------

def odometer(root):
    # Digits become TextClocks (two per pair of tiles); the tile dividers sit above them as views.
    for t in [t for t in root.iter(q("text")) if t.get("font-size") == "108"]:
        remove(root, t)
    for g in [g for g in root.iter(q("g")) if g.get("opacity") == "0.2" and len(g) == 1 and g[0].get("height") == "2"]:
        remove(root, g)
    # The colon dots blink between 1 and .25 in the animation; still, they read best fully on.
    for g in root.iter(q("g")):
        if g.get("opacity") == "0.3" and len(g) == 1 and g[0].get("width") == "12":
            g.set("opacity", "1")
    remove(root, text_el(root, "Saturday 14 November"))       # live TextClock
    text_el(root, "Next up, design review at 5:30 PM").set("id", "next")


def orbit(root):
    # The three orbiting dots become AnalogClock hands; the time and AM/PM become TextClocks.
    p = parents(root)
    for c in [c for c in root.iter(q("circle")) if c.get("r") in ("12", "9", "5.5")]:
        p[p[c]].remove(p[c])
    remove(root, text_el(root, "4:22"))
    remove(root, text_el(root, "PM"))


def battery(root):
    clip = one((g for g in root.iter(q("g")) if g.get("clip-path") == "url(#w42i0)"), "battery clip group")
    level = ET.Element(q("g"), {"id": "level"})
    for child in list(clip):
        clip.remove(child)
        level.append(child)
    clip.append(level)
    waves = level[0]                     # the wave pair, frozen mid-animation with a lift of -7.6
    waves.attrib.pop("transform", None)
    for i, path in enumerate(waves.iter(q("path"))):
        path.set("id", f"wave{i + 1}")
    bolt = one((pth for pth in root.iter(q("path")) if pth.get("d", "").startswith("M126 176")), "bolt")
    bolt.set("id", "bolt")
    bolt.set("opacity", "1")
    text_el(root, "64%").set("id", "pct")
    text_el(root, "Charging").set("id", "state")
    text_el(root, "Full by 5:10 PM").set("id", "detail")


def hourglass(root):
    for clip_id, name in (("w13i0", "sandTop"), ("w13i1", "sandBottom")):
        g = one((g for g in root.iter(q("g")) if g.get("clip-path") == f"url(#{clip_id})"), name)
        rect = g[0]
        rect.attrib.pop("transform", None)  # full chamber; the app scales it to the time left
        rect.set("id", name)
    stream = one((pth for pth in root.iter(q("path")) if pth.get("stroke-dasharray")), "sand stream")
    stream.set("id", "stream")
    title = text_el(root, "12 min left")
    title.set("id", "title")
    text_el(root, "Deep work, round 2 of 4").set("id", "sub")


def hydration(root):
    water = one((g for g in root.iter(q("g")) if g.get("transform") is None and g.get("clip-path") is None
                 and any(c.tag == q("path") for c in g)), "water group")
    water.set("id", "water")
    holder = parents(root)[water]
    for bubble in [c for c in holder if c.tag == q("circle")]:   # rise and fall with the water level
        holder.remove(bubble)
        water.append(bubble)
    for i, path in enumerate(c for c in water if c.tag == q("path")):
        path.set("id", f"wave{i + 1}")          # slid sideways frame by frame in the water loop
    one((r for r in root.iter(q("rect")) if r.get("y") == "262" and r.get("rx") == "24"), "button").set("id", "buttonBg")
    text_el(root, "1.4 L").set("id", "amount")
    text_el(root, "of 2.5 L today").set("id", "goal")
    text_el(root, "Add 250 ml").set("id", "button")


def torch(root):
    beam = one((g for g in root.iter(q("g")) if any(c.get("fill", "").startswith("url(") for c in g)), "beam group")
    beam.set("id", "beam")
    for i, c in enumerate(c for c in beam if c.tag == q("circle")):
        c.set("id", f"spark{i}")                # twinkle frame by frame in the beam loop
    one((e for e in root.iter(q("ellipse")) if e.get("fill") == "#FFFBE0"), "lens").set("id", "lens")
    one((c for c in root.iter(q("circle")) if c.get("cx") == "170" and c.get("cy") == "262"), "lamp").set("id", "lamp")
    text_el(root, "On, 100%").set("id", "state")


EDITS = {
    "11-odometer-clock": odometer,
    "12-orbit-clock": orbit,
    "13-hourglass": hourglass,
    "23-hydration": hydration,
    "42-battery": battery,
    "47-torch": torch,
}


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    for name, edit in EDITS.items():
        root = ET.parse(SRC / f"{name}.svg").getroot()
        drop_outer_clips(root)
        edit(root)
        (OUT / f"{name}.svg").write_text(ET.tostring(root, encoding="unicode"), encoding="utf-8")
    print(f"{len(EDITS)} templates in {OUT.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
