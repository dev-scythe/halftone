# Halftone Clock (working name)

A transparent, customizable clock widget for Android. This is **milestone 1.1** of the build plan:
six clock faces (each with two to five variants), a settings app in Jetpack Compose,
wallpaper-aware colors, and a preview that shows your own wallpaper.

Minimum Android version: 10 (API 29).

## What is in this milestone

| Part | Where | What it does |
| --- | --- | --- |
| Settings format | `settings-format/` | Versioned JSON theme. Unknown fields ignored, values clamped, a broken file falls back to the default. Milestone 0 files still load (new fields get defaults). Unit tests included. |
| Renderer | `renderer/` | Draws a theme into a bitmap. Static layer (container, dial, cards) is cached; only the hands or digits are redrawn each minute. |
| App | `app/` | The widget, a once-a-minute alarm, a per-widget theme store, a home screen, and a settings screen with a live preview. |

### Faces

| Face | Variants | Notes |
| --- | --- | --- |
| Halftone analog | Radial, Corner, Rising, Ring | Hour markers are part of the dot field (no halo). Dot shapes, hand styles, marker styles, marker opacity. |
| Halftone digital | Auto, Inline, Stacked | Dot density option (Auto to Ultra): bigger widgets get more dots, not bigger ones. |
| Flip clock | Auto, Horizontal, Vertical | Ready-made color schemes plus custom card and digit colors. Still cards; animation is milestone 2. |
| Dot matrix | Round, Square | Resolution: Classic 5x7, or smooth Coarse to Ultra digits. Auto switches by widget size. Leading zero option. |
| Rings | Two rings, One ring, Fade, Segments, Dots | Ring thickness, optional date line, leading zero. |
| Line art | Classic, Minimal | Hand outline is off by default. |

Digital faces choose between one row and two rows from the widget's shape, so resizing or rotating adapts them.

### Settings screen

The live preview stays in view. Two small chips on it cycle the preview shape (your widget's real size, square, wide, tall) and the backdrop (dark, light, or your wallpaper).
**My wallpaper** is the default: it shows a gradient of your wallpaper colors, or a screenshot you choose in Behavior, Preview picture (picked with the system photo picker, no storage permission, kept only on the phone).
Four tabs: **Faces** (gallery of every variant in your colors), **Style** (color schemes, a row per color with a plain description and a bottom-sheet color picker, dots, markers, hands, time), **Container** and **Behavior**.
Sliders move from where the thumb is when you drag; only a tap jumps. Each has a Reset button once changed.

### Wallpaper-aware colors

- **Adapt to the wallpaper** (on by default): on a light wallpaper, light ink becomes dark ink and the halo flips. Skipped when a container is set and for the flip clock.
- **Material You colors** (off by default, Android 12+): ink and accent follow the wallpaper palette.
- The widget checks the wallpaper once a minute, so a wallpaper change shows within a minute.

### Robustness

- Dot grids of the digital faces use real sizes in dp, so a resize changes the number of dots, not their look.
- Theme files are written with an atomic move, and a failed read keeps the last good theme instead of the default.

## Build with GitHub

1. Create a repository and push this folder to the `main` branch.
2. Open the **Actions** tab. The `Build` workflow runs the unit tests and builds an APK.
3. Download the APK from the run's **Artifacts**.

Without signing secrets the workflow builds a **debug APK, for testing only**.
A debug-signed app cannot be updated by a release-signed one: uninstall it before installing a release build.

### Release signing (one permanent key)

Create the key once, on a computer with Java installed, and keep a backup outside GitHub.
Losing it means future versions cannot update an installed copy.

```
keytool -genkeypair -v -keystore halftone-release.jks -alias halftone \
  -keyalg RSA -keysize 4096 -validity 10000
base64 -w0 halftone-release.jks
```

Add four repository secrets (Settings, Secrets and variables, Actions):

| Secret | Value |
| --- | --- |
| `ANDROID_KEYSTORE_BASE64` | output of the `base64` command |
| `ANDROID_KEYSTORE_PASSWORD` | keystore password |
| `ANDROID_KEY_ALIAS` | `halftone` |
| `ANDROID_KEY_PASSWORD` | key password |

Then push a tag such as `v0.1.0`. The workflow builds a signed release APK and publishes it as a GitHub Release.

## Milestone 1.1 gate: faces, settings screen and wallpaper colors

Check on a real phone, ideally two different brands:

- [ ] The APK installs and the app opens on the new home screen.
- [ ] "Add to home screen" places a widget; the settings screen opens and Save places the clock.
- [ ] Every face and variant in the Faces tab looks right in the preview, in Square, Wide and Tall.
- [ ] Digital faces switch between one and two rows when the widget is resized (2x2 versus 4x2).
- [ ] The time moves forward each minute without opening the app, on every face.
- [ ] Light wallpaper: the clock turns dark and stays readable. Dark wallpaper: it turns back.
- [ ] Rotate the phone in the settings screen: your edits are kept.
- [ ] Tap the widget; settings open. Set the tap action to "Do nothing", save, tap again; nothing happens.
- [ ] 12 hour, 24 hour and "Follow phone" all show the right hour on the digital faces.
- [ ] Resize a halftone digital and a dot matrix widget several times: dot size and settings stay the same, only the dot count changes.
- [ ] Dot matrix on a big widget: Auto should switch from the chunky classic font to smooth digits; try each Dot density.
- [ ] Rings: try all five variants, ring thickness and the date line.
- [ ] Hour markers on the halftone analog look part of the dial; marker opacity and hand outline sliders work.
- [ ] Color rows: each opens a sheet; "One color for everything" links the colors; flip color schemes apply.
- [ ] Preview shows your wallpaper colors by default; choosing a screenshot shows it behind the clock.
- [ ] Note: dot patterns that look noisy on your wallpaper, hands that are hard to read, anything that looks off.

## Known gaps, on purpose

- **The Android build has not been compiled locally.** It was written without an Android SDK and checked by reading; GitHub's first run is the first compile. Send me the log if it fails.
- The flip clock does not animate yet (milestone 2). Seconds, pixel shift and container shadows, photos and textures are also milestone 2.
- Fonts: faces use the phone's built-in fonts. The font packs and 100 free fonts arrive in milestone 3.
- The Material You colors use the system accent and neutral tones, not the full palette. More options can come later.
- The static layer is cached in memory only, not on disk. A disk cache waits until it has been measured.
- The alarm redraws every minute, including with the screen off, if the phone is awake. Screen-aware updates come with the battery measurements in milestone 2.
- The APK is larger than in milestone 0 because of Jetpack Compose (a few MB after shrinking).
- `applicationId` is a working id. Change it before the first public build.
- `USE_EXACT_ALARM` is fine for sideloading. Google Play restricts it to alarm and calendar apps, so a future Play build needs another approach.
