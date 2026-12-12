# Decisions and the thinking behind them

Why 100Widgets is the way it is. Read this before changing direction on anything listed here:
most of these were deliberate, several were the owner's explicit call after trying the
alternative. Newest first within each section. Add a row when a decision changes.

## The idea, in one breath

Most widget apps sell widgets one at a time. **100Widgets sells scenes**: a whole home screen
(wallpaper plus widgets that belong together) that the app helps you set up in a couple of
minutes. Six themes, each with its own fonts, colours and shapes. Free, no ads, no account.

## What the owner cares about (the "sentiment")

These came up again and again. Treat them as the brief for any UI work.

- **It must feel premium and calm.** References: Linear, Nothing OS, Apple, Raycast. Flat
  surfaces separated by tone, generous spacing, one accent, real type hierarchy.
- **It must feel light and smooth.** "Heavy" or "rough" is the worst feedback. Jank from image
  decoding, over-long animations or busy motion counts as a bug.
- **Visually appealing beats strict theme matching.** Wallpapers don't need to match a widget
  theme; they need to be beautiful. ("We don't necessarily need to match theme and widgets, our
  goal is to make our application visually appealing.")
- **Quiet feedback.** No vibration on tab switches; it felt cheap. Haptics only where an action
  completes (set wallpaper, favourite, carousel settling, a setting changing).
- **No orange accent** in the app UI. It was the first accent; the owner asked for it to go.
- **Proven patterns over novelty.** When unsure, the owner points at a popular app (they shared
  screenshots of two wallpaper apps with plain 2-column grids). Match the pattern, keep our look.
- **Avoid:** gradients and glassmorphism in the app UI, neon, generic Material look, parallax,
  over-animation. (Widgets *may* use glass; that's the Horizon theme's language.)
- **Respect the user's phone.** No ads, no tracking beyond basic crash reports, few permissions,
  everything works offline.

## How the owner likes to work

- **Ask before every commit and push.** Propose the plan, wait for OK. (Also in CLAUDE.md.)
- **Show it on the real phone.** Changes are judged on a Nothing Phone; screenshots of the real
  device beat descriptions. Use the Staging build to judge smoothness.
- **Don't take over the phone while the owner is using it.** Check the foreground app first
  (`adb shell dumpsys activity activities | grep topResumedActivity`); if it isn't ours, wait or
  ask. An automated swipe once added a widget to their home screen by accident: verify each step.
- **Plain language, short answers, decisive recommendations.** Give one recommendation, not a
  survey. Explain "why" in a sentence.
- **Mention cost.** App size, RAM, disk (the dev laptop is tight on both), money (services).
- **Ask before downloading anything** or adding a dependency; say why it's needed.

## Product

| Decision | Why | When |
|---|---|---|
| Android only, native Kotlin + Jetpack Glance | Home-screen widgets must be native RemoteViews. React Native or Flutter would add a bridge and nothing else | 2026-10 |
| 6 themes at launch: Horizon, Noir, Paper, Signal, Bauhaus, Comic | The canvas has 100 designs across them; ship a strong subset, grow by updates | 2026-10 |
| Paper and Signal ship only permission-free designs | Keeps the permission list short for Play review. Brightness, DND, screen time, steps and coordinates come later | 2026-11-01 |
| No weather in v1 | Needs an API, a key, location and a server or proxy. Bauhaus faces that showed temperature show battery % instead | 2026-10 |
| Free, no ads, no account | Trust first. `Tier` on every design and `EntitlementRepository` (returns FREE) keep Pro/ads possible later without a refactor. If ads ever come: app screens only, never inside a widget | 2026-10 |
| No backend | Static files on Cloudflare R2 for online wallpapers, Firebase for crashes/analytics/remote config. Nothing to run or pay for at small scale | 2026-10 |
| Original art only | Licensed characters and fan art get wallpaper apps pulled from Play | 2026-10 |

## Widget engine

| Decision | Why |
|---|---|
| One `GlanceAppWidget` (`HundredWidget`) and **one receiver per size** (6), never per design | The system picker stays at 6 entries; a new design is a registry entry, not a manifest change. The design is chosen per instance |
| Design IDs (`theme.snake_name`) are permanent | They're stored on users' phones with each placed widget |
| Clocks are `TextClock` / `AnalogClock` via RemoteViews | The launcher ticks them for free. Per-minute updates, exact alarms and foreground services drain battery and draw Play review scrutiny |
| Theme fonts through XML layouts (`WidgetFont`) | Glance's `Text` only supports system fonts. Fonts are Latin-only fixed-weight cuts to keep size down (776 KB total) |
| `AndroidRemoteViews` always inside a Box (`BoxedRemoteViews`) | Found on the phone: placed straight into a Column/Row it broke the parent's layout |
| Glass is faked (translucent fill + 1 dp light border) | A widget can't see the wallpaper behind it, so `backdrop-filter: blur` is impossible. This is the documented *Adapt* choice |
| Comic art is pre-rendered WebP | Halftones, inked borders and sound-effect lettering can't be drawn by RemoteViews |
| Widgets never touch the network | They read Room and the device snapshot; the app pre-downloads anything they show |

## App UI

| Decision | Why | When |
|---|---|---|
| Tab bar floats over the content and hides on detail pages and the wallpaper preview (was: shown with the parent tab highlighted) | Lets a detail page pin its main action at the bottom, in thumb reach, without stacking it on the bar; content no longer stops above an empty strip. Easy to revert: `tabBarAllowed` in `AppRoot` | 2026-12-03 |
| Widgets tab is a two-column grid of `DesignCard`s (4-wide designs span the row); the chooser uses the same card | More designs per screen, the same proven pattern as the wallpaper grid; one card so both places look and respond alike | 2026-12-03 |
| Chooser confirms a pick (ring, check, haptic) and closes after 450 ms | Closing instantly gave no sign the tap worked | 2026-12-03 |
| Floating pill tab bar; selected tab expands to show its label | Owner asked for a better nav bar; calmer than Material's bar | 2026-11-03 |
| Tabs fade in while rising ~30 dp; old tab just fades out | Owner asked for "smooth down-to-up" tab animation. Detail pages keep a plain fade so the card-to-page hero morph reads cleanly | 2026-11-03 |
| No haptic on tab switch | Owner: it felt bad | 2026-11-03 |
| Accent violet `#9B8AFB` dark / `#6D5BF0` light (was orange `#FF9B43`) | Owner asked to drop orange; violet suits the new wallpapers and the reference apps | 2026-11-03 |
| `BundledImage`: bitmaps decoded off the main thread, cached, shared | Every card used to decode its own full-size wallpaper on the main thread; that was the "heavy" feeling | 2026-11-03 |
| `staging` build type | Debug Compose builds are several times slower; judging smoothness on debug led to wrong conclusions | 2026-11-03 |
| Design system: Inter, tokens for colour/spacing/radius/icon size/type, `Motion.kt` for all timings | Consistency across screens; one place to tune | 2026-11-02 |
| Light, Dark and System modes, colours cross-fade on change; widgets never follow the app theme | Requested in the redesign brief; widgets belong to their theme | 2026-11-02 |
| Carousel without parallax: side cards scale to 0.92 and dim to 60 % | Brief said no parallax or decorative scroll effects | 2026-11-02 |
| Reduced motion respected everywhere (`LocalReducedMotion`) | Accessibility | 2026-11-01 |

## Wallpapers

| Decision | Why | When |
|---|---|---|
| Wallpapers tab is one 2-column grid, collections interleaved, no captions | Owner preferred the plain grid from popular wallpaper apps over sections and sideways rows | 2026-11-03 |
| Theme wallpapers replaced, except Comic | The originals were 824×1784 (soft on phones) and the owner didn't like them. Each theme now shows on one of our own wallpapers (`wpb_<theme>` backdrops) | 2026-11-03 |
| Own wallpapers: 3D renders made in Blender, from scripts in `tools/wallpapers/` | Free stock sites (Unsplash, Pexels) forbid building a wallpaper app from their photos, and "free packs" are usually scraped. Own renders are ours to ship. The owner picked 3D over code-generated 2D after seeing both | 2026-11-03 |
| Owner's AI-generated landscapes added (6) | They add a photographic set. Before release: confirm the generating tool allows commercial use, and replace with 1440×3200 exports (current ones are 941×1670) | 2026-11-03 |
| Bundled starter set kept under ~10 MB; online catalogue on R2 later | Works offline, instant tab, no `INTERNET` permission yet. Beyond ~10 MB the app gets too big, so new wallpapers go online | 2026-11-03 |
| Renders 1440×3200 at WebP q85, thumbnails 540×1200, backdrops 900×1350 | q85 showed no banding even brightened 3×; thumbnails sized to a grid tile on xxhdpi | 2026-11-03 |
| "Silk" and "Dunes" 3D scenes dropped | They looked blurry or blotchy; convincing fabric needs cloth simulation | 2026-11-03 |

## V2 (the redesign)

| Decision | Why | When |
|---|---|---|
| V2 is a second app module (`app-v2`) next to V1, not a rewrite of `app` | Owner: "call it V2 … let V1 stay there". Both install side by side to compare; V1 keeps working | 2026-12-10 |
| V2 is the real Android app; the web prototype was skipped | Owner's choice when asked | 2026-12-10 |
| V2's widgets are the 50 "Motion Widgets, Vol. 2" (owner's zip), all on the same black (#000000) | Owner's call (9 Dec). Light-background widgets had their dark ink turned light so they stay readable | 2026-12-09 |
| The first screen shows only widgets: no categories, no featured row | Owner's call (9 Dec) | 2026-12-09 |
| Dark foundation, one accent (Lime by default, Violet / Amber / Teal selectable), Manrope + Doto | From the Figma redesign; the owner's brief asked for four accents explored and one used | 2026-12-09 |
| Sky and weather widgets stay, for now | Owner's call (9 Dec), although v1 ruled weather out; they need a weather source before they can be built for the home screen | 2026-12-09 |
| Wallpapers are copied from `app` at build time, not duplicated in git | Same images in both apps without a second 7 MB copy, and without moving files out of V1 | 2026-12-10 |
| Widgets show as images in V2 Milestone 1; motion and home-screen versions come later | The app experience first; native home-screen widgets need each one rebuilt (docs/V2.md) | 2026-12-10 |
| Website in `website/`: Next.js + Tailwind + GSAP, static export for Cloudflare Pages, V2's look | Owner's brief named the stack; static export keeps hosting free and serverless, and Cloudflare is already planned for R2. Play also needs a hosted privacy policy | 2026-12-10 |
| The site shows the real motion widgets live (their HTML/CSS spec runs as-is on the web) and reads counts from the catalogue | No second set of widget art to maintain, and the site can't claim more widgets than the app has (50 today, not "100+") | 2026-12-10 |
| V2 home-screen widgets are drawn by the app from SVG templates at the exact widget size, with system views (TextClock, AnalogClock, Chronometer, ViewFlipper) for motion | The HTML/CSS can't run in a widget; this keeps every design exact on any grid, and the launcher animates the live parts with no wake-ups. One renderer serves all 50 | 2026-12-10 |
| A V2 widget's chosen design is stored in its Glance state, not Room | Owner found V1's widgets slow to appear; drawing no longer opens the database | 2026-12-10 |
| Android's add dialog shows the design picture, not the live widget | The dialog draws its preview at one size and shows it at another, so live parts drift | 2026-12-10 |
| Batch 2: 25 more widgets at once; where a design shows data the phone can't give, it shows real data or neutral text instead (no sample data) | Owner asked for 25; CLAUDE.md: adapt, don't fake | 2026-12-11 |
| Music widgets play/pause via a media key and show only playing/paused | Song titles need notification access, a heavy permission for a widget | 2026-12-11 |
| A widget lab in Debug/Staging hosts every motion widget | Testing 31 widgets on a real home screen is slow and clutters it | 2026-12-11 |

## Testing and tooling

| Decision | Why |
|---|---|
| Test on the real phone first; emulator second | Launchers differ by brand, and the emulator used 5–7 GB RAM on a 14 GB laptop |
| Builds through `tools/dev/build-guarded.sh` on the dev laptop | C: was nearly full; Gradle plus pagefile growth crashed builds and other apps |
| Android Studio is the IDE; VS Code optional | Owner tried VS Code, then preferred working through Claude |
| Screen previews + Roborazzi screenshots (Robolectric, no emulator) | Owner wanted a side-by-side phone preview. Studio's Split view shows the previews; screenshots let a cloud session without an emulator show every screen. Test-only libraries, nothing added to the APK. Plain `test` skips them to stay fast on the 14 GB laptop (2026-12-02) |
| Cycles renders with CUDA, not OptiX | OptiX kernel failed to load with the installed NVIDIA driver |
| A shared Figma file for design decisions; code stays the source of truth | Owner asked for one place where both of us can see how the app should look and feel before finalizing UI, motion and widgets. Screens and widgets in it are real phone captures (not redraws), refreshed after changes; tokens are variables named like the code (2026-12-05) |
| Figma on the free Starter plan for now | 3 pages per file, one mode per variable collection, ~20 MCP reads a month. Enough for occasional review; a Professional Full seat ($16/month) if we iterate in Figma daily (2026-12-05) |
| Phone captures never include notifications | A capture once caught the open notification shade. The scripts close the shade and stop unless 100Widgets has focus, and every frame is reviewed before upload (2026-12-05) |

## Still open

See README §20 (Open decisions) for the live list: application ID, CDN domain, analytics default,
Play listing name, targetSdk 37.
