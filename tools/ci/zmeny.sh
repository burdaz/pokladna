#!/usr/bin/env bash
# Rozhodne, zda PR mění jen dokumentaci (docs/14 kap. 5, „Job zmeny“). Podle výsledku CI přeskočí
# těžké joby (jvm-android, ios, lint); souhrnný job `ci-ok` přeskočení přijme jen při `true`.
# FAIL-CLOSED: `true` jen když vše sedí; jakákoli nejasnost nebo chyba = `false` (= plné CI).
#   - událost musí být přesně `pull_request` (push do main, cokoli jiného i prázdná = false)
#   - base i head: 40 hex znaků (malá písmena)
#   - `git diff --name-only -z --no-renames <base>...<head>`; selhání gitu nebo prázdný seznam = false
#     (`--no-renames`: přejmenování `eet/X.kt` → `docs/x.md` by jinak ukázalo jen novou cestu)
#   - každá cesta povolená:
#       `docs/**` kromě `docs/zdroje` a `docs/zdroje/**` (čte je eet/build.gradle.kts a PlaygroundIT);
#       `*.md` kdekoli (přesně `.md`, rozlišují se velká písmena) kromě `iosApp/`, `.github/workflows/`
#       (celé je prochází kontrola-prostredi.sh P6), `tools/`, `gradle/`, `build-logic/`, `buildSrc/`,
#       cest se segmentem `src/` (resources jdou do buildu) a názvů s řídicími znaky (např. nový řádek)
# Výstup: na stdout PŘESNĚ jeden řádek `jen_dokumentace=true|false`; diagnostika jen na stderr
# (cesty přes `printf %q` za prefixem `zmeny:` – název souboru řídí autor PR, nesmí vzniknout `::` příkaz).
# Exit: 0 = výsledek vypsán; 2 = špatné argumenty (vypíše i `false`); jiný nenulový = neočekávaná chyba
# bez výstupu (job selže, `ci-ok` také – i to je fail-closed).
#
# Použití:
#   tools/ci/zmeny.sh pull_request <base_sha> <head_sha>
#   tools/ci/zmeny.sh --samotest   # ověří logiku na dočasném git repu
set -euo pipefail
export LC_ALL=C  # porovnání po bajtech, `printf %q` escapuje i ne-ASCII a řídicí znaky

vysledek() {  # vysledek <true|false> [exit]
  printf 'jen_dokumentace=%s\n' "$1"
  exit "${2:-0}"
}

# povolena <cesta> – 0 = smí se změnit v PR „jen dokumentace“
povolena() {
  local p=$1
  case $p in
    docs/zdroje | docs/zdroje/*) return 1 ;;
    docs/*) return 0 ;;
  esac
  case $p in
    *.md) ;;
    *) return 1 ;;
  esac
  case $p in
    iosApp/* | .github/workflows/* | tools/* | gradle/* | build-logic/* | buildSrc/*) return 1 ;;
    src/* | */src/*) return 1 ;;
    *[[:cntrl:]]*) return 1 ;;
  esac
  return 0
}

if [ "${1:-}" != "--samotest" ]; then
  if [ "$#" -ne 3 ]; then
    echo "zmeny: použití: tools/ci/zmeny.sh <udalost> <base_sha> <head_sha> | --samotest" >&2
    vysledek false 2
  fi
  udalost=$1 base=$2 head=$3
  if [ "$udalost" != "pull_request" ]; then
    printf 'zmeny: událost %q není pull_request – plné CI\n' "$udalost" >&2
    vysledek false
  fi
  sha_re='^[0-9a-f]{40}$'
  if ! [[ $base =~ $sha_re ]] || ! [[ $head =~ $sha_re ]]; then
    echo "zmeny: base nebo head není SHA (40 hex) – plné CI" >&2
    vysledek false
  fi
  if ! top=$(git rev-parse --show-toplevel 2>/dev/null) || [ -z "$top" ]; then
    echo "zmeny: není git repozitář – plné CI" >&2
    vysledek false
  fi
  cd "$top" || vysledek false
  seznam=$(mktemp) || { echo "zmeny: mktemp selhal – plné CI" >&2; vysledek false; }
  trap 'rm -f "$seznam"' EXIT
  # do souboru, ne rourou: exit kód gitu se musí zkontrolovat (NUL v proměnné bash neudrží)
  rc=0
  git diff --name-only -z --no-renames --no-relative --no-ext-diff "$base...$head" -- >"$seznam" 2>/dev/null || rc=$?
  if [ "$rc" -ne 0 ]; then
    echo "zmeny: git diff selhal ($rc; neznámý SHA nebo chybí merge-base) – plné CI" >&2
    vysledek false
  fi
  pocet=0
  while IFS= read -r -d '' p || [ -n "$p" ]; do
    pocet=$((pocet + 1))
    if ! povolena "$p"; then
      printf 'zmeny: nepovolená cesta (soubor č. %d): %q – plné CI\n' "$pocet" "$p" >&2
      vysledek false
    fi
  done <"$seznam"
  if [ "$pocet" -eq 0 ]; then
    echo "zmeny: prázdný seznam změn – plné CI" >&2
    vysledek false
  fi
  echo "zmeny: $pocet změněných souborů, jen dokumentace – těžké joby se přeskočí" >&2
  vysledek true
fi

# --- samotest: dočasné git repo, základní commit a pro každý případ commit nad ním ---
[ "$#" -eq 1 ] || { echo "zmeny: --samotest bez dalších argumentů" >&2; exit 2; }
unset GIT_DIR GIT_WORK_TREE GIT_INDEX_FILE GIT_COMMON_DIR GIT_OBJECT_DIRECTORY  # nikdy nesahat na skutečné repo
export GIT_CONFIG_NOSYSTEM=1 GIT_CONFIG_GLOBAL=/dev/null                          # nezávisle na configu stroje
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
skript="$tmp/zmeny.sh"
cp "${BASH_SOURCE[0]}" "$skript"
chmod +x "$skript"
repo="$tmp/repo"
mkdir -p "$repo"
git -C "$repo" -c init.defaultBranch=main init -q
selhalo=0
pocet_pripadu=0

g() { git -C "$repo" -c user.name=t -c user.email=t@t -c commit.gpgsign=false "$@"; }

# uloz [rodič] – commit indexu (commit-tree: bez hooků a bez podpisu), přepne na něj, vypíše SHA
uloz() {
  local tree c
  g add -A
  tree=$(g write-tree)
  if [ "$#" -gt 0 ]; then
    c=$(g commit-tree --no-gpg-sign -p "$1" -m zmena "$tree")
  else
    c=$(g commit-tree --no-gpg-sign -m zaklad "$tree")
  fi
  g checkout -q --detach "$c"
  echo "$c"
}
zapis() {
  mkdir -p "$(dirname -- "$repo/$1")"
  printf 'obsah %s\n' "$1" >"$repo/$1"
}
zacni() { g checkout -q --detach "$zaklad"; }

# over <očekávaný výstup> <očekávaný exit> <popis> <argumenty skriptu…>
over() {
  local ocek=$1 ocek_rc=$2 popis=$3 vystup rc
  shift 3
  pocet_pripadu=$((pocet_pripadu + 1))
  set +e
  vystup=$(cd "$repo" && "$skript" "$@" 2>/dev/null; rc=$?; echo "|$rc")
  set -e
  rc=${vystup##*|}
  vystup=${vystup%|*}
  if [ "$vystup" != "jen_dokumentace=$ocek"$'\n' ] || [ "$rc" != "$ocek_rc" ]; then
    printf 'samotest SELHAL: %s (čekáno %s/exit %s, bylo %q/exit %s)\n' "$popis" "$ocek" "$ocek_rc" "$vystup" "$rc"
    selhalo=$((selhalo + 1))
  fi
}
# soubory <očekávaný výstup> <popis> <cesta…> – nad základem zapíše soubory, commitne, ověří PR diff
soubory() {
  local ocek=$1 popis=$2 c
  shift 2
  zacni
  for s in "$@"; do zapis "$s"; done
  c=$(uloz "$zaklad")
  over "$ocek" 0 "$popis" pull_request "$zaklad" "$c"
}

# základ: zdroják pro přejmenování musí být dost velký, aby ho git bez --no-renames poznal jako rename
mkdir -p "$repo/eet" "$repo/docs"
printf 'fun a() = 1\nfun b() = 2\nfun c() = 3\nfun d() = 4\n' >"$repo/eet/A.kt"
printf 'val x = 1\n' >"$repo/eet/x.kt"
printf 'základ\n' >"$repo/docs/zaklad.md"
printf '# Pokladna\n' >"$repo/README.md"
zaklad=$(uloz)

nl=$'\n'
soubory true "jen docs/a.md" docs/a.md
soubory true "README.md v kořeni" README.md
soubory true "docs/obr.png" docs/obr.png
soubory true "CONTRIBUTING.md + docs/x.md" CONTRIBUTING.md docs/x.md
soubory true ".github/pull_request_template.md" .github/pull_request_template.md
soubory true "docs/návrh s mezerou.md" "docs/návrh s mezerou.md"
soubory true "docs/a\\nb.md (nový řádek v názvu)" "docs/a${nl}b.md"
soubory true "md v podadresáři mimo src (eet/README.md)" eet/README.md
soubory false "smíšené docs/a.md + eet/x.kt" docs/a.md eet/x.kt
soubory false "jen ci.yml" .github/workflows/ci.yml
soubory false "iosApp/README.md" iosApp/README.md
soubory false ".github/workflows/x.md" .github/workflows/x.md
soubory false "tools/eet-verify/README.md" tools/eet-verify/README.md
soubory false "gradle/x.md" gradle/x.md
soubory false "build-logic/README.md" build-logic/README.md
soubory false "buildSrc/x.md" buildSrc/x.md
soubory false "shared/src/commonMain/resources/a.md" shared/src/commonMain/resources/a.md
soubory false "src/a.md v kořeni" src/a.md
soubory false "docs/zdroje/x.txt" docs/zdroje/x.txt
soubory false "docs/zdroje/x.md" docs/zdroje/x.md
soubory false "soubor docs/zdroje" docs/zdroje
soubory false "docs/a b.md + eet/ž x.kt" "docs/a b.md" "eet/ž x.kt"
soubory false "docs/ok.md + x\\ndocs/y.md" docs/ok.md "x${nl}docs/y.md"
soubory false "NAVOD.MD (velká přípona; ne README – macOS FS nerozlišuje velikost)" NAVOD.MD
soubory false "README.md.txt" README.md.txt

# přejmenování eet/A.kt → docs/A.md (bez --no-renames by diff ukázal jen docs/A.md)
zacni
g mv eet/A.kt docs/A.md
c=$(uloz "$zaklad")
over false 0 "přejmenování eet/A.kt → docs/A.md" pull_request "$zaklad" "$c"
# jen smazání
zacni
g rm -q eet/x.kt
c=$(uloz "$zaklad")
over false 0 "smazání eet/x.kt" pull_request "$zaklad" "$c"
# prázdné diffy
over false 0 "head == base" pull_request "$zaklad" "$zaklad"
zacni
c=$(uloz "$zaklad")
over false 0 "prázdný commit" pull_request "$zaklad" "$c"
# historie bez společného předka (chybí merge-base)
zacni
g rm -rq --cached . && rm -rf "${repo:?}/eet" "${repo:?}/docs" "${repo:?}/README.md"
zapis docs/sirotek.md
c=$(uloz)
over false 0 "bez merge-base" pull_request "$zaklad" "$c"
# SHA a události (nad platnou změnou jen v docs)
c_docs=$(zacni && zapis docs/a.md && uloz "$zaklad")
over true 0 "kontrola: platná změna jen v docs" pull_request "$zaklad" "$c_docs"
over false 0 "neexistující SHA (40 hex)" pull_request "$zaklad" 0123456789abcdef0123456789abcdef01234567
over false 0 "neplatný SHA abc" pull_request "$zaklad" abc
over false 0 "neplatný SHA HEAD" pull_request HEAD "$c_docs"
over false 0 "SHA velkými písmeny" pull_request "$zaklad" "$(printf '%s' "$c_docs" | tr 'a-f' 'A-F')"
over false 0 "událost push" push "$zaklad" "$c_docs"
over false 0 "událost prázdná" "" "$zaklad" "$c_docs"
over false 0 "událost merge_group" merge_group "$zaklad" "$c_docs"
over false 0 "událost pull_request_target" pull_request_target "$zaklad" "$c_docs"
over false 2 "bez argumentů"
over false 2 "dva argumenty" pull_request "$zaklad"
over false 2 "čtyři argumenty" pull_request "$zaklad" "$c_docs" navic

if [ "$selhalo" -gt 0 ]; then
  echo "zmeny --samotest: selhalo $selhalo z $pocet_pripadu"
  exit 1
fi
echo "zmeny: samotest OK ($pocet_pripadu případů)"
