#!/usr/bin/env bash
# Ruční test R-9, cloud: záloha ladicí aplikace přes LocalTransport s is_encrypted=true nesmí nic uložit
# (docs/32 kap. 6.3, BZ-4; výsledek zapsat do docs/09, oddíl S11). Aplikace se neodinstalovává ani nemaže.
# Balíček je napevno cz.ok3nko.pokladna.debug, žádný parametr; zařízení vybírá ANDROID_SERIAL.
# Před testem je v aplikaci potřeba mít testovací tržby PG (jinak by test nic neprokázal).
# Aplikace nesmí být ve stavu stopped (jinak systém odmítne zálohu z jiného důvodu); skript ji případně spustí, a
# nepovede-li se to, skončí exit 2 (neprůkazné). Test platí jen spolu s pozitivní kontrolou (docs/09, kap. 8b).
# Kritérium „prošlo“: `bmgr backupnow` hlásí „Backup is not allowed“ (nebo ekvivalent: not eligible) a – je-li
# adresář LocalTransportu čitelný (emulátor Google APIs po `adb root`) – v něm není nic z balíčku.
# Stav správce záloh (bmgr enable, transport, nastavení) se před testem zjistí a trap ho vrátí.
# Exit: 0 = prošlo, 1 = neprošlo, 2 = chyba prostředí nebo odmítnuté potvrzení.
#
# Použití: ANDROID_SERIAL=<sériové číslo z `adb devices`> tools/android/test-zaloha-cloud.sh
set -euo pipefail
adresar=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
# shellcheck source=tools/android/lib-zaloha.sh
. "$adresar/lib-zaloha.sh"

over_zarizeni
over_balicek
potvrd "V aplikaci musí být testovací tržby PG (ne ostrá data). Test nic nemaže ani neodinstalovává." "ANO"

uloz_stav
trap vrat_stav EXIT

# „Backup is not allowed“ vrací systém i pro aplikaci ve stavu stopped: bez tohoto kroku by test prošel falešně
over_nezastavena

local_transport=$(najdi_transport 'LocalTransport')
info "transport pro test: $local_transport"
a settings put secure backup_local_transport_parameters is_encrypted=true >/dev/null
a bmgr enable true >/dev/null
a bmgr transport "'$local_transport'" >/dev/null

info "bmgr backupnow $BALICEK"
vystup=$(a bmgr backupnow "$BALICEK" 2>&1 || true)
printf '%s\n' "$vystup"

vysledek=0
if printf '%s\n' "$vystup" | grep -F "Package $BALICEK with result:" | grep -Eiq 'not allowed|not eligible|ineligible'; then
  info "bmgr: záloha odmítnuta – OK"
else
  echo "✖ bmgr backupnow nehlásí zákaz zálohy („Backup is not allowed“); záloha mohla proběhnout" >&2
  vysledek=1
fi

# prázdný adresář LocalTransportu (čitelný jen s root; bez něj kritérium podle výstupu bmgr)
dir=/data/data/com.android.localtransport/files
if [ "$(a id -u)" = "0" ]; then
  nalezeno=$(a find "$dir" -name "$BALICEK*" 2>/dev/null | wc -l | tr -d ' ')
  if [ "$nalezeno" -eq 0 ]; then
    info "LocalTransport ($dir): nic z balíčku – OK"
  else
    echo "✖ LocalTransport obsahuje $nalezeno položek balíčku $BALICEK" >&2
    vysledek=1
  fi
else
  info "adresář LocalTransportu není čitelný (adb neběží jako root); ověřeno jen výstupem bmgr"
fi

if [ "$vysledek" -eq 0 ]; then
  echo "test-zaloha-cloud: PROŠLO"
else
  echo "test-zaloha-cloud: NEPROŠLO" >&2
fi
exit "$vysledek"
