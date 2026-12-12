#!/usr/bin/env bash
# Kontrola SQL (docs/16 kap. 4.2; návrh PR 2 kap. 9): žádné konfliktní klauzule (REPLACE, IGNORE …),
# nebezpečná pragmata ani DROP TABLE/TRIGGER v produkčních *.kt, *.sq, *.sqm (testy vynechané).
# Vzory Z1–Z11 a výjimky jsou v kontrola-sql.pl. Kompatibilní s bash 3.2 (macOS) a BSD xargs.
#
# Použití:
#   tools/ci/kontrola-sql.sh             # kontrola sledovaných souborů (git ls-files)
#   tools/ci/kontrola-sql.sh --samotest  # ověří, že vzory chytají porušení a nehlásí povolené tvary
set -euo pipefail
cd "$(git rev-parse --show-toplevel)"
pl=tools/ci/kontrola-sql.pl

if [ "${1:-}" != "--samotest" ]; then
  ps=( '*.kt' '*.sq' '*.sqm' ':(exclude,glob)**/src/*Test/**' )
  n=$(git ls-files -z -- "${ps[@]}" | tr -cd '\0' | wc -c | tr -d ' ')
  [ "$n" -gt 0 ] || { echo "kontrola-sql: žádné soubory"; exit 2; }
  # -z: názvy s diakritikou bez quotování; xargs vrací 123/124/125 při chybě → převést na 1/2
  set +e
  git ls-files -z -- "${ps[@]}" | xargs -0 perl "$pl"
  rc=$?
  set -e
  case $rc in
    0) echo "kontrola-sql: OK ($n souborů)"; exit 0 ;;
    123) exit 1 ;;   # některé volání perl skončilo nenulově (porušení)
    *) echo "kontrola-sql: chyba ($rc)"; exit 2 ;;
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
  KONTROLA_SQL_POVOLENO="$tmp/povoleno.txt" perl "$pl" "$soubor" >/dev/null 2>&1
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

# Nesmí hlásit (exit 0)
ocekavej 0 "funkce replace() v .sq"      "$(vzorek A.sq "x: SELECT replace(a, 'x', 'y') FROM t;")"
ocekavej 0 "OR replace(…) ve výrazu"     "$(vzorek A.sq 'x: SELECT 1 FROM t WHERE x OR replace(a, b, c) = 1;')"
ocekavej 0 "String.replace v .kt"        "$(vzorek A.kt 'val s = "a".replace("b", "c")')"
ocekavej 0 "celořádkový komentář .sq"    "$(vzorek A.sq '-- žádné OR REPLACE')"
ocekavej 0 "blokový komentář .sq"        "$(vzorek A.sq '/* INSERT OR REPLACE */ x: SELECT 1;')"
ocekavej 0 "celořádkový komentář .kt"    "$(vzorek A.kt '// OR REPLACE zakázáno')"
ocekavej 0 "KDoc řádek .kt"              "$(vzorek A.kt ' * nikdy INSERT OR REPLACE')"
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

# Z11 s výjimkou v seznamu povolených (soubor<TAB>důvod<TAB>review)
sqm=$(vzorek 3.sqm 'DROP TRIGGER stary;')
printf '%s\t%s\t%s\n' "$sqm" "přejmenování triggeru" "review PR X" > "$tmp/povoleno.txt"
ocekavej 0 "Z11 DROP v .sqm se záznamem" "$sqm"
printf '%s\n' "$sqm" > "$tmp/povoleno.txt"
ocekavej 2 "chybný seznam výjimek"       "$sqm"
: > "$tmp/povoleno.txt"

# Nečitelný soubor → exit 2 (nikdy tiché přeskočení); root čte i bez práv
necitelny=$(vzorek B.sq 'x: SELECT 1;')
chmod 000 "$necitelny"
if [ "$(id -u)" -ne 0 ]; then
  ocekavej 2 "nečitelný soubor" "$necitelny"
fi
ocekavej 2 "neexistující soubor" "$tmp/neexistuje.sq"

# Hlavní režim (V3) v dočasném git repu: git ls-files -z, diakritika v cestě, vynechání testů,
# repo bez souborů. Porušení se ověřuje jako „nenulový kód“: BSD xargs (macOS) vrací při chybě
# volání 1 místo 123 (GNU), skript pak hlásí „chyba (1)“ s kódem 2 – kontrola i tak selže.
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
printf 'x: INSERT OR REPLACE INTO t VALUES (1);\n' > "$repo/core/src/commonMain/sqldelight/ř/nesledovany.sq"
git -C "$repo" add core/src/commonMain/sqldelight/ř/ok.sq core/src/commonTest core/src/jvmTest
hlavni 0 "porušení jen v src/*Test a v nesledovaném souboru"
printf 'x: INSERT OR REPLACE INTO t VALUES (1);\n' > "$repo/core/src/commonMain/sqldelight/ř/příklad.sq"
git -C "$repo" add "core/src/commonMain/sqldelight/ř/příklad.sq"
hlavni nenula "porušení ve sledovaném souboru s diakritikou v cestě"
git -C "$repo" rm -q --cached "core/src/commonMain/sqldelight/ř/příklad.sq"
hlavni 0 "po odebrání porušení"
if [ "$(id -u)" -ne 0 ]; then
  chmod 000 "$repo/core/src/commonMain/sqldelight/ř/ok.sq"
  hlavni nenula "nečitelný sledovaný soubor"
  chmod 644 "$repo/core/src/commonMain/sqldelight/ř/ok.sq"
fi

if [ "$selhalo" -gt 0 ]; then
  echo "kontrola-sql --samotest: selhalo $selhalo"
  exit 1
fi
echo "kontrola-sql --samotest: OK"
