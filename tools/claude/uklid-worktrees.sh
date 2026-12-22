#!/usr/bin/env bash
# Úklid worktrees v .claude/worktrees, aby nerostly na disku (docs/15, Pravidla a úskalí).
#
#   tools/claude/uklid-worktrees.sh                            výpis, nic nemaže
#   tools/claude/uklid-worktrees.sh buildy [--ano] [<název>…]  build, .gradle, .kotlin a <modul>/build
#   tools/claude/uklid-worktrees.sh worktrees                  výpis celých worktrees k odebrání
#   tools/claude/uklid-worktrees.sh worktrees --ano <název>…   odebere jen vyjmenované; větve a commity zůstanou
#   tools/claude/uklid-worktrees.sh --samotest                 ověří logiku na dočasném git repu
#
# Bez --ano se vždy jen vypisuje. Nepotřebný worktree = vzdálená větev už neexistuje (GitHub ji maže
# po sloučení PR; předem `git fetch --prune`), nebo se v něm DNI (výchozí 3) dní nic nezměnilo.
# U vyjmenovaných se tato podmínka nekontroluje.
# Zůstane vždy: hlavní kopie, zamčený worktree (běžící session), worktree s běžícím procesem nebo s buildem
# mladším než hodina. Celý worktree zůstane i s necommitnutými, nesledovanými nebo neznámými ignorovanými
# soubory, bez větve, nebo když má v docs/zdroje něco, co hlavní kopie nemá stejné. androidApp/local.properties
# (kopíruje se do každého worktree) nevadí, jen když je bajtově shodný s hlavní kopií. Soubory se jen
# porovnají, obsah se nevypisuje. Když některá kontrola selže, worktree zůstane.
set -u
export LC_ALL=C GIT_OPTIONAL_LOCKS=0
unset GIT_DIR GIT_WORK_TREE GIT_INDEX_FILE GIT_COMMON_DIR
DNI="${DNI:-3}"
LP=androidApp/local.properties
NL=$'\n'

SLOZKY=()   # složky s buildem, plní slozky()
DUVOD=""    # výsledek zabrana(), nepotrebny() a obsah(): proč ponechat, resp. proč je nepotřebný

# Složky s buildem; nikdy přes symbolický odkaz (ani nadřazené složky).
slozky() {
  local p
  SLOZKY=()
  for p in "$1"/build "$1"/.gradle "$1"/.kotlin "$1"/*/build; do
    if [ -d "$p" ] && [ ! -L "$p" ] && [ ! -L "${p%/*}" ]; then SLOZKY+=("$p"); fi
  done
}

# Načte seznam worktrees a pracovní složky procesů; při chybě zůstanou prázdné a zabrana() vše ponechá.
nacti_stav() {
  SEZNAM="$(git -C "$HLAVNI" worktree list --porcelain)" || SEZNAM=""
  PROCESY="$(lsof -a -d cwd -F pn 2>/dev/null)"   # nenulový kód vrací i při nečitelných cizích procesech
  printf '%s\n' "$PROCESY" | grep -qx "p$$" || PROCESY=""   # musí vidět aspoň tento skript
}

# Proč na worktree nesahat; prázdný DUVOD = v pořádku. Naplní i SLOZKY.
zabrana() {
  local w="$1" s
  DUVOD=""
  slozky "$w"
  if [ -L "$w" ]; then DUVOD="je to symbolický odkaz"; return; fi
  if [ "$(git -C "$w" rev-parse --show-toplevel 2>/dev/null)" != "$w" ] || ! printf '%s\n' "$SEZNAM" | grep -qxF -- "worktree $w"; then
    DUVOD="není to worktree tohoto repa"; return
  fi
  if printf '%s\n' "$SEZNAM" | awk -v w="$w" '/^worktree /{a=(substr($0,10)==w)} a&&/^locked/{n=1} END{exit !n}'; then
    DUVOD="zamčený (běžící session)"; return
  fi
  if [ -z "$PROCESY" ]; then DUVOD="nejde zjistit běžící procesy (lsof)"; return; fi
  if printf '%s\n' "$PROCESY" | sed -n 's/^n//p' | awk -v w="$w" '$0==w || index($0, w "/")==1 {n=1} END{exit !n}'; then
    DUVOD="běží v něm proces"; return
  fi
  if ! s="$(git -C "$w" ls-files -- build .gradle .kotlin ':(glob)*/build/**')" || [ -n "$s" ]; then
    DUVOD="složky s buildem obsahují verzované soubory"; return
  fi
  if [ ${#SLOZKY[@]} -gt 0 ]; then
    if ! s="$(find "${SLOZKY[@]}" -mmin -60 -print -quit)"; then DUVOD="build nejde prohledat"; return; fi
    if [ -n "$s" ]; then DUVOD="build mladší než hodina"; fi
  fi
}

# Proč je worktree nepotřebný. Vrací 1 a v DUVOD důvod ponechání, když se ještě používá nebo to nejde zjistit.
nepotrebny() {
  local w="$1" vetev="$2" gd s
  if [ "$(git -C "$w" for-each-ref --format='%(upstream:track)' "refs/heads/$vetev")" = "[gone]" ]; then
    DUVOD="vzdálená větev smazaná"; return 0
  fi
  if ! gd="$(git -C "$w" rev-parse --absolute-git-dir)" \
    || ! s="$(find "$w" "$gd/logs/HEAD" -type f -mmin "-$((DNI * 1440))" -print -quit)"; then
    DUVOD="nejde zjistit poslední změnu"; return 1
  fi
  if [ -n "$s" ]; then DUVOD="nedávno používaný"; return 1; fi
  DUVOD="beze změny, dní: $DNI"
}

# Proč neodebírat celý worktree; prázdný DUVOD = v pořádku.
obsah() {
  local w="$1" s jine rc
  DUVOD=""
  if ! git -C "$w" symbolic-ref -q HEAD >/dev/null; then DUVOD="není na větvi"; return; fi
  if ! s="$(git -C "$w" status --porcelain --untracked-files=all --ignored=matching)"; then DUVOD="git status selhal"; return; fi
  if printf '%s\n' "$s" | grep -v '^!!' | grep -q .; then DUVOD="necommitnuté nebo nesledované soubory"; return; fi
  # Kopie z .worktreeinclude: nevadí jen běžný soubor bajtově shodný s hlavní kopií (cmp -s nic nevypíše).
  if [ -f "$w/$LP" ] && [ ! -L "$w/$LP" ] && [ ! -L "$HLAVNI/$LP" ] && cmp -s -- "$HLAVNI/$LP" "$w/$LP"; then
    s="$(printf '%s\n' "$s" | grep -vxF -- "!! $LP")"
  fi
  jine="$(printf '%s\n' "$s" | sed -n 's/^!! //p' \
    | grep -vE '^(([^/]+/)?build/|\.gradle/|\.kotlin/|\.venv/|docs/zdroje/|(.*/)?\.DS_Store|(.*/)?__pycache__/)$' | head -3 | tr '\n' ' ')"
  if [ -n "$jine" ]; then DUVOD="ignorované soubory navíc: $jine"; return; fi
  if [ -e "$w/docs/zdroje" ] || [ -L "$w/docs/zdroje" ]; then
    s="$(diff -rq -x .DS_Store "$HLAVNI/docs/zdroje" "$w/docs/zdroje" 2>/dev/null)"; rc=$?
    if [ $rc -gt 1 ]; then DUVOD="docs/zdroje nejde porovnat s hlavní kopií"; return; fi
    # Nevadí jen soubor, který má navíc hlavní kopie; worktree leží uvnitř ní, proto celá cesta k docs/zdroje.
    if [ -n "$s" ] && ! printf '%s\n' "$s" | awk -v z="Only in $HLAVNI/docs/zdroje" \
        'index($0, z ":")!=1 && index($0, z "/")!=1 {n=1} END{exit n}'; then
      DUVOD="docs/zdroje se liší od hlavní kopie"
    fi
  fi
}

chyba() { echo "uklid-worktrees: $1" >&2; }

uklid() {
  local rezim=vypis ano=0 jen="" a w n vetev duvod pozn mb celkem=0 pocet=0 chyby=0 vyber=""
  case "$DNI" in ""|*[!0-9]*|0*|?????*) chyba "DNI musí být celé číslo 1 až 9999"; return 2 ;; esac
  for a in "$@"; do
    case "$a" in
      buildy|worktrees) rezim="$a" ;;
      --ano) ano=1 ;;
      -*|*/*|.*|""|*"$NL"*) chyba "neplatný parametr nebo název: $(printf '%q' "$a")"; return 2 ;;
      *) jen="$jen$a$NL" ;;
    esac
  done
  if [ $ano -eq 1 ] && [ "$rezim" = vypis ]; then chyba "k --ano patří buildy nebo worktrees"; return 2; fi
  if [ $ano -eq 1 ] && [ "$rezim" = worktrees ] && [ -z "$jen" ]; then
    chyba "celé worktrees se odebírají jen podle názvů z odsouhlaseného výpisu"; return 2
  fi

  # Repo podle umístění skriptu, ne podle aktuální složky; první položka seznamu je hlavní kopie.
  HLAVNI="$(git -C "$(dirname "$0")" worktree list --porcelain | sed -n '1s/^worktree //p')"
  if [ -z "$HLAVNI" ] || [ "$(cd "$HLAVNI/.claude/worktrees" 2>/dev/null && pwd -P)" != "$HLAVNI/.claude/worktrees" ]; then
    chyba "nenašel jsem .claude/worktrees"; return 1
  fi
  while IFS= read -r a; do
    if [ -n "$a" ] && [ ! -d "$HLAVNI/.claude/worktrees/$a" ]; then chyba "worktree $a neexistuje"; return 2; fi
  done <<< "$jen"
  nacti_stav

  for w in "$HLAVNI"/.claude/worktrees/* "$HLAVNI"/.claude/worktrees/.[!.]*; do
    [ -d "$w" ] || [ -L "$w" ] || continue
    n="${w##*/}"
    case "$n" in *"$NL"*) echo "ponechat   $(printf '%q' "$n"): nový řádek v názvu"; continue ;; esac
    if [ -n "$jen" ] && ! printf '%s' "$jen" | grep -qxF -- "$n"; then continue; fi
    zabrana "$w"
    if [ -n "$DUVOD" ]; then echo "ponechat   $n: $DUVOD"; continue; fi
    if [ -n "$jen" ]; then
      duvod="vyjmenovaný"
    else
      vetev="$(git -C "$w" symbolic-ref --short -q HEAD || echo -)"
      if ! nepotrebny "$w" "$vetev"; then echo "ponechat   $n: $DUVOD"; continue; fi
      duvod="$DUVOD"
    fi
    pozn=""
    if [ "$rezim" != buildy ]; then obsah "$w"; pozn="$DUVOD"; fi
    if [ "$rezim" = worktrees ]; then
      if [ -n "$pozn" ]; then echo "ponechat   $n: $pozn"; continue; fi
      mb="$(du -sm "$w" | awk '{print $1+0}')"
    elif [ ${#SLOZKY[@]} -eq 0 ]; then
      echo "bez buildu $n ($duvod)${pozn:+; celý ponechat: $pozn}"; continue
    else
      mb="$(du -sm "${SLOZKY[@]}" | awk '{s+=$1} END{print s+0}')"
    fi
    a="ke smazání"
    if [ $ano -eq 1 ]; then
      # Znovu těsně před mazáním: mezitím mohla naběhnout session nebo build.
      nacti_stav; zabrana "$w"
      if [ -z "$DUVOD" ] && [ "$rezim" = worktrees ]; then obsah "$w"; fi
      if [ -n "$DUVOD" ]; then echo "ponechat   $n: $DUVOD"; continue; fi
      if [ "$rezim" = worktrees ]; then
        git -C "$HLAVNI" worktree remove "$w"   # bez --force: git sám odmítne neuložené změny
      elif [ ${#SLOZKY[@]} -gt 0 ]; then
        rm -rf -- "${SLOZKY[@]}"
      fi || { echo "CHYBA      $n"; chyby=$((chyby + 1)); continue; }
      a="smazáno   "
    fi
    echo "$a $n: $mb MB ($duvod)${pozn:+; jen build, celý ponechat: $pozn}"
    vyber="$vyber $(printf '%q' "$n")"; celkem=$((celkem + mb)); pocet=$((pocet + 1))
  done

  # Evidované worktrees, které nejsou přímo v .claude/worktrees nebo jim chybí složka
  if [ -z "$jen" ]; then
    while IFS= read -r w; do
      if [ ! -d "$w" ]; then echo "ponechat   $w: složka chybí (git worktree prune)"
      elif [ "$w" != "$HLAVNI" ] && [ "${w%/*}" != "$HLAVNI/.claude/worktrees" ]; then echo "ponechat   $w: mimo .claude/worktrees"; fi
    done <<< "$(printf '%s\n' "$SEZNAM" | sed -n 's/^worktree //p')"
  fi
  echo "celkem: $pocet worktrees, $celkem MB; volno na disku: $(df -Pk "$HLAVNI" | awk 'NR==2{print int($4/1048576)}') GB"
  if [ $ano -eq 0 ]; then
    echo "Jen výpis, nic se nesmazalo."
    if [ "$rezim" = worktrees ] && [ $pocet -gt 0 ]; then echo "Po odsouhlasení: tools/claude/uklid-worktrees.sh worktrees --ano$vyber"; fi
  fi
  [ $chyby -eq 0 ]
}

samotest() {
  local puvodni t s w n p v selhalo=0
  puvodni="$(cd "$(dirname "$0")" && pwd -P)/${0##*/}" || return 1
  t="$(mktemp -d)" && [ -n "$t" ] && t="$(cd "$t" && pwd -P)" || { chyba "nejde vytvořit dočasnou složku"; return 1; }
  if [ "$t" = / ] || [ "$t" = "$HOME" ] || [ -n "$(ls -A "$t")" ] || git -C "$t" rev-parse --git-dir >/dev/null 2>&1; then
    chyba "dočasná složka $t není prázdná nebo leží uvnitř repa"; return 1
  fi
  : > "$t/.samotest-uklid" || return 1
  over() { if eval "$2"; then echo "ok    $1"; else echo "CHYBA $1"; selhalo=1; fi; }

  mkdir "$t/repo" "$t/jinde" "$t/bin" "$t/venku" "$t/venku/build" && cd "$t/repo" && git init -q -b main || return 1
  echo b > "$t/venku/build/venku"
  git config user.name test; git config user.email test@example.invalid; git config commit.gpgsign false
  printf 'build/\n.gradle/\n.kotlin/\n.venv/\n/docs/zdroje/\n/.claude/worktrees/\nlocal.properties\n' > .gitignore
  mkdir -p core docs androidApp tools/claude && cp "$puvodni" tools/claude/uklid-worktrees.sh || return 1
  s="$t/repo/tools/claude/uklid-worktrees.sh"; chmod +x "$s"
  echo k > core/k; echo d > docs/d; echo a > androidApp/a; git add .; git commit -qm a
  mkdir -p docs/zdroje/pod; echo z > docs/zdroje/z; echo n > docs/zdroje/navic; echo n > docs/zdroje/pod/navic; echo tajne-hlavni > "$LP"
  for n in sloucony stary novy zmeneny navic zdroje zdrojenovy cerstvy zamceny odpojeny proces odkaz verzovany zavod shodny odlisny prazdny; do
    w=".claude/worktrees/$n"; git worktree add -q -b "v/$n" "$w" || return 1
    mkdir -p "$w/docs/zdroje"; echo z > "$w/docs/zdroje/z"
    if [ "$n" != prazdny ]; then mkdir -p "$w/core/build"; echo b > "$w/core/build/b"; fi
  done
  git worktree add -q -b v/mimo "$t/mimo"; git worktree add -q -b v/chybi .claude/worktrees/chybi; rm -rf -- "$t/repo/.claude/worktrees/chybi"
  mkdir .claude/worktrees/cizi
  cd .claude/worktrees || return 1
  echo x >> zmeneny/core/k; echo x > navic/local.properties; echo jine > zdroje/docs/zdroje/z; echo muj > zdrojenovy/docs/zdroje/muj
  ln -s "$t/venku" odkaz/modul
  for n in shodny navic; do cp "../../$LP" "$n/$LP"; done; echo tajne-jine > "odlisny/$LP"   # navic má i local.properties v kořeni
  git -C verzovany add -f core/build/b; git -C verzovany commit -qm b
  git -C odpojeny checkout -q --detach
  git config branch.v/sloucony.remote .; git config branch.v/sloucony.merge refs/heads/smazana
  find . "$t/venku" -exec touch -h -t 202001010000 {} +
  find ../../.git/worktrees -name HEAD -path '*logs*' -exec touch -t 202001010000 {} +
  touch novy/core/k sloucony/core/k cerstvy/core/build/b   # novy a sloucony: zdrojáky z dneška, build starý
  git worktree lock zamceny
  (cd proces && exec sleep 300) & p=$!
  cd "$t/jinde" || return 1   # skript si repo musí najít podle svého umístění
  w="$t/repo/.claude/worktrees"
  pocet_buildu() { find "$w" -path '*/core/build/b' | wc -l | tr -d ' '; }

  v="$("$s")"
  over "výpis nic nemaže" '[ "$(pocet_buildu)" = 16 ]'
  over "výpis: smazaná vzdálená větev" 'echo "$v" | grep -q "^ke smazání sloucony: .*(vzdálená větev smazaná)"'
  over "výpis: nedávno používaný zůstává" 'echo "$v" | grep -q "^ponechat   novy: nedávno"'
  over "výpis: žádná složka ani evidovaný worktree nechybí" \
    '[ -z "$(for n in $(ls "$w") mimo chybi; do echo "$v" | grep -qE "[ /]$n(:| \()" || echo "$n"; done)" ]'
  "$s" buildy >/dev/null
  over "bez --ano se nemaže" '[ "$(pocet_buildu)" = 16 ]'
  "$s" --ano >/dev/null 2>&1; over "--ano bez režimu odmítnuto" "[ $? -eq 2 ]"
  "$s" buildy --ano ../x >/dev/null 2>&1; over "cesta místo názvu odmítnuta" "[ $? -eq 2 ]"
  "$s" buildy --ano neni >/dev/null 2>&1; over "neexistující název odmítnut" "[ $? -eq 2 ]"
  "$s" buildy --ano "stary${NL}novy" >/dev/null 2>&1; over "název s novým řádkem odmítnut" "[ $? -eq 2 ]"
  "$s" worktrees --ano >/dev/null 2>&1; over "worktrees --ano bez názvů odmítnuto" "[ $? -eq 2 ]"
  for n in 1.5 0 -1 abc 03 99999; do
    DNI="$n" "$s" buildy --ano >/dev/null 2>&1; over "DNI=$n odmítnuto" "[ $? -eq 2 ]"
  done

  printf '#!/bin/sh\nexit 1\n' > "$t/bin/find"; chmod +x "$t/bin/find"
  PATH="$t/bin:$PATH" "$s" buildy --ano >/dev/null 2>&1; rm "$t/bin/find"
  over "selhání find: vše zůstává" '[ "$(pocet_buildu)" = 16 ]'
  printf '#!/bin/sh\ncase "$*" in *logs/HEAD*) exit 1 ;; esac\nexec /usr/bin/find "$@"\n' > "$t/bin/find"; chmod +x "$t/bin/find"
  v="$(PATH="$t/bin:$PATH" "$s" 2>/dev/null)"; rm "$t/bin/find"
  over "selhání find při zjišťování stáří: zůstává" 'echo "$v" | grep -q "^ponechat   stary: nejde zjistit poslední změnu"'
  printf '#!/bin/sh\nexit 0\n' > "$t/bin/lsof"; chmod +x "$t/bin/lsof"
  PATH="$t/bin:$PATH" "$s" buildy --ano >/dev/null 2>&1; rm "$t/bin/lsof"
  over "prázdný lsof: vše zůstává" '[ "$(pocet_buildu)" = 16 ]'
  over "předchozí případy nic nesmazaly" '[ "$(pocet_buildu)" = 16 ] && [ -d "$w/stary" ]'

  # du běží mezi první kontrolou a mazáním: napodobí session, která se spustí právě tehdy
  printf '#!/bin/sh\ngit -C "%s" worktree lock .claude/worktrees/zavod 2>/dev/null\nexec /usr/bin/du "$@"\n' "$t/repo" > "$t/bin/du"; chmod +x "$t/bin/du"
  v="$(PATH="$t/bin:$PATH" "$s" buildy --ano zavod)"; rm "$t/bin/du"
  over "zámek vzniklý těsně před mazáním" '[ "$(pocet_buildu)" = 16 ] && echo "$v" | grep -q "^ponechat   zavod: zamčený"'
  git -C "$t/repo" worktree unlock .claude/worktrees/zavod

  "$s" buildy --ano navic zamceny proces cerstvy odkaz verzovany >/dev/null
  over "vyjmenované: smazány jen povolené buildy" '[ ! -e "$w/navic/core/build" ] && [ ! -e "$w/odkaz/core/build" ] && [ "$(pocet_buildu)" = 14 ]'
  over "build za symbolickým odkazem zůstal" '[ -f "$t/venku/build/venku" ]'
  "$s" worktrees > "$t/vypis"
  over "výpis celých nabízí jen čisté" 'grep -q "worktrees --ano prazdny shodny sloucony stary zavod$" "$t/vypis"'
  over "odlišný local.properties: ponechat, bez výpisu obsahu" \
    'grep -q "^ponechat   odlisny: ignorované soubory navíc: $LP" "$t/vypis" && ! grep -q tajne "$t/vypis"'
  over "shodný local.properties neomlouvá jiný ignorovaný soubor" 'grep -q "^ponechat   navic: ignorované soubory navíc: local.properties $" "$t/vypis"'
  mv "$t/repo/$LP" "$t/lp"; v="$("$s" worktrees shodny 2>&1)"; mv "$t/lp" "$t/repo/$LP"
  over "local.properties chybí v hlavní kopii: ponechat" 'echo "$v" | grep -q "^ponechat   shodny: ignorované"'
  mv "$t/repo/$LP" "$t/lp"; ln -s "$w/shodny/$LP" "$t/repo/$LP"; v="$("$s" worktrees shodny 2>&1)"; rm "$t/repo/$LP"; mv "$t/lp" "$t/repo/$LP"
  over "local.properties v hlavní kopii je odkaz do worktree: ponechat" 'echo "$v" | grep -q "^ponechat   shodny: ignorované"'
  mv "$w/shodny/$LP" "$t/lp"; ln -s "$t/repo/$LP" "$w/shodny/$LP"; v="$("$s" worktrees shodny 2>&1)"; rm "$w/shodny/$LP"; mv "$t/lp" "$w/shodny/$LP"
  over "local.properties ve worktree je odkaz: ponechat" 'echo "$v" | grep -q "^ponechat   shodny: ignorované"'
  "$s" worktrees --ano $(ls "$w" | grep -vE '^(cizi|novy)$') >/dev/null
  over "celé odebrány jen čisté" '[ "$(ls "$w" | tr "\n" " ")" = "cerstvy cizi navic novy odkaz odlisny odpojeny proces verzovany zamceny zdroje zdrojenovy zmeneny " ] || { ls "$w"; false; }'
  over "podklad jen ve worktree zůstal" '[ -f "$w/zdrojenovy/docs/zdroje/muj" ]'
  over "větev odebraného zůstala" 'git -C "$t/repo" rev-parse -q --verify v/sloucony >/dev/null'
  "$s" buildy --ano >/dev/null
  over "buildy: zůstal nový, čerstvý, zamčený, s procesem a verzovaný" \
    '[ "$(cd "$w" && find . -path "*/core/build/b" | cut -d/ -f2 | sort | tr "\n" " ")" = "cerstvy novy proces verzovany zamceny " ]'
  over "zdrojáky a ignorované soubory zůstaly" '[ -f "$w/navic/local.properties" ] && [ -f "$w/odlisny/$LP" ] && [ -f "$t/repo/$LP" ] && [ -f "$w/zdroje/docs/zdroje/z" ] && [ "$(tail -1 "$w/zmeneny/core/k")" = x ] && [ -f "$t/repo/docs/zdroje/navic" ]'

  # Selhání mktemp: samotest musí skončit a v aktuální složce nic nesmazat
  printf '#!/bin/sh\nexit 1\n' > "$t/bin/mktemp"; chmod +x "$t/bin/mktemp"
  (cd "$t/repo" && PATH="$t/bin:$PATH" "$s" --samotest >/dev/null 2>&1); over "selhání mktemp: konec bez mazání" "[ $? -eq 1 ] && [ -f '$t/repo/core/k' ]"
  printf '#!/bin/sh\necho\n' > "$t/bin/mktemp"
  (cd "$t/repo" && PATH="$t/bin:$PATH" "$s" --samotest >/dev/null 2>&1); over "prázdný výstup mktemp: konec bez mazání" "[ $? -eq 1 ] && [ -f '$t/repo/core/k' ]"
  printf '#!/bin/sh\nmkdir "%s/repo/vnitrni"; echo "%s/repo/vnitrni"\n' "$t" "$t" > "$t/bin/mktemp"
  (cd "$t/repo" && PATH="$t/bin:$PATH" "$s" --samotest >/dev/null 2>&1); over "dočasná složka uvnitř repa odmítnuta" "[ $? -eq 1 ] && [ -d '$t/repo/vnitrni' ]"

  kill "$p" 2>/dev/null; wait "$p" 2>/dev/null
  if [ -n "$t" ] && [ "$t" != / ] && [ -f "$t/.samotest-uklid" ]; then cd / && rm -rf -- "$t"; fi
  if [ $selhalo -eq 0 ]; then echo "samotest v pořádku"; else echo "samotest SELHAL"; return 1; fi
}

if [ "${1:-}" = --samotest ]; then samotest; else uklid "$@"; fi
