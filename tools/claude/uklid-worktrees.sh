#!/usr/bin/env bash
# Úklid worktrees v .claude/worktrees, aby nerostly na disku (docs/15, Pravidla a úskalí).
#
#   tools/claude/uklid-worktrees.sh                          výpis, nic nemaže
#   tools/claude/uklid-worktrees.sh buildy --ano             smaže build, .gradle, .kotlin a <modul>/build
#   tools/claude/uklid-worktrees.sh buildy --ano <název>…    jen uvedené worktrees (agent, jehož commity jsou převzaté)
#   tools/claude/uklid-worktrees.sh worktrees --ano          odebere celé worktrees; větve a commity zůstanou
#   tools/claude/uklid-worktrees.sh --samotest               ověří logiku na dočasném git repu
#
# Bez --ano se vždy jen vypisuje. Nepotřebný worktree = vzdálená větev už neexistuje (GitHub ji maže
# po sloučení PR; předem `git fetch --prune`), nebo se v něm DNI (výchozí 3) dní nic nezměnilo.
# U vyjmenovaných se tato podmínka nekontroluje.
# Nikdy nesahá na hlavní kopii, zamčený worktree (běžící session), worktree s běžícím procesem a s buildem
# mladším než hodina. Celý worktree neodebere s necommitnutými, nesledovanými nebo neznámými ignorovanými
# soubory, bez větve, ani když se jeho docs/zdroje liší od hlavní kopie (obsah se jen porovná, nevypisuje).
set -u
export LC_ALL=C GIT_OPTIONAL_LOCKS=0
DNI="${DNI:-3}"

# Složky s buildem (bez symbolických odkazů).
slozky() {
  local p
  for p in "$1"/build "$1"/.gradle "$1"/.kotlin "$1"/*/build; do
    if [ -d "$p" ] && [ ! -L "$p" ]; then printf '%s\n' "$p"; fi
  done
}

# Důvod, proč na worktree nesahat; prázdný výstup = v pořádku.
zabrana() {
  local w="$1" s
  if [ -L "$w" ] || [ "$(git -C "$w" rev-parse --show-toplevel 2>/dev/null)" != "$w" ]; then echo "není to worktree"; return; fi
  if git -C "$HLAVNI" worktree list --porcelain | awk -v w="$w" '/^worktree /{a=(substr($0,10)==w)} a&&/^locked/{n=1} END{exit !n}'; then
    echo "zamčený (běžící session)"; return
  fi
  if lsof -a -d cwd -F n 2>/dev/null | sed -n 's/^n//p' | awk -v w="$w" '$0==w || index($0, w "/")==1 {n=1} END{exit !n}'; then
    echo "běží v něm proces"; return
  fi
  while IFS= read -r s; do
    if [ -n "$s" ] && [ -n "$(find "$s" -mmin -60 -print -quit)" ]; then echo "build mladší než hodina"; return; fi
  done <<< "$(slozky "$w")"
}

# Proč je worktree nepotřebný; prázdný výstup = ještě se používá.
nepotrebny() {
  local w="$1" vetev="$2"
  if [ "$(git -C "$w" for-each-ref --format='%(upstream:track)' "refs/heads/$vetev")" = "[gone]" ]; then
    echo "sloučeno, vzdálená větev smazaná"; return
  fi
  if [ -z "$(find "$w" "$(git -C "$w" rev-parse --absolute-git-dir)/logs/HEAD" -type f -mmin "-$((DNI * 1440))" -print -quit 2>/dev/null)" ]; then
    echo "$DNI dny beze změny"
  fi
}

# Důvod, proč neodebírat celý worktree.
obsah() {
  local w="$1" s jine
  if ! git -C "$w" symbolic-ref -q HEAD >/dev/null; then echo "není na větvi"; return; fi
  if ! s="$(git -C "$w" status --porcelain --ignored=matching)"; then echo "git status selhal"; return; fi
  if printf '%s\n' "$s" | grep -v '^!!' | grep -q .; then echo "necommitnuté nebo nesledované soubory"; return; fi
  jine="$(printf '%s\n' "$s" | sed -n 's/^!! //p' \
    | grep -vE '^(([^/]+/)?build/|\.gradle/|\.kotlin/|\.venv/|docs/zdroje/|(.*/)?\.DS_Store|(.*/)?__pycache__/)$' | head -3 | tr '\n' ' ')"
  if [ -n "$jine" ]; then echo "ignorované soubory navíc: $jine"; return; fi
  if [ -e "$w/docs/zdroje" ] \
    && diff -rq -x .DS_Store "$HLAVNI/docs/zdroje" "$w/docs/zdroje" 2>&1 | grep -qvF "Only in $HLAVNI/"; then
    echo "docs/zdroje se liší od hlavní kopie"
  fi
}

uklid() {
  local rezim=vypis ano=0 jen="" a w n vetev duvod d mb s celkem=0 pocet=0 chyby=0
  for a in "$@"; do
    case "$a" in
      buildy|worktrees) rezim="$a" ;;
      --ano) ano=1 ;;
      -*|*/*|.*|"") echo "uklid-worktrees: neznámý parametr: $a" >&2; return 2 ;;
      *) jen="$jen$a"$'\n' ;;
    esac
  done
  if [ "$rezim" = vypis ] && [ $ano -eq 1 ]; then echo "uklid-worktrees: k --ano patří buildy nebo worktrees" >&2; return 2; fi

  HLAVNI="$(git worktree list --porcelain | sed -n '1s/^worktree //p')"
  [ -n "$HLAVNI" ] && [ -d "$HLAVNI/.claude/worktrees" ] || { echo "uklid-worktrees: nenašel jsem .claude/worktrees" >&2; return 1; }
  while IFS= read -r a; do
    if [ -n "$a" ] && [ ! -d "$HLAVNI/.claude/worktrees/$a" ]; then echo "uklid-worktrees: worktree $a neexistuje" >&2; return 2; fi
  done <<< "$jen"

  for w in "$HLAVNI"/.claude/worktrees/*; do
    [ -d "$w" ] || continue
    n="$(basename "$w")"
    if [ -n "$jen" ] && ! printf '%s' "$jen" | grep -qxF -- "$n"; then continue; fi
    d="$(zabrana "$w")"
    if [ -n "$d" ]; then echo "ponechat   $n: $d"; continue; fi
    vetev="$(git -C "$w" symbolic-ref --short -q HEAD || echo -)"
    if [ -n "$jen" ]; then duvod="vyjmenovaný"; else duvod="$(nepotrebny "$w" "$vetev")"; fi
    if [ -z "$duvod" ]; then echo "ponechat   $n: nedávno používaný"; continue; fi
    d="$([ "$rezim" = buildy ] || obsah "$w")"
    if [ "$rezim" = worktrees ]; then
      if [ -n "$d" ]; then echo "ponechat   $n: $d"; continue; fi
      mb="$(du -sm "$w" | awk '{print $1}')"
    else
      s="$(slozky "$w")"
      if [ -z "$s" ]; then
        if [ "$rezim" = vypis ] && [ -z "$d" ]; then echo "bez buildu $n ($duvod), jde odebrat celý"; fi
        continue
      fi
      mb="$(printf '%s\n' "$s" | tr '\n' '\0' | xargs -0 du -sm | awk '{s+=$1} END{print s+0}')"
    fi
    if [ $ano -eq 1 ]; then
      if [ "$rezim" = buildy ]; then
        printf '%s\n' "$s" | tr '\n' '\0' | xargs -0 rm -rf --
      else
        git -C "$HLAVNI" worktree remove "$w"   # bez --force: git sám odmítne neuložené změny
      fi || { echo "CHYBA      $n"; chyby=$((chyby + 1)); continue; }
      a="smazáno   "
    else
      a="ke smazání"
    fi
    printf '%s %s: %d MB (%s)%s\n' "$a" "$n" "$mb" "$duvod" "$([ "$rezim" = vypis ] && [ -n "$d" ] && echo "; jen build, $d")"
    celkem=$((celkem + mb)); pocet=$((pocet + 1))
  done
  echo "celkem: $pocet worktrees, $celkem MB; volno na disku: $(df -Pk "$HLAVNI" | awk 'NR==2{print int($4/1048576)}') GB"
  if [ $ano -eq 0 ]; then echo "Jen výpis, nic se nesmazalo (smazání: buildy --ano nebo worktrees --ano)."; fi
  [ $chyby -eq 0 ]
}

samotest() {
  local t skript w n p vystup selhalo=0
  skript="$(cd "$(dirname "$0")" && pwd -P)/$(basename "$0")"
  t="$(cd "$(mktemp -d)" && pwd -P)" || return 1
  over() { if eval "$2"; then echo "ok    $1"; else echo "CHYBA $1"; selhalo=1; fi; }
  mkdir "$t/repo"
  cd "$t/repo" || return 1
  git init -q -b main; git config user.name test; git config user.email test@example.invalid; git config commit.gpgsign false
  printf 'build/\n.gradle/\n.kotlin/\n.venv/\n/docs/zdroje/\n/.claude/worktrees/\nlocal.properties\n' > .gitignore
  mkdir -p core docs; echo k > core/k; echo d > docs/d; git add .; git commit -qm a
  mkdir docs/zdroje; echo z > docs/zdroje/z; echo n > docs/zdroje/navic
  for n in sloucony stary novy zmeneny navic zdroje cerstvy zamceny odpojeny proces; do
    w=".claude/worktrees/$n"; git worktree add -q -b "v/$n" "$w"
    mkdir -p "$w/core/build" "$w/docs/zdroje"; echo b > "$w/core/build/b"; echo z > "$w/docs/zdroje/z"
  done
  cd .claude/worktrees || return 1
  echo x >> zmeneny/core/k; echo x > navic/local.properties; echo jine > zdroje/docs/zdroje/z; git -C odpojeny checkout -q --detach
  git -C sloucony commit -q --allow-empty -m pr
  git config branch.v/sloucony.remote .; git config branch.v/sloucony.merge refs/heads/smazana
  find . -exec touch -t 202001010000 {} +
  find ../../.git/worktrees -name HEAD -path '*logs*' -exec touch -t 202001010000 {} +
  touch novy/core/k sloucony/core/k cerstvy/core/build/b   # novy a sloucony: zdrojáky z dneška, build starý
  git worktree lock zamceny
  (cd proces && exec sleep 120) & p=$!
  cd "$t/repo" || return 1

  vystup="$("$skript")"
  over "výpis nic nemaže" '[ "$(find .claude/worktrees -name b | wc -l)" -eq 10 ]'
  over "výpis: sloučený PR" 'printf "%s" "$vystup" | grep -q "ke smazání sloucony: .*sloučeno"'
  over "výpis: nedávno používaný zůstává" 'printf "%s" "$vystup" | grep -q "ponechat   novy: nedávno"'
  "$skript" buildy >/dev/null
  over "bez --ano se nemaže" '[ "$(find .claude/worktrees -name b | wc -l)" -eq 10 ]'
  "$skript" --ano >/dev/null 2>&1; over "--ano bez režimu odmítnuto" "[ $? -eq 2 ]"
  "$skript" buildy --ano ../x >/dev/null 2>&1; over "cesta místo názvu odmítnuta" "[ $? -eq 2 ]"
  "$skript" buildy --ano neni >/dev/null 2>&1; over "neexistující název odmítnut" "[ $? -eq 2 ]"
  "$skript" buildy --ano navic zamceny proces cerstvy >/dev/null
  over "vyjmenovaný: smazán jen povolený build" '[ ! -e .claude/worktrees/navic/core/build ] && [ "$(find .claude/worktrees -name b | wc -l)" -eq 9 ]'
  "$skript" worktrees --ano >/dev/null
  over "celé odebrány jen čisté" '[ "$(ls .claude/worktrees | tr "\n" " ")" = "cerstvy navic novy odpojeny proces zamceny zdroje zmeneny " ]'
  over "větev odebraného zůstala" 'git rev-parse -q --verify v/sloucony >/dev/null'
  "$skript" buildy --ano >/dev/null
  over "buildy: zůstal nový, čerstvý, zamčený a s procesem" \
    '[ "$(find .claude/worktrees -name b | cut -d/ -f3 | sort | tr "\n" " ")" = "cerstvy novy proces zamceny " ]'
  over "zdrojáky a ignorované soubory zůstaly" '[ -f .claude/worktrees/navic/local.properties ] && [ -f .claude/worktrees/zdroje/docs/zdroje/z ] && [ "$(tail -1 .claude/worktrees/zmeneny/core/k)" = x ] && [ -f docs/zdroje/navic ]'
  kill "$p" 2>/dev/null
  cd / && rm -rf -- "$t"
  if [ $selhalo -eq 0 ]; then echo "samotest v pořádku"; else echo "samotest SELHAL"; return 1; fi
}

if [ "${1:-}" = --samotest ]; then samotest; else uklid "$@"; fi
