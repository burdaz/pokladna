#!/usr/bin/env bash
# Přegeneruje gradle/verification-metadata.xml (Gradle dependency verification, jen sha256).
# Jeden příkaz pro autora i ostatní sessions; postup a kdy ho spustit: docs/11, „Ověření závislostí“.
#
# Použití: tools/verification-metadata.sh [--no-docker | --jen-docker] [--prune] [další Gradle úlohy…]
#   --no-docker   přeskočí krok 2 (Linux v Dockeru); Linuxové artefakty pak chybí (jen nouzově)
#   --jen-docker  jen krok 2 a 3 (bez macOS): první kontrola Renovate PR – nový kód poběží jen
#                 v kontejneru; vypíše nové komponenty, plný běh (bez voleb) až po jejich kontrole
#   --prune       před generováním vyprázdní <components> (úklid starých verzí; znovu-TOFU všeho,
#                 používat zřídka); zbylé checksumy se porovnají s původním souborem
#   úlohy         jen názvy Gradle úloh (např. :modul:uloha); přidají se ke kroku 1 i 2 –
#                 úlohy jen pro macOS (iOS) patří do ULOHY_IOS, ne jako argument
#
# Kroky: 1) macOS: --write-verification-metadata sha256 nad úlohami všech jobů CI + lokální úlohy (ULOHY_LOKALNI)
#        2) Linux amd64 v Dockeru nad čistou kopií `git ls-files` (bez bind mountů): úlohy jobů jvm-android a lint
#        3) kontrola: konfigurace beze změny, žádný existující sha256 se nezměnil/nezmizel, žádné also-trust,
#           trusted-key, ignored-key; vypíše nové komponenty
#        4) ověřovací běh strict bez zápisu (jen macOS; Linux ověří CI)
# Při jakémkoli selhání se soubor vrátí do původního stavu.
# Nikdy nepoužívat `--dependency-verification lenient` ani ho nezapisovat do gradle.properties.
set -euo pipefail

VM=gradle/verification-metadata.xml

# Udržovat shodně s .github/workflows/ci.yml (job jvm-android, job ios).
ULOHY_JVM_ANDROID=(:eet:jvmTest :core:jvmTest :core:compileAndroidMain :core:compileAndroidDeviceTest :androidApp:assembleDebug
  :shared:testAndroidHostTest :shared:compileAndroidDeviceTest :core:verifySqlDelightMigration :androidApp:assembleRelease)
# Poslední dvě úlohy pokrývají resolvování zdrojů (kotlin_resources.zip), které si vyžádá xcodebuild
# přes :shared:embedAndSignAppleFrameworkForXcode (krok Xcode build v ci.yml); samotné linkDebugFramework… ho nezachytí.
ULOHY_IOS=(:eet:iosSimulatorArm64Test :core:iosSimulatorArm64Test :shared:linkDebugFrameworkIosSimulatorArm64
  :shared:iosSimulatorArm64Test
  :shared:iosArm64ResolveResourcesFromDependencies :shared:iosSimulatorArm64ResolveResourcesFromDependencies)
# Job lint v ci.yml (ubuntu): ktlintCheck, detekt (JavaExec konfigurace detektCli/ktlintCli resolvují při exekuci).
ULOHY_LINT=(ktlintCheck detekt)
# Lokální úlohy mimo CI (docs/11): Android lint a APK instrumentovaných testů (connectedAndroidDeviceTest)
# resolvují artefakty, které úlohy CI nepotřebují; bez nich by lokální build padal na verifikaci.
# Jen krok 1 a 4 (macOS) – do kontejneru se lokální úlohy neposílají.
ULOHY_LOKALNI=(:androidApp:lintDebug :core:assembleAndroidDeviceTest :shared:assembleAndroidDeviceTest)
# Image nástroje generování připnutý na digest (tag 17-jdk, digest k 12. 12. 2026).
# Obnovit ručně (docker buildx imagetools inspect eclipse-temurin:17-jdk); Renovate ho v .sh neaktualizuje.
IMAGE='eclipse-temurin:17-jdk@sha256:1d0ac6d98a063ae0e3971141faa815077dbf7a76aff7759fd1123d7256307ca9'

# Jediná povolená konfigurace (rozhodnutí B9, docs/13 bod 17): jen sha256, trusted jen -sources/-javadoc (IDE).
# Změna konfigurace = vědomá změna tohoto skriptu, ne vedlejší efekt generování.
KONFIGURACE='   <configuration>
      <verify-metadata>true</verify-metadata>
      <verify-signatures>false</verify-signatures>
      <trusted-artifacts>
         <trust file=".*-javadoc[.]jar" regex="true"/>
         <trust file=".*-sources[.]jar" regex="true"/>
      </trusted-artifacts>
   </configuration>'

pouziti() { sed -n '2,20p' "$0" | sed 's/^# \{0,1\}//'; }

# Vypíše blok <configuration>…</configuration> souboru $1.
konfigurace() { awk '/<configuration>/ { p=1 } p { print } /<\/configuration>/ { exit }' "$1"; }

# Vypíše řádky "group:name:version|artefakt|sha256" (seřazené) z verification-metadata $1.
# Selže, když počet extrahovaných řádků nesedí s počtem <sha256 nebo je některé pole prázdné
# (jiný formát souboru by jinak kontrolu tiše vyřadil).
extrahuj() {
  local n_sha out
  n_sha=$(grep -c '<sha256' "$1" || true)
  out=$(awk '
    function a(s, k,   r) { if (match(s, k "=\"[^\"]*\"")) { return substr(s, RSTART+length(k)+2, RLENGTH-length(k)-3) } return "" }
    /<component / { g=a($0,"group"); n=a($0,"name"); v=a($0,"version") }
    /<artifact / { art=a($0,"name") }
    /<sha256 / {
      h=a($0,"value")
      if (g=="" || n=="" || v=="" || art=="" || h=="") { print "PRAZDNE_POLE" ; exit 3 }
      print g ":" n ":" v "|" art "|" h
    }
  ' "$1") || { echo "CHYBA: $1 – neočekávaný formát (prázdné pole)" >&2; return 1; }
  if [ "$(printf '%s\n' "$out" | grep -c .)" != "$n_sha" ]; then
    echo "CHYBA: $1 – extrahováno jiný počet checksumů než <sha256 ($n_sha); změnil se formát?" >&2
    return 1
  fi
  printf '%s\n' "$out" | grep . | sort -u
}

# Kontrola nového souboru $2 proti záloze $1 (prune=$3: 1 = porovnat jen zbylé komponenty).
# Vypíše porušení na stderr a vrátí 1; nové komponenty vypíše na stdout.
kontroluj() {
  local stare=$1 nove=$2 prune=$3 chyby=0 d
  d=$(mktemp -d)
  if [ "$(konfigurace "$nove")" != "$KONFIGURACE" ]; then
    echo "CHYBA: blok <configuration> se liší od povolené konfigurace (skript, KONFIGURACE):" >&2
    diff <(printf '%s\n' "$KONFIGURACE") <(konfigurace "$nove") >&2 || true
    chyby=1
  fi
  if grep -nE '<(also-trust|trusted-key|trusted-keys|ignored-key|ignored-keys|key-servers|pgp)[ />]' "$nove" >&2; then
    echo "CHYBA: v $nove jsou also-trust/trusted-key/ignored-key/key-servers/pgp" >&2
    chyby=1
  fi
  if [ "$(grep -c '<trust ' "$nove" || true)" != 2 ]; then
    echo "CHYBA: v $nove je jiný počet <trust než 2 (-sources, -javadoc)" >&2
    chyby=1
  fi
  extrahuj "$stare" >"$d/stare.txt" || chyby=1
  extrahuj "$nove" >"$d/nove.txt" || chyby=1
  # Existující checksumy musí zůstat: řádek ze staré verze nesmí v nové chybět.
  # U --prune se porovnávají jen artefakty, které v nové verzi zůstaly.
  if [ "$prune" = 1 ]; then
    cut -d'|' -f1,2 "$d/nove.txt" | sort -u >"$d/klice.txt"
    awk -F'|' 'NR==FNR { k[$0]=1; next } ($1 "|" $2) in k' "$d/klice.txt" "$d/stare.txt" >"$d/porovnat.txt"
  else
    cp "$d/stare.txt" "$d/porovnat.txt"
  fi
  local poruseni
  poruseni=$(comm -23 <(sort -u "$d/porovnat.txt") "$d/nove.txt" || true)
  if [ -n "$poruseni" ]; then
    echo "CHYBA: existující sha256 se změnil nebo zmizel:" >&2
    echo "$poruseni" >&2
    chyby=1
  fi
  echo "Nové komponenty (zkontrolovat: jen očekávané skupiny a verze):"
  comm -13 <(cut -d'|' -f1 "$d/stare.txt" | sort -u) <(cut -d'|' -f1 "$d/nove.txt" | sort -u) | sed 's/^/  + /'
  rm -rf "$d"
  return $chyby
}

main() {
  cd "$(dirname "$0")/.."
  local MAC=1 DOCKER=1 PRUNE=0 a
  DALSI=()
  for a in "$@"; do
    case "$a" in
      --no-docker) DOCKER=0 ;;
      --jen-docker) MAC=0 ;;
      --prune) PRUNE=1 ;;
      -h|--help) pouziti; exit 0 ;;
      -*) echo "CHYBA: neznámá volba $a (přepínače Gradlu se nepředávají; --help)" >&2; exit 2 ;;
      *)
        if [[ ! "$a" =~ ^:?[A-Za-z][A-Za-z0-9_.:-]*$ ]]; then
          echo "CHYBA: '$a' není název Gradle úlohy" >&2; exit 2
        fi
        DALSI+=("$a") ;;
    esac
  done
  if [ "$MAC" = 0 ] && [ "$DOCKER" = 0 ]; then
    echo "CHYBA: --jen-docker a --no-docker se vylučují" >&2; exit 2
  fi

  # Docker ověřit před dlouhým krokem 1 (jinak by selhání přišlo až po něm).
  if [ "$DOCKER" = 1 ]; then
    docker info >/dev/null 2>&1 || { echo "CHYBA: Docker neběží (nebo použijte --no-docker)" >&2; exit 1; }
    echo "== Příprava: docker pull $IMAGE"
    docker pull -q --platform linux/amd64 "$IMAGE" >/dev/null
  fi

  TMP=$(mktemp -d)
  ZALOHA="$TMP/puvodni.xml"
  KONTEJNER=""
  trap uklid EXIT

  # Základní soubor s konfigurací (Gradle při zápisu konfiguraci zachová a doplní <components>).
  if [ ! -f "$VM" ]; then
    echo "== $VM neexistuje, vytvářím s výchozí konfigurací"
    {
      echo '<?xml version="1.0" encoding="UTF-8"?>'
      echo '<verification-metadata xmlns="https://schema.gradle.org/dependency-verification" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance" xsi:schemaLocation="https://schema.gradle.org/dependency-verification https://schema.gradle.org/dependency-verification/dependency-verification-1.3.xsd">'
      printf '%s\n' "$KONFIGURACE"
      echo '   <components/>'
      echo '</verification-metadata>'
    } >"$VM"
  fi
  cp "$VM" "$ZALOHA"

  if [ "$PRUNE" = 1 ]; then
    echo "== --prune: vyprazdňuji <components> (konfigurace zůstává)"
    awk '
      /<components>/ { print "   <components/>"; skip=1; next }
      /<components\/>/ { print; next }
      /<\/components>/ { skip=0; next }
      !skip { print }
    ' "$ZALOHA" >"$VM"
  fi

  if [ "$MAC" = 1 ]; then
    echo "== Krok 1: macOS – generování checksumů"
    ./gradlew --write-verification-metadata sha256 --console=plain "${ULOHY_JVM_ANDROID[@]}" "${ULOHY_IOS[@]}" \
      "${ULOHY_LINT[@]}" "${ULOHY_LOKALNI[@]}" ${DALSI[@]+"${DALSI[@]}"} --rerun-tasks
  fi

  if [ "$DOCKER" = 1 ]; then
    echo "== Krok 2: Linux amd64 v Dockeru (pod emulací cca 20–40 minut, log jen při chybě)"
    local SRC="$TMP/src" f duvod spatne=0
    mkdir -p "$SRC"
    git ls-files -z | tar --null -T - -cf - | tar -xf - -C "$SRC"
    cp "$VM" "$SRC/$VM"
    # Kopie nesmí obsahovat tajné/lokální soubory (stejný seznam jako hooky pre-commit/pre-push).
    # shellcheck source=git-hooks/zakazane-cesty.sh
    . tools/git-hooks/zakazane-cesty.sh
    while IFS= read -r -d '' f; do
      f=${f#"$SRC"/}
      if ! duvod=$(zakazana_cesta "$f"); then
        echo "CHYBA: kopie zdrojů obsahuje $f ($duvod)" >&2
        spatne=1
      fi
    done < <(find "$SRC" -type f -print0)
    [ "$spatne" = 0 ] || exit 1
    KONTEJNER=$(docker create --platform linux/amd64 -e ANDROID_HOME=/sdk -e CI=true -w /src "$IMAGE" bash -c '
      set -e
      mkdir -p /sdk/licenses
      printf "\n24333f8a63b6825ea9c5514f83c2829b004d1fee" > /sdk/licenses/android-sdk-license
      # Testy pod emulací amd64 jsou pomalé a časově citlivé (OkHttp transport, mezní doba odezvy) –
      # tady jde jen o resolvování závislostí, testy reálně pouští CI; selhání testu krok nezastaví.
      printf "allprojects { tasks.withType(Test).configureEach { ignoreFailures = true } }\n" > /tmp/testy.init.gradle
      ./gradlew --no-daemon --console=plain -I /tmp/testy.init.gradle --write-verification-metadata sha256 "$@"
    ' bash --rerun-tasks "${ULOHY_JVM_ANDROID[@]}" "${ULOHY_LINT[@]}" ${DALSI[@]+"${DALSI[@]}"})
    docker cp "$SRC/." "$KONTEJNER:/src"
    if ! docker start -a "$KONTEJNER" >"$TMP/docker.log" 2>&1; then
      echo "CHYBA: Gradle v kontejneru selhal, konec logu:" >&2
      tail -60 "$TMP/docker.log" >&2
      exit 1
    fi
    docker cp "$KONTEJNER:/src/$VM" "$TMP/linux.xml"
    if [ ! -f "$TMP/linux.xml" ] || [ -L "$TMP/linux.xml" ]; then
      echo "CHYBA: z kontejneru nepřišel obyčejný soubor $VM" >&2
      exit 1
    fi
    # Linuxový běh vychází ze souboru po kroku 1 (poslán dovnitř), takže je jeho nadmnožinou.
    cp "$TMP/linux.xml" "$VM"
  else
    echo "VAROVÁNÍ: --no-docker – Linuxové artefakty (aapt2 linux, kotlin-native-prebuilt linux-x86_64) nejsou doplněny;" >&2
    echo "          CI může selhat; checksum z výpisu CI = přijetí bez ověření (uvést v PR)." >&2
  fi

  echo "== Krok 3: kontrola změn proti záloze"
  kontroluj "$ZALOHA" "$VM" "$PRUNE"

  if [ "$MAC" = 1 ]; then
    echo "== Krok 4: ověřovací běh strict bez zápisu (macOS; Linux ověří CI)"
    ./gradlew --console=plain "${ULOHY_JVM_ANDROID[@]}" "${ULOHY_IOS[@]}" "${ULOHY_LINT[@]}" \
      "${ULOHY_LOKALNI[@]}" ${DALSI[@]+"${DALSI[@]}"}
  else
    echo "== --jen-docker: macOS kroky přeskočeny. Po kontrole nových komponent spusťte skript bez voleb."
  fi

  echo "== Hotovo. Změny:"
  git diff --stat "$VM" || true
  echo "Zkontrolujte diff (jen očekávané skupiny a verze) a commitněte $VM."
}

uklid() {
  local rc=$?
  if [ -n "${KONTEJNER:-}" ]; then docker rm -f "$KONTEJNER" >/dev/null 2>&1 || true; fi
  # Při selhání vrátit původní soubor (jinak by po --prune nebo napůl dokončeném běhu zůstal neúplný).
  if [ "$rc" != 0 ] && [ -f "${ZALOHA:-}" ]; then
    cp "$ZALOHA" "$VM"
    echo "Selhání (exit $rc): $VM vrácen do původního stavu." >&2
  fi
  rm -rf "${TMP:-}"
}

# Při načtení přes `.` (testy funkcí) se main nespouští.
if [ "${BASH_SOURCE[0]}" = "$0" ]; then
  main "$@"
fi
