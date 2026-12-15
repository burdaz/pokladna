#!/usr/bin/env bash
# Ruční test R-9, D2D: záloha a obnova ladicí aplikace přes D2dTransport (test mode) nesmí přenést žádná data
# (docs/32 kap. 6.3, BZ-4; výsledek zapsat do docs/09, oddíl S11). Zařízení s GMS (Motorola), D2dTransport musí být
# v `bmgr list transports`. Balíček je napevno cz.ok3nko.pokladna.debug, žádný parametr; zařízení vybírá ANDROID_SERIAL.
#
# POZOR: test obnovy vyžaduje čistou instalaci, tedy ODINSTALOVÁNÍ cz.ok3nko.pokladna.debug a nové nainstalování
# stejného APK. Tím se SMAŽOU DATA aplikace (testovací tržby PG, klíč a certifikát .p12 v AndroidKeyStore). Skript se
# před tím výslovně zeptá. Produkční aplikace cz.ok3nko.pokladna se nikdy neodinstalovává.
# Postup: soubory aplikace před testem; záloha (bmgr backupnow); stažení APK; odinstalace a instalace; soubory po čisté
# instalaci; obnova (bmgr restore); soubory po obnově.
# Kritérium „prošlo“: seznam souborů po obnově je shodný s čistou instalací (nesmí přibýt nic, zejména nic z no_backup/
# ani databáze WorkManageru). Aplikace se mezi instalací a porovnáním nespouští.
# Stav správce záloh (bmgr enable, transport, backup_enable_d2d_test_mode) se zjistí předem a trap ho vrátí.
# Exit: 0 = prošlo, 1 = neprošlo, 2 = chyba prostředí nebo odmítnuté potvrzení.
#
# Použití: ANDROID_SERIAL=<sériové číslo z `adb devices`> tools/android/test-zaloha-d2d.sh
set -euo pipefail
adresar=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
# shellcheck source=tools/android/lib-zaloha.sh
. "$adresar/lib-zaloha.sh"

over_zarizeni
over_balicek

d2d_transport=$(najdi_transport 'D2dTransport')
potvrd "Test odinstaluje $BALICEK a nainstaluje ho znovu: SMAŽE data aplikace (testovací tržby PG) a klíč/certifikát .p12 v AndroidKeyStore. Pokračovat?" "SMAZAT"

uloz_stav
trap vrat_stav EXIT

# APK (i split) se stáhne předem, aby šlo nainstalovat totéž sestavení
mkdir -p "$TMP_ZALOHA/apk"
cesty=$(adb shell pm path "$BALICEK" | tr -d '\r' | sed -e 's/^package://')
[ -n "$cesty" ] || chyba "pm path $BALICEK nevrátil žádné APK"
pocet_apk=0
while IFS= read -r cesta; do
  [ -n "$cesta" ] || continue
  adb pull "$cesta" "$TMP_ZALOHA/apk/" >/dev/null
  pocet_apk=$((pocet_apk + 1))
done <<< "$cesty"
[ "$pocet_apk" -gt 0 ] || chyba "APK se nepodařilo stáhnout"
info "staženo APK: $pocet_apk"

info "soubory aplikace před testem:"
soubory_aplikace | sed -e 's/^/    /'

info "transport pro test: $d2d_transport (backup_enable_d2d_test_mode=1)"
a settings put secure backup_enable_d2d_test_mode 1 >/dev/null
a bmgr enable true >/dev/null
a bmgr transport "$d2d_transport" >/dev/null

info "bmgr backupnow --non-incremental $BALICEK"
vystup=$(a bmgr backupnow --non-incremental "$BALICEK" 2>&1 || true)
printf '%s\n' "$vystup"

info "odinstalace a nová instalace $BALICEK"
adb uninstall "$BALICEK" >/dev/null || chyba "adb uninstall $BALICEK selhal"
if [ "$pocet_apk" -eq 1 ]; then
  adb install "$TMP_ZALOHA"/apk/*.apk >/dev/null || chyba "adb install selhal"
else
  adb install-multiple "$TMP_ZALOHA"/apk/*.apk >/dev/null || chyba "adb install-multiple selhal"
fi
over_balicek
soubory_aplikace > "$TMP_ZALOHA/cista.txt"
info "soubory po čisté instalaci: $(wc -l < "$TMP_ZALOHA/cista.txt" | tr -d ' ')"

sady=$(a bmgr list sets 2>&1 || true)
token=$(printf '%s\n' "$sady" | sed -n -E 's/^[[:space:]]*([0-9a-fA-F]+)[[:space:]]*:.*/\1/p' | head -1)
if [ -n "$token" ]; then
  info "bmgr restore $token $BALICEK"
  a bmgr restore "$token" "$BALICEK" 2>&1 || true
else
  info "bmgr list sets: žádná sada k obnově (záloha nic neuložila)"
  printf '%s\n' "$sady"
fi

soubory_aplikace > "$TMP_ZALOHA/obnovena.txt"
info "soubory po obnově: $(wc -l < "$TMP_ZALOHA/obnovena.txt" | tr -d ' ')"

vysledek=0
if diff -u "$TMP_ZALOHA/cista.txt" "$TMP_ZALOHA/obnovena.txt"; then
  info "seznam souborů po obnově je shodný s čistou instalací – OK"
else
  echo "✖ po obnově přibyly (nebo ubyly) soubory proti čisté instalaci (rozdíl výše)" >&2
  vysledek=1
fi
if grep -Eq '(^|/)no_backup/|androidx\.work|WorkDatabase|workmanager' "$TMP_ZALOHA/obnovena.txt"; then
  echo "✖ po obnově je v datech aplikace no_backup/ nebo databáze WorkManageru" >&2
  vysledek=1
fi

if [ "$vysledek" -eq 0 ]; then
  echo "test-zaloha-d2d: PROŠLO"
else
  echo "test-zaloha-d2d: NEPROŠLO" >&2
fi
exit "$vysledek"
