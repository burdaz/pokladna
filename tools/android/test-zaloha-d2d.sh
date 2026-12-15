#!/usr/bin/env bash
# Ruční test R-9, D2D: záloha a obnova ladicí aplikace přes D2dTransport (test mode) nesmí přenést žádná data
# (docs/32 kap. 6.3, BZ-4; výsledek zapsat do docs/09, oddíl S11). Zařízení s GMS (Motorola), D2dTransport musí být
# v `bmgr list transports`. Balíček je napevno cz.ok3nko.pokladna.debug, žádný parametr; zařízení vybírá ANDROID_SERIAL.
#
# POZOR: test obnovy vyžaduje čistou instalaci, tedy ODINSTALOVÁNÍ cz.ok3nko.pokladna.debug a nové nainstalování
# stejného APK. Tím se SMAŽOU DATA aplikace (testovací tržby PG, klíč a certifikát .p12 v AndroidKeyStore). Skript se
# před tím výslovně zeptá. Produkční aplikace cz.ok3nko.pokladna se nikdy neodinstalovává. Stažené APK zůstane v
# dočasném adresáři, dokud se instalace nepovede (při selhání se jeho cesta vypíše a adresář se nemaže).
# Postup: aplikace se spustí (nesmí být stopped), uloží se seznam souborů „před“ (musí být neprázdný); záloha
# (bmgr backupnow musí skončit „Success“); stažení APK; vypnutí automatické obnovy; odinstalace a instalace; seznam
# po čisté instalaci (aplikace se nespouští); obnova (bmgr restore musí skončit „restoreFinished: 0“); seznam po obnově.
# Kritérium „prošlo“: po obnově není v datech aplikace žádný soubor ze seznamu „před“ (mimo soubory, které jsou i v
# čisté instalaci) a nic z no_backup/ ani databáze WorkManageru.
# NEPRŮKAZNÝ test = exit 2 (záloha odmítnutá „not allowed“, žádná sada k obnově, obnova bez restoreFinished: 0, prázdný
# seznam „před“): nic se neprokázalo a výsledek se NIKDY nehlásí jako prošlo. Test platí jen spolu s pozitivní kontrolou
# (docs/09, kap. 8b): build s allowBackup="true" bez dataExtractionRules musí skončit NEPROŠLO.
# Stav správce záloh (bmgr enable, transport, backup_enable_d2d_test_mode, backup_auto_restore) se zjistí předem a trap
# ho vrátí.
# Exit: 0 = prošlo, 1 = neprošlo, 2 = chyba prostředí, odmítnuté potvrzení nebo neprůkazný test.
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

over_nezastavena
# kontrolní soubory ve všech zálohovaných doménách (file, database, sharedpref): bez nich by na čisté instalaci bez
# tržeb byly v datech jen soubory z no_backup/ (vyloučené vždy) a test by pravidla domén neprověřil
adb shell run-as "$BALICEK" mkdir -p files databases shared_prefs >/dev/null \
  || chyba "run-as mkdir selhal (kontrolní soubory nelze vytvořit)"
KONTROLNI_SOUBORY=1
for kontrolni in files/r9-kontrola.txt databases/r9-kontrola.db shared_prefs/r9-kontrola.xml; do
  adb shell run-as "$BALICEK" touch "$kontrolni" >/dev/null || chyba "run-as touch $kontrolni selhal"
done
soubory_aplikace > "$TMP_ZALOHA/pred.txt"
pocet_pred=$(wc -l < "$TMP_ZALOHA/pred.txt" | tr -d ' ')
[ "$pocet_pred" -gt 0 ] || neprukazne "aplikace nemá žádné soubory (není co testovat); spusť ji a vytvoř testovací tržby PG"
info "soubory aplikace před testem ($pocet_pred):"
sed -e 's/^/    /' "$TMP_ZALOHA/pred.txt"

info "transport pro test: $d2d_transport (backup_enable_d2d_test_mode=1)"
a settings put secure backup_enable_d2d_test_mode 1 >/dev/null
a bmgr enable true >/dev/null
a bmgr transport "'$d2d_transport'" >/dev/null

info "bmgr backupnow --non-incremental $BALICEK"
vystup=$(a bmgr backupnow --non-incremental "$BALICEK" 2>&1) || vystup="$vystup"$'\n'"(bmgr skončil s chybou)"
printf '%s\n' "$vystup"
# rozhoduje řádek balíčku („Package … with result: …“), ne souhrn „Backup finished with result: Success“,
# který systém vypíše i po odmítnutí balíčku transportem
radek_balicku=$(printf '%s\n' "$vystup" | grep -F "Package $BALICEK with result:" || true)
if printf '%s\n' "$radek_balicku" | grep -q 'with result: Success$'; then
  info "záloha proběhla (Success) – lze ověřit obnovu"
elif printf '%s\n' "$radek_balicku" | grep -qi 'not allowed'; then
  neprukazne "záloha odmítnuta (Backup is not allowed); stopped=$(stav_stopped). Nelze ověřit, že by obnova nic nepřenesla – zkontroluj pozitivní kontrolu (build s allowBackup=true)"
else
  chyba "bmgr backupnow neskončil výsledkem Success ani „not allowed“ (výpis výše)"
fi

# APK (i split) se stáhne předem, aby šlo nainstalovat totéž sestavení; adresář se při selhání instalace nemaže
tmp_apk=$(mktemp -d)
cesty=$(adb shell pm path "$BALICEK" | tr -d '\r' | sed -e 's/^package://')
[ -n "$cesty" ] || chyba "pm path $BALICEK nevrátil žádné APK (adresář: $tmp_apk)"
pocet_apk=0
while IFS= read -r cesta; do
  [ -n "$cesta" ] || continue
  adb pull "$cesta" "$tmp_apk/" >/dev/null || chyba "adb pull $cesta selhal (adresář: $tmp_apk)"
  pocet_apk=$((pocet_apk + 1))
done <<< "$cesty"
[ "$pocet_apk" -gt 0 ] || chyba "APK se nepodařilo stáhnout (adresář: $tmp_apk)"
info "staženo APK: $pocet_apk ($tmp_apk)"

# automatická obnova při instalaci by dala data zpět dřív, než se změří „čistá instalace“
a settings put secure backup_auto_restore 0 >/dev/null

info "odinstalace a nová instalace $BALICEK"
adb uninstall "$BALICEK" >/dev/null || chyba "adb uninstall $BALICEK selhal; APK zůstalo v $tmp_apk"
if [ "$pocet_apk" -eq 1 ]; then
  adb install "$tmp_apk"/*.apk >/dev/null || chyba "adb install selhal; APK pro ruční instalaci: $tmp_apk"
else
  adb install-multiple "$tmp_apk"/*.apk >/dev/null || chyba "adb install-multiple selhal; APK pro ruční instalaci: $tmp_apk"
fi
rm -rf "$tmp_apk"
over_balicek
soubory_aplikace > "$TMP_ZALOHA/cista.txt"
pocet_cista=$(wc -l < "$TMP_ZALOHA/cista.txt" | tr -d ' ')
info "soubory po čisté instalaci: $pocet_cista"
if [ "$pocet_cista" -ne 0 ]; then
  echo "⚠ čistá instalace není prázdná (automatická obnova nebo spuštění aplikace?); porovnání se provede jen proti ní" >&2
  # soubor z původní aplikace už v čisté instalaci = obnova mohla proběhnout při instalaci; kritérium by ho vyřadilo
  if [ -n "$(comm -12 "$TMP_ZALOHA/pred.txt" "$TMP_ZALOHA/cista.txt")" ]; then
    comm -12 "$TMP_ZALOHA/pred.txt" "$TMP_ZALOHA/cista.txt" | sed -e 's/^/    /' >&2
    neprukazne "čistá instalace obsahuje soubory původní aplikace (výpis výše) – obnova při instalaci nelze vyloučit"
  fi
fi

sady=$(a bmgr list sets 2>&1) || sady="$sady"
token=$(printf '%s\n' "$sady" | sed -n -E 's/^[[:space:]]*([0-9a-fA-F]+)[[:space:]]*:.*/\1/p' | head -1)
if [ -z "$token" ]; then
  printf '%s\n' "$sady"
  neprukazne "bmgr list sets nevrátil žádnou sadu k obnově (záloha nic neuložila)"
fi
info "bmgr restore $token $BALICEK"
obnova=$(a bmgr restore "$token" "$BALICEK" 2>&1) || obnova="$obnova"$'\n'"(bmgr skončil s chybou)"
printf '%s\n' "$obnova"
printf '%s\n' "$obnova" | grep -q 'restoreFinished: 0' || neprukazne "obnova neskončila „restoreFinished: 0“ (výpis výše)"

soubory_aplikace > "$TMP_ZALOHA/obnovena.txt"
info "soubory po obnově: $(wc -l < "$TMP_ZALOHA/obnovena.txt" | tr -d ' ')"

# soubory ze seznamu „před“, které se po obnově objevily a nejsou v čisté instalaci
comm -12 "$TMP_ZALOHA/pred.txt" "$TMP_ZALOHA/obnovena.txt" | comm -23 - "$TMP_ZALOHA/cista.txt" > "$TMP_ZALOHA/preneseno.txt"

vysledek=0
if [ -s "$TMP_ZALOHA/preneseno.txt" ]; then
  echo "✖ obnova přenesla soubory z původní aplikace:" >&2
  sed -e 's/^/    /' "$TMP_ZALOHA/preneseno.txt" >&2
  vysledek=1
fi
if ! diff -u "$TMP_ZALOHA/cista.txt" "$TMP_ZALOHA/obnovena.txt"; then
  echo "✖ seznam souborů po obnově se liší od čisté instalace (rozdíl výše)" >&2
  vysledek=1
fi
if grep -Eq '(^|/)no_backup/|androidx\.work|WorkDatabase|workmanager' "$TMP_ZALOHA/obnovena.txt"; then
  echo "✖ po obnově je v datech aplikace no_backup/ nebo databáze WorkManageru" >&2
  vysledek=1
fi

if [ "$vysledek" -eq 0 ]; then
  echo "test-zaloha-d2d: PROŠLO (platí jen s pozitivní kontrolou, docs/09 kap. 8b)"
else
  echo "test-zaloha-d2d: NEPROŠLO" >&2
fi
exit "$vysledek"
