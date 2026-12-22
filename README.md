# Halftone Clock (working name)

A transparent, customizable clock widget for Android. This is **milestone 0** of the build plan:
a GitHub-buildable project, the settings format, and one face (halftone analog, two variants)
running as a home-screen widget.

Minimum Android version: 10 (API 29).

## What is in this milestone

| Part | Where | What it does |
| --- | --- | --- |
| Settings format | `settings-format/` | Versioned JSON theme. Unknown fields ignored, values clamped, a broken file falls back to the default. Unit tests included. |
| Renderer | `renderer/` | Draws a theme into a bitmap. Static layer (container, dial, markers) is cached; only the hands are redrawn each minute. |
| App | `app/` | The widget, a once-a-minute alarm, a per-widget theme store, and a settings screen with live preview. |

Face: **halftone analog**, variants `radial` and `corner`.
Settings screen: variant, color, halftone clarity, dot size, optional container, tap action (open settings or do nothing).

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

## Milestone 0 gate: installs and runs one face

Check on a real phone, ideally two different brands:

- [ ] The APK installs and the app opens.
- [ ] Long-press the home screen, Widgets, add Halftone Clock. The settings screen opens, Save places the clock.
- [ ] The time is correct and moves forward each minute without opening the app.
- [ ] Resize the widget; the clock redraws at the new size.
- [ ] Rotate the phone; the widget stays correct.
- [ ] Tap the widget; settings open. Turn the tap action off, save, tap again; nothing happens.
- [ ] Change the time zone in Android settings; the clock follows.
- [ ] Note whether Play Protect shows a warning on install.

## Known gaps, on purpose

- **The Android build has not been compiled yet.** It was written without an Android SDK; the first GitHub run is the first compile. Send me the log if it fails.
- The static layer is cached in memory only, not on disk. A disk cache waits until it has been measured.
- The alarm redraws every minute, including with the screen off, if the phone is awake. Screen-aware updates come with the battery measurements in milestone 2.
- No shadows, images or textures on the container yet (milestone 2). No fonts yet (milestone 3).
- Dots are not yet auto-contrasted against the wallpaper. Use the halo, the dot color presets and the light-background preview to judge readability.
- `applicationId` is a working id. Change it before the first public build.
- `USE_EXACT_ALARM` is fine for sideloading. Google Play restricts it to alarm and calendar apps, so a future Play build needs another approach.
