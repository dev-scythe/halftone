# Halftone Clock (working name)

A transparent, customizable clock widget for Android. This is **milestone 1** of the build plan:
six clock faces (each with two or more variants), a rebuilt settings app in Jetpack Compose,
and wallpaper-aware colors.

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
| Halftone analog | Radial, Corner, Rising, Ring | Dot shapes: circle, square, diamond, ring. Hand styles and marker styles. |
| Halftone digital | Auto, Inline, Stacked | The time is sampled into dots, bigger toward the bottom of the digits. |
| Flip clock | Auto, Horizontal, Vertical | Still cards for now; the flip animation is milestone 2. |
| Dot matrix | Round, Square | 5x7 glyphs, one row on wide widgets, two rows on square or tall ones. |
| Rings | Two rings, One ring | Minute and hour progress rings with the time in the middle. |
| Line art | Classic, Minimal | Fine lines, ticks or markers, same hand styles. |

Digital faces choose between one row and two rows from the widget's shape, so resizing or rotating adapts them.

### Settings screen

Live preview (square, wide or tall, on a dark or light wallpaper) stays in view above four tabs:
**Faces** (gallery with thumbnails of every variant in your current colors), **Style** (ink and accent colors with a custom picker, dots, hands, markers),
**Container** (shape, radius, padding, solid or gradient fill, opacity, outline) and **Behavior** (tap action including "do nothing", 12/24 hour, wallpaper adaptation, Material You colors).

### Wallpaper-aware colors

- **Adapt to the wallpaper** (on by default): on a light wallpaper, light ink becomes dark ink and the halo flips. Skipped when a container is set and for the flip clock.
- **Material You colors** (off by default, Android 12+): ink and accent follow the wallpaper palette.
- The widget checks the wallpaper once a minute, so a wallpaper change shows within a minute.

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

## Milestone 1 gate: faces, settings screen and wallpaper colors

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
