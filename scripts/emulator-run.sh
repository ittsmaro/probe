#!/usr/bin/env bash
# Drives the installed Probe APK on the emulator and keeps the evidence.
#
# Everything lives in this one file because android-emulator-runner runs each line of its `script:`
# block in a separate shell: variables and functions do not survive from one line to the next.
#
# It exits non-zero only when the app actually fails - a crash, a missing screen, a control that does
# nothing. A screenshot that returns an odd code is not a failure.

set -uo pipefail

APK_DIR="${1:-apk}"
OUT="artifacts"
PKG="maro.probe"
ACTIVITY="$PKG/.MainActivity"
FAILED=0

mkdir -p "$OUT"

log() { echo "[run] $*"; }
fail() { echo "[run] FAIL: $*"; FAILED=1; }

APK=$(ls "$APK_DIR"/*.apk 2>/dev/null | head -1 || true)
if [ -z "$APK" ]; then
  echo "[run] FAIL: no APK to install in $APK_DIR"
  exit 2
fi
log "installing $APK"
adb install -r "$APK" > "$OUT/install.txt" 2>&1
if ! grep -q "Success" "$OUT/install.txt"; then
  fail "install did not succeed"
  cat "$OUT/install.txt"
  exit 2
fi

shot() { adb shell screencap -p "/sdcard/$1.png" >/dev/null 2>&1; adb pull "/sdcard/$1.png" "$OUT/" >/dev/null 2>&1 || true; }
dump() { adb shell uiautomator dump "/sdcard/$1.xml" >/dev/null 2>&1; adb pull "/sdcard/$1.xml" "$OUT/" >/dev/null 2>&1 || true; }

# Prints "x y" for the centre of the first node whose content description contains $1, then the
# first whose text does. The app draws its labels on a canvas, so the content description is the
# only label uiautomator can see for most controls.
point_for() {
  python3 - "$1" "$OUT/tap.xml" <<'PY'
import re, sys
want = sys.argv[1]
try:
    xml = open(sys.argv[2], encoding='utf-8', errors='ignore').read()
except OSError:
    sys.exit(1)
def bounds_of(node):
    bounds = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', node)
    return tuple(map(int, bounds.groups())) if bounds else None

def field(node, name):
    hit = re.search(name + r'="([^"]*)"', node)
    return hit.group(1) if hit else ''

nodes = re.findall(r'<node[^>]*>', xml)
for want_field in ('content-desc', 'text'):
    for node in nodes:
        if want.lower() in field(node, want_field).lower():
            box = bounds_of(node)
            if box:
                x1, y1, x2, y2 = box
                print((x1 + x2) // 2, (y1 + y2) // 2)
                sys.exit(0)
sys.exit(1)
PY
}

has_text() {
  dump probe
  point_for "$1" >/dev/null 2>&1
}

tap_text() {
  dump tap
  local xy
  xy=$(point_for "$1") || return 1
  # shellcheck disable=SC2086
  adb shell input tap $xy
  sleep 2
  return 0
}

# The gear is drawn inside the bar, so it is found from the bar's bounds: the control sits at the
# trailing edge of the reading direction.
tap_gear() {
  dump tap
  local xy
  xy=$(python3 - "$OUT/tap.xml" <<'PY'
import re, sys
xml = open(sys.argv[1], encoding='utf-8', errors='ignore').read()
bar = None
for node in re.findall(r'<node[^>]*>', xml):
    desc = re.search(r'content-desc="([^"]*)"', node)
    if desc and desc.group(1).strip():
        bounds = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', node)
        if bounds and int(bounds.group(2)) < 200:
            bar = tuple(map(int, bounds.groups()))
            break
if not bar:
    sys.exit(1)
x1, y1, x2, y2 = bar
print(x2 - 60, (y1 + y2) // 2)
PY
) || return 1
  # shellcheck disable=SC2086
  adb shell input tap $xy
  sleep 2
  return 0
}

# --- launch -----------------------------------------------------------------
adb logcat -c
adb shell am start -n "$ACTIVITY" > "$OUT/start.txt" 2>&1
sleep 8
shot 01-idle
dump 01-idle
adb logcat -d > "$OUT/logcat-launch.txt"
if grep -q "FATAL EXCEPTION" "$OUT/logcat-launch.txt"; then
  fail "the app crashed on launch"
  grep -A 20 "FATAL EXCEPTION" "$OUT/logcat-launch.txt" | head -40
fi
if ! grep -q "maro.probe" "$OUT/01-idle.xml" 2>/dev/null; then
  fail "the idle screen is not on screen"
fi

# --- settings ---------------------------------------------------------------
if tap_gear; then
  sleep 1
  shot 02-settings
  dump 02-settings
  # Visibility is not enough: the screen shipped once with an empty body because it was shown
  # without being bound. A bound screen carries at least six labelled rows.
  LABELLED=$(python3 - "$OUT/02-settings.xml" <<'K7RD'
import re, sys
xml = open(sys.argv[1], encoding='utf-8', errors='ignore').read()
print(sum(1 for n in re.findall(r'<node[^>]*>', xml)
          if (re.search(r'content-desc="([^"]*)"', n) or [None, ''])[1].strip()))
K7RD
)
  log "settings nodes with a label: $LABELLED"
  if grep -qi "language\|اللغة" "$OUT/02-settings.xml" 2>/dev/null && [ "${LABELLED:-0}" -ge 6 ]; then
    log "settings opened and filled"
  else
    fail "the gear opened an empty settings screen (labelled nodes: ${LABELLED:-0})"
  fi
  adb shell input keyevent 4
  sleep 2
  shot 03-back-on-idle
else
  fail "the settings control could not be found on the bar"
fi

# --- a real probe -----------------------------------------------------------
if tap_text "Link to a media file" || tap_text "رابط ملف وسائط"; then
  adb shell input text "https://download.samplelib.com/mp4/sample-5s.mp4"
  adb shell input keyevent 111
  sleep 1
else
  fail "the link field could not be found"
fi
if tap_text "Inspect" || tap_text "افحص"; then
  log "inspect pressed"
else
  fail "the inspect button could not be found"
fi

REACHED=0
for _ in $(seq 1 12); do
  sleep 5
  dump 04-result
  if has_text "Copy summary" || has_text "انسخ الملخص" || has_text "Codec" || has_text "الترميز"; then
    REACHED=1
    break
  fi
done
shot 04-result
if [ "$REACHED" = "1" ]; then
  log "the result arrived"
else
  fail "no result reached the screen within a minute"
fi

# --- the three actions ------------------------------------------------------
if tap_text "Copy summary" || tap_text "انسخ الملخص"; then log "copy summary pressed"; else fail "copy summary not found"; fi
shot 05-after-copy-summary
if tap_text "Copy link" || tap_text "انسخ الرابط"; then log "copy link pressed"; else fail "copy link not found"; fi
if tap_text "Download JSON" || tap_text "نزّل JSON"; then log "download json pressed"; else fail "download json not found"; fi
sleep 2
shot 06-after-download-json
adb shell input keyevent 4
sleep 1
shot 07-after-back-from-picker

# --- back to idle -----------------------------------------------------------
adb shell input keyevent 4
sleep 2
shot 08-back-on-idle-again
dump 08-back-on-idle-again

adb logcat -d > "$OUT/logcat-full.txt"
if grep -qE "FATAL EXCEPTION|ANR in maro.probe" "$OUT/logcat-full.txt"; then
  fail "the app crashed or stopped responding during the run"
  grep -A 20 -E "FATAL EXCEPTION|ANR in" "$OUT/logcat-full.txt" | head -40
fi

log "screenshots: $(ls "$OUT"/*.png 2>/dev/null | wc -l), failures: $FAILED"
exit "$FAILED"
