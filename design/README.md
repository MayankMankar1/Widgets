# Design source material

Everything the widgets are rebuilt from. Keep this folder in the repo, so the project doesn't depend on any one account.

| Folder | What it is |
|---|---|
| `canvas/` | A copy of the design canvas **"Widget Scenes v2"**: 16 home-screen boards (412×892 px) across 6 themes, 100 widget designs written as HTML/CSS. **This is the visual spec for every widget.** |
| `source-assets/` | The images the canvas uses: 6 theme wallpapers (`*-wall.jpg`, 824×1784) and 9 photo tiles used inside widgets. They come from `widget-scenes-wallpapers.zip`. |

## The live canvas

The original is at <https://claude.ai/artifact/Wh2Ta3aPcmEG3qVz6RXio8>. It's shared as **anyone with the link can view**, so any account can open it, and it's interactive there: clocks tick, toggles work, and a **Wallpaper** tweak puts any theme's wallpaper behind any board.

The files in `canvas/` are its source, copied on 2026-11-30. They **don't run on their own**: each board loads a `support.js` runtime and its images (`/_blob/<id>`) from claude.ai. Read them as a spec: the HTML gives exact layout, sizes, colours, radii, fonts and copy, and the script block at the bottom of each file gives the live logic (time format, greeting by hour, quote rotation, sample data).

## Files

| Canvas file | Board |
|---|---|
| `Main.dc.html` | Horizon 1 · Morning |
| `Horizon-2.dc.html` | Horizon 2 · Clocks & weather |
| `Horizon-3.dc.html` | Horizon 3 · Plan & play |
| `Noir-1.dc.html` | Noir 1 · Home |
| `Noir-2.dc.html` | Noir 2 · Status |
| `Noir-3.dc.html` | Noir 3 · Calendar & sound |
| `Paper-1.dc.html` | Paper 1 · Controls |
| `Paper-2.dc.html` | Paper 2 · Day |
| `Signal-1.dc.html` | Signal 1 · Focus |
| `Signal-2.dc.html` | Signal 2 · Time & place |
| `Signal-3.dc.html` | Signal 3 · Travel |
| `Bauhaus-1.dc.html` | Bauhaus 1 · Faces |
| `Bauhaus-2.dc.html` | Bauhaus 2 · Faces |
| `Bauhaus-3.dc.html` | Bauhaus 3 · Data faces |
| `Comic-1.dc.html` | Comic 1 · Front page |
| `Comic-2.dc.html` | Comic 2 · Daily strip |
| `canvas.json` | Board positions, titles, and the per-theme notes (wallpaper idea, widget style, fonts, widget count) |

## Image references → files

The canvas names images by upload id. This is which file each id is:

| CSS class in the canvas | Upload id | File in `source-assets/` |
|---|---|---|
| `.wp-hz` | `661e7ae1…` | `hz-wall.jpg` |
| `.wp-nr` | `2b7af256…` | `nr-wall.jpg` |
| `.wp-pa` | `edac97ff…` | `pa-wall.jpg` |
| `.wp-sg` | `b314ca91…` | `sg-wall.jpg` |
| `.wp-ba` | `3a4139e8…` | `ba-wall.jpg` |
| `.wp-cm` | `364d6834…` | `cm-wall.jpg` |
| `.ph-peak` | `d8eb6d61…` | `hz-peak.jpg` |
| `.ph-range` | `c778cdc2…` | `hz-range.jpg` |
| `.ph-mist` | `06fad133…` | `hz-mist.jpg` |
| `.ph-dawn` | `c50d3735…` | `hz-dawn.jpg` |
| `.ph-forest` | `869ba11d…` | `nr-forest.jpg` |
| `.ph-ink` | `e26d6bcc…` | `nr-ink.jpg` |
| `.ph-city` | `bedd40a7…` | `cm-city.jpg` |
| `.ph-rain` | `1c68ece9…` | `cm-rain.jpg` |

`hz-night.jpg` is a spare the canvas doesn't use.

## How the app uses this

- Every widget design is rebuilt natively in Jetpack Glance from its board (README §5 lists each design and its status; §6 explains what can't translate, such as `backdrop-filter` blur, and the *Adapt* choice made instead).
- The photo tiles are bundled in `widget/designs/src/main/res/drawable-nodpi/` as `wd_*` WebP files.
- The theme wallpapers are **no longer used as wallpapers** in the app (they're 824×1784, too soft for phones). Each theme is now shown on one of the app's own wallpapers instead: see `tools/wallpapers/bundle.py` (`BACKDROPS`) and `app/ui/ThemeInfo.kt`. Comic is the exception: `cm-wall.jpg` is still bundled as `wp_comic`.
- Art rule: original art only, no licensed characters, logos or fan art.
