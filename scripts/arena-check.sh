#!/usr/bin/env bash
set -eu
pkg=com.sonharf.game.arena
mkdir -p arena-check
adb install -r Kelime-Tahti-Arena.apk
adb shell svc wifi disable
adb shell svc data disable
adb shell input keyevent 82
sleep 4
adb shell input keyevent KEYCODE_BACK
for stage in home-dark welcome-dark store-dark mascot-face controls-dark duel atelier siege hunt; do
    adb shell am force-stop "$pkg"
    adb logcat -c
    case "$stage" in
        *-dark|mascot-face) arg="--es review_stage $stage" ;;
        siege) arg="--ez walnut_ivory_board true" ;;
        *) arg="--es game_stage $stage" ;;
    esac
    adb shell am start -W -n "$pkg/com.sonharf.game.UiScreenshotActivity" $arg
    sleep 3
    focus=$(adb shell dumpsys window | grep 'mCurrentFocus' | head -1)
    echo "$stage $focus"
    if [[ "$focus" == *"Application Not Responding"* && "$focus" != *"$pkg"* ]]; then
        adb shell input keyevent KEYCODE_BACK
        sleep 2
    fi
    adb exec-out screencap -p > "arena-check/$stage.png"
    adb logcat -b crash -d > "arena-check/$stage.log"
    adb shell pidof "$pkg" || exit 1
done

python3 scripts/arena-play.py
