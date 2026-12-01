#!/usr/bin/env bash
# Writes dist/flixvora/.well-known/assetlinks.json for https://flixvora.app app links.
# Serve the output at https://flixvora.app/.well-known/assetlinks.json; without it
# Android 12+ sends every https://flixvora.app/?title=... share link to the browser.
#
# Usage: tools/assetlinks.sh [keystore] [alias] [storepass]
# Defaults to the release key from key.properties plus the local debug key.
set -u

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
OUT="$ROOT/dist/flixvora/.well-known/assetlinks.json"
KEYTOOL="${JAVA_HOME:-}/bin/keytool"
[ -x "$KEYTOOL" ] || KEYTOOL="keytool"

fingerprint() {
  local store="$1" alias="$2" pass="$3"
  [ -f "$store" ] || return 1
  "$KEYTOOL" -list -v -keystore "$store" -alias "$alias" -storepass "$pass" 2>/dev/null \
    | sed -n 's/^[[:space:]]*SHA256: //p' | head -1
}

prints=()

if [ "$#" -ge 1 ]; then
  fp="$(fingerprint "$1" "${2:-androiddebugkey}" "${3:-android}")"
  [ -n "$fp" ] && prints+=("$fp")
else
  if [ -f "$ROOT/key.properties" ]; then
    store="$(sed -n 's/^storeFile=//p' "$ROOT/key.properties" | tr -d '\r')"
    alias="$(sed -n 's/^keyAlias=//p' "$ROOT/key.properties" | tr -d '\r')"
    pass="$(sed -n 's/^storePassword=//p' "$ROOT/key.properties" | tr -d '\r')"
    case "$store" in /*) ;; *) store="$ROOT/$store" ;; esac
    fp="$(fingerprint "$store" "$alias" "$pass")"
    [ -n "$fp" ] && prints+=("$fp")
  fi
  fp="$(fingerprint "${ANDROID_DEBUG_KEYSTORE:-$HOME/.android/debug.keystore}" androiddebugkey android)"
  [ -n "$fp" ] && prints+=("$fp")
fi

if [ "${#prints[@]}" -eq 0 ]; then
  echo "no keystore fingerprints found; pass a keystore, alias and password" >&2
  exit 1
fi

mkdir -p "$(dirname "$OUT")"
{
  printf '[\n  {\n    "relation": ["delegate_permission/common.handle_all_urls"],\n'
  printf '    "target": {\n      "namespace": "android_app",\n      "package_name": "com.flixvora.app",\n'
  printf '      "sha256_cert_fingerprints": [\n'
  for i in "${!prints[@]}"; do
    sep=","
    [ "$i" -eq $((${#prints[@]} - 1)) ] && sep=""
    printf '        "%s"%s\n' "${prints[$i]}" "$sep"
  done
  printf '      ]\n    }\n  }\n]\n'
} > "$OUT"

echo "wrote $OUT"
echo "serve it at https://flixvora.app/.well-known/assetlinks.json (content-type application/json)"
