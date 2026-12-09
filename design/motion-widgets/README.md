# Motion Widgets, Vol. 2: design source for 50 animated home-screen widgets

This folder is the **design source** for 50 motion widgets for the Android widgets app ("Top 100 widgets"). Each widget is built in HTML and CSS: open its `index.html` in a browser to watch it animate. The HTML and CSS are the spec for layout, colours, type and motion. They are **not** code to ship inside a widget.

Figma (static components): https://www.figma.com/design/WPVDzUyH1B2H3Qq3whOP5k

## Contents

| Path | What |
|---|---|
| `gallery.html` | All 50 widgets on one page, animating. Start here. |
| `widgets.json` | Manifest with id, title, category, size (`small` 340×340 or `wide` 760×340 design px), corner radius 72, `interactive` flag and file paths. |
| `widgets/NN-slug/index.html` | One widget, standalone, animating. |
| `widgets/NN-slug/markup.html` | The widget's HTML only. Absolutely positioned layers and inline SVG. |
| `widgets/NN-slug/style.css` | The widget's CSS: `@keyframes`, durations, easing, delays and tap states. |
| `widgets/NN-slug/static.svg` | A flat single-frame SVG of the widget at its best-looking moment. Useful as a fallback image or for vector-drawable conversion. |

**Categories (10 each):** Sky and weather, Clocks and timers, Health and habits, Music and play, Tools and ambient.

**Fonts:** Bricolage Grotesque, Instrument Serif, DM Mono, Unbounded and Inter. All are Google Fonts under the OFL, so they can be bundled as `res/font`.

**Units:** everything is drawn at 340 px per small cell (the wide widget is 760×340). Scale it proportionally to the widget's real dp size. Positions, radii and stroke widths should all keep their ratios.

**Interactive** (marked in `widgets.json`): Sunrise alarm, Hydration, Pill reminder, Turntable, Daily card, Birthday confetti and Torch. Each has a tap state in CSS (`:active`, or a checkbox with `:checked`). On Android these become click `PendingIntent`s or `actionStartActivity`/`actionRunCallback` that toggle state and update the widget.

## How to read the motion

- Each animated layer has a class with an `animation:` declaration in `style.css`. That declaration gives the keyframes name, duration, easing, delay and iteration count. The matching `@keyframes` block holds the exact transform, opacity and stroke values.
- SVG "drawing" effects use `stroke-dasharray` / `stroke-dashoffset`, which means a path draws on or off. Orbiting things use `transform-origin` with a rotate.
- Phase offsets between repeated elements (rain drops, stars, bars) are set with negative `animation-delay`.

## Implementing on Android: constraints to respect

Home-screen widgets render through RemoteViews (or Jetpack Glance, which compiles to RemoteViews). That changes what's possible:

- A WebView can't run inside a widget, so the HTML can't be embedded. Rebuild each widget natively.
- Widgets can't run arbitrary continuous animations the way an Activity can. Frequent bitmap updates through `AppWidgetManager` are throttled and drain the battery, so they aren't a good basis for 60 fps motion.
- Choose a technique for each widget, and test on real launchers (Pixel Launcher, Samsung One UI, Nova) because behaviour varies. Options to evaluate:
  - **Live time with no updates:** `TextClock` (and `AnalogClock` with custom hands on Android 12+) for the clock widgets. `Chronometer` for countdowns.
  - **Looping motion:** `ViewFlipper` / `AdapterViewFlipper` with `autoStart` and a flip interval, which gives frame-like cycles or conveyor effects (Messages, Stock ticker). Animated drawables are also worth testing, but check which ones actually animate in RemoteViews on each launcher.
  - **State-driven updates:** redraw on real events (weather data, steps, battery level, a tap), at a sensible interval. A good first frame can be taken from `static.svg`.
  - **Full motion in the app:** the app's own gallery, preview and customise screens are normal Compose UI. Port the full animation there using Compose `InfiniteTransition` / `Animatable` and `Canvas`, so users see each widget's motion while choosing it.
- Respect battery and Doze. Don't schedule sub-minute alarms just for animation.

## Suggested order

1. Use `widgets.json` to register all 50 in the app's catalogue. Use static previews generated from `static.svg` for the widget picker (`previewImage`, or `previewLayout` on Android 12+).
2. Build the in-app animated preview for each widget in Compose. This gives the full motion.
3. Implement the home-screen versions, starting with those whose motion maps cleanly onto native widget views:
   - the clocks (Odometer, Orbit, Binary, Kinetic, Pendulum, Countdown);
   - Battery, Steps, Activity rings, Messages and Stock ticker.
