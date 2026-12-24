#!/usr/bin/env bash
# Kontrola shody identifikátorů úloh BGTaskScheduler (docs/52 kap. 4.4, 4.9). Neznámý nebo neuvedený identifikátor
# shodí iOS aplikaci při registraci, proto musí být identifikátory v `DruhUlohy` (Kotlin) a v klíči
# `BGTaskSchedulerPermittedIdentifiers` v `iosApp/iosApp/Info.plist` stejná množina. Dále: `UIBackgroundModes`
# obsahuje `fetch` a `processing`. A: `idleTimerDisabled` (displej) **zapisuje** jen `pozadi/DrzakDispleje.kt`
# (docs/52 kap. 4.6a, N1) – hledá se zápis (`[iI]dleTimerDisabled =`, `setIdleTimerDisabled`) v `shared/src`
# a `iosApp`; zmínky v komentářích ani čtení nevadí.
# Exit: 0 = v pořádku, 1 = porušení, 2 = chyba (chybí soubor, prázdná množina).
#
# Použití:
#   tools/ci/kontrola-bgtask.sh             # kontrola zdrojů v repu
#   tools/ci/kontrola-bgtask.sh --samotest  # ověří pravidla na dočasných souborech
set -euo pipefail

KOD_VYCHOZI=shared/src/iosMain/kotlin/cz/ok3nko/pokladna/pozadi/UlohyPozadiIos.kt
PLIST_VYCHOZI=iosApp/iosApp/Info.plist
DISPLEJ_VYJIMKA=shared/src/iosMain/kotlin/cz/ok3nko/pokladna/pozadi/DrzakDispleje.kt
# zápis vlastnosti (Kotlin `idleTimerDisabled = …`, Swift `isIdleTimerDisabled = …`, ObjC setter), ne `==`
RE_DISPLEJ='[iI]dleTimerDisabled[[:space:]]*=([^=]|$)|setIdleTimerDisabled'

# zapisy_displeje <kořen>: soubory se zápisem `idleTimerDisabled` mimo výjimku (cesty od kořene, jedna na řádek)
zapisy_displeje() {
  local koren=$1 d nalez=""
  for d in shared/src iosApp; do
    if [ -d "$koren/$d" ]; then
      nalez="$nalez$(cd "$koren" && grep -rlE "$RE_DISPLEJ" "$d" || true)
"
    fi
  done
  printf '%s' "$nalez" | grep -v '^$' | grep -vxF "$DISPLEJ_VYJIMKA" || true
}

# Identifikátory z enumu: první řetězcový argument každé položky `NAZEV("cz.ok3nko…", …`.
ids_z_kodu() {
  grep -E '^[[:space:]]+[A-Z_]+\("cz\.[a-z0-9.-]+",' "$1" | sed -E 's/^[^"]*"([^"]+)".*/\1/' | LC_ALL=C sort
}

# Identifikátory z plistu: řetězce v poli za klíčem BGTaskSchedulerPermittedIdentifiers.
ids_z_plistu() {
  awk '/<key>BGTaskSchedulerPermittedIdentifiers<\/key>/ {v=1; next}
       v && /<\/array>/ {v=0}
       v && /<string>/ {gsub(/.*<string>|<\/string>.*/, ""); print}' "$1" | LC_ALL=C sort
}

rezimy_z_plistu() {
  awk '/<key>UIBackgroundModes<\/key>/ {v=1; next}
       v && /<\/array>/ {v=0}
       v && /<string>/ {gsub(/.*<string>|<\/string>.*/, ""); print}' "$1" | LC_ALL=C sort
}

# kontroluj <kod> <plist>: tiskne chyby na stderr, vrací 0/1/2
kontroluj() {
  local kod=$1 plist=$2 a b r
  [ -f "$kod" ] || { echo "kontrola-bgtask: chybí $kod" >&2; return 2; }
  [ -f "$plist" ] || { echo "kontrola-bgtask: chybí $plist" >&2; return 2; }
  a=$(ids_z_kodu "$kod")
  b=$(ids_z_plistu "$plist")
  if [ -z "$a" ]; then echo "kontrola-bgtask: v $kod nejsou žádné identifikátory úloh" >&2; return 2; fi
  if [ "$a" != "$b" ]; then
    echo "✖ identifikátory úloh v kódu a v Info.plist se liší (BGTaskSchedulerPermittedIdentifiers)" >&2
    echo "  kód:   $(echo "$a" | tr '\n' ' ')" >&2
    echo "  plist: $(echo "$b" | tr '\n' ' ')" >&2
    return 1
  fi
  r=$(rezimy_z_plistu "$plist" | tr '\n' ' ')
  if [ "$r" != "fetch processing " ]; then
    echo "✖ UIBackgroundModes v Info.plist: „${r}“, čeká se přesně „fetch processing“" >&2
    return 1
  fi
  return 0
}

if [ "${1:-}" = "--samotest" ]; then
  tmp=$(mktemp -d "${TMPDIR:-/tmp}/kontrola-bgtask.XXXXXX")
  trap 'rm -rf "$tmp"' EXIT
  cat > "$tmp/kod.kt" <<'EOF'
internal enum class DruhUlohy(val id: String) {
    OBNOVA("cz.ok3nko.pokladna.doslani", Spoustec.PLAN, 25.seconds),
    ZPRACOVANI("cz.ok3nko.pokladna.doslani-sit", Spoustec.SIT, 3.minutes),
}
EOF
  plist() { # $1 = režimy (řetězce za <string>), ostatní = identifikátory úloh
    local rezimy=$1 id
    shift
    printf '<dict>\n<key>BGTaskSchedulerPermittedIdentifiers</key>\n<array>\n'
    for id in "$@"; do printf '<string>%s</string>\n' "$id"; done
    printf '</array>\n<key>UIBackgroundModes</key>\n<array>\n%s</array>\n</dict>\n' "$rezimy"
  }
  dobre='<string>fetch</string>
<string>processing</string>
'
  chyby=0
  zkus() { # $1 = popis, $2 = očekávaný exit, $3 = soubor kódu, ostatní = argumenty plist()
    local popis=$1 ocek=$2 kod=$3 rc=0
    shift 3
    plist "$@" > "$tmp/Info.plist"
    kontroluj "$kod" "$tmp/Info.plist" 2>/dev/null || rc=$?
    if [ "$rc" != "$ocek" ]; then
      echo "samotest ✖ $popis: exit $rc, čekáno $ocek" >&2
      chyby=1
    fi
  }
  A=cz.ok3nko.pokladna.doslani
  B=cz.ok3nko.pokladna.doslani-sit
  zkus "shoda" 0 "$tmp/kod.kt" "$dobre" "$A" "$B"
  zkus "jiné pořadí" 0 "$tmp/kod.kt" "$dobre" "$B" "$A"
  zkus "chybí id v plistu" 1 "$tmp/kod.kt" "$dobre" "$A" cz.ok3nko.pokladna.jine
  zkus "třetí id v plistu" 1 "$tmp/kod.kt" "$dobre" "$A" "$B" cz.ok3nko.pokladna.jine
  zkus "duplicitní id v plistu" 1 "$tmp/kod.kt" "$dobre" "$A" "$B" "$A"
  cat > "$tmp/kod-dup.kt" <<'EOF'
internal enum class DruhUlohy(val id: String) {
    OBNOVA("cz.ok3nko.pokladna.doslani", Spoustec.PLAN, 25.seconds),
    ZPRACOVANI("cz.ok3nko.pokladna.doslani-sit", Spoustec.SIT, 3.minutes),
    JINA("cz.ok3nko.pokladna.doslani", Spoustec.PLAN, 25.seconds),
}
EOF
  zkus "duplicitní id v kódu" 1 "$tmp/kod-dup.kt" "$dobre" "$A" "$B"
  zkus "chybí režim processing" 1 "$tmp/kod.kt" '<string>fetch</string>
' "$A" "$B"
  zkus "nadbytečný režim" 1 "$tmp/kod.kt" "$dobre<string>audio</string>
" "$A" "$B"
  rc=0
  kontroluj "$tmp/nic.kt" "$tmp/Info.plist" 2>/dev/null || rc=$?
  [ "$rc" = 2 ] || { echo "samotest ✖ chybějící soubor: exit $rc, čekáno 2" >&2; chyby=1; }

  # displej: zápis jen ve výjimce; komentáře a čtení nevadí
  zkus_displej() { # $1 = popis, $2 = očekávaný počet nálezů, $3 = relativní cesta, $4 = obsah
    local popis=$1 ocek=$2 r n
    r="$tmp/repo-$RANDOM$RANDOM"
    mkdir -p "$r/$(dirname "$DISPLEJ_VYJIMKA")" "$r/$(dirname "$3")"
    printf '%s\n' 'UIApplication.sharedApplication.idleTimerDisabled = hodnota' > "$r/$DISPLEJ_VYJIMKA"
    printf '%s\n' "$4" > "$r/$3"
    n=$(zapisy_displeje "$r" | grep -c . || true)
    if [ "$n" != "$ocek" ]; then
      echo "samotest ✖ displej $popis: nálezů $n, čekáno $ocek" >&2
      chyby=1
    fi
  }
  zkus_displej "jen výjimka" 0 shared/src/commonMain/kotlin/A.kt 'val a = 1'
  zkus_displej "komentář v Kotlinu" 0 shared/src/commonMain/kotlin/Q.kt \
    ' * systémový jas se nemění); iOS: `idleTimerDisabled` + jas obrazovky.'
  zkus_displej "komentář s odkazem" 0 shared/src/iosMain/kotlin/Q.ios.kt \
    '        // `idleTimerDisabled` mění jen `IdleTimerIos` (docs/52 kap. 4.6a)'
  zkus_displej "čtení (porovnání)" 0 shared/src/iosMain/kotlin/C.kt 'if (app.idleTimerDisabled == true) x()'
  zkus_displej "zápis v Kotlinu jinde" 1 shared/src/iosMain/kotlin/Z.kt \
    'UIApplication.sharedApplication.idleTimerDisabled = true'
  zkus_displej "zápis bez mezer" 1 shared/src/iosMain/kotlin/Z.kt 'app.idleTimerDisabled=false'
  zkus_displej "zápis ve Swiftu" 1 iosApp/iosApp/App.swift 'UIApplication.shared.isIdleTimerDisabled = true'
  zkus_displej "setter" 1 iosApp/iosApp/A.m '[app setIdleTimerDisabled:YES];'
  zkus_displej "zápis v testu" 1 shared/src/iosTest/kotlin/T.kt 'app.idleTimerDisabled = true'
  if [ "$chyby" = 0 ]; then echo "kontrola-bgtask: samotest v pořádku"; fi
  exit "$chyby"
fi

if ! top=$(git rev-parse --show-toplevel 2>/dev/null) || [ -z "$top" ]; then
  echo "kontrola-bgtask: není git repozitář (git rev-parse selhal)" >&2
  exit 2
fi
cd "$top" || exit 2
rc=0
kontroluj "$KOD_VYCHOZI" "$PLIST_VYCHOZI" || rc=$?
# `idleTimerDisabled` (displej) smí měnit jediný soubor (docs/52 kap. 4.6a, N1)
cizi=$(zapisy_displeje "$top")
if [ -n "$cizi" ]; then
  echo "✖ idleTimerDisabled se smí měnit jen v pozadi/DrzakDispleje.kt, zápis nalezen v: $(echo "$cizi" | tr '\n' ' ')" >&2
  rc=1
fi
if ! grep -qE "$RE_DISPLEJ" "$DISPLEJ_VYJIMKA"; then
  echo "✖ v $DISPLEJ_VYJIMKA chybí zápis idleTimerDisabled (přesun? uprav DISPLEJ_VYJIMKA)" >&2
  rc=1
fi
if [ "$rc" = 0 ]; then echo "kontrola-bgtask: v pořádku"; fi
exit "$rc"
