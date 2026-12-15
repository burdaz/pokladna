package cz.ok3nko.pokladna.core.db

/*
 * Fixture diferenciálního testu O11 (bz 5, docs/28 kap. 3.3): CREATE TABLE tabulek, jejichž výčty a konzistence se
 * přesunuly z CHECK do vyměnitelných triggerů – přesně ve tvaru `origin/main` 61bf5ab (Pokus.sq, Udalost.sq,
 * CiselnaRada.sq bez typových anotací `AS …`, jak je SQLDelight ukládá do sqlite_master). Neměnit: je to orákulum.
 * Nové literály (O9, O12, N11, fronta) doplní test výslovnou náhradou ([rozsirStareDdl]).
 */

internal const val STARY_POKUS_DDL = """CREATE TABLE pokus_odeslani (
  id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
  trzba_id INTEGER NOT NULL REFERENCES trzba (id) ON DELETE CASCADE,
  uuid_zpravy TEXT NOT NULL UNIQUE CHECK (length(uuid_zpravy) = 36),
  prvni_zaslani INTEGER NOT NULL CHECK (prvni_zaslani IN (0, 1)),
  dat_odesl INTEGER NOT NULL,
  spoustec TEXT NOT NULL CHECK (spoustec IN ('PRODEJ', 'SIT', 'START', 'POPREDI', 'RUCNE', 'PLAN', 'POZADI', 'UZAVERKA')),
  pri_blokaci INTEGER NOT NULL DEFAULT 0 CHECK (pri_blokaci IN (0, 1)),
  certifikat_id INTEGER NOT NULL REFERENCES certifikat (id),
  stav TEXT NOT NULL CHECK (stav IN ('PROBIHA', 'PRIJATO', 'DOCASNA_CHYBA', 'NEDORUCENO',
                                     'NEPLATNA_ODPOVED', 'ODMITNUTO', 'PRERUSENO', 'LOKALNI_CHYBA')),
  duvod TEXT CHECK (duvod IN (
     'KLIC_DOCASNE_NEDOSTUPNY', 'KLIC_CHYBI', 'PODPIS', 'VELIKOST', 'SESTAVENI', 'ZASTARALA',
     'POK_NEPLATNY', 'UUID_NESOUHLASI', 'TEST_PRIZNAK', 'OVERENI_V_OSTREM', 'DAT_PRIJ_NEPLATNY', 'STRUKTURA',
     'FAULT_SERVER', 'FAULT_CLIENT',
     'TIMEOUT', 'SIT', 'HTTP', 'REDIRECT', 'NENI_XML', 'TELO_PRILIS_VELKE')),
  kod_chyby INTEGER,
  text TEXT CHECK (text IS NULL OR length(text) <= 300),
  pok TEXT,
  dat_prij INTEGER,
  test INTEGER CHECK (test IN (0, 1)),
  http_status INTEGER,
  transaction_id TEXT CHECK (transaction_id IS NULL OR length(transaction_id) <= 64),
  trvani_ms INTEGER,
  velikost_b INTEGER,
  odchylka_casu_s INTEGER,
  podpis_overen INTEGER CHECK (podpis_overen IN (0, 1)),
  ukonceno INTEGER,
  CHECK (pri_blokaci = 0 OR (spoustec = 'PRODEJ' AND prvni_zaslani = 1)),
  CHECK ((stav = 'PROBIHA') = (ukonceno IS NULL)),
  CHECK ((stav = 'PRIJATO') = (pok IS NOT NULL)),
  CHECK (stav != 'PRIJATO' OR (dat_prij IS NOT NULL AND test IS NOT NULL)),
  CHECK (pok IS NULL OR length(pok) = 39),
  CHECK (stav NOT IN ('PROBIHA', 'PRERUSENO', 'PRIJATO') OR duvod IS NULL),
  CHECK (stav != 'ODMITNUTO'
         OR (coalesce(kod_chyby > 0 AND kod_chyby != 8, 0) AND duvod IS NULL)
         OR (kod_chyby IS NULL AND duvod IS 'FAULT_CLIENT')),
  CHECK (stav != 'DOCASNA_CHYBA'
         OR (coalesce(kod_chyby BETWEEN -999 AND -1 OR kod_chyby = 8, 0) AND duvod IS NULL)
         OR (kod_chyby IS NULL AND duvod IS 'FAULT_SERVER')),
  CHECK (stav != 'NEDORUCENO'
         OR coalesce(duvod IN ('TIMEOUT', 'SIT', 'HTTP', 'REDIRECT', 'NENI_XML', 'TELO_PRILIS_VELKE'), 0)),
  CHECK (stav != 'LOKALNI_CHYBA'
         OR coalesce(duvod IN ('KLIC_DOCASNE_NEDOSTUPNY', 'KLIC_CHYBI', 'PODPIS', 'VELIKOST', 'SESTAVENI', 'ZASTARALA'), 0)),
  CHECK (stav != 'NEPLATNA_ODPOVED'
         OR coalesce(duvod IN ('POK_NEPLATNY', 'DAT_PRIJ_NEPLATNY', 'STRUKTURA', 'UUID_NESOUHLASI', 'TEST_PRIZNAK',
                               'OVERENI_V_OSTREM'), 0))
)"""

internal const val STARA_UDALOST_DDL = """CREATE TABLE udalost (
  id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
  cas INTEGER NOT NULL,
  typ TEXT NOT NULL CHECK (typ IN (
    'ZMENA_POKLADNY', 'ZMENA_PRODEJCE', 'CERTIFIKAT_IMPORT', 'CERTIFIKAT_AKTIVACE',
    'OBNOVA_ZALOHY', 'KLON_INSTALACE', 'RESTART_RADY', 'ROZHODNUTI_ZARIZENI', 'TREZOR_NEDOSTUPNY',
    'TREZOR_ZNACKA_OBNOVENA', 'CISLO_PROPADLO', 'OPRAVA_PLATBY', 'PRERUSENY_POKUS', 'BLOKACE',
    'ZASAH_BLOKACE', 'ZASAH_ODMITNUTA', 'PRVNI_POKUS_BLOKOVAN', 'NEPLATNA_ODPOVED',
    'ZAPIS_POK_SELHAL', 'ODCHYLKA_CASU', 'NEVEROHODNY_CAS', 'MIGRACE',
    'POSKOZENI_NEPOTVRZENO', 'QR_PO_RESTARTU')),
  detail TEXT
)"""

internal const val STARE_CISLO_DDL = """CREATE TABLE cislo_dokladu (
  porad_cis TEXT NOT NULL PRIMARY KEY,
  rok INTEGER NOT NULL,
  zarizeni INTEGER NOT NULL,
  poradi INTEGER NOT NULL CHECK (poradi BETWEEN 1 AND 9999999),
  ucel TEXT NOT NULL CHECK (ucel IN ('HOTOVE', 'QR', 'STORNO')),
  stav TEXT NOT NULL CHECK (stav IN ('REZERVOVANO', 'POUZITO', 'PROPADLO')),
  pridelen INTEGER NOT NULL,
  uzavren INTEGER,
  duvod_propadnuti TEXT CHECK (duvod_propadnuti IN ('ZRUSENO', 'NEDOKONCENO', 'OBNOVA_ZALOHY')),
  UNIQUE (rok, zarizeni, poradi),
  FOREIGN KEY (rok, zarizeni) REFERENCES ciselna_rada (rok, zarizeni),
  CHECK (porad_cis = printf('%02d%d%07d', rok % 100, zarizeni, poradi)),
  CHECK ((stav = 'REZERVOVANO') = (uzavren IS NULL)),
  CHECK ((stav = 'PROPADLO') = (duvod_propadnuti IS NOT NULL)),
  CHECK (stav != 'REZERVOVANO' OR ucel = 'QR')
)"""

/** Staré DDL s výslovně doplněnými literály; každá náhrada musí nastat právě jednou (jinak se fixture rozešla). */
internal fun rozsirStareDdl(ddl: String, nahrady: List<Pair<String, String>>): String =
    nahrady.fold(ddl) { s, (z, na) ->
        val pocet = s.windowed(z.length).count { it == z }
        check(pocet == 1) { "náhrada „$z“ ve fixture nalezena $pocet×" }
        s.replace(z, na)
    }
