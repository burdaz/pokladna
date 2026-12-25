#!/usr/bin/env bash
# Kontrola SQL (docs/16 kap. 4.2; návrh PR 2 kap. 9): žádné konfliktní klauzule (REPLACE, IGNORE …),
# nebezpečná pragmata ani DROP TABLE/TRIGGER v produkčních *.kt, *.sq, *.sqm (testy vynechané).
# Vzory Z1–Z16 a výjimky (vázané na přesné cesty) jsou v kontrola-sql.pl. Kompatibilní s bash 3.2 (macOS) i Linuxem.
# Exit: 0 = v pořádku, 1 = porušení, 2 = chyba (git, nečitelný soubor, žádné soubory).
#
# Použití:
#   tools/ci/kontrola-sql.sh             # kontrola sledovaných souborů (git ls-files)
#   tools/ci/kontrola-sql.sh --samotest  # ověří, že vzory chytají porušení a nehlásí povolené tvary
set -euo pipefail
if ! top=$(git rev-parse --show-toplevel 2>/dev/null) || [ -z "$top" ]; then
  echo "kontrola-sql: není git repozitář (git rev-parse selhal)" >&2
  exit 2
fi
cd "$top" || exit 2
pl=tools/ci/kontrola-sql.pl

if [ "${1:-}" != "--samotest" ]; then
  unset KONTROLA_SQL_KOREN # odříznutí prefixu jen v samotestu; v hlavním režimu cesty od kořene repa
  # Testy: KMP sady src/*Test (commonTest, jvmTest…) a Android unit testy src/test, src/testDebug (docs/32 kap. 8a.2).
  # Všechny vzory ukotvené ke kořeni modulu `<modul>/src/<sada>/` (`*` v glob nepřejde `/`):
  # vnořené …/src/commonMain/…/src/jvmTest/ ani …/src/test/ se kontroluje.
  ps=( '*.kt' '*.sq' '*.sqm' ':(exclude,glob)*/src/*Test/**' ':(exclude,glob)*/src/test/**' ':(exclude,glob)*/src/testDebug/**' )
  seznam=$(mktemp)
  trap 'rm -f "$seznam"' EXIT
  # -z: názvy s diakritikou bez quotování; seznam jde perlu přes stdin (jeden proces, bez xargs:
  # BSD a GNU xargs vracejí různé kódy a chybu čtení by nešlo odlišit od porušení)
  git ls-files -z -- "${ps[@]}" > "$seznam" || { echo "kontrola-sql: git ls-files selhal" >&2; exit 2; }
  n=$(tr -cd '\0' < "$seznam" | wc -c | tr -d ' ')
  [ "$n" -gt 0 ] || { echo "kontrola-sql: žádné soubory" >&2; exit 2; }
  set +e
  perl "$pl" --stdin0 < "$seznam"
  rc=$?
  set -e
  case $rc in
    0) echo "kontrola-sql: OK ($n souborů)"; exit 0 ;;
    1) exit 1 ;;
    *) echo "kontrola-sql: chyba ($rc)" >&2; exit 2 ;;
  esac
fi

# --- samotest ---
tmp=$(mktemp -d)
trap 'chmod -R u+rw "$tmp" 2>/dev/null; rm -rf "$tmp"' EXIT
selhalo=0

# ocekavej <exit kód> <popis> <soubor>
ocekavej() {
  local kod=$1 popis=$2 soubor=$3 rc
  set +e
  KONTROLA_SQL_POVOLENO="$tmp/povoleno.txt" KONTROLA_SQL_KOREN="$tmp" perl "$pl" "$soubor" >/dev/null 2>&1
  rc=$?
  set -e
  if [ "$rc" -ne "$kod" ]; then
    echo "samotest SELHAL: $popis (čekáno $kod, bylo $rc)"
    selhalo=$((selhalo + 1))
  fi
}

# vzorek <název souboru> <obsah>; vrátí cestu
n=0
vzorek() {
  n=$((n + 1))
  mkdir -p "$tmp/$n"
  printf '%s\n' "$2" > "$tmp/$n/$1"
  echo "$tmp/$n/$1"
}

# vzorekCesta <relativní cesta> <obsah>; vrátí cestu (výjimky Z12/Z12b podle cesty)
vzorekCesta() {
  n=$((n + 1))
  mkdir -p "$tmp/$n/$(dirname "$1")"
  printf '%s\n' "$2" > "$tmp/$n/$1"
  echo "$tmp/$n/$1"
}
UF=core/src/jvmCommon/kotlin/cz/ok3nko/pokladna/core/db/UpravySouboruFile.kt
UI=core/src/iosMain/kotlin/cz/ok3nko/pokladna/core/db/UpravySouboruIos.kt
LOG=core/src/commonMain/kotlin/cz/ok3nko/pokladna/core/log/ExportLogu.kt
PD=core/src/commonMain/kotlin/cz/ok3nko/pokladna/core/db/ParametryDb.kt
ST=core/src/androidMain/kotlin/cz/ok3nko/pokladna/core/platform/SouborTrezoru.android.kt
UT=shared/src/androidMain/kotlin/cz/ok3nko/pokladna/printing/UlozisteTiskarnySoubor.kt
AZ=core/src/androidMain/kotlin/cz/ok3nko/pokladna/core/platform/AndroidZarizeniTrezor.kt
STI=shared/src/androidMain/kotlin/cz/ok3nko/pokladna/uctenka/SystemovyTisk.android.kt
SO=core/src/iosMain/kotlin/cz/ok3nko/pokladna/core/db/SondaOchranyIos.kt

: > "$tmp/povoleno.txt"

# Musí odhalit (exit 1)
ocekavej 1 "Z1 INSERT OR REPLACE"        "$(vzorek A.sq 'x: INSERT OR REPLACE INTO t VALUES (1);')"
ocekavej 1 "Z1 přes konec řádku"         "$(vzorek A.sq "x: INSERT OR
  REPLACE INTO t VALUES (1);")"
ocekavej 1 "Z1 komentář uvnitř"          "$(vzorek A.sq 'x: INSERT OR/**/REPLACE INTO t VALUES (1);')"
ocekavej 1 "Z1 OR IGNORE"                "$(vzorek A.sq 'x: INSERT OR IGNORE INTO t VALUES (1);')"
ocekavej 1 "Z1 UPDATE OR FAIL"           "$(vzorek A.sq 'x: UPDATE OR FAIL t SET a = 1;')"
ocekavej 1 "Z1 OR ROLLBACK v .kt"        "$(vzorek A.kt 'val s = "INSERT OR ROLLBACK INTO t VALUES (1)"')"
ocekavej 1 "Z1 po /* v řetězci .kt"      "$(vzorek A.kt 'val s = "/*"
val q = "INSERT OR REPLACE INTO t VALUES (1)"')"
ocekavej 1 "Z2 REPLACE INTO"             "$(vzorek A.sq 'x: REPLACE INTO t VALUES (1);')"
ocekavej 1 "Z3 ON CONFLICT mimo Konfigurace" "$(vzorek Trzba.sq 'x: INSERT INTO t VALUES (1) ON CONFLICT (a) DO UPDATE SET a = 1;')"
ocekavej 1 "Z3 ON CONFLICT REPLACE v DDL" "$(vzorek Konfigurace.sq 'CREATE TABLE t (a TEXT UNIQUE ON CONFLICT REPLACE);')"
ocekavej 1 "Z3+Z4 DO NOTHING v Konfigurace" "$(vzorek Konfigurace.sq 'x: INSERT INTO t VALUES (1) ON CONFLICT DO NOTHING;')"
ocekavej 1 "Z4 DO NOTHING"               "$(vzorek A.kt 'val s = "DO NOTHING"')"
ocekavej 1 "Z5 RAISE(IGNORE)"            "$(vzorek A.sq 'CREATE TRIGGER t BEFORE DELETE ON t BEGIN SELECT RAISE(IGNORE); END;')"
ocekavej 1 "Z6 CONFLICT_REPLACE"         "$(vzorek A.kt 'db.insert("t", SQLiteDatabase.CONFLICT_REPLACE, v)')"
ocekavej 1 "Z6 insertWithOnConflict"     "$(vzorek A.kt 'db.insertWithOnConflict("t", null, v, 0)')"
ocekavej 1 "Z6 replaceOrThrow"           "$(vzorek A.kt 'db.replaceOrThrow("t", null, v)')"
ocekavej 1 "Z6 .replace(tabulka, null"   "$(vzorek A.kt 'db.replace("t", null, v)')"
ocekavej 1 "Z7 spojování OR+REPLACE"     "$(vzorek A.kt 'val s = "INSERT OR" + " REPLACE INTO t"')"
ocekavej 1 "Z7 spojování REPLACE+INTO"   "$(vzorek A.kt 'val s = "REPLACE " + "INTO t"')"
ocekavej 1 "Z8 writable_schema"          "$(vzorek A.kt 'd.execute("PRAGMA writable_schema = 1")')"
ocekavej 1 "Z8 defer_foreign_keys"       "$(vzorek A.sq 'x: PRAGMA defer_foreign_keys = 1;')"
ocekavej 1 "Z8 ignore_check_constraints mimo PragmyDb" "$(vzorek A.kt 'val p = "ignore_check_constraints"')"
ocekavej 1 "Z9 foreign_keys= mimo továrnu" "$(vzorek A.kt 'd.execute("PRAGMA foreign_keys=OFF")')"
ocekavej 1 "Z9 recursive_triggers ="     "$(vzorek A.kt 'd.execute("PRAGMA recursive_triggers = 0")')"
ocekavej 1 "Z10 TEMP TRIGGER"            "$(vzorek A.sq 'CREATE TEMP TRIGGER t BEFORE DELETE ON t BEGIN SELECT 1; END;')"
ocekavej 1 "Z10 TEMPORARY TRIGGER"       "$(vzorek A.kt 'val s = "CREATE TEMPORARY TRIGGER x"')"
ocekavej 1 "Z11 DROP TABLE v .sq"        "$(vzorek A.sq 'DROP TABLE trzba;')"
ocekavej 1 "Z11 DROP TRIGGER v .sqm bez výjimky" "$(vzorek 2.sqm 'DROP TRIGGER trzba_nemazat;')"
ocekavej 1 "Z11 DROP TABLE v .kt"        "$(vzorek A.kt 'd.execute("DROP TABLE trzba")')"
ocekavej 1 "soubor s diakritikou"        "$(vzorek 'příklad.sq' 'x: INSERT OR REPLACE INTO t VALUES (1);')"
ocekavej 1 "soubor s mezerou v názvu"    "$(vzorek 'a b.sq' 'x: INSERT OR REPLACE INTO t VALUES (1);')"
ocekavej 1 "Z1 malá písmena"             "$(vzorek A.sq 'x: insert or replace into t values (1);')"
ocekavej 1 "Z1 tabulátor"                "$(vzorek A.sq "$(printf 'x: INSERT OR\tREPLACE INTO t VALUES (1);')")"
ocekavej 1 "Z1 komentář -- mezi OR a REPLACE" "$(vzorek A.sq "x: INSERT OR-- c
REPLACE INTO t VALUES (1);")"
ocekavej 1 "Z1 UPDATE OR/**/IGNORE"      "$(vzorek A.sq 'x: UPDATE OR/**/IGNORE t SET a = 1;')"
ocekavej 1 "Z1 za řetězcem s ''"         "$(vzorek A.sq "x: SELECT 'it''s' FROM t; INSERT OR REPLACE INTO t VALUES (1);")"
ocekavej 1 "Z1 v .sqm"                   "$(vzorek 2.sqm 'INSERT OR REPLACE INTO t VALUES (1);')"
ocekavej 1 "Z1 raw string .kt přes řádky" "$(vzorek A.kt 'val s = """INSERT OR
    REPLACE INTO t"""')"
ocekavej 1 "Z2 REPLACE/**/INTO"          "$(vzorek A.sq 'x: REPLACE/**/INTO t VALUES (1);')"
ocekavej 1 "Z3 upsert v Konfigurace.kt (výjimka jen .sq)" "$(vzorek Konfigurace.kt 'val s = "INSERT INTO t VALUES (1) ON CONFLICT (a) DO UPDATE SET a = 1"')"
ocekavej 1 "Z3 upsert bez cíle v Konfigurace.sq" "$(vzorek Konfigurace.sq 'x: INSERT INTO t VALUES (1) ON CONFLICT DO UPDATE SET a = 1;')"
ocekavej 1 "Z3 ON CONFLICT (k) DO NOTHING v Konfigurace.sq" "$(vzorek Konfigurace.sq 'x: INSERT INTO t VALUES (1) ON CONFLICT (a) DO NOTHING;')"
ocekavej 1 "Z3 ON CONFLICT ROLLBACK v DDL" "$(vzorek A.sq 'CREATE TABLE t (a INTEGER NOT NULL ON CONFLICT ROLLBACK);')"
ocekavej 1 "Z5 RAISE ( IGNORE ) s mezerami" "$(vzorek A.sq 'CREATE TRIGGER t BEFORE DELETE ON t BEGIN SELECT RAISE ( IGNORE ); END;')"
ocekavej 1 "Z6 CONFLICT_IGNORE"          "$(vzorek A.kt 'db.insert("t", SQLiteDatabase.CONFLICT_IGNORE, v)')"
ocekavej 1 "Z6 CONFLICT_FAIL"            "$(vzorek A.kt 'db.update("t", SQLiteDatabase.CONFLICT_FAIL, v, null, null)')"
ocekavej 1 "Z6 CONFLICT_ROLLBACK"        "$(vzorek A.kt 'val k = CONFLICT_ROLLBACK')"
ocekavej 1 "Z6 updateWithOnConflict"     "$(vzorek A.kt 'db.updateWithOnConflict("t", v, null, null, 5)')"
ocekavej 1 "Z7 spojování přes řádky"     "$(vzorek A.kt 'val s = "INSERT OR " +
        "REPLACE INTO t"')"
ocekavej 1 "Z7 spojování bez mezer"      "$(vzorek A.kt 'val s = "REPLACE"+"INTO t"')"
ocekavej 1 "Z7 spojování OR+IGNORE"      "$(vzorek A.kt 'val s = "UPDATE OR" + " IGNORE t SET a = 1"')"
ocekavej 1 "Z8 writable_schema v PragmyDb.kt (výjimka jen ignore_check_constraints)" "$(vzorek PragmyDb.kt 'd.execute("PRAGMA writable_schema = 1")')"
ocekavej 1 "Z8 ignore_check_constraints v .sq" "$(vzorek A.sq 'x: PRAGMA ignore_check_constraints = 1;')"
ocekavej 1 "Z9 main.foreign_keys ="      "$(vzorek A.kt 'd.execute("PRAGMA main.foreign_keys = 0")')"
ocekavej 1 "Z9 foreign_keys= v .sq"      "$(vzorek A.sq 'x: PRAGMA foreign_keys = 0;')"
ocekavej 1 "Z10 TEMP přes konec řádku"   "$(vzorek A.sq 'CREATE TEMP
TRIGGER t BEFORE DELETE ON t BEGIN SELECT 1; END;')"
ocekavej 1 "Z11 DROP TABLE přes konec řádku" "$(vzorek A.sq 'DROP
  TABLE trzba;')"
ocekavej 1 "více porušení v jednom souboru" "$(vzorek A.sq 'x: REPLACE INTO t VALUES (1);
y: DELETE FROM t; DROP TRIGGER t;')"

# Obchvaty z review testera (musí hlásit)
ocekavej 1 "kód za blokovým komentářem .kt" "$(vzorek A.kt '/* x */ val s = "INSERT OR REPLACE INTO t"')"
ocekavej 1 "kód za KDoc na témž řádku .kt" "$(vzorek A.kt '/** doc */ fun f() = d.execute("REPLACE INTO t VALUES (1)")')"
ocekavej 1 "kód za vnořeným komentářem .kt" "$(vzorek A.kt '/* a /* b */ c */ val s = "UPDATE OR IGNORE t SET a = 1"')"
ocekavej 1 "trimMargin |REPLACE u UPDATE OR" "$(vzorek A.kt 'val s = """UPDATE OR
    |REPLACE t SET a = 1""".trimMargin()')"
ocekavej 1 "trimMargin |INTO u REPLACE"  "$(vzorek A.kt 'val s = """REPLACE
    |INTO t VALUES (1)""".trimMargin()')"
ocekavej 1 "SQL komentář v řetězci .kt"  "$(vzorek A.kt 'val s = "INSERT OR/**/REPLACE INTO t"')"
ocekavej 1 "Z9 PRAGMA foreign_keys(0)"  "$(vzorek A.kt 'd.execute("PRAGMA foreign_keys(0)")')"
ocekavej 1 "Z9 PRAGMA recursive_triggers (0)" "$(vzorek A.sq 'x: PRAGMA recursive_triggers (0);')"
ocekavej 1 "\"--\" v .sq neskryje zbytek řádku" "$(vzorek A.sq 'x: SELECT "--" FROM t; INSERT OR REPLACE INTO t VALUES (1);')"
ocekavej 1 "\"/*\" v .sq neskryje další řádky" "$(vzorek A.sq 'x: SELECT "/*" FROM t;
y: INSERT OR REPLACE INTO t VALUES (1);
z: SELECT "*/" FROM t;')"
ocekavej 1 "Z8 zápis v PragmyDb.kt ="   "$(vzorek PragmyDb.kt 'd.execute("PRAGMA ignore_check_constraints = 1")')"
ocekavej 1 "Z8 zápis v PragmyDb.kt ()"  "$(vzorek PragmyDb.kt 'd.execute("PRAGMA ignore_check_constraints(1)")')"
ocekavej 1 "Z8 spojení v PragmyDb.kt"   "$(vzorek PragmyDb.kt 'val s = "PRAGMA ignore_check_constraints" + " = 1"')"
ocekavej 1 "řetězec s // před porušením .kt" "$(vzorek A.kt 'val u = "http://x"; val s = "INSERT OR REPLACE INTO t"')"
ocekavej 1 "znak apostrofu před porušením .kt" "$(vzorek A.kt "val c = '\"'; val s = \"INSERT OR REPLACE INTO t\"")"

# Závěrečné review (bezpecak S-1, Z8, Z9, escape, identifikátory .sq) – musí hlásit
ocekavej 1 "Z11 DROP INDEX"              "$(vzorek A.sq 'DROP INDEX trzba_porad_cis;')"
ocekavej 1 "Z11 ALTER TABLE RENAME TO"   "$(vzorek A.sq 'ALTER TABLE trzba RENAME TO trzba_stara;')"
ocekavej 1 "Z11 ALTER TABLE RENAME COLUMN" "$(vzorek 4.sqm 'ALTER TABLE trzba RENAME COLUMN pok TO x;')"
ocekavej 1 "Z11 ALTER TABLE DROP COLUMN" "$(vzorek A.kt 'd.execute("ALTER TABLE polozka DROP COLUMN nazev")')"
ocekavej 1 "Z11 ALTER TABLE přes řádky"  "$(vzorek A.sq 'ALTER TABLE trzba
  RENAME TO x;')"
ocekavej 1 "Z9 spojení \"foreign_keys\" + \" = 0\"" "$(vzorek A.kt 'val s = "PRAGMA foreign_keys" + " = 0"')"
ocekavej 1 "Z9 spojení recursive_triggers" "$(vzorek A.kt 'val s = "PRAGMA recursive_triggers" + "=0"')"
ocekavej 1 "Z9 setForeignKeyConstraintsEnabled" "$(vzorek A.kt 'db.setForeignKeyConstraintsEnabled(false)')"
ocekavej 1 "Z9 enforceForeignKeys"       "$(vzorek A.kt 'config.enforceForeignKeys(false)')"
ocekavej 1 "Z9 foreignKeyConstraints ="  "$(vzorek A.kt 'cfg.foreignKeyConstraints = false')"
ocekavej 1 "Z9 SQLiteConfig.Pragma.FOREIGN_KEYS" "$(vzorek A.kt 'p[SQLiteConfig.Pragma.FOREIGN_KEYS.pragmaName] = "false"')"
ocekavej 1 "Z9 klíč \"foreign_keys\" mimo továrnu" "$(vzorek A.kt 'props["foreign_keys"] = "false"')"
ocekavej 1 "Z9 klíč \"recursive_triggers\" mimo továrnu" "$(vzorek A.kt 'mapOf("recursive_triggers" to "false")')"
ocekavej 1 "Z8 spojení s mezerou v PragmyDb.kt" "$(vzorek PragmyDb.kt 'val s = "PRAGMA ignore_check_constraints " + "= 1"')"
ocekavej 1 "Z8 tabulátor v PragmyDb.kt"  "$(vzorek PragmyDb.kt "$(printf 'val s = "PRAGMA ignore_check_constraints\t= 1"')")"
ocekavej 1 "Z8 escape \\t v PragmyDb.kt" "$(vzorek PragmyDb.kt 'val s = "PRAGMA ignore_check_constraints\t= 1"')"
ocekavej 1 "Z8 bez uvozovek v PragmyDb.kt" "$(vzorek PragmyDb.kt 'val s = "PRAGMA ignore_check_constraints"')"
ocekavej 1 "escape \\n mezi OR a REPLACE .kt" "$(vzorek A.kt 'val s = "INSERT OR\nREPLACE INTO t"')"
ocekavej 1 "escape \\t mezi REPLACE a INTO .kt" "$(vzorek A.kt 'val s = "REPLACE\tINTO t"')"
ocekavej 1 "escape \\u0020 .kt"         "$(vzorek A.kt 'val s = "UPDATE OR\u0020IGNORE t SET a = 1"')"
ocekavej 1 "escape \\u000A .kt"         "$(vzorek A.kt 'val s = "INSERT OR\u000AREPLACE INTO t"')"
ocekavej 1 "\`--\` v .sq neskryje zbytek řádku" "$(vzorek A.sq 'x: SELECT `--` FROM t; INSERT OR REPLACE INTO t VALUES (1);')"
ocekavej 1 "[/*] v .sq neskryje další řádky" "$(vzorek A.sq 'x: SELECT [/*] FROM t;
y: INSERT OR REPLACE INTO t VALUES (1);
z: SELECT [*/] FROM t;')"
# Z12: mazání a přepis souborů DB jen v UpravySouboru*.kt (docs/22 kap. 6.2, bz pož. 2)
ocekavej 1 "Z12 Files.delete"            "$(vzorek A.kt 'Files.delete(p)')"
ocekavej 1 "Z12 File.delete()"           "$(vzorek A.kt 'File(a, n).delete()')"
ocekavej 1 "Z12 deleteIfExists"          "$(vzorek A.kt 'Files.deleteIfExists(p)')"
ocekavej 1 "Z12 deleteRecursively"       "$(vzorek A.kt 'dir.deleteRecursively()')"
ocekavej 1 "Z12 deleteDatabase"          "$(vzorek A.kt 'context.deleteDatabase(n)')"
ocekavej 0 "Z12 deleteEntry v AndroidKlice" "$(vzorekCesta eet/src/androidMain/kotlin/cz/ok3nko/eet/crypto/AndroidKlice.kt 'if (ks.containsAlias(a)) ks.deleteEntry(a)')"
ocekavej 1 "Z12 deleteEntry jinde"        "$(vzorekCesta eet/src/androidMain/kotlin/cz/ok3nko/eet/crypto/Jine.kt 'ks.deleteEntry(a)')"
ocekavej 1 "Z12 deleteDatabase v AndroidKlice" "$(vzorekCesta eet/src/androidMain/kotlin/cz/ok3nko/eet/crypto/AndroidKlice.kt 'context.deleteDatabase(n)')"
# PR 7a: výjimky trezoru jen na přesných cestách a jen pro povolené tokeny
ocekavej 0 "Z12 renameTo v SouborTrezoru.android.kt" "$(vzorekCesta "$ST" 'if (!tmp.renameTo(soubor)) return false')"
ocekavej 1 "Z12 renameTo jinde (trezor v jiné cestě)" "$(vzorekCesta core/src/androidMain/kotlin/cz/ok3nko/pokladna/core/platform/Jiny.kt 'tmp.renameTo(soubor)')"
ocekavej 1 "Z12 renameTo v AndroidZarizeniTrezor.kt" "$(vzorekCesta "$AZ" 'tmp.renameTo(soubor)')"
ocekavej 1 "Z12 renameTo v SouborTrezoru pod jiným kořenem" "$(vzorekCesta "x/$ST" 'tmp.renameTo(soubor)')"
ocekavej 1 "Z12 delete() v SouborTrezoru.android.kt" "$(vzorekCesta "$ST" 'soubor.delete()')"
ocekavej 1 "Z12 deleteRecursively v SouborTrezoru.android.kt" "$(vzorekCesta "$ST" 'adresar.deleteRecursively()')"
ocekavej 1 "Z12 deleteEntry v SouborTrezoru.android.kt" "$(vzorekCesta "$ST" 'ks.deleteEntry(a)')"
ocekavej 0 "Z12 deleteEntry v AndroidZarizeniTrezor.kt" "$(vzorekCesta "$AZ" 'ks.deleteEntry(a)')"
ocekavej 1 "Z12 deleteEntry v trezoru v jiné cestě" "$(vzorekCesta core/src/androidMain/kotlin/cz/ok3nko/pokladna/core/platform/Jiny.kt 'ks.deleteEntry(a)')"
ocekavej 1 "Z12 delete() v AndroidZarizeniTrezor.kt" "$(vzorekCesta "$AZ" 'File(a).delete()')"
ocekavej 1 "Z12 deleteDatabase v AndroidZarizeniTrezor.kt" "$(vzorekCesta "$AZ" 'context.deleteDatabase(n)')"
# PT2a: profil tiskárny (docs/47 kap. 7.3) – jen přesná cesta a přesné tvary
ocekavej 0 "Z12 tmp.renameTo(soubor) v profilu tiskárny" "$(vzorekCesta "$UT" 'if (!tmp.renameTo(soubor)) return false')"
ocekavej 0 "Z12 soubor.delete() v profilu tiskárny" "$(vzorekCesta "$UT" 'if (!soubor.delete()) return')"
ocekavej 0 "Z12b FileOutputStream(tmp) v profilu tiskárny" "$(vzorekCesta "$UT" 'java.io.FileOutputStream(tmp).use { it.fd.sync() }')"
ocekavej 1 "Z12 soubor.renameTo(tmp) v profilu tiskárny" "$(vzorekCesta "$UT" 'soubor.renameTo(tmp)')"
ocekavej 1 "Z12 tmp.renameTo(jiny) v profilu tiskárny" "$(vzorekCesta "$UT" 'tmp.renameTo(jiny)')"
ocekavej 1 "Z12 tmp.delete() v profilu tiskárny" "$(vzorekCesta "$UT" 'tmp.delete()')"
ocekavej 1 "Z12 jiny.delete() v profilu tiskárny" "$(vzorekCesta "$UT" 'jiny.delete()')"
ocekavej 1 "Z12 File(a).delete() v profilu tiskárny" "$(vzorekCesta "$UT" 'File(a).delete()')"
ocekavej 1 "Z12 soubor.delete(x) v profilu tiskárny" "$(vzorekCesta "$UT" 'soubor.delete(x)')"
ocekavej 1 "Z12 soubor.deleteRecursively() v profilu tiskárny" "$(vzorekCesta "$UT" 'soubor.deleteRecursively()')"
ocekavej 1 "Z12 soubor.deleteOnExit() v profilu tiskárny" "$(vzorekCesta "$UT" 'soubor.deleteOnExit()')"
ocekavej 1 "Z12 context.deleteDatabase(n) v profilu tiskárny" "$(vzorekCesta "$UT" 'context.deleteDatabase(n)')"
ocekavej 1 "Z12 Files.deleteIfExists(p) v profilu tiskárny" "$(vzorekCesta "$UT" 'Files.deleteIfExists(p)')"
ocekavej 1 "Z12b FileOutputStream(soubor) v profilu tiskárny" "$(vzorekCesta "$UT" 'FileOutputStream(soubor)')"
ocekavej 1 "Z12b FileOutputStream(File(x)) v profilu tiskárny" "$(vzorekCesta "$UT" 'FileOutputStream(File(x))')"
ocekavej 1 "Z12b soubor.writeBytes(b) v profilu tiskárny" "$(vzorekCesta "$UT" 'soubor.writeBytes(b)')"
ocekavej 1 "Z12b RandomAccessFile(soubor, rw) v profilu tiskárny" "$(vzorekCesta "$UT" 'RandomAccessFile(soubor, "rw")')"
ocekavej 1 "Z12 tmp.renameTo(soubor) v jiném souboru printing" "$(vzorekCesta "shared/src/androidMain/kotlin/cz/ok3nko/pokladna/printing/Jiny.kt" 'tmp.renameTo(soubor)')"
ocekavej 1 "Z12 soubor.delete() v jiném souboru printing" "$(vzorekCesta "shared/src/androidMain/kotlin/cz/ok3nko/pokladna/printing/Jiny.kt" 'soubor.delete()')"
ocekavej 1 "Z12 FileOutputStream(tmp).use { } v jiném souboru printing" "$(vzorekCesta "shared/src/androidMain/kotlin/cz/ok3nko/pokladna/printing/Jiny.kt" 'FileOutputStream(tmp).use { }')"
ocekavej 1 "Z12 tmp.renameTo(soubor) pod jiným kořenem" "$(vzorekCesta "x/$UT" 'tmp.renameTo(soubor)')"
# B2 (docs/53 kap. 6.2): profil tiskárny na iPhonu – přesná cesta a jen potřebné tokeny
UTI=shared/src/iosMain/kotlin/cz/ok3nko/pokladna/printing/UlozisteTiskarnyIos.kt
ocekavej 0 "Z12 tokeny v profilu tiskárny iOS" "$(vzorekCesta "$UTI" 'import platform.posix.rename
fm.removeItemAtPath(tmp, e); rename(tmp, soubor)')"
ocekavej 0 "Z12b writeToFile v profilu tiskárny iOS" "$(vzorekCesta "$UTI" 'import platform.Foundation.writeToFile
data.writeToFile(tmp, v, null)')"
ocekavej 1 "Z12 rename(soubor, tmp) v profilu tiskárny iOS" "$(vzorekCesta "$UTI" 'rename(soubor, tmp)')"
ocekavej 1 "Z12 rename(tmp, jiny) v profilu tiskárny iOS" "$(vzorekCesta "$UTI" 'rename(tmp, jiny)')"
ocekavej 1 "Z12 removeItemAtURL v profilu tiskárny iOS" "$(vzorekCesta "$UTI" 'fm.removeItemAtURL(u, e)')"
ocekavej 1 "Z12 unlink v profilu tiskárny iOS" "$(vzorekCesta "$UTI" 'unlink(c)')"
ocekavej 1 "Z12 import platform.posix.unlink v profilu tiskárny iOS" "$(vzorekCesta "$UTI" 'import platform.posix.unlink')"
ocekavej 1 "Z12 replaceItemAtURL v profilu tiskárny iOS" "$(vzorekCesta "$UTI" 'fm.replaceItemAtURL(a, b, null, 0u, null, null)')"
ocekavej 1 "Z12b writeToURL v profilu tiskárny iOS" "$(vzorekCesta "$UTI" 'data.writeToURL(u, 0u, e)')"
ocekavej 1 "Z12b moveItemAtPath v profilu tiskárny iOS" "$(vzorekCesta "$UTI" 'fm.moveItemAtPath(a, toPath = b, error = e)')"
ocekavej 1 "Z12 profil tiskárny iOS v jiném source setu" "$(vzorekCesta shared/src/commonMain/kotlin/cz/ok3nko/pokladna/printing/UlozisteTiskarnyIos.kt 'rename(a, b)')"
ocekavej 1 "Z12 profil tiskárny iOS v podadresáři" "$(vzorekCesta shared/src/iosMain/kotlin/cz/ok3nko/pokladna/printing/x/UlozisteTiskarnyIos.kt 'fm.removeItemAtPath(c, e)')"
ocekavej 1 "Z12 profil tiskárny iOS plně kvalifikovaný rename" "$(vzorekCesta $UTI 'platform.posix.rename(soubor, tmp)')"
ocekavej 0 "Z12 profil tiskárny iOS import rename" "$(vzorekCesta $UTI 'import platform.posix.rename')"
ocekavej 1 "Z12 jiný soubor v iOS printing" "$(vzorekCesta shared/src/iosMain/kotlin/cz/ok3nko/pokladna/printing/Jiny.kt 'fm.removeItemAtPath(c, e)')"
ocekavej 1 "Z12b jiný soubor v iOS printing" "$(vzorekCesta shared/src/iosMain/kotlin/cz/ok3nko/pokladna/printing/Jiny.kt 'data.writeToFile(c, 0u, e)')"
ocekavej 1 "Z12 profil tiskárny iOS pod jiným kořenem" "$(vzorekCesta "x/$UTI" 'rename(a, b)')"
ocekavej 1 "Z12 soubor.delete() pod jiným kořenem" "$(vzorekCesta "x/$UT" 'soubor.delete()')"
ocekavej 1 "Z12 FileOutputStream(tmp).use { } pod jiným kořenem" "$(vzorekCesta "x/$UT" 'FileOutputStream(tmp).use { }')"
# PT4: systémový tisk – jen FileOutputStream(fd) na přesné cestě
ocekavej 0 "Z12b FileOutputStream(fd) v systémovém tisku" "$(vzorekCesta "$STI" 'val vystup = java.io.FileOutputStream(fd)')"
ocekavej 1 "Z12b FileOutputStream(soubor) v systémovém tisku" "$(vzorekCesta "$STI" 'FileOutputStream(soubor)')"
ocekavej 1 "Z12b import FileOutputStream v systémovém tisku" "$(vzorekCesta "$STI" 'import java.io.FileOutputStream')"
ocekavej 1 "Z12b FileOutputStream(x.fd) v systémovém tisku" "$(vzorekCesta "$STI" 'FileOutputStream(x.fileDescriptor)')"
ocekavej 1 "Z12b writeBytes v systémovém tisku" "$(vzorekCesta "$STI" 'soubor.writeBytes(b)')"
ocekavej 1 "Z12 delete v systémovém tisku" "$(vzorekCesta "$STI" 'soubor.delete()')"
ocekavej 1 "Z12b FileOutputStream(fd) v jiném souboru uctenka" "$(vzorekCesta "shared/src/androidMain/kotlin/cz/ok3nko/pokladna/uctenka/Jiny.kt" 'FileOutputStream(fd)')"
ocekavej 1 "Z12b FileOutputStream(fd) pod jiným kořenem" "$(vzorekCesta "x/$STI" 'FileOutputStream(fd)')"
# iOS-A (docs/52 kap. 3.4): sonda chráněných dat – jen token writeToFile na přesné cestě
ocekavej 0 "Z12b writeToFile v sondě ochrany" "$(vzorekCesta "$SO" 'val zapsano = data.writeToFile(cesta, options = o, error = e.ptr)')"
ocekavej 0 "Z12b import writeToFile v sondě ochrany" "$(vzorekCesta "$SO" 'import platform.Foundation.writeToFile')"
ocekavej 1 "Z12b writeToURL v sondě ochrany" "$(vzorekCesta "$SO" 'data.writeToURL(url, atomically = true)')"
ocekavej 1 "Z12b moveItemAtPath v sondě ochrany" "$(vzorekCesta "$SO" 'fm.moveItemAtPath(a, toPath = b, error = null)')"
ocekavej 1 "Z12b createFileAtPath v sondě ochrany" "$(vzorekCesta "$SO" 'fm.createFileAtPath(c, contents = d, attributes = null)')"
ocekavej 1 "Z12 removeItemAtPath v sondě ochrany" "$(vzorekCesta "$SO" 'fm.removeItemAtPath(c, error = null)')"
ocekavej 1 "Z12b writeToFile v jiném iOS souboru db" "$(vzorekCesta "core/src/iosMain/kotlin/cz/ok3nko/pokladna/core/db/OchranaSouboruIos.kt" 'data.writeToFile(c, options = 0u, error = null)')"
ocekavej 1 "Z12b import writeToFile v jiném iOS souboru" "$(vzorekCesta "shared/src/iosMain/kotlin/cz/ok3nko/pokladna/uctenka/Jiny.kt" 'import platform.Foundation.writeToFile')"
ocekavej 1 "Z12b writeToFile v sondě pod jiným kořenem" "$(vzorekCesta "x/$SO" 'data.writeToFile(c, options = 0u, error = null)')"
ocekavej 1 "Z12 REPLACE_EXISTING"        "$(vzorek A.kt 'Files.move(a, b, StandardCopyOption.REPLACE_EXISTING)')"
ocekavej 1 "Z12 ATOMIC_MOVE"             "$(vzorek A.kt 'Files.move(a, b, ATOMIC_MOVE)')"
ocekavej 1 "Z12 removeItemAtPath"        "$(vzorek A.kt 'fm.removeItemAtPath(c, null)')"
ocekavej 1 "Z12 renameTo"                "$(vzorek A.kt 'File(a).renameTo(File(b))')"
ocekavej 1 "Z12 posix rename"            "$(vzorek A.kt 'rename(a, b)')"
ocekavej 1 "Z12 import posix unlink"     "$(vzorek A.kt 'import platform.posix.unlink')"
ocekavej 1 "Z12 import posix *"          "$(vzorek A.kt 'import platform.posix.*')"
ocekavej 1 "Z12 Os.remove"               "$(vzorek A.kt 'Os.remove(c)')"
ocekavej 1 "Z12 v jiném souboru továrny" "$(vzorek AndroidDriverFactory.kt 'File(a).delete()')"
ocekavej 0 "Z12 v UpravySouboruFile.kt (přesná cesta)" "$(vzorekCesta "$UF" 'Files.deleteIfExists(p); Files.move(a, b, StandardCopyOption.ATOMIC_MOVE)')"
ocekavej 0 "Z12 v UpravySouboruIos.kt (přesná cesta)" "$(vzorekCesta "$UI" 'fm.removeItemAtPath(c, e); rename(a, b); unlink(c)')"
ocekavej 0 "Z12 SQL DELETE v .sq"        "$(vzorek A.sq 'x: DELETE FROM t WHERE a = (SELECT 1);')"
ocekavej 0 "Z12 v core/log (adresář logů)" "$(vzorekCesta "$LOG" 'fs.delete(p)')"
ocekavej 1 "Z12 v core/db"               "$(vzorekCesta core/src/commonMain/kotlin/cz/ok3nko/pokladna/core/db/A.kt 'fs.delete(p)')"
# bz 2: výjimka jen pro přesnou cestu, ne pro název souboru ani jiný source set
ocekavej 1 "Z12 UpravySouboruFile.kt jinde" "$(vzorek UpravySouboruFile.kt 'Files.deleteIfExists(p)')"
ocekavej 1 "Z12 UpravySouboruX.kt v core/db" "$(vzorekCesta core/src/commonMain/kotlin/cz/ok3nko/pokladna/core/db/UpravySouboruX.kt 'File(a).delete()')"
ocekavej 1 "Z12 UpravySouboruIos.kt v jiném source setu" "$(vzorekCesta core/src/androidMain/kotlin/cz/ok3nko/pokladna/core/db/UpravySouboruIos.kt 'unlink(c)')"
ocekavej 1 "Z12 log mimo core/commonMain" "$(vzorekCesta shared/src/commonMain/kotlin/cz/ok3nko/pokladna/core/log/A.kt 'fs.delete(p)')"
ocekavej 1 "Z12 log v podadresáři" "$(vzorekCesta core/src/commonMain/kotlin/cz/ok3nko/pokladna/core/log/x/A.kt 'fs.delete(p)')"
# docs/34 (autor 15. 12. 2026): PDF účtenky – výjimka jen pro dvě přesné cesty
PUA=shared/src/androidMain/kotlin/cz/ok3nko/pokladna/uctenka/PdfUctenkyAndroid.kt
PUI=shared/src/iosMain/kotlin/cz/ok3nko/pokladna/uctenka/PdfUctenkyIos.kt
ocekavej 0 "Z12 v PdfUctenkyAndroid.kt (přesná cesta)" "$(vzorekCesta "$PUA" 'Files.move(a, b, ATOMIC_MOVE, REPLACE_EXISTING); f.delete()')"
ocekavej 0 "Z12 v PdfUctenkyIos.kt (přesná cesta)" "$(vzorekCesta "$PUI" 'fm.removeItemAtPath(c, e)')"
ocekavej 1 "Z12 PdfUctenkyAndroid.kt v jiném source setu" "$(vzorekCesta shared/src/commonMain/kotlin/cz/ok3nko/pokladna/uctenka/PdfUctenkyAndroid.kt 'f.delete()')"
ocekavej 1 "Z12 jiný soubor v uctenka/" "$(vzorekCesta shared/src/androidMain/kotlin/cz/ok3nko/pokladna/uctenka/A.kt 'f.delete()')"
ocekavej 1 "Z12 PdfUctenkyAndroid.kt v jiném adresáři" "$(vzorekCesta shared/src/androidMain/kotlin/cz/ok3nko/pokladna/db/PdfUctenkyAndroid.kt 'f.delete()')"
ocekavej 1 "Z12 PdfUctenkyIos.kt v podadresáři" "$(vzorekCesta shared/src/iosMain/kotlin/cz/ok3nko/pokladna/uctenka/x/PdfUctenkyIos.kt 'fm.removeItemAtPath(c, e)')"
# docs/40 kap. 6.5 (autor 17. 12. 2026): export CSV – výjimka jen pro přesnou cestu SouboryExportuAndroid.kt
SEA=shared/src/androidMain/kotlin/cz/ok3nko/pokladna/export/SouboryExportuAndroid.kt
ocekavej 0 "Z12 v SouboryExportuAndroid.kt (přesná cesta)" "$(vzorekCesta "$SEA" 'Files.move(a, b, ATOMIC_MOVE, REPLACE_EXISTING); f.delete()')"
ocekavej 1 "Z12 jiný soubor v export/" "$(vzorekCesta shared/src/androidMain/kotlin/cz/ok3nko/pokladna/export/A.kt 'f.delete()')"
ocekavej 1 "Z12 SouboryExportuAndroid.kt v jiném source setu" "$(vzorekCesta shared/src/commonMain/kotlin/cz/ok3nko/pokladna/export/SouboryExportuAndroid.kt 'f.delete()')"
ocekavej 1 "Z12 SouboryExportuAndroid.kt v podadresáři" "$(vzorekCesta shared/src/androidMain/kotlin/cz/ok3nko/pokladna/export/x/SouboryExportuAndroid.kt 'f.delete()')"
# docs/53 kap. 4.1 (autor 24. 12. 2026): iOS obdoba exportu – výjimka jen pro přesnou cestu SouboryExportuIos.kt
SEI=shared/src/iosMain/kotlin/cz/ok3nko/pokladna/export/SouboryExportuIos.kt
ocekavej 0 "Z12 v SouboryExportuIos.kt (přesná cesta)" "$(vzorekCesta "$SEI" 'fm.removeItemAtPath(c, e); rename(a, b)')"
ocekavej 1 "Z12 jiný soubor v iOS export/" "$(vzorekCesta shared/src/iosMain/kotlin/cz/ok3nko/pokladna/export/A.kt 'fm.removeItemAtPath(c, e)')"
ocekavej 1 "Z12 SouboryExportuIos.kt v jiném source setu" "$(vzorekCesta shared/src/commonMain/kotlin/cz/ok3nko/pokladna/export/SouboryExportuIos.kt 'fm.removeItemAtPath(c, e)')"
ocekavej 1 "Z12 SouboryExportuIos.kt v podadresáři" "$(vzorekCesta shared/src/iosMain/kotlin/cz/ok3nko/pokladna/export/x/SouboryExportuIos.kt 'fm.removeItemAtPath(c, e)')"
ocekavej 1 "Z12 SouboryExportuAndroid.kt v iosMain" "$(vzorekCesta shared/src/iosMain/kotlin/cz/ok3nko/pokladna/export/SouboryExportuAndroid.kt 'fm.removeItemAtPath(c, e)')"
# bz (ověření oprav 2b): výjimka kotvená ^ od kořene repa, ne podle konce cesty
ocekavej 1 "Z12 přesná cesta pod jiným adresářem" "$(vzorekCesta "x/$UF" 'Files.deleteIfExists(p)')"
ocekavej 1 "Z12b core/log pod jiným adresářem" "$(vzorekCesta "shared/$LOG" 'SystemFileSystem.sink(p)')"
# Z13: zeSouboruDb( jen v ParametryDb.kt (přesná cesta)
ocekavej 0 "Z13 v ParametryDb.kt"        "$(vzorekCesta "$PD" 'fun zeSouboruDb(nazev: String) = Db(nazev); NazevSouboru.Db.zeSouboruDb(nazev)')"
ocekavej 1 "Z13 v jiném souboru core/db" "$(vzorekCesta core/src/commonMain/kotlin/cz/ok3nko/pokladna/core/db/Priznak.kt 'NazevSouboru.Odlozeny.zeSouboruDb("../x", 1, 1)')"
ocekavej 1 "Z13 ParametryDb.kt jinde"    "$(vzorek ParametryDb.kt 'NazevSouboru.Db.zeSouboruDb(n)')"
ocekavej 1 "Z13 ParametryDb.kt pod jiným adresářem" "$(vzorekCesta "x/$PD" 'NazevSouboru.Db.zeSouboruDb(n)')"
ocekavej 1 "Z13 mezera před závorkou"    "$(vzorekCesta shared/src/commonMain/kotlin/A.kt 'Db.zeSouboruDb (n)')"
ocekavej 1 "Z13 reference ::zeSouboruDb" "$(vzorekCesta shared/src/commonMain/kotlin/A.kt 'val f = NazevSouboru.Db.Companion::zeSouboruDb')"
ocekavej 0 "Z13 komentář"                "$(vzorekCesta shared/src/commonMain/kotlin/A.kt '// zeSouboruDb(n) volá jen SouborDb')"
# Z14a–d: čtení nedůvěryhodné DB (docs/24 kap. 5.3, 11)
CZ=core/src/commonMain/kotlin/cz/ok3nko/pokladna/core/zarizeni/CteniZarizeni.kt
UD=core/src/commonMain/kotlin/cz/ok3nko/pokladna/core/UlozisteDb.kt
ocekavej 0 "Z14a literál"                "$(vzorekCesta "$CZ" 'c.dotaz("SELECT rok FROM ciselna_rada LIMIT 2")')"
ocekavej 0 "Z14a literál na dalším řádku" "$(vzorekCesta "$CZ" 'c.dotaz(
    "SELECT rok FROM ciselna_rada LIMIT 2",
)')"
ocekavej 1 "Z14a proměnná"               "$(vzorekCesta "$CZ" 'c.dotaz(sql)')"
ocekavej 1 "Z14a šablona bez literálu"   "$(vzorekCesta "$CZ" 'c.dotaz(SQL + x)')"
ocekavej 1 "Z14a šablona v literálu"     "$(vzorekCesta "$CZ" 'c.dotaz("SELECT a FROM t WHERE b = $x")')"
ocekavej 1 "Z14a šablona \${} v literálu" "$(vzorekCesta "$CZ" 'c.dotaz("SELECT ${x} FROM t")')"
ocekavej 1 "Z14a literál + proměnná"     "$(vzorekCesta "$CZ" 'c.dotaz("SELECT a FROM t " + x)')"
ocekavej 1 "Z14a literál.plus()"         "$(vzorekCesta "$CZ" 'c.dotaz("SELECT a FROM t ".plus(x))')"
ocekavej 1 "Z14a reference ::dotaz"      "$(vzorekCesta "$CZ" 'val f = c::dotaz; f(sql)')"
ocekavej 0 "Z14a spojení literálů"       "$(vzorekCesta "$CZ" 'c.dotaz("SELECT a " +
    "FROM t LIMIT 2")')"
ocekavej 0 "Z14a proměnná jinde (CteciDb)" "$(vzorekCesta core/src/commonMain/kotlin/cz/ok3nko/pokladna/core/db/UpravySouboruDb.kt 's.dotaz(sql)')"
ocekavej 1 "Z14b INSERT v literálu"      "$(vzorekCesta "$CZ" 'c.dotaz("INSERT INTO udalost VALUES (1)")')"
ocekavej 1 "Z14b ATTACH"                 "$(vzorekCesta "$CZ" 'c.dotaz("ATTACH DATABASE x AS y")')"
ocekavej 1 "Z14b VACUUM malými"          "$(vzorekCesta "$CZ" 'c.dotaz("vacuum")')"
ocekavej 1 "Z14b DELETE v raw stringu"   "$(vzorekCesta "$CZ" 'c.dotaz("""DELETE FROM trzba""")')"
ocekavej 1 "Z14b PRAGMA mimo allowlist"  "$(vzorekCesta "$CZ" 'c.dotaz("PRAGMA writable_schema=1")')"
ocekavej 1 "Z14b PRAGMA trusted_schema=ON" "$(vzorekCesta core/src/commonMain/kotlin/cz/ok3nko/pokladna/core/db/UpravySouboruDb.kt 'val p = "PRAGMA trusted_schema=ON"')"
ocekavej 1 "Z14b PRAGMA user_version=" "$(vzorekCesta core/src/iosMain/kotlin/cz/ok3nko/pokladna/core/db/CteciSpojeniIosNeduveryhodne.kt 'val p = "PRAGMA user_version = 3"')"
ocekavej 1 "Z14b UPDATE v JDBC"          "$(vzorekCesta core/src/jvmMain/kotlin/cz/ok3nko/pokladna/core/db/CteciSpojeniJdbc.kt 'st.execute("UPDATE t SET a = 1")')"
ocekavej 0 "Z14b povolené PRAGMA"        "$(vzorekCesta "$CZ" 'c.dotaz("PRAGMA user_version"); x("PRAGMA integrity_check(10)"); y("PRAGMA trusted_schema=OFF", "PRAGMA cell_size_check=ON", "PRAGMA mmap_size=0", "PRAGMA trusted_schema")')"
ocekavej 0 "Z14b kód mimo literál"       "$(vzorekCesta "$CZ" 'val s = sql.replace(Regex("\\s+"), " ") // update, delete')"
ocekavej 0 "Z14b jiný soubor"            "$(vzorekCesta core/src/commonMain/kotlin/cz/ok3nko/pokladna/core/db/Jiny.kt 'val s = "UPDATE t SET a = 1"')"
ocekavej 1 "Z14b ATTACH rozdělený +"     "$(vzorekCesta "$CZ" 'c.dotaz("ATT" + "ACH DATABASE x AS y")')"
ocekavej 1 "Z14b VACUUM rozdělený přes řádky" "$(vzorekCesta core/src/jvmMain/kotlin/cz/ok3nko/pokladna/core/db/CteciSpojeniJdbc.kt 'st.execute("VAC" +
    "UUM INTO x")')"
ocekavej 1 "Z14b PRAGMA rozdělená +"     "$(vzorekCesta "$CZ" 'c.dotaz("PRAGMA writable_" + "schema=1")')"
ocekavej 0 "Z14b spojení bez zákazu"     "$(vzorekCesta "$CZ" 'c.dotaz("SELECT a " + "FROM t LIMIT 2")')"
ocekavej 1 "Z14b load_extension"        "$(vzorekCesta "$CZ" 'c.dotaz("SELECT load_extension(x)")')"
ocekavej 1 "Z14b readfile"               "$(vzorekCesta "$CZ" 'c.dotaz("SELECT readfile(a) FROM t LIMIT 1")')"
ocekavej 1 "Z14b sqlite_dbpage"          "$(vzorekCesta core/src/jvmMain/kotlin/cz/ok3nko/pokladna/core/db/CteciSpojeniJdbc.kt 'st.executeQuery("SELECT data FROM sqlite_dbpage")')"
ocekavej 1 "Z14b writefile a fts3_tokenizer" "$(vzorekCesta core/src/androidMain/kotlin/cz/ok3nko/pokladna/core/db/CteciSpojeniAndroid.kt 'q("SELECT writefile(a, b)"); q("SELECT fts3_tokenizer(x)")')"
ocekavej 1 "Z14c ulozStavRady v core"    "$(vzorekCesta core/src/commonMain/kotlin/cz/ok3nko/pokladna/core/zarizeni/KrokZarizeni.kt 'trezor.ulozStavRady(p, s)')"
ocekavej 1 "Z14c reference ::ulozStavRady" "$(vzorekCesta core/src/commonMain/kotlin/cz/ok3nko/pokladna/core/PokladnaCore.kt 'val f = t::ulozStavRady')"
ocekavej 1 "Z14c přes .t."               "$(vzorekCesta core/src/commonMain/kotlin/cz/ok3nko/pokladna/core/PokladnaCore.kt 'trezor.t.ulozStavRady(p, s)')"
ocekavej 1 "Z14d platformní konstruktor mimo Uloziste" "$(vzorekCesta core/src/commonMain/kotlin/cz/ok3nko/pokladna/core/PokladnaCore.kt 'CteciSpojeniJdbcNeduveryhodne(c, true, 1)')"
ocekavej 1 "Z14d reference ::CteciSpojeni…Neduveryhodne" "$(vzorekCesta shared/src/commonMain/kotlin/A.kt 'val f = ::CteciSpojeniIosNeduveryhodne')"
ocekavej 0 "Z14d konstruktor v UlozisteJvm.kt" "$(vzorekCesta core/src/jvmMain/kotlin/cz/ok3nko/pokladna/core/db/UlozisteJvm.kt 'CteciSpojeniJdbcNeduveryhodne(c, i, r)')"
ocekavej 0 "Z14d deklarace třídy"        "$(vzorekCesta core/src/jvmMain/kotlin/cz/ok3nko/pokladna/core/db/CteciSpojeniJdbc.kt 'internal class CteciSpojeniJdbcNeduveryhodne(cesta: String) : CteciSpojeni')"
# docs/43 kap. 5: CteniZdroje.kt (čtení kopie DB ze zálohy) – výjimka Z14d, Z14a a Z14b jako u CteniZarizeni.kt
CD=core/src/commonMain/kotlin/cz/ok3nko/pokladna/core/zaloha/CteniZdroje.kt
OB=core/src/commonMain/kotlin/cz/ok3nko/pokladna/core/zaloha/ObnovaZalohyDb.kt
ocekavej 0 "Z14d otevriNeduveryhodnou v CteniZdroje" "$(vzorekCesta "$CD" 'u.otevriNeduveryhodnou(n, true, 1)')"
ocekavej 1 "Z14d otevriNeduveryhodnou v ObnovaZalohyDb" "$(vzorekCesta "$OB" 'u.otevriNeduveryhodnou(n, true, 1)')"
ocekavej 1 "Z14d otevriNeduveryhodnou v jiné zaloha/" "$(vzorekCesta core/src/commonMain/kotlin/cz/ok3nko/pokladna/core/zaloha/CteniZdroje2.kt 'u.otevriNeduveryhodnou(n, true, 1)')"
ocekavej 1 "Z14d otevriNeduveryhodnou v CteniZdroje.kt z jvmMain" "$(vzorekCesta core/src/jvmMain/kotlin/cz/ok3nko/pokladna/core/zaloha/CteniZdroje.kt 'u.otevriNeduveryhodnou(n, true, 1)')"
ocekavej 0 "Z14d otevriNeduveryhodnouZapis v CteniZdroje" "$(vzorekCesta "$CD" 'u.otevriNeduveryhodnouZapis(n, 1)')"
ocekavej 1 "Z14d otevriNeduveryhodnouZapis ve shared" "$(vzorekCesta shared/src/commonMain/kotlin/A.kt 'u.otevriNeduveryhodnouZapis(n, 1)')"
ocekavej 1 "Z14d otevriNeduveryhodnou ve shared" "$(vzorekCesta shared/src/commonMain/kotlin/A.kt 'u.otevriNeduveryhodnou(n, true, 1)')"
ocekavej 0 "Z14a CteniZdroje literál"     "$(vzorekCesta "$CD" 'c.dotaz("SELECT rok FROM ciselna_rada LIMIT 2")')"
ocekavej 0 "Z14a CteniZdroje literál a parametry od, do" "$(vzorekCesta "$CD" 'c.dotaz("SELECT id FROM trzba WHERE id BETWEEN ? AND ?", od, doo)')"
ocekavej 0 "Z14a CteniZdroje parametry na řádcích" "$(vzorekCesta "$CD" 'c.dotaz(
    "SELECT id FROM trzba WHERE id BETWEEN ? AND ?",
    od,
    doo,
)')"
ocekavej 1 "Z14a CteniZdroje proměnná"    "$(vzorekCesta "$CD" 'c.dotaz(sql)')"
ocekavej 1 "Z14a CteniZdroje proměnná a parametry" "$(vzorekCesta "$CD" 'c.dotaz(sql, od, doo)')"
ocekavej 1 "Z14a CteniZdroje výraz v parametru" "$(vzorekCesta "$CD" 'c.dotaz("SELECT id FROM trzba WHERE id BETWEEN ? AND ?", od + 1, doo)')"
ocekavej 1 "Z14a CteniZdroje tři parametry" "$(vzorekCesta "$CD" 'c.dotaz("SELECT id FROM trzba WHERE id = ?", a, b, c)')"
ocekavej 1 "Z14a CteniZdroje šablona"      "$(vzorekCesta "$CD" 'c.dotaz("SELECT a FROM t WHERE b = $x", od, doo)')"
ocekavej 1 "Z14a CteniZdroje literál + proměnná" "$(vzorekCesta "$CD" 'c.dotaz("SELECT a FROM t " + x, od, doo)')"
ocekavej 1 "Z14a CteniZdroje reference ::dotaz" "$(vzorekCesta "$CD" 'val f = c::dotaz')"
ocekavej 1 "Z14a CteniZarizeni nesmí mít parametry" "$(vzorekCesta "$CZ" 'c.dotaz("SELECT id FROM trzba WHERE id BETWEEN ? AND ?", od, doo)')"
ocekavej 1 "Z14b CteniZdroje INSERT"       "$(vzorekCesta "$CD" 'c.dotaz("INSERT INTO udalost VALUES (1)")')"
ocekavej 1 "Z14b CteniZdroje ATTACH rozdělený" "$(vzorekCesta "$CD" 'c.dotaz("ATT" + "ACH DATABASE x AS y")')"
ocekavej 1 "Z14b CteniZdroje PRAGMA table_info" "$(vzorekCesta "$CD" 'c.dotaz("PRAGMA table_info(trzba)")')"
ocekavej 1 "Z14b CteniZdroje PRAGMA foreign_keys" "$(vzorekCesta "$CD" 'c.dotaz("PRAGMA foreign_keys=OFF")')"
ocekavej 0 "Z14b CteniZdroje povolené PRAGMA" "$(vzorekCesta "$CD" 'c.dotaz("PRAGMA user_version")')"
ocekavej 0 "Z14a jiný soubor zaloha/ bez kontroly literálu" "$(vzorekCesta core/src/commonMain/kotlin/cz/ok3nko/pokladna/core/zaloha/ZalohaDb.kt 's.dotaz(sql)')"
ocekavej 0 "Z14c deklarace"              "$(vzorekCesta core/src/commonMain/kotlin/cz/ok3nko/pokladna/core/platform/Platforma.kt 'fun ulozStavRady(prostredi: EetEnvironment, stav: StavRady): Boolean')"
# docs/25 kap. 2.6: Z14c nově pro všechny produkční .kt – implementace (fun …) kdekoli, volání jen obal a StavRadyTrezor
ocekavej 0 "Z14c implementace v shared"  "$(vzorekCesta shared/src/commonMain/kotlin/A.kt 'override fun ulozStavRady(p: E, s: S): Boolean = true')"
ocekavej 1 "Z14c volání v shared"        "$(vzorekCesta shared/src/commonMain/kotlin/A.kt 'override fun ulozStavRady(p: E, s: S) = x.ulozStavRady(p, s)')"
K=core/src/commonMain/kotlin/cz/ok3nko/pokladna/core
ocekavej 0 "Z14c obal BezpecnyTrezor"    "$(vzorekCesta $K/platform/BezpecnyTrezor.kt 'fun ulozCasFs(p: E, c: Long) = zapis { t.ulozCasFs(p, c) }')"
ocekavej 0 "Z14c StavRadyTrezor"         "$(vzorekCesta $K/rada/StavRadyTrezor.kt 'trezor.ulozStavRady(p, s); fun poCommitu(s: S) {}')"
ocekavej 1 "Z14c ulozCasFs v zarizeni/"  "$(vzorekCesta $K/zarizeni/KrokZarizeni.kt 'trezor.ulozCasFs(p, t)')"
ocekavej 1 "Z14c StavRadyTrezor v zarizeni/" "$(vzorekCesta $K/zarizeni/KrokZarizeni.kt 'val s: StavRadyTrezor = x')"
ocekavej 1 "Z14c stavRady.poCommitu v zarizeni/" "$(vzorekCesta $K/zarizeni/KrokZarizeni.kt 'core.stavRady.poCommitu(s)')"
ocekavej 0 "Z14c poCommitu v prodej/"    "$(vzorekCesta $K/prodej/ProdejServiceImpl.kt 'core.stavRady.poCommitu(s)')"
ocekavej 0 "Z14c StavRadyTrezor v PokladnaCore" "$(vzorekCesta $K/PokladnaCore.kt 'val stavRady = StavRadyTrezor(t, p)')"
# Z15 [MERGE]: jediné místo přidělení čísla (docs/25 kap. 2.6)
ocekavej 0 "Z15 PrideleniCisla"          "$(vzorekCesta $K/rada/PrideleniCisla.kt 'core.overZarizeniProProdej(); q.zalozitRadu(r, z); q.zvysitRadu(r, z); q.vlozitCislo(a)')"
ocekavej 1 "Z15 zvysitRadu v prodej/"    "$(vzorekCesta $K/prodej/ProdejServiceImpl.kt 'ciselnaRadaQueries.zvysitRadu(r, z)')"
ocekavej 1 "Z15 vlozitCislo v shared"    "$(vzorekCesta shared/src/commonMain/kotlin/A.kt 'q.vlozitCislo(a)')"
ocekavej 1 "Z15 overZarizeniProProdej mimo"  "$(vzorekCesta $K/prodej/ProdejServiceImpl.kt 'core.overZarizeniProProdej()')"
ocekavej 1 "Z15 reference ::overZarizeniProProdej" "$(vzorekCesta $K/PokladnaCore.kt 'val f = this::overZarizeniProProdej')"
ocekavej 0 "Z15 deklarace overZarizeniProProdej" "$(vzorekCesta $K/PokladnaCore.kt 'internal fun overZarizeniProProdej() {}')"
ocekavej 0 "Z15 predProdejem v ProdejServiceImpl" "$(vzorekCesta $K/prodej/ProdejServiceImpl.kt 'with(pc) { predProdejem(); overRezervaciProtiTrezoru(r, z, t) }')"
ocekavej 1 "Z15 predProdejem jinde"      "$(vzorekCesta $K/prodej/Jiny.kt 'with(pc) { predProdejem() }')"
ocekavej 1 "Z15 overRezervaciProtiTrezoru v zarizeni/" "$(vzorekCesta $K/zarizeni/A.kt 'overRezervaciProtiTrezoru (r, z, t)')"
# Z15b: zápisy evidence a konfigurace
ocekavej 1 "Z15b ulozitPokladnu v core"  "$(vzorekCesta $K/rada/VolbaZ.kt 'konfiguraceQueries.ulozitPokladnu(a)')"
ocekavej 0 "Z15b trzbaQueries.vlozit v prodej/" "$(vzorekCesta $K/prodej/ProdejServiceImpl.kt 'trzbaQueries.vlozit(a); q.pouzitRezervaci(t, p); q.propadnout(t, d, p)')"
ocekavej 1 "Z15b trzbaQueries.vlozit jinde" "$(vzorekCesta $K/rada/PrideleniCisla.kt 'trzbaQueries . vlozit(a)')"
ocekavej 1 "Z15b pouzitRezervaci v rada/" "$(vzorekCesta $K/rada/PrideleniCisla.kt 'q.pouzitRezervaci(t, p)')"
ocekavej 0 "Z15b propadnout ve VolbaZ"   "$(vzorekCesta $K/rada/VolbaZ.kt 'q.propadnout(t, d, p); k.zmenitZarizeni(z, i, t); d.novaInstalace(u)')"
ocekavej 1 "Z15b zmenitZarizeni mimo VolbaZ" "$(vzorekCesta $K/prodej/ProdejServiceImpl.kt 'k.zmenitZarizeni(z, i, t)')"
ocekavej 1 "Z15b novaInstalace v PokladnaCore" "$(vzorekCesta $K/PokladnaCore.kt 'dbInfoQueries.novaInstalace(u)')"
ocekavej 0 "Z15b zalozitPokladnu ve VolbaZ" "$(vzorekCesta $K/rada/VolbaZ.kt 'k.zalozitPokladnu(e, j, p, 0, m, t); k.upravitPokladnu(e, j, p, m, t)')"
ocekavej 1 "Z15b zalozitPokladnu v prodej/" "$(vzorekCesta $K/prodej/ProdejServiceImpl.kt 'k.zalozitPokladnu(e, j, p, 0, m, t)')"
ocekavej 1 "Z15b upravitPokladnu v PokladnaCore" "$(vzorekCesta $K/PokladnaCore.kt 'konfiguraceQueries.upravitPokladnu(e, j, p, m, t)')"
ocekavej 1 "Z15b PokladnaDb( v shared"   "$(vzorekCesta shared/src/commonMain/kotlin/A.kt 'val db = PokladnaDb(driver)')"
ocekavej 1 "Z15b PokladnaDb.Schema v androidApp" "$(vzorekCesta androidApp/src/main/kotlin/A.kt 'PokladnaDb.Schema.create(d)')"
ocekavej 1 "Z15b *Queries v shared"      "$(vzorekCesta shared/src/commonMain/kotlin/A.kt 'val q: TrzbaQueries = x')"
# Z15c: surové SQL v literálech mimo db/ (i rozdělené „+“)
ocekavej 1 "Z15c UPDATE ciselna_rada v prodej/" "$(vzorekCesta $K/prodej/A.kt 'd.x("UPDATE ciselna_rada SET posledni = 1")')"
ocekavej 1 "Z15c rozdělený řetězec"      "$(vzorekCesta $K/prodej/A.kt 'val s = "UPDATE " + "ciselna_rada SET posledni = 1"')"
ocekavej 1 "Z15c insert malými v raw"    "$(vzorekCesta shared/src/commonMain/kotlin/A.kt 'val s = """insert into trzba (a) values (1)"""')"
ocekavej 1 "Z15c DELETE FROM udalost"    "$(vzorekCesta $K/zarizeni/A.kt 'val s = "DELETE FROM udalost"')"
ocekavej 1 "Z15c BEGIN"                  "$(vzorekCesta $K/prodej/A.kt 'd.x("BEGIN IMMEDIATE")')"
ocekavej 1 "Z15c SAVEPOINT"              "$(vzorekCesta $K/prodej/A.kt 'd.x("SAVEPOINT sp")')"
ocekavej 0 "Z15c v db/"                  "$(vzorekCesta $K/db/A.kt 'd.x("UPDATE ciselna_rada SET posledni = 1"); d.x("BEGIN")')"
ocekavej 0 "Z15c SELECT a release"       "$(vzorekCesta $K/prodej/A.kt 'val s = "SELECT * FROM trzba"; val b = "release"; val r = "Rollback selhal"')"
# Z15d: driver.execute/executeQuery jen v db/ (výjimka CteniZarizeni.kt); PokladnaCore.kt smí driver jen držet
ocekavej 1 "Z15d driver.execute v prodej/" "$(vzorekCesta $K/prodej/A.kt 'driver.execute(null, sql, 0)')"
ocekavej 1 "Z15d execute(null, …) jiným jménem" "$(vzorekCesta $K/rada/A.kt 'd.execute(null, sql, 0)')"
ocekavej 1 "Z15d executeQuery v shared"  "$(vzorekCesta shared/src/commonMain/kotlin/A.kt 'd.executeQuery(null, sql, m, 0)')"
ocekavej 0 "Z15d v db/"                  "$(vzorekCesta $K/db/A.kt 'driver.execute(null, sql, 0)')"
ocekavej 1 "Z15d executeQuery v PokladnaCore" "$(vzorekCesta $K/PokladnaCore.kt 'driver.executeQuery(null, sql, m, 0)')"
ocekavej 0 "Z15d driver v PokladnaCore"  "$(vzorekCesta $K/PokladnaCore.kt 'internal val driver: SqlDriver = o.driver')"
# Z16: transakce jen v ZapisDb (BranaDb.kt) a migracích (SpravaSchematu.kt)
ocekavej 1 "Z16 .transaction{ v prodej/" "$(vzorekCesta $K/prodej/A.kt 'db.transaction{ x() }')"
ocekavej 1 "Z16 transactionWithResult (" "$(vzorekCesta shared/src/commonMain/kotlin/A.kt 'db.transactionWithResult (false) { x() }')"
ocekavej 0 "Z16 BranaDb"                 "$(vzorekCesta $K/db/BranaDb.kt 'db.transactionWithResult { x() }')"
ocekavej 0 "Z16 SpravaSchematu"          "$(vzorekCesta $K/db/SpravaSchematu.kt 'x.transactionWithResult { blok() }')"
# Dočasná výjimka: v ovladači pro Android jen deklarace (odstranit s vlastním řešením, docs/12)
ADF=core/src/androidMain/kotlin/cz/ok3nko/pokladna/core/db/AndroidDriverFactory.kt
NT='override fun newTransaction(): QueryResult<Transacter.Transaction>'
ocekavej 0 "Z16 deklarace newTransaction v AndroidDriverFactory" "$(vzorekCesta $ADF "$NT {")"
ocekavej 1 "Z16 volání newTransaction() v AndroidDriverFactory" "$(vzorekCesta $ADF 'val t = newTransaction()')"
ocekavej 1 "Z16 transaction { } v AndroidDriverFactory" "$(vzorekCesta $ADF 'db.transaction { x() }')"
ocekavej 1 "Z16 ::transaction v AndroidDriverFactory" "$(vzorekCesta $ADF 'val f = db::transaction')"
ocekavej 1 "Z16 deklarace a volání na jednom řádku" "$(vzorekCesta $ADF "$NT = d.newTransaction()")"
ocekavej 1 "Z16 deklarace newTransaction v jiném souboru db/" "$(vzorekCesta $K/db/A.kt "$NT {")"
ocekavej 1 "Z16 deklarace v AndroidDriverFactory mimo androidMain" "$(vzorekCesta $K/db/AndroidDriverFactory.kt "$NT {")"
# Stejná dočasná výjimka pro driver kopie obnovy na iOS (autor 24. 12. 2026, docs/53 kap. 4.2)
IDF=core/src/iosMain/kotlin/cz/ok3nko/pokladna/core/db/IosDriverFactory.kt
ocekavej 0 "Z16 deklarace newTransaction v IosDriverFactory" "$(vzorekCesta $IDF "$NT {")"
ocekavej 1 "Z16 volání newTransaction() v IosDriverFactory" "$(vzorekCesta $IDF 'val t = newTransaction()')"
ocekavej 1 "Z16 transaction { } v IosDriverFactory" "$(vzorekCesta $IDF 'db.transaction { x() }')"
ocekavej 1 "Z16 deklarace a volání na jednom řádku v IosDriverFactory" "$(vzorekCesta $IDF "$NT = d.newTransaction()")"
ocekavej 1 "Z16 ::transaction v IosDriverFactory" "$(vzorekCesta $IDF 'val f = db::transaction')"
ocekavej 1 "Z16 deklarace v IosDriverFactory mimo iosMain" "$(vzorekCesta $K/db/IosDriverFactory.kt "$NT {")"
ocekavej 1 "Z16 deklarace v IosDriverFactory v iosTest" "$(vzorekCesta core/src/iosTest/kotlin/cz/ok3nko/pokladna/core/db/IosDriverFactory.kt "$NT {")"
ocekavej 1 "Z16 deklarace v jiném souboru iosMain/db" "$(vzorekCesta core/src/iosMain/kotlin/cz/ok3nko/pokladna/core/db/DriverObnovyIos.kt "$NT {")"
# Tester 5a: další tvary, které Z15c/Z15d/Z16 chytají (regrese)
ocekavej 1 "Z15c identifikátor v uvozovkách" "$(vzorekCesta $K/prodej/A.kt 'val s = "UPDATE \"ciselna_rada\" SET posledni = 0"')"
ocekavej 1 "Z15c main.tabulka"           "$(vzorekCesta $K/prodej/A.kt 'val s = "UPDATE main.ciselna_rada SET posledni = 0"')"
ocekavej 1 "Z15c [tabulka]"              "$(vzorekCesta $K/prodej/A.kt 'val s = "DELETE FROM [cislo_dokladu]"')"
ocekavej 1 "Z15c escape \\u0020"         "$(vzorekCesta $K/rada/A.kt 'val s = "INSERT\u0020INTO\u0020udalost VALUES (1)"')"
ocekavej 1 "Z15c velká písmena tabulky"  "$(vzorekCesta $K/prodej/A.kt 'val s = "update CISELNA_RADA set posledni = 0"')"
ocekavej 1 "Z15c END TRANSACTION"        "$(vzorekCesta $K/prodej/A.kt 'val s = "END TRANSACTION"')"
ocekavej 1 "Z15c COMMIT;"                "$(vzorekCesta $K/prodej/A.kt 'val s = "COMMIT;"')"
ocekavej 1 "Z15c ROLLBACK TO / RELEASE"  "$(vzorekCesta $K/prodej/A.kt 'val a = "ROLLBACK TO sp"; val b = "RELEASE sp"')"
ocekavej 1 "Z15c raw BEGIN přes řádky"   "$(vzorekCesta $K/prodej/A.kt 'val s = """
BEGIN IMMEDIATE
"""')"
ocekavej 1 "Z15d executeQuery s mezerou" "$(vzorekCesta $K/prodej/A.kt 'd.executeQuery (null, s, m, 0)')"
ocekavej 1 "Z16 transaction(noEnclosing)" "$(vzorekCesta $K/prodej/A.kt 'db.transaction(noEnclosing = true) { x() }')"
ocekavej 0 "Z15c/d/16 bez hlášení: executeAsOne, zapisovaTransakce, oddělené literály" "$(vzorekCesta $K/prodej/A.kt 'val x = q.executeAsOne(); zapis.zapisovaTransakce { }; val s = "INSERT_KEY"; val p = "pokladna"; val t = "Updated: pokladna"')"

# Review kódu 5a (bezpecak 1, 2; oponent N6): driver mimo db/, Z17 zápis auditu, Z14c jen stavRady.poCommitu
ocekavej 1 "Z15d driver mimo db/"        "$(vzorekCesta $K/prodej/A.kt 'val d = core.driver')"
ocekavej 1 "Z15d typ SqlDriver v shared" "$(vzorekCesta shared/src/commonMain/kotlin/A.kt 'fun f(d: SqlDriver) = d')"
ocekavej 0 "Z15d driver v PrideleniCisla" "$(vzorekCesta $K/rada/PrideleniCisla.kt 'check(core.driver.currentTransaction() != null)')"
ocekavej 1 "Z17 udalostQueries.zapsat v prodej/" "$(vzorekCesta $K/prodej/ProdejServiceImpl.kt 'udalostQueries.zapsat(t, typ, "potvrzeno")')"
ocekavej 1 "Z17 reference ::zapsat"     "$(vzorekCesta $K/rada/PrideleniCisla.kt 'val f = udalostQueries::zapsat')"
ocekavej 1 "Z17 literál potvrzeno; mimo AuditProdeje" "$(vzorekCesta $K/rada/PrideleniCisla.kt 'val p = "potvrzeno;duvod=X"')"
ocekavej 0 "Z17 AuditProdeje"            "$(vzorekCesta $K/prodej/AuditProdeje.kt 'db.udalostQueries.zapsat(t, typ, d); const val P = "potvrzeno;"')"
ocekavej 0 "Z17 KrokZarizeni"            "$(vzorekCesta $K/zarizeni/KrokZarizeni.kt 'udalostQueries.zapsat(t, typ, d)')"
# review 5b (bezpecak 1): propadnutí po restartu řady jen z volby Z, literál ;restart=1 jen AuditProdeje.kt
ocekavej 0 "Z17 cisloPropadloPoRestartu ve VolbaZ" "$(vzorekCesta $K/rada/VolbaZ.kt 'AuditProdeje.cisloPropadloPoRestartu(this, p, t)')"
ocekavej 0 "Z17 deklarace cisloPropadloPoRestartu" "$(vzorekCesta $K/prodej/AuditProdeje.kt 'fun cisloPropadloPoRestartu(db: D, p: String, t: Long) { d = ";restart=1" }')"
ocekavej 1 "Z17 cisloPropadloPoRestartu v prodej/" "$(vzorekCesta $K/prodej/ProdejServiceImpl.kt 'AuditProdeje.cisloPropadloPoRestartu(this, p, t)')"
ocekavej 1 "Z17 literál ;restart=1 mimo AuditProdeje" "$(vzorekCesta $K/rada/VolbaZ.kt 'val d = "porad=$p;duvod=NEDOKONCENO;restart=1"')"
# Q5 A: audit QR po restartu jen AuditProdeje.kt (výčet v model/Vycty.kt)
ocekavej 0 "Z17 QR_PO_RESTARTU v AuditProdeje" "$(vzorekCesta $K/prodej/AuditProdeje.kt 'val T = TypUdalosti.QR_PO_RESTARTU')"
ocekavej 0 "Z17 QR_PO_RESTARTU ve výčtu" "$(vzorekCesta $K/model/Vycty.kt 'QR_PO_RESTARTU("QR_PO_RESTARTU"),')"
ocekavej 1 "Z17 QR_PO_RESTARTU v ProdejServiceImpl" "$(vzorekCesta $K/prodej/ProdejServiceImpl.kt 'udalostQueries.zapsat(t, TypUdalosti.QR_PO_RESTARTU, d)')"
ocekavej 1 "Z17 QR_PO_RESTARTU ve VolbaZ" "$(vzorekCesta $K/rada/VolbaZ.kt 'val t = TypUdalosti.QR_PO_RESTARTU')"
# PR 7a, Q6 A: značka neúplné kontroly hodin jen v AuditProdeje.kt
ocekavej 0 "Z17 hodiny=NEUPLNE v AuditProdeje" "$(vzorekCesta $K/prodej/AuditProdeje.kt 'val d = "qr;porad=$p;hodiny=NEUPLNE"')"
ocekavej 1 "Z17 hodiny=NEUPLNE v ProdejServiceImpl" "$(vzorekCesta $K/prodej/ProdejServiceImpl.kt 'val d = "qr;porad=$p;hodiny=NEUPLNE"')"
ocekavej 1 "Z17 hodiny=NEUPLNE v PrideleniCisla" "$(vzorekCesta $K/rada/PrideleniCisla.kt 'val d = "qr;porad=$p;hodiny=NEUPLNE"')"
ocekavej 1 "Z17 hodiny=NEUPLNE v StavRadyTrezor" "$(vzorekCesta $K/rada/StavRadyTrezor.kt 'zapsat(t, X, "hodiny=NEUPLNE")')"
# review 5b (bezpecak D3): zápis auditu QR po restartu jen z ProdejServiceImpl.kt; čtecí label je volný
ocekavej 0 "Z17 AuditProdeje.qrPoRestartu* v ProdejServiceImpl" "$(vzorekCesta $K/prodej/ProdejServiceImpl.kt 'AuditProdeje.zaplacenoPredRestartem(this, p, t); AuditProdeje.qrPoRestartuOdmitnuta(this, p, t)')"
ocekavej 1 "Z17 AuditProdeje.qrPoRestartuZaevidovana ve VolbaZ" "$(vzorekCesta $K/rada/VolbaZ.kt 'AuditProdeje.qrPoRestartuZaevidovana(this, n, p, t)')"
ocekavej 1 "Z17 AuditProdeje.zaplacenoPredRestartem v PrideleniCisla" "$(vzorekCesta $K/rada/PrideleniCisla.kt 'AuditProdeje . zaplacenoPredRestartem(this, p, t)')"
ocekavej 1 "Z17 reference ::qrPoRestartuOdmitnuta" "$(vzorekCesta $K/PokladnaCore.kt 'val f = AuditProdeje::qrPoRestartuOdmitnuta')"
ocekavej 0 "Z17 label zaplacenoPredRestartem ve VolbaZ" "$(vzorekCesta $K/rada/VolbaZ.kt 'ciselnaRadaQueries.zaplacenoPredRestartem(p).executeAsOne()')"
ocekavej 0 "Z14c parametr poCommitu mimo prodej/" "$(vzorekCesta $K/rada/A.kt 'fun f(poCommitu: () -> Unit) = poCommitu()')"
ocekavej 1 "Z14c reference ::poCommitu"  "$(vzorekCesta $K/zarizeni/A.kt 'val f = stavRady::poCommitu')"
# docs/31 kap. 5.5 (PR 4b): audit a zápis certifikátu jen v konfigurace/SpravaCertifikatuImpl.kt
ocekavej 0 "Z17 audit certifikátu v SpravaCertifikatuImpl" "$(vzorekCesta $K/konfigurace/SpravaCertifikatuImpl.kt 'udalostQueries.zapsatImportCertifikatu(t, d); udalostQueries.zapsatAktivaciCertifikatu(t, d); certifikatQueries.deaktivovat(); certifikatQueries.aktivovat(id)')"
ocekavej 1 "Z17 zapsatAktivaciCertifikatu mimo import" "$(vzorekCesta $K/rada/VolbaZ.kt 'udalostQueries.zapsatAktivaciCertifikatu(t, d)')"
ocekavej 1 "Z17 reference ::zapsatImportCertifikatu" "$(vzorekCesta $K/PokladnaCore.kt 'val f = db.udalostQueries::zapsatImportCertifikatu')"
ocekavej 1 "Z17 certifikatQueries.aktivovat mimo import" "$(vzorekCesta $K/PokladnaCore.kt 'db.certifikatQueries . aktivovat(id)')"
ocekavej 1 "Z17 certifikatQueries.vlozit mimo import" "$(vzorekCesta $K/konfigurace/SpravaCertifikatu.kt 'certifikatQueries.vlozit(a, b)')"
ocekavej 1 "Z17 TypUdalosti.CERTIFIKAT_AKTIVACE v zapsat" "$(vzorekCesta $K/rada/VolbaZ.kt 'udalostQueries.zapsat(t, TypUdalosti.CERTIFIKAT_AKTIVACE, d)')"
ocekavej 1 "Z17 TypUdalosti . CERTIFIKAT_IMPORT s mezerami" "$(vzorekCesta $K/PokladnaCore.kt 'val t = TypUdalosti . CERTIFIKAT_IMPORT')"
ocekavej 1 "Z17 import CERTIFIKAT_AKTIVACE" "$(vzorekCesta $K/prodej/A.kt 'import cz.ok3nko.pokladna.core.model.TypUdalosti.CERTIFIKAT_AKTIVACE')"
ocekavej 0 "Z17 TypUdalosti.CERTIFIKAT_* v importu certifikátu" "$(vzorekCesta $K/konfigurace/SpravaCertifikatuImpl.kt 'val t = TypUdalosti.CERTIFIKAT_IMPORT')"
ocekavej 0 "Z17 CERTIFIKAT_* ve výčtu" "$(vzorekCesta $K/model/Vycty.kt 'CERTIFIKAT_AKTIVACE("CERTIFIKAT_AKTIVACE"), val x = TypUdalosti.CERTIFIKAT_IMPORT')"
ocekavej 0 "Z17 čtení řezu ve frontě labely s typem v SQL" "$(vzorekCesta $K/fronta/RepozitarFronty.kt 'udalostQueries.posledniAktivaceCertifikatu(p); udalostQueries.posledniOpakovanyImport(p)')"
ocekavej 1 "Z17 TypUdalosti.CERTIFIKAT_AKTIVACE ve frontě" "$(vzorekCesta $K/fronta/RepozitarFronty.kt 'udalostQueries.posledniTypuSPrefixem(TypUdalosti.CERTIFIKAT_AKTIVACE, p)')"
ocekavej 1 "Z17 TypUdalosti.CERTIFIKAT_IMPORT ve frontě" "$(vzorekCesta $K/fronta/RepozitarFronty.kt 'udalostQueries.posledniTypuSPrefixem(TypUdalosti.CERTIFIKAT_IMPORT, p)')"
ocekavej 1 "Z17 zápis CERTIFIKAT_AKTIVACE ve frontě přes zapsat" "$(vzorekCesta $K/fronta/RepozitarFronty.kt 'udalostQueries.zapsat(t, TypUdalosti.CERTIFIKAT_AKTIVACE, d)')"
ocekavej 1 "Z17 zápis CERTIFIKAT_AKTIVACE ve frontě labelem" "$(vzorekCesta $K/fronta/RepozitarFronty.kt 'udalostQueries.zapsatAktivaciCertifikatu(t, d)')"
ocekavej 0 "Z17 čtení certifikátu volné" "$(vzorekCesta $K/rada/VolbaZ.kt 'certifikatQueries.aktivni().executeAsOneOrNull()')"

# Známé chyby kontroly (tester 5a, obdoba @Ignore): obejití Z15c/Z15d/Z16 a falešná hlášení. Nepočítají se do
# selhání; když se kontrola opraví, samotest vyzve přesunout vzorek do ocekavej. Hlavní ochrana jsou triggery DB.
zname=0
znamaChyba() {
  local kod=$1 popis=$2 soubor=$3 rc
  set +e
  KONTROLA_SQL_POVOLENO="$tmp/povoleno.txt" KONTROLA_SQL_KOREN="$tmp" perl "$pl" "$soubor" >/dev/null 2>&1
  rc=$?
  set -e
  if [ "$rc" -eq "$kod" ]; then
    # opravená známá chyba = samotest selže, dokud se vzorek nepřesune do ocekavej (oponent N5)
    echo "samotest SELHAL: známá chyba opravena, přesuň vzorek do ocekavej: $popis"
    selhalo=$((selhalo + 1))
  else
    zname=$((zname + 1))
  fi
}
# obejití (správně má hlásit = 1)
znamaChyba 1 "Z15d pojmenované argumenty + šablona tabulky" "$(vzorekCesta $K/prodej/A.kt 'd.execute(identifier = null, sql = "UPDATE $t SET posledni = 0", parameters = 0)')"
ocekavej 1 "Z15d execute bez tečky (with(driver))" "$(vzorekCesta $K/prodej/A.kt 'with(driver) { execute(null, sql, 0) }')"
znamaChyba 1 "Z15d identifikátor v proměnné" "$(vzorekCesta $K/prodej/A.kt 'val id: Int? = null; d.execute(id, sql, 0)')"
ocekavej 1 "Z15d reference SqlDriver::execute" "$(vzorekCesta $K/prodej/A.kt 'val e = SqlDriver::execute')"
ocekavej 1 "Z16 driver.newTransaction()" "$(vzorekCesta $K/prodej/A.kt 'val tx = driver.newTransaction()')"
ocekavej 1 "Z16 reference ::transaction" "$(vzorekCesta $K/prodej/A.kt 'val f = db::transaction')"
ocekavej 1 "Z16 transactionWithResult<T> {" "$(vzorekCesta $K/prodej/A.kt 'db.transactionWithResult<Int> { 1 }')"
znamaChyba 1 "Z15c šablona s literálem \${\"…\"}" "$(vzorekCesta $K/prodej/A.kt 'val s = "UPDATE ${"ciselna_rada"} SET posledni = 0"')"
znamaChyba 1 "Z15c .plus()" "$(vzorekCesta $K/prodej/A.kt 'val s = "UPDATE ".plus("ciselna_rada SET posledni = 0")')"
znamaChyba 1 "Z15c buildString/append" "$(vzorekCesta $K/prodej/A.kt 'val s = buildString { append("UPDATE "); append("ciselna_rada") }')"
znamaChyba 1 "Z15c tabulka v proměnné" "$(vzorekCesta $K/prodej/A.kt 'val s = "UPDATE " + tabulka + " SET posledni = 0"')"
znamaChyba 1 "Z14c poCommitu přes with(core.stavRady)" "$(vzorekCesta $K/zarizeni/A.kt 'with(core.stavRady) { poCommitu(s) }')"
ocekavej 1 "Z15c BEGIN; s dalším příkazem" "$(vzorekCesta $K/prodej/A.kt 'val s = "BEGIN; UPDATE x SET a = 1"')"
# docs/28 kap. 14.3 (PR 6): Z17 fronta, Z18, Z14c ZapisCasuFs
ocekavej 0 "Z17 AuditFronty"             "$(vzorekCesta $K/fronta/AuditFronty.kt 'db.udalostQueries.zapsat(t, typ, d)')"
ocekavej 1 "Z17 zápis udalost ve FrontaEet" "$(vzorekCesta $K/fronta/FrontaEet.kt 'db.udalostQueries.zapsat(t, typ, d)')"
ocekavej 0 "Z17 zdroj=POTVRZENI v HlidaniCasuZaklad" "$(vzorekCesta $K/cas/HlidaniCasuZaklad.kt 'val d = "zdroj=POTVRZENI;odchylka=$o"')"
ocekavej 1 "Z17 zdroj=POTVRZENI ve frontě" "$(vzorekCesta $K/fronta/AuditFronty.kt 'val d = "zdroj=POTVRZENI;odchylka=1"')"
ocekavej 1 "Z17 literál potvrzeno; v cas/" "$(vzorekCesta $K/cas/HlidaniCasuZaklad.kt 'val p = "potvrzeno;duvod="')"
ocekavej 0 "Z18 zápisové labely v RepozitarFronty" "$(vzorekCesta $K/fronta/RepozitarFronty.kt 'pokusQueries.zahajit(a); trzbaQueries.potvrdit(p, d, i); pokusQueries.prerusit(t, i)')"
ocekavej 1 "Z18 ukoncit ve FrontaEet"    "$(vzorekCesta $K/fronta/FrontaEet.kt 'db.pokusQueries.ukoncit(s)')"
ocekavej 1 "Z18 odmitnout v prodej/"     "$(vzorekCesta $K/prodej/A.kt 'trzbaQueries . odmitnout(id)')"
ocekavej 1 "Z18 reference ::zrusitBackoffKodu8" "$(vzorekCesta $K/rada/A.kt 'val f = trzbaQueries::zrusitBackoffKodu8')"
ocekavej 0 "Z18 prerusitBezici (T8) v db/" "$(vzorekCesta $K/db/OtevreniDb.kt 'pokusQueries.prerusitBezici(t)')"
ocekavej 0 "Z18 konstanty B-2 v PolitikaProstredi" "$(vzorekCesta $K/fronta/PolitikaProstredi.kt 'vyhodnotPro(p, r, OVERENI_PODPISU_ODPOVEDI, OSTRY_PROVOZ_CORE)')"
ocekavej 1 "Z18 OVERENI_PODPISU_ODPOVEDI ve FrontaEet" "$(vzorekCesta $K/fronta/FrontaEet.kt 'if (OVERENI_PODPISU_ODPOVEDI) x()')"
ocekavej 1 "Z18 vyhodnotPro mimo testy"  "$(vzorekCesta $K/PokladnaCore.kt 'PolitikaProstredi.vyhodnotPro(p, r, true, true)')"
ET=eet/src/commonMain/kotlin/cz/ok3nko/eet/transport/EetTransport.kt
ocekavej 0 "Z18 konstanta B-2 v eet (fáze 5)" "$(vzorekCesta $ET 'const val OVERENI_PODPISU_ODPOVEDI = true')"
ocekavej 0 "Z18 konstanta B-2 v core (fáze 5)" "$(vzorekCesta $K/fronta/PolitikaProstredi.kt 'internal const val OSTRY_PROVOZ_CORE = true')"
ocekavej 1 "Z18 konstanta B-2 v eet bez const" "$(vzorekCesta $ET 'val OVERENI_PODPISU_ODPOVEDI = true')"
ocekavej 1 "Z18 konstanta B-2 v eet getterem" "$(vzorekCesta $ET 'val OVERENI_PODPISU_ODPOVEDI: Boolean get() = x')"
ocekavej 1 "Z18 konstanta B-2 v eet var"  "$(vzorekCesta $ET 'var OVERENI_PODPISU_ODPOVEDI = true')"
ocekavej 1 "Z18 druhá konstanta B-2 v eet" "$(vzorekCesta eet/src/commonMain/kotlin/A.kt 'const val OVERENI_PODPISU_ODPOVEDI = true')"
ocekavej 1 "Z18 konstanta core v eet souboru" "$(vzorekCesta $ET 'const val OSTRY_PROVOZ_CORE = true')"
ocekavej 1 "Z18 konstanta core bez const" "$(vzorekCesta $K/fronta/PolitikaProstredi.kt 'internal val OSTRY_PROVOZ_CORE get() = true')"
ocekavej 1 "Z18 funkce OSTRY_PROVOZ_CORE" "$(vzorekCesta $K/fronta/PolitikaProstredi.kt 'fun OSTRY_PROVOZ_CORE() = true')"
ocekavej 1 "Z18 konstanta B-2 ve shared" "$(vzorekCesta shared/src/commonMain/kotlin/A.kt 'const val OSTRY_PROVOZ_CORE = true')"
ocekavej 0 "Z18 branaB2OtevrenaPro v EetTransport" "$(vzorekCesta $ET 'branaB2OtevrenaPro(prostredi, OVERENI_PODPISU_ODPOVEDI)')"
ocekavej 1 "Z18 branaB2OtevrenaPro v odesílači" "$(vzorekCesta eet/src/commonMain/kotlin/cz/ok3nko/eet/odesilani/KtorEetOdesilac.kt 'require(branaB2OtevrenaPro(p, true))')"
ocekavej 1 "Z18 overeniPovolenoPro mimo testy" "$(vzorekCesta $K/overeni/A.kt 'PolitikaProstredi.overeniPovolenoPro(p, true, true)')"
ocekavej 1 "Z18 qrZakazanoPro mimo testy" "$(vzorekCesta $K/prodej/A.kt 'PolitikaProstredi.qrZakazanoPro(p, true)')"
ocekavej 1 "Z18 QR_V_PRODUKCI mimo PolitikaProstredi" "$(vzorekCesta $K/prodej/A.kt 'if (PolitikaProstredi.QR_V_PRODUKCI) x()')"
ocekavej 0 "Z18 QR_V_PRODUKCI v PolitikaProstredi" "$(vzorekCesta $K/fronta/PolitikaProstredi.kt 'internal const val QR_V_PRODUKCI = true')"
ocekavej 0 "Z18 vytvor ve FrontaEet"     "$(vzorekCesta $K/fronta/FrontaEet.kt 'p.odesilace.vytvor(prostredi)')"
ocekavej 1 "Z18 vytvor v PokladnaCore"   "$(vzorekCesta $K/PokladnaCore.kt 'eet.odesilace.vytvor(prostredi)')"
ocekavej 0 "Z18 klasifikace se zdrojem"  "$(vzorekCesta $K/fronta/FrontaEet.kt 'val v = Klasifikace.vyhodnot(o, z.uuidZpravy, core.prostredi, podpisOveren)')"
ocekavej 1 "Z18 klasifikace s literálem true" "$(vzorekCesta $K/fronta/FrontaEet.kt 'val v = Klasifikace.vyhodnot(o, z.uuidZpravy, p, true)')"
ocekavej 1 "Z18 klasifikace mimo FrontaEet" "$(vzorekCesta $K/fronta/A.kt 'Klasifikace.vyhodnot(o, u, p, podpisOveren)')"
ocekavej 0 "Z18 podpisOveren ze zdroje"  "$(vzorekCesta $K/fronta/FrontaEet.kt 'val podpisOveren: Boolean? = zdrojOvereni.overeno(o)')"
ocekavej 1 "Z18 podpisOveren literálem"  "$(vzorekCesta $K/fronta/FrontaEet.kt 'val podpisOveren: Boolean? = true')"
ocekavej 1 "Z18 podpisOveren jinou funkcí" "$(vzorekCesta $K/fronta/FrontaEet.kt 'val podpisOveren = mujZdroj.overeno(o)')"
ocekavej 0 "Z18 PrijetiFs(podpisOveren = podpisOveren)" "$(vzorekCesta $K/fronta/FrontaEet.kt 'PrijetiFs(a, fsNemohlVidet = p, podpisOveren = podpisOveren)')"
ocekavej 1 "Z18 PrijetiFs(podpisOveren = true)" "$(vzorekCesta $K/fronta/FrontaEet.kt 'PrijetiFs(a, podpisOveren = true)')"
ocekavej 1 "Z18 podpisOveren = true v cas/" "$(vzorekCesta $K/cas/A.kt 'PrijetiFs(a, podpisOveren = true)')"
ocekavej 0 "Z18 sloupec podpis_overen v RepozitarFronty" "$(vzorekCesta $K/fronta/RepozitarFronty.kt 'ukoncit(podpisOveren = overeno?.cislo(), id = 1)')"
ocekavej 0 "Z18 VYCHOZI v ZdrojOvereniPodpisu" "$(vzorekCesta $K/fronta/ZdrojOvereniPodpisu.kt 'val VYCHOZI = ZdrojOvereniPodpisu { null }')"
ocekavej 1 "Z18 lambda ZdrojOvereniPodpisu { true }" "$(vzorekCesta $K/PokladnaCore.kt 'val z = ZdrojOvereniPodpisu { true }')"
ocekavej 1 "Z18 object : ZdrojOvereniPodpisu" "$(vzorekCesta $K/fronta/FrontaEet.kt 'val z = object : ZdrojOvereniPodpisu { override fun overeno(o: O) = true }')"
ocekavej 1 "Z18 class : ZdrojOvereniPodpisu" "$(vzorekCesta $K/fronta/A.kt 'class Z(val x: Int) : ZdrojOvereniPodpisu {')"
ocekavej 0 "Z18 parametr typu ZdrojOvereniPodpisu" "$(vzorekCesta $K/fronta/FrontaEet.kt 'class F(private val zdrojOvereni: ZdrojOvereniPodpisu, val x: Int)')"
ocekavej 0 "Z18 výběr zdroje v PokladnaCore" "$(vzorekCesta $K/PokladnaCore.kt 'ZdrojOvereniPodpisu.zdrojOvereniPro(prostredi)')"
ocekavej 0 "Z18 zdrojOvereni v PokladnaCore ze zdrojOvereniPro" "$(vzorekCesta $K/PokladnaCore.kt 'FrontaEet(p = eet, zdrojOvereni = nastaveniFronty.zdrojOvereni ?: ZdrojOvereniPodpisu.zdrojOvereniPro(prostredi), n = x)')"
ocekavej 1 "Z18 zdrojOvereni lambdou v PokladnaCore" "$(vzorekCesta $K/PokladnaCore.kt 'FrontaEet(p = eet, zdrojOvereni = { true }, n = x)')"
ocekavej 1 "Z18 zdrojOvereni referencí ve frontě" "$(vzorekCesta $K/fronta/A.kt 'val f = FrontaEet(zdrojOvereni = ::vzdy)')"
ocekavej 1 "Z18 NastaveniFronty s argumenty" "$(vzorekCesta $K/PokladnaCore.kt 'val n = NastaveniFronty(zdrojOvereni = z)')"
ocekavej 1 "Z18 NastaveniFronty v shared"   "$(vzorekCesta shared/src/commonMain/kotlin/A.kt 'haky.fronta = NastaveniFronty(pasivni = true)')"
ocekavej 0 "Z18 NastaveniFronty() a deklarace" "$(vzorekCesta $K/fronta/NastaveniFronty.kt 'internal class NastaveniFronty(val pasivni: Boolean = false); val n: NastaveniFronty = NastaveniFronty()')"
ocekavej 1 "Z18 pasivni = true"          "$(vzorekCesta $K/db/OtevreniDb.kt 'val x = Nastaveni(pasivni = true)')"
ocekavej 1 "Z18 hakPoZabrani ="          "$(vzorekCesta $K/PokladnaCore.kt 'frontaImpl.hakPoZabrani = { it?.cancel() }')"
ocekavej 1 "Z18 .hak ="                  "$(vzorekCesta $K/PokladnaCore.kt 'frontaImpl.repo.hak = { }')"
ocekavej 0 "Z18 deklarace hak"           "$(vzorekCesta $K/fronta/RepozitarFronty.kt 'internal var hak: ((F) -> Unit)? = null; internal var hakPoZabrani: ((Job?) -> Unit)? = null')"
ocekavej 0 "Z18 FrontaEet v PokladnaCore se zdrojOvereniPro" "$(vzorekCesta $K/PokladnaCore.kt 'val f = FrontaEet(prostredi = p, zmeny = d.zmeny(*T), zdrojOvereni = nastaveniFronty.zdrojOvereni ?: ZdrojOvereniPodpisu.zdrojOvereniPro(prostredi), n = x)')"
ocekavej 1 "Z18 FrontaEet poziční lambda" "$(vzorekCesta $K/PokladnaCore.kt 'val f = FrontaEet(prostredi, rezim, zapis, logger, { true })')"
ocekavej 1 "Z18 FrontaEet poziční reference" "$(vzorekCesta $K/PokladnaCore.kt 'val f = FrontaEet(prostredi, rezim, logger, ::vzdy)')"
ocekavej 1 "Z18 FrontaEet mimo PokladnaCore" "$(vzorekCesta $K/fronta/A.kt 'val f = FrontaEet(zdrojOvereni = ZdrojOvereniPodpisu.zdrojOvereniPro(prostredi))')"
ocekavej 1 "Z18 reference ::FrontaEet" "$(vzorekCesta $K/PokladnaCore.kt 'val k = ::FrontaEet')"
ocekavej 0 "Z18 deklarace FrontaEet"   "$(vzorekCesta $K/fronta/FrontaEet.kt 'internal class FrontaEet(private val p: P, n: N = NastaveniFronty())')"
ocekavej 1 "Z18 alias importu FrontaEet" "$(vzorekCesta $K/PokladnaCore.kt 'import cz.ok3nko.pokladna.core.fronta.FrontaEet as F')"
ocekavej 1 "Z18 alias importu ZdrojOvereniPodpisu" "$(vzorekCesta shared/src/commonMain/kotlin/A.kt 'import cz.ok3nko.pokladna.core.fronta.ZdrojOvereniPodpisu as Z')"
ocekavej 0 "Z18 import bez aliasu"     "$(vzorekCesta $K/PokladnaCore.kt 'import cz.ok3nko.pokladna.core.fronta.FrontaEet')"
ocekavej 0 "Z18 PodpisProcesu VYCHOZI"   "$(vzorekCesta $K/fronta/PodpisProcesu.kt 'val VYCHOZI = PodpisProcesu(d, c, l)')"
ocekavej 1 "Z18 vlastní PodpisProcesu"   "$(vzorekCesta $K/PokladnaCore.kt 'val p = PodpisProcesu(d, c, l)')"
ocekavej 1 "Z18 e.message ve frontě"     "$(vzorekCesta $K/fronta/FrontaEet.kt 'log.w { "x: ${e.message}" }')"
ocekavej 1 "Z18 throwable = v cas/"      "$(vzorekCesta $K/cas/A.kt 'log.w(throwable = e) { "x" }')"
ocekavej 0 "Z18 .message mimo frontu"    "$(vzorekCesta $K/prodej/A.kt 'val m = x.message')"
ocekavej 0 "Z14c ZapisCasuFs v cas/ a StavRadyTrezor" "$(vzorekCesta $K/cas/HlidaniCasuZaklad.kt 'zapisCasuFs.poPrijeti(p.datPrijS)')"
ocekavej 0 "Z14c ZapisCasuFs v PokladnaCore" "$(vzorekCesta $K/PokladnaCore.kt 'val z: ZapisCasuFs = stavRady')"
ocekavej 1 "Z14c poPrijeti ve frontě"    "$(vzorekCesta $K/fronta/FrontaEet.kt 'core.stavRady.poPrijeti(d)')"
# docs/29 kap. 12 (PR 8): Z17 detail času, potvrzeniKotvou, Z19 hranice balíčku cas, Z14c v cas/
ocekavej 0 "Z17 zdroj=FS v AuditCasu"    "$(vzorekCesta $K/cas/AuditCasu.kt 'val d = "zdroj=FS;pasmo=OK"')"
ocekavej 0 "Z17 zdroj=FS v AuditProdeje" "$(vzorekCesta $K/prodej/AuditProdeje.kt 'val d = P + "duvod=x;zdroj=FS;pokus=1"')"
ocekavej 1 "Z17 zdroj=FS v HlidaniCasuZaklad" "$(vzorekCesta $K/cas/HlidaniCasuZaklad.kt 'val d = "zdroj=FS;pasmo=OK"')"
ocekavej 1 "Z17 zdroj=FS ve frontě"      "$(vzorekCesta $K/fronta/AuditFronty.kt 'val d = "zdroj=FS;pasmo=OK"')"
ocekavej 1 "Z17 zdroj=FS v PrideleniCisla" "$(vzorekCesta $K/rada/PrideleniCisla.kt 'val d = P + "duvod=x;zdroj=FS"')"
ocekavej 0 "Z17 zdroj=TRZBA v AuditCasu" "$(vzorekCesta $K/cas/AuditCasu.kt 'val d = "zdroj=TRZBA;pokus=1"')"
ocekavej 1 "Z17 zdroj=TRZBA v AuditProdeje" "$(vzorekCesta $K/prodej/AuditProdeje.kt 'val d = "zdroj=TRZBA;pokus=1"')"
ocekavej 1 "Z17 zdroj=TRZBA ve frontě"   "$(vzorekCesta $K/fronta/FrontaEet.kt 'val d = "zdroj=TRZBA;pokus=1"')"
ocekavej 0 "Z17 zdroj=TREZOR v AuditProdeje" "$(vzorekCesta $K/prodej/AuditProdeje.kt 'val d = "zdroj=TREZOR;rok=1"')"
ocekavej 1 "Z17 zdroj=TREZOR v cas/"     "$(vzorekCesta $K/cas/AuditCasu.kt 'val d = "zdroj=TREZOR;rok=1"')"
ocekavej 1 "Z17 zdroj=ZAPLACENO mimo AuditProdeje" "$(vzorekCesta $K/prodej/ProdejServiceImpl.kt 'val d = "zdroj=ZAPLACENO;porad=1"')"
ocekavej 0 "Z17 potvrzeniKotvou v PrideleniCisla" "$(vzorekCesta $K/rada/PrideleniCisla.kt 'AuditProdeje.potvrzeniKotvou(this, d, t, a, b, p)')"
ocekavej 0 "Z17 deklarace potvrzeniKotvou" "$(vzorekCesta $K/prodej/AuditProdeje.kt 'fun potvrzeniKotvou(db: D, d: X, t: Long, a: Long, b: Long, p: Long) {}')"
ocekavej 1 "Z17 potvrzeniKotvou ve VolbaZ" "$(vzorekCesta $K/rada/VolbaZ.kt 'AuditProdeje.potvrzeniKotvou(this, d, t, a, b, p)')"
ocekavej 1 "Z17 potvrzeniKotvou v cas/"  "$(vzorekCesta $K/cas/HlidaniCasuZaklad.kt 'AuditProdeje.potvrzeniKotvou(db, d, t, a, b, p)')"
ocekavej 1 "Z17 reference ::potvrzeniKotvou" "$(vzorekCesta $K/prodej/ProdejServiceImpl.kt 'val f = AuditProdeje::potvrzeniKotvou')"
ocekavej 0 "Z17 PREFIX_POTVRZENO v AuditProdeje" "$(vzorekCesta $K/prodej/AuditProdeje.kt 'const val PREFIX_POTVRZENO = "x"; val d = PREFIX_POTVRZENO + "a"')"
ocekavej 0 "Z17 PREFIX_POTVRZENO v PrideleniCisla" "$(vzorekCesta $K/rada/PrideleniCisla.kt 'val p = AuditProdeje.PREFIX_POTVRZENO')"
ocekavej 0 "Z17 PREFIX_POTVRZENO v HlidaniCasuZaklad" "$(vzorekCesta $K/cas/HlidaniCasuZaklad.kt 'val p = AuditProdeje.PREFIX_POTVRZENO')"
ocekavej 1 "Z17 PREFIX_POTVRZENO v AuditCasu" "$(vzorekCesta $K/cas/AuditCasu.kt 'val d = AuditProdeje.PREFIX_POTVRZENO + "duvod=X"')"
ocekavej 1 "Z17 PREFIX_POTVRZENO ve frontě" "$(vzorekCesta $K/fronta/AuditFronty.kt 'val d = AuditProdeje.PREFIX_POTVRZENO + "x"')"
ocekavej 0 "Z17 pasmoFs v PrideleniCisla" "$(vzorekCesta $K/rada/PrideleniCisla.kt 'AuditProdeje.pasmoFs(this, ted, d)')"
ocekavej 0 "Z17 deklarace pasmoFs"       "$(vzorekCesta $K/prodej/AuditProdeje.kt 'fun pasmoFs(db: D, ted: Long, detail: String) {}')"
ocekavej 1 "Z17 pasmoFs v cas/"          "$(vzorekCesta $K/cas/HlidaniCasuZaklad.kt 'AuditProdeje.pasmoFs(db, t, d)')"
ocekavej 1 "Z17 pasmoFs ve VolbaZ"       "$(vzorekCesta $K/rada/VolbaZ.kt 'AuditProdeje.pasmoFs(this, t, d)')"
ocekavej 1 "Z17 zápis udalost v cas/"    "$(vzorekCesta $K/cas/AuditCasu.kt 'db.udalostQueries.zapsat(t, typ, d)')"
ocekavej 1 "Z19 core.fronta v cas/"      "$(vzorekCesta $K/cas/HlidaniCasuZaklad.kt 'import cz.ok3nko.pokladna.core.fronta.FrontaEet')"
ocekavej 1 "Z19 EetOdesilac v cas/"      "$(vzorekCesta $K/cas/AuditCasu.kt 'val o: EetOdesilac = x')"
ocekavej 1 "Z19 io.ktor v cas/"          "$(vzorekCesta $K/cas/VypocetCasu.kt 'import io.ktor.client.HttpClient')"
ocekavej 1 "Z19 StavRadyTrezor v cas/"   "$(vzorekCesta $K/cas/SnimekPameti.kt 'val s: StavRadyTrezor = x')"
ocekavej 1 "Z19 poCommitu v cas/"        "$(vzorekCesta $K/cas/HlidaniCasuZaklad.kt 'fun f(poCommitu: () -> Unit) = poCommitu()')"
ocekavej 0 "Z19 core.fronta mimo cas/"   "$(vzorekCesta $K/PokladnaCore.kt 'import cz.ok3nko.pokladna.core.fronta.EetFronta')"
ocekavej 0 "Z19 cas/ bez zakázaných typů" "$(vzorekCesta $K/cas/VypocetCasu.kt 'import cz.ok3nko.pokladna.core.prodej.AuditProdeje; val x = 1')"
ocekavej 1 "Z14c ulozCasFs v cas/"       "$(vzorekCesta $K/cas/HlidaniCasuZaklad.kt 'trezor.ulozCasFs(p, c)')"
ocekavej 1 "Z14c ulozStavRady v cas/"    "$(vzorekCesta $K/cas/HlidaniCasuZaklad.kt 'trezor.ulozStavRady(p, s)')"
ocekavej 1 "Z14c stavRady.poCommitu v cas/" "$(vzorekCesta $K/cas/HlidaniCasuZaklad.kt 'stavRady.poCommitu(s)')"
# docs/35 kap. 3.8 (PR A): Z15c nad tabulkami fáze 4, Z21 VACUUM
ocekavej 1 "Z15c INSERT predvolba"       "$(vzorekCesta $K/predvolby/A.kt 'val s = "INSERT INTO predvolba (nazev) VALUES (?)"')"
ocekavej 1 "Z15c UPDATE vydana_uctenka"  "$(vzorekCesta $K/vydani/A.kt 'val s = "UPDATE vydana_uctenka SET cas = 0"')"
ocekavej 1 "Z15c DELETE uzaverka"        "$(vzorekCesta $K/uzaverka/A.kt 'val s = "DELETE FROM uzaverka"')"
ocekavej 1 "Z15c rozdělený export_dat"   "$(vzorekCesta shared/src/commonMain/kotlin/A.kt 'val s = "UPDATE " + "export_dat SET potvrzeno = 1"')"
ocekavej 0 "Z15c fáze 4 v db/"           "$(vzorekCesta $K/db/A.kt 'd.x("INSERT INTO export_dat (rok) VALUES (1)"); d.x("DELETE FROM predvolba")')"
ocekavej 0 "Z15c SELECT fáze 4"          "$(vzorekCesta $K/export/A.kt 'val s = "SELECT * FROM export_dat JOIN uzaverka ON 1 = 1"')"
ocekavej 1 "Z21 VACUUM v .kt"            "$(vzorekCesta $K/db/Snimkovac.kt 'd.execute(null, "VACUUM", 0)')"
ocekavej 1 "Z21 VACUUM main"             "$(vzorekCesta $K/db/A.kt 'd.execute(null, "vacuum main", 0)')"
ocekavej 1 "Z21 VACUUM v .sq"            "$(vzorek A.sq 'x: VACUUM;')"
ocekavej 1 "Z21 VACUUM v .sqm"           "$(vzorek 2.sqm 'VACUUM;')"
ocekavej 1 "Z21 VACUUM INTO v .sq"       "$(vzorek A.sq "x: VACUUM INTO 'a.db';")"
ocekavej 1 "Z21 VACUUM INTO mimo Snimkovac" "$(vzorekCesta $K/db/SpravaSchematu.kt 'd.execute(null, "VACUUM INTO ?", 1) { }')"
ocekavej 1 "Z21 Snimkovac.kt jinde"      "$(vzorekCesta shared/src/commonMain/kotlin/cz/ok3nko/pokladna/core/db/Snimkovac.kt 'd.execute(null, "VACUUM INTO ?", 1) { }')"
ocekavej 1 "Z21 spojení VACUUM + INTO"   "$(vzorekCesta $K/db/Snimkovac.kt 'd.execute(null, "VACUUM " + "INTO ?", 1) { }')"
ocekavej 1 "Z21 VAC + UUM"               "$(vzorekCesta $K/db/A.kt 'd.execute(null, "VAC" + "UUM", 0)')"
ocekavej 1 "Z21 VAC + UUM INTO mimo Snimkovac" "$(vzorekCesta $K/db/A.kt 'val s = "VAC" +
    "UUM INTO ?"')"
ocekavej 1 "Z21 VAC + UUM v Snimkovac (bez INTO)" "$(vzorekCesta $K/db/Snimkovac.kt 'd.execute(null, "VAC" + "UUM", 0)')"
ocekavej 0 "Z21 VAC + UUM INTO v Snimkovac" "$(vzorekCesta $K/db/Snimkovac.kt 'd.execute(null, "VAC" + "UUM INTO ?", 1) { }')"
ocekavej 1 "Z21 VACUUM přes konec řádku" "$(vzorekCesta $K/db/A.kt 'val s = """VACUUM
"""')"
ocekavej 0 "Z21 VACUUM INTO v Snimkovac.kt" "$(vzorekCesta $K/db/Snimkovac.kt 'd.execute(null, "VACUUM INTO ?", 1) { bindString(0, c) }')"
ocekavej 0 "Z21 VACUUM INTO přes řádek v Snimkovac.kt" "$(vzorekCesta $K/db/Snimkovac.kt 'd.execute(null, """VACUUM
  INTO ?""", 1) { }')"
ocekavej 0 "Z21 komentář a auto_vacuum"  "$(vzorekCesta $K/db/A.kt '// VACUUM by změnilo rowid
val p = "PRAGMA auto_vacuum"; val q = "incremental_vacuum"')"
# docs/35 kap. 3.8 (PR B): Z20 zápisové labely předvoleb a vydané účtenky
ocekavej 0 "Z20 predvolby/ vlozit"       "$(vzorekCesta $K/predvolby/PredvolbyDb.kt 'predvolbaQueries.vlozit(a, b, c, d, e)')"
ocekavej 0 "Z20 predvolby/ archivovat"   "$(vzorekCesta $K/predvolby/PredvolbyDb.kt 'db.predvolbaQueries.archivovat(t, id)')"
ocekavej 0 "Z20 predvolby/ typ"          "$(vzorekCesta $K/predvolby/PredvolbyDb.kt 'class A(val q: PredvolbaQueries)')"
ocekavej 1 "Z20 predvolbaQueries.vlozit v prodej/" "$(vzorekCesta $K/prodej/A.kt 'predvolbaQueries.vlozit(a, b, c, d, e)')"
ocekavej 1 "Z20 upravit mimo predvolby/" "$(vzorekCesta $K/rada/A.kt 'db.predvolbaQueries . upravit(a, b, c, d)')"
ocekavej 1 "Z20 reference ::nastavitPoradi" "$(vzorekCesta $K/prodej/A.kt 'val f = predvolbaQueries::nastavitPoradi')"
ocekavej 1 "Z20 typ PredvolbaQueries mimo predvolby/" "$(vzorekCesta $K/prodej/A.kt 'fun f(q: PredvolbaQueries) = with(q) { archivovat(1, 2) }')"
ocekavej 1 "Z20 predvolby/ v shared"     "$(vzorekCesta shared/src/commonMain/kotlin/cz/ok3nko/pokladna/core/predvolby/A.kt 'predvolbaQueries.obnovit(1, 2, 3)')"
ocekavej 0 "Z20 čtecí label předvoleb jinde" "$(vzorekCesta $K/prodej/A.kt 'predvolbaQueries.aktivni().executeAsList()')"
ocekavej 0 "Z20 vydani/ vlozit"          "$(vzorekCesta $K/vydani/EvidenceUctenekDb.kt 'vydanaUctenkaQueries.vlozit(a, b, c, d, e)')"
ocekavej 1 "Z20 vydani/ jiný soubor"     "$(vzorekCesta $K/vydani/A.kt 'vydanaUctenkaQueries.vlozit(a, b, c, d, e)')"
ocekavej 1 "Z20 vlozit v uctenka/"       "$(vzorekCesta $K/uctenka/A.kt 'db.vydanaUctenkaQueries . vlozit(a, b, c, d, e)')"
ocekavej 1 "Z20 reference ::vlozit"      "$(vzorekCesta $K/prodej/A.kt 'val f = vydanaUctenkaQueries::vlozit')"
ocekavej 1 "Z20 typ VydanaUctenkaQueries" "$(vzorekCesta $K/prodej/A.kt 'fun f(q: VydanaUctenkaQueries) = with(q) { vlozit(1, 2, k, 3, null) }')"
ocekavej 0 "Z20 čtení vydání jinde"      "$(vzorekCesta $K/uctenka/A.kt 'vydanaUctenkaQueries.podleTrzby(1).executeAsList()')"
# Z20 obrácené pravidlo: obcházení přes with/run/let/apply a proměnnou (review PR B)
ocekavej 1 "Z20 with(db.predvolbaQueries)" "$(vzorekCesta $K/prodej/A.kt 'with(db.predvolbaQueries) { archivovat(1, 2) }')"
ocekavej 1 "Z20 proměnná s predvolbaQueries" "$(vzorekCesta $K/prodej/A.kt 'val q = db.predvolbaQueries; q.vlozit(a, b, c, d, e)')"
ocekavej 1 "Z20 vydanaUctenkaQueries.run" "$(vzorekCesta $K/uctenka/A.kt 'db.vydanaUctenkaQueries.run { vlozit(1, 2, k, 3, null) }')"
ocekavej 1 "Z20 predvolbaQueries.let"    "$(vzorekCesta $K/prodej/A.kt 'db.predvolbaQueries.let { it.obnovit(1, 2, 3) }')"
ocekavej 1 "Z20 predvolbaQueries.apply"  "$(vzorekCesta $K/prodej/A.kt 'db.predvolbaQueries.apply { archivovat(1, 2) }')"
ocekavej 1 "Z20 vydanaUctenkaQueries.apply" "$(vzorekCesta $K/prodej/A.kt 'db.vydanaUctenkaQueries.apply { vlozit(1, 2, k, 3, null) }')"
ocekavej 1 "Z20 vydanaUctenkaQueries proměnná" "$(vzorekCesta $K/prodej/A.kt 'val q = vydanaUctenkaQueries')"
ocekavej 0 "Z20 vsechny/podleId/maxPoradi jinde" "$(vzorekCesta $K/prodej/A.kt 'predvolbaQueries.vsechny(); predvolbaQueries . podleId(1); db.predvolbaQueries.maxPoradi()')"
ocekavej 0 "Z20 dalsiPoradi/popisPrvniho jinde" "$(vzorekCesta $K/uctenka/A.kt 'vydanaUctenkaQueries.dalsiPoradi(1); vydanaUctenkaQueries.popisPrvniho(1)')"
ocekavej 0 "Z20 with v predvolby/"       "$(vzorekCesta $K/predvolby/PredvolbyDb.kt 'with(db.predvolbaQueries) { archivovat(1, 2) }')"
ocekavej 0 "Z20 with v EvidenceUctenekDb" "$(vzorekCesta $K/vydani/EvidenceUctenekDb.kt 'db.vydanaUctenkaQueries.run { vlozit(1, 2, k, 3, null) }')"
# Z20 DML v .sq: predvolba jen Predvolba.sq, vydana_uctenka jen VydanaUctenka.sq, těla triggerů výjimka
ocekavej 0 "Z20 DML predvolba v Predvolba.sq" "$(vzorek Predvolba.sq 'x: UPDATE predvolba SET aktivni = 0 WHERE id = 1;')"
ocekavej 1 "Z20 DML predvolba jinde"     "$(vzorek Polozka.sq 'x: UPDATE predvolba SET aktivni = 0 WHERE id = 1;')"
ocekavej 1 "Z20 INSERT predvolba jinde"  "$(vzorek Trzba.sq 'x: INSERT INTO predvolba (nazev) VALUES (1);')"
ocekavej 1 "Z20 DELETE predvolba jinde"  "$(vzorek Trzba.sq 'x: DELETE FROM predvolba;')"
ocekavej 1 "Z20 DML vydana_uctenka jinde" "$(vzorek Trzba.sq 'x: INSERT INTO vydana_uctenka (trzba_id) VALUES (1);')"
ocekavej 1 "Z20 UPDATE OR REPLACE predvolba" "$(vzorek Trzba.sq 'x: UPDATE OR REPLACE predvolba SET nazev = 1;')"
ocekavej 0 "Z20 DML vydana_uctenka ve VydanaUctenka.sq" "$(vzorek VydanaUctenka.sq 'x: INSERT INTO vydana_uctenka (trzba_id) VALUES (1);')"
ocekavej 0 "Z20 DML v těle triggeru"     "$(vzorek Trzba.sq 'CREATE TRIGGER t AFTER INSERT ON trzba BEGIN UPDATE predvolba SET aktivni = 0; END;')"
ocekavej 1 "Z20 DML po těle triggeru"    "$(vzorek Trzba.sq 'CREATE TRIGGER t AFTER INSERT ON trzba BEGIN SELECT 1; END;
x: UPDATE predvolba SET aktivni = 0;')"
ocekavej 0 "Z20 SELECT z predvolba jinde" "$(vzorek Trzba.sq 'x: SELECT id FROM predvolba;')"
# falešná hlášení (správně nemá hlásit = 0)
znamaChyba 0 "Z15c český log „Update pokladna …“" "$(vzorekCesta $K/prodej/A.kt 'log.w { "Update pokladna selhal" }')"
znamaChyba 0 "Z15d .execute(1, …) jiného API" "$(vzorekCesta $K/prodej/A.kt 'fun f() = job.execute(1, 2)')"
ocekavej 0 "Z14d CteniZarizeni"          "$(vzorekCesta "$CZ" 'u.otevriNeduveryhodnou(n, i, r)')"
ocekavej 0 "Z14d UlozisteDb"             "$(vzorekCesta "$UD" 'internal abstract fun otevriNeduveryhodnou(n: N): C')"
ocekavej 1 "Z14d PokladnaCore"           "$(vzorekCesta core/src/commonMain/kotlin/cz/ok3nko/pokladna/core/PokladnaCore.kt 'uloziste.otevriNeduveryhodnou(n, true, 1)')"
ocekavej 1 "Z14d reference"              "$(vzorekCesta shared/src/commonMain/kotlin/A.kt 'val f = u::otevriNeduveryhodnou')"
# Z12b: přepis obsahu, zkrácení, kopie a přesun (bz 1)
ocekavej 1 "Z12b writeBytes"             "$(vzorek A.kt 'File(c).writeBytes(b)')"
ocekavej 1 "Z12b writeText"              "$(vzorek A.kt 'File(c).writeText("x")')"
ocekavej 1 "Z12b appendBytes"            "$(vzorek A.kt 'File(c).appendBytes(b)')"
ocekavej 1 "Z12b FileOutputStream"       "$(vzorek A.kt 'FileOutputStream(c).use { }')"
ocekavej 1 "Z12b FileWriter"             "$(vzorek A.kt 'FileWriter(c)')"
ocekavej 1 "Z12b RandomAccessFile"       "$(vzorek A.kt 'RandomAccessFile(c, "rw")')"
ocekavej 1 "Z12b Files.write"            "$(vzorek A.kt 'Files.write(p, b)')"
ocekavej 1 "Z12b Files.writeString"      "$(vzorek A.kt 'Files.writeString(p, s)')"
ocekavej 1 "Z12b Files.copy"             "$(vzorek A.kt 'Files.copy(a, b)')"
ocekavej 1 "Z12b Files.move bez voleb"   "$(vzorek A.kt 'Files.move(a, b)')"
ocekavej 1 "Z12b newOutputStream"        "$(vzorek A.kt 'Files.newOutputStream(p)')"
ocekavej 1 "Z12b newBufferedWriter"      "$(vzorek A.kt 'Files.newBufferedWriter(p)')"
ocekavej 1 "Z12b TRUNCATE_EXISTING"      "$(vzorek A.kt 'StandardOpenOption.TRUNCATE_EXISTING')"
ocekavej 1 "Z12b setLength"              "$(vzorek A.kt 'raf.setLength(0)')"
ocekavej 1 "Z12b truncate"               "$(vzorek A.kt 'ch.truncate(0)')"
ocekavej 1 "Z12b O_TRUNC"                "$(vzorek A.kt 'open(c, O_WRONLY or O_TRUNC)')"
ocekavej 1 "Z12b ftruncate"              "$(vzorek A.kt 'ftruncate(fd, 0)')"
ocekavej 1 "Z12b writeToFile"            "$(vzorek A.kt 'data.writeToFile(c, true)')"
ocekavej 1 "Z12b writeToURL"             "$(vzorek A.kt 'data.writeToURL(u, true)')"
ocekavej 1 "Z12b createFileAtPath"       "$(vzorek A.kt 'fm.createFileAtPath(c, d, null)')"
ocekavej 1 "Z12b moveItemAtPath"         "$(vzorek A.kt 'fm.moveItemAtPath(a, toPath = b, error = e)')"
ocekavej 1 "Z12b copyItemAtPath"         "$(vzorek A.kt 'fm.copyItemAtPath(a, toPath = b, error = e)')"
ocekavej 1 "Z12b trashItemAtURL"         "$(vzorek A.kt 'fm.trashItemAtURL(u, null, e)')"
ocekavej 1 "Z12b copyTo"                 "$(vzorek A.kt 'File(a).copyTo(File(b), overwrite = true)')"
ocekavej 1 "Z12b copyRecursively"        "$(vzorek A.kt 'dir.copyRecursively(cil)')"
ocekavej 1 "Z12b atomicMove (kotlinx-io)" "$(vzorek A.kt 'fs.atomicMove(a, b)')"
ocekavej 1 "Z12b sink() (kotlinx-io)"    "$(vzorek A.kt 'SystemFileSystem.sink(p).buffered()')"
ocekavej 1 "Z12b openFileOutput"         "$(vzorek A.kt 'context.openFileOutput(n, 0)')"
ocekavej 1 "Z12b sqlite3_backup_init"    "$(vzorek A.kt 'sqlite3_backup_init(d, "main", s, "main")')"
ocekavej 1 "Z12b reference ::delete"     "$(vzorek A.kt 'seznam.forEach(File::delete)')"
ocekavej 1 "Z12b reference ::renameTo"   "$(vzorek A.kt 'val f = File::renameTo')"
ocekavej 1 "Z12b creat("                 "$(vzorek A.kt 'creat(c, 420u)')"
ocekavej 1 "Z12b fopen("                 "$(vzorek A.kt 'fopen(c, "w")')"
ocekavej 1 "Z12b restore from"           "$(vzorek A.kt 'd.execute(".restore from x")')"
ocekavej 1 "Z12b backup to"              "$(vzorek A.kt 'val s = "backup to x"')"
ocekavej 0 "Z12b v UpravySouboruFile.kt" "$(vzorekCesta "$UF" 'Files.newOutputStream(p, CREATE_NEW); Files.move(a, b)')"
ocekavej 0 "Z12b v UpravySouboruIos.kt"  "$(vzorekCesta "$UI" 'data.writeToFile(c, options = 0u, error = e); fm.moveItemAtPath(a, toPath = b, error = e)')"
ocekavej 0 "Z12b v PdfUctenkyAndroid.kt" "$(vzorekCesta "$PUA" 'FileOutputStream(f).use { }; Files.move(a, b)')"
ocekavej 0 "Z12b v PdfUctenkyIos.kt"     "$(vzorekCesta "$PUI" 'data.writeToFile(c, options = 0u, error = e)')"
ocekavej 0 "Z12b v SouboryExportuAndroid.kt" "$(vzorekCesta "$SEA" 'FileOutputStream(f).use { }; Files.move(a, b)')"
ocekavej 0 "Z12b v SouboryExportuIos.kt" "$(vzorekCesta "$SEI" 'data.writeToFile(c, options = 0u, error = e); data.writeToURL(u, 0u, e)')"
ocekavej 1 "Z12b jiný soubor v iOS export/" "$(vzorekCesta shared/src/iosMain/kotlin/cz/ok3nko/pokladna/export/A.kt 'data.writeToURL(u, 0u, e)')"
ocekavej 1 "Z12b SouboryExportuIos.kt v jiném source setu" "$(vzorekCesta shared/src/commonMain/kotlin/cz/ok3nko/pokladna/export/SouboryExportuIos.kt 'data.writeToURL(u, 0u, e)')"
ocekavej 1 "Z12b SouboryExportuIos.kt v podadresáři" "$(vzorekCesta shared/src/iosMain/kotlin/cz/ok3nko/pokladna/export/x/SouboryExportuIos.kt 'data.writeToURL(u, 0u, e)')"
ocekavej 1 "Z12b SouboryExportuAndroid.kt v iosMain" "$(vzorekCesta shared/src/iosMain/kotlin/cz/ok3nko/pokladna/export/SouboryExportuAndroid.kt 'data.writeToURL(u, 0u, e)')"
ocekavej 1 "Z12b jiný soubor v export/"  "$(vzorekCesta shared/src/androidMain/kotlin/cz/ok3nko/pokladna/export/A.kt 'FileOutputStream(f).use { }')"
ocekavej 1 "Z12b jiný soubor v uctenka/" "$(vzorekCesta shared/src/iosMain/kotlin/cz/ok3nko/pokladna/uctenka/A.kt 'data.writeToFile(c, options = 0u, error = e)')"
ocekavej 0 "Z12b v core/log"             "$(vzorekCesta "$LOG" 'SystemFileSystem.sink(p); fs.atomicMove(a, b)')"
ocekavej 1 "Z12b UpravySouboruFile.kt jinde" "$(vzorek UpravySouboruFile.kt 'Files.write(p, b)')"
# PR 7a (zúžení): jen přesné tvary volání v trezoru; jiný argument nebo příjemce = porušení
ocekavej 0 "Z12 soubor.renameTo(cil) v SouborTrezoru" "$(vzorekCesta "$ST" 'if (!soubor.renameTo(cil)) return@zamek false')"
ocekavej 1 "Z12 renameTo(jiny) v SouborTrezoru" "$(vzorekCesta "$ST" 'tmp.renameTo(jiny)')"
ocekavej 1 "Z12 jiny.renameTo(soubor) v SouborTrezoru" "$(vzorekCesta "$ST" 'jiny.renameTo(soubor)')"
ocekavej 1 "Z12 File(x).renameTo(File(y)) v SouborTrezoru" "$(vzorekCesta "$ST" 'File(x).renameTo(File(y))')"
ocekavej 1 "Z12 soubor.delete() v SouborTrezoru" "$(vzorekCesta "$ST" 'soubor.delete()')"
ocekavej 1 "Z12 soubor.delete(x) v SouborTrezoru" "$(vzorekCesta "$ST" 'soubor.delete(x)')"
ocekavej 1 "Z12 ks.deleteEntry(jiny) v AndroidZarizeniTrezor" "$(vzorekCesta "$AZ" 'ks.deleteEntry(jiny)')"
ocekavej 1 "Z12 jiny.deleteEntry(a) v AndroidZarizeniTrezor" "$(vzorekCesta "$AZ" 'jiny.deleteEntry(a)')"
ocekavej 1 "Z12 ks.deleteEntry(a, b) v AndroidZarizeniTrezor" "$(vzorekCesta "$AZ" 'ks.deleteEntry(a, b)')"
ocekavej 1 "Z12 ks.deleteEntry(\"eet-prod-x\") v AndroidZarizeniTrezor" "$(vzorekCesta "$AZ" 'ks.deleteEntry("eet-prod-x")')"
ocekavej 0 "Z12 ks.deleteEntry(a) v AndroidKlice (libovolný argument)" "$(vzorekCesta eet/src/androidMain/kotlin/cz/ok3nko/eet/crypto/AndroidKlice.kt 'ks.deleteEntry(alias)')"
ocekavej 1 "Z12b FileOutputStream(jiny) v SouborTrezoru" "$(vzorekCesta "$ST" 'FileOutputStream(jiny).use { }')"
ocekavej 1 "Z12b FileOutputStream(File(x)) v SouborTrezoru" "$(vzorekCesta "$ST" 'FileOutputStream(File(x))')"
# PR 7a: soubor trezoru – jen FileOutputStream v SouborTrezoru.android.kt
ocekavej 0 "Z12b FileOutputStream v SouborTrezoru.android.kt" "$(vzorekCesta "$ST" 'FileOutputStream(tmp).use { it.fd.sync() }')"
ocekavej 1 "Z12b FileOutputStream v AndroidZarizeniTrezor.kt" "$(vzorekCesta "$AZ" 'FileOutputStream(tmp).use { }')"
ocekavej 1 "Z12b FileOutputStream v trezoru v jiné cestě" "$(vzorekCesta core/src/androidMain/kotlin/cz/ok3nko/pokladna/core/platform/Jiny.kt 'FileOutputStream(tmp)')"
ocekavej 1 "Z12b writeBytes v SouborTrezoru.android.kt" "$(vzorekCesta "$ST" 'tmp.writeBytes(b)')"
ocekavej 1 "Z12b Files.write v SouborTrezoru.android.kt" "$(vzorekCesta "$ST" 'Files.write(p, b)')"
ocekavej 1 "Z12b FileOutputStream v SouborTrezoru pod jiným kořenem" "$(vzorekCesta "x/$ST" 'FileOutputStream(tmp)')"
ocekavej 0 "Z12b appendText (MiniXml)"   "$(vzorek A.kt 'sb.appendText(x)')"
ocekavej 0 "Z12b komentář"               "$(vzorek A.kt '// nikdy File.writeBytes()')"
ocekavej 0 "Z12b slova v textu řetězce bez vzoru" "$(vzorek A.kt 'val s = "kopie dat"')"
ocekavej 0 "Z12 MutableList.remove"      "$(vzorek A.kt 'seznam.remove(x)')"
ocekavej 0 "Z12 komentář"                "$(vzorek A.kt '// nikdy File.delete()')"
d=$(vzorek X.txt 'x'); mkdir "$(dirname "$d")/Adresar.kt"
ocekavej 2 "adresář pojmenovaný *.kt"    "$(dirname "$d")/Adresar.kt"
ocekavej 0 "prázdný soubor"              "$(n=$((n + 1)); mkdir -p "$tmp/$n"; : > "$tmp/$n/E.sq"; echo "$tmp/$n/E.sq")"

# Nesmí hlásit (exit 0)
ocekavej 0 "ALTER TABLE ADD COLUMN"      "$(vzorek 5.sqm 'ALTER TABLE polozka ADD COLUMN predvolba_id INTEGER;')"
ocekavej 0 "setForeignKeyConstraintsEnabled v AndroidDriverFactory.kt" "$(vzorek AndroidDriverFactory.kt 'db.setForeignKeyConstraintsEnabled(true)')"
ocekavej 0 "klíče pragmat v PragmyDb.kt" "$(vzorek PragmyDb.kt '"foreign_keys" to "1",
"recursive_triggers" to "1",
"ignore_check_constraints" to "0",')"
ocekavej 0 "escape \\n jinde v .kt"     "$(vzorek A.kt 'val s = "a\nb OR c"')"
ocekavej 0 "komentář za kódem .kt"       "$(vzorek A.kt 'val s = 1 // INSERT OR REPLACE')"
ocekavej 0 "blokový komentář uprostřed .kt" "$(vzorek A.kt 'val s = /* DROP TABLE x */ 1')"
ocekavej 0 "PRAGMA foreign_key_list(t)"   "$(vzorek A.kt 'd.execute("PRAGMA foreign_key_list(t)")')"
ocekavej 0 "funkce replace() v .sq"      "$(vzorek A.sq "x: SELECT replace(a, 'x', 'y') FROM t;")"
ocekavej 0 "OR replace(…) ve výrazu"     "$(vzorek A.sq 'x: SELECT 1 FROM t WHERE x OR replace(a, b, c) = 1;')"
ocekavej 0 "String.replace v .kt"        "$(vzorek A.kt 'val s = "a".replace("b", "c")')"
ocekavej 0 "celořádkový komentář .sq"    "$(vzorek A.sq '-- žádné OR REPLACE')"
ocekavej 0 "blokový komentář .sq"        "$(vzorek A.sq '/* INSERT OR REPLACE */ x: SELECT 1;')"
ocekavej 0 "celořádkový komentář .kt"    "$(vzorek A.kt '// OR REPLACE zakázáno')"
ocekavej 0 "KDoc řádek .kt"              "$(vzorek A.kt '/** nikdy INSERT OR REPLACE */')"
ocekavej 0 "řetězec v .sq s -- uvnitř"   "$(vzorek A.sq "x: SELECT '--' || a FROM t;")"
ocekavej 0 "upsert v Konfigurace.sq"     "$(vzorek Konfigurace.sq 'x: INSERT INTO t (k, v) VALUES (?, ?) ON CONFLICT (k) DO UPDATE SET v = excluded.v;')"
ocekavej 0 "ignore_check_constraints v PragmyDb.kt" "$(vzorek PragmyDb.kt '"ignore_check_constraints" to "0",')"
ocekavej 0 "recursive_triggers=ON v továrně" "$(vzorek AndroidDriverFactory.kt 'db.execSQL("PRAGMA recursive_triggers=ON")')"
ocekavej 0 "komentář -- za kódem v .sq"  "$(vzorek A.sq 'x: SELECT 1; -- OR REPLACE
y: SELECT 2;')"
ocekavej 0 "víceřádkový blokový komentář .sq" "$(vzorek A.sq '/*
 INSERT OR REPLACE
 DROP TABLE trzba
*/
x: SELECT 1;')"
ocekavej 0 "víceřádkový KDoc .kt"        "$(vzorek A.kt '/**
 * nikdy INSERT OR REPLACE ani DROP TABLE
 */
val s = 1')"
ocekavej 0 "řetězec s OR REPLACE jen v .sq komentáři po řetězci" "$(vzorek A.sq "x: SELECT 'a' FROM t; -- REPLACE INTO")"
ocekavej 0 "upsert přes řádky v Konfigurace.sq" "$(vzorek Konfigurace.sq 'x: INSERT INTO t (id, v) VALUES (1, ?)
ON CONFLICT (id)
DO UPDATE SET v = excluded.v;')"
ocekavej 0 "foreign_keys=ON v JvmDriverFactory.kt" "$(vzorek JvmDriverFactory.kt 'props["foreign_keys"] = "true"; d.execute("PRAGMA foreign_keys = ON")')"
ocekavej 0 "slovo ORDER/OR ve výrazu"    "$(vzorek A.sq 'x: SELECT a FROM t WHERE a = 1 OR b = 2 ORDER BY a;')"
ocekavej 0 "IGNORE jako identifikátor"   "$(vzorek A.kt 'val ignoreList = listOf("REPLACEMENT")')"

# Z11 s výjimkou v seznamu povolených – po objektech (review schémového PR bz 3, op 3):
#   vymenitelny<TAB>objekt<TAB>důvod  +  soubor.sqm<TAB>objekt<TAB>důvod<TAB>review; DROP jen s CREATE téhož
sqm=$(vzorek 3.sqm 'DROP TRIGGER stary;
CREATE TRIGGER stary BEFORE INSERT ON t BEGIN SELECT RAISE(ABORT, '"'x'"'); END;')
{
  printf 'vymenitelny\t%s\t%s\n' stary "výčet"
  printf '%s\t%s\t%s\t%s\n' "$sqm" stary "výměna triggeru" "review PR X"
} > "$tmp/povoleno.txt"
ocekavej 0 "Z11 výměna triggeru v .sqm se záznamem" "$sqm"
sqm2=$(vzorek 6.sqm 'DROP INDEX trzba_porad_cis;
CREATE UNIQUE INDEX trzba_porad_cis ON trzba (porad_cis, x);
ALTER TABLE x RENAME TO y;')
{
  printf 'vymenitelny\t%s\t%s\n' trzba_porad_cis "náprava R17 (a)"
  printf 'vymenitelny\t%s\t%s\n' x "test"
  printf '%s\t%s\t%s\t%s\n' "$sqm2" trzba_porad_cis "náprava R17 (a)" "review PR Y"
  printf '%s\t%s\t%s\t%s\n' "$sqm2" x "přejmenování" "review PR Y"
} >> "$tmp/povoleno.txt"
ocekavej 0 "Z11 výměna indexu a ALTER v .sqm se záznamy" "$sqm2"
# DROP bez CREATE téhož názvu, CREATE jiného typu, jiný objekt téhož souboru, záznam pro jiný soubor
sqm3=$(vzorek 7.sqm 'DROP TRIGGER stary;')
printf '%s\t%s\t%s\t%s\n' "$sqm3" stary "výměna" "review" >> "$tmp/povoleno.txt"
ocekavej 1 "Z11 DROP bez CREATE téhož objektu" "$sqm3"
sqm4=$(vzorek 8.sqm 'DROP TRIGGER stary;
CREATE INDEX stary ON t (a);')
printf '%s\t%s\t%s\t%s\n' "$sqm4" stary "výměna" "review" >> "$tmp/povoleno.txt"
ocekavej 1 "Z11 DROP TRIGGER s CREATE INDEX téhož názvu" "$sqm4"
sqm5=$(vzorek 9.sqm 'DROP TRIGGER stary;
CREATE TRIGGER stary BEFORE INSERT ON t BEGIN SELECT RAISE(ABORT, '"'x'"'); END;
DROP TRIGGER trzba_vznik;
CREATE TRIGGER trzba_vznik BEFORE INSERT ON t BEGIN SELECT RAISE(ABORT, '"'x'"'); END;')
printf '%s\t%s\t%s\t%s\n' "$sqm5" stary "výměna" "review" >> "$tmp/povoleno.txt"
ocekavej 1 "Z11 DROP jiného objektu v povoleném .sqm" "$sqm5"
sqm6=$(vzorek 10.sqm 'DROP TRIGGER "stary";
CREATE TRIGGER "stary" BEFORE INSERT ON t BEGIN SELECT RAISE(ABORT, '"'x'"'); END;')
ocekavej 1 "Z11 DROP v .sqm se záznamem jen pro jiný soubor" "$sqm6"
printf '%s\t%s\t%s\t%s\n' "$sqm6" stary "výměna" "review" >> "$tmp/povoleno.txt"
ocekavej 0 "Z11 výměna triggeru s názvem v uvozovkách" "$sqm6"
sqm7=$(vzorek 11.sqm '-- CREATE TRIGGER stary jen v komentáři
DROP TRIGGER stary;')
printf '%s\t%s\t%s\t%s\n' "$sqm7" stary "výměna" "review" >> "$tmp/povoleno.txt"
ocekavej 1 "Z11 CREATE jen v komentáři se nepočítá" "$sqm7"
# objekt bez řádku vymenitelny (např. trzba_data_nemenna) nejde povolit: chybný seznam
printf '%s\t%s\t%s\t%s\n' "$sqm" trzba_data_nemenna "rozvolnění" "review" >> "$tmp/povoleno.txt"
ocekavej 2 "Z11 záznam pro nevyměnitelný objekt" "$sqm"
# staré formáty a chybné řádky
printf '%s\n' "$sqm" > "$tmp/povoleno.txt"
ocekavej 2 "chybný seznam výjimek"       "$sqm"
printf '%s\t%s\t%s\n' "$sqm" "důvod" "review" > "$tmp/povoleno.txt"
ocekavej 2 "Z11 starý tvar soubor<TAB>důvod<TAB>review" "$sqm"
printf 'vymenitelny\t%s\t%s\n%s\t%s\t%s\t%s\n' stary "x" "${sqm%.sqm}.sq" stary "x" "review" > "$tmp/povoleno.txt"
ocekavej 2 "Z11 záznam pro .sq místo .sqm" "$sqm"
printf 'vymenitelny\t%s\n' stary > "$tmp/povoleno.txt"
ocekavej 2 "Z11 vymenitelny bez důvodu" "$sqm"

: > "$tmp/povoleno.txt"

# Nečitelný soubor → exit 2 (nikdy tiché přeskočení); root čte i bez práv
necitelny=$(vzorek B.sq 'x: SELECT 1;')
chmod 000 "$necitelny"
if [ "$(id -u)" -ne 0 ]; then
  ocekavej 2 "nečitelný soubor" "$necitelny"
fi
ocekavej 2 "neexistující soubor" "$tmp/neexistuje.sq"

# Hlavní režim (V3) v dočasném git repu: git ls-files -z, diakritika v cestě, vynechání testů,
# repo bez souborů. Kódy jsou na macOS i Linuxu stejné (perl čte seznam ze stdin, bez xargs):
# porušení = 1, chyba (nečitelný soubor, žádné soubory, mimo git) = 2.
repo="$tmp/repo"
mkdir -p "$repo/tools/ci" "$repo/core/src/commonMain/sqldelight/ř" "$repo/core/src/commonTest/kotlin" "$repo/core/src/jvmTest/kotlin"
cp tools/ci/kontrola-sql.sh "$pl" "$repo/tools/ci/"
git -C "$repo" init -q

# hlavni <0|2|nenula> <popis>
hlavni() {
  local ocek=$1 popis=$2 rc ok
  set +e
  (cd "$repo" && env -u GIT_DIR -u GIT_WORK_TREE -u GIT_INDEX_FILE tools/ci/kontrola-sql.sh) >/dev/null 2>&1
  rc=$?
  set -e
  if [ "$ocek" = nenula ]; then ok=$([ "$rc" -ne 0 ] && echo 1 || echo 0); else ok=$([ "$rc" -eq "$ocek" ] && echo 1 || echo 0); fi
  if [ "$ok" -ne 1 ]; then
    echo "samotest SELHAL (hlavní režim): $popis (čekáno $ocek, bylo $rc)"
    selhalo=$((selhalo + 1))
  fi
}

hlavni 2 "repo bez sledovaných souborů"
printf 'x: SELECT 1;\n' > "$repo/core/src/commonMain/sqldelight/ř/ok.sq"
printf 'val s = "INSERT OR REPLACE INTO t"\n' > "$repo/core/src/commonTest/kotlin/T.kt"
printf 'val s = "DROP TABLE trzba"\n' > "$repo/core/src/jvmTest/kotlin/U.kt"
mkdir -p "$repo/androidApp/src/testDebug/kotlin" "$repo/androidApp/src/test/kotlin"
printf 'fun f() = t.ulozCasFs(p, 1)\n' > "$repo/androidApp/src/testDebug/kotlin/V.kt"
printf 'val s = "DROP TABLE trzba"\n' > "$repo/androidApp/src/test/kotlin/W.kt"
printf 'x: INSERT OR REPLACE INTO t VALUES (1);\n' > "$repo/core/src/commonMain/sqldelight/ř/nesledovany.sq"
git -C "$repo" add core/src/commonMain/sqldelight/ř/ok.sq core/src/commonTest core/src/jvmTest androidApp/src/testDebug androidApp/src/test
hlavni 0 "porušení jen v src/*Test, src/test, src/testDebug a v nesledovaném souboru"
# src/testovaci… ani jiná sada začínající „test“ výjimku nemá (jen přesně test a testDebug)
mkdir -p "$repo/androidApp/src/testovaci/kotlin"
printf 'val s = "DROP TABLE trzba"\n' > "$repo/androidApp/src/testovaci/kotlin/X.kt"
git -C "$repo" add androidApp/src/testovaci
hlavni 1 "porušení v src/testovaci (není testovací sada)"
git -C "$repo" rm -q --cached androidApp/src/testovaci/kotlin/X.kt
# vnořená cesta uvnitř produkční sady se nevynechá (výjimka je ukotvená ke kořeni modulu)
mkdir -p "$repo/androidApp/src/main/kotlin/src/testDebug"
printf 'val s = "DROP TABLE trzba"\n' > "$repo/androidApp/src/main/kotlin/src/testDebug/Y.kt"
git -C "$repo" add androidApp/src/main
hlavni 1 "porušení ve vnořeném …/src/main/kotlin/src/testDebug (produkční sada)"
git -C "$repo" rm -q --cached androidApp/src/main/kotlin/src/testDebug/Y.kt
# totéž pro KMP sady (src/*Test) a src/test: vnořené …/src/commonMain/kotlin/src/jvmTest se kontroluje
mkdir -p "$repo/shared/src/commonMain/kotlin/src/jvmTest" "$repo/androidApp/src/main/kotlin/src/test"
printf 'val s = "DROP TABLE trzba"\n' > "$repo/shared/src/commonMain/kotlin/src/jvmTest/Z.kt"
git -C "$repo" add shared/src/commonMain/kotlin/src/jvmTest/Z.kt
hlavni 1 "porušení ve vnořeném …/src/commonMain/kotlin/src/jvmTest (produkční sada)"
git -C "$repo" rm -q --cached shared/src/commonMain/kotlin/src/jvmTest/Z.kt
printf 'val s = "DROP TABLE trzba"\n' > "$repo/androidApp/src/main/kotlin/src/test/Q.kt"
git -C "$repo" add androidApp/src/main/kotlin/src/test/Q.kt
hlavni 1 "porušení ve vnořeném …/src/main/kotlin/src/test (produkční sada)"
git -C "$repo" rm -q --cached androidApp/src/main/kotlin/src/test/Q.kt
printf 'x: INSERT OR REPLACE INTO t VALUES (1);\n' > "$repo/core/src/commonMain/sqldelight/ř/příklad.sq"
git -C "$repo" add "core/src/commonMain/sqldelight/ř/příklad.sq"
hlavni 1 "porušení ve sledovaném souboru s diakritikou v cestě"
git -C "$repo" rm -q --cached "core/src/commonMain/sqldelight/ř/příklad.sq"
hlavni 0 "po odebrání porušení"
# KONTROLA_SQL_KOREN v hlavním režimu nic neodřízne (výjimka jen od kořene repa)
mkdir -p "$repo/x/1/core/src/jvmCommon/kotlin/cz/ok3nko/pokladna/core/db"
printf 'fun f() = Files.deleteIfExists(p)\n' > "$repo/x/1/core/src/jvmCommon/kotlin/cz/ok3nko/pokladna/core/db/UpravySouboruFile.kt"
git -C "$repo" add x
set +e
(cd "$repo" && env -u GIT_DIR -u GIT_WORK_TREE -u GIT_INDEX_FILE KONTROLA_SQL_KOREN=x tools/ci/kontrola-sql.sh) >/dev/null 2>&1
rc=$?
set -e
if [ "$rc" -ne 1 ]; then
  echo "samotest SELHAL (hlavní režim): KONTROLA_SQL_KOREN obešel výjimku (čekáno 1, bylo $rc)"
  selhalo=$((selhalo + 1))
fi
git -C "$repo" rm -q -r --cached x
# Z13 v hlavním režimu: ParametryDb.kt na přesné cestě projde, jinde ne
mkdir -p "$repo/core/src/commonMain/kotlin/cz/ok3nko/pokladna/core/db"
printf 'val d = NazevSouboru.Db.zeSouboruDb(n)\n' > "$repo/core/src/commonMain/kotlin/cz/ok3nko/pokladna/core/db/ParametryDb.kt"
git -C "$repo" add core/src/commonMain/kotlin
hlavni 0 "Z13 v ParametryDb.kt"
printf 'val d = NazevSouboru.Db.zeSouboruDb(n)\n' > "$repo/core/src/commonMain/kotlin/cz/ok3nko/pokladna/core/db/Jiny.kt"
git -C "$repo" add core/src/commonMain/kotlin
hlavni 1 "Z13 mimo ParametryDb.kt"
git -C "$repo" rm -q --cached core/src/commonMain/kotlin/cz/ok3nko/pokladna/core/db/Jiny.kt
hlavni 0 "Z13 po odebrání"
if [ "$(id -u)" -ne 0 ]; then
  chmod 000 "$repo/core/src/commonMain/sqldelight/ř/ok.sq"
  hlavni 2 "nečitelný sledovaný soubor"
  chmod 644 "$repo/core/src/commonMain/sqldelight/ř/ok.sq"
fi

# nečitelný soubor a porušení v jiném souboru současně → 2 (chyba má přednost, nikdy tiché přeskočení)
if [ "$(id -u)" -ne 0 ]; then
  git -C "$repo" add "core/src/commonMain/sqldelight/ř/nesledovany.sq"
  chmod 000 "$repo/core/src/commonMain/sqldelight/ř/ok.sq"
  hlavni 2 "nečitelný soubor vedle porušení"
  chmod 644 "$repo/core/src/commonMain/sqldelight/ř/ok.sq"
  git -C "$repo" rm -q --cached "core/src/commonMain/sqldelight/ř/nesledovany.sq"
fi

# mimo git repozitář → 2 (dříve `cd ""` při selhání gitu)
mimo="$tmp/mimo-git"
mkdir -p "$mimo/tools/ci"
cp tools/ci/kontrola-sql.sh "$pl" "$mimo/tools/ci/"
set +e
(cd "$mimo" && env -u GIT_DIR -u GIT_WORK_TREE -u GIT_INDEX_FILE GIT_CEILING_DIRECTORIES="$tmp" tools/ci/kontrola-sql.sh) >/dev/null 2>&1
rc=$?
set -e
if [ "$rc" -ne 2 ]; then
  echo "samotest SELHAL: mimo git repozitář (čekáno 2, bylo $rc)"
  selhalo=$((selhalo + 1))
fi

if [ "$selhalo" -gt 0 ]; then
  echo "kontrola-sql --samotest: selhalo $selhalo"
  exit 1
fi
echo "kontrola-sql --samotest: OK (známé chyby kontroly: $zname)"
