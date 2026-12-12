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
    *.db|*.db-wal|*.db-shm|*.db-journal|*.db.*)
      echo "Databáze SQLite (může obsahovat tržby a údaje prodejce)"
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
  n=$(grep -cE '^\+.*-----BEGIN ([A-Z]+ )*PRIVATE KEY-----' || true)
  [ "${n:-0}" -gt 0 ]
}
