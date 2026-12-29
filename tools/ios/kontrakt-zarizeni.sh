#!/usr/bin/env bash
# Kontrakt trezoru na iPhonu (docs/54 kap. 3, Q2 A, Q3 A): testovací binárky K/N `eet` a `core` v obalu `.app`
# s ID cz.ok3nko.pokladna.kontrakt, instalace a spuštění přes devicectl. Jen lokálně na Macu, ne v CI.
# Jiné ID skript neinstaluje, nespouští ani neodinstalovává.
# Stráže před instalací: obsah `.app` je přesný seznam souborů, ID sedí, binárka bez testů s `.p12`, hesel
# a proměnných EET_*, entitlements jsou PŘESNĚ application-identifier, team-identifier a get-task-allow.
# Výsledek se čte z VÝPISU testů (GTEST), ne z návratového kódu (devicectl ani simctl ho nepředají).
# TEAM_ID jen z iosApp/Configuration/Config.local.xcconfig (mimo git); na konzoli ani do logu nejde.
# Exit: 0 = v pořádku, 1 = selhaný test nebo krok, 2 = špatné argumenty nebo nesplněná stráž.
#
# Použití:
#   tools/ios/kontrakt-zarizeni.sh <UDID> beh1|beh2|uklid
#   tools/ios/kontrakt-zarizeni.sh --simulator <UDID> beh1|beh2|uklid   # ověření nástroje bez iPhonu
#   tools/ios/kontrakt-zarizeni.sh --samotest                           # stráže nad falešnými daty
#
# beh1 sestaví, nainstaluje a spustí testy (core zůstane nainstalované); po restartu a odemčení telefonu
# beh2 ověří přežití, uklidí položky a odinstaluje. uklid = dokončení přerušeného běhu.
set -euo pipefail

ID="cz.ok3nko.pokladna.kontrakt"
root=$(cd "$(dirname "$0")/../.." && pwd)
OUT="$root/build/ios-kontrakt"
HOST_PROJEKT="$root/tools/ios/kontrakt/KontraktHost.xcodeproj"
XCCONFIG="$root/iosApp/Configuration/Config.local.xcconfig"
PB=/usr/libexec/PlistBuddy
LIMIT_S=180
ZAKAZANE="TestovacimP12 ProdukcniCertifikatIT EET_P12 EET_PROD password_pokladni"

E=cz.ok3nko.eet.crypto
C=cz.ok3nko.pokladna.core.platform
TRIDY_EET="$E.UlozisteKlicuIosTest $E.PolozkyKeychainuIosTest"
TRIDY_CORE="$C.IosTrezorKontraktTest $C.IosTrezorKeychainOkrajeTest $C.IosZarizeniTrezorOkrajeTest"
TRIDA_BEH1="$C.KontraktZarizeniBeh1Test"
TRIDA_BEH2="$C.KontraktZarizeniBeh2Test"
TRIDA_UKLID="$C.KontraktZarizeniUklidTest"
# Pracuje jen s náhradou Keychainu, stráž za běhu nemá co tisknout.
TRIDA_BEZ_STRAZE="$C.IosZarizeniTrezorOkrajeTest"

TEAM=""
UDID=""
LOG=""
SIMULATOR=0
DITE=""
SELHANE=""

py() { /usr/bin/python3 -I -S -X utf8 "$@"; }

uklid_procesu() {
  if [ -n "$DITE" ]; then
    kill "$DITE" 2>/dev/null || true
  fi
  if [ -n "$LOG" ]; then
    rm -f "$OUT"/syrovy.*
  fi
}

# --- Stráže (tytéž funkce volá ostrý běh i --samotest; vracejí 0 nebo 2) ---

over_udid() {
  local LC_ALL=C re='^[A-Za-z0-9][A-Za-z0-9-]*$'
  [[ $1 =~ $re ]] || return 2
}

# nacti_team_id <soubor>: vytiskne TEAM_ID; povolené jsou jen prázdné řádky, komentáře a právě jeden TEAM_ID.
nacti_team_id() {
  local LC_ALL=C soubor=$1 radek nalez="" pocet=0
  local re_prazdny='^[[:space:]]*$' re_komentar='^[[:space:]]*//' re_tym='^TEAM_ID *= *([A-Z0-9]{10})$'
  [ -f "$soubor" ] || return 2
  while IFS= read -r radek || [ -n "$radek" ]; do
    if [[ $radek =~ $re_prazdny || $radek =~ $re_komentar ]]; then
      continue
    elif [[ $radek =~ $re_tym ]]; then
      nalez=${BASH_REMATCH[1]}
      pocet=$((pocet + 1))
    else
      return 2
    fi
  done <"$soubor"
  [ "$pocet" = 1 ] || return 2
  printf '%s\n' "$nalez"
}

# vytvor_entitlements <soubor> <tým>
vytvor_entitlements() {
  cat >"$1" <<EOF
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0">
<dict>
  <key>application-identifier</key>
  <string>$2.$ID</string>
  <key>com.apple.developer.team-identifier</key>
  <string>$2</string>
  <key>get-task-allow</key>
  <true/>
</dict>
</plist>
EOF
}

# over_entitlements <plist> <tým>: celý slovník na rovnost včetně typů (docs/54 Q3 A).
over_entitlements() {
  py - "$1" "$2" "$ID" <<'EOF' || return 2
import plistlib, sys
soubor, tym, ident = sys.argv[1:4]
try:
    with open(soubor, "rb") as f:
        d = plistlib.load(f)
except Exception:
    sys.exit(1)
ocekavane = {"application-identifier", "com.apple.developer.team-identifier", "get-task-allow"}
ok = (
    type(d) is dict
    and set(d) == ocekavane
    and type(d["application-identifier"]) is str
    and d["application-identifier"] == tym + "." + ident
    and type(d["com.apple.developer.team-identifier"]) is str
    and d["com.apple.developer.team-identifier"] == tym
    and d["get-task-allow"] is True
)
sys.exit(0 if ok else 1)
EOF
}

# over_obsah_app <app> zarizeni|simulator <podepsana 0|1>: přesný seznam obsahu, žádný symlink.
over_obsah_app() {
  local app=$1 druh=$2 podepsana=$3 ocekavane skutecne soubor
  [ -d "$app" ] && [ ! -L "$app" ] || return 2
  ocekavane="Info.plist PkgInfo test.kexe"
  [ "$druh" = simulator ] || ocekavane="$ocekavane embedded.mobileprovision"
  [ "$podepsana" = 0 ] || ocekavane="$ocekavane _CodeSignature/CodeResources"
  for soubor in $ocekavane; do
    [ -f "$app/$soubor" ] && [ ! -L "$app/$soubor" ] || return 2
  done
  [ "$podepsana" = 0 ] || ocekavane="$ocekavane _CodeSignature"
  ocekavane=$(printf '%s\n' $ocekavane | LC_ALL=C sort)
  skutecne=$(cd "$app" && find . -mindepth 1 | sed 's#^\./##' | LC_ALL=C sort) || return 2
  [ "$skutecne" = "$ocekavane" ] || return 2
}

over_bundle_id() {
  local id
  id=$("$PB" -c 'Print :CFBundleIdentifier' "$1" 2>/dev/null) || return 2
  [ "$id" = "$ID" ] || return 2
}

# over_retezce <soubor>: zakázaný řetězec v UTF-8 ani v UTF-16LE (K/N ukládá konstanty v UTF-16).
over_retezce() {
  py - "$1" $ZAKAZANE <<'EOF' || return 2
import sys
with open(sys.argv[1], "rb") as f:
    data = f.read()
nalez = [s for s in sys.argv[2:] if s.encode("utf-8") in data or s.encode("utf-16-le") in data]
if nalez:
    print("zakázané řetězce: " + ", ".join(nalez), file=sys.stderr)
    sys.exit(1)
EOF
}

# over_binarku <binárka>: obsah souboru a navíc výpis symbolů.
over_binarku() {
  local symboly rc=0
  symboly=$(mktemp "${TMPDIR:-/tmp}/kontrakt-nm.XXXXXX") || return 2
  if nm "$1" >"$symboly" 2>/dev/null; then
    over_retezce "$1" || rc=2
    over_retezce "$symboly" || rc=2
  else
    echo "nm symboly nepřečetl" >&2
    rc=2
  fi
  rm -f "$symboly"
  return $rc
}

# vyhodnot_vypis <výpis> <třída> <vyžaduj STRÁŽ 0|1>: vytiskne souhrn a selhané testy; 0 nebo 1.
vyhodnot_vypis() {
  py - "$1" "$2" "$3" <<'EOF'
import re, sys
soubor, trida, straz = sys.argv[1:4]
with open(soubor, "rb") as f:
    radky = f.read().decode("utf-8", "replace").replace("\r", "").split("\n")

def posledni(vzor):
    nalez = None
    for r in radky:
        m = re.match(vzor, r)
        if m:
            nalez = int(m.group(1))
    return nalez

spusteno = posledni(r"\[==========\] (\d+) tests? from \d+ test (?:case|cases) ran\.")
proslo = posledni(r"\[  PASSED  \] (\d+) tests?\.")
selhane = []
for r in radky:
    m = re.search(r"\[  FAILED  \] ([\w.]+)", r)
    if m and m.group(1) not in selhane and "." in m.group(1):
        selhane.append(m.group(1))
duvody = []
if spusteno is None or proslo is None:
    duvody.append("proces neskončil souhrnem")
else:
    ok = sum(1 for r in radky if "[       OK ] " in r)
    if spusteno == 0:
        duvody.append("neběžel žádný test")
    elif proslo != spusteno or ok != spusteno:
        duvody.append("prošlo %d z %d spuštěných" % (min(proslo, ok), spusteno))
if any("[  FAILED  ]" in r for r in radky):
    duvody.append("ve výpisu je FAILED")
if any("PŘESKOČENO" in r for r in radky):
    duvody.append("ve výpisu je PŘESKOČENO")
spustene = [r.split("[ RUN      ] ", 1)[1] for r in radky if "[ RUN      ] " in r]
if any(not t.startswith(trida + ".") for t in spustene):
    duvody.append("běžel test jiné třídy")
if straz == "1" and not any(r.startswith("STRÁŽ: OK") for r in radky):
    duvody.append("chybí řádek STRÁŽ: OK")
kratka = trida.rsplit(".", 1)[-1]
if not duvody:
    print("OK     %s: %d/%d" % (kratka, proslo, spusteno))
    sys.exit(0)
pocty = "" if spusteno is None or proslo is None else " %d/%d" % (proslo, spusteno)
print("CHYBA  %s:%s – %s" % (kratka, pocty, "; ".join(duvody)))
for t in selhane:
    print("       selhal: " + t)
if spusteno is None and spustene:
    print("       poslední spuštěný: " + spustene[-1])
sys.exit(1)
EOF
}

# Filtr výstupu nástrojů: bez Team ID, jmen podpisových identit a e-mailů.
maskuj() {
  LC_ALL=C sed -E \
    -e "s/${TEAM:-__zadny_tym__}/<TEAM>/g" \
    -e "s/(Apple Development|Apple Distribution|iPhone Developer|iPhone Distribution):[^\"']*/\1: <skryto>/g" \
    -e 's/[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}/<email>/g' \
    -e "s/([Tt]eam( ID)?[:,]?) *(\"|')[^\"']*(\"|')/\1 <skryto>/g" \
    -e 's/([Tt]eam( ID)?:) .*/\1 <skryto>/g' \
    -e 's/\([A-Z0-9]{10}\)/(<id>)/g'
}

# --- Kroky běhu ---

straz_selhala() {
  echo "✖ stráž: $1 – nic dalšího se neinstaluje." >&2
  exit 2
}

# spust_s_limitem <sekundy> <výstup> <příkaz…>: náhrada za `timeout`, který macOS nemá; 124 = vypršelo.
spust_s_limitem() {
  local limit=$1 vystup=$2 start=$SECONDS rc=0
  shift 2
  "$@" </dev/null >"$vystup" 2>&1 &
  DITE=$!
  while kill -0 "$DITE" 2>/dev/null; do
    if [ $((SECONDS - start)) -ge "$limit" ]; then
      kill "$DITE" 2>/dev/null || true
      sleep 2
      kill -9 "$DITE" 2>/dev/null || true
      wait "$DITE" 2>/dev/null || true
      DITE=""
      return 124
    fi
    sleep 1
  done
  wait "$DITE" || rc=$?
  DITE=""
  return $rc
}

# spust_tridu <třída>: samostatné spuštění aplikace jen s touto třídou; 0 nebo 1.
spust_tridu() {
  local trida=$1 straz=1 syrovy rc=0 vysledek=0
  [ "$trida" != "$TRIDA_BEZ_STRAZE" ] || straz=0
  syrovy=$(mktemp "$OUT/syrovy.XXXXXX")
  if [ "$SIMULATOR" = 1 ]; then
    spust_s_limitem "$LIMIT_S" "$syrovy" xcrun simctl launch --console-pty --terminate-running-process \
      "$UDID" "$ID" "--ktest_filter=$trida.*" --ktest_logger=GTEST || rc=$?
    [ "$rc" != 124 ] || xcrun simctl terminate "$UDID" "$ID" >/dev/null 2>&1 || true
  else
    spust_s_limitem "$LIMIT_S" "$syrovy" xcrun devicectl device process launch --device "$UDID" --console \
      --terminate-existing -- "$ID" "--ktest_filter=$trida.*" --ktest_logger=GTEST || rc=$?
  fi
  {
    echo "=== $trida (návratový kód spouštěče $rc) ==="
    maskuj <"$syrovy"
  } >>"$LOG"
  vyhodnot_vypis "$syrovy" "$trida" "$straz" || vysledek=1
  [ "$rc" != 124 ] || echo "       vypršel limit $LIMIT_S s"
  if [ "$vysledek" != 0 ] && ! grep -q '\[==========\]' "$syrovy"; then
    # aplikace se vůbec nerozběhla – ukázat, co řekl spouštěč
    grep -iE 'error|chyba' "$syrovy" | maskuj | head -5 >&2 || true
  fi
  rm -f "$syrovy"
  return $vysledek
}

spust_skupinu() {
  local trida
  for trida in "$@"; do
    spust_tridu "$trida" || SELHANE="$SELHANE ${trida##*.}"
  done
}

kexe() {
  local cil=iosArm64
  [ "$SIMULATOR" = 0 ] || cil=iosSimulatorArm64
  echo "$root/$1/build/bin/$cil/debugTest/test.kexe"
}

sestav_binarky() {
  local cil=IosArm64 modul
  [ "$SIMULATOR" = 0 ] || cil=IosSimulatorArm64
  # tools/claude/gradle.sh (zkrácený výstup) jen lokálně u autora, ve veřejném repu není
  local gradle="$root/gradlew"
  [ -x "$root/tools/claude/gradle.sh" ] && gradle="$root/tools/claude/gradle.sh"
  "$gradle" ":core:linkDebugTest$cil" ":eet:linkDebugTest$cil" || exit 1
  for modul in eet core; do
    [ -f "$(kexe $modul)" ] || { echo "✖ chybí $(kexe $modul)" >&2; exit 1; }
  done
}

# Hostitelská aplikace: jen zdroj vývojového profilu, Info.plist a identity.
sestav_hostitele() {
  local log="$OUT/xcodebuild.log"
  rm -rf "$OUT/dd/Build/Products"
  if ! xcodebuild -project "$HOST_PROJEKT" -scheme KontraktHost -configuration Debug \
    -destination "id=$UDID" -allowProvisioningUpdates -allowProvisioningDeviceRegistration \
    -derivedDataPath "$OUT/dd" DEVELOPMENT_TEAM="$TEAM" build >"$log" 2>&1; then
    echo "✖ xcodebuild hostitelské aplikace selhal (plný výstup: $log):" >&2
    grep -E '(^|[[:space:]])error:' "$log" | maskuj | sort -u | head -10 >&2 || true
    exit 1
  fi
  HOST_APP="$OUT/dd/Build/Products/Debug-iphoneos/KontraktHost.app"
  [ -d "$HOST_APP" ] || { echo "✖ xcodebuild nevytvořil KontraktHost.app" >&2; exit 1; }
}

# otisk_identity <podepsaná app>: SHA-1 certifikátu, kterým je podepsaná (jméno identity se nikam nedostane).
otisk_identity() {
  local tmp otisk
  tmp=$(mktemp -d "$OUT/cert.XXXXXX") || return 2
  if ! (cd "$tmp" && codesign -d --extract-certificates "$1" >/dev/null 2>&1) || [ ! -f "$tmp/codesign0" ]; then
    rm -rf "$tmp"
    return 2
  fi
  otisk=$(shasum -a 1 "$tmp/codesign0" | awk '{print $1}')
  rm -rf "$tmp"
  printf '%s\n' "$otisk"
}

# sestav_app <modul>: složí build/ios-kontrakt/<modul>/Kontrakt.app a nastaví APP.
sestav_app() {
  local modul=$1 plist
  APP="$OUT/$modul/Kontrakt.app"
  plist="$APP/Info.plist"
  rm -rf "${OUT:?}/$modul"
  mkdir -p "$APP"
  if [ "$SIMULATOR" = 1 ]; then
    printf 'APPL????' >"$APP/PkgInfo"
    cat >"$plist" <<EOF
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0">
<dict>
  <key>CFBundleIdentifier</key><string>$ID</string>
  <key>CFBundleExecutable</key><string>test.kexe</string>
  <key>CFBundleName</key><string>Kontrakt</string>
  <key>CFBundlePackageType</key><string>APPL</string>
  <key>CFBundleVersion</key><string>1</string>
  <key>CFBundleShortVersionString</key><string>1.0</string>
  <key>CFBundleSupportedPlatforms</key><array><string>iPhoneSimulator</string></array>
  <key>MinimumOSVersion</key><string>16.0</string>
  <key>UIDeviceFamily</key><array><integer>1</integer></array>
</dict>
</plist>
EOF
  else
    cp "$HOST_APP/Info.plist" "$HOST_APP/PkgInfo" "$HOST_APP/embedded.mobileprovision" "$APP/"
    "$PB" -c 'Set :CFBundleExecutable test.kexe' "$plist"
  fi
  cp "$(kexe "$modul")" "$APP/test.kexe"
  chmod 755 "$APP/test.kexe"
  xattr -cr "$APP"
}

# Stráž před podpisem.
over_pred_podpisem() {
  local app=$1 druh=zarizeni
  [ "$SIMULATOR" = 0 ] || druh=simulator
  over_obsah_app "$app" "$druh" 0 || straz_selhala "obsah .app neodpovídá seznamu"
  over_bundle_id "$app/Info.plist" || straz_selhala "CFBundleIdentifier není $ID"
  if [ "$SIMULATOR" = 1 ]; then
    over_binarku "$app/test.kexe" 2>/dev/null ||
      echo "upozornění: binárka simulátoru obsahuje testy s .p12 (u zařízení by to stráž zastavila)"
  else
    over_binarku "$app/test.kexe" || straz_selhala "binárka obsahuje testy s .p12, hesla nebo EET_*"
  fi
}

# Stráž po podpisu a znovu těsně před instalací.
over_po_podpisu() {
  local app=$1 ent="$OUT/podepsane.entitlements"
  over_bundle_id "$app/Info.plist" || straz_selhala "CFBundleIdentifier není $ID"
  codesign --verify --strict "$app" >>"$OUT/codesign.log" 2>&1 || straz_selhala "codesign --verify selhal"
  if [ "$SIMULATOR" = 1 ]; then
    over_obsah_app "$app" simulator 1 || straz_selhala "obsah podepsané .app neodpovídá seznamu"
  else
    over_obsah_app "$app" zarizeni 1 || straz_selhala "obsah podepsané .app neodpovídá seznamu"
    rm -f "$ent"
    codesign -d --entitlements - --xml "$app" >"$ent" 2>>"$OUT/codesign.log" ||
      straz_selhala "entitlements nejdou přečíst"
    over_entitlements "$ent" "$TEAM" || straz_selhala "entitlements nejsou přesně tři očekávané"
  fi
}

podepis() {
  local app=$1 ent="$OUT/kontrakt.entitlements" otisk
  if [ "$SIMULATOR" = 1 ]; then
    # entitlements nese sama binárka v sekci __TEXT,__entitlements, žádné další se nepřidávají
    codesign --force --sign - "$app" >>"$OUT/codesign.log" 2>&1 || { echo "✖ podpis selhal" >&2; exit 1; }
  else
    vytvor_entitlements "$ent" "$TEAM"
    over_entitlements "$ent" "$TEAM" || straz_selhala "vygenerované entitlements"
    otisk=$(otisk_identity "$HOST_APP") || straz_selhala "certifikát hostitelské aplikace nejde přečíst"
    codesign --force --timestamp=none --sign "$otisk" --entitlements "$ent" "$app" >>"$OUT/codesign.log" 2>&1 || {
      echo "✖ podpis selhal:" >&2
      tail -5 "$OUT/codesign.log" | maskuj >&2
      exit 1
    }
  fi
}

# Jediná cesta k instalaci – vždy přes stráž.
nainstaluj() {
  local app=$1 log="$OUT/instalace.log" rc=0
  over_po_podpisu "$app"
  if [ "$SIMULATOR" = 1 ]; then
    xcrun simctl install "$UDID" "$app" >"$log" 2>&1 || rc=$?
  else
    xcrun devicectl device install app --device "$UDID" "$app" >"$log" 2>&1 || rc=$?
  fi
  if [ "$rc" != 0 ]; then
    echo "✖ instalace selhala (plný výstup: $log):" >&2
    grep -iE 'error|failed' "$log" | maskuj | head -5 >&2 || true
    exit 1
  fi
}

# 0 = nainstalovaná, 1 = ne; chyba dotazu ukončí skript. Dotaz jen na naše ID.
nainstalovana() {
  local json="$OUT/aplikace.json" log="$OUT/dotaz.log"
  if [ "$SIMULATOR" = 1 ]; then
    xcrun simctl get_app_container "$UDID" "$ID" >"$log" 2>&1
    return
  fi
  rm -f "$json"
  if ! xcrun devicectl device info apps --device "$UDID" --bundle-id "$ID" --json-output "$json" >"$log" 2>&1; then
    echo "✖ dotaz na nainstalovanou aplikaci selhal (odemčený a spárovaný telefon?; $log):" >&2
    grep -i 'error' "$log" | maskuj | head -5 >&2 || true
    exit 1
  fi
  py - "$json" "$ID" <<'EOF'
import json, sys
with open(sys.argv[1], "rb") as f:
    apps = json.load(f)["result"]["apps"]
sys.exit(0 if any(a.get("bundleIdentifier") == sys.argv[2] for a in apps) else 1)
EOF
}

odinstaluj() {
  local log="$OUT/odinstalace.log" rc=0
  if [ "$SIMULATOR" = 1 ]; then
    xcrun simctl uninstall "$UDID" "$ID" >"$log" 2>&1 || rc=$?
  else
    xcrun devicectl device uninstall app --device "$UDID" "$ID" >"$log" 2>&1 || rc=$?
  fi
  [ "$rc" = 0 ] || { echo "✖ odinstalace $ID selhala ($log)" >&2; exit 1; }
}

souhrn_a_konec() {
  echo "log: ${LOG#"$root"/}"
  if [ -n "$SELHANE" ]; then
    echo "✖ selhané třídy:$SELHANE" >&2
    exit 1
  fi
}

beh1() {
  local modul tridy zmeny
  # na telefon jen commitnutý kód; SHA do logu patří k zápisu v docs/09
  if [ "$SIMULATOR" = 0 ]; then
    zmeny=$(git status --porcelain) || straz_selhala "git status selhal"
    [ -z "$zmeny" ] || straz_selhala "pracovní strom není čistý (git status)"
  fi
  echo "commit $(git rev-parse HEAD)" >>"$LOG"
  sestav_binarky
  [ "$SIMULATOR" = 1 ] || sestav_hostitele
  # core až druhé: zůstane nainstalované pro beh2
  for modul in eet core; do
    sestav_app "$modul"
    over_pred_podpisem "$APP"
    podepis "$APP"
    over_po_podpisu "$APP"
    nainstaluj "$APP"
    tridy=$TRIDY_EET
    [ "$modul" = eet ] || tridy=$TRIDY_CORE
    spust_skupinu $tridy
  done
  if [ -z "$SELHANE" ]; then
    spust_skupinu "$TRIDA_BEH1"
  else
    echo "vynecháno: ${TRIDA_BEH1##*.} (dřívější třída selhala)"
  fi
  souhrn_a_konec
  if [ "$SIMULATOR" = 1 ]; then
    echo "beh1 v pořádku. Dál: tools/ios/kontrakt-zarizeni.sh --simulator <UDID> beh2"
  else
    echo "beh1 v pořádku. Dál: RESTARTUJTE telefon, ODEMKNĚTE ho a spusťte: tools/ios/kontrakt-zarizeni.sh <UDID> beh2"
  fi
}

# beh2 i uklid: nic nestaví ani neinstaluje, odinstaluje jen po úspěchu.
dokonceni() {
  local trida=$1
  if ! nainstalovana; then
    echo "✖ aplikace $ID není nainstalovaná – nejdřív spusťte beh1." >&2
    exit 2
  fi
  spust_skupinu "$trida"
  # přerušený beh1 mohl nechat nainstalovaný modul eet, který úklid nemá
  [ -z "$SELHANE" ] || echo "Aplikaci neodinstalovávejte ručně. Neběžel-li žádný test, spusťte znovu beh1 a pak uklid."
  souhrn_a_konec
  odinstaluj
  echo "v pořádku, aplikace $ID odinstalovaná."
}

# --- Samotest ---

samotest() {
  local tmp chyby=0 tym=ABCDE12345
  tmp=$(mktemp -d "${TMPDIR:-/tmp}/kontrakt-samotest.XXXXXX")
  trap "rm -rf '$tmp'" EXIT

  zkus() { # $1 = popis, $2 = očekávaný exit, ostatní = příkaz
    local popis=$1 ocek=$2 rc=0
    shift 2
    "$@" >/dev/null 2>&1 || rc=$?
    if [ "$rc" != "$ocek" ]; then
      echo "samotest ✖ $popis: exit $rc, čekáno $ocek" >&2
      chyby=1
    fi
  }

  # entitlements
  ent() { # $1 = popis, $2 = očekávaný exit, $3 = obsah slovníku
    printf '<?xml version="1.0" encoding="UTF-8"?>\n<plist version="1.0"><dict>%s</dict></plist>\n' "$3" >"$tmp/ent.plist"
    zkus "entitlements $1" "$2" over_entitlements "$tmp/ent.plist" "$tym"
  }
  local ai="<key>application-identifier</key><string>$tym.$ID</string>"
  local ti="<key>com.apple.developer.team-identifier</key><string>$tym</string>"
  local gta="<key>get-task-allow</key><true/>"
  ent "přesné" 0 "$ai$ti$gta"
  ent "keychain-access-groups navíc" 2 "$ai$ti$gta<key>keychain-access-groups</key><array><string>$tym.$ID</string></array>"
  ent "application-groups navíc" 2 "$ai$ti$gta<key>com.apple.security.application-groups</key><array/>"
  ent "hvězdička" 2 "<key>application-identifier</key><string>$tym.*</string>$ti$gta"
  ent "ID s příponou" 2 "<key>application-identifier</key><string>$tym.$ID.debug</string>$ti$gta"
  ent "ID s předponou" 2 "<key>application-identifier</key><string>X$tym.$ID</string>$ti$gta"
  ent "kratší ID" 2 "<key>application-identifier</key><string>$tym.cz.ok3nko.pokladna</string>$ti$gta"
  ent "jiný tým" 2 "$ai<key>com.apple.developer.team-identifier</key><string>ZZZZZ99999</string>$gta"
  ent "get-task-allow řetězec" 2 "$ai$ti<key>get-task-allow</key><string>true</string>"
  ent "get-task-allow číslo" 2 "$ai$ti<key>get-task-allow</key><integer>1</integer>"
  ent "get-task-allow false" 2 "$ai$ti<key>get-task-allow</key><false/>"
  ent "chybí klíč" 2 "$ai$ti"
  zkus "entitlements chybějící soubor" 2 over_entitlements "$tmp/nic.plist" "$tym"
  vytvor_entitlements "$tmp/vyg.plist" "$tym"
  zkus "entitlements vygenerované" 0 over_entitlements "$tmp/vyg.plist" "$tym"

  # obsah .app
  local app="$tmp/Kontrakt.app"
  nova_app() {
    rm -rf "$app"
    mkdir -p "$app"
    local s
    for s in Info.plist PkgInfo embedded.mobileprovision test.kexe; do : >"$app/$s"; done
  }
  nova_app
  zkus "obsah přesný" 0 over_obsah_app "$app" zarizeni 0
  zkus "obsah: profil v simulátoru" 2 over_obsah_app "$app" simulator 0
  zkus "obsah: chybí podpis" 2 over_obsah_app "$app" zarizeni 1
  mkdir "$app/_CodeSignature"
  : >"$app/_CodeSignature/CodeResources"
  zkus "obsah podepsaný" 0 over_obsah_app "$app" zarizeni 1
  zkus "obsah: podpis před podpisem" 2 over_obsah_app "$app" zarizeni 0
  nova_app
  rm "$app/embedded.mobileprovision"
  zkus "obsah simulátoru" 0 over_obsah_app "$app" simulator 0
  zkus "obsah: chybí profil" 2 over_obsah_app "$app" zarizeni 0
  local navic
  for navic in navic.txt klic.p12 .skryty; do
    nova_app
    : >"$app/$navic"
    zkus "obsah: navíc $navic" 2 over_obsah_app "$app" zarizeni 0
  done
  nova_app
  mkdir "$app/Frameworks"
  zkus "obsah: složka navíc" 2 over_obsah_app "$app" zarizeni 0
  nova_app
  : >"$tmp/jinde"
  ln -sf "$tmp/jinde" "$app/test.kexe"
  zkus "obsah: symlink místo souboru" 2 over_obsah_app "$app" zarizeni 0
  nova_app
  ln -s "$tmp/jinde" "$app/odkaz"
  zkus "obsah: symlink navíc" 2 over_obsah_app "$app" zarizeni 0
  nova_app
  rm "$app/PkgInfo"
  zkus "obsah: chybí soubor" 2 over_obsah_app "$app" zarizeni 0
  nova_app
  ln -s "$app" "$tmp/odkaz.app"
  zkus "obsah: .app je symlink" 2 over_obsah_app "$tmp/odkaz.app" zarizeni 0

  # bundle ID
  bid() { printf '<?xml version="1.0"?>\n<plist version="1.0"><dict><key>CFBundleIdentifier</key><string>%s</string></dict></plist>\n' "$1" >"$tmp/id.plist"; }
  bid "$ID"
  zkus "bundle ID správné" 0 over_bundle_id "$tmp/id.plist"
  bid cz.ok3nko.pokladna
  zkus "bundle ID produkční" 2 over_bundle_id "$tmp/id.plist"
  bid "$ID.x"
  zkus "bundle ID s příponou" 2 over_bundle_id "$tmp/id.plist"

  # zakázané řetězce
  retezec() { # $1 = kódování, $2 = text
    py -c 'import sys; open(sys.argv[1], "wb").write(b"\x00\x01abc" + sys.argv[3].encode(sys.argv[2]) + b"\xff")' \
      "$tmp/bin" "$1" "$2"
  }
  retezec utf-8 "UlozisteKlicuIosTest"
  zkus "řetězce čisté" 0 over_retezce "$tmp/bin"
  local s k
  for s in $ZAKAZANE; do
    for k in utf-8 utf-16-le; do
      retezec "$k" "x${s}y"
      zkus "řetězec $s v $k" 2 over_retezce "$tmp/bin"
    done
  done
  zkus "řetězce: chybějící soubor" 2 over_retezce "$tmp/nic"
  zkus "binárka: nm neuspěje" 2 over_binarku "$tmp/bin"
  cat /usr/bin/true >"$tmp/macho"
  zkus "binárka čistá" 0 over_binarku "$tmp/macho"
  printf 'EET_P12' >>"$tmp/macho"
  zkus "binárka: zakázaný řetězec, nm v pořádku" 2 over_binarku "$tmp/macho"

  # Config.local.xcconfig
  cfg() { # $1 = popis, $2 = očekávaný exit, $3 = obsah
    printf '%s' "$3" >"$tmp/c.xcconfig"
    zkus "xcconfig $1" "$2" nacti_team_id "$tmp/c.xcconfig"
  }
  cfg "platný" 0 "TEAM_ID=$tym"
  cfg "platný s komentářem" 0 "// tým
   // odsazený

TEAM_ID = $tym
"
  cfg "#include" 2 "#include \"x.xcconfig\"
TEAM_ID=$tym
"
  cfg "#include?" 2 "#include? \"x.xcconfig\"
TEAM_ID=$tym
"
  cfg "dva řádky" 2 "TEAM_ID=$tym
TEAM_ID=$tym
"
  cfg "[config=…]" 2 "TEAM_ID[config=Debug]=$tym
"
  cfg "jiný klíč" 2 "TEAM_ID=$tym
BUNDLE_ID=x
"
  cfg "prázdný" 2 ""
  cfg "bez hodnoty" 2 "TEAM_ID="
  cfg "krátký" 2 "TEAM_ID=ABCDE1234"
  cfg "malá písmena" 2 "TEAM_ID=abcde12345"
  cfg "komentář za hodnotou" 2 "TEAM_ID=$tym // muj"
  zkus "xcconfig chybí" 2 nacti_team_id "$tmp/nic.xcconfig"
  printf 'TEAM_ID=%s\n' "$tym" >"$tmp/c.xcconfig"
  [ "$(nacti_team_id "$tmp/c.xcconfig")" = "$tym" ] || { echo "samotest ✖ xcconfig: hodnota" >&2; chyby=1; }

  # výpis testů
  local t=a.b.TridaTest
  local start="[==========] Running 2 tests from 54 test cases.
[ RUN      ] $t.prvni
[       OK ] $t.prvni (1 ms)
[ RUN      ] $t.druhy
[       OK ] $t.druhy (1 ms)"
  local konec="[==========] 2 tests from 1 test cases ran. (2 ms total)
[  PASSED  ] 2 tests."
  vyp() { # $1 = popis, $2 = očekávaný exit, $3 = vyžaduj STRÁŽ, $4 = obsah
    printf '%s\n' "$4" >"$tmp/vypis"
    zkus "výpis $1" "$2" vyhodnot_vypis "$tmp/vypis" "$t" "$3"
  }
  vyp "úspěch" 0 1 "STRÁŽ: OK
$start
$konec"
  vyp "úspěch s CRLF" 0 1 "$(printf '%s\n' "STRÁŽ: OK" "$start" "$konec" | sed $'s/$/\r/')"
  vyp "úspěch bez stráže, když se nevyžaduje" 0 0 "$start
$konec"
  vyp "chybí STRÁŽ: OK" 1 1 "$start
$konec"
  vyp "STRÁŽ uprostřed řádku" 1 1 "pozn. STRÁŽ: OK
$start
$konec"
  vyp "FAILED" 1 0 "$start
[==========] 2 tests from 1 test cases ran. (2 ms total)
[  PASSED  ] 1 tests.
[  FAILED  ] 1 test, listed below:
[  FAILED  ] $t.druhy"
  vyp "PŘESKOČENO" 1 0 "$start
PŘESKOČENO: jiné ID
$konec"
  vyp "0 testů" 1 0 "[==========] Running 0 tests from 54 test cases.
[==========] 0 tests from 0 test cases ran. (0 ms total)
[  PASSED  ] 0 tests."
  vyp "uříznutý" 1 0 "$start"
  vyp "uříznutý před PASSED" 1 0 "$start
[==========] 2 tests from 1 test cases ran. (2 ms total)"
  vyp "prošlo méně" 1 0 "$start
[==========] 2 tests from 1 test cases ran. (2 ms total)
[  PASSED  ] 1 tests."
  vyp "jiná třída" 1 0 "[ RUN      ] a.b.Jina.x
$start
$konec"
  vyp "třída se stejným začátkem" 1 0 "[ RUN      ] ${t}2.x
$start
$konec"
  vyp "chybí řádek OK" 1 0 "[ RUN      ] $t.prvni
[       OK ] $t.prvni (1 ms)
[ RUN      ] $t.druhy
$konec"
  vyp "FAILED při souhlasných počtech" 1 0 "$start
[  FAILED  ] $t.druhy
$konec"
  # skutečný tvar výpisu K/N s @Ignore: „ran“ počítá i přeskočený test
  vyp "@Ignore" 1 0 "[==========] Running 1 tests from 54 test cases.
[ RUN      ] $t.prvni
[       OK ] $t.prvni (1 ms)
[==========] 2 tests from 1 test cases ran. (2 ms total)
[  PASSED  ] 1 tests.
[  SKIPPED ] 1 test, listed below:
[  SKIPPED ] $t.druhy"

  # maskování
  local m
  m=$(TEAM=$tym; printf '%s\n' "$tym.$ID Apple Development: Jan Novak (QWERT12345)" "jan.novak@example.com" \
    'team ID "QWERT12345"' 'Team: Jan Novak (Personal Team)' 'development team, "Jan Novak"' | maskuj)
  case "$m" in
    *"$tym"* | *Novak* | *novak* | *QWERT12345*)
      echo "samotest ✖ maskování" >&2
      chyby=1
      ;;
  esac

  # časový limit třídy
  zkus "limit: doběhne" 0 spust_s_limitem 30 "$tmp/limit" true
  zkus "limit: chyba příkazu" 1 spust_s_limitem 30 "$tmp/limit" false
  zkus "limit: vypršel" 124 spust_s_limitem 1 "$tmp/limit" sleep 30

  # UDID a argumenty
  zkus "UDID" 0 over_udid 00008140-000A1B2C3D4E001C
  local u
  for u in "" "a b" "a;b" "-x" "../x" "a_b"; do
    zkus "UDID „${u}“" 2 over_udid "$u"
  done
  zkus "bez argumentů" 2 "$0"
  zkus "neznámý příkaz" 2 "$0" ABC beh3
  zkus "špatné UDID" 2 "$0" 'a;b' beh1
  zkus "--simulator bez příkazu" 2 "$0" --simulator ABC

  if [ "$chyby" != 0 ]; then
    echo "kontrakt-zarizeni --samotest: CHYBA" >&2
    exit 1
  fi
  echo "kontrakt-zarizeni --samotest: OK"
}

# --- Argumenty ---

pouziti() {
  echo "použití: tools/ios/kontrakt-zarizeni.sh [--simulator] <UDID> beh1|beh2|uklid | --samotest" >&2
  exit 2
}

if [ $# = 1 ] && [ "$1" = --samotest ]; then
  samotest
  exit 0
fi
if [ "${1:-}" = --simulator ]; then
  SIMULATOR=1
  shift
fi
[ $# = 2 ] || pouziti
UDID=$1
prikaz=$2
over_udid "$UDID" || pouziti
case "$prikaz" in
  beh1 | beh2 | uklid) ;;
  *) pouziti ;;
esac

if [ "$SIMULATOR" = 0 ]; then
  if ! TEAM=$(nacti_team_id "$XCCONFIG"); then
    echo "✖ TEAM_ID: ${XCCONFIG#"$root"/} chybí nebo má nepovolený obsah." >&2
    echo "  Povolené jsou jen prázdné řádky, komentáře // a právě jeden řádek TEAM_ID=<10 znaků týmu>" >&2
    echo "  (Xcode → Settings → Accounts; soubor je v .gitignore, docs/54 Q9)." >&2
    exit 2
  fi
fi

cd "$root"
mkdir -p "$OUT"
LOG="$OUT/$(date +%Y%m%d-%H%M%S).log"
: >"$LOG"
trap uklid_procesu EXIT
trap 'exit 1' INT TERM
[ "$SIMULATOR" = 0 ] || xcrun simctl bootstatus "$UDID" -b >/dev/null 2>&1 ||
  { echo "✖ simulátor nejde spustit" >&2; exit 2; }

case "$prikaz" in
  beh1) beh1 ;;
  beh2) dokonceni "$TRIDA_BEH2" ;;
  uklid) dokonceni "$TRIDA_UKLID" ;;
esac
