#!/usr/bin/env bash
# Spustí Gradle s tichým výstupem pro Claude Code (CLAUDE.md, Příkazy; docs/11).
# Plný log jde do vlastního souboru build/gradle-logs/g-XXXXXX.log (souběžné běhy si ho nepřepisují),
# na výstup jen: exit kód, příčina chyby, stav úloh a souhrn testů z JUnit XML vzniklých tímto během.
#
# Použití: tools/claude/gradle.sh <úlohy a přepínače Gradlu>
#   tools/claude/gradle.sh :eet:jvmTest
#   tools/claude/gradle.sh :eet:jvmTest :eet:iosSimulatorArm64Test --rerun
#   tools/claude/gradle.sh :androidApp:assembleDebug
set -u
cd "$(dirname "$0")/../.." || exit 2

volno=$(df -Pk . | awk 'NR==2 {print int($4/1048576)}')
if [ "${volno:-99}" -lt 20 ]; then
  echo "VAROVÁNÍ: na disku zbývá jen $volno GB – uklidit worktrees: tools/claude/uklid-worktrees.sh (docs/15)"
fi

mkdir -p build/gradle-logs
log=$(mktemp build/gradle-logs/g-XXXXXX)
znacka=$(mktemp build/gradle-logs/start-XXXXXX)

# Kratší životnost build cache (docs/11); chybí-li soubor, build běží s výchozím nastavením
init="$PWD/tools/claude/uklid-cache.init.gradle.kts"
[ -f "$init" ] || init=""

./gradlew ${init:+--init-script "$init"} "$@" --console=plain >"$log" 2>&1
rc=$?
echo "exit=$rc  log=$log"

# Příčina chyby (s kontextem), chyby kompilace, selhané testy
grep -E -A4 '^\* What went wrong' "$log" | head -40
grep -E '^e: |FAILED$| FAILED|error:' "$log" | grep -v '^BUILD ' | head -40

# Stav testovacích úloh: UP-TO-DATE / FROM-CACHE znamená, že testy tímto během NEBĚŽELY
grep -E '^> Task .*[Tt]est( |$)' "$log" | grep -vE 'Classes|Resources|compile|link|NO-SOURCE' | head -20
grep -E 'přeskočen|BUILD (SUCCESSFUL|FAILED)' "$log" | tail -5

# Souhrn testů z XML vzniklých tímto během
xml=$(find . -path '*/build/test-results/*' -name 'TEST-*.xml' -newer "$znacka" 2>/dev/null)
rm -f "$znacka"
if [ -n "$xml" ]; then
  # shellcheck disable=SC2086
  cat $xml | grep -o '<testsuite [^>]*>' \
    | sed -E 's/.*tests="([0-9]+)".*skipped="([0-9]+)".*failures="([0-9]+)".*errors="([0-9]+)".*/\1 \2 \3 \4/' \
    | awk '{t+=$1; s+=$2; f+=$3; e+=$4} END {printf "testy: %d, přeskočeno: %d, selhalo: %d, chyby: %d\n", t, s, f, e}'
  # Testy, které se samy přeskočily výpisem (projdou, ale nic neověřily)
  # shellcheck disable=SC2086
  grep -l 'PŘESKOČENO' $xml 2>/dev/null | sed 's#^#přeskočeno výpisem: #'
  # Kde je výpis OVĚŘENO (např. S2/S3 podpis testovacími .p12)
  # shellcheck disable=SC2086
  grep -ho 'OVĚŘENO: [^]<]*' $xml 2>/dev/null | sort -u | head -5
elif printf '%s\n' "$@" | grep -qiE 'test|check'; then
  echo "testy: žádné nové výsledky (neběžely, UP-TO-DATE nebo FROM-CACHE) – pro nový běh přidej --rerun"
fi
exit $rc
