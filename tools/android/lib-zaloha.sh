#!/usr/bin/env bash
# Společné funkce skriptů test-zaloha-cloud.sh a test-zaloha-d2d.sh (docs/32 kap. 6.3, R-9). Nespouští se samostatně
# (`source`). Pravidla: balíček je napevno ladicí `cz.ok3nko.pokladna.debug` (nikdy produkční ID, žádný parametr),
# zařízení se vybírá proměnnou ANDROID_SERIAL, stav správce záloh se před testem zjistí a `trap` ho vrátí.
# Exit kódy skriptů: 0 = prošlo, 1 = neprošlo, 2 = chyba prostředí, odmítnuté potvrzení nebo NEPRŮKAZNÝ test
# (test nemohl nic prokázat; nikdy se nehlásí jako prošlo).

readonly BALICEK="cz.ok3nko.pokladna.debug"
export LC_ALL=C  # sort a comm nad seznamy souborů musí řadit stejně
TMP_ZALOHA=""
STAV_ULOZEN=0
PUVODNI_ZAPNUTO=""
PUVODNI_TRANSPORT=""
PUVODNI_LOCAL_PARAMS=""
PUVODNI_D2D=""
PUVODNI_AUTORESTORE=""
KONTROLNI_SOUBORY=0

chyba() { echo "✖ $(basename "$0"): $*" >&2; exit 2; }
neprukazne() { echo "✖ $(basename "$0"): NEPRŮKAZNÝ test (nic se neověřilo): $*" >&2; exit 2; }
info() { echo "• $*"; }

# a <příkaz na zařízení…> – `adb shell` bez CR (starší adbd vrací CRLF)
a() { adb shell "$@" | tr -d '\r'; }

# hodnota_ze_zarizeni <hodnota> – hodnoty přečtené ze zařízení se předávají zpět do vzdáleného shellu:
# povolené jen bezpečné znaky (jinak exit 2); volající je navíc dává do apostrofů
hodnota_ze_zarizeni() {
  case $1 in
    *[!A-Za-z0-9_.,=/\$-]*) chyba "nečekaná hodnota ze zařízení (nepovolené znaky): $1" ;;
  esac
  printf '%s' "$1"
}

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

# stav_stopped – vypíše true/false podle dumpsys package (aplikace nikdy nespuštěná nebo po force-stop = true)
stav_stopped() {
  a dumpsys package "$BALICEK" | grep -o 'stopped=[a-z]*' | head -1 | sed -e 's/^stopped=//'
}

# over_nezastavena – systém vrací „Backup is not allowed“ i pro aplikaci ve stavu stopped, takže před zálohou musí
# aplikace aspoň jednou běžet: stopped=true -> spustit launcher (monkey = am start launcher aktivity) a HOME
over_nezastavena() {
  local stav
  stav=$(stav_stopped)
  if [ "$stav" != "false" ]; then
    info "aplikace je ve stavu stopped ($stav), spouštím ji a vracím na HOME"
    # monkey na API 31 emulátoru skončí 251 („SYS_KEYS has no physical keys“) a aplikaci nespustí → am start
    # aktivity z launcheru (název z resolve-activity, ověřené znaky)
    local aktivita
    aktivita=$(a cmd package resolve-activity --brief -c android.intent.category.LAUNCHER "$BALICEK" | tail -1)
    aktivita=$(hodnota_ze_zarizeni "$aktivita")
    case $aktivita in
      # --activity-clear-task: jinak systém jen přenese do popředí starou úlohu (např. s dialogem oprávnění) a
      # aplikace zůstane stopped (ověřeno na API 31)
      "$BALICEK"/*) a am start -W --activity-clear-task -n "'$aktivita'" >/dev/null 2>&1 || true ;;
      *) neprukazne "launcher aktivitu $BALICEK nelze zjistit (resolve-activity: ${aktivita:-?})" ;;
    esac
    sleep 3
    adb shell input keyevent KEYCODE_HOME >/dev/null 2>&1 || true
    sleep 1
    stav=$(stav_stopped)
  fi
  [ "$stav" = "false" ] || neprukazne "aplikace zůstává ve stavu stopped (stopped=${stav:-?}); spusť ji ručně a test zopakuj"
  info "aplikace není stopped (stopped=false)"
}

je_emulator() {  # emulátor = ro.kernel.qemu (API ≤ 33) nebo ro.boot.qemu (novější) = 1
  [ "$(a getprop ro.kernel.qemu)" = "1" ] || [ "$(a getprop ro.boot.qemu)" = "1" ]
}

# potvrd <text> <slovo, které musí uživatel napsat>
# Na skutečném telefonu vždy interaktivně. Jen na emulátoru (bez dat autora) lze potvrdit neinteraktivně proměnnou
# ZALOHA_POTVRZENI_EMULATOR=<slovo> (automatizovaný běh R-9; docs/09 kap. 8b).
potvrd() {
  if [ -n "${ZALOHA_POTVRZENI_EMULATOR:-}" ]; then
    je_emulator || chyba "ZALOHA_POTVRZENI_EMULATOR platí jen na emulátoru; na telefonu potvrď interaktivně"
    [ "$ZALOHA_POTVRZENI_EMULATOR" = "$2" ] || chyba "potvrzení odmítnuto, nic se nezměnilo"
    info "potvrzeno proměnnou ZALOHA_POTVRZENI_EMULATOR (emulátor)"
    return 0
  fi
  [ -t 0 ] || chyba "potvrzení vyžaduje interaktivní terminál"
  local odpoved
  read -r -p "$1 Pro souhlas napiš $2: " odpoved
  [ "$odpoved" = "$2" ] || chyba "potvrzení odmítnuto, nic se nezměnilo"
}

# najdi_transport <regex> – plné jméno transportu z `bmgr list transports` (ověřené znaky)
najdi_transport() {
  local jmeno
  jmeno=$(a bmgr list transports | sed -e 's/^[ *]*//' | grep -E -m1 -- "$1" || true)
  [ -n "$jmeno" ] || chyba "transport /$1/ není ve výpisu bmgr list transports (zařízení bez něj test neprovede)"
  hodnota_ze_zarizeni "$jmeno"
}

# uloz_stav – zjistí a zapamatuje stav správce záloh; vrat_stav (trap EXIT) ho vrátí
uloz_stav() {
  TMP_ZALOHA=$(mktemp -d)
  case $(a bmgr enabled) in
    *"currently enabled"*) PUVODNI_ZAPNUTO=true ;;
    *) PUVODNI_ZAPNUTO=false ;;
  esac
  # Návrat do „bmgr enable false“ spustí v systému inicializaci (smazání) úložiště VŠECH transportů záloh
  # („Initializing (wiping) backup transport storage“, ověřeno na API 37). Na telefonu s vypnutou zálohou proto
  # test nespouštět – jen na emulátoru, kde nic cizího není.
  if [ "$PUVODNI_ZAPNUTO" = "false" ] && ! je_emulator; then
    rm -rf "$TMP_ZALOHA"
    TMP_ZALOHA=""
    chyba "záloha je na telefonu vypnutá; test by ji zapnul a při návratu systém smaže úložiště transportů záloh – spusť ho na emulátoru"
  fi
  PUVODNI_TRANSPORT=$(a bmgr list transports | grep -E '^ *\*' | head -1 | sed -e 's/^[ *]*//' || true)
  PUVODNI_TRANSPORT=$(hodnota_ze_zarizeni "$PUVODNI_TRANSPORT")
  PUVODNI_LOCAL_PARAMS=$(hodnota_ze_zarizeni "$(a settings get secure backup_local_transport_parameters)")
  PUVODNI_D2D=$(hodnota_ze_zarizeni "$(a settings get secure backup_enable_d2d_test_mode)")
  PUVODNI_AUTORESTORE=$(hodnota_ze_zarizeni "$(a settings get secure backup_auto_restore)")
  STAV_ULOZEN=1
  info "původní stav: bmgr enabled=$PUVODNI_ZAPNUTO, transport=${PUVODNI_TRANSPORT:-?}, local_params=$PUVODNI_LOCAL_PARAMS, d2d_test_mode=$PUVODNI_D2D, auto_restore=$PUVODNI_AUTORESTORE"
}

vrat_stav() {
  local rc=$?
  trap - EXIT
  if [ "$STAV_ULOZEN" -eq 1 ]; then
    info "vracím původní stav správce záloh"
    if [ -n "$PUVODNI_TRANSPORT" ]; then
      a bmgr transport "'$PUVODNI_TRANSPORT'" >/dev/null || echo "⚠ transport se nepodařilo vrátit ($PUVODNI_TRANSPORT)" >&2
    fi
    a bmgr enable "$PUVODNI_ZAPNUTO" >/dev/null || echo "⚠ bmgr enable $PUVODNI_ZAPNUTO selhal" >&2
    vrat_nastaveni backup_local_transport_parameters "$PUVODNI_LOCAL_PARAMS"
    vrat_nastaveni backup_enable_d2d_test_mode "$PUVODNI_D2D"
    vrat_nastaveni backup_auto_restore "$PUVODNI_AUTORESTORE"
  fi
  # kontrolní soubory D2D testu (prázdná r9-kontrola.db by mohla aplikaci zmást), jen když test skončil před odinstalací
  if [ "$KONTROLNI_SOUBORY" -eq 1 ] && adb shell pm path "$BALICEK" >/dev/null 2>&1; then
    adb shell run-as "$BALICEK" rm -f files/r9-kontrola.txt databases/r9-kontrola.db shared_prefs/r9-kontrola.xml \
      >/dev/null 2>&1 || echo "⚠ kontrolní soubory r9-kontrola.* se nepodařilo smazat" >&2
  fi
  [ -z "$TMP_ZALOHA" ] || rm -rf "$TMP_ZALOHA"
  exit "$rc"
}

# vrat_nastaveni <klíč> <původní hodnota> – `null` = nastavení neexistovalo
vrat_nastaveni() {
  if [ "$2" = "null" ] || [ -z "$2" ]; then
    a settings delete secure "$1" >/dev/null || echo "⚠ settings delete $1 selhal" >&2
  else
    a settings put secure "$1" "'$2'" >/dev/null || echo "⚠ settings put $1 selhal" >&2
  fi
}

# soubory_aplikace – seřazený seznam souborů v datech aplikace (jen ladicí sestavení, run-as)
soubory_aplikace() {
  # run-as musí fungovat, jinak by prázdný seznam vypadal jako „nic nepřibylo“
  adb shell run-as "$BALICEK" true >/dev/null 2>&1 || chyba "run-as $BALICEK selhal (není debuggable?)"
  adb shell run-as "$BALICEK" find . -type f | tr -d '\r' | LC_ALL=C sort
}
