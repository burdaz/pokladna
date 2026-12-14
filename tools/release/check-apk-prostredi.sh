#!/usr/bin/env bash
# Kontrola artefaktu Android (docs/27 kap. 4.4): typ sestavení v APK odpovídá ID aplikace, jinak by
# runtime pojistka prostředí aplikaci zablokovala (falešná blokace v produkci).
#   --release: package name='cz.ok3nko.pokladna', BEZ application-debuggable
#   --debug:   package name='cz.ok3nko.pokladna.debug', S application-debuggable
# Manifest čte `aapt2 dump badging`: aapt2 z proměnné AAPT2, jinak nejnovější
# $ANDROID_HOME (nebo $ANDROID_SDK_ROOT)/build-tools/*/aapt2, jinak aapt2 v PATH.
# CI ji spouští na nepodepsaných APK; před nahráním ji spustit i na podepsaném artefaktu (docs/21).
# AAB (bundletool dump manifest) zatím nepodporuje – otevřená položka docs/27.
# --release-metadata/--debug-metadata: APK podle elements[].outputFile z output-metadata.json (AGP) ve stejném
# adresáři (název APK se tak nebere napevno); variantName musí odpovídat přepínači, prázdné elements = chyba.
# Exit: 0 = v pořádku, 1 = nesoulad, 2 = chyba (chybí aapt2, APK nebo metadata, nečitelný výstup, špatné argumenty).
#
# Použití:
#   tools/release/check-apk-prostredi.sh --release <apk> [--debug <apk>]   # přepínače lze opakovat
#   tools/release/check-apk-prostredi.sh --release-metadata <output-metadata.json> [--debug-metadata <…>]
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
  vystup=$("$aapt2" dump badging "$apk" 2>"$prac/aapt2.err") ||
    chyba "aapt2 dump badging selhal: $apk; stderr aapt2: $(head -c 2000 "$prac/aapt2.err" | tr '\n' ' ')"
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

# apk_z_metadat <debug|release> <output-metadata.json> – cesty APK po řádcích; chyba → exit 2 (fail-closed)
apk_z_metadat() {
  local typ=$1 meta=$2 seznam
  [ -f "$meta" ] || chyba "output-metadata.json neexistuje: $meta"
  command -v python3 >/dev/null 2>&1 || chyba "python3 nenalezen (čtení $meta)"
  # python3 -I: izolovaný režim (nenačte moduly z aktuálního adresáře ani PYTHON* proměnné)
  seznam=$(python3 -I - "$typ" "$meta" <<'PY'
import json, os, sys
typ, meta = sys.argv[1], sys.argv[2]
try:
    with open(meta, encoding="utf-8") as f:
        data = json.load(f)
except (OSError, ValueError) as e:
    sys.exit(f"nečitelný JSON ({type(e).__name__})")
if not isinstance(data, dict) or data.get("variantName") != typ:
    sys.exit(f"variantName {data.get('variantName') if isinstance(data, dict) else '?'!r}, čeká se {typ!r}")
elements = data.get("elements")
if not isinstance(elements, list) or not elements:
    sys.exit("žádný výstup v elements")
adresar = os.path.dirname(meta) or "."
for e in elements:
    soubor = e.get("outputFile") if isinstance(e, dict) else None
    if not isinstance(soubor, str) or not soubor or "/" in soubor or "\\" in soubor or "\n" in soubor \
            or soubor in (".", ".."):
        sys.exit(f"neplatný outputFile {soubor!r}")
    print(os.path.join(adresar, soubor))
PY
  ) || chyba "output-metadata.json nelze použít: $meta"
  [ -n "$seznam" ] || chyba "output-metadata.json bez APK: $meta"
  printf '%s\n' "$seznam"
}

if [ "${1:-}" = "--samotest" ]; then
  tmp=$(mktemp -d)
  trap 'rm -rf "$tmp"' EXIT
  # falešné aapt2: „dump badging <soubor>“ vypíše obsah souboru (APK je tu jen text výstupu)
  printf '#!/bin/sh\n[ "$1" = dump ] && [ "$2" = badging ] || exit 9\n%s\ncat "$3"\n' \
    'case "$3" in *chyba*) echo "ERROR: znacka-stderr-aapt2" >&2; exit 1 ;; esac' > "$tmp/aapt2"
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
  # metadata AGP: meta <adresář> <variantName> <elements JSON> – output-metadata.json v adresáři
  meta() {
    mkdir -p "$tmp/$1"
    printf '{"version": 3, "variantName": "%s", "elements": %s}\n' "$2" "$3" > "$tmp/$1/output-metadata.json"
  }
  # args <exit> <popis> <argumenty…>
  args() {
    local kod=$1 popis=$2 rc
    shift 2
    set +e
    AAPT2="$tmp/aapt2" "$0" "$@" >/dev/null 2>&1
    rc=$?
    set -e
    if [ "$rc" -ne "$kod" ]; then
      echo "samotest SELHAL: $popis (čekáno $kod, bylo $rc)"
      selhalo=$((selhalo + 1))
    fi
  }
  meta mrel release '[{"type": "SINGLE", "outputFile": "androidApp-release-unsigned.apk"}]'
  printf '%s\n' "$REL" > "$tmp/mrel/androidApp-release-unsigned.apk"
  meta mdbg debug '[{"type": "SINGLE", "outputFile": "androidApp-debug.apk"}]'
  printf '%s\n' "$DBG" > "$tmp/mdbg/androidApp-debug.apk"
  meta mspatne release '[{"outputFile": "a.apk"}]'
  printf '%s\n' "$DBG" > "$tmp/mspatne/a.apk"
  meta mprazdne release '[]'
  meta mbez release '[{"type": "SINGLE"}]'
  meta mcesta release '[{"outputFile": "../mrel/androidApp-release-unsigned.apk"}]'
  meta mchybi release '[{"outputFile": "neexistuje.apk"}]'
  meta mdva release '[{"outputFile": "a.apk"}, {"outputFile": "b.apk"}]'
  printf '%s\n' "$REL" > "$tmp/mdva/a.apk"
  printf '%s\n' "$DBG" > "$tmp/mdva/b.apk"
  mkdir -p "$tmp/mjson" && printf '{"variantName": "release", "elements": [' > "$tmp/mjson/output-metadata.json"
  args 0 "metadata release OK"                    --release-metadata "$tmp/mrel/output-metadata.json"
  args 0 "metadata debug + release OK"            --debug-metadata "$tmp/mdbg/output-metadata.json" \
    --release-metadata "$tmp/mrel/output-metadata.json"
  args 1 "metadata: APK s nesouladem"             --release-metadata "$tmp/mspatne/output-metadata.json"
  args 1 "metadata: druhý výstup s nesouladem"    --release-metadata "$tmp/mdva/output-metadata.json"
  args 2 "metadata: prázdné elements"             --release-metadata "$tmp/mprazdne/output-metadata.json"
  args 2 "metadata: element bez outputFile"       --release-metadata "$tmp/mbez/output-metadata.json"
  args 2 "metadata: outputFile s cestou"          --release-metadata "$tmp/mcesta/output-metadata.json"
  args 2 "metadata: APK neexistuje"               --release-metadata "$tmp/mchybi/output-metadata.json"
  args 2 "metadata: nečitelný JSON"               --release-metadata "$tmp/mjson/output-metadata.json"
  args 2 "metadata: soubor neexistuje"            --release-metadata "$tmp/nic/output-metadata.json"
  args 2 "metadata: varianta debug jako release"  --release-metadata "$tmp/mdbg/output-metadata.json"
  args 2 "metadata: přepínač bez cesty"           --debug-metadata
  printf '%s\n' "$REL" > "$tmp/chyba.apk"
  set +e
  vystup_chyby=$(AAPT2="$tmp/aapt2" "$0" --release "$tmp/chyba.apk" 2>&1 >/dev/null)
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
  case $vystup_chyby in
    *znacka-stderr-aapt2*) ;;
    *) echo "samotest SELHAL: chybová hláška neobsahuje stderr aapt2"; selhalo=$((selhalo + 1)) ;;
  esac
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

[ "$#" -gt 0 ] || chyba "chybí argumenty (--release <apk> | --debug <apk> | --{release,debug}-metadata <json>)"
aapt2=$(najdi_aapt2)
[ -n "$aapt2" ] && [ -x "$aapt2" ] || chyba "aapt2 nenalezen (AAPT2, \$ANDROID_HOME/build-tools/*/aapt2 nebo PATH)"
prac=$(mktemp -d) || chyba "mktemp selhal"
trap 'rm -rf "$prac"' EXIT
fail=0
while [ "$#" -gt 0 ]; do
  case $1 in
    --release | --debug)
      [ "$#" -ge 2 ] || chyba "$1 bez cesty k APK"
      zkontroluj "${1#--}" "$2" || fail=1
      shift 2
      ;;
    --release-metadata | --debug-metadata)
      [ "$#" -ge 2 ] || chyba "$1 bez cesty k output-metadata.json"
      typ=${1#--}
      typ=${typ%-metadata}
      apky=$(apk_z_metadat "$typ" "$2") || exit 2
      while IFS= read -r apk; do
        zkontroluj "$typ" "$apk" || fail=1
      done <<< "$apky"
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
