#!/usr/bin/env bash
# Ověří, že sestavené aplikace nesou verzi z version.properties (docs/21).
#
# Použití:
#   tools/release/check-version.sh                                   # jen version.properties a project.pbxproj
#   tools/release/check-version.sh --android androidApp/build/outputs/apk/release/output-metadata.json
#   tools/release/check-version.sh --ios build/xcode-dd/Build/Products/Debug-iphonesimulator/Pokladna.app
#     (po xcodebuild … -derivedDataPath build/xcode-dd, docs/11)
# Přepínače lze opakovat a kombinovat.
#
# Pravidla verze (stejná jako kořenový build.gradle.kts): soubor je přesně „MARKETING_VERSION=X.Y.Z“
# s volitelným LF na konci, X/Y/Z = 0–99 bez úvodních nul; versionCode = X*10000 + Y*100 + Z ≥ 1.
# Android: varianta debug může mít versionNameSuffix (porovná se prefix X.Y.Z), ostatní přesně.
# iOS: CFBundleShortVersionString i CFBundleVersion = X.Y.Z (CURRENT_PROJECT_VERSION = MARKETING_VERSION).
set -euo pipefail

root=$(cd "$(dirname "$0")/../.." && pwd)
fail=0
err() { echo "✖ $*" >&2; fail=1; }

# --- očekávaná verze ---
vfile="$root/version.properties"
[ -f "$vfile" ] || { echo "✖ Chybí $vfile" >&2; exit 1; }
content=$(cat "$vfile"; printf x)
content=${content%x}
re=$'^MARKETING_VERSION=(0|[1-9][0-9]?)\\.(0|[1-9][0-9]?)\\.(0|[1-9][0-9]?)\n?$'
if ! [[ $content =~ $re ]]; then
  echo "✖ Neplatný version.properties: čeká se přesně jeden řádek MARKETING_VERSION=X.Y.Z s LF" \
    "(X, Y, Z = 0–99 bez úvodních nul, bez přípon, mezer, komentářů a CRLF)." >&2
  exit 1
fi
major=${BASH_REMATCH[1]}
minor=${BASH_REMATCH[2]}
patch=${BASH_REMATCH[3]}
name="$major.$minor.$patch"
code=$((major * 10000 + minor * 100 + patch))
if [ "$code" -lt 1 ]; then
  echo "✖ Neplatný version.properties: 0.0.0 dává versionCode 0 (Android vyžaduje ≥ 1)." >&2
  exit 1
fi
echo "Očekávaná verze: $name (versionCode $code)"

# --- Xcode: pole Version/Build v project.pbxproj by přebila xcconfig ---
pbx="$root/iosApp/iosApp.xcodeproj/project.pbxproj"
if [ -f "$pbx" ] && grep -nE 'MARKETING_VERSION|CURRENT_PROJECT_VERSION' "$pbx" >&2; then
  err "project.pbxproj nastavuje MARKETING_VERSION/CURRENT_PROJECT_VERSION (pole Version/Build v Xcode)." \
    "Smaž je, verze se bere jen z version.properties přes Config.xcconfig."
fi

check_android() {
  local meta=$1 out
  [ -f "$meta" ] || { err "Android: soubor neexistuje: $meta"; return; }
  # python3 -I: izolovaný režim (nenačte moduly z aktuálního adresáře ani PYTHON* proměnné)
  if ! out=$(python3 -I - "$meta" "$name" "$code" <<'PY'
import json, sys
meta, name, code = sys.argv[1], sys.argv[2], int(sys.argv[3])
with open(meta, encoding="utf-8") as f:
    data = json.load(f)
variant = data.get("variantName", "?")
elements = data.get("elements") or []
if not elements:
    print(f"varianta {variant}: output-metadata.json neobsahuje žádný výstup")
    sys.exit(1)
bad = 0
for e in elements:
    vc, vn = e.get("versionCode"), str(e.get("versionName"))
    if variant == "debug":
        # budoucí versionNameSuffix (např. „0.1.0-debug“): prefix X.Y.Z, za ním nesmí být číslice
        ok_name = vn == name or (vn.startswith(name) and not vn[len(name)].isdigit())
    else:
        ok_name = vn == name
    status = "OK" if (vc == code and ok_name) else "NESOUHLASÍ"
    print(f"varianta {variant}: {e.get('outputFile')}: versionCode {vc}, versionName {vn} – {status}")
    if status != "OK":
        bad = 1
sys.exit(bad)
PY
  ); then
    err "Android ($meta): ${out:-chyba čtení}"
  else
    echo "Android: $out"
  fi
}

check_ios() {
  local app=$1 plist short build
  plist="$app/Info.plist"
  [ -f "$plist" ] || { err "iOS: Info.plist neexistuje: $plist"; return; }
  short=$(plutil -extract CFBundleShortVersionString raw -o - "$plist") || { err "iOS: chybí CFBundleShortVersionString"; return; }
  build=$(plutil -extract CFBundleVersion raw -o - "$plist") || { err "iOS: chybí CFBundleVersion"; return; }
  if [ "$short" = "$name" ] && [ "$build" = "$name" ]; then
    echo "iOS: $app: CFBundleShortVersionString $short, CFBundleVersion $build – OK"
  else
    err "iOS ($app): CFBundleShortVersionString $short, CFBundleVersion $build – čeká se $name u obou."
  fi
}

while [ $# -gt 0 ]; do
  case "$1" in
    --android) [ $# -ge 2 ] || { echo "✖ --android potřebuje cestu k output-metadata.json" >&2; exit 2; }
      check_android "$2"; shift 2 ;;
    --ios) [ $# -ge 2 ] || { echo "✖ --ios potřebuje cestu k .app" >&2; exit 2; }
      check_ios "$2"; shift 2 ;;
    -h|--help) sed -n '2,13p' "$0"; exit 0 ;;
    *) echo "✖ Neznámý argument: $1 (viz --help)" >&2; exit 2 ;;
  esac
done

if [ "$fail" -ne 0 ]; then
  echo "✖ Kontrola verze selhala." >&2
  exit 1
fi
echo "Kontrola verze: OK"
