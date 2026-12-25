#!/usr/bin/env bash
# Rozhodne, zda PR mění jen dokumentaci nebo web (docs/14 kap. 5, „Job `zmeny` a souhrn `ci-ok`“). Podle výsledku
# CI přeskočí těžké joby (jvm-android, ios, lint); souhrnný job `ci-ok` přeskočení přijme jen při `true`.
# FAIL-CLOSED: `true` jen když vše sedí; jakákoli nejasnost nebo chyba = `false` (= plné CI).
#   - událost přesně `pull_request` (push do main, cokoli jiného i prázdná = false)
#   - cílová větev PR přesně `main` (PR nad jiným PR přesměrovaný na main po smazání větve CI znovu nespustí)
#   - base i head: 40 hex znaků (malá písmena)
#   - `git diff --raw -z --no-renames <base>...<head>`; selhání gitu nebo prázdný seznam = false
#     (`--no-renames`: přejmenování `eet/X.kt` → `docs/x.md` by jinak ukázalo jen novou cestu)
#   - starý i nový režim každé položky je běžný soubor (100644, 100755) nebo 000000 (přidání, smazání); symlink
#     (120000) a submodul (160000) = false kdekoli (kontrola-zdroju Z1 je hlídá v celém repu)
#   - každá cesta na ALLOWLISTU (vše ostatní = false):
#       1. `*.md` v kořeni (přípona přesně `.md`), název jen tisknutelné ASCII, kromě `CLAUDE.md` (řídí agenty)
#          a `PRIVACY.md` (aplikace nese jeho kopii, shodu hlídá `PribaleneTextyTest`), bez ohledu na velikost
#       2. `.github/*.md` a `.github/ISSUE_TEMPLATE/*.md` (prefix přesně malými), jen tisknutelné ASCII
#       3. `docs/…` (prefix přesně malými): adresářová část jen tisknutelné ASCII (název souboru libovolný),
#          první komponenta pod docs/ nezačíná `zdroje` (bez ohledu na velikost; čte ji build a PlaygroundIT),
#          žádný segment `src` (bez ohledu na velikost; kontrola-site S3 `**/src/**`), přípona (bez ohledu
#          na velikost) jen md, png, jpg, jpeg, svg, gif, pdf, txt (kontroly CI čtou `*.kt`, `*.sq`, `*.kts`,
#          `gradle.properties`, `AndroidManifest.xml` kdekoli v repu)
#       4. `web/…` (prefix přesně malými): celá cesta jen tisknutelné ASCII, žádný segment `src` (kontrola-site S3),
#          `vyvoj` (kontrola-prostredi P8), `buildSrc` ani `build-logic` (kontrola-zdroju Z2) bez ohledu na velikost,
#          žádný segment od tečky ani `CLAUDE*.md` (řídí agenty), přípona (bez ohledu na velikost) jen html, css,
#          md, png, svg = co ve `web/` skutečně je. Konfigurace serveru (`.htaccess` aj.) tak na allowlistu není.
#          CSP nastavuje nginx podle `web/README.md`; CI ji neověřuje, hlídá ji review. Stejné přípony ve `web/`
#          vynechává kontrola-site S2; nová přípona patří na obě místa.
#     Velikost písmen a ne-ASCII v adresářích: APFS na macOS nerozlišuje velikost a skládá Unicode
#     (`shared/SRC`, `ſrc`, `docs/ZDROJE`), proto allowlist, ne denylist.
#   PRAVIDLO: každá nová kontrola CI, která čte `.md`, `docs/` nebo `web/`, musí upravit povolena() a samotest.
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

# povolena <cesta> – 0 = smí se změnit v PR „jen dokumentace nebo web“ (allowlist; v `case` `*` matchuje i `/`)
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
    web/*)  # 4. web/
      case $p in
        *[![:print:]]*) return 1 ;;
      esac
      case "$p/" in  # segmenty včetně jména souboru
        */[sS][rR][cC]/* | */[vV][yY][vV][oO][jJ]/* | */[bB][uU][iI][lL][dD][sS][rR][cC]/* | \
          */[bB][uU][iI][lL][dD]-[lL][oO][gG][iI][cC]/* | */.*) return 1 ;;
      esac
      case ${p##*/} in
        [cC][lL][aA][uU][dD][eE]*.[mM][dD]) return 1 ;;
        *.[hH][tT][mM][lL] | *.[cC][sS][sS] | *.[mM][dD] | *.[pP][nN][gG] | *.[sS][vV][gG]) return 0 ;;
      esac
      return 1 ;;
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
  # --ignore-submodules=none: změnu submodulu nesmí skrýt .gitmodules ani config
  git diff --raw -z --no-renames --no-relative --no-ext-diff --ignore-submodules=none "$base...$head" -- >"$seznam" 2>/dev/null || rc=$?
  if [ "$rc" -ne 0 ]; then
    echo "zmeny: git diff selhal ($rc; neznámý SHA nebo chybí merge-base) – plné CI" >&2
    vysledek false
  fi
  pocet=0
  # záznam --raw -z: „:<starý režim> <nový režim> <blob> <blob> <stav>“ NUL „<cesta>“ NUL
  zaznam_re='^:(000000|100644|100755) (000000|100644|100755) [0-9a-f]+ [0-9a-f]+ [A-Z]$'
  while IFS= read -r -d '' zaznam || [ -n "$zaznam" ]; do
    pocet=$((pocet + 1))
    if ! IFS= read -r -d '' p || [ -z "$p" ]; then
      echo "zmeny: nečekaný výstup git diff --raw (záznam č. $pocet) – plné CI" >&2
      vysledek false
    fi
    if ! [[ $zaznam =~ $zaznam_re ]]; then
      printf 'zmeny: nepovolený režim (soubor č. %d): %q %q – plné CI\n' "$pocet" "$p" "$zaznam" >&2
      vysledek false
    fi
    if ! povolena "$p"; then
      printf 'zmeny: nepovolená cesta (soubor č. %d): %q – plné CI\n' "$pocet" "$p" >&2
      vysledek false
    fi
  done <"$seznam"
  if [ "$pocet" -eq 0 ]; then
    echo "zmeny: prázdný seznam změn – plné CI" >&2
    vysledek false
  fi
  echo "zmeny: $pocet změněných souborů, jen dokumentace nebo web – těžké joby se přeskočí" >&2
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
pridej web/zaklad.html '<p>základ</p>'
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
# web/
soubory true "web/index.html" web/index.html
soubory true "web/styl.css" web/styl.css
soubory true "web/README.md" web/README.md
soubory true "web/ikona.svg" web/ikona.svg
soubory true "web/obrazky/x.png" web/obrazky/x.png
soubory true "web/obrazky/x.PNG" web/obrazky/x.PNG
soubory true "web/index.html + docs/a.md" web/index.html docs/a.md
soubory false "web/index.html + eet/x.kt" web/index.html eet/x.kt
soubory false "web/src/x.kt" web/src/x.kt
soubory false "web/src/x.html" web/src/x.html
soubory false "web/a/SRC/x.html" web/a/SRC/x.html
soubory false "web/vyvoj/x.html" web/vyvoj/x.html
soubory false "web/a/Vyvoj/x.html" web/a/Vyvoj/x.html
soubory false "web/buildSrc/x.html" web/buildSrc/x.html
soubory false "web/a/BUILDSRC/x.html" web/a/BUILDSRC/x.html
soubory false "web/build-logic/x.html" web/build-logic/x.html
soubory false "web/a/Build-Logic/x.html" web/a/Build-Logic/x.html
soubory false "WEB/x.html" WEB/x.html
soubory false "web2/x.html" web2/x.html
soubory false "a/web/x.html" a/web/x.html
soubory false "web/x.kt" web/x.kt
soubory false "web/build.gradle.kts" web/build.gradle.kts
soubory false "web/x.html.kt" web/x.html.kt
soubory false "web/x.js" web/x.js
soubory false "web/x.txt" web/x.txt
soubory false "web/html (bez přípony)" web/html
soubory false "web/.htaccess" web/.htaccess
soubory false "web/obrazky/.htaccess" web/obrazky/.htaccess
soubory false "web/.claude/agents/x.md" web/.claude/agents/x.md
soubory false "web/.skryty.html" web/.skryty.html
soubory false "web/CLAUDE.md" web/CLAUDE.md
soubory false "web/a/claude.local.MD" web/a/claude.local.MD
soubory false "web/index.html + web/.htaccess" web/index.html web/.htaccess
soubory false "web/návod.html (ne-ASCII název)" "web/návod.html"
soubory false "web/obrázky/x.png (ne-ASCII adresář)" "web/obrázky/x.png"
soubory false "web/ſrc/x.html" "web/ſrc/x.html"
soubory false "web/a\\nb.html (nový řádek v názvu)" "web/a${nl}b.html"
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
zacni
g update-index --cacheinfo "100755,$(g rev-parse "$zaklad:docs/zaklad.md"),docs/zaklad.md"
c=$(uloz "$zaklad")
over true 0 "jen chmod +x docs/zaklad.md" pull_request main "$zaklad" "$c"
# jen smazání
zacni
g update-index --force-remove eet/x.kt
c=$(uloz "$zaklad")
over false 0 "smazání eet/x.kt" pull_request main "$zaklad" "$c"
zacni
g update-index --force-remove docs/zaklad.md
c=$(uloz "$zaklad")
over true 0 "smazání docs/zaklad.md" pull_request main "$zaklad" "$c"
zacni
g update-index --force-remove web/zaklad.html
c=$(uloz "$zaklad")
over true 0 "smazání web/zaklad.html" pull_request main "$zaklad" "$c"
# symlink a submodul: přidání nebo změna z běžného souboru, smazání, změna zpět na běžný soubor
blob_odkaz=$(printf '../eet/x.kt' | g hash-object -w --stdin)
for p in docs/odkaz.md web/odkaz.html docs/zaklad.md web/zaklad.html README.md; do
  for druh in "120000,$blob_odkaz" "160000,$zaklad"; do
    zacni
    g update-index --add --cacheinfo "$druh,$p"
    c=$(uloz "$zaklad")
    over false 0 "režim ${druh%%,*} $p" pull_request main "$zaklad" "$c"
    g update-index --force-remove "$p"
    c2=$(uloz "$c")
    over false 0 "smazání ${druh%%,*} $p" pull_request main "$c" "$c2"
    pridej "$p"
    c2=$(uloz "$c")
    over false 0 "${druh%%,*} $p zpět na soubor" pull_request main "$c" "$c2"
  done
done
# posun submodulu se nesmí skrýt ani přes diff.ignoreSubmodules (vedle platné změny v docs)
zacni
g update-index --add --cacheinfo "160000,$zaklad,docs/sub.md"
c=$(uloz "$zaklad")
g update-index --cacheinfo "160000,$c,docs/sub.md"
pridej docs/a.md
c2=$(uloz "$c")
g config diff.ignoreSubmodules all
over false 0 "posun submodulu s diff.ignoreSubmodules=all" pull_request main "$c" "$c2"
g config --unset diff.ignoreSubmodules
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
