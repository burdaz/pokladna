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
# TestFlight (docs/54 kap. 5.1, 5.5, 10.3): v iosApp/ žádné *.entitlements ani CODE_SIGN_ENTITLEMENTS (App ID bez
# capabilities), zdrojový Info.plist bez UIFileSharingEnabled a LSSupportsOpeningDocumentsInPlace a
# s ITSAppUsesNonExemptEncryption = false, PrivacyInfo.xcprivacy podle allowlistu důvodů, Config.local.xcconfig
# (je-li) jen s TEAM_ID (Q9 A). Pravidla nad plisty jsou v kontrola_ios.py (i samotest).
# Čte jen nastavení projektu (xcodebuild -list / -showBuildSettings), nic nesestavuje ani nepodepisuje.
#
# Použití: tools/release/check-bundle-id.sh                 # projekt (i v CI)
#          tools/release/check-bundle-id.sh --ipa <soubor>  # exportovaný .ipa pro App Store Connect, jen lokálně
#          tools/release/check-bundle-id.sh --samotest      # pravidla nad falešnými daty
# --ipa: obsah ZIP (jediná Payload/*.app, bez vnořeného kódu), entitlements PŘESNĚ application-identifier,
# com.apple.developer.team-identifier, get-task-allow = false, beta-reports-active (allowlist mění jen autor),
# tým = TEAM_ID z Config.local.xcconfig, Info.plist balíku (ID, verze = version.properties, PokladnaSestavenoS),
# PrivacyInfo.xcprivacy v balíku shodný se zdrojem a jeho kategorie API = kategorie nalezené v binárce (importy
# a selektory ObjC včetně knihoven). Team ID se nevypisuje.
set -euo pipefail

root=$(cd "$(dirname "$0")/../.." && pwd)
proj="$root/iosApp/iosApp.xcodeproj"
release_id="cz.ok3nko.pokladna"
kontrola=(/usr/bin/python3 -I "$root/tools/release/kontrola_ios.py")
config_local="$root/iosApp/Configuration/Config.local.xcconfig"
privacy_zdroj="$root/iosApp/iosApp/PrivacyInfo.xcprivacy"
fail=0
errlog=$(mktemp "${TMPDIR:-/tmp}/check-bundle-id.XXXXXX")
tmpdir=""
trap 'rm -f "$errlog"; if [ -n "$tmpdir" ]; then rm -rf "$tmpdir"; fi' EXIT

case "${1:-}" in
  --samotest)
    [ $# -eq 1 ] || { echo "Použití: $0 [--ipa <soubor> | --samotest]" >&2; exit 2; }
    "${kontrola[@]}" samotest
    exit $?
    ;;
  --ipa)
    [ $# -eq 2 ] && [ -f "$2" ] || { echo "✖ --ipa čeká existující soubor .ipa" >&2; exit 2; }
    ipa=$2
    [ -f "$config_local" ] || { echo "✖ chybí $config_local (TEAM_ID, docs/54 Q9 A)" >&2; exit 2; }
    verze=$(sed -n 's/^MARKETING_VERSION=\([0-9.]*\)$/\1/p' "$root/version.properties")
    [ -n "$verze" ] || { echo "✖ version.properties bez MARKETING_VERSION" >&2; exit 2; }
    app=$("${kontrola[@]}" ipa-obsah "$ipa") || exit 1
    tmpdir=$(mktemp -d "${TMPDIR:-/tmp}/check-ipa.XXXXXX")
    # obsah ZIP už prošel kontrolou (bez odkazů, „..“ a absolutních cest); ditto zachová podpis balíku
    ditto -x -k "$ipa" "$tmpdir"
    bal="$tmpdir/Payload/$app"
    [ -d "$bal" ] && [ ! -L "$bal" ] || { echo "✖ $app není adresář" >&2; exit 1; }
    codesign --verify --deep --strict "$bal" 2>"$errlog" || { echo "✖ codesign --verify selhal:" >&2; cat "$errlog" >&2; exit 1; }
    codesign -d --entitlements - --xml "$bal" >"$tmpdir/ent.plist" 2>"$errlog" ||
      { echo "✖ codesign -d --entitlements selhal" >&2; exit 1; }
    "${kontrola[@]}" entitlements "$tmpdir/ent.plist" "$release_id" "$config_local" || fail=1
    "${kontrola[@]}" info-app "$bal/Info.plist" "$release_id" "$verze" || fail=1
    if [ -f "$bal/PrivacyInfo.xcprivacy" ] && cmp -s "$bal/PrivacyInfo.xcprivacy" "$privacy_zdroj"; then
      "${kontrola[@]}" privacy "$bal/PrivacyInfo.xcprivacy" || fail=1
      "${kontrola[@]}" api "$bal/Pokladna" "$bal/PrivacyInfo.xcprivacy" || fail=1
    else
      echo "✖ PrivacyInfo.xcprivacy v balíku chybí nebo se liší od iosApp/iosApp/PrivacyInfo.xcprivacy" >&2
      fail=1
    fi
    # symboly Kotlinu pro záznam pádu (docs/52 kap. 18 bod 5; STRIP_STYLE v Config.xcconfig)
    # a bez ladicích záznamů STABS s cestami z Macu (STRIP_STYLE = debugging). Výstup nm celý do souboru, ne přes
    # rouru do grep -q (pipefail + SIGPIPE by ohlásil chybu i u správné binárky).
    if xcrun nm -a "$bal/Pokladna" >"$tmpdir/nm.txt" 2>"$errlog"; then
      kfun=$(grep -c 'kfun:' "$tmpdir/nm.txt" || true)
      stabs=$(grep -cE ' (SO|OSO|SOL|BINCL) ' "$tmpdir/nm.txt" || true)
      if [ "$kfun" -eq 0 ]; then
        echo "✖ binárka bez symbolů kfun: (archiv odstranil symboly, záznam pádu by měl jen druh výjimky)" >&2
        fail=1
      fi
      if [ "$stabs" -ne 0 ]; then
        echo "✖ binárka má $stabs ladicích záznamů STABS s cestami z Macu (STRIP_STYLE[config=Release] = debugging)" >&2
        fail=1
      fi
    else
      echo "✖ nm nad binárkou selhal" >&2
      fail=1
    fi
    if LC_ALL=C grep -aq '/Users/' "$bal/Pokladna"; then
      echo "✖ binárka obsahuje cestu /Users/… (domovský adresář z Macu)" >&2
      fail=1
    fi
    if [ "$fail" -ne 0 ]; then
      echo "✖ Kontrola .ipa selhala – build nenahrávat." >&2
      exit 1
    fi
    echo "Kontrola .ipa ($app, $verze): OK"
    exit 0
    ;;
  "") ;;
  *)
    echo "Použití: $0 [--ipa <soubor> | --samotest]" >&2
    exit 2
    ;;
esac

# --- TestFlight: entitlements, Info.plist, manifest soukromí, lokální tým ---
ent=$(find "$root/iosApp" -name '*.entitlements' -not -path '*/build/*') || ent="(find selhal)"
if [ -n "$ent" ]; then
  echo "✖ v iosApp/ je soubor *.entitlements (App ID bez capabilities, docs/54 kap. 5.1):" >&2
  echo "$ent" >&2
  fail=1
fi
if grep -n 'CODE_SIGN_ENTITLEMENTS' "$proj/project.pbxproj" >&2; then
  echo "✖ project.pbxproj nastavuje CODE_SIGN_ENTITLEMENTS (docs/54 kap. 5.1)." >&2
  fail=1
fi
"${kontrola[@]}" info-zdroj "$root/iosApp/iosApp/Info.plist" || fail=1
if [ -f "$privacy_zdroj" ]; then
  "${kontrola[@]}" privacy "$privacy_zdroj" || fail=1
else
  echo "✖ chybí iosApp/iosApp/PrivacyInfo.xcprivacy (docs/54 kap. 5.5 bod 5)" >&2
  fail=1
fi
if [ -f "$config_local" ]; then
  "${kontrola[@]}" config-local "$config_local" || fail=1
fi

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
# vypisují se jen čísla řádků: hodnota by byla Team ID (i ve veřejném logu CI)
if radky=$(grep -n 'DEVELOPMENT_TEAM' "$pbx" | grep -v 'DEVELOPMENT_TEAM = "${TEAM_ID}";' | cut -d: -f1) &&
  [ -n "$radky" ]; then
  echo "✖ project.pbxproj nastavuje DEVELOPMENT_TEAM napevno (Team v Signing & Capabilities), řádky:" $radky "." \
    "Tým patří jen do TEAM_ID v iosApp/Configuration/Config.local.xcconfig." >&2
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
print(s.get("PRODUCT_BUNDLE_IDENTIFIER", ""), s.get("KOTLIN_FRAMEWORK_BUILD_TYPE", "-"),
      "-" if not s.get("CODE_SIGN_ENTITLEMENTS") else "nastaveno")
'); then
    xcb_fail "$config/$sdk"
    return
  fi
  local actual kfbt csent
  read -r actual kfbt csent <<<"$out"
  if [ "$csent" != "-" ]; then
    echo "✖ iOS $config ($sdk): CODE_SIGN_ENTITLEMENTS je nastavené (App ID bez capabilities, docs/54 kap. 5.1)." >&2
    fail=1
  fi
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
