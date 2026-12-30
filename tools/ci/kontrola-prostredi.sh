#!/usr/bin/env bash
# Kontrola míst, kde vzniká prostředí EET (docs/27 kap. 4.3, P3 A). Blokující krok CI.
# Pojistka proti omylu (i agenta), ne bezpečnostní hranice; primární kontrolou výsledku je
# tools/release/check-apk-prostredi.sh a runtime pojistka v shared (prostredi/OvereneProstredi.kt).
#   P1  `vyhodnot(`, `VstupyPojistky(`, `provedStart(` (i odkaz `::`) jen v OvereneProstredi.kt, Start.kt,
#       adaptérech VstupyPojistky.{android,ios}.kt a di/PokladnaDi.{android,ios}.kt; výjimka kdekoli jen přesně
#       `KontrolaProstrediCertifikatu.vyhodnot(` (N-4 certifikátu z eet, PR 4b);
#       druh procesu (docs/45 kap. 3.1): `getProcessName`, `druhProcesu(`, `PRIPONA_PROCESU_ZKOUSKY` jen v adaptéru
#       VstupyPojistky.android.kt
#   P2  `SestaveniInfo(` (i `::SestaveniInfo`) jen v prostredi/Start.kt (modulyGrafu) a v souboru třídy
#   P3  `setOf/listOf/arrayOf(EetEnvironment.` (i mutableSetOf/hashSetOf/mutableListOf …), `buildSet`/`buildList`
#       s `EetEnvironment.` na témže řádku, `EetEnvironment.entries/values`,
#       `ktorEetOdesilacFactory(`, `OtevreniParametry(` jen v di/ModulyProstredi.kt (PR 5–6);
#       výjimka DiagnostikaScreen.kt, a to jen přesně `ktorEetOdesilacFactory(setOf(EetEnvironment.PLAYGROUND))`
#       a bez `PRODUKCE`; `PovolenaDb(` jen v prostredi/OvereneProstredi.kt; `startKoin(`/`startKoin {`
#       a `spustitPokladnaDi(` (i `::`) jen v di/PokladnaDi.kt a prostredi/Start.kt;
#       `KlicoveUloziste(`, `SpravaKlicuPlatforma(`, `PlanovacWorkManager(` (i `::`; docs/45 kap. 4) jen v di/ModulyProstredi.kt
#       (modulOdesilani), DiagnostikaScreen.kt, certifikat/{SpravaKlicuPlatforma,DiagnostikaCertifikatuViewModel}.kt,
#       di/PokladnaDi.android.kt a pozadi/PlanovacWorkManager.kt (definice);
#       `zarizeniTrezor(` (i `::`; docs/56 kap. 3.3) jen v di/PlatformaPozadi.ios.kt a di/PokladnaDi.android.kt
#   P4 aliasy a hvězdičky: import EetEnvironment `as` / `.*` / `.<člen>`, import `as` u ktorEetOdesilacFactory,
#       koinApplication a zarizeniTrezor,
#       alias OvereneProstredi/SestaveniInfo/PovolenaDb (import `as`, typealias) – všude; Swift bez `EetEnvironment`
#   P5  `isDebugBinary`, `FLAG_DEBUGGABLE`, `jeLadiciSestaveni`, `BuildConfig.DEBUG` jen v adaptérech
#   P6  žádný přepis vstupu z Xcode (Gradle property kotlin.env…Override) v `**/*.kts`, `**/gradle.properties`,
#       iosApp, workflow a skriptech `tools/`; žádné `"-g"` ani `debuggable`/`isDebuggable` v `**/*.kts`
#       a manifestech; v `**/gradle.properties` navíc ani volné `-g`
#   P7  ID_PRODUKCE/ID_LADICI (OvereneProstredi.kt) = applicationId (+ applicationIdSuffix) v
#       androidApp/build.gradle.kts = release_id (+ `.debug`) v tools/release/check-bundle-id.sh
#   P8  vývojové náhrady (docs/32 kap. 8a.2): balíček `cz.ok3nko.pokladna.vyvoj` (deklarace, import, adresář `vyvoj/`)
#       jen v androidApp/src/debug/** (a testech androidApp/src/testDebug/**) a v androidApp/src/release/…/vyvoj/
#       VyvojovaPlatforma.kt, kde smí být jen `vyvojoveModuly() = emptyList()`; `vyvojoveModuly` navíc v PokladnaApplication.kt.
#       Release sada = allowlist řádků; v androidApp/build.gradle.kts zákaz sourceSets/srcDir/src/debug.
#       Regexy jsou jen pojistka proti omylu (zápis s backticky nebo mezerami v názvu balíčku je obejde);
#       SKUTEČNOU kontrolou je dex release: tools/release/check-apk-vyvoj.sh (CI)
#   P9  původ instalace na iPhonu (docs/54 kap. 4): zjišťování (`mobileprovision`, `isiOSAppOnMac`, `jeSimulatorIos`)
#       jen v prostredi/InstalaceIos.kt, adaptéru VstupyPojistky.ios.kt a obou prostredi/Simulator.kt;
#       hodnoty `InstalaceIos.X` (i entries/valueOf a enumValueOf<InstalaceIos>) jen v OvereneProstredi.kt,
#       InstalaceIos.kt a obou adaptérech; `NEPOUZIVA_SE` (pustí release bez zjišťování) jen v OvereneProstredi.kt
#       a v adaptéru VstupyPojistky.android.kt; aliasy a import členů hlídá P4
#   P10 izolace zkušebního grafu na iPhonu (docs/56 kap. 3.3); jen shared/src/commonMain a shared/src/ios*Main (Android má
#       pro zkoušku vlastní proces): `koinApplication` (i composable `KoinApplication(`) jen v zkouska/ZkusebniBeh.kt;
#       modul Koinu nikdy jako `val` (drží vytvořené singletony, dva grafy by je sdílely), jen jako funkce;
#       globální Koin (`KoinPlatform…`, `GlobalContext`, `KoinComponent`, `KoinScopeComponent`, `by inject(`, `inject<`, `loadKoinModules`, `unloadKoinModules`, `stopKoin`,
#       import `org.koin.mp.` a `org.koin.core.context.`) jen v di/PokladnaDi.ios.kt, di/PlatformaPozadi.ios.kt,
#       pozadi/PraceNaPozadiIos.kt a di/PokladnaDi.kt
#   P11 zapnutí PRODUKCE na iPhonu (docs/54 kap. 8.2): `PRODUKCE_POVOLENA_IOS` definovaná právě jednou, v
#       di/PlatformaPozadi.ios.kt jako `private const val … = true|false` (literál, nic dalšího na řádku)
# Čísla pravidel nejsou kódy blokace v aplikaci („PROSTŘEDÍ-P11“ = vývojová instalace, docs/54 kap. 4.3).
# Rozsah P1–P5, P9 a P11: `shared/src/**/*.kt`, `androidApp/src/**/*.kt` (i src/debug, src/release), `iosApp/**/*.swift`;
# testové zdroje (`<modul>/src/*Test`, `<modul>/src/test`, ukotveno ke kořeni modulu) vyňaté. Povolené soubory přesnou celou cestou.
# Komentáře se nevynechávají (zákaz platí i pro ně – stačí je přeformulovat). Literály
# `EetEnvironment.PRODUKCE/PLAYGROUND` v porovnáních (UI, B-2, pruh TEST) jsou legitimní a nehlídají se.
# Exit: 0 = v pořádku, 1 = porušení, 2 = chyba (git, prázdný rozsah, nečitelné konstanty).
#
# Použití:
#   tools/ci/kontrola-prostredi.sh             # kontrola sledovaných souborů (git grep)
#   tools/ci/kontrola-prostredi.sh --samotest  # ověří pravidla na dočasném git repu
set -euo pipefail
if ! top=$(git rev-parse --show-toplevel 2>/dev/null) || [ -z "$top" ]; then
  echo "kontrola-prostredi: není git repozitář (git rev-parse selhal)" >&2
  exit 2
fi
cd "$top" || exit 2

SH=shared/src/commonMain/kotlin/cz/ok3nko/pokladna
OP=$SH/prostredi/OvereneProstredi.kt
ST=$SH/prostredi/Start.kt
SI=$SH/prostredi/SestaveniInfo.kt
MP=$SH/di/ModulyProstredi.kt
PD=$SH/di/PokladnaDi.kt
DG=$SH/DiagnostikaScreen.kt
VA=shared/src/androidMain/kotlin/cz/ok3nko/pokladna/prostredi/VstupyPojistky.android.kt
VI=shared/src/iosMain/kotlin/cz/ok3nko/pokladna/prostredi/VstupyPojistky.ios.kt
DA=shared/src/androidMain/kotlin/cz/ok3nko/pokladna/di/PokladnaDi.android.kt
DI=shared/src/iosMain/kotlin/cz/ok3nko/pokladna/di/PokladnaDi.ios.kt
GA=androidApp/build.gradle.kts
BI=tools/release/check-bundle-id.sh
VR=androidApp/src/release/kotlin/cz/ok3nko/pokladna/vyvoj/VyvojovaPlatforma.kt
PA=androidApp/src/main/kotlin/cz/ok3nko/pokladna/PokladnaApplication.kt
SK=$SH/certifikat/SpravaKlicuPlatforma.kt
DC=$SH/certifikat/DiagnostikaCertifikatuViewModel.kt
PW=shared/src/androidMain/kotlin/cz/ok3nko/pokladna/pozadi/PlanovacWorkManager.kt
IZ=shared/src/iosMain/kotlin/cz/ok3nko/pokladna/prostredi/InstalaceIos.kt
SS=shared/src/iosSimulatorArm64Main/kotlin/cz/ok3nko/pokladna/prostredi/Simulator.kt
SA=shared/src/iosArm64Main/kotlin/cz/ok3nko/pokladna/prostredi/Simulator.kt
PI=shared/src/iosMain/kotlin/cz/ok3nko/pokladna/di/PlatformaPozadi.ios.kt
PN=shared/src/iosMain/kotlin/cz/ok3nko/pokladna/pozadi/PraceNaPozadiIos.kt
ZB=$SH/zkouska/ZkusebniBeh.kt

ZDROJE=( ':(glob)shared/src/**/*.kt' ':(glob)androidApp/src/**/*.kt' ':(glob)iosApp/**/*.swift'
  ':(exclude,glob)*/src/*Test/**' ':(exclude,glob)*/src/test/**' )
SWIFT=( ':(glob)iosApp/**/*.swift' )
# P10: společný a iOS kód; Android má pro zkoušku vlastní proces
IZOLACE=( ':(glob)shared/src/commonMain/**/*.kt' ':(glob)shared/src/ios*Main/**/*.kt' )
# P6a (přepis vstupu z Xcode): build soubory, iosApp, workflow a skripty; P6b (-g, debuggable): build soubory
OVERRIDE=( ':(glob)**/*.kts' ':(glob)**/gradle.properties' ':(glob)iosApp/**' ':(glob).github/workflows/**'
  ':(glob)tools/**/*.sh' ':(exclude,literal)tools/ci/kontrola-prostredi.sh' )
BUILD_KTS=( ':(glob)**/*.kts' ':(glob)**/AndroidManifest.xml' )
BUILD_PROP=( ':(glob)**/gradle.properties' )

S='[[:space:]]*'
K='([^A-Za-z0-9_]|$)'
P1_VZOR="(vyhodnot|VstupyPojistky|provedStart)$S\\(|::$S(vyhodnot|VstupyPojistky|provedStart)$K"
P1_N4='KontrolaProstrediCertifikatu.vyhodnot('
P1_DRUH_VZOR="[pP]rocessName|druhProcesu$S\\(|PRIPONA_PROCESU_ZKOUSKY"
P3_KLICE_VZOR="(^|[^A-Za-z0-9_])(KlicoveUloziste|SpravaKlicuPlatforma|PlanovacWorkManager)$S\\(|::$S(KlicoveUloziste|SpravaKlicuPlatforma|PlanovacWorkManager)$K"
P3_TREZOR_VZOR="(^|[^A-Za-z0-9_])zarizeniTrezor$S\\(|::${S}zarizeniTrezor$K"
P10_GRAF_VZOR="(^|[^A-Za-z0-9_])[kK]oin(Multiplatform)?Application(Preview)?$S[({]|::${S}koinApplication$K|KoinApplication$S\\.$S(init|Companion)$K"
P10_MODUL_VZOR="(^|[^A-Za-z0-9_])va[lr][[:space:]][^=]*(=|by[[:space:]]+lazy$S(\\([^)]*\\)$S)?\\{)$S(listOf$S\\($S)?module$S[({]|(^|[^A-Za-z0-9_])va[lr][[:space:]][^=]*:$S(List$S<$S)?Module$S>?$S(=|by[[:space:]]|$)"
P10_GLOBALNI_VZOR="KoinPlatform|GlobalContext|Koin(Scope)?Component|by[[:space:]]+inject$S[(<{]|(^|[^A-Za-z0-9_])inject$S<|loadKoinModules|stopKoin|import[[:space:]]+\`?org\`?\\.\`?koin\`?\\.(\`?mp\`?\\.|\`?core\`?\\.\`?context\`?\\.)"
P2_VZOR="SestaveniInfo$S\\(|::${S}SestaveniInfo$K"
P3_VZOR="([sS]etOf|[lL]istOf|[aA]rrayOf)$S(<${S}EetEnvironment$S>)?$S\\($S([A-Za-z0-9_.]*\\.)?EetEnvironment\\.|build(Set|List)$S[<({].*EetEnvironment\\.|EetEnvironment\\.(entries|values)|ktorEetOdesilacFactory$S\\(|::${S}ktorEetOdesilacFactory$K|OtevreniParametry$S\\(|::${S}OtevreniParametry$K"
P3_DIAG='ktorEetOdesilacFactory(setOf(EetEnvironment.PLAYGROUND))'
P3_DB_VZOR="PovolenaDb$S\\(|::${S}PovolenaDb$K"
P3_KOIN_VZOR="(startKoin|spustitPokladnaDi)$S[({]|::$S(startKoin|spustitPokladnaDi)$K"
I="import[[:space:]]+[A-Za-z0-9_.\`]*"
P4_VZOR="${I}EetEnvironment\`?[[:space:]]+as([[:space:]]|$)|${I}EetEnvironment\`?\\.|${I}(ktorEetOdesilacFactory|koinApplication|zarizeniTrezor)\`?[[:space:]]+as([[:space:]]|$)|${I}(OvereneProstredi|SestaveniInfo|PovolenaDb|InstalaceIos)\`?[[:space:]]+as([[:space:]]|$)|${I}InstalaceIos\`?\\.|typealias[^=]*=$S[A-Za-z0-9_.\`]*(EetEnvironment|OvereneProstredi|SestaveniInfo|PovolenaDb|InstalaceIos)$K"
P5_VZOR='isDebugBinary|FLAG_DEBUGGABLE|jeLadiciSestaveni|BuildConfig\.DEBUG'
P9_ZJISTENI_VZOR='mobileprovision|isiOSAppOnMac|jeSimulatorIos'
P9_HODNOTY_VZOR="InstalaceIos\`?$S(\\.|::)$S\`?([A-Z][A-Z_]+|entries|values|valueOf)|enum(ValueOf|Values|Entries)$S<[A-Za-z0-9_.\`]*InstalaceIos"
P9_ANDROID_VZOR='NEPOUZIVA_SE'
P11_VZOR="va[lr][[:space:]]+\`?PRODUKCE_POVOLENA_IOS$K"
# P6: přepis vstupu (kotlin.env…Override.*), přepínač -g (v kts v uvozovkách, v properties volně), debuggable
P6A_VZOR='env[O]verride'
P6B_VZOR='"-g"|[dD]ebuggable'
P6C_VZOR='"-g"|(^|[[:space:]=,])-g([[:space:],]|$)|[dD]ebuggable'

poruseni=0

# rozsah <název> <pathspec…> – rozsah nesmí být prázdný (přejmenovaný modul by pravidlo tiše vypnul)
rozsah() {
  local nazev=$1 pocet
  shift
  pocet=$(git ls-files -- "$@" | wc -l | tr -d ' ') || { echo "kontrola-prostredi: git ls-files selhal ($nazev)" >&2; exit 2; }
  [ "$pocet" -gt 0 ] || { echo "kontrola-prostredi: $nazev – žádné soubory v rozsahu" >&2; exit 2; }
}

# hledej <název> <popis> <vzor> <pathspec…> – shoda = porušení
hledej() {
  local nazev=$1 popis=$2 vzor=$3 rc
  shift 3
  set +e
  git grep -n -E -e "$vzor" -- "$@"
  rc=$?
  set -e
  case $rc in
    0) echo "kontrola-prostredi: PORUŠENÍ $nazev – $popis" >&2; poruseni=$((poruseni + 1)) ;;
    1) ;;
    *) echo "kontrola-prostredi: git grep selhal ($nazev, $rc)" >&2; exit 2 ;;
  esac
}

# mimo <název> <popis> <vzor> [povolený soubor…] – vzor v rozsahu ZDROJE jen v povolených souborech
mimo() {
  local nazev=$1 popis=$2 vzor=$3 p
  shift 3
  local vyjimky=()
  for p in "$@"; do vyjimky+=( ":(exclude,literal)$p" ); done
  hledej "$nazev" "$popis" "$vzor" "${ZDROJE[@]}" ${vyjimky[@]+"${vyjimky[@]}"}
}

# izolace <název> <popis> <vzor> [povolený soubor…] – totéž v rozsahu IZOLACE (P10)
izolace() {
  local ZDROJE=( "${IZOLACE[@]}" )
  mimo "$@"
}

# konstanta <název> <soubor> <sed výraz> – právě jedna neprázdná hodnota, jinak exit 2
konstanta() {
  local nazev=$1 soubor=$2 vyraz=$3 hodnoty pocet
  [ -r "$soubor" ] || { echo "kontrola-prostredi: P7 – nečitelný $soubor" >&2; exit 2; }
  hodnoty=$(sed -n -E "$vyraz" "$soubor") || { echo "kontrola-prostredi: P7 – sed selhal ($soubor)" >&2; exit 2; }
  pocet=$(printf '%s' "$hodnoty" | grep -c . || true)
  if [ "$pocet" -ne 1 ]; then
    echo "kontrola-prostredi: P7 – $nazev v $soubor: čeká se právě jedna hodnota, nalezeno $pocet" >&2
    exit 2
  fi
  printf '%s' "$hodnoty"
}

if [ "${1:-}" != "--samotest" ]; then
  rozsah "rozsah zdrojů" "${ZDROJE[@]}"
  rozsah "rozsah izolace grafů (P10)" "${IZOLACE[@]}"
  rozsah "rozsah build souborů (kts)" "${BUILD_KTS[@]}"
  rozsah "rozsah build souborů (gradle.properties)" "${BUILD_PROP[@]}"
  # P1 (PR 4b): `KontrolaProstrediCertifikatu.vyhodnot(` je N-4 certifikátu (eet), ne vznik prostředí aplikace –
  # řádek, na kterém po jeho odečtení nic ze vzoru nezbude, je v pořádku (jako výjimka P3 diagnostiky)
  set +e
  # -a: i soubory označené `-diff` v .gitattributes jako text (jinak „Binary file … matches“ bez řádků)
  radky=$(git grep -a -n -E -e "$P1_VZOR" -- "${ZDROJE[@]}" ":(exclude,literal)$OP" ":(exclude,literal)$ST" \
    ":(exclude,literal)$VA" ":(exclude,literal)$VI" ":(exclude,literal)$DA" ":(exclude,literal)$DI")
  rc=$?
  set -e
  [ "$rc" -le 1 ] || { echo "kontrola-prostredi: git grep selhal (P1, $rc)" >&2; exit 2; }
  if [ -n "$radky" ]; then
    while IFS= read -r radek; do
      zbytek=${radek#*:}
      zbytek=${zbytek#*:}
      zbytek=${zbytek//"$P1_N4"/}
      if printf '%s\n' "$zbytek" | grep -q -E -e "$P1_VZOR"; then
        echo "$radek" >&2
        echo "kontrola-prostredi: PORUŠENÍ P1 – vznik prostředí (vyhodnot/VstupyPojistky/provedStart) mimo pojistku a start" >&2
        poruseni=$((poruseni + 1))
      fi
    done <<< "$radky"
  fi
  mimo P1 "druh procesu odvozený mimo adaptér pojistky (VstupyPojistky.android.kt)" "$P1_DRUH_VZOR" "$VA"
  mimo P2 "SestaveniInfo mimo modulyGrafu (Start.kt) a soubor třídy" "$P2_VZOR" "$ST" "$SI"
  mimo P3 "KlicoveUloziste/SpravaKlicuPlatforma/PlanovacWorkManager mimo vyjmenované soubory (modulOdesilani)" \
    "$P3_KLICE_VZOR" "$MP" "$DG" "$SK" "$DC" "$DA" "$PW"
  mimo P3 "množina prostředí, odesílač nebo parametry DB mimo di/ModulyProstredi.kt" "$P3_VZOR" "$MP" "$DG"
  mimo P3 "PovolenaDb mimo prostredi/OvereneProstredi.kt" "$P3_DB_VZOR" "$OP"
  mimo P3 "start Koinu (startKoin/spustitPokladnaDi) mimo di/PokladnaDi.kt a prostredi/Start.kt" \
    "$P3_KOIN_VZOR" "$PD" "$ST"
  mimo P3 "trezor zařízení (Keychain) mimo platformu ostrého grafu" "$P3_TREZOR_VZOR" "$PI" "$DA"
  # P3 výjimka: DiagnostikaScreen.kt jen s PLAYGROUND (řádek po odečtení povoleného tvaru nesmí nic obsahovat)
  if git ls-files --error-unmatch -- "$DG" >/dev/null 2>&1; then
    set +e
    radky=$(git grep -h -n -E -e "$P3_VZOR" -- "$DG")
    rc=$?
    set -e
    [ "$rc" -le 1 ] || { echo "kontrola-prostredi: git grep selhal (P3 diagnostika, $rc)" >&2; exit 2; }
    if [ -n "$radky" ]; then
      while IFS= read -r radek; do
        zbytek=${radek#*:}
        zbytek=${zbytek//"$P3_DIAG"/}
        if printf '%s\n' "$zbytek" | grep -q -E -e "$P3_VZOR|PRODUKCE"; then
          echo "$DG:$radek" >&2
          echo "kontrola-prostredi: PORUŠENÍ P3 – DiagnostikaScreen smí jen $P3_DIAG" >&2
          poruseni=$((poruseni + 1))
        fi
      done <<< "$radky"
    fi
  fi
  hledej P4 "alias nebo hvězdička u EetEnvironment/ktorEetOdesilacFactory/OvereneProstredi/SestaveniInfo" \
    "$P4_VZOR" "${ZDROJE[@]}"
  if git ls-files -- "${SWIFT[@]}" | grep -q .; then
    hledej P4 "EetEnvironment ve Swiftu" 'EetEnvironment' "${SWIFT[@]}"
  fi
  mimo P5 "typ binárky čtený mimo adaptér pojistky" "$P5_VZOR" "$VA" "$VI"
  mimo P9 "zjišťování instalace mimo InstalaceIos.kt, iOS adaptér a Simulator.kt" \
    "$P9_ZJISTENI_VZOR" "$IZ" "$VI" "$SS" "$SA"
  mimo P9 "hodnota InstalaceIos mimo pojistku, zjišťování a adaptéry" \
    "$P9_HODNOTY_VZOR" "$OP" "$IZ" "$VA" "$VI"
  mimo P9 "NEPOUZIVA_SE mimo pojistku a Android adaptér" "$P9_ANDROID_VZOR" "$OP" "$VA"
  izolace P10 "další graf Koinu mimo zkouska/ZkusebniBeh.kt" "$P10_GRAF_VZOR" "$ZB"
  izolace P10 "modul Koinu jako val (dva grafy by sdílely singletony) – použij funkci" "$P10_MODUL_VZOR"
  izolace P10 "globální Koin mimo start a práci na pozadí (zkouška by sáhla do ostrého grafu)" \
    "$P10_GLOBALNI_VZOR" "$DI" "$PI" "$PN" "$PD"
  # P11: iOS platforma v repu je → konstanta v ní právě jednou a literál; jinde žádná definice
  mimo P11 "PRODUKCE_POVOLENA_IOS definovaná mimo di/PlatformaPozadi.ios.kt" "$P11_VZOR" "$PI"
  [ -r "$PI" ] || { echo "kontrola-prostredi: P11 – nečitelný $PI" >&2; exit 2; }
  definice=$(grep -c -E -e "$P11_VZOR" "$PI" || true)
  literaly=$(grep -c -E -e '^private const val PRODUKCE_POVOLENA_IOS = (true|false)$' "$PI" || true)
  if [ "$definice" != 1 ] || [ "$literaly" != 1 ]; then
    echo "kontrola-prostredi: PORUŠENÍ P11 – v $PI musí být právě jednou" \
      "\`private const val PRODUKCE_POVOLENA_IOS = true|false\` (definic $definice, literálů $literaly)" >&2
    poruseni=$((poruseni + 1))
  fi
  hledej P6 "přepis vstupu z Xcode (rozpojí typ binárky a bundle ID)" "$P6A_VZOR" "${OVERRIDE[@]}"
  hledej P6 "-g nebo debuggable v buildu (rozpojí typ binárky a ID)" "$P6B_VZOR" "${BUILD_KTS[@]}"
  hledej P6 "-g nebo debuggable v gradle.properties" "$P6C_VZOR" "${BUILD_PROP[@]}"

  # P7: konstanty = applicationId (+ přípona) = release_id (+ .debug)
  id_prod=$(konstanta ID_PRODUKCE "$OP" 's/^internal const val ID_PRODUKCE = "([^"]*)"$/\1/p')
  id_lad=$(konstanta ID_LADICI "$OP" 's/^internal const val ID_LADICI = "([^"]*)"$/\1/p')
  app_id=$(konstanta applicationId "$GA" 's/^[[:space:]]*applicationId = "([^"]*)"[[:space:]]*$/\1/p')
  pripona=$(konstanta applicationIdSuffix "$GA" 's/^[[:space:]]*applicationIdSuffix = "([^"]*)"[[:space:]]*$/\1/p')
  release_id=$(konstanta release_id "$BI" 's/^release_id="([^"]*)"$/\1/p')
  if ! grep -q -F -e 'check Debug "$sdk" "$release_id.debug"' "$BI"; then
    echo "kontrola-prostredi: P7 – $BI neověřuje Debug jako \"\$release_id.debug\"" >&2
    exit 2
  fi
  if [ "$id_prod" != "$app_id" ] || [ "$id_prod" != "$release_id" ] || [ "$id_lad" != "$app_id$pripona" ] ||
    [ "$id_lad" != "$release_id.debug" ]; then
    echo "kontrola-prostredi: PORUŠENÍ P7 – ID_PRODUKCE=$id_prod ID_LADICI=$id_lad, applicationId=$app_id" \
      "applicationIdSuffix=$pripona, release_id=$release_id (+.debug) se musí shodovat" >&2
    poruseni=$((poruseni + 1))
  fi

  # P8: vývojové náhrady (docs/32 kap. 8a.2) jen v debug; release sada smí obsahovat jen prázdný seznam
  P8_ZDROJE=( ':(glob)shared/**/*.kt' ':(glob)androidApp/**/*.kt' ':(glob)androidApp/**/*.kts' ':(glob)iosApp/**/*.swift' )
  P8_VYJIMKY=( ":(exclude,glob)androidApp/src/debug/**" ":(exclude,glob)androidApp/src/testDebug/**"
    ":(exclude,literal)$VR" )
  hledej P8 "balíček cz.ok3nko.pokladna.vyvoj mimo androidApp/src/debug (a prázdnou sadu release)" \
    "cz\\.ok3nko\\.pokladna\\.vyvoj" "${P8_ZDROJE[@]}" "${P8_VYJIMKY[@]}" ":(exclude,literal)$PA"
  hledej P8 "vyvojoveModuly mimo debug, release a PokladnaApplication" \
    "vyvojoveModuly" "${P8_ZDROJE[@]}" "${P8_VYJIMKY[@]}" ":(exclude,literal)$PA"
  hledej P8 "sourceSets/srcDir/src/debug v androidApp/build.gradle.kts (sada debug by se dostala do release)" \
    "sourceSets|srcDir|src/debug" "$GA"
  # release sada: allowlist řádků (package, import Module, komentáře, prázdné řádky, přesně prázdný seznam)
  P8_POVOLENY_RADEK="package cz\\.ok3nko\\.pokladna\\.vyvoj|import org\\.koin\\.core\\.module\\.Module|//.*|/\\*\\*?|/\\*\\*?([^*]|\\*[^/])*\\*/|[[:space:]]*\\*([^/].*)?|[[:space:]]*\\*/|[[:space:]]*|fun vyvojoveModuly\\(\\): List<Module> = emptyList\\(\\)"
  set +e
  cizi=$(git grep -n -v -E -e "^($P8_POVOLENY_RADEK)$" -- ':(glob)androidApp/src/release/**/*.kt')
  rc=$?
  set -e
  case $rc in
    0) printf '%s\n' "$cizi" >&2
       echo "kontrola-prostredi: PORUŠENÍ P8 – release sada smí mít jen povolené řádky (vyvojoveModuly() = emptyList())" >&2
       poruseni=$((poruseni + 1)) ;;
    1) ;;
    *) echo "kontrola-prostredi: git grep selhal (P8 allowlist, $rc)" >&2; exit 2 ;;
  esac
  set +e
  cesty=$(git ls-files -- ':(glob)**/vyvoj/**' ":(exclude,glob)androidApp/src/debug/**" \
    ":(exclude,glob)androidApp/src/testDebug/**" ":(exclude,literal)$VR")
  rc=$?
  set -e
  [ "$rc" -eq 0 ] || { echo "kontrola-prostredi: git ls-files selhal (P8, $rc)" >&2; exit 2; }
  if [ -n "$cesty" ]; then
    printf '%s\n' "$cesty" >&2
    echo "kontrola-prostredi: PORUŠENÍ P8 – adresář vyvoj mimo androidApp/src/debug (a prázdnou sadu release)" >&2
    poruseni=$((poruseni + 1))
  fi

  if [ "$poruseni" -gt 0 ]; then exit 1; fi
  echo "kontrola-prostredi: OK"
  exit 0
fi

# --- samotest: dočasné git repo s minimální strukturou, každý případ zvlášť ---
unset GIT_DIR GIT_WORK_TREE GIT_INDEX_FILE GIT_COMMON_DIR GIT_OBJECT_DIRECTORY  # nikdy nesahat na index skutečného repa (hooky)
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
repo="$tmp/repo"
mkdir -p "$repo/tools/ci"
cp tools/ci/kontrola-prostredi.sh "$repo/tools/ci/"
git -C "$repo" init -q
selhalo=0

zapis() {
  mkdir -p "$(dirname "$repo/$1")"
  printf '%s\n' "$2" > "$repo/$1"
}

zaklad() {
  zapis "$OP" 'internal const val ID_PRODUKCE = "cz.ok3nko.pokladna"
internal const val ID_LADICI = "cz.ok3nko.pokladna.debug"
internal class VstupyPojistky(val a: Boolean?)
fun vyhodnot(v: VstupyPojistky) = EetEnvironment.PRODUKCE
fun db() = setOf(PovolenaDb(EetEnvironment.PRODUKCE, RezimDb.PLNY))'
  zapis "$ST" 'fun provedStart(v: VstupyPojistky) { val s = OvereneProstredi.vyhodnot(v); single { SestaveniInfo(o) } }
fun x(spustKoin: (List<Module>) -> Unit = ::spustitPokladnaDi) = spustitPokladnaDi(m)'
  zapis "$PD" 'internal fun spustitPokladnaDi(moduly: List<Module>) { startKoin { modules(moduly) } }'
  zapis "$SI" 'class SestaveniInfo(overene: OvereneProstredi)'
  zapis "$VA" 'fun vstupyPojistky(k: Context) = VstupyPojistky(jeLadiciSestaveni(k))
fun jeLadiciSestaveni(k: Context) = (k.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0'
  zapis "$VI" 'fun vstupyPojistky() = VstupyPojistky(jeLadiciSestaveni())
fun jeLadiciSestaveni() = Platform.isDebugBinary'
  zapis "$DA" 'fun startPokladnaDi(app: Application) { provedStart(vstupy = vstupyPojistky(app)) }'
  zapis "$DI" 'fun startPokladnaDi() { provedStart(vstupy = vstupyPojistky()) }'
  zapis "$PI" 'private const val PRODUKCE_POVOLENA_IOS = true
val p = PlatformaPozadi(produkcePovolena = PRODUKCE_POVOLENA_IOS)'
  zapis "$DG" 'import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.odesilani.ktorEetOdesilacFactory
val o by lazy { ktorEetOdesilacFactory(setOf(EetEnvironment.PLAYGROUND)).vytvor(EetEnvironment.PLAYGROUND) }
val j = koinInject<SestaveniInfo>().jeLadici'
  zapis "$SH/ui/PokladnaApp.kt" 'val b = if (p == EetEnvironment.PRODUKCE) 1 else 0 // porovnání je legitimní'
  zapis androidApp/src/main/kotlin/MainActivity.kt 'if (jeStartPovolen()) permissionRequest.launch(p)'
  zapis androidApp/src/test/kotlin/T.kt 'val x = OvereneProstredi.vyhodnot(VstupyPojistky(true))'
  zapis shared/src/commonTest/kotlin/T.kt 'val s = SestaveniInfo(overeneProTest(true)); val m = setOf(EetEnvironment.PRODUKCE)'
  zapis iosApp/iosApp/iOSApp.swift 'PokladnaDi_iosKt.startPokladnaDi()'
  zapis "$GA" 'android {
    defaultConfig {
        applicationId = "cz.ok3nko.pokladna"
    }
    buildTypes {
        getByName("debug") {
            applicationIdSuffix = ".debug"
        }
    }
}'
  zapis shared/build.gradle.kts 'kotlin { iosTarget.binaries.framework { baseName = "Shared" } }'
  zapis gradle.properties 'org.gradle.jvmargs=-Xmx4096M -Dfile.encoding=UTF-8'
  zapis androidApp/src/main/AndroidManifest.xml '<manifest><application android:allowBackup="false"/></manifest>'
  zapis "$BI" 'release_id="cz.ok3nko.pokladna"
  check Debug "$sdk" "$release_id.debug"'
  zapis iosApp/Configuration/Config.xcconfig 'BUNDLE_ID=cz.ok3nko.pokladna'
  git -C "$repo" add -A
}

# spust <očekávaný exit> <popis>
spust() {
  local ocek=$1 popis=$2 rc
  git -C "$repo" add -A
  set +e
  (cd "$repo" && env -u GIT_DIR -u GIT_WORK_TREE -u GIT_INDEX_FILE tools/ci/kontrola-prostredi.sh) >/dev/null 2>&1
  rc=$?
  set -e
  if [ "$rc" -ne "$ocek" ]; then
    echo "samotest SELHAL: $popis (čekáno $ocek, bylo $rc)"
    selhalo=$((selhalo + 1))
  fi
}

# vrat – repo zpět do základu
vrat() {
  git -C "$repo" rm -rq --cached . && rm -rf "$repo/shared" "$repo/androidApp" "$repo/iosApp" "$repo/tools/release" \
    "$repo/gradle.properties" "$repo/settings.gradle.kts" "$repo/.github" "$repo/x"
  zaklad
}

# pripad <očekávaný exit> <popis> <soubor> <obsah> – připíše řádek k souboru (nebo ho vytvoří), ověří, vrátí základ
pripad() {
  local ocek=$1 popis=$2 soubor=$3 obsah=$4
  mkdir -p "$(dirname "$repo/$soubor")"
  printf '%s\n' "$obsah" >> "$repo/$soubor"
  spust "$ocek" "$popis"
  vrat
}

# nahrad <očekávaný exit> <popis> <soubor> <obsah> – přepíše soubor
nahrad() {
  local ocek=$1 popis=$2 soubor=$3 obsah=$4
  zapis "$soubor" "$obsah"
  spust "$ocek" "$popis"
  vrat
}

N=$SH/ui/Novy.kt
zaklad
spust 0 "základ (povolené tvary)"
# P1
pripad 1 "P1 vyhodnot mimo pojistku"            "$N" 'val s = OvereneProstredi.vyhodnot(v)'
pripad 1 "P1 vyhodnot s mezerou"                "$N" 'val s = OvereneProstredi.vyhodnot (v)'
pripad 1 "P1 odkaz ::vyhodnot"                  "$N" 'val f = OvereneProstredi.Companion::vyhodnot'
pripad 1 "P1 VstupyPojistky v androidApp"       androidApp/src/main/kotlin/A.kt 'val v = VstupyPojistky(false, "cz.ok3nko.pokladna")'
pripad 1 "P1 VstupyPojistky v src/release"      androidApp/src/release/kotlin/A.kt 'val v = VstupyPojistky(false, id)'
pripad 1 "P1 provedStart v jiném souboru di"    "$SH/di/PokladnaDi.kt" 'fun x() = provedStart(v, a, b)'
pripad 1 "P1 provedStart v komentáři"           "$N" '// provedStart(v, a, b) se tu nevolá'
pripad 1 "P1 vyhodnot v jvmMain"                shared/src/jvmMain/kotlin/A.kt 'val s = vyhodnot(v)'
pripad 0 "P1 v testu povoleno"                  shared/src/androidHostTest/kotlin/A.kt 'val s = OvereneProstredi.vyhodnot(v)'
pripad 0 "P1 název bez závorky v komentáři"     "$N" '// jen `provedStart` volá logování'
pripad 0 "P1 N-4 certifikátu povolena"          "$SH/certifikat/D.kt" 'val v = KontrolaProstrediCertifikatu.vyhodnot(leaf, r, EetEnvironment.PRODUKCE)'
pripad 1 "P1 N-4 a vyhodnot na jednom řádku"    "$SH/certifikat/D.kt" 'val v = KontrolaProstrediCertifikatu.vyhodnot(l, r, p); val s = vyhodnot(x)'
pripad 1 "P1 vyhodnot na jiném objektu"         "$SH/certifikat/D.kt" 'val v = KontrolaProstredi.vyhodnot(l, r, p)'
# P1 druh procesu (docs/45 kap. 3.1): odvození jen v adaptéru
pripad 0 "P1 druh procesu v adaptéru povolen"   "$VA" 'val d = druhProcesu(Application.getProcessName(), p)'
pripad 1 "P1 getProcessName mimo adaptér"       androidApp/src/main/kotlin/A.kt 'val p = getProcessName()'
pripad 1 "P1 getProcessName v adaptéru DI"      "$DA" 'val p = Application.getProcessName()'
pripad 1 "P1 druhProcesu( mimo adaptér"         "$DA" 'val d = druhProcesu(n, b)'
pripad 1 "P1 druhProcesu s mezerou"             "$N" 'val d = druhProcesu (n, b)'
pripad 1 "P1 přípona procesu mimo adaptér"      "$N" 'val z = balicek + PRIPONA_PROCESU_ZKOUSKY'
pripad 1 "P1 processName mimo adaptér"          shared/src/androidMain/kotlin/A.kt 'val n = info.processName'
pripad 0 "P1 čtení vlastnosti druhProcesu"      "$DA" 'if (vstupy.druhProcesu == DruhProcesu.JINY) return null'
pripad 0 "P1 druh procesu v testu povolen"      shared/src/androidHostTest/kotlin/A.kt 'val d = druhProcesu(n, b)'
# P2
pripad 1 "P2 SestaveniInfo( mimo Start.kt"      "$N" 'val i = SestaveniInfo(overene)'
pripad 1 "P2 ::SestaveniInfo"                   "$N" 'single(::SestaveniInfo)'
pripad 1 "P2 SestaveniInfo v adaptéru"          "$VA" 'val i = SestaveniInfo(o)'
pripad 0 "P2 typ v parametru povolen"           "$N" 'class D(s: SestaveniInfo)'
# P3
pripad 1 "P3 setOf(EetEnvironment.PRODUKCE)"    "$N" 'val m = setOf(EetEnvironment.PRODUKCE)'
pripad 1 "P3 setOf s mezerou"                   "$N" 'val m = setOf( EetEnvironment.PLAYGROUND)'
pripad 1 "P3 mutableSetOf"                      "$N" 'val m = mutableSetOf(EetEnvironment.PRODUKCE)'
pripad 1 "P3 setOf<EetEnvironment>"             "$N" 'val m = setOf<EetEnvironment>(EetEnvironment.PRODUKCE)'
pripad 1 "P3 plně kvalifikované"                "$N" 'val m = setOf(cz.ok3nko.eet.api.EetEnvironment.PRODUKCE)'
pripad 1 "P3 EetEnvironment.entries"            "$N" 'val m = EetEnvironment.entries.toSet()'
pripad 1 "P3 EetEnvironment.values()"           "$N" 'val m = EetEnvironment.values().toSet()'
pripad 1 "P3 ktorEetOdesilacFactory mimo DI"    "$N" 'val f = ktorEetOdesilacFactory(m)'
pripad 1 "P3 ::ktorEetOdesilacFactory"          "$N" 'val f = ::ktorEetOdesilacFactory'
pripad 1 "P3 OtevreniParametry mimo DI"         "$N" 'val p = OtevreniParametry(EetEnvironment.PRODUKCE, RezimDb.PLNY)'
pripad 0 "P3 v ModulyProstredi.kt povoleno"     "$MP" 'val f = ktorEetOdesilacFactory(overene.povoleneDb().map { it.prostredi }.toSet())'
# P3 klíče, správa klíčů a WorkManager (docs/45 kap. 4): jen ve vyjmenovaných souborech
pripad 1 "P3 KlicoveUloziste( mimo"             "$N" 'val u = KlicoveUloziste()'
pripad 1 "P3 KlicoveUloziste( v AppModule"      "$SH/di/AppModule.kt" 'single<SpravaKlicu> { SpravaKlicuPlatforma(KlicoveUloziste(), i) }'
pripad 1 "P3 SpravaKlicuPlatforma( mimo"        "$N" 'val s = SpravaKlicuPlatforma(u, i)'
pripad 1 "P3 SpravaKlicuPlatforma s mezerou"    "$N" 'val s = SpravaKlicuPlatforma (u, i)'
pripad 1 "P3 PlanovacWorkManager( mimo"         "$N" 'val p = PlanovacWorkManager(app)'
pripad 1 "P3 PlanovacWorkManager( v PokladnaDi" "$PD" 'val p = PlanovacWorkManager(app)'
pripad 1 "P3 ::KlicoveUloziste"                 "$N" 'val f = ::KlicoveUloziste'
pripad 1 "P3 ::PlanovacWorkManager"             shared/src/androidMain/kotlin/A.kt 'val f = ::PlanovacWorkManager'
pripad 1 "P3 KlicoveUloziste( v androidApp"     androidApp/src/main/kotlin/A.kt 'val u = KlicoveUloziste()'
pripad 1 "P3 KlicoveUloziste( v komentáři"      "$N" '// KlicoveUloziste() se tu nevytváří'
pripad 0 "P3 KlicoveUloziste( v modulOdesilani" "$MP" 'single { KlicoveUloziste() }'
pripad 0 "P3 KlicoveUloziste( v diagnostice"    "$DG" 'val v = DiagnostikaCertifikatuViewModel(KlicoveUloziste(), s)'
pripad 0 "P3 SpravaKlicuPlatforma( ve VM diagnostiky" "$DC" 'val s = SpravaKlicuPlatforma(obal, jeLadici)'
pripad 0 "P3 SpravaKlicuPlatforma( v definici"  "$SK" 'override fun toString() = "SpravaKlicuPlatforma(x)"'
pripad 0 "P3 PlanovacWorkManager( v adaptéru DI" "$DA" 'val p = PlanovacWorkManager(app)'
pripad 0 "P3 PlanovacWorkManager( v definici"   "$PW" 'internal class PlanovacWorkManager(val c: Context)'
pripad 0 "P3 typ bez závorky povolen"          "$N" 'class X(u: KlicoveUloziste, w: PlanovacWorkManager)'
pripad 0 "P3 KlicoveUlozisteObal( povolen"      "$N" 'val o = KlicoveUlozisteObal(u)'
pripad 0 "P3 klíče v testu povoleno"            shared/src/commonTest/kotlin/B.kt 'val u = KlicoveUloziste(); val s = SpravaKlicuPlatforma(u, i)'
pripad 0 "P3 porovnání literálu povoleno"       "$N" 'if (p == EetEnvironment.PLAYGROUND) pruh()'
pripad 1 "P3 diagnostika s PRODUKCE"            "$DG" 'val p = ktorEetOdesilacFactory(setOf(EetEnvironment.PRODUKCE))'
pripad 1 "P3 diagnostika s proměnnou"           "$DG" 'val p = ktorEetOdesilacFactory(mnozina)'
pripad 1 "P3 diagnostika vytvor(PRODUKCE)"      "$DG" 'val p = ktorEetOdesilacFactory(setOf(EetEnvironment.PLAYGROUND)).vytvor(EetEnvironment.PRODUKCE)'
pripad 1 "P3 diagnostika přes řádky"            "$DG" 'val p = ktorEetOdesilacFactory(
    setOf(EetEnvironment.PLAYGROUND))'
pripad 1 "P3 diagnostika OtevreniParametry"     "$DG" 'val p = OtevreniParametry(EetEnvironment.PLAYGROUND, RezimDb.JEN_OVERENI)'
pripad 1 "P3 diagnostika dvakrát setOf"         "$DG" 'val p = ktorEetOdesilacFactory(setOf(EetEnvironment.PLAYGROUND)) + setOf(EetEnvironment.PLAYGROUND)'
pripad 1 "P3 listOf"                            "$N" 'val m = listOf(EetEnvironment.PRODUKCE, EetEnvironment.PLAYGROUND)'
pripad 1 "P3 mutableListOf"                     "$N" 'val m = mutableListOf(EetEnvironment.PRODUKCE)'
pripad 1 "P3 arrayOf"                           "$N" 'val m = arrayOf(EetEnvironment.PRODUKCE)'
pripad 1 "P3 arrayOf<EetEnvironment>"           "$N" 'val m = arrayOf<EetEnvironment>(EetEnvironment.PLAYGROUND)'
pripad 1 "P3 buildSet"                          "$N" 'val m = buildSet { add(EetEnvironment.PRODUKCE) }'
pripad 1 "P3 buildList s typem"                 "$N" 'val m = buildList<EetEnvironment> { add(EetEnvironment.PLAYGROUND) }'
pripad 1 "P3 buildSet s kapacitou"              "$N" 'val m = buildSet(2) { add(EetEnvironment.PRODUKCE) }'
pripad 1 "P3 listOf v diagnostice"              "$DG" 'val m = listOf(EetEnvironment.PLAYGROUND)'
pripad 0 "P3 listOf bez prostředí povolen"      "$N" 'val m = listOf(RezimDb.PLNY, RezimDb.JEN_OVERENI)'
pripad 0 "P3 buildList bez prostředí povolen"   "$N" 'val m = buildList { add(1) }'
pripad 1 "P3 PovolenaDb mimo OvereneProstredi"  "$N" 'val d = PovolenaDb(EetEnvironment.PRODUKCE, RezimDb.PLNY)'
pripad 1 "P3 PovolenaDb v ModulyProstredi"      "$MP" 'val d = PovolenaDb(p, RezimDb.PLNY)'
pripad 1 "P3 PovolenaDb s mezerou"              "$ST" 'val d = PovolenaDb (p, RezimDb.PLNY)'
pripad 1 "P3 ::PovolenaDb"                      "$N" 'val f = ::PovolenaDb'
pripad 0 "P3 PovolenaDb jako typ povolen"       "$MP" 'fun otevri(d: PovolenaDb) = d.rezim'
pripad 0 "P3 PovolenaDb v testu povolen"        shared/src/commonTest/kotlin/B.kt 'val d = PovolenaDb(EetEnvironment.PRODUKCE, RezimDb.PLNY)'
pripad 0 "P3 PovolenaDb v androidApp/src/test"  androidApp/src/test/kotlin/B.kt 'val d = PovolenaDb(EetEnvironment.PRODUKCE, RezimDb.PLNY)'
pripad 1 "P3 vnořené …/src/commonMain/kotlin/src/jvmTest" shared/src/commonMain/kotlin/src/jvmTest/B.kt 'val d = PovolenaDb(EetEnvironment.PRODUKCE, RezimDb.PLNY)'
pripad 1 "P3 vnořené …/src/main/kotlin/src/test"          androidApp/src/main/kotlin/src/test/B.kt 'val d = PovolenaDb(EetEnvironment.PRODUKCE, RezimDb.PLNY)'
pripad 1 "P3 startKoin { v adaptéru DI"         "$DA" 'fun x() = startKoin { modules(m) }'
pripad 1 "P3 GlobalContext.startKoin("          androidApp/src/main/kotlin/A.kt 'val k = GlobalContext.startKoin(app)'
pripad 1 "P3 startKoin v jiném souboru di"      "$SH/di/AppModule.kt" 'fun x() = startKoin{ modules(m) }'
pripad 1 "P3 spustitPokladnaDi mimo start"      "$N" 'spustitPokladnaDi(moduly)'
pripad 1 "P3 ::spustitPokladnaDi mimo start"    "$DA" 'val f = ::spustitPokladnaDi'
pripad 1 "P3 spustitPokladnaDi v iosMain"       shared/src/iosMain/kotlin/A.kt 'fun x() = spustitPokladnaDi (listOf(m))'
pripad 0 "P3 startKoin v testu povolen"         shared/src/androidHostTest/kotlin/B.kt 'startKoin { modules(module { }) }'
pripad 0 "P3 startKoin jen název v komentáři"   "$N" '// startKoin běží jen v PokladnaDi.kt'
pripad 1 "P3 zarizeniTrezor( mimo"              "$N" 'val t = zarizeniTrezor()'
pripad 1 "P3 zarizeniTrezor s mezerou"          "$N" 'val t = zarizeniTrezor ()'
pripad 1 "P3 ::zarizeniTrezor"                  shared/src/iosMain/kotlin/A.kt 'val t = ::zarizeniTrezor'
pripad 1 "P3 zarizeniTrezor( v běhu zkoušky"    "$ZB" 'val t = zarizeniTrezor()'
pripad 1 "P3 zarizeniTrezor( v iOS startu"      "$DI" 'val t = zarizeniTrezor()'
pripad 1 "P3 zarizeniTrezor( v androidApp"      androidApp/src/main/kotlin/A.kt 'val t = zarizeniTrezor(app)'
pripad 0 "P3 zarizeniTrezor( v platformě iOS"   "$PI" 'val t = zarizeniTrezor()'
pripad 0 "P3 zarizeniTrezor( v adaptéru DI"     "$DA" 'val t = zarizeniTrezor(app)'
pripad 0 "P3 zarizeniTrezor( v testu povolen"   shared/src/iosTest/kotlin/B.kt 'val t = zarizeniTrezor()'
pripad 1 "P4 import PovolenaDb as"              "$N" 'import cz.ok3nko.pokladna.prostredi.PovolenaDb as D'
pripad 1 "P4 typealias PovolenaDb"              "$N" 'typealias D = PovolenaDb'
# P4
pripad 1 "P4 import EetEnvironment as"          "$N" 'import cz.ok3nko.eet.api.EetEnvironment as Prostredi'
pripad 1 "P4 import EetEnvironment.*"           "$N" 'import cz.ok3nko.eet.api.EetEnvironment.*'
pripad 1 "P4 import EetEnvironment.PRODUKCE"    "$N" 'import cz.ok3nko.eet.api.EetEnvironment.PRODUKCE'
pripad 1 "P4 import ktorEetOdesilacFactory as"  "$N" 'import cz.ok3nko.eet.odesilani.ktorEetOdesilacFactory as tovarna'
pripad 1 "P4 import OvereneProstredi as"        "$N" 'import cz.ok3nko.pokladna.prostredi.OvereneProstredi as O'
pripad 1 "P4 import SestaveniInfo as"           androidApp/src/main/kotlin/A.kt 'import cz.ok3nko.pokladna.prostredi.SestaveniInfo as S'
pripad 1 "P4 typealias EetEnvironment"          "$N" 'typealias P = cz.ok3nko.eet.api.EetEnvironment'
pripad 1 "P4 typealias SestaveniInfo"           "$N" 'internal typealias S = SestaveniInfo'
pripad 1 "P4 alias i v povoleném souboru"       "$MP" 'import cz.ok3nko.eet.api.EetEnvironment as E'
pripad 1 "P4 EetEnvironment ve Swiftu"          iosApp/iosApp/A.swift 'let p = EetEnvironment.produkce'
pripad 1 "P4 alias v backtickách"                "$N" 'import cz.ok3nko.eet.api.`EetEnvironment` as Prostredi'
pripad 1 "P4 alias OvereneProstredi v adaptéru" "$VA" 'import cz.ok3nko.pokladna.prostredi.OvereneProstredi as O'
pripad 1 "P4 typealias OvereneProstredi"        "$N" 'typealias O = cz.ok3nko.pokladna.prostredi.OvereneProstredi'
pripad 1 "P3 hashSetOf"                         "$N" 'val m = hashSetOf(EetEnvironment.PRODUKCE)'
pripad 1 "P1 VstupyPojistky v jvmMain"          shared/src/jvmMain/kotlin/B.kt 'val v = VstupyPojistky(true, "x")'
pripad 1 "P6 envOverride v xcconfig iosApp"     iosApp/Configuration/Extra.xcconfig 'kotlin.envOverride.CONFIGURATION=Release'
pripad 0 "P4 běžný import povolen"             "$N" 'import cz.ok3nko.eet.api.EetEnvironment'
# P5
pripad 1 "P5 isDebugBinary mimo adaptér"        shared/src/iosMain/kotlin/A.kt 'val d = Platform.isDebugBinary'
pripad 1 "P5 FLAG_DEBUGGABLE v androidApp"      androidApp/src/main/kotlin/A.kt 'val d = info.flags and ApplicationInfo.FLAG_DEBUGGABLE'
pripad 1 "P5 jeLadiciSestaveni mimo adaptér"    "$SH/log/Logovani.kt" 'val d = jeLadiciSestaveni()'
pripad 1 "P5 BuildConfig.DEBUG"                 androidApp/src/main/kotlin/A.kt 'if (BuildConfig.DEBUG) x()'
pripad 1 "P5 isDebugBinary ve Swiftu"           iosApp/iosApp/A.swift 'let d = isDebugBinary'
# P9 původ instalace
pripad 0 "P9 zjišťování v InstalaceIos.kt"      "$IZ" 'val p = "embedded.mobileprovision"; val m = i.isiOSAppOnMac(); val s = jeSimulatorIos()'
pripad 0 "P9 zjišťování v iOS adaptéru"         "$VI" 'val s = jeSimulatorIos()'
pripad 0 "P9 actual pro simulátor"              "$SS" 'internal actual fun jeSimulatorIos(): Boolean = true'
pripad 0 "P9 actual pro iPhone"                 "$SA" 'internal actual fun jeSimulatorIos(): Boolean = false'
pripad 1 "P9 mobileprovision mimo zjišťování"   "$N" 'val p = "embedded.mobileprovision"'
pripad 1 "P9 mobileprovision ve Swiftu"         iosApp/iosApp/A.swift 'let p = "embedded.mobileprovision"'
pripad 1 "P9 isiOSAppOnMac v androidApp"        androidApp/src/main/kotlin/A.kt 'val m = i.isiOSAppOnMac()'
pripad 1 "P9 jeSimulatorIos mimo"               shared/src/iosMain/kotlin/A.kt 'val s = jeSimulatorIos()'
pripad 1 "P9 jiný actual soubor"                shared/src/iosArm64Main/kotlin/A.kt 'internal actual fun jeSimulatorIos(): Boolean = true'
pripad 0 "P9 zjišťování v testu povoleno"       shared/src/iosTest/kotlin/A.kt 'val s = jeSimulatorIos(); val x = InstalaceIos.OBCHOD; val n = InstalaceIos.NEPOUZIVA_SE'
pripad 0 "P9 hodnota v pojistce"                "$OP" 'val x = InstalaceIos.OBCHOD'
pripad 0 "P9 hodnota v InstalaceIos.kt"         "$IZ" 'val x = InstalaceIos.NEZJISTENO'
pripad 0 "P9 hodnota v iOS adaptéru"            "$VI" 'val x = InstalaceIos.NEZJISTENO'
pripad 0 "P9 hodnota v Android adaptéru"        "$VA" 'val x = InstalaceIos.NEPOUZIVA_SE'
pripad 1 "P9 hodnota InstalaceIos mimo"         "$N" 'val x = InstalaceIos.OBCHOD'
pripad 1 "P9 hodnota s mezerou"                 "$N" 'val x = InstalaceIos . OBCHOD'
pripad 1 "P9 InstalaceIos.entries mimo"         "$N" 'val x = InstalaceIos.entries.first()'
pripad 1 "P9 InstalaceIos.valueOf v adaptéru DI" "$DI" 'val x = InstalaceIos.valueOf("OBCHOD")'
pripad 1 "P9 enumValueOf<InstalaceIos> mimo"    "$N" 'val x = enumValueOf<InstalaceIos>("OBCHOD")'
pripad 0 "P9 typ a název souboru povoleny"      "$N" 'class X(val i: InstalaceIos) // viz InstalaceIos.kt'
pripad 1 "P9 NEPOUZIVA_SE v iOS adaptéru"       "$VI" 'val x = InstalaceIos.NEPOUZIVA_SE'
pripad 1 "P9 NEPOUZIVA_SE v InstalaceIos.kt"    "$IZ" 'val x = InstalaceIos.NEPOUZIVA_SE'
pripad 1 "P9 NEPOUZIVA_SE bez typu"             "$N" 'val x = NEPOUZIVA_SE'
pripad 1 "P4 import InstalaceIos as"            "$N" 'import cz.ok3nko.pokladna.prostredi.InstalaceIos as I'
pripad 1 "P4 import InstalaceIos.*"             "$N" 'import cz.ok3nko.pokladna.prostredi.InstalaceIos.*'
pripad 1 "P4 import InstalaceIos.OBCHOD"        "$VI" 'import cz.ok3nko.pokladna.prostredi.InstalaceIos.OBCHOD'
pripad 1 "P4 typealias InstalaceIos"            "$N" 'typealias I = InstalaceIos'
pripad 0 "P4 import InstalaceIos povolen"       "$N" 'import cz.ok3nko.pokladna.prostredi.InstalaceIos'
# P10 izolace zkušebního grafu
IN=shared/src/iosMain/kotlin/cz/ok3nko/pokladna/zkouska/OperaceZkouskyIos.kt
AN=shared/src/androidMain/kotlin/cz/ok3nko/pokladna/zkouska/A.kt
pripad 0 "P10 koinApplication v ZkusebniBeh.kt" "$ZB" 'val app = koinApplication { modules(m) }'
pripad 1 "P10 koinApplication v operacích iOS"  "$IN" 'val app = koinApplication { modules(m) }'
pripad 1 "P10 koinApplication( v commonMain"    "$N" 'val app = koinApplication(konfigurace)'
pripad 1 "P10 ::koinApplication"                "$N" 'val f = ::koinApplication'
pripad 1 "P10 composable KoinApplication("      "$N" 'KoinApplication(konfigurace) { App() }'
pripad 1 "P10 KoinApplication.init()"           "$N" 'val app = KoinApplication.init()'
pripad 1 "P4 import koinApplication as"         "$N" 'import org.koin.dsl.koinApplication as graf'
pripad 1 "P4 import zarizeniTrezor as"          "$N" 'import cz.ok3nko.pokladna.core.platform.zarizeniTrezor as t'
pripad 1 "P10 modul jako val"                   "$N" 'internal val novyModul = module {'
pripad 1 "P10 modul jako val s typem"           "$MP" 'internal val novyModul: Module = module {'
pripad 1 "P10 modul jako lazy val"              "$N" 'val novyModul by lazy { module { } }'
pripad 1 "P10 seznam modulů jako val"           "$PD" 'internal val moduly: List<Module> = listOf(a(), b())'
pripad 0 "P10 modul jako funkce"                "$N" 'internal fun novyModul(): Module = module {'
pripad 0 "P10 modul v parametru"                "$N" 'class X(val zaklad: Module, val dalsi: List<Module>)'
pripad 1 "P10 koinApplication v startu iOS"     "$DI" 'val app = koinApplication { modules(m) }'
pripad 0 "P10 typ KoinApplication povolen"      "$N" 'fun x(app: KoinApplication) = app.koin'
P10_TVARY=( 'val k = KoinPlatform.getKoin()' 'val k = KoinPlatformTools.defaultContext()' 'val k = GlobalContext.get()'
  'class X : KoinComponent' 'class X : KoinScopeComponent' 'val r: Relace by inject()' 'val r = inject<Relace>()' 'loadKoinModules(m)'
  'unloadKoinModules(m)' 'stopKoin()' 'import org.koin.mp.X' 'import org.koin.core.context.*' )
# každý tvar zvlášť (střídavě commonMain a iosMain); mimo rozsah stačí všechny najednou, výsledek musí být 0
i=0
for g in "${P10_TVARY[@]}"; do
  if [ $((i % 2)) -eq 0 ]; then f=$N; else f=$IN; fi
  pripad 1 "P10 $f: $g"                         "$f" "$g"
  i=$((i + 1))
done
P10_VSE=$(printf '%s\n' "${P10_TVARY[@]}")
pripad 1 "P10 globální Koin v ZkusebniBeh.kt"   "$ZB" 'val k = KoinPlatform.getKoin()'
pripad 1 "P10 globální Koin v operacích iOS"    "$IN" 'val k = KoinPlatform.getKoin()'
pripad 0 "P10 globální Koin v androidMain"      "$AN" "$P10_VSE"
pripad 0 "P10 globální Koin v testu"            shared/src/iosTest/kotlin/B.kt "$P10_VSE"
for f in "$DI" "$PI" "$PN" "$PD"; do
  pripad 0 "P10 globální Koin povolen v $f"     "$f" 'val k = KoinPlatform.getKoin()'
done
pripad 1 "P10 iosArm64Main"                     shared/src/iosArm64Main/kotlin/A.kt 'val k = KoinPlatform.getKoin()'
pripad 0 "P10 koin z kompozice povolen"         "$N" 'import org.koin.compose.getKoin; val r = koinInject<Relace>()'
pripad 0 "P10 koinApplication v androidMain"    "$AN" 'val app = koinApplication { modules(m) }'
pripad 0 "P10 koinApplication v testu"          shared/src/commonTest/kotlin/B.kt 'val app = koinApplication { modules(m) }'

# P8
DV=androidApp/src/debug/kotlin/cz/ok3nko/pokladna/vyvoj
RV=androidApp/src/release/kotlin/cz/ok3nko/pokladna/vyvoj
pripad 0 "P8 debug sada povolena"                "$DV/VyvojovyTrezor.kt" 'package cz.ok3nko.pokladna.vyvoj'
pripad 0 "P8 testDebug povolen"                  androidApp/src/testDebug/kotlin/cz/ok3nko/pokladna/vyvoj/T.kt 'package cz.ok3nko.pokladna.vyvoj'
pripad 0 "P8 release emptyList povolen"          "$RV/VyvojovaPlatforma.kt" 'fun vyvojoveModuly(): List<Module> = emptyList()'
pripad 1 "P8 release s listOf"                   "$RV/VyvojovaPlatforma.kt" 'fun vyvojoveModuly() = listOf(x)'
pripad 1 "P8 release emptyList + module(true)"   "$RV/VyvojovaPlatforma.kt" 'fun vyvojoveModuly(): List<Module> = emptyList<Module>() + module(true) { factory<Z> { object : Z {} } }'
pripad 1 "P8 release přidaná funkce"             "$RV/VyvojovaPlatforma.kt" 'val x = 1'
pripad 1 "P8 release kód za komentářem"          "$RV/VyvojovaPlatforma.kt" '*/ val x = 1'
pripad 0 "P8 release komentáře povoleny"         "$RV/VyvojovaPlatforma.kt" '/** komentář `vyvoj` */
// řádek
/*
 * blok
 */'
pripad 1 "P8 gradle sourceSets"                  "$GA" 'sourceSets { }'
pripad 1 "P8 gradle srcDir"                      "$GA" 'java.srcDir("src/x")'
pripad 1 "P8 gradle src/debug"                   "$GA" '// src/debug'
pripad 1 "P8 release s module"                   "$RV/VyvojovaPlatforma.kt" 'fun vyvojoveModuly() = module { }'
pripad 1 "P8 jiný soubor v release vyvoj"        "$RV/VyvojovyTrezor.kt" 'class VyvojovyTrezor'
pripad 1 "P8 balíček v release mimo sadu"        androidApp/src/release/kotlin/B.kt 'import cz.ok3nko.pokladna.vyvoj.VyvojovyTrezor'
pripad 1 "P8 balíček v main"                     androidApp/src/main/kotlin/A.kt 'import cz.ok3nko.pokladna.vyvoj.VyvojovyTrezor'
pripad 1 "P8 balíček ve shared"                  "$N" 'package cz.ok3nko.pokladna.vyvoj'
pripad 1 "P8 adresář vyvoj ve shared"            shared/src/commonMain/kotlin/vyvoj/X.kt 'class X'
pripad 1 "P8 vyvojoveModuly ve shared"           "$N" 'val m = vyvojoveModuly()'
pripad 1 "P8 vyvojoveModuly v MainActivity"      androidApp/src/main/kotlin/MainActivity.kt 'val m = vyvojoveModuly()'
pripad 0 "P8 PokladnaApplication povolena"       "$PA" 'import cz.ok3nko.pokladna.vyvoj.vyvojoveModuly; val m = vyvojoveModuly()'
# P6
pripad 1 "P6 envOverride v gradle.properties"  gradle.properties 'kotlin.envOverride.CONFIGURATION=Release'
pripad 1 "P6 envOverride v pbxproj"             iosApp/iosApp.xcodeproj/project.pbxproj 'shellScript = "./gradlew -Pkotlin.envOverride.CONFIGURATION=Debug embedAndSign";'
pripad 1 "P6 envOverride ve workflow"           .github/workflows/ci.yml 'run: ./gradlew -Pkotlin.envOverride.CONFIGURATION=Release x'
pripad 1 "P6 envOverride v skriptu"             tools/release/x.sh './gradlew -Pkotlin.envOverride.CONFIGURATION=Release'
pripad 1 "P6 -g ve freeCompilerArgs"            shared/build.gradle.kts 'freeCompilerArgs += "-g"'
pripad 1 "P6 -g v gradle.properties"            gradle.properties 'kotlin.native.binary.freeCompilerArgs=-g'
pripad 1 "P6 isDebuggable"                      "$GA" 'android { buildTypes { getByName("release") { isDebuggable = true } } }'
pripad 1 "P6 debuggable binárky"                shared/build.gradle.kts 'binaries.framework { debuggable = true }'
pripad 1 "P6 android:debuggable v manifestu"    androidApp/src/release/AndroidManifest.xml '<application android:debuggable="true"/>'
pripad 1 "P6 settings.gradle.kts"               settings.gradle.kts 'gradle.extra["kotlin.envOverride.CONFIGURATION"] = "Release"'
pripad 0 "P6 -Xmx a -D v properties povoleno"   gradle.properties 'kotlin.daemon.jvmargs=-Xmx3072M -Dx=y'
# P7
nahrad 1 "P7 jiné applicationId"                "$GA" 'applicationId = "cz.ok3nko.jina"
applicationIdSuffix = ".debug"'
nahrad 1 "P7 jiná přípona"                      "$GA" 'applicationId = "cz.ok3nko.pokladna"
applicationIdSuffix = ".dev"'
nahrad 1 "P7 jiný release_id"                   "$BI" 'release_id="cz.ok3nko.jina"
  check Debug "$sdk" "$release_id.debug"'
nahrad 1 "P7 jiná konstanta ID_LADICI"          "$OP" 'internal const val ID_PRODUKCE = "cz.ok3nko.pokladna"
internal const val ID_LADICI = "cz.ok3nko.pokladna.dev"'
nahrad 2 "P7 chybí applicationIdSuffix"         "$GA" 'applicationId = "cz.ok3nko.pokladna"'
nahrad 2 "P7 dvě applicationId"                 "$GA" 'applicationId = "cz.ok3nko.pokladna"
applicationId = "cz.ok3nko.pokladna"
applicationIdSuffix = ".debug"'
nahrad 2 "P7 konstanta z Gradlu (nečitelná)"    "$OP" 'internal const val ID_PRODUKCE = BuildKonfig.ID
internal const val ID_LADICI = "cz.ok3nko.pokladna.debug"'
nahrad 2 "P7 check-bundle-id bez Debug .debug"  "$BI" 'release_id="cz.ok3nko.pokladna"'
# P11
nahrad 0 "P11 literál false"                    "$PI" 'private const val PRODUKCE_POVOLENA_IOS = false'
nahrad 1 "P11 výraz místo literálu"             "$PI" 'private const val PRODUKCE_POVOLENA_IOS = !LADICI'
nahrad 1 "P11 literál a výraz"                  "$PI" 'private const val PRODUKCE_POVOLENA_IOS = true && X'
nahrad 1 "P11 val místo konstanty"              "$PI" 'private val PRODUKCE_POVOLENA_IOS = true'
nahrad 1 "P11 var"                              "$PI" 'internal var PRODUKCE_POVOLENA_IOS = true'
nahrad 1 "P11 getter"                           "$PI" 'private val PRODUKCE_POVOLENA_IOS get() = nastaveni.produkce'
nahrad 1 "P11 definice chybí"                   "$PI" 'val p = PlatformaPozadi(produkcePovolena = true)'
pripad 1 "P11 dvě definice"                     "$PI" 'private const val PRODUKCE_POVOLENA_IOS = true'
pripad 1 "P11 definice jinde"                   "$N" 'private const val PRODUKCE_POVOLENA_IOS = true'
pripad 0 "P11 čtení jinde povoleno"             "$N" '// řídí ho PRODUKCE_POVOLENA_IOS'
# .gitattributes -diff nesmí kontrolu vypnout (git grep bez -I)
printf 'shared/** -diff\n' > "$repo/.gitattributes"
pripad 1 "P1 i se shared/** -diff v .gitattributes" "$N" 'val s = vyhodnot(v)'
rm -f "$repo/.gitattributes"
# chyba: prázdný rozsah (přejmenovaný modul nesmí pravidlo tiše vypnout)
git -C "$repo" rm -rq --cached shared androidApp iosApp && rm -rf "$repo/shared" "$repo/androidApp" "$repo/iosApp"
spust 2 "chybějící zdroje (prázdný rozsah)"
vrat

if [ "$selhalo" -gt 0 ]; then
  echo "kontrola-prostredi --samotest: selhalo $selhalo"
  exit 1
fi
echo "kontrola-prostredi --samotest: OK"
