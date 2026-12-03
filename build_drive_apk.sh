#!/bin/sh
# Rebuilds the legacy /flixvora-drive/ channel (the pre-rebuild v7.x lineage).
#
# Usage: SRC=/path/to/AnyFilm-main [DIST=/path/to/out] ./build_drive_apk.sh [versionName] [versionCode]
#
# This script used to hardcode /workspace/... paths from the machine that
# produced v7.x, so it failed on any other checkout. Source tree, output folder,
# JDK and Android SDK now come from the environment.
#
# The APK must be signed with the same key as the published build. Signing with a
# different key makes Android reject the install over an existing copy
# (INSTALL_FAILED_UPDATE_INCOMPATIBLE), which the user can only fix by
# uninstalling.
set -e

if [ -z "${SRC:-}" ]; then
  echo "SRC is not set. Point it at the AnyFilm-main checkout, e.g.:" >&2
  echo "  SRC=~/src/AnyFilm-main ./build_drive_apk.sh 7.4 23" >&2
  exit 2
fi

: "${DIST:=dist/flixvora-drive}"
: "${JAVA_HOME:=/usr/lib/jvm/java-21-openjdk-amd64}"
: "${ANDROID_HOME:?set ANDROID_HOME to your Android SDK}"

NAME=${1:-7.4}
CODE=${2:-23}

export JAVA_HOME
export ANDROID_HOME
export PATH="$JAVA_HOME/bin:$PATH"

cd "$SRC"
./gradlew :app:assembleRelease

APK="$SRC/app/build/outputs/apk/release/app-release.apk"
SHA=$(sha256sum "$APK" | cut -d' ' -f1)
SIZE=$(stat -c%s "$APK")

mkdir -p "$DIST"
cp "$APK" "$DIST/Flixvora.apk"

python3 - "$DIST" "$NAME" "$CODE" "$SHA" "$SIZE" <<'PY'
import json, sys
dist, name, code, sha, size = sys.argv[1:6]
p = f"{dist}/version.json"
d = json.load(open(p))
d.update(versionName=name, versionCode=int(code), sha256=sha, size=int(size))
json.dump(d, open(p, "w"), indent=2, ensure_ascii=False)
PY

echo "Published $NAME ($CODE) sha256=$SHA"
