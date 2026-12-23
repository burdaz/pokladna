#!/usr/bin/env bash
# Kontrola shody identifikátorů úloh BGTaskScheduler (docs/52 kap. 4.4, 4.9). Neznámý nebo neuvedený identifikátor
# shodí iOS aplikaci při registraci, proto musí být identifikátory v `DruhUlohy` (Kotlin) a v klíči
# `BGTaskSchedulerPermittedIdentifiers` v `iosApp/iosApp/Info.plist` stejná množina. Dále: `UIBackgroundModes`
# obsahuje `fetch` a `processing`.
# Exit: 0 = v pořádku, 1 = porušení, 2 = chyba (chybí soubor, prázdná množina).
#
# Použití:
#   tools/ci/kontrola-bgtask.sh             # kontrola zdrojů v repu
#   tools/ci/kontrola-bgtask.sh --samotest  # ověří pravidla na dočasných souborech
set -euo pipefail

KOD_VYCHOZI=shared/src/iosMain/kotlin/cz/ok3nko/pokladna/pozadi/UlohyPozadiIos.kt
PLIST_VYCHOZI=iosApp/iosApp/Info.plist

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
  plist() { # $1 = první id, $2 = druhé id, $3 = režimy (řetězce za <string>)
    printf '<dict>\n<key>BGTaskSchedulerPermittedIdentifiers</key>\n<array>\n<string>%s</string>\n<string>%s</string>\n</array>\n<key>UIBackgroundModes</key>\n<array>\n%s</array>\n</dict>\n' "$1" "$2" "$3"
  }
  dobre='<string>fetch</string>
<string>processing</string>
'
  chyby=0
  zkus() { # $1 = popis, $2 = očekávaný exit, ostatní = argumenty plist()
    local popis=$1 ocek=$2 rc=0
    shift 2
    plist "$@" > "$tmp/Info.plist"
    kontroluj "$tmp/kod.kt" "$tmp/Info.plist" 2>/dev/null || rc=$?
    if [ "$rc" != "$ocek" ]; then
      echo "samotest ✖ $popis: exit $rc, čekáno $ocek" >&2
      chyby=1
    fi
  }
  zkus "shoda" 0 cz.ok3nko.pokladna.doslani cz.ok3nko.pokladna.doslani-sit "$dobre"
  zkus "jiné pořadí" 0 cz.ok3nko.pokladna.doslani-sit cz.ok3nko.pokladna.doslani "$dobre"
  zkus "chybí id v plistu" 1 cz.ok3nko.pokladna.doslani cz.ok3nko.pokladna.jine "$dobre"
  zkus "chybí režim processing" 1 cz.ok3nko.pokladna.doslani cz.ok3nko.pokladna.doslani-sit '<string>fetch</string>
'
  zkus "nadbytečný režim" 1 cz.ok3nko.pokladna.doslani cz.ok3nko.pokladna.doslani-sit "$dobre<string>audio</string>
"
  rc=0
  kontroluj "$tmp/nic.kt" "$tmp/Info.plist" 2>/dev/null || rc=$?
  [ "$rc" = 2 ] || { echo "samotest ✖ chybějící soubor: exit $rc, čekáno 2" >&2; chyby=1; }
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
cizi=$(git grep -l 'idleTimerDisabled' -- 'shared/src/*Main' 'iosApp' ':(exclude)shared/src/iosMain/kotlin/cz/ok3nko/pokladna/pozadi/DrzakDispleje.kt' || true)
if [ -n "$cizi" ]; then
  echo "✖ idleTimerDisabled se smí měnit jen v pozadi/DrzakDispleje.kt, nalezeno v: $cizi" >&2
  rc=1
fi
if [ "$rc" = 0 ]; then echo "kontrola-bgtask: v pořádku"; fi
exit "$rc"
