#!/usr/bin/env bash
# Renders the store screenshots from the Compose previews (Store* in ShellScreenshots.kt)
# and copies them into the fastlane metadata that `supply` uploads to Google Play.
# Run from the repository root. Pass --no-render to copy the committed references as they are.
set -euo pipefail

ref=app/src/screenshotTestDebug/reference/com/doubleangels/nextdnsmanagement/shell/ShellScreenshotsKt
out=fastlane/metadata/android/en-US/images

if [[ "${1:-}" != "--no-render" ]]; then
  ./gradlew :app:updateDebugScreenshotTest
fi

copy() { # $1 preview name prefix, $2 target file
  local src
  src=$(ls "$ref/$1"_*_0.png 2>/dev/null | head -n 1)
  [[ -n "$src" ]] || { echo "missing preview $1" >&2; exit 1; }
  cp "$src" "$2"
}

rm -rf "$out/phoneScreenshots" "$out/sevenInchScreenshots" "$out/tenInchScreenshots"
mkdir -p "$out/phoneScreenshots" "$out/tenInchScreenshots"

i=1
for name in Store1Overview Store2Logs Store3Lists Store4Setup Store5Security Store6Parental Store7Privacy Store8Accounts; do
  copy "$name" "$out/phoneScreenshots/$i.png"; i=$((i + 1))
done
i=1
for name in StoreTablet1Overview StoreTablet2Setup StoreTablet3Security; do
  copy "$name" "$out/tenInchScreenshots/$i.png"; i=$((i + 1))
done
echo "Store screenshots copied to $out"
