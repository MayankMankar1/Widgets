"""Captures the three missing screens (dark detail, light add sheet, light wallpaper preview) and
four motion flows as individual frames, then restores the app's theme to System."""
import io
import json
import re
import sys
import time
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).parent))
import phone as p  # noqa: E402

# On E: (the repo's ignored build/ folder): C: is nearly full.
HERE = p.CAPTURE
SCREENS = HERE / "screens"; SCREENS.mkdir(parents=True, exist_ok=True)
FLOWS = HERE / "flows"; FLOWS.mkdir(parents=True, exist_ok=True)
import subprocess  # noqa: E402


def ensure_app():
    """Closes the notification shade and checks our app's window has focus, so no screenshot
    can include the owner's notifications or another app."""
    p.sh("cmd statusbar collapse"); time.sleep(0.4)
    focus = p.sh("dumpsys window | grep -m1 mCurrentFocus")
    if "hundredwidgets" not in focus:
        raise SystemExit("not capturing: focus is " + focus.strip())


def full(name):
    ensure_app()
    png = p.raw(["exec-out", "screencap", "-p"])
    Image.open(io.BytesIO(png)).convert("RGB").save(SCREENS / f"{name}.png")
    print("screen", name)


def tap(label, wait=1.3, exact=True):
    p.tap_label(label, exact=exact)
    time.sleep(wait)


def all_chip():
    p.sh("input swipe 540 900 540 2000 150"); time.sleep(0.4)   # grid back to the top
    p.sh("input swipe 540 900 540 2000 150"); time.sleep(0.6)
    p.sh("input swipe 200 446 1000 446 200"); time.sleep(0.5)
    tap("All", 1.2)
    p.sh("input swipe 540 900 540 2000 150"); time.sleep(0.8)


def open_card(title):
    n = p.find(title, exact=True)
    if not n:
        raise SystemExit(f"card not found: {title}")
    p.tap(n["c"][0], n["c"][1] - 250)
    time.sleep(1.5)


def burst(name, action, frames=9, width=540):
    """Runs `action` on the phone and keeps raw screenshots taken back to back (~150 ms apart)."""
    ensure_app()
    script = ("rm -f /sdcard/b_*.raw; t0=$(date +%s%N); (" + action + ") & "
              f"for i in $(seq 1 {frames}); do screencap /sdcard/b_$i.raw; "
              "echo F $i $(( ($(date +%s%N) - t0) / 1000000 )); done; wait")
    log = p.sh(script, timeout=180)
    stamps = {int(a): int(b) for a, b in re.findall(r"F (\d+) (\d+)", log)}
    out = []
    tmp = HERE / "frame.raw"
    for i in range(1, frames + 1):
        # Copy to disk rather than through memory (the PC is short of memory).
        subprocess.run([p.ADB, "-s", p.SERIAL, "pull", f"/sdcard/b_{i}.raw", str(tmp)], capture_output=True, timeout=120)
        data = tmp.read_bytes()
        w, h = int.from_bytes(data[0:4], "little"), int.from_bytes(data[4:8], "little")
        im = Image.frombytes("RGBA", (w, h), data[16:16 + w * h * 4]).convert("RGB")
        del data
        im = im.resize((width, int(h * width / w)))
        f = f"{name}_{i:02d}.png"
        im.save(FLOWS / f)
        out.append({"file": f, "ms": stamps.get(i, -1)})
    p.sh("rm -f /sdcard/b_*.raw")
    print("flow", name, [o["ms"] for o in out])
    return out


def main():
    p.sh("cmd statusbar collapse")
    p.sh(f"am start -W -n {p.PKG}/com.hundredwidgets.app.MainActivity"); time.sleep(1.2)
    ensure_app()
    flows = {}

    # --- Dark (System) screen + flows ---
    tap("Widgets", 1.5)
    all_chip()   # the tab comes back showing All, from the top
    tap("Home", 1.3)
    p.sh("input swipe 540 900 540 2000 200"); time.sleep(1.0)   # Home scrolled to the top
    flows["tab_switch"] = burst("tab_switch", "input tap " + " ".join(map(str, p.find("Widgets", exact=True)["c"])), frames=8)
    time.sleep(0.8)
    all_chip()
    n = p.find("Analog clock", exact=True)
    flows["open_design"] = burst("open_design", f"input tap {n['c'][0]} {n['c'][1] - 250}", frames=8)
    time.sleep(0.8)
    full("dark_design_detail")
    # back swipe: held at two depths, then released
    held = []
    p.sh("input motionevent DOWN 3 1200; input motionevent MOVE 60 1200; input motionevent MOVE 160 1200; input motionevent MOVE 300 1200")
    for depth in (300, 520):
        p.sh(f"input motionevent MOVE {depth} 1200"); time.sleep(0.3)
        png = p.raw(["exec-out", "screencap", "-p"])
        im = Image.open(io.BytesIO(png)).convert("RGB"); im = im.resize((540, int(im.height * 540 / im.width)))
        f = f"back_swipe_held_{depth}.png"; im.save(FLOWS / f); held.append({"file": f, "ms": -1, "label": f"held at {depth} px"})
    rest = burst("back_swipe", "input motionevent MOVE 560 1200; input motionevent UP 560 1200", frames=6)
    flows["back_swipe"] = held + rest
    time.sleep(0.8)
    tap("Wallpapers", 1.5)
    t = p.find("Clay 1", exact=True)
    flows["wallpaper_preview"] = burst("wallpaper_preview", f"input tap {t['c'][0]} {t['c'][1]}", frames=9)
    time.sleep(0.6)
    p.sh("input keyevent KEYCODE_BACK"); time.sleep(1.2)

    # --- Light screens ---
    tap("Settings", 1.3)
    tap("Light", 1.2)
    tap("Widgets", 1.5)
    all_chip()
    open_card("Analog clock")
    tap("Add to home screen", 1.4)
    full("light_add_to_home_screen")
    p.sh("input keyevent KEYCODE_BACK"); time.sleep(1.0)
    p.sh("input keyevent KEYCODE_BACK"); time.sleep(1.2)
    tap("Wallpapers", 1.5)
    p.sh("input swipe 540 1700 540 1300 300"); time.sleep(1.0)
    t = p.find("Floating castle", exact=True)
    p.tap(*t["c"]); time.sleep(2.0)
    full("light_wallpaper_preview")
    p.sh("input keyevent KEYCODE_BACK"); time.sleep(1.2)

    # --- Restore the app theme ---
    tap("Settings", 1.3)
    tap("System", 1.2)
    p.shot("restored_settings", width=300)
    (FLOWS / "index.json").write_text(json.dumps(flows, indent=1), encoding="utf-8")
    print("done")


if __name__ == "__main__":
    main()
