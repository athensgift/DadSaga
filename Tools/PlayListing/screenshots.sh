#!/bin/bash
# The Play listing's phone screenshots (docs/play/listing/README.md), from the debug build's demo family on spike36.
# Run from the repository root, in a shell that has sourced env.sh, with the debug build installed
# ((cd android && ./gradlew :app:installDebug -q)) and spike36 booted:
#   ANDROID_SERIAL=<spike36's serial, from adb devices> Tools/PlayListing/screenshots.sh [en-US] [el]
# It clears the app's data and draws the app at 1080 × 1920 (9:16) with a still status bar. At the end the window has
# its own size again, the app the system's language, the light appearance and no data, and the status bar is live. It finds what it taps by its text, so a
# changed label stops it with "not found".
set -euo pipefail

[ -n "${ANDROID_SERIAL:-}" ] || { echo "Set ANDROID_SERIAL to spike36's serial (adb devices)." >&2; exit 1; }
root="$(pwd)"
out="$root/docs/play/listing/screenshots"
work="$(mktemp -d)"
trap 'finish' EXIT

finish() {
    adb shell wm size reset
    adb shell cmd uimode night no >/dev/null
    adb shell am broadcast -a com.android.systemui.demo -e command exit >/dev/null
    adb shell cmd locale set-app-locales app.dadsaga
    adb shell pm clear app.dadsaga >/dev/null
    rm -rf "$work"
}

swiftc -O Tools/PlayListing/playlisting.swift -o "$work/playlisting"

dump() {
    adb shell uiautomator dump /sdcard/window.xml >/dev/null 2>&1
    adb shell cat /sdcard/window.xml
}

# The centre of the nth element whose text or description is $1, as "x y"; nothing if there is none.
find_element() {
    dump | python3 -c '
import re, sys, xml.etree.ElementTree as tree
label, nth = sys.argv[1], int(sys.argv[2])
hits = [n.get("bounds") for n in tree.fromstring(sys.stdin.read()).iter("node")
        if label in (n.get("text"), n.get("content-desc"))]
if len(hits) >= nth:
    x1, y1, x2, y2 = map(int, re.findall(r"\d+", hits[nth - 1]))
    print((x1 + x2) // 2, (y1 + y2) // 2)' "$1" "${2:-1}"
}

# Waits up to $2 seconds (default 10) for $1 to show.
wait_for() {
    local tries=$(( ${2:-10} * 2 )) at
    while [ $tries -gt 0 ]; do
        at="$(find_element "$1")"
        [ -n "$at" ] && return 0
        sleep 0.5
        tries=$((tries - 1))
    done
    echo "not found: $1" >&2
    exit 1
}

tap() {
    wait_for "$1" "${2:-10}"
    # shellcheck disable=SC2046
    adb shell input tap $(find_element "$1")
}

shot() {
    sleep 1.5
    adb exec-out screencap -p > "$work/shot.png"
    # Play takes JPEG or a PNG without alpha; the screen capture has an alpha channel.
    sips -s format jpeg -s formatOptions 92 "$work/shot.png" --out "$1" >/dev/null
}

still_status_bar() {
    adb shell settings put global sysui_demo_allowed 1
    local demo=(adb shell am broadcast -a com.android.systemui.demo -e command)
    "${demo[@]}" enter >/dev/null
    "${demo[@]}" clock -e hhmm 0941 >/dev/null
    "${demo[@]}" battery -e level 100 -e plugged false >/dev/null
    "${demo[@]}" network -e mobile hide -e wifi show -e level 4 >/dev/null
    "${demo[@]}" notifications -e visible false >/dev/null
}

take() {
    local locale="$1" lang nice quest close timeline film make pause position map settings add
    case "$locale" in
        en-US) lang=en nice="Nice" quest="Bath master" close="Close" timeline="Timeline" film="Make a film"
               make="Make the film" pause="Pause the film" position="Film position" map="Map" settings="Settings" ;;
        el) lang=el nice="Ωραία" quest="Ο Μάστορας του Μπάνιου" close="Κλείσιμο" timeline="Χρονολόγιο"
            film="Φτιάξε ταινία" make="Φτιάξε την ταινία" pause="Κάνε παύση στην ταινία" position="Θέση στην ταινία"
            map="Χάρτης" settings="Ρυθμίσεις" ;;
        *) echo "unknown locale $locale" >&2; exit 1 ;;
    esac
    # The launcher's dialog that places the widget speaks the system's language.
    add="Add to home screen"
    local dir="$out/$locale/phone-1080x1920"
    mkdir -p "$dir"
    rm -f "$dir"/*.jpg

    adb shell am force-stop app.dadsaga
    adb shell pm clear app.dadsaga >/dev/null
    adb shell cmd uimode night no >/dev/null
    adb shell cmd locale set-app-locales app.dadsaga --locales "$lang"
    adb shell am start -n app.dadsaga/.SampleFamilyActivity --es family demo --es lang "$lang" >/dev/null

    # Home: the title card he has already seen on iOS's demo is closed, then the top of the screen.
    wait_for "$settings" 20
    sleep 1
    adb shell input swipe 540 1400 540 500 300
    tap "$nice"
    adb shell input swipe 540 500 540 1600 300
    shot "$dir/01-home.jpg"

    adb shell input swipe 540 1400 540 500 300
    tap "$quest"
    wait_for "$close"
    shot "$dir/02-quest.jpg"
    tap "$close"

    tap "$timeline"
    shot "$dir/03-timeline.jpg"

    tap "$map"
    shot "$dir/04-map.jpg"

    # The film: Lena, the whole saga, vertical; paused on her first smile, a quarter of the way in.
    tap "$timeline"
    tap "$film"
    wait_for "$close"
    sleep 1
    adb shell input swipe 540 1500 540 600 300
    tap "$make"
    tap "$pause" 90
    local bounds
    bounds="$(dump | python3 -c '
import re, sys, xml.etree.ElementTree as tree
for n in tree.fromstring(sys.stdin.read()).iter("node"):
    if n.get("content-desc") == sys.argv[1]:
        x1, y1, x2, y2 = map(int, re.findall(r"\d+", n.get("bounds")))
        print(x1 + (x2 - x1) // 4, (y1 + y2) // 2)
        break' "$position")"
    # shellcheck disable=SC2086
    adb shell input tap $bounds
    shot "$dir/05-film.jpg"
    tap "$close"

    # The widget, placed by the debug build's tool, cut from the launcher and set on the listing's ground.
    adb shell am start -n app.dadsaga/.PinWidgetActivity >/dev/null
    tap "$add"
    sleep 2
    adb shell input keyevent KEYCODE_HOME
    sleep 2
    local widget
    widget="$(dump | python3 -c '
import re, sys, xml.etree.ElementTree as tree
for n in tree.fromstring(sys.stdin.read()).iter("node"):
    if n.get("class", "").endswith("AppWidgetHostView") and n.get("content-desc") == "DadSaga":
        print(",".join(re.findall(r"\d+", n.get("bounds"))))
        break')"
    [ -n "$widget" ] || { echo "not found: the widget" >&2; exit 1; }
    adb exec-out screencap -p > "$work/launcher.png"
    "$work/playlisting" widget "$work/launcher.png" "$widget" "$work/widget.png"
    sips -s format jpeg -s formatOptions 92 "$work/widget.png" --out "$dir/06-widget.jpg" >/dev/null

    adb shell am start -n app.dadsaga/.MainActivity >/dev/null
    tap "$settings"
    shot "$dir/07-settings.jpg"

    # Home again, dark.
    adb shell cmd uimode night yes >/dev/null
    adb shell am force-stop app.dadsaga
    adb shell am start -n app.dadsaga/.MainActivity >/dev/null
    wait_for "$settings"
    shot "$dir/08-home-dark.jpg"
}

adb shell wm size 1080x1920
still_status_bar
locales=("$@")
[ ${#locales[@]} -gt 0 ] || locales=(en-US el)
for locale in "${locales[@]}"; do take "$locale"; done
"$work/playlisting" feature "$out/../feature-graphic.png"
echo "Written to $out and docs/play/listing/feature-graphic.png"
