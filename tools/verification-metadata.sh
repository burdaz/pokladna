#!/usr/bin/env bash
# Přegeneruje gradle/verification-metadata.xml (Gradle dependency verification, jen sha256).
# Jeden příkaz pro autora i ostatní sessions; postup a kdy ho spustit: docs/11.
#
# Použití: tools/verification-metadata.sh [--no-docker] [--prune] [další Gradle úlohy…]
#   --no-docker  přeskočí krok 2 (Linux v Dockeru); artefakty pro Linux pak doplní až selhání CI
#   --prune      před generováním vyprázdní <components> (úklid starých verzí; znovu-TOFU všeho,
#                používat zřídka); zbylé checksumy se porovnají s původním souborem
#   další úlohy  (např. detekt/ktlint z jiné větve) se přidají k oběma krokům
#
# Kroky: 1) macOS: --write-verification-metadata sha256 nad úlohami všech jobů CI + lokální úlohy (ULOHY_LOKALNI)
#        2) Linux amd64 v Dockeru nad čistou kopií `git ls-files` (bez bind mountů): úlohy jobů jvm-android a lint
#        3) kontrola, že se žádný existující sha256 nezměnil/nezmizel a nepřibyl <also-trust>
#        4) ověřovací běh strict bez zápisu
# Nikdy nepoužívat `--dependency-verification lenient` ani ho nezapisovat do gradle.properties.
set -euo pipefail
cd "$(dirname "$0")/.."
ROOT=$(pwd)
VM=gradle/verification-metadata.xml

# Udržovat shodně s .github/workflows/ci.yml (job jvm-android, job ios).
ULOHY_JVM_ANDROID=(:eet:jvmTest :core:jvmTest :core:compileAndroidMain :core:compileAndroidDeviceTest :androidApp:assembleDebug
  :shared:testAndroidHostTest :core:verifySqlDelightMigration)
# Poslední dvě úlohy pokrývají resolvování zdrojů (kotlin_resources.zip), které si vyžádá xcodebuild
# přes :shared:embedAndSignAppleFrameworkForXcode (krok Xcode build v ci.yml); samotné linkDebugFramework… ho nezachytí.
ULOHY_IOS=(:eet:iosSimulatorArm64Test :core:iosSimulatorArm64Test :shared:linkDebugFrameworkIosSimulatorArm64
  :shared:iosSimulatorArm64Test
  :shared:iosArm64ResolveResourcesFromDependencies :shared:iosSimulatorArm64ResolveResourcesFromDependencies)
# Job lint v ci.yml (ubuntu): ktlintCheck, detekt (JavaExec konfigurace detektCli/ktlintCli resolvují při exekuci).
ULOHY_LINT=(ktlintCheck detekt)
# Lokální úlohy mimo CI (docs/11): release build a Android lint stahují nástroje lintu (groovy, lint-*),
# které úlohy CI neresolvují; bez nich by lokální build padal na verifikaci. Jen krok 1 a 4 (macOS).
ULOHY_LOKALNI=(:androidApp:assembleRelease :androidApp:lintDebug :core:assembleAndroidDeviceTest)
# Image nástroje generování připnutý na digest (tag 17-jdk, digest k 12. 12. 2026).
# Obnovit ručně (docker buildx imagetools inspect eclipse-temurin:17-jdk); Renovate ho v .sh neaktualizuje.
IMAGE='eclipse-temurin:17-jdk@sha256:1d0ac6d98a063ae0e3971141faa815077dbf7a76aff7759fd1123d7256307ca9'

DOCKER=1
PRUNE=0
DALSI=()
for a in "$@"; do
  case "$a" in
    --no-docker) DOCKER=0 ;;
    --prune) PRUNE=1 ;;
    *) DALSI+=("$a") ;;
  esac
done

TMP=$(mktemp -d)
ZALOHA="$TMP/puvodni.xml"
KONTEJNER=""
cleanup() {
  rc=$?
  [ -n "$KONTEJNER" ] && docker rm -f "$KONTEJNER" >/dev/null 2>&1 || true
  # Při selhání vrátit původní soubor (jinak by po --prune nebo napůl dokončeném běhu zůstal neúplný).
  if [ "$rc" != 0 ] && [ -f "$ZALOHA" ]; then
    cp "$ZALOHA" "$VM"
    echo "Selhání (exit $rc): $VM vrácen do původního stavu." >&2
  fi
  rm -rf "$TMP"
}
trap cleanup EXIT

# Základní soubor s konfigurací (Gradle při zápisu konfiguraci zachová a doplní <components>).
if [ ! -f "$VM" ]; then
  echo "== $VM neexistuje, vytvářím s výchozí konfigurací"
  cat >"$VM" <<'XML'
<?xml version="1.0" encoding="UTF-8"?>
<verification-metadata xmlns="https://schema.gradle.org/dependency-verification" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance" xsi:schemaLocation="https://schema.gradle.org/dependency-verification https://schema.gradle.org/dependency-verification/dependency-verification-1.3.xsd">
   <configuration>
      <verify-metadata>true</verify-metadata>
      <verify-signatures>false</verify-signatures>
      <trusted-artifacts>
         <trust file=".*-javadoc[.]jar" regex="true"/>
         <trust file=".*-sources[.]jar" regex="true"/>
      </trusted-artifacts>
   </configuration>
   <components/>
</verification-metadata>
XML
fi
cp "$VM" "$ZALOHA"

# Vypíše řádky "group:name:version|artefakt|sha256" (seřazené) z verification-metadata.
extrahuj() {
  awk '
    /<component / { g=a($0,"group"); n=a($0,"name"); v=a($0,"version") }
    /<artifact / { art=a($0,"name") }
    /<sha256 / { print g ":" n ":" v "|" art "|" a($0,"value") }
    function a(s, k,   r) { if (match(s, k "=\"[^\"]*\"")) { r=substr(s, RSTART+length(k)+2, RLENGTH-length(k)-3); return r } return "" }
  ' "$1" | sort -u
}

if [ "$PRUNE" = 1 ]; then
  echo "== --prune: vyprazdňuji <components> (konfigurace zůstává)"
  awk '
    /<components>/ { print "   <components/>"; skip=1; next }
    /<components\/>/ { print; next }
    /<\/components>/ { skip=0; next }
    !skip { print }
  ' "$ZALOHA" >"$VM"
fi

echo "== Krok 1: macOS – generování checksumů"
./gradlew --write-verification-metadata sha256 --console=plain "${ULOHY_JVM_ANDROID[@]}" "${ULOHY_IOS[@]}" "${ULOHY_LINT[@]}" "${ULOHY_LOKALNI[@]}" ${DALSI[@]+"${DALSI[@]}"} --rerun-tasks

if [ "$DOCKER" = 1 ]; then
  echo "== Krok 2: Linux amd64 v Dockeru (pod emulací trvá cca 20 minut, log jen při chybě)"
  SRC="$TMP/src"
  mkdir -p "$SRC"
  git ls-files -z | tar --null -T - -cf - | tar -xf - -C "$SRC"
  cp "$VM" "$SRC/$VM"
  # Kopie nesmí obsahovat tajné/lokální soubory.
  if find "$SRC" \( -path "$SRC/docs/zdroje" -o -path "$SRC/docs/zdroje/*" -o -name '*.p12' \
       -o -name 'local.properties' -o -name 'password*' \) | grep -q .; then
    echo "CHYBA: kopie zdrojů obsahuje docs/zdroje, *.p12, local.properties nebo password*" >&2
    exit 1
  fi
  KONTEJNER=$(docker create --platform linux/amd64 -e ANDROID_HOME=/sdk -e CI=true -w /src "$IMAGE" bash -c '
    set -e
    mkdir -p /sdk/licenses
    printf "\n24333f8a63b6825ea9c5514f83c2829b004d1fee" > /sdk/licenses/android-sdk-license
    ./gradlew --no-daemon --console=plain --write-verification-metadata sha256 "$@"
  ' bash --rerun-tasks "${ULOHY_JVM_ANDROID[@]}" "${ULOHY_LINT[@]}" ${DALSI[@]+"${DALSI[@]}"})
  docker cp "$SRC/." "$KONTEJNER:/src"
  if ! docker start -a "$KONTEJNER" >"$TMP/docker.log" 2>&1; then
    echo "CHYBA: Gradle v kontejneru selhal, konec logu:" >&2
    tail -60 "$TMP/docker.log" >&2
    exit 1
  fi
  docker cp "$KONTEJNER:/src/$VM" "$TMP/linux.xml"
  # Sloučení: Linuxový běh vychází z macOS souboru (poslán dovnitř), takže je nadmnožinou.
  cp "$TMP/linux.xml" "$VM"
else
  echo "VAROVÁNÍ: --no-docker, Linuxové artefakty (aapt2 linux, kotlin-native-prebuilt linux-x86_64) nejsou doplněny;"
  echo "          doplní je až selhání CI (název artefaktu ve výpisu) nebo opakovaný běh bez --no-docker." >&2
fi

echo "== Krok 3: kontrola změn proti záloze"
extrahuj "$ZALOHA" >"$TMP/stare.txt"
extrahuj "$VM" >"$TMP/nove.txt"
CHYBY=0
# Existující (zbylé) checksumy musí být shodné: řádek ze staré verze nesmí chybět v nové.
# U --prune se porovnávají jen komponenty, které v nové verzi zůstaly.
if [ "$PRUNE" = 1 ]; then
  cut -d'|' -f1,2 "$TMP/nove.txt" | sort -u >"$TMP/klice-nove.txt"
  while IFS= read -r r; do
    k=${r%|*}
    grep -qxF "$k" "$TMP/klice-nove.txt" && echo "$r"
  done <"$TMP/stare.txt" >"$TMP/stare-porovnat.txt" || true
else
  cp "$TMP/stare.txt" "$TMP/stare-porovnat.txt"
fi
PORUSENI=$(comm -23 <(sort -u "$TMP/stare-porovnat.txt") "$TMP/nove.txt" || true)
if [ -n "$PORUSENI" ]; then
  echo "CHYBA: existující sha256 se změnil nebo zmizel:" >&2
  echo "$PORUSENI" >&2
  CHYBY=1
fi
if grep -q '<also-trust' "$VM"; then
  echo "CHYBA: v $VM přibyl <also-trust>" >&2
  CHYBY=1
fi
if ! grep -q '<verify-metadata>true</verify-metadata>' "$VM"; then
  echo "CHYBA: konfigurace verify-metadata není true" >&2
  CHYBY=1
fi
if [ "$CHYBY" = 1 ]; then
  echo "Vracím původní soubor." >&2
  cp "$ZALOHA" "$VM"
  exit 1
fi

echo "== Krok 4: ověřovací běh (strict, bez zápisu)"
./gradlew --console=plain "${ULOHY_JVM_ANDROID[@]}" "${ULOHY_IOS[@]}" "${ULOHY_LINT[@]}" "${ULOHY_LOKALNI[@]}" ${DALSI[@]+"${DALSI[@]}"}

echo "== Hotovo. Změny:"
git diff --stat "$VM" || true
echo "Zkontrolujte diff (jen očekávané skupiny a verze) a commitněte $VM."
