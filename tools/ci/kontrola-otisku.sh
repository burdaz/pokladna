#!/usr/bin/env bash
# Kontrola otisků schématu v CI (docs/32 kap. 5.4, O-5.4-2 a O-5.4-4). FAIL-CLOSED: jakákoli nejasnost nebo chyba
# gitu = exit 1 (diagnostika jen na stderr; cesty a názvy tagů přes `printf %q`, nic z nich se nevykonává).
#
#  1. VAZBA ZMĚN (jen událost `pull_request`): změna generovaného `OtiskSchematuData.kt` ⇔ ve stejném PR skutečná
#     změna schématu: `*.sqm` (jen pod `core/src/commonMain/sqldelight/`), `core/src/commonMain/sqldelight/databases/
#     *.db` nebo `*.sql` (dump) nebo verze SQLDelight (řádek `sqldelight = ` v `gradle/libs.versions.toml`). Samotná
#     změna `*.sq` schéma nemění (dotazy, labely): změnu DDL v `.sq` bez přegenerované `N.db` odmítne
#     `verifySqlDelightMigration`, s přegenerovanou `N.db` ji vazba zachytí. Přidání souboru (vznik v tomto PR)
#     se povoluje bez změny schématu. Změna `OtiskSchematuVydane.kt` nebo `OtiskSchematu.kt` (algoritmus otisku) =
#     jen UPOZORNĚNÍ (vydání / změna algoritmu: zdůvodnění v popisu PR a review bezpecaka).
#  2. TAGY (vždy): pro každý tag `v*` se zjistí verze schématu tagu (nejvyšší `N` z `databases/N.db` ve stromu tagu);
#     a) `N` musí být klíčem `<N>L to mapOf(` v `OtiskSchematuVydane.kt` (pracovní strom) a mapa nesmí být prázdná
#        (`NL to mapOf()` = chyba); tag bez `N.db` = chyba;
#     b) každá trojice (verze, klíč, otisk) z `OtiskSchematuData.kt` v tagu (`git show refs/tags/<t>:<cesta>`) musí
#        být i v pracovním stromu (vydané otisky nikdy nezmizí). Soubor je generovaný a deterministický – parsuje se
#        striktně (konečný automat), neznámý tvar v tagu i v pracovním stromu = chyba.
#
# Použití:
#   tools/ci/kontrola-otisku.sh <udalost> <base_sha> <head_sha>   (mimo pull_request se base/head ignorují)
#   tools/ci/kontrola-otisku.sh --samotest                        (dočasné git repo)
set -euo pipefail
export LC_ALL=C

DATA='core/src/commonMain/kotlin/cz/ok3nko/pokladna/core/db/OtiskSchematuData.kt'
VYDANE='core/src/commonMain/kotlin/cz/ok3nko/pokladna/core/db/OtiskSchematuVydane.kt'
ALGORITMUS='core/src/commonMain/kotlin/cz/ok3nko/pokladna/core/db/OtiskSchematu.kt'
SQLDELIGHT='core/src/commonMain/sqldelight'
DATABASES='core/src/commonMain/sqldelight/databases'
TOML='gradle/libs.versions.toml'
SHA_RE='^[0-9a-f]{40}$'

chyba() { printf 'kontrola-otisku: %s\n' "$*" >&2; exit 1; }

OCHRANA_DIR='core/src/jvmTest/kotlin/cz/ok3nko/pokladna/core/db'

# upozorni <popis> – stderr (jen pevné texty); v GitHub Actions navíc anotace s PEVNÝM textem (bez cest a vstupů z PR)
upozorni() {
  printf 'kontrola-otisku: UPOZORNĚNÍ: %s – povinné zdůvodnění v popisu PR a review bezpecaka\n' "$1" >&2
  if [ "${GITHUB_ACTIONS:-}" = "true" ]; then
    echo '::warning::Kontrola otisků schématu: změna chráněné části (vydané otisky, algoritmus, generátor nebo CI) – nutné zdůvodnění v popisu PR a review bezpecaka'
  fi
}

# je_schema <cesta> – 0 = cesta mění schéma (.sqm, databases/N.db, databases/N.sql); .sq samo ne (dotazy, labely)
je_schema() {
  case $1 in
    "$SQLDELIGHT"/*.sqm) return 0 ;;
    "$DATABASES"/*.db | "$DATABASES"/*.sql) return 0 ;;
  esac
  return 1
}

# parsuj_data – ze stdin vypíše řádky `verze<TAB>klíč<TAB>otisk` generovaného OtiskSchematuData.kt; jakýkoli
# jiný tvar (řádek, pořadí, prázdná množina, neúplný soubor) = exit 1 (diagnostika na stderr)
parsuj_data() {
  awk '
    function chyba(m) { printf "kontrola-otisku: OtiskSchematuData.kt, řádek %d: %s\n", NR, m > "/dev/stderr"; konec = 1; exit 1 }
    # st: 0 hlavička, 1 uvnitř OTISKY, 2 uvnitř verze, 3 uvnitř množiny otisků, 4 po uzavření
    BEGIN { st = 0; ver = ""; klic = ""; pocet = 0 }
    {
      radek = $0
      if (st == 0) {
        if (radek ~ /^\/\// || radek == "" || radek == "package cz.ok3nko.pokladna.core.db") next
        if (radek == "internal val OTISKY: Map<Long, Map<String, Set<String>>> = mapOf(") { st = 1; next }
        chyba("neznámá hlavička")
      } else if (st == 1) {
        if (radek ~ /^    [0-9]+L to mapOf\($/) { ver = radek; sub(/^    /, "", ver); sub(/L to mapOf\($/, "", ver); st = 2; next }
        if (radek == ")") { st = 4; next }
        chyba("očekávána verze nebo konec")
      } else if (st == 2) {
        if (radek ~ /^        "[A-Za-z0-9_:]+" to setOf\($/) {
          klic = radek; sub(/^        "/, "", klic); sub(/" to setOf\($/, "", klic); pocet = 0; st = 3; next
        }
        if (radek == "    ),") { st = 1; next }
        chyba("očekáván objekt nebo konec verze")
      } else if (st == 3) {
        if (radek ~ /^            "[0-9a-f]+",$/ && length(radek) == 79) {
          h = radek; sub(/^            "/, "", h); sub(/",$/, "", h); printf "%s\t%s\t%s\n", ver, klic, h; pocet++; next
        }
        if (radek == "        ),") { if (pocet == 0) chyba("prázdná množina otisků"); st = 2; next }
        chyba("očekáván otisk (64 hex) nebo konec objektu")
      } else {
        if (radek == "") next
        chyba("řádek za koncem mapy")
      }
    }
    END { if (konec != 1 && st != 4) { print "kontrola-otisku: OtiskSchematuData.kt: neúplný soubor" > "/dev/stderr"; exit 1 } }
  '
}

# vydane_stav <N> – vypíše OK (neprázdná mapa), EMPTY (prázdná: `NL to mapOf()` nebo uzavření hned na dalším řádku)
# nebo ABSENT (verze v souboru není) pro OtiskSchematuVydane.kt na stdin
vydane_stav() {
  awk -v n="$1" '
    BEGIN { stav = "ABSENT"; hledej = 0; decl = 0 }
    {
      # před deklarací jen hlavička a KDoc; po ní je jakýkoli blokový komentář chyba tvaru (fail-closed)
      if (decl == 0) {
        if ($0 ~ /^internal val OTISKY_VYDANE/) decl = 1
        next
      }
      if ($0 ~ /\/\*/) { print "BLOCK"; konec = 1; exit }
      if ($0 ~ /^[[:space:]]*\/\//) next
      sub(/[[:space:]]*\/\/.*$/, "")
      if (hledej == 1) {
        if ($0 ~ /^[[:space:]]*$/) next
        stav = ($0 ~ /^[[:space:]]*\),?[[:space:]]*$/) ? "EMPTY" : "OK"
        hledej = 0
        next
      }
      if (match($0, "^[[:space:]]+" n "L[[:space:]]+to[[:space:]]+mapOf\\(")) {
        zbytek = substr($0, RLENGTH + 1)
        if (zbytek ~ /^[[:space:]]*\)/) { stav = "EMPTY" }
        else if (zbytek ~ /^[[:space:]]*$/) { hledej = 1; stav = "OK" }
        else { stav = "OK" }
      }
    }
    END { if (konec != 1) print stav }
  '
}

vazba_zmen() {
  local base=$1 head=$2 seznam p data_zmena=0 schema_zmena=0 vydane_zmena=0 algoritmus_zmena=0 ochrana_zmena=0 pocet=0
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
    elif [ "$p" = "$ALGORITMUS" ]; then
      # algoritmus otisku smí změnit data i bez změny schématu (jen povoluje, nevyžaduje); vždy s upozorněním
      algoritmus_zmena=1
      ochrana_zmena=1
    elif case $p in "$OCHRANA_DIR"/OtiskReprodukce.kt | "$OCHRANA_DIR"/OtiskReprodukceTest.kt | \
      "$OCHRANA_DIR"/OtiskSchematuGenerator.kt | "$OCHRANA_DIR"/OtiskVydaneTest.kt | \
      tools/ci/kontrola-otisku.sh | .github/workflows/ci.yml) true ;; *) false ;; esac; then
      ochrana_zmena=1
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
    upozorni "změna OtiskSchematuVydane.kt (vydání)"
  fi
  if [ "$algoritmus_zmena" -eq 1 ]; then
    upozorni "změna OtiskSchematu.kt (algoritmus otisku)"
  fi
  if [ "$ochrana_zmena" -eq 1 ]; then
    upozorni "změna generátoru, reprodukce, testů otisků, kontroly otisků nebo CI"
  fi
  if [ "$data_zmena" -eq 1 ] && git cat-file -e "$base:$DATA" 2>/dev/null; then
    [ "$schema_zmena" -eq 1 ] || [ "$algoritmus_zmena" -eq 1 ] || chyba "OtiskSchematuData.kt se změnil bez změny schématu (.sqm/N.db/N.sql/verze SQLDelight)"
  elif [ "$data_zmena" -eq 0 ]; then
    [ "$schema_zmena" -eq 0 ] || chyba "změna schématu (.sqm/N.db/N.sql/verze SQLDelight) bez přegenerovaného OtiskSchematuData.kt"
  fi
  # soubor dat vznikl v tomto PR (není v base): povoleno bez změny schématu
}

kontrola_tagu() {
  local tagy t n max stromy radek stav head_trojice='' tag_data tag_trojice p a b
  # mělký klon by tagy skryl a kontrola by prošla naprázdno
  [ "$(git rev-parse --is-shallow-repository 2>/dev/null)" = "false" ] ||
    chyba "repozitář je mělký (nebo to nelze zjistit) – kontrola tagů potřebuje plnou historii"
  tagy=$(git tag --list 'v*') || chyba "git tag selhal"
  [ -f "$VYDANE" ] || chyba "chybí $VYDANE"
  if [ -z "$tagy" ] && grep -Eq '^[[:space:]]+[0-9]+L[[:space:]]+to[[:space:]]+mapOf\(' "$VYDANE"; then
    chyba "OtiskSchematuVydane.kt není prázdný, ale žádný tag v* nebyl nalezen (chybí tagy v checkoutu?)"
  fi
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
    stav=$(vydane_stav "$max" <"$VYDANE") || chyba "čtení $VYDANE selhalo"
    case $stav in
      OK) ;;
      EMPTY) chyba "verze schématu $max tagu $(printf %q "$t") má v OtiskSchematuVydane.kt prázdnou mapu" ;;
      BLOCK) chyba "OtiskSchematuVydane.kt obsahuje blokový komentář za deklarací – neznámý tvar" ;;
      *) chyba "verze schématu $max tagu $(printf %q "$t") není v OtiskSchematuVydane.kt" ;;
    esac
    # vydaná verze nesmí získat klíč: N.db (a N.sql) v tagu a v HEAD bajtově shodné (stejný blob)
    for p in "$DATABASES/$max.db" "$DATABASES/$max.sql"; do
      a=$(git rev-parse --verify -q "refs/tags/$t:$p" 2>/dev/null) || a=''
      if [ -z "$a" ]; then
        [[ $p == *.db ]] && chyba "tag $(printf %q "$t") nemá $(printf %q "$p")"
        continue
      fi
      b=$(git rev-parse --verify -q "HEAD:$p" 2>/dev/null) || b=''
      [ "$a" = "$b" ] || chyba "vydaný $(printf %q "$p") z tagu $(printf %q "$t") se v HEAD liší nebo chybí"
    done
    # b) otisky z tagu musí být i v pracovním stromu (vydané otisky nikdy nezmizí)
    if [ -z "$head_trojice" ]; then
      [ -f "$DATA" ] || chyba "chybí $DATA"
      head_trojice=$(parsuj_data <"$DATA") || chyba "OtiskSchematuData.kt v pracovním stromu má neznámý tvar"
    fi
    tag_data=$(git show "refs/tags/$t:$DATA" 2>/dev/null) ||
      chyba "tag $(printf %q "$t") nemá $DATA nebo ho nelze přečíst"
    tag_trojice=$(printf '%s\n' "$tag_data" | parsuj_data) ||
      chyba "OtiskSchematuData.kt v tagu $(printf %q "$t") má neznámý tvar"
    [ -n "$tag_trojice" ] || chyba "OtiskSchematuData.kt v tagu $(printf %q "$t") neobsahuje žádný otisk"
    while IFS= read -r radek; do
      [ -n "$radek" ] || continue
      grep -qxF -e "$radek" <<<"$head_trojice" ||
        chyba "otisk z tagu $(printf %q "$t") (verze/objekt ${radek%$'\t'*}) chybí v pracovním stromu"
    done <<<"$tag_trojice"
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
skutecna_data="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)/$DATA"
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
data_pracovni() { # data_pracovni <obsah> – OtiskSchematuData.kt v pracovním stromu
  mkdir -p "$repo/$(dirname "$DATA")"
  printf '%s\n' "$1" >"$repo/$DATA"
}
# data_text <verze> <klíč> <otisk>… – generovaný tvar OtiskSchematuData.kt s jednou verzí a jedním objektem
data_text() {
  local ver=$1 klic=$2 h
  shift 2
  printf '%s\n' '// GENEROVÁNO, NEUPRAVOVAT.' 'package cz.ok3nko.pokladna.core.db' '' \
    'internal val OTISKY: Map<Long, Map<String, Set<String>>> = mapOf(' "    ${ver}L to mapOf(" "        \"$klic\" to setOf("
  for h in "$@"; do printf '            "%s",\n' "$h"; done
  printf '%s\n' '        ),' '    ),' ')'
}
# vydane_text <verze>… – OtiskSchematuVydane.kt s neprázdnou mapou pro každou verzi
vydane_text() {
  local v
  printf '%s\n' 'internal val OTISKY_VYDANE: Map<Long, Map<String, Set<String>>> = mapOf('
  for v in "$@"; do
    printf '%s\n' "    ${v}L to mapOf(" '        "table:a:a" to setOf(' '            "x",' '        ),' '    ),'
  done
  printf '%s\n' ')'
}
H1=$(printf 'a%.0s' {1..64})
H2=$(printf 'b%.0s' {1..64})
DATA_A=$(data_text 1 table:a:a "$H1")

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
hlaska() { # hlaska <text> – poslední `over` musel vypsat <text> na stderr (jistota, že selhal z očekávaného důvodu)
  case $VYSTUP_ERR in
    *"$1"*) ;;
    *) printf 'samotest SELHAL: stderr neobsahuje „%s“: %s\n' "$1" "$VYSTUP_ERR"; selhalo=$((selhalo + 1)) ;;
  esac
}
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
DBSQL="$DATABASES/1.sql"

# základ: soubor dat existuje, v tomto repu není žádný tag
g read-tree --empty
pridej "$DATA" "$DATA_A"
pridej "$VYDANE" 'val OTISKY_VYDANE = emptyMap()'
pridej "$SQ" 'tabulka'
pridej "$TOML" $'[versions]\nsqldelight = "2.4.1"\nkermit = "2.0.0"'
pridej "$DB" 'binární'
pridej README.md 'x'
zaklad=$(uloz)
vydane_pracovni 'internal val OTISKY_VYDANE: Map<Long, Map<String, Set<String>>> = emptyMap()'

pr ok "bez změny schématu i dat" README.md
pr ok "změna .sq (DDL) + N.db spolu s daty" "$SQ" "$DB" "$DATA"
pr ok "změna .sqm spolu s daty" "$SQM" "$DATA"
pr ok "změna N.db spolu s daty" "$DB" "$DATA"
pr ok "změna N.sql spolu s daty" "$DBSQL" "$DATA"
pr ok "změna .sq bez dat (jen dotazy/labely)" "$SQ"
pr chyba "data bez změny schématu" "$DATA"
pr chyba "data + jen .sq bez N.db" "$SQ" "$DATA"
pr chyba "změna .sq + N.db bez dat" "$SQ" "$DB"
pr chyba "změna .sqm bez dat" "$SQM"
pr chyba "změna N.db bez dat" "$DB"
pr chyba "změna N.sql bez dat" "$DBSQL"
pr chyba "data + jen README" "$DATA" README.md
pr chyba "data + .sq mimo sqldelight" "$DATA" core/src/commonMain/kotlin/Foo.sq
pr ok "data + algoritmus otisku (upozornění)" "$DATA" "$ALGORITMUS"
hlaska "algoritmus otisku"
pr ok "algoritmus otisku bez dat (jen povoluje)" "$ALGORITMUS"
pr ok "změna generátoru (upozornění)" "$OCHRANA_DIR/OtiskSchematuGenerator.kt"
hlaska "UPOZORN"
pr ok "změna kontroly otisků a CI (upozornění)" tools/ci/kontrola-otisku.sh .github/workflows/ci.yml
hlaska "UPOZORN"
pr chyba "data + jen generátor (nepovoluje)" "$DATA" "$OCHRANA_DIR/OtiskReprodukce.kt"
# anotace jen v Actions a jen s pevným textem
g read-tree "$zaklad"
pridej "$OCHRANA_DIR/OtiskVydaneTest.kt" 'zmena'
c=$(uloz "$zaklad")
anot=$(cd "$repo" && GITHUB_ACTIONS=true "$skript" pull_request "$zaklad" "$c" 2>/dev/null) || true
case $anot in "::warning::Kontrola otisků"*) ;; *) echo "samotest SELHAL: chybí ::warning:: v Actions"; selhalo=$((selhalo + 1)) ;; esac
anot=$(cd "$repo" && GITHUB_ACTIONS= "$skript" pull_request "$zaklad" "$c" 2>/dev/null) || true
case $anot in *"::warning::"*) echo "samotest SELHAL: ::warning:: mimo Actions"; selhalo=$((selhalo + 1)) ;; esac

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
over ok "push: bez tagů a s prázdnými vydanými" push "" ""
vydane_pracovni "$(vydane_text 1)"
over chyba "vydané neprázdné, ale žádné tagy" push "" ""
hlaska "žádný tag"
vydane_pracovni 'internal val OTISKY_VYDANE: Map<Long, Map<String, Set<String>>> = emptyMap()'
# HEAD: základ + 2.db + 3.db (tag v0.1.0 má jen 1.db; databáze v HEAD musí být s tagy bajtově shodné)
g read-tree "$zaklad"
pridej "$DATABASES/2.db" 'binární 2'
pridej "$DATABASES/3.db" 'binární 3'
hlava=$(uloz "$zaklad")
g update-ref HEAD "$hlava"
g read-tree "$zaklad"
g tag v0.1.0 "$zaklad"
over chyba "tag s databases/1.db a bez vydaných" push "" ""
data_pracovni "$DATA_A"
vydane_pracovni $'internal val OTISKY_VYDANE: Map<Long, Map<String, Set<String>>> = mapOf(\n    1L to mapOf(\n    ),\n)'
over chyba "verze 1 s prázdnou mapou (uzavření na dalším řádku)" push "" ""
hlaska "prázdnou mapu"
vydane_pracovni $'internal val OTISKY_VYDANE: Map<Long, Map<String, Set<String>>> = mapOf(\n    1L to mapOf(),\n)'
over chyba "verze 1 s prázdnou mapou na jednom řádku" push "" ""
hlaska "prázdnou mapu"
vydane_pracovni $'internal val OTISKY_VYDANE: Map<Long, Map<String, Set<String>>> = mapOf(\n    11L to mapOf(\n        "a" to setOf("x"),\n    ),\n)'
over chyba "verze 11 není verze 1" push "" ""
hlaska "není v OtiskSchematuVydane.kt"
vydane_pracovni "$(vydane_text 1)"
over ok "tag s verzí 1 mezi vydanými" push "" ""
pridej "$DATABASES/2.db" 'binární 2'
c2=$(uloz "$zaklad")
g tag v0.2.0 "$c2"
over chyba "tag s verzí 2 mezi vydanými jen 1" push "" ""
vydane_pracovni "$(vydane_text 1 2)"
over ok "obě verze vydané" push "" ""
# komentáře ve vydaných
vydane_pracovni $'internal val OTISKY_VYDANE: Map<Long, Map<String, Set<String>>> = mapOf(\n    // 1L to mapOf(\n    // 2L to mapOf(\n)'
over chyba "komentář nesmí projít jako obsah" push "" ""
vydane_pracovni $'internal val OTISKY_VYDANE: Map<Long, Map<String, Set<String>>> = mapOf(\n    1L to mapOf( // x\n    ),\n    2L to mapOf(\n        "a" to setOf("x"),\n    ),\n)'
over chyba "verze 1 s prázdnou mapou a komentářem na řádku" push "" ""
hlaska "prázdnou mapu"
vydane_pracovni $'/** 1L to mapOf(\n */\ninternal val OTISKY_VYDANE: Map<Long, Map<String, Set<String>>> = mapOf(\n    /* x */\n    1L to mapOf(\n        "a" to setOf("x"),\n    ),\n)'
over chyba "blokový komentář za deklarací" push "" ""
hlaska "blokový komentář"
vydane_pracovni "$(printf '/**\n * KDoc 1L to mapOf(\n */\n'; vydane_text 1 2)"
over ok "KDoc před deklarací je v pořádku" push "" ""
vydane_pracovni "$(vydane_text 1 2)"
# vydaná verze nesmí získat klíč: N.db v HEAD se liší od tagu
g read-tree "$zaklad"
pridej "$DATABASES/1.db" 'jiný obsah'
pridej "$DATABASES/2.db" 'binární 2'
pridej "$DATABASES/3.db" 'binární 3'
g update-ref HEAD "$(uloz "$zaklad")"
over chyba "1.db v HEAD se liší od tagu" push "" ""
hlaska "liší"
g update-ref HEAD "$hlava"
over ok "HEAD shodný s tagy" push "" ""

# otisky z tagů musí zůstat v pracovním stromu
data_pracovni "$(data_text 1 table:a:a "$H1" "$H2")"
over ok "pracovní strom má otisk navíc" push "" ""
data_pracovni "$(data_text 1 table:a:a "$H2")"
over chyba "pracovní strom ztratil otisk z tagu" push "" ""
hlaska "chybí v pracovním stromu"
data_pracovni "$(data_text 1 table:b:b "$H1")"
over chyba "pracovní strom ztratil objekt z tagu" push "" ""
hlaska "chybí v pracovním stromu"
data_pracovni "$(data_text 2 table:a:a "$H1")"
over chyba "pracovní strom ztratil verzi z tagu" push "" ""
hlaska "chybí v pracovním stromu"
data_pracovni 'val OTISKY = 1'
over chyba "pracovní strom má neznámý tvar dat" push "" ""
hlaska "neznámá hlavička"
data_pracovni "$(data_text 1 table:a:a "$H1" | sed 's/^    1L to mapOf($/    1L to mapOf (/')"
over chyba "neznámý tvar: mezera před závorkou" push "" ""
hlaska "očekávána verze nebo konec"
data_pracovni "$(data_text 1 table:a:a "$H1" "${H2:1}")"
over chyba "neznámý tvar: otisk kratší než 64" push "" ""
hlaska "očekáván otisk (64 hex)"
data_pracovni "$(data_text 1 table:a:a)"
over chyba "neznámý tvar: prázdná množina otisků" push "" ""
hlaska "prázdná množina otisků"
data_pracovni "$(data_text 1 table:a:a "$H1" | sed '$d')"
over chyba "neznámý tvar: neúplný soubor" push "" ""
hlaska "neúplný soubor"
data_pracovni "$DATA_A"
over ok "pracovní strom shodný s tagy" push "" ""
rm "$repo/$DATA"
over chyba "pracovní strom bez OtiskSchematuData.kt" push "" ""
hlaska "chybí core/"
data_pracovni "$DATA_A"
# tag s nečitelným / chybějícím souborem dat
g read-tree "$zaklad"
pridej "$DATABASES/3.db" 'binární 3'
pridej "$DATA" 'val OTISKY = 1'
c4=$(uloz "$zaklad")
g tag v0.3.0 "$c4"
vydane_pracovni "$(vydane_text 1 2 3)"
over chyba "tag s neznámým tvarem dat" push "" ""
hlaska "v tagu"
g tag -d v0.3.0 >/dev/null
g read-tree "$zaklad"
pridej "$DATABASES/3.db" 'binární 3'
g update-index --force-remove "$DATA"
c5=$(uloz "$zaklad")
g tag v0.3.0 "$c5"
over chyba "tag bez OtiskSchematuData.kt" push "" ""
hlaska "nemá core/"
g tag -d v0.3.0 >/dev/null
vydane_pracovni "$(vydane_text 1 2)"
over ok "po odstranění vadných tagů" push "" ""
# skutečný vygenerovaný soubor repozitáře musí parser přijmout (tag i pracovní strom)
if [ -f "$skutecna_data" ]; then
  g read-tree "$zaklad"
  pridej "$DATA" "$(cat "$skutecna_data")"
  c6=$(uloz "$zaklad")
  g tag -d v0.2.0 >/dev/null
  g tag v0.1.0 -f "$c6" >/dev/null
  data_pracovni "$(cat "$skutecna_data")"
  vydane_pracovni "$(vydane_text 1)"
  over ok "skutečný OtiskSchematuData.kt (tag i pracovní strom)" push "" ""
  g tag v0.1.0 -f "$zaklad" >/dev/null
  data_pracovni "$DATA_A"
fi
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
