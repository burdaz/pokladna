#!/usr/bin/env bash
# Kontrola síťových pojistek (docs/20 kap. 8; bezpecak N1b, B4, B14). Blokující krok CI.
# Síť smí jít jen přes modul `eet` (EetOdesilac); `shared` a `core` Ktor nepoužívají.
#   S1  `shared/`, `core/`, `androidApp/` (build soubory i zdroje, vč. testů): žádné `io.ktor`, `libs.ktor…`,
#       `libs.bundles.ktor…`, `ktor-client…` (závislost ani import / plně kvalifikované jméno)
#   S1b `shared/`, `core/`, `androidApp/`, `iosApp/`: žádná síť přes API platformy (`java.net.`, `javax.net.`,
#       `okhttp3`, `NSURLSession`, `NSURLConnection`, `URLSession`)
#   S2  kdekoli mimo dokumentaci a statické soubory webu (`web/**` jen html, css, md, png, svg: nesestavují se
#       a PR jen s nimi tento krok přeskočí; přípony držet shodné s `povolena()` v tools/ci/zmeny.sh):
#       žádný `ktor-client-logging` (katalog, build, verification-metadata,
#       přístupový objekt `libs.ktor.client.logging`, import `io.ktor.client.plugins.logging`)
#   S3  produkční zdroje (`src/**` kromě `<modul>/src/*Test`, `<modul>/src/test`, ukotveno ke kořeni modulu; i `src/debug`, `src/release`) a `iosApp`
#       (`*.plist`, `*.swift`): žádné interceptory (`addInterceptor`, `interceptors()` …), cleartext
#       (`CLEARTEXT`, `usesCleartextTraffic`, `cleartextTrafficPermitted`), vlastní TLS (`sslSocketFactory`,
#       `hostnameVerifier`, `certificatePinner`, `X509TrustManager`, `credentialForTrust`,
#       `URLCredential(trust:`), uživatelské CA
#       a výjimky NSC (`src="user"`, `debug-overrides`, `overridePins`), klíč `NSAppTransportSecurity`
#       (ATS bez výjimek, pokryje všechny `NS…` výjimky)
#   S4  plisty v `iosApp` jen jako XML v UTF-8 (začínají `<?xml`) – binární/UTF-16 by grep neviděl
# `git grep` bez `-I`: shoda v souboru, který `.gitattributes` označí za binární, je také porušení.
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
S1B_VZOR='java\.net\.|javax\.net\.|okhttp3|NSURLSession|NSURLConnection|URLSession'
S2_VZOR='ktor-client-logging|ktor\.client\.logging|client\.plugins\.logging'
S3_VZOR='addInterceptor|addNetworkInterceptor|[iI]nterceptors\(\)|CLEARTEXT|usesCleartextTraffic|cleartextTrafficPermitted|sslSocketFactory|hostnameVerifier|certificatePinner|X509TrustManager|credentialForTrust|URLCredential\(trust|debug-overrides|src=.user|overridePins|NSAppTransportSecurity'

S2_CESTY=( '.' ':(exclude)docs/**' ':(exclude,glob)**/*.md' ':(exclude)tools/ci/kontrola-site.sh'
  ':(exclude,glob)web/**/*.[hH][tT][mM][lL]' ':(exclude,glob)web/**/*.[cC][sS][sS]' ':(exclude,glob)web/**/*.[mM][dD]'
  ':(exclude,glob)web/**/*.[pP][nN][gG]' ':(exclude,glob)web/**/*.[sS][vV][gG]' )
# Jediný NSC aplikace (docs/32 kap. 6.1) nese `cleartextTrafficPermitted="false"`: u něj se atribut povolí jen
# s hodnotou false (S3b), ostatní vzory S3 platí i tam; podrobná pravidla NSC dává M6 (kontrola-manifestu.sh).
NSC=androidApp/src/main/res/xml/network_security_config.xml
S3_VZOR_NSC='addInterceptor|addNetworkInterceptor|[iI]nterceptors\(\)|CLEARTEXT|usesCleartextTraffic|sslSocketFactory|hostnameVerifier|certificatePinner|X509TrustManager|credentialForTrust|URLCredential\(trust|debug-overrides|src=.user|overridePins|NSAppTransportSecurity|cleartextTrafficPermitted[[:space:]]*=[[:space:]]*["'"'"']([^f]|f[^a])'
S3_CESTY=( ':(glob)**/src/**' ":(exclude)$NSC" ':(exclude,glob)*/src/*Test/**' ':(exclude,glob)*/src/test/**' ':(glob)iosApp/**/*.plist' ':(glob)iosApp/**/*.swift' )

poruseni=0

# pravidlo <název> <popis> <vzor> <pathspec…>
pravidlo() {
  local nazev=$1 popis=$2 vzor=$3 rc pocet
  shift 3
  # rozsah nesmí být prázdný (přejmenovaný modul by jinak pravidlo tiše vypnul)
  pocet=$(git ls-files -- "$@" | wc -l | tr -d ' ') || { echo "kontrola-site: git ls-files selhal ($nazev)" >&2; exit 2; }
  [ "$pocet" -gt 0 ] || { echo "kontrola-site: $nazev – žádné soubory v rozsahu" >&2; exit 2; }
  set +e
  git grep -n -E -e "$vzor" -- "$@"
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
  pravidlo S1 "Ktor v androidApp (síť jen přes eet, docs/20 kap. 8)" "$S1_VZOR" androidApp/
  for m in shared core androidApp iosApp; do
    pravidlo S1b "síť přes API platformy v $m (síť jen přes eet)" "$S1B_VZOR" "$m/"
  done
  pravidlo S2 "ktor-client-logging (B4)" "$S2_VZOR" "${S2_CESTY[@]}"
  pravidlo S3 "interceptor, cleartext, vlastní TLS nebo výjimka ATS/NSC v produkčním kódu (B14)" "$S3_VZOR" "${S3_CESTY[@]}"
  pravidlo S3b "výjimka v NSC aplikace (cleartext jen s hodnotou false, B14)" "$S3_VZOR_NSC" "$NSC"
  # S4: plist jen jako XML (binární nebo UTF-16 plist by S3 neviděla)
  plisty=$(git ls-files -- ':(glob)iosApp/**/*.plist') || { echo "kontrola-site: git ls-files selhal (S4)" >&2; exit 2; }
  [ -n "$plisty" ] || { echo "kontrola-site: S4 – žádné soubory v rozsahu" >&2; exit 2; }
  while IFS= read -r p; do
    zacatek=$(head -c 5 "$p") || { echo "kontrola-site: nečitelný $p" >&2; exit 2; }
    if [ "$zacatek" != '<?xml' ]; then
      echo "kontrola-site: PORUŠENÍ S4 – $p není XML plist v UTF-8 (plutil -convert xml1)" >&2
      poruseni=$((poruseni + 1))
    fi
  done <<< "$plisty"
  if [ "$poruseni" -gt 0 ]; then exit 1; fi
  echo "kontrola-site: OK"
  exit 0
fi

# --- samotest: dočasné git repo s minimální strukturou, každý případ zvlášť ---
unset GIT_DIR GIT_WORK_TREE GIT_INDEX_FILE GIT_COMMON_DIR GIT_OBJECT_DIRECTORY  # nikdy nesahat na index skutečného repa (hooky)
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
  mkdir -p "$repo/androidApp/src/main/res/xml"
  printf '<network-security-config><base-config cleartextTrafficPermitted="false"><trust-anchors><certificates src="system"/></trust-anchors></base-config></network-security-config>\n' \
    > "$repo/$NSC"
  printf '<?xml version="1.0" encoding="UTF-8"?>\n<plist><dict/></plist>\n' > "$repo/iosApp/iosApp/Info.plist"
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
    "$repo/iosApp" "$repo/gradle" "$repo/docs" "$repo/x" "$repo/web" "$repo/WEB" "$repo/.gitattributes"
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
pripad 1 "S1 libs.ktor v build androidApp"  androidApp/build.gradle.kts 'dependencies { implementation(libs.ktor.client.okhttp) }'
pripad 1 "S1b java.net v shared/androidMain" shared/src/androidMain/kotlin/C.kt 'val c = java.net.URL(u).openConnection()'
pripad 1 "S1b javax.net v core"            core/src/jvmMain/kotlin/C.kt 'import javax.net.ssl.HttpsURLConnection'
pripad 1 "S1b okhttp3 v androidApp"        androidApp/src/main/kotlin/C.kt 'import okhttp3.OkHttpClient'
pripad 1 "S1b okhttp v build androidApp"   androidApp/build.gradle.kts 'dependencies { implementation("com.squareup.okhttp3:okhttp:5.0.0") }'
pripad 1 "S1b NSURLSession v shared/iosMain" shared/src/iosMain/kotlin/C.kt 'import platform.Foundation.NSURLSession'
pripad 1 "S1b URLSession ve Swiftu"        iosApp/iosApp/A.swift 'let t = URLSession.shared.dataTask(with: u)'
pripad 0 "S1b java.net v eet povolen"      eet/src/jvmMain/kotlin/C.kt 'import java.net.SocketTimeoutException'
# S2
pripad 1 "S2 katalog"                        gradle/libs.versions.toml 'ktor-client-logging = { module = "io.ktor:ktor-client-logging" }'
pripad 1 "S2 přístupový objekt v eet"        eet/build.gradle.kts 'dependencies { implementation(libs.ktor.client.logging) }'
pripad 1 "S2 import v eet testu"             eet/src/jvmTest/kotlin/C.kt 'import io.ktor.client.plugins.logging.Logging'
pripad 1 "S2 verification-metadata"          gradle/verification-metadata.xml '<component group="io.ktor" name="ktor-client-logging" version="3.5.1">'
pripad 0 "S2 v dokumentaci povolen"          x/README.md 'ktor-client-logging je zakázaný'
for p in web/index.html web/a/navod.html web/styl.css web/README.MD web/ikona.svg web/obrazky/x.png web/obrazky/x.PNG; do
  pripad 0 "S2 $p povolen"                   "$p" 'ktor-client-logging'
done
for p in web/build.gradle.kts web/x.kt web/libs.versions.toml web/x.js web/x.txt web/.htaccess web/x.html.kt \
  WEB/x.html x/web/x.html x/index.html eet/x.html; do
  pripad 1 "S2 $p"                           "$p" 'ktor-client-logging'
done
# S3
pripad 1 "S3 platí i pro web/src"            web/src/x.html 'CLEARTEXT'
pripad 1 "S3 addInterceptor v okhttpMain"    eet/src/okhttpMain/kotlin/C.kt 'engine { addInterceptor(i) }'
pripad 1 "S3 addNetworkInterceptor"          eet/src/jvmMain/kotlin/C.kt 'b.addNetworkInterceptor(i)'
pripad 1 "S3 ConnectionSpec.CLEARTEXT"       eet/src/okhttpMain/kotlin/C.kt 'connectionSpecs(listOf(ConnectionSpec.CLEARTEXT))'
pripad 1 "S3 usesCleartextTraffic"           androidApp/src/main/AndroidManifest.xml '<application android:usesCleartextTraffic="true"/>'
pripad 1 "S3 cleartextTrafficPermitted"      androidApp/src/main/res/xml/nsc.xml '<base-config cleartextTrafficPermitted="true"/>'
pripad 1 "S3 NSAllowsArbitraryLoads"         iosApp/iosApp/Info.plist '<key>NSAllowsArbitraryLoads</key><true/>'
pripad 1 "S3 interceptors() +=" eet/src/okhttpMain/kotlin/C.kt 'b.apply { interceptors() += i }'
pripad 1 "S3 networkInterceptors()"     eet/src/okhttpMain/kotlin/C.kt 'b.networkInterceptors().add(i)'
pripad 1 "S3 hostnameVerifier"            eet/src/jvmMain/kotlin/C.kt 'b.hostnameVerifier { _, _ -> true }'
pripad 1 "S3 X509TrustManager"            eet/src/androidMain/kotlin/C.kt 'object T : X509TrustManager'
pripad 1 "S3 credentialForTrust v iosMain" eet/src/iosMain/kotlin/C.kt 'NSURLCredential.credentialForTrust(t)'
pripad 1 "S3 credentialForTrust ve Swiftu" iosApp/iosApp/A.swift 'completion(.useCredential, URLCredential(trust: t))'
pripad 1 "S3 debug source set NSC"        androidApp/src/debug/res/xml/nsc.xml '<base-config cleartextTrafficPermitted="true"/>'
pripad 0 "S3b NSC aplikace s cleartext=false povolen" "$NSC" '<network-security-config><base-config cleartextTrafficPermitted="false"/></network-security-config>'
pripad 1 "S3b NSC aplikace s cleartext=true"  "$NSC" '<base-config cleartextTrafficPermitted="true"/>'
pripad 1 "S3b NSC aplikace s cleartext=@ref"  "$NSC" '<base-config cleartextTrafficPermitted="@bool/x"/>'
pripad 1 "S3b NSC aplikace s uživatelskou CA" "$NSC" '<certificates src="user"/>'
pripad 1 "S3b NSC aplikace s debug-overrides" "$NSC" '<debug-overrides/>'
pripad 1 "S3 uživatelské CA"            androidApp/src/main/res/xml/nsc.xml '<certificates src="user"/>'
pripad 1 "S3 debug-overrides"             androidApp/src/release/res/xml/nsc.xml '<debug-overrides/>'
pripad 1 "S3 NSAppTransportSecurity"      iosApp/iosApp/Info.plist '<?xml version="1.0"?><plist><dict><key>NSAppTransportSecurity</key><dict/></dict></plist>'
pripad 1 "S4 binární plist"               iosApp/iosApp/Info.plist 'bplist00'
pripad 0 "S3 v src/test povolen"          androidApp/src/test/kotlin/C.kt 'b.hostnameVerifier { _, _ -> true }'
pripad 1 "S3 vnořené …/src/commonMain/kotlin/src/jvmTest" shared/src/commonMain/kotlin/src/jvmTest/C.kt 'b.hostnameVerifier { _, _ -> true }'
pripad 1 "S3 vnořené …/src/main/kotlin/src/test"          androidApp/src/main/kotlin/src/test/C.kt 'b.hostnameVerifier { _, _ -> true }'
# .gitattributes -diff nesmí kontrolu vypnout (git grep bez -I)
printf 'shared/** -diff\n' > "$repo/.gitattributes"
pripad 1 "S1 i se shared/** -diff v .gitattributes" shared/src/commonMain/kotlin/C.kt 'import io.ktor.client.HttpClient'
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
