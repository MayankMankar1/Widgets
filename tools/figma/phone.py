"""Small adb helper for testing 100Widgets on the phone: taps, UI lookup, screenshot bursts, frame
stats. Used by the capture scripts in this folder (see README.md)."""
import io
import os
import re
import shutil
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
from pathlib import Path

from PIL import Image

ADB = os.environ.get("ADB") or shutil.which("adb") or os.path.join(
    os.environ.get("LOCALAPPDATA", ""), "Android", "Sdk", "platform-tools", "adb.exe")
PKG = "com.hundredwidgets.app.staging"
# Everything is written to the repo's ignored build/ folder (on E:, the dev laptop's roomy drive).
CAPTURE = Path(__file__).resolve().parents[2] / "build" / "figma-capture"
OUT = CAPTURE / "shots"
OUT.mkdir(parents=True, exist_ok=True)


def _first_usb_device() -> str:
    """ANDROID_SERIAL if set, else the first USB device adb lists (wireless ones contain ':' or '._tcp')."""
    if os.environ.get("ANDROID_SERIAL"):
        return os.environ["ANDROID_SERIAL"]
    out = subprocess.run([ADB, "devices"], capture_output=True, text=True).stdout
    for line in out.splitlines()[1:]:
        parts = line.split()
        if len(parts) == 2 and parts[1] == "device" and ":" not in parts[0] and "._tcp" not in parts[0]:
            return parts[0]
    raise SystemExit("No phone found: connect it by USB (or set ANDROID_SERIAL).")


SERIAL = _first_usb_device()


def sh(cmd: str, timeout=60) -> str:
    r = subprocess.run([ADB, "-s", SERIAL, "shell", cmd], capture_output=True, timeout=timeout)
    return r.stdout.decode("utf-8", "replace")


def raw(args, timeout=60) -> bytes:
    return subprocess.run([ADB, "-s", SERIAL, *args], capture_output=True, timeout=timeout).stdout


def top() -> str:
    m = re.search(r"topResumedActivity=ActivityRecord\{\S+ \S+ (\S+)", sh("dumpsys activity activities"))
    return m.group(1) if m else "?"


def tap(x, y):
    sh(f"input tap {int(x)} {int(y)}")


def nodes():
    """All UI nodes with text/description and their centre points."""
    sh("uiautomator dump /sdcard/ui.xml")
    xml = raw(["exec-out", "cat", "/sdcard/ui.xml"])
    out = []
    for n in ET.fromstring(xml).iter("node"):
        b = re.findall(r"\d+", n.get("bounds", ""))
        if len(b) != 4:
            continue
        x1, y1, x2, y2 = map(int, b)
        out.append({
            "text": n.get("text", ""), "desc": n.get("content-desc", ""),
            "click": n.get("clickable") == "true", "sel": n.get("selected") == "true",
            "box": (x1, y1, x2, y2), "c": ((x1 + x2) // 2, (y1 + y2) // 2),
        })
    return out


def find(label: str, exact=False, tries=4):
    # uiautomator sometimes returns an empty or partial dump while clocks are ticking: retry.
    for _ in range(tries):
        try:
            found = nodes()
        except Exception:
            found = []
        for n in found:
            for v in (n["text"], n["desc"]):
                if (v == label) if exact else (label.lower() in v.lower()):
                    return n
        time.sleep(0.5)
    return None


def tap_label(label: str, exact=False):
    n = find(label, exact)
    if not n:
        raise SystemExit(f"not on screen: {label!r}")
    tap(*n["c"])
    return n


def shot(name: str, width=360) -> Path:
    png = raw(["exec-out", "screencap", "-p"])
    img = Image.open(io.BytesIO(png)).convert("RGB")
    full = OUT / f"{name}_full.png"
    img.save(full)
    small = img.resize((width, int(img.height * width / img.width)))
    p = OUT / f"{name}.png"
    small.save(p)
    return p


def burst_sheet(action: str, frames=8, name="burst", width=270, cols=4):
    # Raw screenshots take ~150 ms on this phone; PNG ones ~950 ms (too slow for animations).
    script = (
        "rm -f /sdcard/b_*.raw; t0=$(date +%s%N); (" + action + ") & "
        f"for i in $(seq 1 {frames}); do screencap /sdcard/b_$i.raw; "
        "echo F $i $(( ($(date +%s%N) - t0) / 1000000 )); done; wait"
    )
    log = sh(script, timeout=180)
    stamps = {int(a): int(b) for a, b in re.findall(r"F (\d+) (\d+)", log)}
    imgs = []
    for i in range(1, frames + 1):
        data = raw(["exec-out", "cat", f"/sdcard/b_{i}.raw"], timeout=120)
        try:
            w, h = int.from_bytes(data[0:4], "little"), int.from_bytes(data[4:8], "little")
            im = Image.frombytes("RGBA", (w, h), data[16:16 + w * h * 4]).convert("RGB")
        except Exception:
            continue
        im = im.resize((width, int(im.height * width / im.width)))
        imgs.append((stamps.get(i, -1), im))
    return _sheet(imgs, name, cols)


def _sheet(imgs, name, cols):
    from PIL import ImageDraw
    if not imgs:
        raise SystemExit("no frames")
    w, h = imgs[0][1].size
    rows = (len(imgs) + cols - 1) // cols
    sheet = Image.new("RGB", (cols * (w + 6), rows * (h + 26)), (255, 0, 255))
    d = ImageDraw.Draw(sheet)
    for k, (ms, im) in enumerate(imgs):
        x, y = (k % cols) * (w + 6), (k // cols) * (h + 26)
        sheet.paste(im, (x, y + 22))
        d.rectangle([x, y, x + w, y + 21], fill=(0, 0, 0))
        d.text((x + 4, y + 4), f"{ms} ms", fill=(255, 255, 0))
    p = OUT / f"{name}.png"
    sheet.save(p)
    return p


def gfx_reset():
    sh(f"dumpsys gfxinfo {PKG} reset")


def gfx_report() -> str:
    txt = sh(f"dumpsys gfxinfo {PKG}")
    keep = []
    for line in txt.splitlines():
        if re.match(r"\s*(Total frames rendered|Janky frames|50th|90th|95th|99th|Number Missed Vsync|Number High input latency|Number Slow UI thread|Number Slow bitmap uploads|Number Slow issue draw commands|Number Frame deadline missed)", line):
            keep.append(line.strip())
        if len(keep) >= 12:
            break
    return "\n".join(keep)


def vibrations_since(ms_epoch: int) -> int:
    """Counts vibrations the phone logged after ms_epoch (best effort)."""
    txt = sh("dumpsys vibrator_manager")
    n = 0
    for m in re.finditer(r"startTime: (\d+)", txt):
        if int(m.group(1)) >= ms_epoch:
            n += 1
    return n


def now_ms() -> int:
    return int(sh("date +%s%3N").strip() or 0)


if __name__ == "__main__":
    cmd, *args = sys.argv[1:]
    print(globals()[cmd](*args))
