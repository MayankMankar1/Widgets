"""Renders design/motion-widgets/black/*.svg to app-v2's drawable-nodpi/mw_NN_slug.webp.

Uses headless Chrome (or Edge) so the widgets' Google Fonts render for real; one widget at a time
to stay light on memory. Small 340 px art -> 510 px, wide 760 px -> 1140 px (1.5x: sharp at the
sizes V2 shows them, about 0.7 MB for all 50). Needs Pillow and an internet connection (fonts).

Run from the repo root:  py tools/v2/render_widgets.py [NN ...]   (no numbers = all 50)
"""
import re
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
SRC = ROOT / "design" / "motion-widgets" / "black"
OUT = ROOT / "app-v2" / "src" / "main" / "res" / "drawable-nodpi"
SCALE = 1.5
FONTS = ("https://fonts.googleapis.com/css2?family=Bricolage+Grotesque:opsz,wght@12..96,300..800"
         "&family=Inter:wght@300..800&family=Unbounded:wght@300..900&family=DM+Mono:wght@300;400;500"
         "&family=Instrument+Serif:ital@0;1&display=block")
BROWSERS = [
    r"C:\Program Files\Google\Chrome\Application\chrome.exe",
    r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe",
    shutil.which("google-chrome") or "", shutil.which("chromium") or "",
]


def main():
    browser = next((b for b in BROWSERS if b and Path(b).exists()), None)
    if not browser:
        sys.exit("No Chrome or Edge found.")
    only = set(sys.argv[1:])
    OUT.mkdir(parents=True, exist_ok=True)
    work = Path(tempfile.mkdtemp(prefix="mw-render-"))
    done, failed = 0, []
    for svg in sorted(SRC.glob("*.svg")):
        num, slug = svg.stem[:2], svg.stem[3:].replace("-", "_")
        if only and num not in only:
            continue
        s = svg.read_text(encoding="utf-8")
        m = re.match(r'<svg xmlns="http://www.w3.org/2000/svg" width="(\d+)" height="(\d+)"', s)
        w, h = round(int(m.group(1)) * SCALE), round(int(m.group(2)) * SCALE)
        s = s.replace(m.group(0), f'<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}"', 1)
        html = work / f"{svg.stem}.html"
        html.write_text(
            f'<!doctype html><html><head><meta charset="utf-8"><link rel="stylesheet" href="{FONTS}">'
            f"<style>html,body{{margin:0;background:transparent;overflow:hidden}}svg{{display:block}}</style>"
            f"</head><body>{s}</body></html>", encoding="utf-8")
        png = work / f"{svg.stem}.png"
        subprocess.run([browser, "--headless=new", "--disable-gpu", "--hide-scrollbars", "--no-first-run",
                        "--disable-extensions", "--default-background-color=00000000", f"--window-size={w},{h}",
                        "--virtual-time-budget=8000", f"--user-data-dir={work / 'profile'}", f"--screenshot={png}",
                        html.as_uri()], capture_output=True, timeout=120)
        if not png.exists():
            failed.append(svg.stem)
            continue
        with Image.open(png) as im:
            im.convert("RGBA").save(OUT / f"mw_{num}_{slug}.webp", "WEBP", quality=90, method=6)
        done += 1
    shutil.rmtree(work, ignore_errors=True)
    print(f"rendered {done}; failed: {failed or 'none'}")


if __name__ == "__main__":
    main()
