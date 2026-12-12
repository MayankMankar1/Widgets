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


# --- batch 2 (2026-12-10) ------------------------------------------------------------------------

def all_of(root, tag, pred=lambda e: True):
    return [e for e in root.iter(q(tag)) if pred(e)]


def text_starting(root, prefix):
    return one((t for t in root.iter(q("text")) if "".join(t.itertext()).strip().startswith(prefix)), f"text '{prefix}…'")


def tag_texts(root, mapping):
    for content, ident in mapping.items():
        text_el(root, content).set("id", ident)


def wrap(root, elements, ident):
    """Moves sibling elements into a new <g id=ident> where the first one was."""
    holder = parents(root)[elements[0]]
    index = list(holder).index(elements[0])
    group = ET.Element(q("g"), {"id": ident})
    for e in elements:
        holder.remove(e)
        group.append(e)
    holder.insert(index, group)
    return group


def pendulum(root):
    rod = one(all_of(root, "path", lambda e: e.get("d", "").startswith("M170 146 V270")), "rod")
    parents(root)[rod].set("id", "pendulum")
    remove(root, text_el(root, "4:22"))
    remove(root, text_el(root, "PM"))


def breathe(root):
    petals = one(all_of(root, "g", lambda e: e.get("transform", "").startswith("matrix(0.5 0 0 0.5")), "petals")
    petals.set("id", "petals")
    del petals.attrib["transform"]
    one(all_of(root, "circle", lambda e: e.get("r") == "16"), "core").set("id", "core")
    tag_texts(root, {"Hold": "phase", "Box breathing, 4 min": "title"})


def binary(root):
    for c in all_of(root, "circle", lambda e: e.get("fill") == "#FFB21A"):
        remove(root, c)                  # lit dots become two TextClocks in the dot fonts
    remove(root, text_el(root, "16:22"))


def kinetic(root):
    for t in all_of(root, "text", lambda e: e.get("font-size") == "136"):
        remove(root, t)
    remove(root, text_el(root, "Saturday"))


def countdown(root):
    one(all_of(root, "path", lambda e: e.get("stroke") == "#FF5C8A"), "ring arc").set("id", "ring")
    tag_texts(root, {"47": "days", "days to 2027": "daysLabel"})
    for t in all_of(root, "text", lambda e: e.get("font-size") == "18"):
        remove(root, t)                  # h / m / s become one Chronometer


def sunrise(root):
    tag_texts(root, {"6:30": "time", "Wake-up light starts at 6:00 AM": "light", "Tomorrow, Sunday": "day"})
    one(all_of(root, "rect", lambda e: e.get("x") == "634"), "toggle track").set("id", "track")
    one(all_of(root, "rect", lambda e: e.get("x") == "671"), "toggle knob").set("id", "knob")


def bounce(root):
    # The pill and its time move in a loop drawn by the app; the face is just the black ground.
    p = parents(root)
    pills = [g for g in all_of(root, "g", lambda e: e.get("transform", "").startswith("translate(68 29)"))
             if not p[g].get("transform", "").startswith("translate(68 29)")]
    assert len(pills) == 3, len(pills)
    for g in pills:
        remove(root, g)
    for t in all_of(root, "text"):
        remove(root, t)


def streak(root):
    flame = all_of(root, "path", lambda e: e.get("fill") in ("#FF5A1F", "#FF9A1F", "#FFDD55"))
    embers = all_of(root, "circle", lambda e: e.get("fill") == "#FFC24A")
    wrap(root, flame + embers, "flame")
    tag_texts(root, {"42": "count", "day streak": "label", "Best 61": "best"})


def mood(root):
    blob = one(all_of(root, "g", lambda e: e.get("transform", "").startswith("translate(170 134)")), "blob")
    blob.set("id", "blob")
    del blob.attrib["transform"]
    one(all_of(root, "path", lambda e: e.get("d", "").startswith("M152 150 Q")), "smile").set("id", "smile")
    tag_texts(root, {"Feeling calm": "mood", "Checked in 3 days running": "streak"})


def plant(root):
    rays = one(all_of(root, "g", lambda e: e.get("transform", "").startswith("matrix(0.4 -0.9")), "rays")
    rays.set("id", "rays")
    del rays.attrib["transform"]
    tag_texts(root, {"Fern": "name", "Water in 2 days": "status"})


def caffeine(root):
    for i, x in enumerate(("138", "170", "202")):
        steam = one(all_of(root, "path", lambda e: e.get("d", "").startswith(f"M{x} 176 c")), f"steam {x}")
        steam.set("id", f"steam{i}")
        steam.attrib.pop("transform", None)
        steam.attrib.pop("opacity", None)
    tag_texts(root, {"2 cups": "cups", "Last at 2:10 PM, cut-off 4 PM": "last"})


def pill(root):
    one(all_of(root, "g", lambda e: e.get("transform", "").startswith("translate(170 108)")), "capsule").set("id", "capsule")
    tag_texts(root, {"Vitamin D": "name", "Due at 9:00 AM": "due", "Mark as taken": "button"})
    one(all_of(root, "rect", lambda e: e.get("x") == "30" and e.get("y") == "270"), "button").set("id", "buttonBg")


def steps(root):
    feet = all_of(root, "g", lambda e: e.get("transform", "").startswith("matrix(") and len(e) == 1 and e[0].tag == q("g"))
    for i, f in enumerate(feet):
        f.set("id", f"foot{i}")
    print(f"  steps: {len(feet)} footprints")
    tag_texts(root, {"6,482": "steps", "steps, 81% of today": "label"})


def turntable(root):
    record = one(all_of(root, "g", lambda e: e.get("transform", "").startswith("matrix(0.7 0.7 -0.7 0.7")), "record")
    del record.attrib["transform"]
    label = [e for e in record if not (e.tag == q("circle") and float(e.get("r", "0")) >= 48)]
    group = wrap(root, label, "label")
    record.remove(group)
    record.append(group)                 # on top of the grooves
    tag_texts(root, {"Paper Lanterns": "title", "Low Tide Radio": "sub"})
    bars = one(all_of(root, "g", lambda e: len(e) == 2 and all(c.tag == q("rect") and c.get("width") == "5" for c in e)), "pause bars")
    bars.set("id", "pauseIcon")
    holder = parents(root)[bars]
    holder.append(ET.Element(q("path"), {"id": "playIcon", "d": "M21 15 L38 26 L21 37 Z", "fill": "#000000"}))


def cassette(root):
    reels = all_of(root, "g", lambda e: e.get("transform", "").startswith("matrix(0.6 -0.8 0.8 0.6"))
    assert len(reels) == 2, len(reels)
    for g, ident in zip(reels, ("reelL", "reelR")):
        g.set("id", ident)
        del g.attrib["transform"]       # six spokes: any start angle looks the same
    tag_texts(root, {"Summer mix '26": "title", "Summer mix": "label", "Side A, 12:48 left": "sub"})


def equalizer(root):
    bars = all_of(root, "rect", lambda e: e.get("y") == "60" and e.get("width") == "6")
    refl = all_of(root, "rect", lambda e: e.get("y") == "216" and e.get("width") == "6")
    for i, (b, r) in enumerate(zip(bars, refl)):
        b.set("id", f"bar{i}")
        r.set("id", f"refl{i}")
        b.attrib.pop("transform", None)
        r.attrib.pop("transform", None)
    print(f"  equalizer: {len(bars)} bars")
    tag_texts(root, {"Glass Highway": "title", "Nightdrive FM": "sub"})
    for t in ("1:12", "3:05"):
        remove(root, text_el(root, t))
    for e in [e for e in root.iter() if e.tag in (q("rect"), q("circle")) and 280 <= float(e.get("y", e.get("cy", "0"))) <= 320]:
        remove(root, e)                  # the progress bar: no song position without a media permission


def lava(root):
    blobs = all_of(root, "ellipse", lambda e: e.get("fill") == "#FF7A3D")
    moving = [b for b in blobs if b.get("transform")]
    pools = [b for b in blobs if not b.get("transform")]
    for i, b in enumerate(moving):
        b.set("id", f"move{i}")
    for i, b in enumerate(pools):
        b.set("id", f"pool{i}")
    clip = parents(root)[blobs[0]]
    clip.set("id", "lava")
    one((c for c in clip if c.tag == q("rect") and c.get("fill") == "#40208A"), "glass").set("id", "glass")
    print(f"  lava: {len(moving)} moving blobs, {len(pools)} pools; lava children: {[c.tag.split('}')[1] + ':' + c.get('fill', '') for c in clip][:4]}")
    text_el(root, "On for 2 h more").set("id", "sub")


def pet(root):
    body = one(all_of(root, "path", lambda e: e.get("d", "").startswith("M122 122h12")), "pet body")
    parents(root)[body].set("id", "pet")
    for i, x in enumerate(("228", "262", "296")):
        one(all_of(root, "path", lambda e: e.get("d", "").startswith(f"M{x} 30h6")), f"heart {x}").set("id", f"heart{i}")
    one(all_of(root, "path", lambda e: e.get("d", "").startswith("M258 110h6")), "love").set("id", "love")
    tag_texts(root, {"Mochi": "name", "Happy, fed 2 h ago": "status", "Lv 7": "level"})


def card(root):
    back = one(all_of(root, "g", lambda e: e.get("transform", "").startswith("translate(170 156)")), "card")
    back.set("id", "cardBack")
    front = ET.Element(q("g"), {"id": "cardFront"})
    front.append(ET.Element(q("rect"), {"x": "78", "y": "26", "width": "184", "height": "260", "rx": "22", "fill": "#F7F1E3"}))
    front.append(ET.Element(q("rect"), {"x": "88", "y": "36", "width": "164", "height": "240", "rx": "14", "fill": "none", "stroke": "#1A1A1A", "stroke-width": "2"}))
    for ident, y, size, family, fill in (("cardSymbol", "128", "60", "Instrument Serif", "#1A1A1A"), ("cardTitle", "190", "32", "Instrument Serif", "#1A1A1A"),
                                          ("cardLine0", "226", "13", "Inter", "#4A4A4A"), ("cardLine1", "244", "13", "Inter", "#4A4A4A")):
        t = ET.Element(q("text"), {"id": ident, "x": "170", "y": y, "font-family": family, "font-size": size, "font-weight": "400" if family != "Inter" else "500", "fill": fill, "text-anchor": "middle"})
        t.text = "-"
        front.append(t)
    holder = parents(root)[back]
    holder.insert(list(holder).index(back) + 1, front)
    text_el(root, "Tap the card to draw").set("id", "hint")


def snake(root):
    segs = all_of(root, "g", lambda e: e.get("transform", "").startswith("translate(") and len(e) == 1 and e[0].get("width") == "17")
    for i, g in enumerate(segs):
        g.set("id", f"seg{i}")
        del g.attrib["transform"]        # the app places each segment on the grid, frame by frame
    print(f"  snake: {len(segs)} segments")
    one(all_of(root, "circle", lambda e: e.get("fill") == "#FF4F5E"), "apple").set("id", "apple")
    one(all_of(root, "path", lambda e: e.get("d", "").startswith("M250 179")), "stalk").set("id", "stalk")
    text_el(root, "Best 128").set("id", "best")


def word(root):
    # The typing reveal clips the word to its first letters; the app draws it whole.
    for g in all_of(root, "g", lambda e: e.get("clip-path") in ("url(#w48c0)", "url(#w48c1)")):
        del g.attrib["clip-path"]
    one(all_of(root, "rect", lambda e: e.get("width") == "3" and e.get("y") == "78"), "cursor").set("id", "cursor")
    tag_texts(root, {"saudade": "word", "sow-DAH-juh, noun": "pron", "From Portuguese": "origin"})
    definition = one(all_of(root, "text", lambda e: len(e) > 0 and e[0].tag == q("tspan")), "definition")
    holder = parents(root)[definition]
    index = list(holder).index(definition)
    for i, span in enumerate(list(definition)):
        line = ET.Element(q("text"), {k: v for k, v in definition.attrib.items()})
        line.set("x", span.get("x"))
        line.set("y", span.get("y"))
        line.set("id", f"def{i}")
        line.text = (span.text or "").strip()
        holder.insert(index + i + 1, line)
    holder.remove(definition)


def koi(root):
    fish = all_of(root, "g", lambda e: e.get("transform", "").startswith(("matrix(-0.8 0.6", "matrix(-0.2 1")))
    assert len(fish) == 2, len(fish)
    for i, g in enumerate(fish):
        g.set("id", f"fish{i}")
    text_el(root, "Two koi, fed at sunset").set("id", "status")


def compass(root):
    rose = one(all_of(root, "g", lambda e: e.get("transform", "").startswith("matrix(0.6 0.8 -0.8 0.6")), "rose")
    rose.set("id", "rose")
    del rose.attrib["transform"]
    text_starting(root, "312").set("id", "heading")
    text_el(root, "north-west").set("id", "direction")


def nightsky(root):
    one(all_of(root, "circle", lambda e: e.get("fill") == "#F5EBC8"), "moon").set("id", "moon")
    shadow = one(all_of(root, "circle", lambda e: e.get("fill") == "#111840"), "moon shadow")
    shadow.attrib.update({"id": "shadow", "cx": "276", "cy": "62", "r": "24.6"})
    for i, c in enumerate(all_of(root, "circle", lambda e: e.get("fill") == "#FFFFFF" and float(e.get("r", "9")) <= 1.0)):
        c.set("id", f"star{i}")
    tag_texts(root, {"Orion rises 9:14 PM": "title", "Clear sky, first quarter Tuesday": "sub"})


def aurora(root):
    curtains = all_of(root, "rect", lambda e: e.get("fill", "").startswith("url("))
    for i, r in enumerate(curtains):
        r.set("id", f"curtain{i}")
    parents(root)[curtains[0]].set("id", "curtains")
    text_el(root, "Aurora likely tonight").set("id", "title")
    remove(root, text_el(root, "Kp 6. Look north after 11 PM."))   # a live day-and-time TextClock instead


EDITS.update({
    "06-aurora": aurora, "09-night-sky": nightsky, "14-pendulum": pendulum, "16-breathe": breathe,
    "17-binary-clock": binary, "18-kinetic-clock": kinetic, "19-countdown": countdown, "20-sunrise-alarm": sunrise,
    "22-steps": steps, "25-streak-flame": streak, "26-mood": mood, "27-plant-care": plant, "28-caffeine": caffeine,
    "29-pill-reminder": pill, "31-equalizer": equalizer, "32-turntable": turntable, "33-cassette": cassette,
    "35-lava-lamp": lava, "36-pixel-pet": pet, "37-daily-card": card, "38-bounce-clock": bounce, "39-snake": snake,
    "44-compass": compass, "48-word-of-the-day": word, "49-koi-pond": koi,
})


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
