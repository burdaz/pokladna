#!/usr/bin/env bash
# Ověří iOS bundle ID podle konfigurace (docs/13 #3, #4; docs/21 kap. 6):
#   Release = cz.ok3nko.pokladna (konečné), Debug = cz.ok3nko.pokladna.debug (playground, vlastní
#   kontejner a Keychain – nikdy nevidí produkční DB).
# Čte jen nastavení buildu (xcodebuild -showBuildSettings), nic nesestavuje ani nepodepisuje.
#
# Použití: tools/release/check-bundle-id.sh
set -euo pipefail

root=$(cd "$(dirname "$0")/../.." && pwd)
release_id="cz.ok3nko.pokladna"
fail=0

check() {
  local config=$1 expected=$2 actual
  if ! actual=$(xcodebuild -project "$root/iosApp/iosApp.xcodeproj" -target iosApp \
      -configuration "$config" -sdk iphonesimulator -showBuildSettings -json 2>/dev/null |
    python3 -I -c '
import json, sys
targets = [e["buildSettings"] for e in json.load(sys.stdin)
           if e["buildSettings"].get("TARGET_NAME") == "iosApp"]
if len(targets) != 1:
    sys.exit("čeká se právě jeden target iosApp, nalezeno %d" % len(targets))
print(targets[0].get("PRODUCT_BUNDLE_IDENTIFIER", ""))
'); then
    echo "✖ $config: nelze přečíst nastavení buildu" >&2
    fail=1
    return
  fi
  if [ "$actual" = "$expected" ]; then
    echo "iOS $config: PRODUCT_BUNDLE_IDENTIFIER $actual – OK"
  else
    echo "✖ iOS $config: PRODUCT_BUNDLE_IDENTIFIER „${actual}“, čeká se „${expected}“." \
      "Bundle ID se nastavuje jen v iosApp/Configuration/Config.xcconfig (BUNDLE_ID, BUNDLE_ID_SUFFIX)." >&2
    fail=1
  fi
}

check Release "$release_id"
check Debug "$release_id.debug"

if [ "$fail" -ne 0 ]; then
  echo "✖ Kontrola bundle ID selhala." >&2
  exit 1
fi
echo "Kontrola bundle ID: OK"
