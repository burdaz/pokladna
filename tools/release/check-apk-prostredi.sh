#!/usr/bin/env bash
# Kontrola artefaktu Android (docs/27 kap. 4.4): typ sestavení v APK odpovídá ID aplikace, jinak by
# runtime pojistka prostředí aplikaci zablokovala (falešná blokace v produkci).
#   --release: package name='cz.ok3nko.pokladna', BEZ application-debuggable
#   --debug:   package name='cz.ok3nko.pokladna.debug', S application-debuggable
# Manifest čte `aapt2 dump badging`: aapt2 z proměnné AAPT2, jinak nejnovější
# $ANDROID_HOME (nebo $ANDROID_SDK_ROOT)/build-tools/*/aapt2, jinak aapt2 v PATH.
# CI ji spouští na nepodepsaných APK; před nahráním ji spustit i na podepsaném artefaktu (docs/21).
# AAB (bundletool dump manifest) zatím nepodporuje – otevřená položka docs/27.
# Exit: 0 = v pořádku, 1 = nesoulad, 2 = chyba (chybí aapt2 nebo APK, nečitelný výstup, špatné argumenty).
#
# Použití:
#   tools/release/check-apk-prostredi.sh --release <apk> [--debug <apk>]   # přepínače lze opakovat
#   tools/release/check-apk-prostredi.sh --samotest                         # logika nad falešným aapt2
set -euo pipefail

ID_PRODUKCE="cz.ok3nko.pokladna"
ID_LADICI="$ID_PRODUKCE.debug"

chyba() { echo "check-apk-prostredi: $*" >&2; exit 2; }

najdi_aapt2() {
  if [ -n "${AAPT2:-}" ]; then
    printf '%s' "$AAPT2"
    return
  fi
  local sdk=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}} posledni=""
  if [ -n "$sdk" ] && [ -d "$sdk/build-tools" ]; then
    posledni=$(find "$sdk/build-tools" -mindepth 2 -maxdepth 2 -name aapt2 -type f 2>/dev/null | sort -V | tail -1)
  fi
  if [ -n "$posledni" ]; then
    printf '%s' "$posledni"
  elif command -v aapt2 >/dev/null 2>&1; then
    command -v aapt2
  fi
}

# zkontroluj <debug|release> <apk>; vrací 0 = OK, 1 = nesoulad (chyby → exit 2)
zkontroluj() {
  local typ=$1 apk=$2 vystup nazev pocet ladici ocek_id ocek_ladici
  [ -f "$apk" ] || chyba "APK neexistuje: $apk"
  vystup=$("$aapt2" dump badging "$apk" 2>/dev/null) || chyba "aapt2 dump badging selhal: $apk"
  nazev=$(printf '%s\n' "$vystup" | sed -n -E "s/^package: name='([^']*)'.*/\\1/p")
  pocet=$(printf '%s' "$nazev" | grep -c . || true)
  [ "$pocet" -eq 1 ] || chyba "nečitelný výstup aapt2 (řádků package: name=… $pocet): $apk"
  if printf '%s\n' "$vystup" | grep -q -x 'application-debuggable'; then ladici=ano; else ladici=ne; fi
  if [ "$typ" = release ]; then ocek_id=$ID_PRODUKCE ocek_ladici=ne; else ocek_id=$ID_LADICI ocek_ladici=ano; fi
  if [ "$nazev" = "$ocek_id" ] && [ "$ladici" = "$ocek_ladici" ]; then
    echo "APK $typ: $nazev, debuggable=$ladici – OK ($apk)"
    return 0
  fi
  echo "✖ APK $typ: package „${nazev}“ (čeká se „${ocek_id}“), debuggable=$ladici (čeká se $ocek_ladici): $apk" \
    "– runtime pojistka by aplikaci zablokovala (docs/27)." >&2
  return 1
}

if [ "${1:-}" = "--samotest" ]; then
  tmp=$(mktemp -d)
  trap 'rm -rf "$tmp"' EXIT
  # falešné aapt2: „dump badging <soubor>“ vypíše obsah souboru (APK je tu jen text výstupu)
  printf '#!/bin/sh\n[ "$1" = dump ] && [ "$2" = badging ] || exit 9\ncase "$3" in *chyba*) exit 1 ;; esac\ncat "$3"\n' \
    > "$tmp/aapt2"
  chmod +x "$tmp/aapt2"
  selhalo=0
  n=0
  # ocekavej <exit> <popis> <přepínač> <obsah badging>
  ocekavej() {
    local kod=$1 popis=$2 prep=$3 obsah=$4 rc
    n=$((n + 1))
    printf '%s\n' "$obsah" > "$tmp/$n.apk"
    set +e
    AAPT2="$tmp/aapt2" "$0" "$prep" "$tmp/$n.apk" >/dev/null 2>&1
    rc=$?
    set -e
    if [ "$rc" -ne "$kod" ]; then
      echo "samotest SELHAL: $popis (čekáno $kod, bylo $rc)"
      selhalo=$((selhalo + 1))
    fi
  }
  REL="package: name='cz.ok3nko.pokladna' versionCode='1' versionName='0.0.1'
application: label='Pokladna' icon=''"
  DBG="package: name='cz.ok3nko.pokladna.debug' versionCode='1' versionName='0.0.1'
application: label='Pokladna' icon=''
application-debuggable"
  ocekavej 0 "release OK"                         --release "$REL"
  ocekavej 0 "debug OK"                           --debug "$DBG"
  ocekavej 1 "release debuggable (P5)"            --release "$REL
application-debuggable"
  ocekavej 1 "release s ID .debug (P6)"           --release "package: name='cz.ok3nko.pokladna.debug' versionCode='1'"
  ocekavej 1 "debug bez debuggable (P6)"          --debug "package: name='cz.ok3nko.pokladna.debug' versionCode='1'"
  ocekavej 1 "debug bez přípony (P5)"             --debug "package: name='cz.ok3nko.pokladna' versionCode='1'
application-debuggable"
  ocekavej 1 "cizí ID (P4)"                       --release "package: name='org.fork.pokladna' versionCode='1'"
  ocekavej 1 "ID s velkými písmeny"               --release "package: name='CZ.ok3nko.pokladna' versionCode='1'"
  ocekavej 1 "ID se sufixem pokladnax"            --release "package: name='cz.ok3nko.pokladnax' versionCode='1'"
  ocekavej 1 "debug ID .debug.test"               --debug "package: name='cz.ok3nko.pokladna.debug.test' versionCode='1'
application-debuggable"
  ocekavej 1 "debuggable jen podřetězcem (debug)"  --debug "package: name='cz.ok3nko.pokladna.debug' versionCode='1'
application-debuggable-x"
  ocekavej 2 "chybí řádek package"               --release "application: label='Pokladna'"
  ocekavej 2 "dva řádky package"                  --release "$REL
$REL"
  printf '%s\n' "$REL" > "$tmp/chyba.apk"
  set +e
  AAPT2="$tmp/aapt2" "$0" --release "$tmp/chyba.apk" >/dev/null 2>&1
  rc=$?
  AAPT2="$tmp/aapt2" "$0" --release "$tmp/neexistuje.apk" >/dev/null 2>&1
  rc2=$?
  AAPT2="$tmp/aapt2" "$0" >/dev/null 2>&1
  rc3=$?
  AAPT2="$tmp/neexistuje-aapt2" "$0" --release "$tmp/1.apk" >/dev/null 2>&1
  rc4=$?
  # vícenásobné přepínače: platný pár OK, jeden špatný => 1; neznámý přepínač a chybějící cesta => 2
  printf '%s\n' "$DBG" > "$tmp/dbg.apk"
  printf '%s\n' "$REL" > "$tmp/rel.apk"
  AAPT2="$tmp/aapt2" "$0" --release "$tmp/rel.apk" --debug "$tmp/dbg.apk" >/dev/null 2>&1
  rc5=$?
  AAPT2="$tmp/aapt2" "$0" --release "$tmp/rel.apk" --debug "$tmp/rel.apk" >/dev/null 2>&1
  rc6=$?
  AAPT2="$tmp/aapt2" "$0" --foo "$tmp/rel.apk" >/dev/null 2>&1
  rc7=$?
  AAPT2="$tmp/aapt2" "$0" --release >/dev/null 2>&1
  rc8=$?
  set -e
  [ "$rc5" -eq 0 ] || { echo "samotest SELHAL: release+debug pár (čekáno 0, bylo $rc5)"; selhalo=$((selhalo + 1)); }
  [ "$rc6" -eq 1 ] || { echo "samotest SELHAL: druhý APK špatně (čekáno 1, bylo $rc6)"; selhalo=$((selhalo + 1)); }
  [ "$rc7" -eq 2 ] || { echo "samotest SELHAL: neznámý přepínač (čekáno 2, bylo $rc7)"; selhalo=$((selhalo + 1)); }
  [ "$rc8" -eq 2 ] || { echo "samotest SELHAL: přepínač bez cesty (čekáno 2, bylo $rc8)"; selhalo=$((selhalo + 1)); }
  [ "$rc" -eq 2 ] || { echo "samotest SELHAL: aapt2 vrátí chybu (čekáno 2, bylo $rc)"; selhalo=$((selhalo + 1)); }
  [ "$rc2" -eq 2 ] || { echo "samotest SELHAL: neexistující APK (čekáno 2, bylo $rc2)"; selhalo=$((selhalo + 1)); }
  [ "$rc3" -eq 2 ] || { echo "samotest SELHAL: bez argumentů (čekáno 2, bylo $rc3)"; selhalo=$((selhalo + 1)); }
  [ "$rc4" -eq 2 ] || { echo "samotest SELHAL: neexistující aapt2 (čekáno 2, bylo $rc4)"; selhalo=$((selhalo + 1)); }
  if [ "$selhalo" -gt 0 ]; then
    echo "check-apk-prostredi --samotest: selhalo $selhalo"
    exit 1
  fi
  echo "check-apk-prostredi --samotest: OK"
  exit 0
fi

[ "$#" -gt 0 ] || chyba "chybí argumenty (--release <apk> | --debug <apk>)"
aapt2=$(najdi_aapt2)
[ -n "$aapt2" ] && [ -x "$aapt2" ] || chyba "aapt2 nenalezen (AAPT2, \$ANDROID_HOME/build-tools/*/aapt2 nebo PATH)"
fail=0
while [ "$#" -gt 0 ]; do
  case $1 in
    --release | --debug)
      [ "$#" -ge 2 ] || chyba "$1 bez cesty k APK"
      zkontroluj "${1#--}" "$2" || fail=1
      shift 2
      ;;
    *) chyba "neznámý argument: $1" ;;
  esac
done
if [ "$fail" -ne 0 ]; then
  echo "✖ Kontrola APK (prostředí) selhala." >&2
  exit 1
fi
echo "Kontrola APK (prostředí): OK"
