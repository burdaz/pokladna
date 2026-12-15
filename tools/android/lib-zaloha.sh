#!/usr/bin/env bash
# Společné funkce skriptů test-zaloha-cloud.sh a test-zaloha-d2d.sh (docs/32 kap. 6.3, R-9). Nespouští se samostatně
# (`source`). Pravidla: balíček je napevno ladicí `cz.ok3nko.pokladna.debug` (nikdy produkční ID, žádný parametr),
# zařízení se vybírá proměnnou ANDROID_SERIAL, stav správce záloh se před testem zjistí a `trap` ho vrátí.
# Exit kódy skriptů: 0 = prošlo, 1 = neprošlo, 2 = chyba prostředí nebo odmítnuté potvrzení.

readonly BALICEK="cz.ok3nko.pokladna.debug"
TMP_ZALOHA=""
STAV_ULOZEN=0
PUVODNI_ZAPNUTO=""
PUVODNI_TRANSPORT=""
PUVODNI_LOCAL_PARAMS=""
PUVODNI_D2D=""

chyba() { echo "✖ $(basename "$0"): $*" >&2; exit 2; }
info() { echo "• $*"; }

# a <příkaz na zařízení…> – `adb shell` bez CR (starší adbd vrací CRLF)
a() { adb shell "$@" | tr -d '\r'; }

over_zarizeni() {
  command -v adb >/dev/null 2>&1 || chyba "adb nenalezen (Android SDK platform-tools v PATH)"
  [ "$BALICEK" = "cz.ok3nko.pokladna.debug" ] || chyba "balíček musí být cz.ok3nko.pokladna.debug"
  local serial=${ANDROID_SERIAL:-} pocet
  if [ -z "$serial" ]; then
    pocet=$(adb devices | tr -d '\r' | awk 'NR > 1 && $2 == "device"' | wc -l | tr -d ' ')
    [ "$pocet" -eq 1 ] || chyba "připojených zařízení je $pocet; nastav ANDROID_SERIAL (adb devices)"
    serial=$(adb devices | tr -d '\r' | awk 'NR > 1 && $2 == "device" { print $1 }')
    export ANDROID_SERIAL=$serial
  fi
  adb get-state >/dev/null 2>&1 || chyba "zařízení $serial není dostupné (adb get-state)"
  info "zařízení: $serial – $(a getprop ro.product.manufacturer) $(a getprop ro.product.model), Android $(a getprop ro.build.version.release) (API $(a getprop ro.build.version.sdk))"
}

# před každým krokem: aplikace musí být nainstalována (jinak by bmgr nic neřekl)
over_balicek() {
  adb shell pm path "$BALICEK" >/dev/null 2>&1 || chyba "$BALICEK není nainstalovaný (pm path); nainstaluj ladicí sestavení"
  info "balíček: $BALICEK"
}

potvrd() {  # potvrd <text> <slovo, které musí uživatel napsat>
  [ -t 0 ] || chyba "potvrzení vyžaduje interaktivní terminál"
  local odpoved
  read -r -p "$1 Pro souhlas napiš $2: " odpoved
  [ "$odpoved" = "$2" ] || chyba "potvrzení odmítnuto, nic se nezměnilo"
}

# najdi_transport <regex> – plné jméno transportu z `bmgr list transports`
najdi_transport() {
  local jmeno
  jmeno=$(a bmgr list transports | sed -e 's/^[ *]*//' | grep -E -m1 -- "$1" || true)
  [ -n "$jmeno" ] || chyba "transport /$1/ není ve výpisu bmgr list transports (zařízení bez něj test neprovede)"
  printf '%s' "$jmeno"
}

# uloz_stav – zjistí a zapamatuje stav správce záloh; vrat_stav (trap EXIT) ho vrátí
uloz_stav() {
  TMP_ZALOHA=$(mktemp -d)
  case $(a bmgr enabled) in
    *"currently enabled"*) PUVODNI_ZAPNUTO=true ;;
    *) PUVODNI_ZAPNUTO=false ;;
  esac
  PUVODNI_TRANSPORT=$(a bmgr list transports | grep -E '^ *\*' | head -1 | sed -e 's/^[ *]*//' || true)
  PUVODNI_LOCAL_PARAMS=$(a settings get secure backup_local_transport_parameters)
  PUVODNI_D2D=$(a settings get secure backup_enable_d2d_test_mode)
  STAV_ULOZEN=1
  info "původní stav: bmgr enabled=$PUVODNI_ZAPNUTO, transport=${PUVODNI_TRANSPORT:-?}, local_params=$PUVODNI_LOCAL_PARAMS, d2d_test_mode=$PUVODNI_D2D"
}

vrat_stav() {
  local rc=$?
  trap - EXIT
  if [ "$STAV_ULOZEN" -eq 1 ]; then
    info "vracím původní stav správce záloh"
    if [ -n "$PUVODNI_TRANSPORT" ]; then
      a bmgr transport "$PUVODNI_TRANSPORT" >/dev/null || echo "⚠ transport se nepodařilo vrátit ($PUVODNI_TRANSPORT)" >&2
    fi
    a bmgr enable "$PUVODNI_ZAPNUTO" >/dev/null || echo "⚠ bmgr enable $PUVODNI_ZAPNUTO selhal" >&2
    vrat_nastaveni backup_local_transport_parameters "$PUVODNI_LOCAL_PARAMS"
    vrat_nastaveni backup_enable_d2d_test_mode "$PUVODNI_D2D"
  fi
  [ -z "$TMP_ZALOHA" ] || rm -rf "$TMP_ZALOHA"
  exit "$rc"
}

# vrat_nastaveni <klíč> <původní hodnota> – `null` = nastavení neexistovalo
vrat_nastaveni() {
  if [ "$2" = "null" ] || [ -z "$2" ]; then
    a settings delete secure "$1" >/dev/null || echo "⚠ settings delete $1 selhal" >&2
  else
    a settings put secure "$1" "$2" >/dev/null || echo "⚠ settings put $1 selhal" >&2
  fi
}

# soubory_aplikace – seznam souborů v datech aplikace (jen ladicí sestavení, run-as)
soubory_aplikace() {
  # run-as musí fungovat, jinak by prázdný seznam vypadal jako „nic nepřibylo“
  adb shell run-as "$BALICEK" true >/dev/null 2>&1 || chyba "run-as $BALICEK selhal (není debuggable?)"
  adb shell run-as "$BALICEK" find . -type f | tr -d '\r' | sort
}
