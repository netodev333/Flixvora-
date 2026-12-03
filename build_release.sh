#!/usr/bin/env bash
# Local Flixvora release build. No GitHub, no CI, no network upload.
# Signs with release-key.jks (alias flixvora) via key.properties.
set -euo pipefail

export JAVA_HOME="${JAVA_HOME:-/usr/lib/jvm/java-21-openjdk-amd64}"
export PATH="$JAVA_HOME/bin:$PATH"
export ANDROID_HOME="${ANDROID_HOME:-$HOME/Android/Sdk}"
export ANDROID_SDK_ROOT="$ANDROID_HOME"

cd "$(dirname "$0")"

# The in-app updater polls this endpoint. No sandbox host is baked in any more:
# pass the endpoint you actually serve, or the build keeps the GitHub default from
# app/build.gradle.kts.
if [ -n "${UPDATE_URL:-}" ]; then
  MANIFEST_ARG=(-PupdateManifestUrl="$UPDATE_URL")
else
  MANIFEST_ARG=()
fi

./gradlew :app:assembleRelease "${MANIFEST_ARG[@]}" "$@"

APK="app/build/outputs/apk/release/app-release.apk"
echo
echo "Built: $APK"
sha256sum "$APK"
