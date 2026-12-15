#!/usr/bin/env bash
# Kontrola otisků schématu v CI (docs/32 kap. 5.4, O-5.4-2 a O-5.4-4). FAIL-CLOSED: jakákoli nejasnost nebo chyba
# gitu = exit 1 (diagnostika jen na stderr; cesty a názvy tagů přes `printf %q`, nic z nich se nevykonává).
#
#  1. VAZBA ZMĚN (jen událost `pull_request`): změna generovaného `OtiskSchematuData.kt` ⇔ ve stejném PR změna
#     `*.sq`, `*.sqm`, `core/src/commonMain/sqldelight/databases/*.db` nebo verze SQLDelight (řádek `sqldelight = `
#     v `gradle/libs.versions.toml`). Přidání souboru (vznik v tomto PR) se povoluje bez změny schématu.
#     Změna `OtiskSchematuVydane.kt` = jen UPOZORNĚNÍ (vydání: zdůvodnění v popisu PR a review bezpecaka).
#  2. TAGY (vždy): pro každý tag `v*` se zjistí verze schématu tagu (nejvyšší `N` z `databases/N.db` ve stromu tagu)
#     a musí být klíčem `<N>L to mapOf(` v `OtiskSchematuVydane.kt` (pracovní strom). Tag bez `N.db` = chyba.
#
# Použití:
#   tools/ci/kontrola-otisku.sh <udalost> <base_sha> <head_sha>   (mimo pull_request se base/head ignorují)
#   tools/ci/kontrola-otisku.sh --samotest                        (dočasné git repo)
set -euo pipefail
export LC_ALL=C

DATA='core/src/commonMain/kotlin/cz/ok3nko/pokladna/core/db/OtiskSchematuData.kt'
VYDANE='core/src/commonMain/kotlin/cz/ok3nko/pokladna/core/db/OtiskSchematuVydane.kt'
DATABASES='core/src/commonMain/sqldelight/databases'
TOML='gradle/libs.versions.toml'
SHA_RE='^[0-9a-f]{40}$'

chyba() { printf 'kontrola-otisku: %s\n' "$*" >&2; exit 1; }

# je_schema <cesta> – 0 = cesta mění schéma (.sq, .sqm, databases/N.db)
je_schema() {
  case $1 in
    *.sq | *.sqm) return 0 ;;
    "$DATABASES"/*.db) return 0 ;;
  esac
  return 1
}

vazba_zmen() {
  local base=$1 head=$2 seznam p data_zmena=0 schema_zmena=0 vydane_zmena=0 pocet=0
  [[ $base =~ $SHA_RE ]] && [[ $head =~ $SHA_RE ]] || chyba "base nebo head není SHA (40 hex)"
  seznam=$(mktemp) || chyba "mktemp selhal"
  # do souboru, ne rourou: exit kód gitu se musí zkontrolovat (NUL v proměnné bash neudrží)
  git diff --name-only -z --no-renames --no-relative --no-ext-diff "$base...$head" -- >"$seznam" 2>/dev/null ||
    { rm -f "$seznam"; chyba "git diff selhal (neznámý SHA nebo chybí merge-base)"; }
  while IFS= read -r -d '' p || [ -n "$p" ]; do
    pocet=$((pocet + 1))
    if [ "$p" = "$DATA" ]; then
      data_zmena=1
    elif [ "$p" = "$VYDANE" ]; then
      vydane_zmena=1
    elif [ "$p" = "$TOML" ]; then
      # jen řádek verze SQLDelight, ne jiné závislosti
      if git diff -U0 --no-ext-diff "$base...$head" -- "$TOML" 2>/dev/null | grep -Eq '^[+-]sqldelight[[:space:]]*='; then
        schema_zmena=1
      fi
    elif je_schema "$p"; then
      schema_zmena=1
    fi
  done <"$seznam"
  rm -f "$seznam"
  [ "$pocet" -gt 0 ] || chyba "prázdný seznam změn"
  if [ "$vydane_zmena" -eq 1 ]; then
    echo "kontrola-otisku: UPOZORNĚNÍ: změna OtiskSchematuVydane.kt (vydání) – povinné zdůvodnění v popisu PR a review bezpecaka" >&2
  fi
  if [ "$data_zmena" -eq 1 ] && git cat-file -e "$base:$DATA" 2>/dev/null; then
    [ "$schema_zmena" -eq 1 ] || chyba "OtiskSchematuData.kt se změnil bez změny schématu (.sq/.sqm/N.db/verze SQLDelight)"
  elif [ "$data_zmena" -eq 0 ]; then
    [ "$schema_zmena" -eq 0 ] || chyba "změna schématu (.sq/.sqm/N.db/verze SQLDelight) bez přegenerovaného OtiskSchematuData.kt"
  fi
  # soubor dat vznikl v tomto PR (není v base): povoleno bez změny schématu
}

kontrola_tagu() {
  local tagy t n max stromy radek
  tagy=$(git tag --list 'v*') || chyba "git tag selhal"
  [ -f "$VYDANE" ] || chyba "chybí $VYDANE"
  while IFS= read -r t; do
    [ -n "$t" ] || continue
    stromy=$(git ls-tree --name-only "refs/tags/$t" -- "$DATABASES/") || chyba "git ls-tree selhal pro tag $(printf %q "$t")"
    max=''
    while IFS= read -r radek; do
      [[ $radek =~ ^$DATABASES/([0-9]+)\.db$ ]] || continue
      n=${BASH_REMATCH[1]}
      n=$((10#$n))
      if [ -z "$max" ] || [ "$n" -gt "$max" ]; then max=$n; fi
    done <<<"$stromy"
    [ -n "$max" ] || chyba "tag $(printf %q "$t") nemá databases/N.db – verzi schématu nelze určit"
    grep -Eq "^[[:space:]]+${max}L[[:space:]]+to[[:space:]]+mapOf\(" "$VYDANE" ||
      chyba "verze schématu $max tagu $(printf %q "$t") není v OtiskSchematuVydane.kt"
  done <<<"$tagy"
}

if [ "${1:-}" != "--samotest" ]; then
  [ "$#" -eq 3 ] || chyba "použití: kontrola-otisku.sh <udalost> <base_sha> <head_sha> | --samotest"
  top=$(git rev-parse --show-toplevel 2>/dev/null) || chyba "není git repozitář"
  cd "$top" || chyba "cd do kořene selhal"
  if [ "$1" = "pull_request" ]; then
    vazba_zmen "$2" "$3"
  fi
  kontrola_tagu
  echo "kontrola-otisku: OK"
  exit 0
fi

# --- samotest: dočasné git repo; commity jen v indexu (hash-object, update-index, commit-tree) ---
[ "$#" -eq 1 ] || chyba "--samotest bez dalších argumentů"
unset GIT_DIR GIT_WORK_TREE GIT_INDEX_FILE GIT_COMMON_DIR GIT_OBJECT_DIRECTORY # nikdy nesahat na skutečné repo
export GIT_CONFIG_NOSYSTEM=1 GIT_CONFIG_GLOBAL=/dev/null
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
skript="$tmp/kontrola-otisku.sh"
cp "${BASH_SOURCE[0]}" "$skript"
chmod +x "$skript"
repo="$tmp/repo"
mkdir -p "$repo"
git -C "$repo" -c init.defaultBranch=main init -q
selhalo=0
pocet_pripadu=0

g() { git -C "$repo" -c user.name=t -c user.email=t@t -c commit.gpgsign=false "$@"; }
pridej() { # pridej <cesta> [obsah]
  local blob
  blob=$(printf '%s\n' "${2:-obsah $1}" | g hash-object -w --stdin)
  g update-index --add --cacheinfo "100644,$blob,$1"
}
uloz() { # uloz [rodič] – commit indexu, vypíše SHA
  local tree
  tree=$(g write-tree)
  if [ "$#" -gt 0 ]; then
    g commit-tree --no-gpg-sign -p "$1" -m zmena "$tree"
  else
    g commit-tree --no-gpg-sign -m zaklad "$tree"
  fi
}
vydane_pracovni() { # vydane_pracovni <obsah> – soubor v pracovním stromu (čte ho kontrola tagů)
  mkdir -p "$repo/$(dirname "$VYDANE")"
  printf '%s\n' "$1" >"$repo/$VYDANE"
}

# over <ok|chyba> <popis> <událost> [base head] [text očekávaný na stderr]
over() {
  local ocek=$1 popis=$2 rc err
  shift 2
  pocet_pripadu=$((pocet_pripadu + 1))
  set +e
  err=$(cd "$repo" && "$skript" "$@" 2>&1 >/dev/null)
  rc=$?
  set -e
  if { [ "$ocek" = ok ] && [ "$rc" -ne 0 ]; } || { [ "$ocek" = chyba ] && [ "$rc" -eq 0 ]; }; then
    printf 'samotest SELHAL: %s (čekáno %s, exit %s, stderr: %s)\n' "$popis" "$ocek" "$rc" "$err"
    selhalo=$((selhalo + 1))
  fi
  VYSTUP_ERR=$err
}
# pr <ok|chyba> <popis> <soubor…> – nad základem změní/přidá soubory a ověří PR diff
pr() {
  local ocek=$1 popis=$2 c s
  shift 2
  g read-tree "$zaklad"
  for s in "$@"; do pridej "$s" "změna $s $RANDOM"; done
  c=$(uloz "$zaklad")
  over "$ocek" "$popis" pull_request "$zaklad" "$c"
}

SQ='core/src/commonMain/sqldelight/cz/ok3nko/pokladna/core/db/Trzba.sq'
SQM='core/src/commonMain/sqldelight/migrations/1.sqm'
DB="$DATABASES/1.db"

# základ: soubor dat existuje, v tomto repu není žádný tag
g read-tree --empty
pridej "$DATA" 'val OTISKY = 1'
pridej "$VYDANE" 'val OTISKY_VYDANE = emptyMap()'
pridej "$SQ" 'tabulka'
pridej "$TOML" $'[versions]\nsqldelight = "2.4.1"\nkermit = "2.0.0"'
pridej "$DB" 'binární'
pridej README.md 'x'
zaklad=$(uloz)
vydane_pracovni 'internal val OTISKY_VYDANE: Map<Long, Map<String, Set<String>>> = emptyMap()'

pr ok "bez změny schématu i dat" README.md
pr ok "změna .sq spolu s daty" "$SQ" "$DATA"
pr ok "změna .sqm spolu s daty" "$SQM" "$DATA"
pr ok "změna N.db spolu s daty" "$DB" "$DATA"
pr chyba "data bez změny schématu" "$DATA"
pr chyba "změna .sq bez dat" "$SQ"
pr chyba "změna .sqm bez dat" "$SQM"
pr chyba "změna N.db bez dat" "$DB"
pr chyba "data + jen README" "$DATA" README.md

# toml: jen řádek verze SQLDelight je změna schématu
g read-tree "$zaklad"
blob=$(printf '%s\n' '[versions]' 'sqldelight = "2.5.0"' 'kermit = "2.0.0"' | g hash-object -w --stdin)
g update-index --cacheinfo "100644,$blob,$TOML"
c=$(uloz "$zaklad")
over chyba "verze SQLDelight bez dat" pull_request "$zaklad" "$c"
pridej "$DATA" 'val OTISKY = 2'
c=$(uloz "$zaklad")
over ok "verze SQLDelight spolu s daty" pull_request "$zaklad" "$c"
g read-tree "$zaklad"
blob=$(printf '%s\n' '[versions]' 'sqldelight = "2.4.1"' 'kermit = "2.1.0"' | g hash-object -w --stdin)
g update-index --cacheinfo "100644,$blob,$TOML"
c=$(uloz "$zaklad")
over ok "jiná verze v toml bez dat" pull_request "$zaklad" "$c"
pridej "$DATA" 'val OTISKY = 3'
c=$(uloz "$zaklad")
over chyba "data a jen jiná verze v toml" pull_request "$zaklad" "$c"

# soubor dat vznikl v PR (není v base)
g read-tree --empty
pridej README.md 'x'
holy=$(uloz)
g read-tree "$holy"
pridej "$DATA" 'val OTISKY = 1'
c=$(uloz "$holy")
over ok "soubor dat nově přidán bez změny schématu" pull_request "$holy" "$c"

# vydání = jen upozornění
g read-tree "$zaklad"
pridej "$VYDANE" 'val OTISKY_VYDANE = mapOf()'
c=$(uloz "$zaklad")
over ok "změna vydaných jen upozorní" pull_request "$zaklad" "$c"
case $VYSTUP_ERR in *UPOZORN*) ;; *) echo "samotest SELHAL: chybí upozornění na změnu vydaných"; selhalo=$((selhalo + 1)) ;; esac

# neplatné vstupy
over chyba "špatná base" pull_request "xyz" "$c"
over chyba "špatná head" pull_request "$zaklad" "$(printf 'a%.0s' {1..40})"
over chyba "base = head (prázdný seznam)" pull_request "$zaklad" "$zaklad"
over chyba "špatný počet argumentů" pull_request "$zaklad"

# jiná událost než pull_request: vazba se nekontroluje
over ok "push: jen tagy (žádné)" push "" ""

# tagy
g read-tree "$zaklad"
g tag v0.1.0 "$zaklad"
over chyba "tag s databases/1.db a bez vydaných" push "" ""
vydane_pracovni $'internal val OTISKY_VYDANE: Map<Long, Map<String, Set<String>>> = mapOf(\n    1L to mapOf(\n    ),\n)'
over ok "tag s verzí 1 mezi vydanými" push "" ""
pridej "$DATABASES/2.db" 'binární 2'
c2=$(uloz "$zaklad")
g tag v0.2.0 "$c2"
over chyba "tag s verzí 2 mezi vydanými jen 1" push "" ""
vydane_pracovni $'internal val OTISKY_VYDANE: Map<Long, Map<String, Set<String>>> = mapOf(\n    1L to mapOf(),\n    2L to mapOf(),\n)'
over ok "obě verze vydané" push "" ""
g read-tree --empty
pridej README.md 'bez databází'
c3=$(uloz)
g tag v0.0.1 "$c3"
over chyba "tag bez databases/N.db" push "" ""
g tag -d v0.0.1 >/dev/null
rm "$repo/$VYDANE"
over chyba "chybí OtiskSchematuVydane.kt" push "" ""

if [ "$selhalo" -gt 0 ]; then
  echo "kontrola-otisku --samotest: selhalo $selhalo z $pocet_pripadu"
  exit 1
fi
echo "kontrola-otisku: samotest OK ($pocet_pripadu případů)"
