# Progress log

Where the project stands and what comes next. Update the **Now** and **Next** sections in the
same change as the work. Last updated: 2026-12-10.

## Now (as of commit after `5526bee`)

- **Builds:** `assembleDebug`, `assembleStaging`, `test` (10 tests) and `lint` pass. Lint shows 0
  errors; its warnings are all "targetSdk not newest" or "newer version available" notices (11 on
  2026-12-02, as AGP 9.5.3, Kotlin 2.5.0, Compose BOM 2026.12.00 and others came out).
- **V2 (`app-v2`, docs/V2.md):** the redesign as a second app, "100Widgets V2". Milestone 1 is
  built: splash, widgets-only home with the 50 motion widgets (images, all on black), Customize,
  Wallpapers + full-screen preview, Collection, Settings (accent picker). Lint 0 errors, Staging
  APK 9.3 MB. **Checked on the phone on 2026-12-10** (every screen and transition). Once ART has
  compiled it (overnight, or `adb shell cmd package compile -m speed-profile -f
  com.hundredwidgets.v2.staging` right after an install): cold start 361 ms, 0.8–2.0 % janky frames.
  Straight after an `adb install` it's uncompiled and runs at ~5 % on Customize and the preview,
  so compile before judging smoothness. V1 is unchanged.
- **V2 home-screen widgets:** 31 of the 50 motion widgets work on the home screen (list and
  techniques in docs/V2.md). Batch 1 (6) checked on a real home screen on 2026-12-10; batch 2 (25)
  checked on 2026-12-11 in the widget lab: all draw, clocks tick, loops play, ten tap widgets
  respond, the Steps permission screen opens. Music play/pause wasn't tried (it would start the
  owner's music). The Binary clock's lit dots sat 8.5 px left of the dark ones; the font
  fix is built and checked with FreeType (Android's text renderer), still to be seen on the
  phone. Staging APK about 11 MB, lint 0 errors.
- **Website (`website/`, not committed yet):** Next.js 16 + Tailwind 4 + GSAP 3, static export.
  Built so far: design tokens from V2, nav, hero (owner's artwork, entrance + gentle float +
  scroll parallax, reduced-motion safe) and a first row of six live motion widgets. `npm run
  build` passes. Remaining sections: full gallery, customization, wallpapers, app screens,
  features, final CTA, footer, privacy and help pages.
- **Runs on:** Nothing Phone A142P (Android 15) and the `Medium_Phone_API_37.0` emulator.
- **Widgets:** 22 designs across 6 themes, all on the 6 size receivers:
  - Horizon: `clock_quote`
  - Noir: `battery`, `condensed_clock`
  - Paper: `analog`, `battery`, `compass`, `volume`
  - Signal: `analog`, `compass`, `date`, `dot_clock`, `location`, `torch`
  - Bauhaus: `white_disc`
  - Comic: `battery`, `bubble_clock`, `calendar_page`, `city_panel`, `masthead`, `search`,
    `sound_effect`, `to_be_continued`
- **App:** four tabs (Home, Widgets, Wallpapers, Settings) under a floating pill tab bar that
  content scrolls behind and that hides on detail pages and the wallpaper preview; two-column
  design grid; design detail page with a facts card, pinned add button and add-widget sheet;
  design chooser with selection feedback; Light/Dark/System theme; violet accent; tabs rise in on
  switch; images and widget previews load off the main thread (previews cached).
- **Wallpapers:** 25 in one grid: Glass ×6, Clay ×6, Clay Night ×6 (Blender renders), Landscapes ×6
  (owner's AI images), Comic ×1. About 7.3 MB including thumbnails and theme backdrops.
- **Previews:** every screen has light/dark Android Studio previews; `./gradlew recordRoborazziDebug`
  renders them to `app/screenshots/` without a phone or emulator (8 screens, 16 images).
- **Not verified on the phone yet:** the 2026-11-03 round (floating tab bar, violet accent,
  rising tab transition, new Home images, wallpaper grid; seen on the emulator only) and the
  2026-12-03 UX pass (seen in screenshots only).

## History

| Date | Commit | What landed |
|---|---|---|
| 2026-10-26 | `e39d11b` | Foundation: 7 Gradle modules, Hilt, Room, DataStore, `HundredWidget` + 6 size receivers, pinning, `WidgetUpdater`, battery collector + worker, four-tab app, 5 starter designs. First run on the phone found that clock views need a Box wrapper |
| 2026-11-01 | `9489d39` | Motion system (`Motion.kt`, shared-element heroes, `pressable`, `enterOnce`, shimmer), theme fonts in widgets via `WidgetFont`, Paper and Signal themes, 17 new designs (22 total), UX guide |
| 2026-11-02 | `1e49e8f` | Redesign: design tokens, Inter, Light/Dark/System setting, regrouped Settings with segmented controls, directional tab transitions, carousel without parallax |
| 2026-11-03 | `b63ca4a` | Wallpaper library: Blender render pipeline (`tools/wallpapers`), 18 renders + 6 landscapes, thumbnails, collections |
| 2026-11-03 | `9a358f4` | Smoother app: one-grid Wallpapers tab, `BundledImage` async loading, floating tab bar, rising tab transitions, violet accent, new theme backdrops, Staging build type, no tab-switch haptic, fixed "Both" button |
| 2026-11-30 | `5526bee` | Handoff: `design/` (canvas copy + source images), `docs/SETUP.md`, `docs/DECISIONS.md`, this log, `tools/dev/build-guarded.sh`, README and CLAUDE.md "start here" sections |
| 2026-12-02 | (this commit) | Screen previews and screenshots: every screen split into `XScreen` + stateless `XContent` with light/dark `@PhonePreviews`; Roborazzi + Robolectric screenshot test (`recordRoborazziDebug` → `app/screenshots/`, 7 screens × 2 modes), skipped by plain `test` |
| 2026-12-03 | (this commit) | UX pass: `AppShell` (content under the floating bar, `LocalBottomSpace`, bar hidden on detail pages and the wallpaper preview), two-column design grid with a shared `DesignCard`, detail facts card and pinned add button, Home empty state with "Browse widgets", chooser with "Current" badge, selection ring, check and haptic (and reconfiguring keeps the widget's options), wallpaper preview loads the full image off the main thread, cached widget previews, `ButtonHeight` token |
| 2026-12-04 | `087d660` | Back-swipe fix: the predictive back gesture now plays the app's own fade (and the hero morph) instead of Navigation's default 70 % shrink, which overlapped the detail page with the grid mid-swipe |
| 2026-12-05 | `589fe6d` | Figma design file (link in README "Start here"): colour/dimension/motion variables and text styles mirroring Theme.kt and Motion.kt, foundation boards, all 7 screens in dark and light from the phone, all 22 built widgets on their wallpapers with the 80 planned ones listed by status, and four motion flows frame by frame. `tools/figma/` holds the capture scripts |
| 2026-12-04 | `2e753bd` | Full test on the phone (frame-by-frame screenshots and `gfxinfo`); eight animation fixes. Card → detail: the widget flies with its wallpaper (`sharedHeroScaled`, it used to vanish and pop in), corners stay round in flight (`OverlayClip`), the title scales instead of re-wrapping to "Analog", the scrim moves with the wallpaper, the description rises in after the title lands, and the Add button no longer jumps up on back. Wallpaper preview: rounded in flight, controls fade in after landing instead of popping, steady bottom edge, the sample clock ticks. Widget previews inflate off the main thread, cutting the stall when returning to the grid from ~100 ms to ~70 ms |
| 2026-12-10 | (this commit) | **V2 Milestone 1**: new `app-v2` module next to V1 (shares `core:model`/`core:data`; wallpapers copied in at build time). Design system from the Figma redesign (lime accent with three alternates, Manrope + Doto, V2Motion tokens), floating nav, lime splash, widgets-only home, Customize, Wallpapers + preview, Collection, Settings. The 50 motion widgets from the owner's zip in `design/motion-widgets/`, made black by `tools/v2/make_black_svgs.py` and rendered by `tools/v2/render_widgets.py` (0.7 MB) |
| 2026-12-10 | (this commit) | **V2 home-screen widgets**, first 6: a widget engine in `app-v2/.../widget/` (SVG templates drawn at the exact widget size, live `TextClock`/`AnalogClock`/`Chronometer` views and `ViewFlipper` loops for motion, design in Glance state instead of Room, pin with adoption, chooser), Bricolage Grotesque font, `tools/v2/make_widget_templates.py` |
| 2026-12-11 | (this commit) | **V2 home-screen widgets, batch 2** (25 more, 31 of 50): clocks and timers, habits, music and play, tools and sky; a generated dot font for the Binary clock; renderer pre-transforms, path and gradient overrides, group blur; loop styles and lower-resolution loops; Steps with a just-in-time permission screen; a widget lab (Debug/Staging) for testing them all |
| 2026-12-10 | (this commit) | V2 phone check and fixes: the sample lock-screen clock turns dark over light wallpapers (Clay 2–6, Comic), full-size wallpapers are cached at screen width and decoded as hardware bitmaps (the Featured card no longer reloads on every visit), the Customize dot grid draws in one cached call (removed a 17–25 ms frame), wallpaper thumbnails in Customize have TalkBack labels |

## Next

Roughly in priority order. Items marked **(ask)** need the owner's decision first.

0. **V2.** A look at the Binary clock on the phone; then the 31's animations inside the app
   (Milestone 2). Full Inter (600/700) and Unbounded need a download **(ask)**. Sky and weather widgets need a weather source first **(ask)**. Plan in `docs/V2.md`.

1. **Smoothness follow-ups (ask).** Checked on the phone on 2026-12-04: 2.6–3.8 % janky frames
   everywhere, cold start 353 ms. Left: going back to the grid still has one ~70 ms frame (the
   grid composes six cards at once); a Baseline Profile (`profileinstaller` + a benchmark module)
   is the usual fix. On Home, the last card's text shows below the floating tab bar; a soft fade
   behind the bar would hide it, but DECISIONS says no gradients in the app UI. Not yet checked on
   the phone: the chooser (`ConfigureActivity`), and finishing "Add widget" and "Set wallpaper"
   (they change the real home screen).
2. **Next batch of ~10 designs.** They need new storage (Room tables) or per-widget settings:
   Comic alarm, daily strip, to-do bubble, mood; Paper to-do, water; Signal time zone, countdown,
   battery mode. Follow the checklist in CLAUDE.md and the boards in `design/canvas/`.
3. **Midnight `DATE` refresh.** Date-derived static text only updates on the next redraw today; a
   daily job (WorkManager, not an exact alarm) should refresh designs that `need` the date.
4. **Launcher checks** on Pixel, Samsung and Xiaomi: bundled fonts in TextClock, the
   `requestPinAppWidget` flow and callback.
5. **Home: apply-scene checklist** (set wallpaper → add each widget, with progress).
6. **Landscapes at full resolution:** re-export the owner's 6 images at 1440×3200 and confirm the
   AI tool's licence allows commercial use **(ask)**. Re-roll sparse Clay layouts (Clay 5) if
   wanted.
7. **More wallpaper collections** (ideas: sunlit architecture, dark stone slabs, glossy pastel
   blobs). Past ~10 MB bundled, build the online catalogue on R2 (README §13) **(ask:** needs
   `INTERNET`, an image-loading library, a domain**)**.
8. **Housekeeping (ask):** `.gitattributes` to stop the LF→CRLF warnings; AGP 9.5.0 update;
   targetSdk 37 (test on the phone first).
9. **Before release:** application ID, Firebase, privacy policy, Play account, 14-day closed
   test with 12 testers, store listing (README §18).

## Known quirks

- Git prints "LF will be replaced by CRLF" warnings on commit. Harmless; `.gitattributes` would
  silence them.
- The emulator window can open off-screen at 125 % display scaling (fix in `docs/SETUP.md`).
- Gradle on the dev laptop needs the low-memory settings and the disk guard (`docs/SETUP.md`).
