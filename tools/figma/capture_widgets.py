"""Opens every design in the Widgets tab (theme by theme), screenshots its detail page and crops
the widget on its wallpaper. Writes widgets/<n>_<theme>_<title>.png and widgets/index.json."""
import io
import json
import re
import sys
import time
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).parent))
import phone as p  # noqa: E402

OUT = p.CAPTURE / "widgets"
OUT.mkdir(parents=True, exist_ok=True)
THEMES = ["Horizon", "Noir", "Paper", "Signal", "Bauhaus", "Comic"]
CROP = (42, 263, 1042, 1156)  # the wallpaper card on the detail page (16 dp margins, 340 dp tall)
SUB = re.compile(r"^(%s) · (\d×\d)$" % "|".join(THEMES))


def safe_nodes():
    for _ in range(4):
        try:
            found = p.nodes()
            if found:
                return found
        except Exception:
            pass
        time.sleep(0.5)
    return []


def cards(theme):
    """(title, size, centre) for every card of `theme` fully on screen above the tab bar."""
    ns = safe_nodes()
    out = []
    for i, n in enumerate(ns):
        m = SUB.match(n["text"] or "")
        if m and m.group(1) == theme and i > 0:
            t = ns[i - 1]
            if t["text"] and 380 < t["c"][1] < 2120:
                out.append((t["text"], m.group(2), t["c"]))
    return out


def tap_chip(theme):
    for _ in range(3):
        chip = p.find(theme, exact=True, tries=2)
        if chip and chip["c"][0] < 1050:
            p.tap(*chip["c"])
            return True
        p.sh("input swipe 900 446 250 446 250")
        time.sleep(0.6)
    return False


def main():
    p.sh(f"am start -W -n {p.PKG}/com.hundredwidgets.app.MainActivity")
    time.sleep(1.2)
    p.tap_label("Widgets", exact=True)
    time.sleep(1.5)
    index = []
    n = 0
    for theme in THEMES:
        # back to the start of the chips row, then pick the theme
        p.sh("input swipe 200 446 1000 446 200")
        time.sleep(0.5)
        if not tap_chip(theme):
            print("chip not found:", theme)
            continue
        time.sleep(1.2)
        done, stale = set(), 0
        while stale < 2:
            new = [c for c in cards(theme) if c[0] not in done]
            if not new:
                stale += 1
                p.sh("input swipe 540 1800 540 1000 400")
                time.sleep(1.0)
                continue
            stale = 0
            for title, size, (x, y) in new:
                p.tap(x, y)
                time.sleep(1.4)
                if not p.find("Add to home screen", exact=True, tries=3):
                    print("did not open:", theme, title)
                    p.sh("input keyevent KEYCODE_BACK")
                    time.sleep(1.0)
                    continue
                png = p.raw(["exec-out", "screencap", "-p"])
                img = Image.open(io.BytesIO(png)).convert("RGB")
                n += 1
                slug = re.sub(r"[^a-z0-9]+", "_", title.lower()).strip("_")
                name = f"{n:02d}_{theme.lower()}_{slug}.png"
                img.crop(CROP).save(OUT / name)
                index.append({"file": name, "theme": theme, "title": title, "size": size})
                print(f"{n:02d} {theme} / {title} ({size})")
                done.add(title)
                p.sh("input keyevent KEYCODE_BACK")
                time.sleep(1.2)
            p.sh("input swipe 540 1800 540 1000 400")
            time.sleep(1.0)
    (OUT / "index.json").write_text(json.dumps(index, indent=1), encoding="utf-8")
    print("captured", len(index))


if __name__ == "__main__":
    main()
