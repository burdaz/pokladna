#!/usr/bin/env bash
# Ověří iOS bundle ID podle konfigurace (docs/13 #3, #4; docs/21 kap. 6):
#   Release = cz.ok3nko.pokladna (konečné), Debug = cz.ok3nko.pokladna.debug (playground, vlastní
#   kontejner a Keychain – nikdy nevidí produkční DB).
# Dále: projekt má právě konfigurace Debug a Release (přípona se řídí názvem konfigurace, typ Kotlin
# binárky – playground/produkce – také; jiná konfigurace by je mohla rozpojit), KOTLIN_FRAMEWORK_BUILD_TYPE
# není nastavené (KGP bere typ frameworku nejdřív z CONFIGURATION, KFBT jen jako zálohu, když konfigurace není
# Debug ani Release – kontrola zůstává jako neškodná; skutečné cesty k rozpojení, Gradle property přepisující
# vstup z Xcode a -g, hlídá tools/ci/kontrola-prostredi.sh P6 a za běhu pojistka, docs/27) a pbxproj nemá tým napevno
# (DEVELOPMENT_TEAM jen "${TEAM_ID}" z Config.xcconfig).
# Čte jen nastavení projektu (xcodebuild -list / -showBuildSettings), nic nesestavuje ani nepodepisuje.
#
# Použití: tools/release/check-bundle-id.sh
set -euo pipefail

root=$(cd "$(dirname "$0")/../.." && pwd)
proj="$root/iosApp/iosApp.xcodeproj"
release_id="cz.ok3nko.pokladna"
fail=0
errlog=$(mktemp "${TMPDIR:-/tmp}/check-bundle-id.XXXXXX")
trap 'rm -f "$errlog"' EXIT

xcb_fail() {
  echo "✖ $1: xcodebuild selhal:" >&2
  tail -20 "$errlog" >&2
  fail=1
}

# --- konfigurace: přesně {Debug, Release} ---
if configs=$(xcodebuild -project "$proj" -list -json 2>"$errlog" |
  python3 -I -c 'import json, sys; print(" ".join(sorted(json.load(sys.stdin)["project"]["configurations"])))'); then
  if [ "$configs" = "Debug Release" ]; then
    echo "iOS konfigurace: $configs – OK"
  else
    echo "✖ iOS konfigurace: „${configs}“, čeká se přesně „Debug Release“ (docs/21 kap. 6)." >&2
    fail=1
  fi
else
  xcb_fail "xcodebuild -list"
fi

# --- tým jen z Config.xcconfig ---
pbx="$proj/project.pbxproj"
if grep -n 'DEVELOPMENT_TEAM' "$pbx" | grep -v 'DEVELOPMENT_TEAM = "${TEAM_ID}";' >&2; then
  echo "✖ project.pbxproj nastavuje DEVELOPMENT_TEAM napevno (Team v Signing & Capabilities)." \
    "Tým patří jen do TEAM_ID v iosApp/Configuration/Config.xcconfig." >&2
  fail=1
fi

check() {
  local config=$1 sdk=$2 expected=$3 out
  if ! out=$(xcodebuild -project "$proj" -target iosApp -configuration "$config" -sdk "$sdk" \
      -showBuildSettings -json 2>"$errlog" |
    python3 -I -c '
import json, sys
targets = [e["buildSettings"] for e in json.load(sys.stdin)
           if e["buildSettings"].get("TARGET_NAME") == "iosApp"]
if len(targets) != 1:
    sys.exit("čeká se právě jeden target iosApp, nalezeno %d" % len(targets))
s = targets[0]
print(s.get("PRODUCT_BUNDLE_IDENTIFIER", ""), s.get("KOTLIN_FRAMEWORK_BUILD_TYPE", "-"))
'); then
    xcb_fail "$config/$sdk"
    return
  fi
  local actual=${out% *} kfbt=${out##* }
  if [ "$actual" = "$expected" ]; then
    echo "iOS $config ($sdk): PRODUCT_BUNDLE_IDENTIFIER $actual – OK"
  else
    echo "✖ iOS $config ($sdk): PRODUCT_BUNDLE_IDENTIFIER „${actual}“, čeká se „${expected}“." \
      "Bundle ID se nastavuje jen v iosApp/Configuration/Config.xcconfig (BUNDLE_ID, BUNDLE_ID_SUFFIX)." >&2
    fail=1
  fi
  if [ "$kfbt" != "-" ]; then
    echo "✖ iOS $config ($sdk): KOTLIN_FRAMEWORK_BUILD_TYPE=${kfbt} – typ Kotlin binárky se musí řídit" \
      "konfigurací (debug = playground, release = produkce), jinak se rozejde s bundle ID." >&2
    fail=1
  fi
}

for sdk in iphoneos iphonesimulator; do
  check Release "$sdk" "$release_id"
  check Debug "$sdk" "$release_id.debug"
done

if [ "$fail" -ne 0 ]; then
  echo "✖ Kontrola bundle ID selhala." >&2
  exit 1
fi
echo "Kontrola bundle ID: OK"
