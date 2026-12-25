#!/usr/bin/env bash
# Úklid worktrees v .claude/worktrees a souborů sessions v /tmp, aby nerostly na disku (docs/15, Pravidla a úskalí).
#
#   tools/claude/uklid-worktrees.sh                            výpis, nic nemaže (na konci souhrn režimu tmp)
#   tools/claude/uklid-worktrees.sh buildy [--ano] [<název>…]  build (i build/xcode-dd), .gradle, .kotlin a <modul>/build
#   tools/claude/uklid-worktrees.sh worktrees                  výpis celých worktrees k odebrání
#   tools/claude/uklid-worktrees.sh worktrees --ano <název>…   odebere jen vyjmenované i s /tmp/pokladna/<název>;
#                                                              větve a commity zůstanou
#   tools/claude/uklid-worktrees.sh tmp [--ano]                soubory sessions v /tmp (viz níže)
#   tools/claude/uklid-worktrees.sh --samotest                 ověří logiku na dočasném git repu a dočasném /tmp
#
# Režim tmp maže jen: /tmp/pokladna/<x> bez worktree .claude/worktrees/<x> (kromě rizeni = řídicí session) po
# DNI_UKOL (výchozí 14) dnech beze změny; v kořeni /tmp soubory zadani-*.md, pr-*-body*.md, postup-*.md a složky
# *-dd s info.plist a Build/ (Xcode DerivedData) po DNI dnech beze změny; /tmp/android-<uživatel>/emulator-*
# (ne emu-crash-*.db) jen bez běžícího qemu-system a po hodině beze změny. Vždy ponechá: cizí vlastník (i uvnitř
# složky), symbolický odkaz (ani nadřazený), název mimo tisknutelné ASCII, cokoli otevřeného procesem nebo s jeho
# pracovní složkou (lsof), cokoli, co nejde zkontrolovat. /tmp se bere jako /private/tmp bez sledování odkazů;
# vypisují se jen názvy, ne obsah.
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
DNI_UKOL="${DNI_UKOL:-14}"   # tmp: /tmp/pokladna/<x> bez worktree (zadání může čekat na spuštění session)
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

# --- Režim tmp ---
TMP_KOREN="${TMP_KOREN:-/private/tmp}"   # jiný kořen jen v samotestu (vedle něj značka .samotest-uklid)
TMP_P=(); TMP_M=(); TMP_E=(); TMP_D=()   # kandidáti: cesta, minimální stáří v minutách, emulátor (emu), důvod
OTEVRENE=""; OTEVRENE_OK=0               # cesty pod kořenem otevřené procesy nebo jejich pracovní složky
TICHO=0                                  # 1 = jen souhrn (výchozí výpis)

# Zapisovatelné pro skupinu nebo ostatní; když find selže, bere se jako ano.
cizi_zapis() {
  local s
  s="$(find "$1" -maxdepth 0 \( -perm -0020 -o -perm -0002 \) -print)" || return 0
  [ -n "$s" ]
}

# Kořen musí být skutečná složka bez odkazu na cestě; zápis pro ostatní jen se sticky bitem (jako /tmp).
tmp_koren() {
  local k="$TMP_KOREN" s
  if [ "$k" != /private/tmp ] && [ ! -f "${k%/*}/.samotest-uklid" ]; then chyba "TMP_KOREN se smí změnit jen v samotestu"; return 2; fi
  if [ ! -d "$k" ] || [ -L "$k" ] || [ "$(cd "$k" 2>/dev/null && pwd -P)" != "$k" ]; then chyba "$k není skutečná složka"; return 1; fi
  if cizi_zapis "$k" && { ! s="$(find "$k" -maxdepth 0 -perm -1000 -print)" || [ -z "$s" ]; }; then
    chyba "do $k mohou zapisovat ostatní a nemá sticky bit"; return 1
  fi
}

# Otevřené soubory a pracovní složky všech viditelných procesů pod kořenem; bez -n -P by lsof překládal adresy.
nacti_otevrene() {
  local s
  OTEVRENE=""; OTEVRENE_OK=0
  s="$(lsof -n -P -F pn 2>/dev/null)"   # nenulový kód vrací i při nečitelných cizích procesech
  printf '%s\n' "$s" | grep -qx "p$$" || return 0   # musí vidět aspoň tento skript
  OTEVRENE="$(printf '%s\n' "$s" | K="n$TMP_KOREN/" awk 'index($0, ENVIRON["K"])==1 {print substr($0, 2)}')"
  OTEVRENE_OK=1
}

# Vrací 0 (a DUVOD), když běží emulátor nebo to nejde zjistit.
bezi_emulator() {
  local s
  if ! s="$(ps -axo pid=,comm= 2>/dev/null)" || ! printf '%s\n' "$s" | P="$$" awk '$1==ENVIRON["P"] {n=1} END{exit !n}'; then
    DUVOD="nejde zjistit běžící procesy (ps)"; return 0
  fi
  if printf '%s\n' "$s" | grep -q 'qemu-system'; then DUVOD="běží emulátor (qemu-system)"; return 0; fi
  return 1
}

# Proč na položku v /tmp nesahat; prázdný DUVOD = v pořádku. $2 = minimální stáří v minutách, $3 = emu.
zabrana_tmp() {
  local p="$1" min="$2" s
  DUVOD=""
  if [ -L "$p" ]; then DUVOD="je to symbolický odkaz"; return; fi
  if [ ! -f "$p" ] && [ ! -d "$p" ]; then DUVOD="není to soubor ani složka"; return; fi
  if [ ! -O "$p" ]; then DUVOD="patří jinému uživateli"; return; fi
  if [ $OTEVRENE_OK -ne 1 ]; then DUVOD="nejde zjistit otevřené soubory (lsof)"; return; fi
  if printf '%s\n' "$OTEVRENE" | W="$p" awk '$0==ENVIRON["W"] || index($0, ENVIRON["W"] "/")==1 {n=1} END{exit !n}'; then
    DUVOD="používá ho proces (otevřený soubor nebo pracovní složka)"; return
  fi
  if ! s="$(find "$p" ! -user "$(id -u)" -print -quit)" || [ -n "$s" ]; then DUVOD="obsahuje cizí soubory nebo nejde prohledat"; return; fi
  if [ "$3" = emu ] && bezi_emulator; then return; fi
  if ! s="$(find "$p" -mmin "-$min" -print -quit)"; then DUVOD="nejde prohledat"; return; fi
  if [ -n "$s" ]; then
    if [ "$min" -ge 1440 ]; then DUVOD="změna za posledních $((min / 1440)) dní"; else DUVOD="změna za poslední hodinu"; fi
  fi
}

tmp_nazev() { printf '/tmp/%s' "${1#"$TMP_KOREN"/}"; }
# Název s řídicím znakem nebo mimo ASCII: lsof ho vypíše jako \xNN, kontrola otevřených by ho minula.
divny_nazev() { case "$1" in *[![:print:]]*) return 0 ;; esac; return 1; }
ma_worktree() { [ -e "$HLAVNI/.claude/worktrees/${1##*/}" ] || [ -L "$HLAVNI/.claude/worktrees/${1##*/}" ]; }
ponechat_tmp() { [ "$TICHO" = 1 ] || echo "ponechat   $(tmp_nazev "$1"): $2"; }
kandidat() { TMP_P+=("$1"); TMP_M+=("$2"); TMP_E+=("$3"); TMP_D+=("$4"); }
velikost() { awk -v k="$1" 'BEGIN{ if (k < 1024) printf "%d kB", k; else printf "%d MB", (k + 512) / 1024 }'; }

# Složka v kořeni, ve které se maže (pokladna, android-<uživatel>): vlastní, bez odkazu, bez cizího zápisu.
slozka_tmp() {
  if [ -L "$1" ]; then ponechat_tmp "$1" "je to symbolický odkaz"; return 1; fi
  [ -d "$1" ] || return 1
  if [ ! -O "$1" ] || cizi_zapis "$1"; then ponechat_tmp "$1" "patří jinému uživateli nebo do ní mohou zapisovat ostatní"; return 1; fi
}

# Naplní TMP_* kandidáty; co do rozsahu patří, ale je to něco jiného, rovnou vypíše jako ponechat.
sber_tmp() {
  local k="$TMP_KOREN" p n d dni=$((DNI * 1440))
  TMP_P=(); TMP_M=(); TMP_E=(); TMP_D=()
  # Složky úkolů /tmp/pokladna/<oblast> bez worktree; rizeni = řídicí session v hlavní kopii (worktree nemá)
  if slozka_tmp "$k/pokladna"; then
    for p in "$k"/pokladna/* "$k"/pokladna/.[!.]*; do
      [ -e "$p" ] || [ -L "$p" ] || continue
      n="${p##*/}"
      if divny_nazev "$n"; then ponechat_tmp "$k/pokladna/$(printf '%q' "$n")" "název mimo tisknutelné ASCII"; continue; fi
      if [ "$n" = rizeni ]; then ponechat_tmp "$p" "složka řídicí session"; continue; fi
      if ma_worktree "$p"; then ponechat_tmp "$p" "worktree existuje"; continue; fi
      kandidat "$p" "$((DNI_UKOL * 1440))" "" "worktree neexistuje"
    done
  fi
  # Volně ležící soubory sessions a DerivedData; jen přesné vzory
  for p in "$k"/zadani-*.md "$k"/pr-*-body*.md "$k"/postup-*.md "$k"/*-dd; do
    [ -e "$p" ] || [ -L "$p" ] || continue
    n="${p##*/}"
    if divny_nazev "$n"; then ponechat_tmp "$k/$(printf '%q' "$n")" "název mimo tisknutelné ASCII"; continue; fi
    case "$n" in
      *-dd)
        if [ -L "$p" ] || [ ! -d "$p" ] || [ -L "$p/info.plist" ] || [ ! -f "$p/info.plist" ] || [ -L "$p/Build" ] || [ ! -d "$p/Build" ]; then
          ponechat_tmp "$p" "není to Xcode DerivedData"; continue
        fi
        kandidat "$p" "$dni" "" "Xcode DerivedData" ;;
      *)
        if [ -L "$p" ] || [ ! -f "$p" ]; then ponechat_tmp "$p" "není to běžný soubor"; continue; fi
        kandidat "$p" "$dni" "" "soubor session" ;;
    esac
  done
  # Dočasné soubory emulátoru z běhů -read-only; emu-crash-*.db zůstávají
  d="$k/android-$(id -un)"
  if slozka_tmp "$d"; then
    for p in "$d"/emulator-*; do
      [ -e "$p" ] || [ -L "$p" ] || continue
      if divny_nazev "${p##*/}"; then ponechat_tmp "$d/$(printf '%q' "${p##*/}")" "název mimo tisknutelné ASCII"; continue; fi
      kandidat "$p" 60 emu "dočasný soubor emulátoru"
    done
  fi
}

# Režim tmp; $1 = 1 maže, $2 = 1 jen souhrn.
uklid_tmp() {
  local ano="$1" i=0 p kb celkem=0 pocet=0 chyby=0 a
  TICHO="$2"
  tmp_koren || return
  sber_tmp
  nacti_otevrene
  while [ $i -lt ${#TMP_P[@]} ]; do
    p="${TMP_P[$i]}"; i=$((i + 1))
    zabrana_tmp "$p" "${TMP_M[$((i - 1))]}" "${TMP_E[$((i - 1))]}"
    if [ -n "$DUVOD" ]; then ponechat_tmp "$p" "$DUVOD"; continue; fi
    kb="$(du -sk "$p" | awk '{print $1+0}')"
    a="ke smazání"
    if [ "$ano" = 1 ]; then
      # Znovu těsně před mazáním: mezitím mohl soubor někdo otevřít nebo změnit.
      nacti_otevrene; zabrana_tmp "$p" "${TMP_M[$((i - 1))]}" "${TMP_E[$((i - 1))]}"
      if [ -z "$DUVOD" ] && [ "${p%/*}" = "$TMP_KOREN/pokladna" ] && ma_worktree "$p"; then DUVOD="worktree existuje"; fi
      if [ -n "$DUVOD" ]; then ponechat_tmp "$p" "$DUVOD"; continue; fi
      rm -rf -- "$p" || { echo "CHYBA      $(tmp_nazev "$p")"; chyby=$((chyby + 1)); continue; }
      a="smazáno   "
    fi
    [ "$TICHO" = 1 ] || echo "$a $(tmp_nazev "$p"): $(velikost "$kb") (${TMP_D[$((i - 1))]})"
    celkem=$((celkem + kb)); pocet=$((pocet + 1))
  done
  if [ "$TICHO" = 1 ]; then
    echo "tmp: $pocet položek ke smazání, $(velikost "$celkem") (podrobně: tools/claude/uklid-worktrees.sh tmp)"
  else
    echo "celkem v /tmp: $pocet položek, $(velikost "$celkem"); volno na disku: $(df -Pk "$TMP_KOREN" | awk 'NR==2{print int($4/1048576)}') GB"
    if [ "$ano" != 1 ]; then echo "Jen výpis, nic se nesmazalo."; fi
  fi
  [ $chyby -eq 0 ]
}

# Po odebrání worktree smaže i /tmp/pokladna/<název> se stejnými pojistkami (stáří aspoň hodina).
smaz_oblast() {
  local p="$TMP_KOREN/pokladna/$1"
  TICHO=0
  [ -e "$p" ] || [ -L "$p" ] || return 0
  if ! tmp_koren 2>/dev/null || ! slozka_tmp "$TMP_KOREN/pokladna"; then echo "ponechat   $(tmp_nazev "$p"): nejde ověřit /tmp/pokladna"; return 0; fi
  nacti_otevrene; zabrana_tmp "$p" 60 ""
  if [ -n "$DUVOD" ]; then echo "ponechat   $(tmp_nazev "$p"): $DUVOD"; return 0; fi
  rm -rf -- "$p" || { echo "CHYBA      $(tmp_nazev "$p")"; return 1; }
  echo "smazáno    $(tmp_nazev "$p")"
}

uklid() {
  local rezim=vypis ano=0 jen="" a w n vetev duvod pozn mb celkem=0 pocet=0 chyby=0 vyber=""
  case "$DNI" in ""|*[!0-9]*|0*|?????*) chyba "DNI musí být celé číslo 1 až 9999"; return 2 ;; esac
  case "$DNI_UKOL" in ""|*[!0-9]*|0*|?????*) chyba "DNI_UKOL musí být celé číslo 1 až 9999"; return 2 ;; esac
  for a in "$@"; do
    case "$a" in
      buildy|worktrees|tmp)
        if [ "$rezim" != vypis ] && [ "$rezim" != "$a" ]; then chyba "jen jeden režim: buildy, worktrees nebo tmp"; return 2; fi
        rezim="$a" ;;
      --ano) ano=1 ;;
      -*|*/*|.*|""|*"$NL"*) chyba "neplatný parametr nebo název: $(printf '%q' "$a")"; return 2 ;;
      *) jen="$jen$a$NL" ;;
    esac
  done
  if [ $ano -eq 1 ] && [ "$rezim" = vypis ]; then chyba "k --ano patří buildy, worktrees nebo tmp"; return 2; fi
  if [ "$rezim" = tmp ] && [ -n "$jen" ]; then chyba "režim tmp nebere názvy"; return 2; fi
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
  if [ "$rezim" = tmp ]; then uklid_tmp "$ano" 0; return; fi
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
        # bez --force: git sám odmítne neuložené změny; pak i složka úkolu v /tmp
        git -C "$HLAVNI" worktree remove "$w" && { smaz_oblast "$n" || chyby=$((chyby + 1)); }
      elif [ ${#SLOZKY[@]} -gt 0 ]; then
        rm -rf -- "${SLOZKY[@]}"
      fi || { echo "CHYBA      $n"; chyby=$((chyby + 1)); continue; }
      a="smazáno   "
    fi
    if [ "$rezim" = worktrees ] && [ $ano -eq 0 ] && { [ -e "$TMP_KOREN/pokladna/$n" ] || [ -L "$TMP_KOREN/pokladna/$n" ]; }; then
      duvod="$duvod; i /tmp/pokladna/$n"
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
  if [ "$rezim" = vypis ]; then uklid_tmp 0 1 || echo "tmp: nejde zkontrolovat"; fi
  if [ $ano -eq 0 ]; then
    echo "Jen výpis, nic se nesmazalo."
    if [ "$rezim" = worktrees ] && [ $pocet -gt 0 ]; then echo "Po odsouhlasení: tools/claude/uklid-worktrees.sh worktrees --ano$vyber"; fi
  fi
  [ $chyby -eq 0 ]
}

samotest() {
  local puvodni t s w n p v k e c p2 p3 selhalo=0
  puvodni="$(cd "$(dirname "$0")" && pwd -P)/${0##*/}" || return 1
  t="$(mktemp -d)" && [ -n "$t" ] && t="$(cd "$t" && pwd -P)" || { chyba "nejde vytvořit dočasnou složku"; return 1; }
  if [ "$t" = / ] || [ "$t" = "$HOME" ] || [ -n "$(ls -A "$t")" ] || git -C "$t" rev-parse --git-dir >/dev/null 2>&1; then
    chyba "dočasná složka $t není prázdná nebo leží uvnitř repa"; return 1
  fi
  : > "$t/.samotest-uklid" || return 1
  k="$t/tmp"; e="$k/android-$(id -un)"
  mkdir "$k" && export TMP_KOREN="$k" || return 1   # skutečného /tmp se samotest nedotkne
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

  # Dočasný /tmp: složky úkolů, soubory sessions (i cizí vzory), DerivedData, odkazy, emulátor
  mkdir -p "$k/pokladna/stary" "$k/pokladna/novy" "$k/pokladna/sirotek/pod" "$k/pokladna/sirotek-novy" "$k/stary-dd/Build" \
    "$k/cwd-dd/Build" "$k/spatny-dd/Build" "$k/zadani-adresar.md" "$e/emulator-adr" "$t/bez-emu" "$t/s-emu" \
    "$k/pokladna/rizeni" "$k/pokladna/pet-dni" || return 1
  for n in pokladna/stary/zadani.md pokladna/novy/zadani.md pokladna/sirotek/pod/pr-body.md pokladna/sirotek-novy/zadani.md \
      pokladna/rizeni/x pokladna/pet-dni/zadani.md zadani-úklid.md \
      zadani-stare.md zadani-nove.md pr-x-body.md pr-y-body-2.md postup-z.md postup-otevreny.md jiny-vzor.md zadani-x.txt \
      xpr-x-body.md stary-dd/info.plist cwd-dd/info.plist "${e##*/}/emulator-a.qcow2" "${e##*/}/emulator-novy.qcow2" \
      "${e##*/}/emu-crash-1.db" "${e##*/}/emulator-adr/x"; do
    echo x > "$k/$n" || return 1
  done
  ln -s "$t/venku" "$k/pokladna/odkazem"; ln -s "$t/venku/build/venku" "$k/zadani-odkaz.md"; ln -s "$t/venku" "$k/odkaz-dd"
  find "$k" -exec touch -h -t 202001010000 {} +
  touch "$k/zadani-nove.md" "$k/pokladna/sirotek-novy/zadani.md" "$e/emulator-novy.qcow2"
  touch -t "$(date -v-5d +%Y%m%d%H%M)" "$k/pokladna/pet-dni/zadani.md"   # starší než DNI, mladší než DNI_UKOL
  sleep 300 < "$k/postup-otevreny.md" & p2=$!
  (cd "$k/cwd-dd/Build" && exec sleep 300) & p3=$!
  printf '#!/bin/sh\n/bin/ps "$@" | grep -v qemu-system\n' > "$t/bez-emu/ps"
  printf '#!/bin/sh\n/bin/ps "$@"; echo "99999 /opt/qemu-system-aarch64-headless"\n' > "$t/s-emu/ps"
  chmod +x "$t/bez-emu/ps" "$t/s-emu/ps"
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
  # Režim tmp nad dočasným /tmp
  pocet_tmp() { find "$k" | wc -l | tr -d ' '; }
  c="$(pocet_tmp)"
  v="$(PATH="$t/bez-emu:$PATH" "$s" tmp)"
  over "tmp: výpis nic nemaže" '[ "$(pocet_tmp)" = "$c" ]'
  over "tmp: výpis nabízí právě kandidáty" '[ "$(echo "$v" | sed -n "s/^ke smazání \([^:]*\):.*/\1/p" | tr "\n" " ")" = "/tmp/pokladna/sirotek /tmp/zadani-stare.md /tmp/pr-x-body.md /tmp/pr-y-body-2.md /tmp/postup-z.md /tmp/stary-dd /tmp/${e##*/}/emulator-a.qcow2 /tmp/${e##*/}/emulator-adr " ] || { echo "$v"; false; }'
  over "tmp: důvody ponechání" 'echo "$v" | grep -q "^ponechat   /tmp/pokladna/novy: worktree existuje" && echo "$v" | grep -q "^ponechat   /tmp/pokladna/sirotek-novy: změna" \
    && echo "$v" | grep -q "^ponechat   /tmp/pokladna/odkazem: je to symbolický odkaz" && echo "$v" | grep -q "^ponechat   /tmp/zadani-odkaz.md: není to běžný" \
    && echo "$v" | grep -q "^ponechat   /tmp/postup-otevreny.md: používá ho proces" && echo "$v" | grep -q "^ponechat   /tmp/cwd-dd: používá ho proces" \
    && echo "$v" | grep -q "^ponechat   /tmp/spatny-dd: není to Xcode" && echo "$v" | grep -q "^ponechat   /tmp/odkaz-dd: není to Xcode" \
    && echo "$v" | grep -q "^ponechat   /tmp/zadani-adresar.md: není to běžný" && echo "$v" | grep -q "^ponechat   /tmp/${e##*/}/emulator-novy.qcow2: změna za poslední hodinu"'
  over "tmp: cizí vzory a emu-crash se nevypisují" '! echo "$v" | grep -qE "jiny-vzor|zadani-x.txt|xpr-x|emu-crash|^x$"'
  v="$(PATH="$t/bez-emu:$PATH" "$s")"
  over "výchozí výpis: souhrn tmp" 'echo "$v" | grep -q "^tmp: 8 položek ke smazání, [0-9]* kB"'
  "$s" tmp jmeno >/dev/null 2>&1; over "tmp s názvem odmítnut" "[ $? -eq 2 ]"
  "$s" tmp buildy >/dev/null 2>&1; over "dva režimy odmítnuty" "[ $? -eq 2 ]"
  TMP_KOREN="$k/pokladna" "$s" tmp >/dev/null 2>&1; over "TMP_KOREN mimo samotest odmítnut" "[ $? -eq 2 ]"
  ln -s "$k" "$t/tmp-odkaz"; TMP_KOREN="$t/tmp-odkaz" "$s" tmp --ano >/dev/null 2>&1
  over "kořen přes odkaz: odmítnuto" "[ $? -eq 1 ] && [ \"\$(pocet_tmp)\" = $c ]"
  mkdir "$t/tmp2"; ln -s "$k/pokladna" "$t/tmp2/pokladna"; v="$(TMP_KOREN="$t/tmp2" "$s" tmp --ano)"
  over "pokladna jako odkaz: nic smazáno" 'echo "$v" | grep -q "^ponechat   /tmp/pokladna: je to symbolický odkaz" && [ "$(pocet_tmp)" = "$c" ]'
  chmod 777 "$k"; TMP_KOREN="$k" "$s" tmp --ano >/dev/null 2>&1; over "kořen bez sticky bitu: odmítnuto" "[ $? -eq 1 ] && [ \"\$(pocet_tmp)\" = $c ]"; chmod 700 "$k"
  printf '#!/bin/sh\nexit 0\n' > "$t/bin/lsof"; chmod +x "$t/bin/lsof"
  PATH="$t/bin:$t/bez-emu:$PATH" "$s" tmp --ano >/dev/null 2>&1; rm "$t/bin/lsof"
  over "tmp: prázdný lsof: vše zůstává" '[ "$(pocet_tmp)" = "$c" ]'
  printf '#!/bin/sh\n[ "$1" = -u ] && { echo 12345; exit 0; }\nexec /usr/bin/id "$@"\n' > "$t/bin/id"; chmod +x "$t/bin/id"
  v="$(PATH="$t/bin:$t/bez-emu:$PATH" "$s" tmp --ano 2>&1)"; rm "$t/bin/id"
  over "tmp: cizí vlastník: vše zůstává" '[ "$(pocet_tmp)" = "$c" ] && echo "$v" | grep -q "^ponechat   /tmp/stary-dd: obsahuje cizí"'
  # du běží mezi první kontrolou a mazáním: změna souboru těsně před smazáním
  printf '#!/bin/sh\ntouch "%s/pr-y-body-2.md"; mkdir -p "%s/sirotek"\nexec /usr/bin/du "$@"\n' "$k" "$w" > "$t/bin/du"; chmod +x "$t/bin/du"
  v="$(PATH="$t/bin:$t/s-emu:$PATH" "$s" tmp --ano)"; rm "$t/bin/du"; rmdir "$w/sirotek"
  over "tmp --ano: worktree vzniklý těsně před mazáním" '[ -d "$k/pokladna/sirotek" ] && echo "$v" | grep -q "^ponechat   /tmp/pokladna/sirotek: worktree existuje"'
  over "tmp --ano: rizeni, DNI_UKOL a název mimo ASCII zůstaly" '[ -d "$k/pokladna/rizeni" ] && [ -d "$k/pokladna/pet-dni" ] && [ -f "$k/zadani-úklid.md" ] \
    && echo "$v" | grep -q "^ponechat   /tmp/pokladna/rizeni: složka řídicí session" && echo "$v" | grep -q "^ponechat   /tmp/.*: název mimo tisknutelné ASCII"'
  over "tmp --ano: smazáni jen kandidáti" '[ ! -e "$k/zadani-stare.md" ] && [ ! -e "$k/pr-x-body.md" ] && [ ! -e "$k/postup-z.md" ] && [ ! -e "$k/stary-dd" ] \
    && echo "$v" | grep -q "^smazáno    /tmp/stary-dd: "'
  over "tmp --ano: změna těsně před mazáním" '[ -f "$k/pr-y-body-2.md" ] && echo "$v" | grep -q "^ponechat   /tmp/pr-y-body-2.md: změna"'
  over "tmp --ano: běžící emulátor: emulator-* zůstávají" '[ -f "$e/emulator-a.qcow2" ] && [ -d "$e/emulator-adr" ] && echo "$v" | grep -q "emulator-a.qcow2: běží emulátor"'
  over "tmp --ano: ostatní zůstalo" '(for n in pokladna/stary pokladna/novy pokladna/sirotek-novy pokladna/odkazem zadani-nove.md postup-otevreny.md jiny-vzor.md \
    zadani-x.txt xpr-x-body.md zadani-adresar.md zadani-odkaz.md odkaz-dd cwd-dd/Build spatny-dd; do [ -e "$k/$n" ] || [ -L "$k/$n" ] || { echo "chybí $n"; exit 1; }; done) \
    && [ -f "$t/venku/build/venku" ]'
  printf '#!/bin/sh\nexit 1\n' > "$t/bin/ps"; chmod +x "$t/bin/ps"
  v="$(PATH="$t/bin:$PATH" "$s" tmp --ano)"; rm "$t/bin/ps"
  over "tmp --ano: selhání ps: emulator-* zůstávají" '[ -f "$e/emulator-a.qcow2" ] && echo "$v" | grep -q "emulator-a.qcow2: nejde zjistit běžící procesy"'
  PATH="$t/bez-emu:$PATH" "$s" tmp --ano >/dev/null
  over "tmp --ano bez emulátoru: smazány jen staré emulator-* a sirotek" '[ ! -e "$k/pokladna/sirotek" ] && [ ! -e "$e/emulator-a.qcow2" ] && [ ! -e "$e/emulator-adr" ] && [ -f "$e/emulator-novy.qcow2" ] && [ -f "$e/emu-crash-1.db" ]'

  "$s" worktrees > "$t/vypis"
  over "výpis celých: zmíní i složku úkolu" 'grep -q "^ke smazání stary: .*; i /tmp/pokladna/stary)" "$t/vypis"'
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
  v="$("$s" worktrees --ano $(ls "$w" | grep -vE '^(cizi|novy)$'))"
  over "s worktree odebrána i jeho složka úkolu" '[ ! -e "$k/pokladna/stary" ] && [ -d "$k/pokladna/novy" ] && echo "$v" | grep -q "^smazáno    /tmp/pokladna/stary$"'
  over "celé odebrány jen čisté" '[ "$(ls "$w" | tr "\n" " ")" = "cerstvy cizi navic novy odkaz odlisny odpojeny proces verzovany zamceny zdroje zdrojenovy zmeneny " ] || { ls "$w"; false; }'
  over "podklad jen ve worktree zůstal" '[ -f "$w/zdrojenovy/docs/zdroje/muj" ]'
  over "větev odebraného zůstala" 'git -C "$t/repo" rev-parse -q --verify v/sloucony >/dev/null'
  "$s" buildy --ano >/dev/null
  over "buildy: zůstal nový, čerstvý, zamčený, s procesem a verzovaný" \
    '[ "$(cd "$w" && find . -path "*/core/build/b" | cut -d/ -f2 | sort | tr "\n" " ")" = "cerstvy novy proces verzovany zamceny " ]'
  over "zdrojáky a ignorované soubory zůstaly" '[ -f "$w/navic/local.properties" ] && [ -f "$w/odlisny/$LP" ] && [ -f "$t/repo/$LP" ] && [ -f "$w/zdroje/docs/zdroje/z" ] && [ "$(tail -1 "$w/zmeneny/core/k")" = x ] && [ -f "$t/repo/docs/zdroje/navic" ]'

  # Xcode DerivedData ve worktree (build/xcode-dd) uklízí buildy, i s ochranou čerstvého buildu
  git -C "$t/repo" worktree add -q -b v/xcode "$w/xcode" && mkdir -p "$w/xcode/build/xcode-dd/Build/Products" || return 1
  echo x > "$w/xcode/build/xcode-dd/info.plist"; echo x > "$w/xcode/build/xcode-dd/Build/Products/a"
  v="$("$s" buildy --ano xcode)"
  over "build/xcode-dd mladší než hodina zůstává" '[ -f "$w/xcode/build/xcode-dd/info.plist" ] && echo "$v" | grep -q "^ponechat   xcode: build mladší než hodina"'
  find "$w/xcode/build" -exec touch -h -t 202001010000 {} +
  v="$("$s" buildy --ano xcode)"
  over "starý build/xcode-dd smazán" '[ ! -e "$w/xcode/build" ] && echo "$v" | grep -q "^smazáno    xcode: "'

  # Selhání mktemp: samotest musí skončit a v aktuální složce nic nesmazat
  printf '#!/bin/sh\nexit 1\n' > "$t/bin/mktemp"; chmod +x "$t/bin/mktemp"
  (cd "$t/repo" && PATH="$t/bin:$PATH" "$s" --samotest >/dev/null 2>&1); over "selhání mktemp: konec bez mazání" "[ $? -eq 1 ] && [ -f '$t/repo/core/k' ]"
  printf '#!/bin/sh\necho\n' > "$t/bin/mktemp"
  (cd "$t/repo" && PATH="$t/bin:$PATH" "$s" --samotest >/dev/null 2>&1); over "prázdný výstup mktemp: konec bez mazání" "[ $? -eq 1 ] && [ -f '$t/repo/core/k' ]"
  printf '#!/bin/sh\nmkdir "%s/repo/vnitrni"; echo "%s/repo/vnitrni"\n' "$t" "$t" > "$t/bin/mktemp"
  (cd "$t/repo" && PATH="$t/bin:$PATH" "$s" --samotest >/dev/null 2>&1); over "dočasná složka uvnitř repa odmítnuta" "[ $? -eq 1 ] && [ -d '$t/repo/vnitrni' ]"

  kill "$p" "$p2" "$p3" 2>/dev/null; wait "$p" "$p2" "$p3" 2>/dev/null
  if [ -n "$t" ] && [ "$t" != / ] && [ -f "$t/.samotest-uklid" ]; then cd / && rm -rf -- "$t"; fi
  if [ $selhalo -eq 0 ]; then echo "samotest v pořádku"; else echo "samotest SELHAL"; return 1; fi
}

if [ "${1:-}" = --samotest ]; then samotest; else uklid "$@"; fi
