#!/usr/bin/env bash
# Pojistka kontrol založených na cestě (kontrola-klice, kontrola-site, kontrola-prostredi, kontrola-manifestu M10)
# proti přesunu nebo skrytí zdrojů (bezpecak A). Blokující krok CI. Známé meze (textový vzor Z2): docs/11, Kontrola zdrojů.
#   Z1  žádný sledovaný symlink (mode 120000) ani gitlink/submodul (160000) kdekoli v repu: `git grep` obsah
#       symlinku neprochází, ale Gradle/kotlinc ho zkompiluje, takže by ho kontroly K*, S*, P* neviděly
#   Z2  volání měnící zdrojové sady (`srcDir`, `srcDirs`, `setSrcDirs`, `srcFile`, `projectDir` modulu,
#       `setProjectDir`, `sourceSets.create/register/…`, `maybeCreate`; `assets.srcDirs`, `res.srcDir`,
#       `java.srcDir`, `kotlin.srcDirs` pokrývá `srcDir`) v build skriptech jen jako ALLOWLIST (soubor + celý řádek bez okrajových mezer,
#       každý záznam nejvýš tolikrát, kolikrát je uveden). Výjimky testových sad se řídí NÁZVEM adresáře, takže
#       `commonMain { kotlin.srcDir("src/xTest/kotlin") }` by produkční kód před kontrolami schovalo.
#   Z3  žádná sledovaná binárka (přípony `.jar`, `.aar`, `.class`, `.dex`, `.so`, `.klib`, `.zip`, `.apk`, `.aab`
#       bez ohledu na velikost písmen) – zkompilovaný kód by unikl kontrolám zdrojů; jediná výjimka je přesná cesta
#       `gradle/wrapper/gradle-wrapper.jar` (jiná cesta ke stejnému názvu je porušení)
# Rozsah Z3: všechny sledované soubory (`git ls-files`). Rozsah Z2: všechny sledované `*.kts`, `*.gradle`, `buildSrc/**`, `build-logic/**` (i vnořené; settings.gradle.kts
# tedy také – změna `projectDir` modulu je obdobné obejití). Komentáře se nevynechávají (stačí přeformulovat).
# Řádkový vzor: víceřádkový zápis (`kotlin.srcDir(` na jednom řádku) se chytí na řádku s klíčovým slovem a v allowlistu
# nebude. Změna allowlistu = vědomé rozhodnutí autora (nová položka níže + review).
# Exit: 0 = v pořádku, 1 = porušení, 2 = chyba (git, prázdný rozsah build skriptů).
#
# Použití:
#   tools/ci/kontrola-zdroju.sh             # kontrola sledovaných souborů
#   tools/ci/kontrola-zdroju.sh --samotest  # ověří pravidla na dočasném git repu
set -euo pipefail
if ! top=$(git rev-parse --show-toplevel 2>/dev/null) || [ -z "$top" ]; then
  echo "kontrola-zdroju: není git repozitář (git rev-parse selhal)" >&2
  exit 2
fi
cd "$top" || exit 2

# Allowlist Z2: "soubor|řádek" (řádek bez úvodních a koncových mezer); schváleno autorem = stav ke dni zavedení
ALLOWLIST=(
  'core/build.gradle.kts|jvmMain { kotlin.srcDir("src/jvmCommon/kotlin") }'
  'core/build.gradle.kts|androidMain { kotlin.srcDir("src/jvmCommon/kotlin") }'
  'eet/build.gradle.kts|jvmMain { kotlin.srcDir("src/jvmCommon/kotlin") }'
  'eet/build.gradle.kts|androidMain { kotlin.srcDir("src/jvmCommon/kotlin") }'
  'eet/build.gradle.kts|jvmTest { kotlin.srcDir("src/jvmCommonTest/kotlin") }'
  'eet/build.gradle.kts|getByName("androidDeviceTest").kotlin.srcDir("src/jvmCommonTest/kotlin")'
)

# git grep -i -E; `projectDir` jen jako samostatné slovo (layout.projectDirectory se nehlídá)
Z2_VZOR='srcdir|srcfile|setprojectdir|(^|[^A-Za-z0-9_])projectdir([^A-Za-z0-9_]|$)|maybecreate|sourcesets[^A-Za-z]*(\.|\?\.)[[:space:]]*(create|register|add|named|replace)'
Z3_VYJIMKA='gradle/wrapper/gradle-wrapper.jar'
SKRIPTY=( ':(glob)**/*.kts' ':(glob)**/*.gradle' ':(glob)**/buildSrc/**' ':(glob)**/build-logic/**' )

poruseni=0

hlavni() {
# --- Z1: symlinky a gitlinky ---
set +e
rezim=$(git ls-files -s)
rc=$?
set -e
[ "$rc" -eq 0 ] || { echo "kontrola-zdroju: git ls-files selhal ($rc)" >&2; exit 2; }
set +e
symlinky=$(printf '%s\n' "$rezim" | grep -E '^(120000|160000) ')
rc=$?
set -e
case $rc in
  0) printf '%s\n' "$symlinky" >&2
     echo "kontrola-zdroju: PORUŠENÍ Z1 – sledovaný symlink nebo submodul (git grep jeho obsah neprochází, kompilátor ano)" >&2
     poruseni=$((poruseni + 1)) ;;
  1) ;;
  *) echo "kontrola-zdroju: grep selhal (Z1, $rc)" >&2; exit 2 ;;
esac

# --- Z2: změny zdrojových sad ---
pocet=$(git ls-files -- "${SKRIPTY[@]}" | wc -l | tr -d ' ') || { echo "kontrola-zdroju: git ls-files selhal (Z2)" >&2; exit 2; }
[ "$pocet" -gt 0 ] || { echo "kontrola-zdroju: Z2 – žádné build skripty v rozsahu" >&2; exit 2; }
set +e
nalezy=$(git grep -a -n -i -E -e "$Z2_VZOR" -- "${SKRIPTY[@]}")
rc=$?
set -e
[ "$rc" -le 1 ] || { echo "kontrola-zdroju: git grep selhal (Z2, $rc)" >&2; exit 2; }
pouzito=()
for ((i = 0; i < ${#ALLOWLIST[@]}; i++)); do pouzito[i]=0; done
if [ -n "$nalezy" ]; then
  while IFS= read -r radek; do
    soubor=${radek%%:*}
    obsah=${radek#*:}
    obsah=${obsah#*:}
    obsah=${obsah#"${obsah%%[![:space:]]*}"}
    obsah=${obsah%"${obsah##*[![:space:]]}"}
    povoleno=0
    for ((i = 0; i < ${#ALLOWLIST[@]}; i++)); do
      if [ "${pouzito[i]}" -eq 0 ] && [ "${ALLOWLIST[i]}" = "$soubor|$obsah" ]; then
        pouzito[i]=1
        povoleno=1
        break
      fi
    done
    if [ "$povoleno" -eq 0 ]; then
      echo "$radek" >&2
      echo "kontrola-zdroju: PORUŠENÍ Z2 – změna zdrojových sad mimo allowlist (skryla by kód před kontrolami podle cesty)" >&2
      poruseni=$((poruseni + 1))
    fi
  done <<< "$nalezy"
fi

# --- Z3: sledované binárky ---
binarky=$(git ls-files -z | grep -z -i -E '\.(jar|aar|class|dex|so|klib|zip|apk|aab)$' | grep -z -v -x -F "$Z3_VYJIMKA" | tr '\0' '\n') || true
if [ -n "$binarky" ]; then
  printf '%s\n' "$binarky" >&2
  echo "kontrola-zdroju: PORUŠENÍ Z3 – sledovaná binárka (jar/aar/class/dex/so/klib/zip/apk/aab) mimo gradle-wrapper.jar; jde mimo kontroly zdrojů" >&2
  poruseni=$((poruseni + 1))
fi

  if [ "$poruseni" -gt 0 ]; then exit 1; fi
  echo "kontrola-zdroju: OK"
  exit 0
}

if [ "${1:-}" != "--samotest" ]; then
  hlavni
fi

# --- samotest: dočasné git repo, každý případ zvlášť ---
unset GIT_DIR GIT_WORK_TREE GIT_INDEX_FILE GIT_COMMON_DIR GIT_OBJECT_DIRECTORY  # nikdy nesahat na index skutečného repa
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
repo="$tmp/repo"
mkdir -p "$repo/tools/ci"
cp tools/ci/kontrola-zdroju.sh "$repo/tools/ci/"
git -C "$repo" init -q
selhalo=0

zapis() {
  mkdir -p "$(dirname "$repo/$1")"
  printf '%s\n' "$2" > "$repo/$1"
}

zaklad() {
  zapis core/build.gradle.kts 'kotlin {
    sourceSets {
        jvmMain { kotlin.srcDir("src/jvmCommon/kotlin") }
        androidMain { kotlin.srcDir("src/jvmCommon/kotlin") }
    }
}'
  zapis eet/build.gradle.kts 'kotlin {
    sourceSets {
        jvmMain { kotlin.srcDir("src/jvmCommon/kotlin") }
        androidMain { kotlin.srcDir("src/jvmCommon/kotlin") }
        jvmTest { kotlin.srcDir("src/jvmCommonTest/kotlin") }
        getByName("androidDeviceTest").kotlin.srcDir("src/jvmCommonTest/kotlin")
        getByName("androidDeviceTest") {
            dependencies { implementation(x) }
        }
    }
    val d = layout.projectDirectory.dir("x")
}'
  zapis shared/build.gradle.kts 'kotlin { sourceSets { commonMain.dependencies { implementation(x) } } }'
  zapis androidApp/build.gradle.kts 'android { defaultConfig { applicationId = "x" } }'
  zapis settings.gradle.kts 'include(":shared", ":core", ":eet", ":androidApp")'
  zapis build.gradle.kts 'plugins { }'
  git -C "$repo" add -A
}

bez_add=0  # 1 = spust() nevolá `git add -A` (ten by ručně vložený gitlink smazal)

spust() {
  local ocek=$1 popis=$2 rc
  [ "$bez_add" -eq 1 ] || git -C "$repo" add -A
  set +e
  (cd "$repo" && env -u GIT_DIR -u GIT_WORK_TREE -u GIT_INDEX_FILE tools/ci/kontrola-zdroju.sh) >/dev/null 2>&1
  rc=$?
  set -e
  if [ "$rc" -ne "$ocek" ]; then
    echo "samotest SELHAL: $popis (čekáno $ocek, bylo $rc)"
    selhalo=$((selhalo + 1))
  fi
}

vrat() {
  git -C "$repo" rm -rq --cached . && rm -rf "$repo/core" "$repo/eet" "$repo/shared" "$repo/androidApp" "$repo/buildSrc" \
    "$repo/build-logic" "$repo/settings.gradle.kts" "$repo/build.gradle.kts" "$repo/x" "$repo"/odkaz* \
    "$repo/libs" "$repo/a" "$repo/gradle" "$repo/X.AAR"
  zaklad
}

# pripad <očekávaný exit> <popis> <soubor> <obsah> – připíše řádek k souboru, ověří, vrátí základ
pripad() {
  local ocek=$1 popis=$2 soubor=$3 obsah=$4
  mkdir -p "$(dirname "$repo/$soubor")"
  printf '%s\n' "$obsah" >> "$repo/$soubor"
  spust "$ocek" "$popis"
  vrat
}

zaklad
spust 0 "základ (allowlist)"
# Z1
mkdir -p "$repo/shared/src/commonMain/kotlin" "$repo/x"
printf 'x\n' > "$repo/x/B.kt"
ln -s ../../../../x/B.kt "$repo/shared/src/commonMain/kotlin/B.kt"
spust 1 "Z1 symlink na soubor"
vrat
mkdir -p "$repo/x/src"
ln -s ../x/src "$repo/shared/zdroje"
spust 1 "Z1 symlink na adresář"
vrat
ln -s nikam "$repo/odkaz"
spust 1 "Z1 visící symlink v kořeni"
vrat
ln -s nikam "$repo/odkaz s mezerou á.kt"
spust 1 "Z1 symlink s mezerou a diakritikou v názvu"
vrat
git -C "$repo" add -A
git -C "$repo" update-index --add --cacheinfo 160000,0123456789abcdef0123456789abcdef01234567,x
bez_add=1
spust 1 "Z1 gitlink 160000"
bez_add=0
vrat
# Z3 binárky
pripad 1 "Z3 libs/x.jar"                         libs/x.jar 'x'
pripad 1 "Z3 X.AAR velikost písmen"              X.AAR 'x'
pripad 1 "Z3 a/b/c.so"                           a/b/c.so 'x'
pripad 1 "Z3 .klib"                              a/b.klib 'x'
pripad 1 "Z3 .dex"                               a/classes.dex 'x'
pripad 1 "Z3 .apk"                               a/app.APK 'x'
pripad 1 "Z3 gradle-wrapper.jar na jiné cestě"   x/gradle/wrapper/gradle-wrapper.jar 'x'
pripad 0 "Z3 přesná cesta gradle-wrapper.jar"    gradle/wrapper/gradle-wrapper.jar 'x'
pripad 0 "Z3 běžný soubor s příponou na konci názvu" a/jar.txt 'x'
# Z2 mimo allowlist
pripad 1 "Z2 srcDir v shared"                    shared/build.gradle.kts 'kotlin { sourceSets { commonMain { kotlin.srcDir("src/xTest/kotlin") } } }'
pripad 1 "Z2 srcDir v core jiná cesta"           core/build.gradle.kts 'jvmMain { kotlin.srcDir("src/jvmCommonTest/kotlin") }'
pripad 1 "Z2 srcDir v eet jiný zdroj"            eet/build.gradle.kts 'commonMain { kotlin.srcDir("src/jvmCommonTest/kotlin") }'
pripad 1 "Z2 srcDir v androidApp"                androidApp/build.gradle.kts 'android { sourceSets["main"].java.srcDir("src/xTest/kotlin") }'
pripad 1 "Z2 povolený řádek podruhé"             core/build.gradle.kts 'jvmMain { kotlin.srcDir("src/jvmCommon/kotlin") }'
pripad 1 "Z2 povolený řádek ve cizím souboru"    shared/build.gradle.kts 'jvmMain { kotlin.srcDir("src/jvmCommon/kotlin") }'
pripad 1 "Z2 jiné mezery"                        core/build.gradle.kts 'x { kotlin.srcDir ("src/a") }'
pripad 1 "Z2 povolený řádek s komentářem"        core/build.gradle.kts 'jvmMain { kotlin.srcDir("src/jvmCommon/kotlin") } // x'
pripad 1 "Z2 srcDirs("                           shared/build.gradle.kts 'x { kotlin.srcDirs("src/xTest/kotlin") }'
pripad 1 "Z2 setSrcDirs"                         shared/build.gradle.kts 'x { kotlin.setSrcDirs(listOf("src/xTest/kotlin")) }'
pripad 1 "Z2 srcDirs +="                         shared/build.gradle.kts 'x { kotlin.srcDirs += file("src/xTest/kotlin") }'
pripad 1 "Z2 srcDirs ="                          shared/build.gradle.kts 'x { kotlin.srcDirs = setOf(file("src/xTest/kotlin")) }'
pripad 1 "Z2 SRCDIR velikost písmen"             shared/build.gradle.kts 'x { kotlin.SrcDir("a") }'
pripad 1 "Z2 srcFile (manifest)"                 androidApp/build.gradle.kts 'android { sourceSets["main"].manifest.srcFile("src/x/AndroidManifest.xml") }'
pripad 1 "Z2 víceřádkový zápis"                  shared/build.gradle.kts 'x { kotlin
    .srcDir(
        "src/xTest/kotlin"
    ) }'
pripad 1 "Z2 srcDir bez závorky na řádku"        shared/build.gradle.kts 'val f = kotlin::srcDir'
pripad 1 "Z2 projectDir v settings"              settings.gradle.kts 'project(":shared").projectDir = file("x")'
pripad 1 "Z2 setProjectDir"                      settings.gradle.kts 'project(":shared").setProjectDir(file("x"))'
pripad 1 "Z2 projectDir bez mezer"               settings.gradle.kts 'project(":shared").projectDir=file("x")'
pripad 1 "Z2 sourceSets.create"                  shared/build.gradle.kts 'kotlin.sourceSets.create("x")'
pripad 1 "Z2 sourceSets.register"                shared/build.gradle.kts 'kotlin.sourceSets.register("x")'
pripad 1 "Z2 sourceSets.add"                     shared/build.gradle.kts 'android.sourceSets.add(x)'
pripad 1 "Z2 sourceSets.named"                   shared/build.gradle.kts 'kotlin.sourceSets.named("x")'
pripad 1 "Z2 sourceSets.replace"                 shared/build.gradle.kts 'kotlin.sourceSets.replace("x", y)'
pripad 1 "Z2 povolený řádek v jiném bloku"       eet/build.gradle.kts 'getByName("androidMain") {
    kotlin.srcDir("src/jvmCommonTest/kotlin")
}'
pripad 1 "Z2 maybeCreate"                       shared/build.gradle.kts 'kotlin.sourceSets.maybeCreate("x")'
pripad 1 "Z2 assets sada"                        androidApp/build.gradle.kts 'android { sourceSets { getByName("main") { assets.srcDirs("x") } } }'
pripad 0 "Z2 packaging resources povoleno"       androidApp/build.gradle.kts 'packaging { resources { excludes += "x" } }'
pripad 1 "Z2 srcDir v *.gradle"                  shared/x.gradle 'sourceSets { main { java.srcDir "x" } }'
pripad 1 "Z2 srcDir v buildSrc"                  buildSrc/src/main/kotlin/P.kt 'x.kotlin.srcDir("src/xTest")'
pripad 1 "Z2 srcDir v build-logic"               build-logic/convention/build.gradle.kts 'x { kotlin.srcDir("src/xTest") }'
pripad 1 "Z2 srcDir ve vnořeném modulu"          x/y/build.gradle.kts 'kotlin.srcDir("a")'
pripad 1 "Z2 srcDir v kořenovém build"           build.gradle.kts 'subprojects { kotlin.srcDir("a") }'
pripad 0 "Z2 projectDirectory povolena"          shared/build.gradle.kts 'val d = layout.projectDirectory.dir("x")'
pripad 0 "Z2 běžný skript povolen"               shared/build.gradle.kts 'dependencies { implementation(libs.x) }'
pripad 0 "Z2 srcDir v nesledovaném souboru kt"   shared/src/commonMain/kotlin/A.kt 'val srcDir = "x"'
# chyba: žádný build skript = prázdný rozsah
git -C "$repo" rm -rq --cached core eet shared androidApp settings.gradle.kts build.gradle.kts
rm -rf "$repo/core" "$repo/eet" "$repo/shared" "$repo/androidApp" "$repo/settings.gradle.kts" "$repo/build.gradle.kts"
spust 2 "žádné build skripty (prázdný rozsah)"
vrat

if [ "$selhalo" -gt 0 ]; then
  echo "kontrola-zdroju --samotest: selhalo $selhalo"
  exit 1
fi
echo "kontrola-zdroju --samotest: OK"
