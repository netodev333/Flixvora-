#!/usr/bin/env bash
# Builds the downloadable source archive: this repo + the optional reference trees.
#
# The reference trees are not part of this repository (they are large third-party
# dumps), so every one of them is optional: whatever is missing is simply skipped
# and the zip still builds from the app itself.
#
# Usage:
#   ./tools/build_source_archive.sh
#   REF_API=~/src/moviebox-api REF_V74=~/src/anyfilm ./tools/build_source_archive.sh
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"

# Optional reference trees. Point these at local checkouts if you have them.
: "${REF_API:=}"
: "${REF_V74:=}"
: "${REF_MBOX:=}"

VER=$(sed -n 's/^versionName=//p' "$ROOT/version.properties" | head -1)
VER=${VER:-dev}
NAME=Flixvora-Full-Source
STAGE=$(mktemp -d)/$NAME
OUT=$ROOT/dist/flixvora/$NAME-v$VER.zip

mkdir -p "$STAGE"/android-app "$STAGE"/reference
cp -a "$ROOT/app" "$ROOT/build.gradle.kts" "$ROOT/settings.gradle.kts" \
      "$ROOT/gradle.properties" "$ROOT/version.properties" "$ROOT/gradle" "$ROOT/gradlew" \
      "$STAGE"/android-app/
cp -a "$ROOT/bug-audit" "$ROOT/design-system-v2" "$ROOT/LICENSE" "$ROOT/README.md" \
      "$STAGE"/android-app/ 2>/dev/null || true

for pair in "$REF_API:moviebox-api" "$REF_V74:anyfilm-v7.4" "$REF_MBOX:moviebox-app"; do
  src=${pair%%:*}; dst=${pair##*:}
  if [ -n "$src" ] && [ -d "$src" ]; then
    cp -a "$src" "$STAGE"/reference/"$dst"
    echo "included reference: $dst"
  else
    echo "skipped reference:  $dst (not set or missing)"
  fi
done

mkdir -p "$ROOT/dist/flixvora"
( cd "$(dirname "$STAGE")" && zip -qr "$OUT" "$NAME" )
rm -rf "$(dirname "$STAGE")"

echo "Archive: $OUT"
ls -lh "$OUT"
