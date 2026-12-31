> This file is for people building the app. Users: see README.md.

# Halftone Clock (working name)

A transparent, customizable clock widget for Android. This is **milestone 2** of the build plan:
six clock faces (each with two to five variants), a settings app in Jetpack Compose,
wallpaper-aware colors, a preview that shows your own wallpaper, and 32 bundled open-license fonts.

Minimum Android version: 10 (API 29).

## What is in this milestone

| Part | Where | What it does |
| --- | --- | --- |
| Settings format | `settings-format/` | Versioned JSON theme. Unknown fields ignored, values clamped, a broken file falls back to the default. Milestone 0 files still load (new fields get defaults). Unit tests included. |
| Renderer | `renderer/` | Draws a theme into a bitmap. Static layer (container, dial, cards) is cached; only the hands or digits are redrawn each minute. |
| App | `app/` | The widget, a once-a-minute alarm, a per-widget theme store, a home screen, and a settings screen with a live preview. |

### New in milestone 2

- **Fade rings fixed.** The arcs now fade from a clear tail to a bright head, every time (the old version lost most of its brightness after the faint track rings were drawn). The bright spot at twelve o'clock is gone.
- **Round halftone dial.** The grid stops short of the rim and two rings of smaller dots, placed exactly on circles, finish the edge. Switch "Smooth round edge" off to get the old stepped edge.
- **Hour dots in the classic face.** The "Dots" marker style now draws sixty round dots (larger at the hours).
- **Round the corners** (dot matrix with square dots, halftone digital with square dots): softens the outer corners of every digit stroke.
- **Soft shadow** (halftone analog, halftone digital, dot matrix): a soft shadow under the dots for wallpapers that are bright in one part and dark in another.
- **Background dots** (halftone digital): everywhere, fade out toward the edges, only near the digits, or off.
- **Fonts.** 32 open-license fonts (clean, rounded, bold, tech, serif, script and brush) are stored inside the app. No internet access is needed or requested. The picker shows each font with the time as a sample; "Font licenses" lists every license. Not every font suits every face: thin script fonts can break up on dot faces, and the dot matrix "Classic" density uses its own digits.
- **Preview.** Your picture is shown at real scale, like the home screen, and you can drag it up or down to put the clock over a different part. The clock is shown at its real size.
- Option rows wrap instead of being cut off; the four tabs always fit.
- The halftone dial's minute hand is a little shorter so its tip does not sit on a marker.
- GitHub Actions versions updated (checkout 6, setup-java 5, setup-gradle 5, upload-artifact 7, action-gh-release 3).

### Faces

| Face | Variants | Notes |
| --- | --- | --- |
| Halftone analog | Radial, Corner, Rising, Ring | Hour markers are part of the dot field (no halo). Dot shapes, hand styles, marker styles, marker opacity. |
| Halftone digital | Auto, Inline, Stacked | Dot density option (Auto to Ultra): bigger widgets get more dots, not bigger ones. |
| Flip clock | Auto, Horizontal, Vertical | Ready-made color schemes plus custom card and digit colors. Still cards; the animation comes in milestone 3. |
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

## Milestone 3: look and dial

New in M3:
- Halftone analog has four dot patterns: Rings, Sunflower, Square grid and Hex grid. The dial is always a true circle.
- Square and hex grids have an Edge detail setting (Off, Fine, Finest) that fills the stepped rim with smaller dots.
- Fade out (toward the edge, toward one side, or away from a spotlight) works on every pattern. Hour markers never fade.
- The font picker is a bottom sheet with style tabs. Done keeps the font, closing the sheet any other way restores the old one.
- Refreshed look: floating preview card, pill tabs with icons, two-column face cards, segmented controls, small animations.
- Preview: the "drag the picture" hint fades away, a screenshot's status bar and dock are trimmed, and the widget picker shows a preview image.

## Milestone 3.2 + 4 (fixes, info elements, segment display)

New: info elements (Theme.elements, rendered by `InfoElements`), AM/PM badge for text faces (`Clock.ampm`), segment display face, halftone analog fixes (even rings, markers at exact angles, sunflower default), classic numerals dial without hour bars, reliability fixes for the minute alarm (alarm set before drawing, 30 minute backup update, re-armed at app start and after an update).

Gate:
1. Info tab: add every element type, change slot, order, format, font, size and color. Elements hide on a 2x2 widget when too big.
2. Segment display: both variants, thickness, slant, unlit segments, Equal / Big hours / Big minutes.
3. AM / PM beside the digits on dot matrix, halftone digital, flip and segment, in 12 hour mode.
4. Halftone analog: Rings, Sunflower, Square, Hex look even; markers evenly placed.
5. Classic with numbers: no hour bars, numbers at the rim, minute hand does not cover them.
6. Colors tab shows the wallpaper-colors notice and the "Use my own colors" button.

## Milestone 4.1 (halftone dial, AM/PM per face, Extras tab)

New: the "halftone" pattern is the default (a hex lattice tilted 15 degrees; only dots that fit inside the circle are kept, then rim voids are filled with fitted dots, no rim ring); "rings" is gone and old themes fall back to "halftone". Clarity now blends dot sizes toward one even size (it barely showed before). Numerals clear the dots behind them, hand halo is a bit thicker. AM/PM is drawn per face through `FaceRenderer.ampmStyle` ("dots" for dot matrix, halftone digital and segment, "flip" for the flip clock, "text" otherwise) and anchors to `textBounds`. The Info tab became Extras (chip row plus preview cards). Dot pattern tiles replace the text buttons. The editor preview is centered above the preview buttons. Selected segmented buttons use the primary container color.

Gate:
1. Halftone dial: no radial spokes, clean circular edge, no big holes at the rim, numerals dial readable.
2. Clarity slider: 20% already looks different from 0%.
3. AM/PM: dotted letters on dot matrix and halftone digital, small flip card on flip, square dots on segment; Top/Middle/Bottom anchor to the digits in stacked layouts.
4. Extras tab: chip row slides, tap a card in "Add" adds it and opens it, tap again closes it.
5. Pattern tiles show four miniatures; selected tile is highlighted.

## Milestone 3 gate
1. Halftone analog, each pattern: the outline is a round circle; hour markers sit on dots.
2. Grid and Hex: Edge detail Off, Fine, Finest visibly fills the rim.
3. Fade out: all three styles, with the direction slider.
4. Font sheet: Cancel and swipe-down restore the old font, Done keeps it.
5. The widget picker shows the new preview image.

## Milestone 2 gate

In addition to the checklist below, check:

- [ ] Rings, Fade: the arcs fade clearly on the home screen, after a minute passes, and after changing any setting. No bright spot at twelve.
- [ ] Halftone analog: the outer edge is a smooth circle with each radial, corner, rising and ring variant. Try "Smooth round edge" off.
- [ ] Line art, Classic, hour markers set to Dots: round dots appear.
- [ ] Dot matrix (Square) and halftone digital (Square dots): "Round the corners" changes the corners of the digits.
- [ ] Soft shadow on a wallpaper that is half light and half dark.
- [ ] Halftone digital: each Background dots choice.
- [ ] Font picker: try one font from each group on three different faces; look for broken digits, clipped text or a clock that no longer fits.
- [ ] Font licenses opens from the font card and from the home screen.
- [ ] Preview: choose a screenshot, drag it up and down; the clock keeps its real size.
- [ ] The GitHub build shows no Node 20 or Java 17 action warnings.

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
- The flip clock does not animate yet. Seconds, pixel shift and container shadows, photos and textures come in milestone 3, together with weekday and date elements that have their own fonts.
- Fonts: 32 are bundled. The app has no internet access, so more fonts arrive with app updates (or an importable pack file later), not by download.
- The Material You colors use the system accent and neutral tones, not the full palette. More options can come later.
- The static layer is cached in memory only, not on disk. A disk cache waits until it has been measured.
- The alarm redraws every minute, including with the screen off, if the phone is awake. Screen-aware updates come with the battery measurements in milestone 3.
- The APK is larger than in milestone 0 because of Jetpack Compose (a few MB after shrinking).
- `applicationId` is a working id. Change it before the first public build.
- `USE_EXACT_ALARM` is fine for sideloading. Google Play restricts it to alarm and calendar apps, so a future Play build needs another approach.


## Milestone 4.2 (halftone rim, AM/PM placement, Rings lines, widget list)

- Halftone dial: rim fill limited to the outer 1.1 spacing band, min fill radius 0.28 spacing; new `gradient` option (Gradient strength slider).
- Segment face: `colonMode` (auto/always/never), wider digit gap. `clock.minuteColor` works on segment, dot matrix, halftone digital and flip faces (null = same as hours).
- AM/PM: five positions (`top-left`, `top-right`, `bottom-left`, `bottom-right`, `beside`). `InfoElements.badge` reserves no strip; it uses the face's `textBounds`, shrinks the face area by at most 6% (10% for `beside`) on one side, then tries a marker at 85% and 70%, otherwise it is left out. Old `top`, `bottom`, `middle` map to `top-right`, `bottom-right`, `beside`; see `ThemeCodec.ampmPosition`. The AM/PM Extras element type is dropped on load.
- Rings face (`ringLines` capability): `lineAbove` and `lineBelow` (none/weekday/date/ampm) inside the ring; AM/PM goes into a free line. `RenderEnv` gained `weekdayText` and `shortDateText`.
- `ClockRenderer.report(...)` returns hidden extras, whether AM/PM was left out, and the smallest text height in dp. The editor shows it as a note and "Hidden at this size" badges; the start screen has a "Your widgets" list with previews and an Edit button.

Gate checklist: build passes; check Square/Wide/Tall for AM/PM on dot matrix, halftone digital, flip, segment and Rings; check the segment colon and minute colors; open "Your widgets" with at least two widgets.


## Milestone 4.2.1 (fixes from testing)

- Extras: elements in a slot now stack as separate lines; `Element.sameLine` puts one on the line before it.
- AM/PM always uses the clock's font. Dot faces turn it into dots on the face's own lattice (`FaceRenderer.ampmLattice`, `ampmMask`, `ampmOffAlpha`) and look for empty cells nearest the chosen corner (`InfoElements.gridSpot`) before using the margin. Margin placement shrinks the face evenly around its center, at most 10% of its height (12% of its width for "beside"). Flip prints it on a card corner (`ampmCards`). Rings draws it raised after the time.
- `Theme.faces` remembers the other faces used in a widget (max 12). `Behavior.faceSwitch` is ask, keep or discard. The editor keeps `baselines` (as last saved) and `entry` (as entered this session); leaving a face with unsaved changes asks via `FaceSwitchSheet`. Nothing reaches the widget before Save.
- Bottom sheets are limited to the space below the preview (`LocalSheetHeight`).
- Face thumbnails use each variant's own defaults plus the current colors and font.

## Milestone 4.2.2 (AM/PM redesign, centered clock, Minimal face)

- AM/PM on dot faces uses hand-drawn 5x7 pixel letters (`InfoElements.pixelGlyph`) at whole-dot multiples; the segment face draws it in real 7-segment shapes (`segmentsBadge`, `ampmStyle = "segments"`). Flip, Rings and text faces still use the clock font.
- Rings: the time stays centered, the mark hangs on its right shoulder, the time shrinks symmetrically (two-pass fit).
- Marker shrinks through five sizes before being hidden; the editor shows a chip on the preview when it is.
- `Behavior.keepCentered` (default on): elements on the left or right reserve room on both sides (rows above and below do not, since 4.2.4). Side battery is vertical (`Item.vertical`, `Item.px`).
- "Line art" face renamed Minimal (id stays `line-art`, variants Classic/Sparse); new options `outline`, `dialFill`, `markerOffset`.
- Editor: Reset this face, Customized label, wide-face hint (editor preview and Your widgets).

Gate: build passes; on a 12 hour clock check AM/PM on dot matrix, halftone digital, 7-segment (LCD and plain), flip, Rings; side battery stands up and the clock stays centered; Minimal outline/background/marker distance; AM/PM chip appears at tiny sizes.

## Milestone 4.2.3 (row spacing, My Looks, pixel shift)

- `StackedRows` places the hour and minute rows by the measured digit height with a fixed visible gap (`FaceOptions.rowGap`, 2 to 16% of the face height, slider on Halftone digital). The earlier fixed pull-in is gone. Unit test: `StackedRowsTest` (renderer has plain JVM tests now).
- AM/PM clearance: at least one face dot on dot faces (grid search keeps a one-cell border), `0.04 x` face size on margin and segment placement, `0.08 x` text size on Rings.
- `Behavior.pixelShift` ("off", "subtle", "normal"): the whole drawing is translated 1 or 2 dp, one of eight positions, changing every ten minutes (`ClockRenderer.pixelShift`).
- My Looks: `LookStore` keeps `looks.json` (name plus encoded theme, max 40). Saved from the Faces tab, listed on Home, applied to a widget from the look sheet or in the editor.
- Start from: a new widget (no theme file yet) opens `StartFromScreen` (default, copy of a widget, or a look) before the editor. "Duplicate" on a widget card stores a `PendingCopy` (valid for two minutes) and asks to pin a new widget, which then skips the screen.
- Widget names live in `WidgetNames` (SharedPreferences), cleared when the widget is deleted.
- The Box tab is now Backdrop. New launcher icon: a halftone dial with hands (generated vector).

Gate: build passes; Row spacing slider on Halftone digital with Bebas Neue, Oswald and Anton in a square widget (rows never touch); AM/PM clear of the digits on every face; Pixel shift on and the clock moves a hair after ten minutes; save a look, apply it from Home and from the Faces tab; add a new widget and see Start from; Duplicate and Rename on Your widgets; new icon.

## Milestone 4.2.4 (hint cards, Elements, looks cleanup)

- Keep centered now mirrors only the left/right reserve; rows above and below take only what they need (`InfoElements.place`).
- `ClockRenderer.Report` has `shrink` (share of clock width lost compared with no elements, measured on `textBounds` or dial diameter) and `costliest` (the element whose removal frees the most room, tested only when shrink is 10% or more). Wording lives in `HintWording` (renderer, unit tested).
- `ui/Hints.kt`: `Hint`, `HintCard` (icon top right, tap opens `HintSheet`), `previewHints` (hidden, AM/PM, tiny text, tall widget) shown under the preview and on Your widgets cards, `shrinkHint` shown at the top of the Elements tab. Notes become warnings at 40% shrink. Folding, tab dots, Fit better arrive in 4.2.5.
- The Extras tab is now Elements (tab title, card titles, README). Code names such as `ExtrasTab` are unchanged.
- Looks: `LookStore.findIdentical/uniqueName/update`, `SaveLookSheet` (already saved, update the look you started from, or save new), `LookManageSheet` (long press in the Faces tab).

Gate: build passes; add a battery on the left and a date below: the clock stays centered sideways and keeps its room vertically; with only a row below the clock fills the top; the Elements tab hint shows the percentage and changes when the widget size changes; hint cards open a sheet; Your widgets cards show the same cards; saving an identical look says so; clashing names get a number; long press renames and deletes looks.

## Milestone 4.2.5 (hint stack, tab dots, Fit better, Best place)

- `Hint` gained `title`, `tab` (`TAB_STYLE` / `TAB_ELEMENTS`) and `fix` (`HintFix(label, message, change)`). `HintStack(hints, dismissed, onFix, onDismiss, onRestore)` sorts warnings first, never folds them, shows at most two full cards (warnings plus notes), folds the other notes into a "N more notes" row, and opens one `HintSheet` over all active hints (Previous / Next). Home passes no callbacks, so it shows no fixes or dismiss links but does hide notes turned off in the editor.
- Dismissals: `HintPrefs` (SharedPreferences `hint_prefs`, key = widget id, cleared in `onDeleted`). Only `HintLevel.Note` can be dismissed. `EditorScreen` now takes `widgetId`.
- Tab dots: the editor builds `baseHints` (preview hints plus the shrink hint when it is noticeable) and dots a tab when a non-dismissed hint points at it. The calm "shares its space" note is added only while the Elements tab is open and has no dot.
- Fit better: `fitBetterFix` offers "move below the clock" (side elements) or "make smaller" (x0.8, min 3%), and only when `measure(after) < measure(before) - 0.02`. `measure` = hidden elements + AM/PM hidden + shrink from `ClockRenderer.report(..., findCostliest = false)` (the new flag skips the costly per-element pass). Applying a fix shows a snackbar with Undo; Undo is dropped as soon as the theme changes again.
- Best place: `bestSlotsFor` scores the four slots for the open element with `measure`, marks every slot within 0.005 of the lowest, and only when the best and worst differ by 0.03 or more.

## Milestone 4.2.6 (editor space, polish)

- Add an entry to `WhatsNew.entries` with every update; only the foundation exists (first-run init in `HalftoneApp`, `unseen`/`markSeen`), no UI yet.
- Editor scrolling (`EditorScreen`): one `ScrollState` per tab. A `LaunchedEffect(tab)` watches the scroll value with anchors and thresholds: the Faces tools row (`FacesBar`) hides after 24 dp down and returns after 12 dp up; the preview becomes a strip (`COMPACT_PREVIEW_DP`) after 48 dp down and returns at the top, after 96 dp up, or on a tap. A toggle is skipped when the viewport growth would clamp the scroll position (`maxValue` check) and the anchor is re-read 300 to 350 ms after a toggle, which prevents flicker loops. `PreviewPane` animates its height (`animateDpAsState`, `snap` when `ANIMATOR_DURATION_SCALE` is 0) and derives `progress` to fade the chips and size the widget image.
- Hints: `HintStack` can be controlled (`openId`/`onOpenId`) so the floating card and the strip badge open its sheet. `FloatingHint` shows a hint that is new (id + level not yet seen) when the list is scrolled away; it waits until no slider is being dragged (`LocalDragReporter`, set by `HSlider`) and for 900 ms, then stays 5 s. Inline cards are not hidden while dragging, because that would move the list under the finger.
- `SettingsCard(collapsible = true)` folds to its title (state per title via `rememberSaveable`); every card reports its offset to `LocalJumpTargets`, which feeds `JumpBar` (Style tab, shown from four cards).
- Text masks: `TextMask.build` keeps at least one empty cell between letters (`MIN_GAP_CELLS`, via `fitSpaced` and `Paint.letterSpacing`) and between stacked rows.
- 7-segment AM / PM: A or P from segments plus an M drawn as two uprights and two slanted strokes (`segmentsBadge`).
- Halftone analog: `FaceInfo.onSelect` and `Theme.default()` start with Sunflower, gradient 0.8 and fade 0.3 (new widgets and "Reset face" only; saved themes are untouched). Thumbnails use `ThemeEdits.fresh`.
- Elements tab: types the Rings face already writes (`lineAbove`, `lineBelow`) are left out of the Add list.


## Milestone 4.2.7 (fix-up before the corner tags)

- Editor: no scroll-driven resizing any more. `compactPreview` is a plain toggle saved in `editor_prefs` (`compact_preview`); the preview's corner holds the hint badge (compact only), the size button and a menu (`PreviewControl`, `DropdownMenu`) with Widget size and Backdrop. `FacesBar` scrolls with the Faces list. `previewHeightDp` is now `dh + 40` (176..330) because the chip row is gone.
- `HintSheet`: fixed-height text area (40% of the screen, scrolls) so the pager is always in the same place; Turn off this note is inside the scrolling text; "Close" replaces "Got it".
- `TextMask.build`: the inline colon is drawn as two circles (not the font's colon), and the minimum digit gap is 2 cells (1.5 on grids wider than 80 cells).
- `InfoElements`: `gridSpot` only accepts spots within about a third of the face from the chosen corner (otherwise `marginSpot`, then hidden). `segmentsBadge` draws the M from segments and has no ghost segments. `flipBadge` is smaller and sits in the free band; `FlipFace` makes the digits 6% shorter when an AM/PM marker is on.
- `WhatsNew`: entry 4.2.7.

## Milestone 4.2.8 (Style tab regrouped, fixes)

- `StyleTab`: cards are in a fixed order (Variant, Colors, face-specific digit/segment/ring cards, Dial, Hour markers, Hands, Dots, Fade out, Font, Time, AM / PM, Readability). Color rows live in the card of their part: `homeOf(role)` maps a `ColorRoleInfo` to a card name and `RoleRows(card)` draws the rows. A color whose card is not on the face stays in Colors (`shown` lists the cards that exist). New faces only need correct `colorRoles` labels; add a mapping line in `homeOf` for a new kind of part. Marker distance moved from Dial to Hour markers.
- `TextMask.build`: `tightestGap()` measures the smallest side gap of the digits 0-9; letter spacing only adds what is missing from `minGapCells` (2 cells, 1.5 on grids over 80 cells wide).
- `Report.smallestIsAmPm` separates the AM / PM marker from elements in the small-text hint (`tinyAmpm` on the Style tab, `tiny` on Elements).
- `HintStack(visibleFor = ...)`: cards are filtered per tab (warnings everywhere, notes on `hint.tab ?: 0`); the details sheet and the badge still use all active hints. The red AM / PM banner on the preview was removed because the same warning is a hint card.
- `PreviewPane`: hint badge top left, menu (⋮) above the size button on the right; the small preview is 104 dp.
- `RingFace.fadeArc`: the round head is clipped to the half beyond the arc end, so a see-through color is not drawn twice.
- `segmentsBadge`: A, P and M are drawn from `segBar` / `segPost` (the digits' pointed segments) with a gap of 22% of the thickness. No unlit segments on the badge.
