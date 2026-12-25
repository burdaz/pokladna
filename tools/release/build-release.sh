#!/usr/bin/env bash
# =====================================================================================
#  Podepsaný release Androidu (AAB pro Google Play + APK pro GitHub Releases), docs/21.
#
#  SPOUŠTÍ JEN AUTOR VE VLASTNÍM TERMINÁLU.
#  NIKDY agent ani Claude Code, NIKDY přes tools/claude/gradle.sh (výstup a prostředí
#  by viděl model; hesla se načítají z Keychain).
# =====================================================================================
#
# Předpoklady:
#   - čistý pracovní strom, HEAD otagovaný v$MARKETING_VERSION (version.properties),
#     verze vyšší než nejvyšší předchozí tag v*; HEAD je v origin/main (skript si ho načte, potřebuje síť);
#   - nástroje kontrol artefaktu: aapt2 a apkanalyzer z Android SDK, python3, bundletool (BUNDLETOOL=<cesta>
#     nebo PATH) a ladicí keystore ~/.android/debug.keystore;
#   - cesta ke keystore a alias: POKLADNA_KEYSTORE_FILE / POKLADNA_KEY_ALIAS v prostředí,
#     nebo pokladna.signing.storeFile / pokladna.signing.keyAlias v local.properties;
#   - hesla v macOS Keychain (generic password; účet = $POKLADNA_KEYCHAIN_ACCOUNT, výchozí $USER):
#       služba pokladna-keystore  heslo úložiště (povinné)
#       služba pokladna-key       heslo klíče (volitelné; jinak = heslo úložiště, u PKCS12 obvyklé)
#     položky vytvořit s -T "" (bez důvěryhodných aplikací) a přístup nikdy nepovolovat trvale;
#   - tools/release/cert-sha256.txt: SHA-256 otisk podpisového certifikátu (64 hex, jeden řádek).
#
# Hesla jdou jen do prostředí jednoho příkazu Gradle (ne export, ne -P, ne argumenty).
# Skript vyžaduje interaktivní terminál, odmítne init skripty a javaagenty v Gradle user home
# a spouští Gradle bez JAVA_TOOL_OPTIONS, _JAVA_OPTIONS, GRADLE_OPTS a JAVA_OPTS.
# Výstupy: build/release/pokladna-X.Y.Z.aab (Google Play) a .apk (GitHub Releases).
# Gradle běží s jednorázovým daemonem (--no-daemon), bez configuration cache a build cache,
# Kotlin kompilátor v procesu (žádný Kotlin daemon). Sdílené daemony se NEZASTAVUJÍ
# (žádné --stop ani pkill – běží v nich jiné sessions).
set -euo pipefail

if [ -n "${CLAUDECODE:-}" ]; then
  echo "✖ build-release.sh nespouštěj z Claude Code ani agentem – jen autor ve vlastním terminálu." >&2
  exit 1
fi
# CLAUDECODE jde obejít (env -u); interaktivní terminál agent nemá.
if ! { [ -t 0 ] && [ -t 2 ]; }; then
  echo "✖ build-release.sh vyžaduje interaktivní terminál (spouští jen autor ručně)." >&2
  exit 1
fi

root=$(cd "$(dirname "$0")/../.." && pwd)
cd "$root"

die() { echo "✖ $*" >&2; exit 1; }
local_prop() {
  # hodnota klíče z local.properties (jen ne-tajné údaje); prázdná, když soubor nebo klíč chybí
  [ -f local.properties ] || return 0
  sed -n "s/^[[:space:]]*${1//./\\.}[[:space:]]*[=:][[:space:]]*//p" local.properties | tail -1 | sed 's/[[:space:]]*$//'
}

# --- 0) prostředí: žádná session Claude Code, žádné init skripty ani javaagenty v Gradlu ---
others=$(pgrep -fl claude 2>/dev/null | grep -v 'build-release\.sh' || true)
if [ -n "$others" ]; then
  echo "⚠ Běží procesy s „claude“ v příkazu:" >&2
  echo "$others" >&2
  read -r -p "Během release buildu nemá běžet žádná session Claude Code. Přesto pokračovat? Napiš „ano“: " answer
  [ "$answer" = "ano" ] || die "Přerušeno – ukonči sessions Claude Code a spusť znovu."
fi
guh=${GRADLE_USER_HOME:-$HOME/.gradle}
for f in "$guh"/init.d/* "$guh/init.gradle" "$guh/init.gradle.kts"; do
  [ -e "$f" ] && die "Nalezen init skript Gradlu $f – mohl by číst hesla z prostředí. Přesuň ho pryč a spusť znovu."
done
if [ -f "$guh/gradle.properties" ] && grep -qE 'javaagent|agentlib|-Xbootclasspath' "$guh/gradle.properties"; then
  die "$guh/gradle.properties obsahuje javaagent/agentlib/-Xbootclasspath – odstraň je a spusť znovu."
fi

# --- 1) verze a git ---
tools/release/check-version.sh >/dev/null || die "Neplatná verze nebo project.pbxproj (spusť tools/release/check-version.sh)."
version=$(sed -n 's/^MARKETING_VERSION=//p' version.properties)
tag="v$version"

[ -z "$(git status --porcelain)" ] || die "Pracovní strom není čistý (git status) – release jen z commitnutého stavu."
git tag --points-at HEAD | grep -qxF "$tag" || die "HEAD není otagovaný $tag (git tag -a $tag -m \"Verze $version\")."
head=$(git rev-parse HEAD) # před kopírováním výstupů se ověří, že se během buildu nezměnil
# Vydává se jen commit sloučený do chráněného main (zelené CI na main ověřit ručně, docs/21 kap. 8). Čerstvý
# stav ze serveru, plný název reference (lokální větev „origin/main“ nesmí mít přednost); selhání fetch = konec.
git fetch --quiet --no-tags origin '+refs/heads/main:refs/remotes/origin/main' \
  || die "Nelze načíst origin/main (git fetch) – bez ověření původu commitu se nevydává."
git merge-base --is-ancestor "$head" refs/remotes/origin/main \
  || die "HEAD ${head:0:8} není v origin/main – vydává se jen commit sloučený přes PR (docs/21)."
echo "✔ HEAD ${head:0:8} ($tag) je v origin/main"

# Výstup z dřívějšího běhu téže verze by se po selhání kontrol mohl omylem nahrát – nemazat, jen odmítnout.
out_aab="build/release/pokladna-$version.aab"
out_apk="build/release/pokladna-$version.apk"
for f in "$out_aab" "$out_apk"; do
  if [ -e "$f" ]; then die "$f už existuje z dřívějšího běhu – přesuň ho pryč a spusť znovu."; fi
done

code_of() { # vX.Y.Z → X*10000+Y*100+Z, jinak prázdné
  if [[ $1 =~ ^v(0|[1-9][0-9]?)\.(0|[1-9][0-9]?)\.(0|[1-9][0-9]?)$ ]]; then
    echo $((BASH_REMATCH[1] * 10000 + BASH_REMATCH[2] * 100 + BASH_REMATCH[3]))
  fi
}
current_code=$(code_of "$tag")
prev=""
while IFS= read -r t; do
  [ "$t" = "$tag" ] && continue
  [ -n "$(code_of "$t")" ] && { prev=$t; break; }
done < <(git tag --list 'v*' --sort=-v:refname)
if [ -n "$prev" ] && [ "$current_code" -le "$(code_of "$prev")" ]; then
  die "Verze $version není vyšší než předchozí tag $prev."
fi

# --- 2) otisk certifikátu, keystore, nástroje ---
certfile=tools/release/cert-sha256.txt
[ -f "$certfile" ] || die "Chybí $certfile. Po vytvoření klíče do něj zapiš SHA-256 otisk certifikátu
  (keytool -list -v -keystore <keystore> -alias <alias> → řádek SHA256, jeden řádek 64 hex bez dvojteček; docs/21)."
expected=$(tr -d '[:space:]:' < "$certfile" | tr 'A-F' 'a-f')
[[ $expected =~ ^[0-9a-f]{64}$ ]] || die "$certfile musí obsahovat jeden SHA-256 otisk (64 hex znaků)."

store_file=${POKLADNA_KEYSTORE_FILE:-$(local_prop pokladna.signing.storeFile)}
key_alias=${POKLADNA_KEY_ALIAS:-$(local_prop pokladna.signing.keyAlias)}
[ -n "$store_file" ] || die "Chybí cesta ke keystore (POKLADNA_KEYSTORE_FILE nebo pokladna.signing.storeFile v local.properties)."
[ -n "$key_alias" ] || die "Chybí alias klíče (POKLADNA_KEY_ALIAS nebo pokladna.signing.keyAlias v local.properties)."
case "$store_file" in "~/"*) store_file="$HOME/${store_file#\~/}" ;; esac
[ -f "$store_file" ] || die "Keystore neexistuje: $store_file"

sdk=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$(local_prop sdk.dir)}}
[ -n "$sdk" ] && [ -d "$sdk/build-tools" ] || die "Nenalezen Android SDK (ANDROID_HOME nebo sdk.dir v local.properties)."
bt=$(ls "$sdk/build-tools" | sort -V | tail -1)
apksigner="$sdk/build-tools/$bt/apksigner"
[ -x "$apksigner" ] || die "Nenalezen apksigner v $sdk/build-tools/$bt."
command -v keytool >/dev/null || die "Nenalezen keytool (JDK ≥ 17 v PATH)."
command -v jarsigner >/dev/null || die "Nenalezen jarsigner (JDK ≥ 17 v PATH)."
# Nástroje kontrol artefaktu (krok 7) se ověřují už tady, ať chybějící nástroj neshodí skript až po buildu.
# Kontroly dostanou cesty výslovně (SDK může být jen v local.properties).
aapt2="$sdk/build-tools/$bt/aapt2"
[ -x "$aapt2" ] || die "Nenalezen aapt2 v $sdk/build-tools/$bt."
apkanalyzer=$(find "$sdk/cmdline-tools" -mindepth 3 -maxdepth 3 -name apkanalyzer -type f 2>/dev/null | sort -V | tail -1) || true
[ -n "$apkanalyzer" ] && [ -x "$apkanalyzer" ] || die "Nenalezen apkanalyzer v $sdk/cmdline-tools (SDK Manager → Android SDK Command-line Tools)."
command -v python3 >/dev/null || die "Nenalezen python3 (kontrola manifestu)."
bundletool=${BUNDLETOOL:-$(command -v bundletool || true)}
[ -n "$bundletool" ] && [ -f "$bundletool" ] \
  || die "Nenalezen bundletool (kontrola AAB): BUNDLETOOL=<cesta k bundletool nebo .jar>, nebo bundletool v PATH."
case "$bundletool" in /*) ;; *) bundletool="$root/$bundletool" ;; esac
case "$bundletool" in
  *.jar) command -v java >/dev/null || die "Nenalezena java (bundletool .jar; JDK ≥ 17 v PATH)." ;;
  *) [ -x "$bundletool" ] || die "$bundletool není spustitelný." ;;
esac
debug_ks=${ANDROID_DEBUG_KEYSTORE:-$HOME/.android/debug.keystore}
[ "$(basename "$debug_ks")" = debug.keystore ] || die "ANDROID_DEBUG_KEYSTORE musí být soubor debug.keystore."
[ -f "$debug_ks" ] || die "Chybí ladicí keystore $debug_ks (kontrola AAB; vznikne prvním ladicím sestavením)."

# --- 3) hesla z Keychain (jen do proměnných tohoto shellu, bez exportu) ---
account=${POKLADNA_KEYCHAIN_ACCOUNT:-$USER}
store_pw=""
key_pw=""
cleanup() { unset store_pw key_pw; }
trap cleanup EXIT
store_pw=$(security find-generic-password -s pokladna-keystore -a "$account" -w) \
  || die "Heslo úložiště není v Keychain (služba pokladna-keystore, účet $account)."
[ -n "$store_pw" ] || die "Heslo úložiště v Keychain je prázdné."
key_pw=$(security find-generic-password -s pokladna-key -a "$account" -w 2>/dev/null) || key_pw=""

# --- 4) build ---
echo "→ Release $version ($tag), keystore $store_file, alias $key_alias"
gradle_rc=0
POKLADNA_KEYSTORE_FILE="$store_file" POKLADNA_KEY_ALIAS="$key_alias" \
  POKLADNA_KEYSTORE_PASSWORD="$store_pw" POKLADNA_KEY_PASSWORD="$key_pw" \
  env -u JAVA_TOOL_OPTIONS -u _JAVA_OPTIONS -u GRADLE_OPTS -u JAVA_OPTS \
  ./gradlew --no-daemon --no-configuration-cache --no-build-cache \
  -Pkotlin.compiler.execution.strategy=in-process \
  :androidApp:bundleRelease :androidApp:assembleRelease || gradle_rc=$?

# --- 5) hesla nesmí zůstat v souborech buildu, cache ani logu daemonu (i když Gradle selhal) ---
dirs=()
for d in build .gradle androidApp/build "$guh/caches/build-cache-1" "$guh/daemon"; do
  [ -e "$d" ] && dirs+=("$d")
done
leak=0
if [ ${#dirs[@]} -gt 0 ]; then
  set +e
  if [ -n "$key_pw" ]; then
    grep -rqsF -f <(printf '%s\n%s\n' "$store_pw" "$key_pw") -- "${dirs[@]}"
  else
    grep -rqsF -f <(printf '%s\n' "$store_pw") -- "${dirs[@]}"
  fi
  rc=$?
  set -e
  case $rc in
    0) leak=1 ;;
    1) ;;
    *) die "Kontrola úniku hesla selhala (grep $rc, např. nečitelný soubor) – výstupy nepoužívej, prověř ručně." ;;
  esac
fi
cleanup
[ "$leak" -eq 0 ] || die "Heslo se objevilo v souborech buildu/cache (${dirs[*]}) – výstupy nepoužívej,
  najdi a smaž výskyt (grep -rlF) a zvaž změnu hesla."
if [ "$gradle_rc" -ne 0 ]; then
  echo "✖ Gradle selhal (exit $gradle_rc); kontrola úniku hesla prošla." >&2
  exit "$gradle_rc"
fi

# --- 6) ověření výstupů ---
apk=androidApp/build/outputs/apk/release/androidApp-release.apk
aab=androidApp/build/outputs/bundle/release/androidApp-release.aab
[ -f "$apk" ] || die "Chybí podepsaný APK $apk (nepodepsaný by se jmenoval androidApp-release-unsigned.apk)."
[ -f "$aab" ] || die "Chybí AAB $aab."
tools/release/check-version.sh --android androidApp/build/outputs/apk/release/output-metadata.json

apk_info=$("$apksigner" verify --print-certs "$apk") || die "apksigner: APK není platně podepsaný."
if grep -q 'CN=Android Debug' <<< "$apk_info"; then die "APK je podepsaný ladicím certifikátem (CN=Android Debug)."; fi
apk_sha=$(sed -n 's/^Signer #[0-9]* certificate SHA-256 digest: //p' <<< "$apk_info" | tr 'A-F' 'a-f' | sort -u)
[ -n "$apk_sha" ] || die "apksigner nevypsal otisk certifikátu APK."
[ "$apk_sha" = "$expected" ] || die "Otisk certifikátu APK ($apk_sha) nesouhlasí s $certfile ($expected)."

aab_info=$(keytool -printcert -jarfile "$aab") || die "keytool: AAB nejde přečíst."
if grep -q 'CN=Android Debug' <<< "$aab_info"; then die "AAB je podepsaný ladicím certifikátem (CN=Android Debug)."; fi
aab_sha=$(sed -n 's/^[[:space:]]*SHA256: //p' <<< "$aab_info" | tr -d ':[:space:]' | tr 'A-F' 'a-f' | sort -u)
[ -n "$aab_sha" ] || die "AAB není podepsaný (keytool nevypsal SHA256)."
[ "$aab_sha" = "$expected" ] || die "Otisk certifikátu AAB ($aab_sha) nesouhlasí s $certfile ($expected)."
# jarsigner -strict ověří podpis všech položek AAB. Exit 4 (neověřený řetězec certifikátu) nastane
# u každého samopodepsaného klíče Androidu vždy, proto je přípustný; cokoli jiného je chyba.
set +e
js_out=$(jarsigner -verify -strict "$aab" 2>&1)
js_rc=$?
set -e
if grep -q 'jar is unsigned' <<< "$js_out" || { [ "$js_rc" -ne 0 ] && [ "$js_rc" -ne 4 ]; }; then
  echo "$js_out" >&2
  die "jarsigner: AAB není platně podepsaný (exit $js_rc)."
fi

# --- 7) kontroly artefaktu jako v CI (ci.yml, jvm-android), tady nad podepsaným APK a AAB ---
# ID a debuggable; žádné vývojové náhrady v dexu; manifest a res/xml (M1–M10) v APK i v univerzálním APK z AAB
# (bundletool ho podepisuje jen ladicím keystore). Selhání = výstupy se do build/release nezkopírují.
nevydavat="výstupy nepoužívej (docs/21)"
AAPT2="$aapt2" tools/release/check-apk-prostredi.sh --release "$apk" \
  || die "Kontrola ID a typu sestavení APK neprošla – $nevydavat."
APKANALYZER="$apkanalyzer" tools/release/check-apk-vyvoj.sh "$apk" \
  || die "Kontrola vývojových náhrad v APK neprošla – $nevydavat."
AAPT2="$aapt2" BUNDLETOOL="$bundletool" tools/ci/kontrola-manifestu.sh --release "$apk" --aab "$aab" \
  || die "Kontrola manifestu APK/AAB neprošla – $nevydavat."
echo "✔ Kontroly artefaktu (ID, vývojové náhrady, manifest APK i AAB): OK"

# Artefakt musí odpovídat ohlášenému commitu: během buildu se nesměla přepnout větev ani změnit soubor.
[ "$(git rev-parse HEAD)" = "$head" ] || die "HEAD se během buildu změnil – $nevydavat."
[ -z "$(git status --porcelain)" ] || die "Pracovní strom se během buildu změnil (git status) – $nevydavat."

# --- 8) výstupy s verzí v názvu ---
mkdir -p build/release
cp "$aab" "$out_aab"
cp "$apk" "$out_apk"

echo
echo "✔ Release $version podepsán certifikátem SHA-256 $expected"
echo "  AAB (Google Play):      $out_aab"
echo "  APK (GitHub Releases):  $out_apk"
echo "SHA-256 souborů (do popisu GitHub Release):"
shasum -a 256 "$out_aab" "$out_apk"
