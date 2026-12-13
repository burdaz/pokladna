#!/usr/bin/env bash
# Kontrola síťových pojistek (docs/20 kap. 8; bezpecak N1b, B4, B14). Blokující krok CI.
# Síť smí jít jen přes modul `eet` (EetOdesilac); `shared` a `core` Ktor nepoužívají.
#   S1  `shared/`, `core/` (build soubory i zdroje, vč. testů): žádné `io.ktor`, `libs.ktor…`,
#       `libs.bundles.ktor…`, `ktor-client…` (závislost ani import / plně kvalifikované jméno)
#   S2  kdekoli mimo dokumentaci: žádný `ktor-client-logging` (katalog, build, verification-metadata,
#       přístupový objekt `libs.ktor.client.logging`, import `io.ktor.client.plugins.logging`)
#   S3  produkční zdroje (`src/*Main`, `src/main`) a iOS plisty: žádné `addInterceptor`,
#       `addNetworkInterceptor`, `CLEARTEXT`, `usesCleartextTraffic`, `cleartextTrafficPermitted`,
#       `NSAllowsArbitraryLoads`, `NSExceptionAllowsInsecureHTTPLoads`
# Komentáře se nevynechávají (zákaz platí i pro ně – stačí je přeformulovat).
# Exit: 0 = v pořádku, 1 = porušení, 2 = chyba (git, žádné soubory v rozsahu pravidla).
#
# Použití:
#   tools/ci/kontrola-site.sh             # kontrola sledovaných souborů (git grep)
#   tools/ci/kontrola-site.sh --samotest  # ověří pravidla na dočasném git repu
set -euo pipefail
if ! top=$(git rev-parse --show-toplevel 2>/dev/null) || [ -z "$top" ]; then
  echo "kontrola-site: není git repozitář (git rev-parse selhal)" >&2
  exit 2
fi
cd "$top" || exit 2

S1_VZOR='io\.ktor|libs\.(bundles\.)?ktor|ktor-client'
S2_VZOR='ktor-client-logging|ktor\.client\.logging|client\.plugins\.logging'
S3_VZOR='addInterceptor|addNetworkInterceptor|CLEARTEXT|usesCleartextTraffic|cleartextTrafficPermitted|NSAllowsArbitraryLoads|NSExceptionAllowsInsecureHTTPLoads'

S2_CESTY=( '.' ':(exclude)docs/**' ':(exclude,glob)**/*.md' ':(exclude)tools/ci/kontrola-site.sh' )
S3_CESTY=( ':(glob)**/src/*Main/**' ':(glob)**/src/main/**' ':(glob)iosApp/**/*.plist' )

poruseni=0

# pravidlo <název> <popis> <vzor> <pathspec…>
pravidlo() {
  local nazev=$1 popis=$2 vzor=$3 rc pocet
  shift 3
  # rozsah nesmí být prázdný (přejmenovaný modul by jinak pravidlo tiše vypnul)
  pocet=$(git ls-files -- "$@" | wc -l | tr -d ' ') || { echo "kontrola-site: git ls-files selhal ($nazev)" >&2; exit 2; }
  [ "$pocet" -gt 0 ] || { echo "kontrola-site: $nazev – žádné soubory v rozsahu" >&2; exit 2; }
  set +e
  git grep -n -I -E -e "$vzor" -- "$@"
  rc=$?
  set -e
  case $rc in
    0) echo "kontrola-site: PORUŠENÍ $nazev – $popis" >&2; poruseni=$((poruseni + 1)) ;;
    1) ;;
    *) echo "kontrola-site: git grep selhal ($nazev, $rc)" >&2; exit 2 ;;
  esac
}

if [ "${1:-}" != "--samotest" ]; then
  pravidlo S1 "Ktor v shared (síť jen přes eet, docs/20 kap. 8)" "$S1_VZOR" shared/
  pravidlo S1 "Ktor v core (síť jen přes eet, docs/20 kap. 8)" "$S1_VZOR" core/
  pravidlo S2 "ktor-client-logging (B4)" "$S2_VZOR" "${S2_CESTY[@]}"
  pravidlo S3 "interceptor nebo cleartext v produkčním kódu (B14)" "$S3_VZOR" "${S3_CESTY[@]}"
  if [ "$poruseni" -gt 0 ]; then exit 1; fi
  echo "kontrola-site: OK"
  exit 0
fi

# --- samotest: dočasné git repo s minimální strukturou, každý případ zvlášť ---
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
repo="$tmp/repo"
mkdir -p "$repo/tools/ci"
cp tools/ci/kontrola-site.sh "$repo/tools/ci/"
git -C "$repo" init -q
selhalo=0

zaklad() {
  mkdir -p "$repo/shared/src/commonMain/kotlin" "$repo/core/src/commonMain/kotlin" \
    "$repo/eet/src/okhttpMain/kotlin" "$repo/androidApp/src/main" "$repo/iosApp/iosApp" "$repo/gradle" "$repo/docs"
  printf 'dependencies { implementation(projects.eet) } // dřív api Ktoru z eet\n' > "$repo/shared/build.gradle.kts"
  printf 'dependencies { api(projects.eet) }\n' > "$repo/core/build.gradle.kts"
  printf 'import cz.ok3nko.eet.odesilani.ktorEetOdesilacFactory\n' > "$repo/shared/src/commonMain/kotlin/A.kt"
  printf 'val x = 1\n' > "$repo/core/src/commonMain/kotlin/B.kt"
  printf 'connectionSpecs(listOf(ConnectionSpec.MODERN_TLS)) // TLS 1.2+, bez cleartext\n' > "$repo/eet/src/okhttpMain/kotlin/T.kt"
  printf 'ktor-client-core = { module = "io.ktor:ktor-client-core" }\n' > "$repo/gradle/libs.versions.toml"
  printf '<manifest/>\n' > "$repo/androidApp/src/main/AndroidManifest.xml"
  printf '<plist><dict/></plist>\n' > "$repo/iosApp/iosApp/Info.plist"
  printf 'zákaz ktor-client-logging, addInterceptor, CLEARTEXT\n' > "$repo/docs/20.md"
  git -C "$repo" add -A
}

# pripad <očekávaný exit> <popis> <soubor> <obsah> – zapíše soubor, ověří, vrátí repo do základu
pripad() {
  local ocek=$1 popis=$2 soubor=$3 obsah=$4 rc
  mkdir -p "$(dirname "$repo/$soubor")"
  printf '%s\n' "$obsah" > "$repo/$soubor"
  git -C "$repo" add -A
  set +e
  (cd "$repo" && env -u GIT_DIR -u GIT_WORK_TREE -u GIT_INDEX_FILE tools/ci/kontrola-site.sh) >/dev/null 2>&1
  rc=$?
  set -e
  if [ "$rc" -ne "$ocek" ]; then
    echo "samotest SELHAL: $popis (čekáno $ocek, bylo $rc)"
    selhalo=$((selhalo + 1))
  fi
  git -C "$repo" rm -rq --cached . && rm -rf "$repo/shared" "$repo/core" "$repo/eet" "$repo/androidApp" \
    "$repo/iosApp" "$repo/gradle" "$repo/docs" "$repo/x"
  zaklad
}

zaklad
pripad 0 "základ (povolené tvary)" docs/20.md 'zákaz ktor-client-logging'
# S1
pripad 1 "S1 import io.ktor v shared"        shared/src/commonMain/kotlin/C.kt 'import io.ktor.client.HttpClient'
pripad 1 "S1 plné jméno v core"              core/src/commonMain/kotlin/C.kt 'val c = io.ktor.client.HttpClient()'
pripad 1 "S1 import v testu shared"          shared/src/commonTest/kotlin/C.kt 'import io.ktor.client.engine.mock.MockEngine'
pripad 1 "S1 libs.ktor v build shared"       shared/build.gradle.kts 'dependencies { implementation(libs.ktor.client.core) }'
pripad 1 "S1 libs.bundles.ktor v build core" core/build.gradle.kts 'dependencies { implementation(libs.bundles.ktor) }'
pripad 1 "S1 souřadnice v build core"        core/build.gradle.kts 'dependencies { implementation("io.ktor:ktor-client-core:3.5.1") }'
pripad 1 "S1 findLibrary v build shared"     shared/build.gradle.kts 'val k = libs.findLibrary("ktor-client-core")'
pripad 0 "S1 Ktor v eet povolen"             eet/src/commonMain/kotlin/C.kt 'import io.ktor.client.HttpClient'
# S2
pripad 1 "S2 katalog"                        gradle/libs.versions.toml 'ktor-client-logging = { module = "io.ktor:ktor-client-logging" }'
pripad 1 "S2 přístupový objekt v eet"        eet/build.gradle.kts 'dependencies { implementation(libs.ktor.client.logging) }'
pripad 1 "S2 import v eet testu"             eet/src/jvmTest/kotlin/C.kt 'import io.ktor.client.plugins.logging.Logging'
pripad 1 "S2 verification-metadata"          gradle/verification-metadata.xml '<component group="io.ktor" name="ktor-client-logging" version="3.5.1">'
pripad 0 "S2 v dokumentaci povolen"          x/README.md 'ktor-client-logging je zakázaný'
# S3
pripad 1 "S3 addInterceptor v okhttpMain"    eet/src/okhttpMain/kotlin/C.kt 'engine { addInterceptor(i) }'
pripad 1 "S3 addNetworkInterceptor"          eet/src/jvmMain/kotlin/C.kt 'b.addNetworkInterceptor(i)'
pripad 1 "S3 ConnectionSpec.CLEARTEXT"       eet/src/okhttpMain/kotlin/C.kt 'connectionSpecs(listOf(ConnectionSpec.CLEARTEXT))'
pripad 1 "S3 usesCleartextTraffic"           androidApp/src/main/AndroidManifest.xml '<application android:usesCleartextTraffic="true"/>'
pripad 1 "S3 cleartextTrafficPermitted"      androidApp/src/main/res/xml/nsc.xml '<base-config cleartextTrafficPermitted="true"/>'
pripad 1 "S3 NSAllowsArbitraryLoads"         iosApp/iosApp/Info.plist '<key>NSAllowsArbitraryLoads</key><true/>'
pripad 0 "S3 interceptor v testu povolen"    eet/src/jvmTest/kotlin/C.kt 'b.addInterceptor(i)'
# chyba: prázdný rozsah pravidla (chybějící modul nesmí pravidlo tiše vypnout)
git -C "$repo" rm -rq --cached core && rm -rf "$repo/core"
set +e
(cd "$repo" && env -u GIT_DIR -u GIT_WORK_TREE -u GIT_INDEX_FILE tools/ci/kontrola-site.sh) >/dev/null 2>&1
rc=$?
set -e
if [ "$rc" -ne 2 ]; then
  echo "samotest SELHAL: chybějící core (rozsah S1) (čekáno 2, bylo $rc)"
  selhalo=$((selhalo + 1))
fi

if [ "$selhalo" -gt 0 ]; then
  echo "kontrola-site --samotest: selhalo $selhalo"
  exit 1
fi
echo "kontrola-site --samotest: OK"
