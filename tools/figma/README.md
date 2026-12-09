# Figma design file: refreshing it from the phone

The shared design file is **[100Widgets — App design](https://www.figma.com/design/T9xvw7q1RbACobHoyevgh3)**
(in the owner's Figma drafts). It mirrors the app as it really looks and moves on the phone, so
we can agree on changes there before coding. The code stays the source of truth.

| Page | What's on it |
|---|---|
| Foundations & motion | Colour variables (Dark, and a separate "Colour · Light" collection), Dimension variables (spacing, radius, sizes, motion ms), 13 Inter text styles, boards for colour/type/spacing/motion, a "how to use" note, and **Motion flows**: four transitions frame by frame |
| Screens | Dark and Light sections, 7 screens each (frames named `Dark / Home` …), and an **Ideas** section for sketching on copies |
| Widgets | One section per theme: every built design on its theme wallpaper (frame named by its design ID), plus the planned designs and their README §5 status |

## How we work in it

1. The owner comments on a frame in Figma (select it, press C) or sketches on a copy in Ideas.
2. Claude reads the comments, changes the code, checks it on the phone (`docs/ux-guide.md`).
3. Claude re-captures what changed with the scripts below and uploads the images into the same
   frames, so the file always shows the current app.

## Capturing

Needs Python with Pillow, the phone on USB with the **Staging** build installed, and the phone
unlocked. Turn on Developer options → Stay awake for the run (the screen otherwise locks after
30 s), and switch it off afterwards.

```bash
py tools/figma/capture_widgets.py   # every built design's detail page, cropped to the widget on its wallpaper
py tools/figma/capture_rest.py      # extra screens + four motion flows; flips the app theme to Light and back to System
```

Output goes to `build/figma-capture/` (ignored by git): `widgets/` + `index.json`, `screens/`,
`flows/` + `index.json`. Read the frames before uploading them anywhere: the scripts close the
notification shade and stop if another app has focus, but a notification banner can still
appear mid-capture.

`phone.py` finds adb (`ADB`, PATH, or the default SDK folder) and the first USB device
(`ANDROID_SERIAL` to override). It also has the helpers used for animation testing: screenshot
bursts (`burst_sheet`, raw screencaps ~150 ms apart) and `gfx_reset` / `gfx_report`.

## Uploading (done by Claude through the Figma MCP server)

`upload_assets` with `nodeIds` puts each image into its existing frame (`scaleMode: FILL`), so
names, captions and layout stay put. Screen frames are 413×919 (the phone's 1084×2412 px at
420 dpi), widget frames 500×446 (the 1000×893 detail crop), flow frames 270×601.

## Limits of the owner's Figma plan (Starter, View seat)

- 3 pages per file, and one mode per variable collection (hence "Colour · Light").
- About 20 MCP *read* calls a month; writes (`use_figma`, `create_new_file`, uploads) are exempt.
  Batch work into few calls and check visuals with `node.screenshot()` inside a `use_figma` call.
- A Professional Full seat ($16/month) lifts these if we start iterating in Figma daily.
