# Sdílené kontroly pro hooky pre-commit a pre-push (načítá se přes `.`, není to hook).
# Bash 3.2 (macOS) i novější.

# zakazana_cesta CESTA
# Vrátí 1 a na stdout vypíše důvod, když cesta do gitu nepatří: tajemství a podklady FS
# (docs/zdroje/, .p12, keystore, hesla, .env) a soubory SQLite (*.db, -wal, -shm, -journal,
# snímky) – mimo snímky schématu SQLDelight pro ověření migrací. Jinak vrátí 0.
# Cesty čtou volající z gitu oddělené NUL (-z), tedy bez escapování; cesta začínající `"` znamená
# escapovaný výstup (core.quotePath, diakritika) nebo podezřelé jméno – odmítne se (fail-closed).
zakazana_cesta() {
  local f=$1 rc=0
  if [ "${f:0:1}" = '"' ]; then
    echo "Cesta v uvozovkách (nelze ověřit – hook musí číst cesty s -z)"
    return 1
  fi
  # snímky schématu SQLDelight (core: 1.db, 2.db, …) – jediné povolené *.db;
  # porovnání s rozlišením velikosti písmen, zbytek kontrol bez něj (.DB, .P12 …)
  shopt -u nocasematch
  if [[ "$f" =~ ^core/src/commonMain/sqldelight/databases/[0-9]+\.db$ ]]; then
    return 0
  fi
  shopt -s nocasematch
  case "$f" in
    docs/zdroje/*|*.p12|*.pfx|*.jks|*.keystore|*password*.txt|*keystore.properties|*local.properties|.env|*.env)
      echo "Zakázaný soubor"
      rc=1
      ;;
    # jen lokálně v hlavní kopii (.gitignore), ani přes git add -f: interní dokumentace, nastavení a nástroje
    # Claude Code, web
    docs|docs/*|CLAUDE.md|.claude|.claude/*|.mcp.json|tools/claude|tools/claude/*|web|web/*)
      echo "Interní dokumentace, nastavení či nástroj Claude Code nebo web (jen lokálně, mimo veřejné repo)"
      rc=1
      ;;
    # podpisové soubory release (docs/21): App Store Connect API klíč, profily, keystore s jinou příponou,
    # výstup PEPK, podpisová konfigurace, keystore zakódovaný pro CI secrets, binární klíče (BEGIN je nevidí)
    # a dočasný keychain z iOS CI
    *.p8|*.mobileprovision|*.ks|*.pkcs12|pepk*.zip|*/pepk*.zip|*signing*.properties|*.b64|*.base64\
      |*.pk8|*.der|*.key|*.bks|*.keychain|*.keychain-db)
      echo "Podpisový soubor (docs/21)"
      rc=1
      ;;
    # iOS (docs/54 Q9 A, kap. 2.2): tým podpisu jen lokálně; archiv, export a symboly obsahují cesty z Macu
    # a profil s Team ID
    Config.local.xcconfig|*/Config.local.xcconfig|*.ipa|*.xcarchive|*.xcarchive/*|*.dSYM|*.dSYM/*|*.dSYM.zip)
      echo "iOS: lokální tým podpisu, archiv, export nebo symboly (docs/21 kap. 6)"
      rc=1
      ;;
    *.db|*.db-wal|*.db-shm|*.db-journal|*.db.*)
      echo "Databáze SQLite (může obsahovat tržby a údaje prodejce)"
      rc=1
      ;;
    # export CSV z aplikace (docs/40 kap. 6.5): EIČ, položky, částky a časy prodejů
    pokladna_*.csv|*/pokladna_*.csv)
      echo "Export CSV z aplikace (osobní údaje a tržby)"
      rc=1
      ;;
    # záloha z aplikace (docs/41 kap. 7): nešifrovaný ZIP s celou DB
    pokladna_*_zaloha_*.zip|*/pokladna_*_zaloha_*.zip)
      echo "Záloha z aplikace (nešifrovaná kopie databáze)"
      rc=1
      ;;
  esac
  shopt -u nocasematch
  return $rc
}

# obsahuje_privatni_klic < DIFF
# Vrátí 0, když přidané řádky diffu na stdin obsahují privátní klíč (BEGIN … PRIVATE KEY).
# grep -c čte celý vstup: grep -q by mohl skončit dřív, zapisovatel v rouře by dostal SIGPIPE
# a s `pipefail` by se nález ztratil.
obsahuje_privatni_klic() {
  local n
  n=$(LC_ALL=C grep -acE '^\+.*-----BEGIN ([A-Z]+ )*PRIVATE KEY-----' || true)
  [ "${n:-0}" -gt 0 ]
}

# obsahuje_tym_napevno < DIFF
# Vrátí 0, když přidané řádky diffu na stdin nastavují DEVELOPMENT_TEAM na doslovné Team ID (10 znaků A-Z0-9,
# i v uvozovkách) – výběr týmu v Xcode (Signing & Capabilities) ho zapíše do project.pbxproj. Povolený je jen
# odkaz "${TEAM_ID}" / $(TEAM_ID) (tým v Config.local.xcconfig, docs/54 Q9 A). Hodnota se nevypisuje.
# Vstup se čte celý (bez SIGPIPE u zapisovatele, viz obsahuje_privatni_klic).
obsahuje_tym_napevno() {
  local n
  n=$(LC_ALL=C grep -acE '^\+.*DEVELOPMENT_TEAM(\[[^]]*\])?[[:space:]]*=[[:space:]]*"?[A-Z0-9]{10}"?[[:space:]]*;?[[:space:]]*$' || true)
  [ "${n:-0}" -gt 0 ]
}

# obsahuje_heslo_natvrdo < DIFF
# Vrátí 0 a na stdout vypíše nalezené vzory (jeden na řádek), když přidané řádky diffu na stdin
# obsahují podpisové heslo zapsané natvrdo (docs/21). Povolené jsou odkazy na proměnné
# (storePassword = s.storePw, …PASSWORD="$heslo", …PASSWORD: ${{ secrets.X }}) a názvy bez hodnoty.
# Vstup se čte celý (bez SIGPIPE u zapisovatele, viz obsahuje_privatni_klic).
obsahuje_heslo_natvrdo() {
  local pridane p n nalez=1
  # lit = doslovná hodnota: nezačíná $ ani "$ (ani '$), není prázdná
  local lit="(\"[^\$\"]|'[^\$']|[^\$\"'[:space:]])"
  # android.injected.signing.*password se blokuje vždy, i s odkazem na proměnnou (docs/21: nikdy -P).
  # POKLADNA_…PASSWORD uvnitř ${…} (kontrola :? / výchozí :-) není zápis hesla.
  local vzory=(
    "(storePassword|keyPassword)[[:space:]]*=[[:space:]]*\"+[^\$\"]"
    "(^|[^{A-Za-z0-9_])POKLADNA_[A-Z_]*PASSWORD[[:space:]]*(=[[:space:]]*|:[[:space:]]*)$lit"
    'android\.injected\.signing\.[a-z.]*password'
    "signing\.[A-Za-z.]*[Pp]assword[[:space:]]*[=:][[:space:]]*$lit"
    "-(storepass|keypass)[[:space:]]+([^-\$\"'[:space:]]|\"[^\$\"]|'[^\$'])"
    "(--ks-pass|--key-pass|-pass(in|out|word))[[:space:]=]+[\"']?pass:[^\$]"
    "security[[:space:]].*[[:space:]]-P[[:space:]]+$lit"
  )
  # LC_ALL=C + -a: neplatné UTF-8 ani binární obsah nesmí řádek skrýt
  pridane=$(LC_ALL=C grep -aE '^\+' | LC_ALL=C grep -avE '^\+\+\+ ' || true)
  for p in "${vzory[@]}"; do
    n=$(LC_ALL=C grep -acE -e "$p" <<< "$pridane" || true)
    if [ "${n:-0}" -gt 0 ]; then
      echo "$p"
      nalez=0
    fi
  done
  return $nalez
}
