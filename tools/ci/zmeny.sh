#!/usr/bin/env bash
# Rozhodne, zda PR mění jen dokumentaci (docs/14 kap. 5, „Job `zmeny` a souhrn `ci-ok`“). Podle výsledku
# CI přeskočí těžké joby (jvm-android, ios, lint); souhrnný job `ci-ok` přeskočení přijme jen při `true`.
# FAIL-CLOSED: `true` jen když vše sedí; jakákoli nejasnost nebo chyba = `false` (= plné CI).
#   - událost přesně `pull_request` (push do main, cokoli jiného i prázdná = false)
#   - cílová větev PR přesně `main` (PR nad jiným PR přesměrovaný na main po smazání větve CI znovu nespustí)
#   - base i head: 40 hex znaků (malá písmena)
#   - `git diff --name-only -z --no-renames <base>...<head>`; selhání gitu nebo prázdný seznam = false
#     (`--no-renames`: přejmenování `eet/X.kt` → `docs/x.md` by jinak ukázalo jen novou cestu)
#   - každá cesta na ALLOWLISTU (vše ostatní = false):
#       1. `*.md` v kořeni (přípona přesně `.md`), název jen tisknutelné ASCII, kromě `CLAUDE.md` (řídí agenty)
#          a `PRIVACY.md` (aplikace nese jeho kopii, shodu hlídá `PribaleneTextyTest`), bez ohledu na velikost
#       2. `.github/*.md` a `.github/ISSUE_TEMPLATE/*.md` (prefix přesně malými), jen tisknutelné ASCII
#       3. `docs/…` (prefix přesně malými): adresářová část jen tisknutelné ASCII (název souboru libovolný),
#          první komponenta pod docs/ nezačíná `zdroje` (bez ohledu na velikost; čte ji build a PlaygroundIT),
#          žádný segment `src` (bez ohledu na velikost; kontrola-site S3 `**/src/**`), přípona (bez ohledu
#          na velikost) jen md, png, jpg, jpeg, svg, gif, pdf, txt (kontroly CI čtou `*.kt`, `*.sq`, `*.kts`,
#          `gradle.properties`, `AndroidManifest.xml` kdekoli v repu)
#     Velikost písmen a ne-ASCII v adresářích: APFS na macOS nerozlišuje velikost a skládá Unicode
#     (`shared/SRC`, `ſrc`, `docs/ZDROJE`), proto allowlist, ne denylist.
#   PRAVIDLO: každá nová kontrola CI, která čte `.md` nebo `docs/`, musí upravit povolena() a samotest.
# Výstup: na stdout PŘESNĚ jeden řádek `jen_dokumentace=true|false`; diagnostika jen na stderr
# (cesty přes `printf %q` za prefixem `zmeny:` – název souboru řídí autor PR, nesmí vzniknout `::` příkaz).
# Exit: 0 = výsledek vypsán; 2 = špatné argumenty (vypíše i `false`); jiný nenulový = neočekávaná chyba
# bez výstupu (job selže, `ci-ok` také – i to je fail-closed).
#
# Použití:
#   tools/ci/zmeny.sh pull_request main <base_sha> <head_sha>
#   tools/ci/zmeny.sh --samotest   # ověří logiku na dočasném git repu
set -euo pipefail
export LC_ALL=C  # porovnání po bajtech: [:print:] = jen ASCII 0x20–0x7E; `printf %q` escapuje zbytek

vysledek() {  # vysledek <true|false> [exit]
  printf 'jen_dokumentace=%s\n' "$1"
  exit "${2:-0}"
}

# povolena <cesta> – 0 = smí se změnit v PR „jen dokumentace“ (allowlist; v `case` `*` matchuje i `/`)
povolena() {
  local p=$1 zbytek adresar jmeno
  case $p in
    */*) ;;
    *)  # 1. kořen
      case $p in
        [cC][lL][aA][uU][dD][eE].[mM][dD]) return 1 ;;
        [pP][rR][iI][vV][aA][cC][yY].[mM][dD]) return 1 ;;  # čte ho PribaleneTextyTest (kopie v aplikaci)
        *[![:print:]]*) return 1 ;;
        *.md) return 0 ;;
      esac
      return 1 ;;
  esac
  case $p in
    .github/ISSUE_TEMPLATE/*) zbytek=${p#.github/ISSUE_TEMPLATE/} ;;
    .github/*) zbytek=${p#.github/} ;;
    docs/*) zbytek='' ;;
    *) return 1 ;;
  esac
  if [ -n "$zbytek" ]; then  # 2. .github: jeden název bez dalšího adresáře
    case $zbytek in
      */* | *[![:print:]]*) return 1 ;;
      *.md) return 0 ;;
    esac
    return 1
  fi
  # 3. docs/
  case $p in
    docs/[zZ][dD][rR][oO][jJ][eE]*) return 1 ;;
  esac
  adresar=${p%/*}
  jmeno=${p##*/}
  case $adresar in
    *[![:print:]]*) return 1 ;;
  esac
  case "$adresar/" in
    */[sS][rR][cC]/*) return 1 ;;
  esac
  case $jmeno in
    *.[mM][dD] | *.[pP][nN][gG] | *.[jJ][pP][gG] | *.[jJ][pP][eE][gG] | *.[sS][vV][gG] | *.[gG][iI][fF] | \
      *.[pP][dD][fF] | *.[tT][xX][tT]) return 0 ;;
  esac
  return 1
}

if [ "${1:-}" != "--samotest" ]; then
  if [ "$#" -ne 4 ]; then
    echo "zmeny: použití: tools/ci/zmeny.sh <udalost> <base_ref> <base_sha> <head_sha> | --samotest" >&2
    vysledek false 2
  fi
  udalost=$1 base_ref=$2 base=$3 head=$4
  if [ "$udalost" != "pull_request" ]; then
    printf 'zmeny: událost %q není pull_request – plné CI\n' "$udalost" >&2
    vysledek false
  fi
  if [ "$base_ref" != "main" ]; then
    printf 'zmeny: cílová větev %q není main – plné CI\n' "$base_ref" >&2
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

# --- samotest: dočasné git repo; commity se skládají jen v indexu (hash-object, update-index, commit-tree),
# bez pracovního stromu – cesty lišící se jen velikostí písmen tak nekoliduje FS macOS ---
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

# pridej <cesta> [obsah] – soubor do indexu (bez pracovního stromu)
pridej() {
  local blob
  blob=$(printf '%s\n' "${2:-obsah $1}" | g hash-object -w --stdin)
  g update-index --add --cacheinfo "100644,$blob,$1"
}
# uloz [rodič] – commit indexu (commit-tree: bez hooků a bez podpisu), vypíše SHA
uloz() {
  local tree
  tree=$(g write-tree)
  if [ "$#" -gt 0 ]; then
    g commit-tree --no-gpg-sign -p "$1" -m zmena "$tree"
  else
    g commit-tree --no-gpg-sign -m zaklad "$tree"
  fi
}
zacni() { g read-tree "$zaklad"; }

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
# soubory <očekávaný výstup> <popis> <cesta…> – nad základem přidá soubory, commitne, ověří PR diff
soubory() {
  local ocek=$1 popis=$2 c
  shift 2
  zacni
  for s in "$@"; do pridej "$s"; done
  c=$(uloz "$zaklad")
  over "$ocek" 0 "$popis" pull_request main "$zaklad" "$c"
}

# základ: zdroják pro přejmenování musí být dost velký, aby ho git bez --no-renames poznal jako rename
g read-tree --empty
pridej eet/A.kt "$(printf 'fun a() = 1\nfun b() = 2\nfun c() = 3\nfun d() = 4')"
pridej eet/x.kt 'val x = 1'
pridej docs/zaklad.md 'základ'
pridej README.md '# Pokladna'
zaklad=$(uloz)

nl=$'\n'
tab=$'\t'
# povoleno
soubory true "jen docs/a.md" docs/a.md
soubory true "README.md v kořeni" README.md
soubory true "docs/obr.png" docs/obr.png
soubory true "docs/obr.PNG" docs/obr.PNG
soubory true "docs/podadresar/x.svg" docs/podadresar/x.svg
soubory true "CONTRIBUTING.md + docs/x.md" CONTRIBUTING.md docs/x.md
soubory true ".github/pull_request_template.md" .github/pull_request_template.md
soubory true ".github/ISSUE_TEMPLATE/chyba.md" .github/ISSUE_TEMPLATE/chyba.md
soubory true "docs/návrh s mezerou.md" "docs/návrh s mezerou.md"
soubory true "docs/a\\nb.md (nový řádek v názvu)" "docs/a${nl}b.md"
# moduly a nástroje (kontroly CI čtou celé adresáře včetně .md)
soubory false "eet/README.md" eet/README.md
soubory false "core/README.md" core/README.md
soubory false "shared/README.md" shared/README.md
soubory false "iosApp/README.md" iosApp/README.md
soubory false "IOSAPP/a.md" IOSAPP/a.md
soubory false "tools/eet-verify/README.md" tools/eet-verify/README.md
soubory false "gradle/x.md" gradle/x.md
soubory false "build-logic/README.md" build-logic/README.md
soubory false "buildSrc/x.md" buildSrc/x.md
soubory false "shared/src/commonMain/resources/a.md" shared/src/commonMain/resources/a.md
soubory false "shared/SRC/a.md" shared/SRC/a.md
soubory false "src/a.md v kořeni" src/a.md
soubory false "ſrc/a.md" "ſrc/a.md"
soubory false "smíšené docs/a.md + eet/x.kt" docs/a.md eet/x.kt
soubory false "docs/a b.md + eet/ž x.kt" "docs/a b.md" "eet/ž x.kt"
# agenti a .github
soubory false "CLAUDE.md" CLAUDE.md
soubory false "claude.md" claude.md
# texty přibalené v aplikaci (PribaleneTextyTest)
soubory false "PRIVACY.md" PRIVACY.md
soubory false "privacy.md" privacy.md
soubory false "PRIVACY.md + docs/a.md" PRIVACY.md docs/a.md
soubory false "LICENSE" LICENSE
soubory false ".claude/agents/x.md" .claude/agents/x.md
soubory false ".claude/commands/x.md" .claude/commands/x.md
soubory false "jen ci.yml" .github/workflows/ci.yml
soubory false ".github/workflows/x.md" .github/workflows/x.md
soubory false ".GITHUB/workflows/a.md" .GITHUB/workflows/a.md
soubory false ".GITHUB/a.md" .GITHUB/a.md
soubory false ".github/ISSUE_TEMPLATE/config.yml" .github/ISSUE_TEMPLATE/config.yml
# kořen
soubory false "NAVOD.MD (velká přípona)" NAVOD.MD
soubory false "NÁVOD.md (ne-ASCII v kořeni)" "NÁVOD.md"
soubory false "a<TAB>b.md v kořeni" "a${tab}b.md"
soubory false "README.md.txt" README.md.txt
soubory false "docs/ok.md + x\\ndocs/y.md" docs/ok.md "x${nl}docs/y.md"
# docs/
soubory false "DOCS/a.md" DOCS/a.md
soubory false "docs/zdroje/x.txt" docs/zdroje/x.txt
soubory false "docs/zdroje/x.md" docs/zdroje/x.md
soubory false "soubor docs/zdroje" docs/zdroje
soubory false "Docs/zdroje/a.md" Docs/zdroje/a.md
soubory false "docs/ZDROJE/x.md" docs/ZDROJE/x.md
soubory false "docs/Zdroje/x.txt" docs/Zdroje/x.txt
soubory false "docs/zdrojeX/a.md" docs/zdrojeX/a.md
soubory false "docs/src/a.md" docs/src/a.md
soubory false "docs/SRC/a.md" docs/SRC/a.md
soubory false "docs/x.kt" docs/x.kt
soubory false "docs/a.kts" docs/a.kts
soubory false "docs/gradle.properties" docs/gradle.properties
soubory false "docs/AndroidManifest.xml" docs/AndroidManifest.xml
soubory false "docs/návrhy/a.md (ne-ASCII adresář)" "docs/návrhy/a.md"
# Android: manifest, XML pravidla a skripty PR 7c nejsou dokumentace
soubory false "androidApp/src/main/res/xml/data_extraction_rules.xml" androidApp/src/main/res/xml/data_extraction_rules.xml
soubory false "androidApp/src/main/AndroidManifest.xml" androidApp/src/main/AndroidManifest.xml
soubory false "tools/ci/kontrola-manifestu.sh" tools/ci/kontrola-manifestu.sh
soubory false "tools/ci/kontrola-manifestu.py" tools/ci/kontrola-manifestu.py
soubory false "tools/android/test-zaloha-d2d.sh" tools/android/test-zaloha-d2d.sh

# přejmenování eet/A.kt → docs/A.md, stejný blob (bez --no-renames by diff ukázal jen docs/A.md)
zacni
blob=$(g rev-parse "$zaklad:eet/A.kt")
g update-index --force-remove eet/A.kt
g update-index --add --cacheinfo "100644,$blob,docs/A.md"
c=$(uloz "$zaklad")
over false 0 "přejmenování eet/A.kt → docs/A.md" pull_request main "$zaklad" "$c"
# jen změna režimu
zacni
g update-index --cacheinfo "100755,$(g rev-parse "$zaklad:eet/x.kt"),eet/x.kt"
c=$(uloz "$zaklad")
over false 0 "jen chmod +x eet/x.kt" pull_request main "$zaklad" "$c"
# jen smazání
zacni
g update-index --force-remove eet/x.kt
c=$(uloz "$zaklad")
over false 0 "smazání eet/x.kt" pull_request main "$zaklad" "$c"
zacni
g update-index --force-remove docs/zaklad.md
c=$(uloz "$zaklad")
over true 0 "smazání docs/zaklad.md" pull_request main "$zaklad" "$c"
# prázdné diffy
over false 0 "head == base" pull_request main "$zaklad" "$zaklad"
zacni
c=$(uloz "$zaklad")
over false 0 "prázdný commit" pull_request main "$zaklad" "$c"
# historie bez společného předka (chybí merge-base)
g read-tree --empty
pridej docs/sirotek.md
c=$(uloz)
over false 0 "bez merge-base" pull_request main "$zaklad" "$c"
# argumenty (nad platnou změnou jen v docs)
zacni
pridej docs/a.md
c_docs=$(uloz "$zaklad")
over true 0 "kontrola: platná změna jen v docs" pull_request main "$zaklad" "$c_docs"
over false 0 "neexistující SHA (40 hex)" pull_request main "$zaklad" 0123456789abcdef0123456789abcdef01234567
over false 0 "neplatný SHA abc" pull_request main "$zaklad" abc
over false 0 "neplatný SHA HEAD" pull_request main HEAD "$c_docs"
over false 0 "SHA velkými písmeny" pull_request main "$zaklad" "$(printf '%s' "$c_docs" | tr 'a-f' 'A-F')"
over false 0 "událost push" push main "$zaklad" "$c_docs"
over false 0 "událost prázdná" "" main "$zaklad" "$c_docs"
over false 0 "událost merge_group" merge_group main "$zaklad" "$c_docs"
over false 0 "událost pull_request_target" pull_request_target main "$zaklad" "$c_docs"
over false 0 "cílová větev feat/x" pull_request feat/x "$zaklad" "$c_docs"
over false 0 "cílová větev prázdná" pull_request "" "$zaklad" "$c_docs"
over false 0 "cílová větev Main" pull_request Main "$zaklad" "$c_docs"
over false 2 "bez argumentů"
over false 2 "tři argumenty (staré rozhraní)" pull_request "$zaklad" "$c_docs"
over false 2 "pět argumentů" pull_request main "$zaklad" "$c_docs" navic

if [ "$selhalo" -gt 0 ]; then
  echo "zmeny --samotest: selhalo $selhalo z $pocet_pripadu"
  exit 1
fi
echo "zmeny: samotest OK ($pocet_pripadu případů)"
