#!/usr/bin/env bash
# Kontrola manifestu a XML pravidel Androidu (docs/32 kap. 6.2, PR 7c; docs/27 kap. 4.4). Blokující krok CI.
# Vstup: sestavené APK (debug i release) – rozhoduje artefakt, ne zdroj: `aapt2 dump xmltree` (manifest i
# res/xml/…; název souboru se hledá přes `aapt2 dump resources`, release APK má zkrácené názvy `res/4j.xml`)
# a `aapt2 dump resources`. Navíc zdrojový grep M10 (levná první vrstva).
#   M1  application: allowBackup=false, dataExtractionRules, networkSecurityConfig; zakázáno usesCleartextTraffic,
#       sharedUserId, backupAgent, fullBackupOnly, backupInForeground, testOnly; release bez debuggable;
#       property android.app.backup.PROPERTY_USE_RESTRICTED_BACKUP_MODE = true (přesný název i hodnota)
#   M2  android:process jen na cz.ok3nko.pokladna.ZkusebniActivity v procesu :zkouska (docs/45 kap. 4): právě jeden
#       element, exported=false, bez intent-filter, taskAffinity a launchMode; nikde multiprocess=true
#   M3  žádné directBootAware=true ani defaultToDeviceProtectedStorage
#   M4  exportované komponenty jen přesné dvojice (FQCN, permission): MainActivity (bez oprávnění),
#       androidx.profileinstaller.ProfileInstallReceiver (DUMP), od 7d2 androidx.work…SystemJobService
#       (BIND_JOB_SERVICE); cokoli jiného = chyba
#   M4b MainActivity (právě jedna, jako activity) má právě jeden intent-filter jen s action MAIN a category LAUNCHER:
#       žádné VIEW, BROWSABLE, SEND, data ani autoVerify (aplikace nepřijímá odkazy ani soubory zvenku)
#   M5  bez SystemForegroundService, DiagnosticsReceiver, androidx.work.WorkManagerInitializer
#       a androidx.emoji2.text.EmojiCompatInitializer (hledá písmo ve službách Google Play)
#   M6  NSC: cleartextTrafficPermitted=false, kotvy jen system, žádné debug-overrides, src=user ani jiná kotva
#   M7  data_extraction_rules: tři sekce (cloud-backup, device-transfer, cross-platform-transfer platform=ios),
#       v každé 9 domén exclude path=".", žádné include, platform-specific-params (bundleId, teamId = konstanta
#       TEAM_ID v kontrola-manifestu.py, contentVersion=0)
#   M8  allowlist uses-permission (INTERNET, ACCESS_NETWORK_STATE, WAKE_LOCK, RECEIVE_BOOT_COMPLETED,
#       POST_NOTIFICATIONS, BLUETOOTH_CONNECT, BLUETOOTH_SCAN,
#       <appId>.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION se signature)
#       + denylist (FOREGROUND_SERVICE*, *LOCATION*, REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, SCHEDULE_EXACT_ALARM, USE_EXACT_ALARM, QUERY_ALL_PACKAGES, SYSTEM_ALERT_WINDOW)
#   M8b (docs/47 kap. 10.3) BLUETOOTH_SCAN jen s usesPermissionFlags přesně neverForLocation (0x10000); SCAN ani
#       CONNECT nikdy s maxSdkVersion; platí pro všechny tagy uses-permission*
#   M8c uses-feature android.hardware.bluetooth* jen s required=false
#   M9  provider FileKitu: FILE_PROVIDER_PATHS -> xml/filekit_file_paths jen s cache-path export-logu/, uctenky/
#       a export-csv/ (každá nejvýš jednou)
#   M10 (zdroje) žádné setForeground(, setForegroundAsync( ani getForegroundInfo v `<modul>/src/**/*.kt|*.java`
#       kromě testových sad (`src/*Test`, `src/test`, `src/testDebug`; vč. jvmCommon, který jde přes srcDir do
#       androidMain); komentáře se nevynechávají (stačí přeformulovat)
#   Výpis aapt2 xmltree se čte přísně (jen řádky N:/E:/A:, bez duplicitních atributů, hodnoty podle gramatiky;
#   cokoli jiného = chyba nástroje, exit 2)
# Nástroje: aapt2 z AAPT2, jinak nejnovější $ANDROID_HOME (nebo $ANDROID_SDK_ROOT)/build-tools/*/aapt2, jinak PATH.
# --aab <soubor>: `bundletool dump manifest` + `bundletool build-apks --mode=universal` podepsané JEN ladicím
#   keystore (soubor debug.keystore: $ANDROID_DEBUG_KEYSTORE, jinak ~/.android/debug.keystore; heslo jen přes
#   soubor, nikdy v argumentech, nikdy produkční klíč) a nad výsledným APK stejná pravidla. bundletool z BUNDLETOOL
#   (cesta k bundletool nebo .jar), jinak z PATH. CI AAB nesestavuje; volá ho autor nad podepsaným AAB (docs/21).
# Exit: 0 = v pořádku, 1 = porušení, 2 = chyba (chybí nástroj, APK, nečitelný výstup, špatné argumenty).
# Logika je v kontrola-manifestu.py (python3 -I, jen standardní knihovna, jako check-apk-prostredi.sh).
#
# Použití:
#   tools/ci/kontrola-manifestu.sh                                  # výchozí: androidApp/build/outputs/apk/{debug,release}
#   tools/ci/kontrola-manifestu.sh --debug-metadata <json> --release-metadata <json>
#   tools/ci/kontrola-manifestu.sh --debug <apk> --release <apk>
#   tools/ci/kontrola-manifestu.sh --aab <soubor.aab>               # univerzální APK z AAB, ladicí podpis
#   tools/ci/kontrola-manifestu.sh --jen-zdroje                     # jen M10
#   tools/ci/kontrola-manifestu.sh --samotest                       # pravidla nad falešným aapt2 a bundletool
set -euo pipefail
adresar=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd) || { echo "kontrola-manifestu: adresář skriptu nenalezen" >&2; exit 2; }
if ! command -v python3 >/dev/null 2>&1; then
  echo "kontrola-manifestu: python3 nenalezen" >&2
  exit 2
fi
# cesty zadané jako argumenty se před `cd` do kořene repa převedou na absolutní (relativní k aktuálnímu adresáři)
args=()
while [ "$#" -gt 0 ]; do
  case $1 in
    --debug | --release | --debug-metadata | --release-metadata | --aab)
      args+=("$1")
      if [ "$#" -ge 2 ]; then
        cesta=$2
        case $cesta in /*) ;; *) cesta="$PWD/$cesta" ;; esac
        args+=("$cesta")
        shift 2
      else
        shift
      fi
      ;;
    *)
      args+=("$1")
      shift
      ;;
  esac
done
# výchozí cesty (bez argumentů) jsou relativní ke kořeni repa
if top=$(git rev-parse --show-toplevel 2>/dev/null) && [ -n "$top" ]; then
  cd "$top" || exit 2
fi
exec python3 -I "$adresar/kontrola-manifestu.py" ${args[@]+"${args[@]}"}
