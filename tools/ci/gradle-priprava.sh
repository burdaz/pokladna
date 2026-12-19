#!/usr/bin/env bash
# Příprava Gradlu v CI s opakováním JEN stažení pluginů a závislostí (docs/14, „Gradle cache“ a „Příprava Gradlu“).
# Spustí `./gradlew help`, které vyřeší pluginy a konfiguraci projektu; při selhání ho zopakuje (celkem nejvýš
# 3 pokusy, odstup 15 s a 45 s). Po posledním neúspěchu končí s výstupem a exit kódem POSLEDNÍHO pokusu
# (výpis každého pokusu zůstává v logu kroku, takže původní chyba je vidět).
#   - opakuje se jen tento krok; testy a lint se NIKDY neopakují (nestabilní test nesmí zmizet)
#   - žádné `continue-on-error` ani `|| true`: selhání shodí job, aby `job.status` zabránil uložení cache
#   - kontrola otisků (gradle/verification-metadata.xml) se neobchází: opakuje se celý pokus se stejným nastavením,
#     chybný otisk selže po všech pokusech stejně
#   - úspěch po opakování = anotace `::warning::` s pevným textem (nestabilní stahování je vidět, ne skryté)
# Časový limit zajišťuje `timeout-minutes` kroku v ci.yml (macOS nemá `timeout`).
#
# Použití:
#   tools/ci/gradle-priprava.sh             # ./gradlew help --stacktrace
#   tools/ci/gradle-priprava.sh --samotest  # ověří logiku opakování na zástupných příkazech (bez Gradlu a bez čekání)
set -euo pipefail
export LC_ALL=C

# opakuj <pauza_s>... -- <příkaz...> – pokusů je počet pauz + 1; vrací exit kód posledního pokusu
opakuj() {
  local pauzy=() rc=0 pokus=0 celkem pauza
  while [ "$1" != "--" ]; do pauzy+=("$1"); shift; done
  shift
  celkem=$(( ${#pauzy[@]} + 1 ))
  while :; do
    pokus=$((pokus + 1))
    rc=0
    "$@" || rc=$?
    if [ "$rc" -eq 0 ]; then
      if [ "$pokus" -gt 1 ]; then
        if [ "${GITHUB_ACTIONS:-}" = "true" ]; then
          echo "::warning title=Příprava Gradlu::Stažení pluginů a závislostí uspělo až po opakování (nestabilní síť nebo repozitáře)"
        fi
        echo "gradle-priprava: uspělo až v pokusu $pokus z $celkem" >&2
      fi
      return 0
    fi
    if [ "$pokus" -ge "$celkem" ]; then
      echo "gradle-priprava: selhalo i v pokusu $pokus z $celkem (exit $rc)" >&2
      return "$rc"
    fi
    pauza=${pauzy[$((pokus - 1))]}
    echo "gradle-priprava: pokus $pokus z $celkem selhal (exit $rc), další za ${pauza} s" >&2
    sleep "$pauza"
  done
}

samotest() {
  local selhalo=0
  d=$(mktemp -d)  # globální: trap EXIT běží až po návratu z funkce
  trap 'rm -rf "$d"' EXIT
  # zástupný příkaz: selže prvních $1 volání (počítadlo v souboru), pak uspěje; při selhání vrací exit 7 a pak 9
  cat > "$d/pokus.sh" <<'EOF'
#!/usr/bin/env bash
f=$1; n=$(( $(cat "$f" 2>/dev/null || echo 0) + 1 )); echo "$n" > "$f"
if [ "$n" -le "$2" ]; then
  [ "$n" -eq "$3" ] && exit 9
  exit 7
fi
exit 0
EOF
  chmod +x "$d/pokus.sh"

  pripad() {  # pripad <popis> <čekaný rc> <čekaný počet pokusů> <selhání prvních N> <číslo pokusu s exit 9 (0 = žádný)>
    local rc=0 n
    rm -f "$d/c"
    ( opakuj 0 0 -- "$d/pokus.sh" "$d/c" "$4" "$5" ) >/dev/null 2>&1 || rc=$?
    n=$(cat "$d/c")
    if [ "$rc" -ne "$2" ] || [ "$n" -ne "$3" ]; then
      echo "samotest SELHAL: $1 (rc $rc, čekáno $2; pokusů $n, čekáno $3)"
      selhalo=$((selhalo + 1))
    fi
  }
  pripad "uspěje hned" 0 1 0 0
  pripad "uspěje napodruhé" 0 2 1 0
  pripad "uspěje napotřetí" 0 3 2 0
  pripad "selže vždy: 3 pokusy, exit posledního (7)" 7 3 99 0
  pripad "selže vždy: exit posledního pokusu (9), ne prvního" 9 3 99 3

  # anotace jen v GitHub Actions a jen po opakování; pevný text
  local out
  rm -f "$d/c"
  out=$(GITHUB_ACTIONS=true opakuj 0 0 -- "$d/pokus.sh" "$d/c" 1 0 2>/dev/null)
  case $out in *'::warning title=Příprava Gradlu::'*) ;; *) echo "samotest SELHAL: chybí ::warning po opakování"; selhalo=$((selhalo + 1)) ;; esac
  rm -f "$d/c"
  out=$(GITHUB_ACTIONS=true opakuj 0 0 -- "$d/pokus.sh" "$d/c" 0 0 2>/dev/null)
  [ -z "$out" ] || { echo "samotest SELHAL: ::warning bez opakování"; selhalo=$((selhalo + 1)); }

  if [ "$selhalo" -ne 0 ]; then
    echo "gradle-priprava --samotest: selhalo $selhalo"
    exit 1
  fi
  echo "gradle-priprava --samotest: OK"
}

case "${1:-}" in
  --samotest) samotest ;;
  '') opakuj 15 45 -- ./gradlew help --stacktrace ;;
  *) echo "gradle-priprava: použití: tools/ci/gradle-priprava.sh [--samotest]" >&2; exit 2 ;;
esac
