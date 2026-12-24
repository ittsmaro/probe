# Probe

Probe reads a video, audio or image file and shows you everything inside it: the codec, the exact
frame rate, the pixel aspect ratio, every stream's full ffprobe output, and the raw JSON behind it.
Paste a link, get the whole file's anatomy.

It is a small Android app for one job, built around the Shotstack probe API.

<p align="center">
  <img src="docs/screenshots/01-idle-dark-ar.png" width="24%" alt="Idle screen, Arabic, dark">
  <img src="docs/screenshots/02-idle-light-en.png" width="24%" alt="Idle screen, English, light">
  <img src="docs/screenshots/03-result-dark-ar.png" width="24%" alt="Result screen, Arabic, dark">
  <img src="docs/screenshots/04-result-light-en.png" width="24%" alt="Result screen, English, light">
</p>
<p align="center">
  <img src="docs/screenshots/05-result-dark-en.png" width="24%" alt="Result screen, English, dark">
  <img src="docs/screenshots/06-result-light-ar.png" width="24%" alt="Result screen, Arabic, light">
  <img src="docs/screenshots/07-settings-dark-ar.png" width="24%" alt="Settings, Arabic, dark">
  <img src="docs/screenshots/08-settings-light-en.png" width="24%" alt="Settings, English, light">
</p>
<p align="center">
  <img src="docs/screenshots/09-sheet-dark-ar.png" width="32%" alt="Error sheet, Arabic, dark">
  <img src="docs/screenshots/10-sheet-light-en.png" width="32%" alt="Error sheet, English, light">
</p>

## Download

The latest signed APK is on the [releases page](../../releases/latest). Android 10 (API 29) or newer.

## What it does

- Reads the container, every video and audio stream, and every chapter from one public link.
- Six summary tiles: resolution, frame rate, duration, bit rate, audio, file size.
- A timeline of the streams against the file's duration.
- Numbered sections with the fields that matter first and everything else one tap away, including
  the complete ffprobe output and the raw JSON.
- Copy a plain-text summary, copy the link, or save the JSON to a file.
- Arabic and English, with the whole layout mirrored, including the timeline.
- Light and dark, following the system setting.
- Your own Shotstack key if you want one; the app carries a built-in key so it works out of the box.

## Design approach

The interface is not built from the Android widget toolkit. Every list row, tile, section, header and
sheet is a single custom `View` that paints itself in `onDraw`: no child hierarchy per row, no layout
inflation, text measured once and cached on the model, no allocations while drawing, paints, paths and
rectangles reused. That is what keeps a long report scrolling smoothly on a cheap phone.

The look is derived rather than copied. A palette is generated from one accent colour: hues rotate
within a 30° band, saturation and value scale by a ratio taken from the accent, and a perceived
brightness guard keeps every text colour readable. The dark palette is written by hand, not inverted,
with pure black behind the list. Type is one 16dp base with every secondary size computed from it,
one weight scale, a 70dp row and an 8dp grid.

Motion is one set of curves: a standard cubic-bezier for state changes, ease-out-quint for entrances,
decelerate for navigation, and a 250ms curve for list items. Screen pushes fade and slide the incoming
screen 48dp while the outgoing one leaves the other way. Gesture thresholds are in centimetres, so a
swipe means the same distance on every phone, and the haptic fires before the commit, not after.

The bar is glass: whatever scrolls behind it is captured, downscaled to a fifteenth, blurred on a
background thread and drawn back upscaled from a cached bitmap. That bitmap path runs on every
supported version, Android 10 included; the RenderEffect and RuntimeShader paths are marked in the
code but not wired yet, so one path is what actually runs today. The capture is the bar's height
only, so the cost per scroll frame is one extra draw of the visible content into a 72dp strip, and
the blur itself never runs on the main thread.

A bitmask switch turns blur, animated transitions, particles and autoplay on and off, and the battery
preset clears the mask, which leaves a flat bar, instant screen changes, no burst and a timeline that
is simply drawn rather than filling in.

The app is online only: it sends the link to Shotstack, which runs ffprobe on it and returns the
result. Nothing is cached and nothing is read locally.

## Tech stack

- Java, no Kotlin, no Compose, no layout XML for any screen.
- Android SDK 34, `minSdk` 29, no UI libraries beyond the platform.
- `HttpURLConnection` and `org.json` for the API, a hand-written parser for the ffprobe payload.
- JUnit for the data tests, Paparazzi (layoutlib) for the rendered screenshots above.
- IBM Plex Sans Arabic, bundled with the app.

## Build

You need JDK 17 and an Android SDK with platform 34.

```bash
export SHOTSTACK_API_KEY=your-key-here      # or put it in probe.properties
./gradlew :app:assembleRelease
```

`probe.properties.example` shows the shape of the local file. Both the environment variable and that
file are read at build time and baked into `BuildConfig`; the key never appears in the source tree,
and `probe.properties` is git-ignored.

Run the tests:

```bash
./gradlew :app:testReleaseUnitTest          # data path
./gradlew :app:recordPaparazziRelease       # renders the screenshots into app/build/reports
```

## A note on testing

The data path is covered by 27 JVM tests and the screens are rendered through layoutlib, which is
how the images above were made. The release APK itself has **not** been run on a device or an
emulator: it was built on a machine without hardware virtualisation. Installing it and probing a
file is the first thing worth doing before trusting it.

## Licence

MIT. See [LICENSE](LICENSE).
