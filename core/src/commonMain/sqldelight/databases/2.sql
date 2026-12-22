-- table:certifikat:certifikat
CREATE TABLE certifikat (
  id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
  alias TEXT NOT NULL UNIQUE CHECK (alias GLOB 'eet-*' AND length(CAST(alias AS BLOB)) = length(alias)),
  der BLOB NOT NULL CHECK (length(der) BETWEEN 300 AND 8192),
  otisk_sha256 TEXT NOT NULL UNIQUE CHECK (length(otisk_sha256) = 64 AND length(CAST(otisk_sha256 AS BLOB)) = 64
                                           AND otisk_sha256 NOT GLOB '*[^0-9a-f]*'),
  subjekt TEXT NOT NULL,
  eic TEXT,
  vydavatel TEXT NOT NULL,
  vydavatel_aki TEXT,
  root_otisk TEXT,
  politika_oid TEXT,
  platny_od INTEGER NOT NULL,
  platny_do INTEGER NOT NULL,
  importovan INTEGER NOT NULL,
  aktivni INTEGER NOT NULL DEFAULT 0 CHECK (aktivni IN (0, 1)),
  CHECK (platny_do > platny_od)
)

-- table:ciselna_rada:ciselna_rada
CREATE TABLE ciselna_rada (
  rok INTEGER NOT NULL CHECK (rok BETWEEN 2026 AND 2099),
  zarizeni INTEGER NOT NULL CHECK (zarizeni BETWEEN 0 AND 9),
  posledni INTEGER NOT NULL CHECK (posledni BETWEEN 0 AND 9999999),
  PRIMARY KEY (rok, zarizeni)
)

-- table:cislo_dokladu:cislo_dokladu
CREATE TABLE cislo_dokladu (
  porad_cis TEXT NOT NULL PRIMARY KEY,
  rok INTEGER NOT NULL,
  zarizeni INTEGER NOT NULL,
  poradi INTEGER NOT NULL CHECK (poradi BETWEEN 1 AND 9999999),
  ucel TEXT NOT NULL CHECK (ucel IN ('HOTOVE', 'QR', 'STORNO')),
  stav TEXT NOT NULL CHECK (stav IN ('REZERVOVANO', 'POUZITO', 'PROPADLO')),
  pridelen INTEGER NOT NULL,
  uzavren INTEGER,
  duvod_propadnuti TEXT,
  UNIQUE (rok, zarizeni, poradi),
  FOREIGN KEY (rok, zarizeni) REFERENCES ciselna_rada (rok, zarizeni),
  CHECK (porad_cis = printf('%02d%d%07d', rok % 100, zarizeni, poradi)),
  CHECK ((stav = 'REZERVOVANO') = (uzavren IS NULL)),
  CHECK ((stav = 'PROPADLO') = (duvod_propadnuti IS NOT NULL)),
  CHECK (stav != 'REZERVOVANO' OR ucel = 'QR')
)

-- table:db_info:db_info
CREATE TABLE db_info (
  id INTEGER NOT NULL PRIMARY KEY CHECK (id = 1),
  prostredi TEXT NOT NULL CHECK (prostredi IN ('PLAYGROUND', 'PRODUKCE')),
  rezim TEXT NOT NULL CHECK (rezim IN ('PLNY', 'JEN_OVERENI')),
  instalace TEXT NOT NULL,
  vytvoreno INTEGER NOT NULL,
  CHECK (rezim = 'PLNY' OR prostredi = 'PLAYGROUND')
)

-- table:export_dat:export_dat
CREATE TABLE export_dat (
  id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
  rok INTEGER NOT NULL CHECK (rok BETWEEN 2026 AND 2099),
  verze_formatu INTEGER NOT NULL CHECK (verze_formatu BETWEEN 1 AND 99),
  trzba_max INTEGER NOT NULL CHECK (trzba_max >= 0),
  udalost_max INTEGER NOT NULL CHECK (udalost_max >= 0),
  pocet_trzeb INTEGER NOT NULL CHECK (pocet_trzeb >= 0),
  pocet_cisel INTEGER NOT NULL CHECK (pocet_cisel >= 0),
  vytvoreno INTEGER NOT NULL,
  otisk_sha256 TEXT CHECK (otisk_sha256 IS NULL OR (length(otisk_sha256) = 64 AND length(CAST(otisk_sha256 AS BLOB)) = 64
                                                    AND otisk_sha256 NOT GLOB '*[^0-9a-f]*')),
  potvrzeno INTEGER,
  overeno INTEGER,
  CHECK ((potvrzeno IS NULL AND overeno IS NULL) OR otisk_sha256 IS NOT NULL)
)

-- table:nastaveni:nastaveni
CREATE TABLE nastaveni (klic TEXT NOT NULL PRIMARY KEY, hodnota TEXT NOT NULL)

-- table:pokladna:pokladna
CREATE TABLE pokladna (
  id INTEGER NOT NULL PRIMARY KEY CHECK (id = 1),
  eic_popl TEXT NOT NULL CHECK (substr(eic_popl, 1, 2) = 'CZ' AND length(eic_popl) BETWEEN 10 AND 12
                                 AND length(CAST(eic_popl AS BLOB)) = length(eic_popl)
                                 AND substr(eic_popl, 3) NOT GLOB '*[^0-9]*'),
  id_jednotky INTEGER NOT NULL CHECK (id_jednotky BETWEEN 1 AND 999999999),
  id_pokl TEXT NOT NULL CHECK (length(id_pokl) BETWEEN 1 AND 20 AND length(CAST(id_pokl AS BLOB)) = length(id_pokl)
                               AND id_pokl NOT GLOB '*[^0-9a-zA-Z.,:;/#_ -]*'),
  cislo_zarizeni INTEGER NOT NULL CHECK (cislo_zarizeni BETWEEN 0 AND 9),
  mezni_doba_ms INTEGER NOT NULL CHECK (mezni_doba_ms BETWEEN 2000 AND 20000),
  zmeneno INTEGER NOT NULL
)

-- table:pokus_odeslani:pokus_odeslani
CREATE TABLE pokus_odeslani (
  id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
  trzba_id INTEGER NOT NULL REFERENCES trzba (id) ON DELETE CASCADE,
  uuid_zpravy TEXT NOT NULL UNIQUE CHECK (length(uuid_zpravy) = 36 AND length(CAST(uuid_zpravy AS BLOB)) = 36),
  prvni_zaslani INTEGER NOT NULL CHECK (prvni_zaslani IN (0, 1)),
  dat_odesl INTEGER NOT NULL,
  spoustec TEXT NOT NULL,
  pri_blokaci INTEGER NOT NULL DEFAULT 0 CHECK (pri_blokaci IN (0, 1)),
  certifikat_id INTEGER NOT NULL REFERENCES certifikat (id),
  stav TEXT NOT NULL CHECK (stav IN ('PROBIHA', 'PRIJATO', 'DOCASNA_CHYBA', 'NEDORUCENO',
                                     'NEPLATNA_ODPOVED', 'ODMITNUTO', 'PRERUSENO', 'LOKALNI_CHYBA')),
  duvod TEXT,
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
  CHECK (pok IS NULL OR (length(pok) = 39 AND length(CAST(pok AS BLOB)) = 39))
)

-- table:polozka:polozka
CREATE TABLE polozka (
  id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
  trzba_id INTEGER NOT NULL REFERENCES trzba (id) ON DELETE CASCADE,
  poradi INTEGER NOT NULL,
  nazev TEXT NOT NULL CHECK (length(nazev) BETWEEN 1 AND 100 AND instr(CAST(nazev AS BLOB), zeroblob(1)) = 0),
  mnozstvi_tisicin INTEGER NOT NULL CHECK (mnozstvi_tisicin != 0),
  cena_jednotkova INTEGER NOT NULL,
  cena_celkem INTEGER NOT NULL,
  predvolba_id INTEGER REFERENCES predvolba (id),
  UNIQUE (trzba_id, poradi)
)

-- table:predvolba:predvolba
CREATE TABLE predvolba (
  id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
  nazev TEXT NOT NULL CHECK (length(nazev) BETWEEN 1 AND 100 AND instr(CAST(nazev AS BLOB), zeroblob(1)) = 0),
  cena_jednotkova INTEGER NOT NULL CHECK (cena_jednotkova BETWEEN 1 AND 9999999999),
  poradi INTEGER NOT NULL CHECK (poradi BETWEEN 0 AND 9999),
  aktivni INTEGER NOT NULL DEFAULT 1 CHECK (aktivni IN (0, 1)),
  vytvoreno INTEGER NOT NULL,
  zmeneno INTEGER NOT NULL
)

-- table:prodejce:prodejce
CREATE TABLE prodejce (
  id INTEGER NOT NULL PRIMARY KEY CHECK (id = 1),
  jmeno TEXT NOT NULL CHECK (length(jmeno) BETWEEN 1 AND 100 AND instr(CAST(jmeno AS BLOB), zeroblob(1)) = 0),
  ico TEXT CHECK (ico IS NULL OR (length(ico) = 8 AND length(CAST(ico AS BLOB)) = 8 AND ico NOT GLOB '*[^0-9]*')),
  adresa TEXT NOT NULL CHECK (length(adresa) BETWEEN 1 AND 200 AND instr(CAST(adresa AS BLOB), zeroblob(1)) = 0),
  provozovna TEXT CHECK (provozovna IS NULL
                         OR (length(provozovna) BETWEEN 1 AND 100 AND instr(CAST(provozovna AS BLOB), zeroblob(1)) = 0)),
  text_paticka TEXT CHECK (text_paticka IS NULL
                           OR (length(text_paticka) BETWEEN 1 AND 200 AND instr(CAST(text_paticka AS BLOB), zeroblob(1)) = 0)),
  vychozi_popis TEXT CHECK (vychozi_popis IS NULL
                            OR (length(vychozi_popis) BETWEEN 1 AND 100 AND instr(CAST(vychozi_popis AS BLOB), zeroblob(1)) = 0)),
  iban TEXT CHECK (iban IS NULL OR (length(iban) = 24 AND length(CAST(iban AS BLOB)) = 24 AND substr(iban, 1, 2) = 'CZ'
                                    AND substr(iban, 3) NOT GLOB '*[^0-9]*')),
  qr_zprava TEXT CHECK (qr_zprava IS NULL OR (length(qr_zprava) BETWEEN 1 AND 60 AND instr(qr_zprava, '*') = 0
                        AND instr(CAST(qr_zprava AS BLOB), zeroblob(1)) = 0)),
  zmeneno INTEGER NOT NULL
)

-- table:rezervace_polozka:rezervace_polozka
CREATE TABLE rezervace_polozka (
  porad_cis TEXT NOT NULL REFERENCES rezervace_qr (porad_cis) ON DELETE CASCADE,
  poradi INTEGER NOT NULL,
  nazev TEXT NOT NULL,
  mnozstvi_tisicin INTEGER NOT NULL,
  cena_jednotkova INTEGER NOT NULL,
  cena_celkem INTEGER NOT NULL,
  predvolba_id INTEGER REFERENCES predvolba (id),
  PRIMARY KEY (porad_cis, poradi)
)

-- table:rezervace_qr:rezervace_qr
CREATE TABLE rezervace_qr (
  porad_cis TEXT NOT NULL PRIMARY KEY REFERENCES cislo_dokladu (porad_cis),
  castka_qr INTEGER NOT NULL CHECK (castka_qr > 0),
  celkem INTEGER NOT NULL,
  CHECK (celkem >= castka_qr)
)

-- table:trzba:trzba
CREATE TABLE trzba (
  id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
  prostredi TEXT NOT NULL CHECK (prostredi IN ('PLAYGROUND', 'PRODUKCE')),
  typ TEXT NOT NULL CHECK (typ IN ('PRODEJ', 'STORNO')),
  porad_cis TEXT NOT NULL REFERENCES cislo_dokladu (porad_cis),
  eic_popl TEXT NOT NULL,
  id_jednotky INTEGER NOT NULL,
  id_pokl TEXT NOT NULL,
  dat_trzby INTEGER NOT NULL,
  celk_trzba INTEGER NOT NULL CHECK (abs(celk_trzba) < 10000000000),
  castka_hotove INTEGER NOT NULL,
  castka_qr INTEGER NOT NULL,
  data_xml TEXT NOT NULL CHECK (substr(data_xml, 1, 9) = '<v4:Data ' AND length(data_xml) <= 2048
                                AND instr(CAST(data_xml AS BLOB), zeroblob(1)) = 0),
  puvodni_trzba_id INTEGER REFERENCES trzba (id),
  duvod_bez_vazby TEXT,
  puvodni_porad_cis TEXT,
  stav_eet TEXT NOT NULL DEFAULT 'CEKA' CHECK (stav_eet IN ('CEKA', 'POTVRZENA', 'ODMITNUTA')),
  pok TEXT,
  dat_prij INTEGER,
  dalsi_pokus_po INTEGER,
  vytvoreno INTEGER NOT NULL,
  CHECK (castka_hotove + castka_qr = celk_trzba),
  CHECK (
    (typ = 'PRODEJ' AND celk_trzba > 0 AND castka_hotove >= 0 AND castka_qr >= 0 AND puvodni_trzba_id IS NULL
     AND duvod_bez_vazby IS NULL AND puvodni_porad_cis IS NULL)
    OR (typ = 'STORNO' AND celk_trzba < 0 AND castka_hotove <= 0 AND castka_qr <= 0)
  ),
  CHECK ((stav_eet = 'POTVRZENA') = (pok IS NOT NULL)),
  CHECK (pok IS NULL OR (length(pok) = 39 AND length(CAST(pok AS BLOB)) = 39)),
  CHECK ((pok IS NULL) = (dat_prij IS NULL)),
  CHECK (instr(data_xml, ' eic_popl="' || eic_popl || '"') > 0),
  CHECK (instr(data_xml, ' id_jednotky="' || id_jednotky || '"') > 0),
  CHECK (instr(data_xml, ' id_pokl="' || id_pokl || '"') > 0),
  CHECK (instr(data_xml, ' porad_cis="' || porad_cis || '"') > 0),
  CHECK (instr(data_xml, ' celk_trzba="' || printf('%s%d.%02d', CASE WHEN celk_trzba < 0 THEN '-' ELSE '' END,
                                                    abs(celk_trzba) / 100, abs(celk_trzba) % 100) || '"') > 0)
)

-- table:udalost:udalost
CREATE TABLE udalost (
  id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
  cas INTEGER NOT NULL,
  typ TEXT NOT NULL,
  detail TEXT
)

-- table:uzaverka:uzaverka
CREATE TABLE uzaverka (
  id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
  vytvoreno INTEGER NOT NULL,
  trzba_po INTEGER NOT NULL CHECK (trzba_po >= 0),
  trzba_do INTEGER NOT NULL,
  cas_od INTEGER,
  cas_do INTEGER,
  pocet_prodeju INTEGER NOT NULL CHECK (pocet_prodeju >= 0),
  pocet_storen INTEGER NOT NULL CHECK (pocet_storen >= 0),
  prodej_hotove INTEGER NOT NULL CHECK (prodej_hotove >= 0),
  prodej_qr INTEGER NOT NULL CHECK (prodej_qr >= 0),
  storno_hotove INTEGER NOT NULL CHECK (storno_hotove <= 0),
  storno_prevod INTEGER NOT NULL CHECK (storno_prevod <= 0),
  vratky_bez_vazby INTEGER NOT NULL CHECK (vratky_bez_vazby <= 0),
  pocet_propadlych INTEGER NOT NULL CHECK (pocet_propadlych >= 0),
  eet_potvrzeno INTEGER NOT NULL CHECK (eet_potvrzeno >= 0),
  eet_ceka INTEGER NOT NULL CHECK (eet_ceka >= 0),
  eet_odmitnuto INTEGER NOT NULL CHECK (eet_odmitnuto >= 0),
  fronta_ceka INTEGER NOT NULL CHECK (fronta_ceka >= 0),
  fronta_odmitnuto INTEGER NOT NULL CHECK (fronta_odmitnuto >= 0),
  fronta_po24h INTEGER NOT NULL CHECK (fronta_po24h >= 0),
  fronta_po48h INTEGER NOT NULL CHECK (fronta_po48h >= 0),
  fronta_blokace TEXT CHECK (fronta_blokace IS NULL
                             OR (length(fronta_blokace) BETWEEN 1 AND 200
                                 AND length(CAST(fronta_blokace AS BLOB)) = length(fronta_blokace)
                                 AND fronta_blokace NOT GLOB '*[^A-Z0-9_,]*')),
  hotovost_pocatek INTEGER CHECK (hotovost_pocatek IS NULL OR hotovost_pocatek BETWEEN 0 AND 9999999999),
  hotovost_konec INTEGER CHECK (hotovost_konec IS NULL OR hotovost_konec BETWEEN 0 AND 9999999999),
  verze INTEGER NOT NULL CHECK (verze BETWEEN 1 AND 99),
  CHECK (trzba_do >= trzba_po),
  CHECK ((cas_od IS NULL) = (cas_do IS NULL) AND (cas_od IS NULL OR cas_od <= cas_do)),
  CHECK ((cas_od IS NULL) = (pocet_prodeju + pocet_storen = 0)),
  CHECK (eet_potvrzeno + eet_ceka + eet_odmitnuto = pocet_prodeju + pocet_storen),
  CHECK (fronta_po48h <= fronta_po24h AND fronta_po24h <= fronta_ceka + fronta_odmitnuto),
  CHECK (vratky_bez_vazby >= storno_hotove + storno_prevod)
)

-- table:varovani:varovani
CREATE TABLE varovani (
  pokus_id INTEGER NOT NULL REFERENCES pokus_odeslani (id) ON DELETE CASCADE,
  poradi INTEGER NOT NULL,
  kod INTEGER NOT NULL,
  text TEXT NOT NULL,
  PRIMARY KEY (pokus_id, poradi)
)

-- table:vydana_uctenka:vydana_uctenka
CREATE TABLE vydana_uctenka (
  id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
  trzba_id INTEGER NOT NULL REFERENCES trzba (id) ON DELETE CASCADE,
  poradi INTEGER NOT NULL CHECK (poradi BETWEEN 1 AND 9999),
  kanal TEXT NOT NULL CHECK (kanal IN ('DISPLEJ', 'PDF', 'TISK', 'EMAIL')),
  cas INTEGER NOT NULL,
  popis_sortimentu TEXT CHECK (popis_sortimentu IS NULL OR (length(popis_sortimentu) BETWEEN 1 AND 100
                               AND instr(CAST(popis_sortimentu AS BLOB), zeroblob(1)) = 0)),
  UNIQUE (trzba_id, poradi)
)

-- index:certifikat_jeden_aktivni:certifikat
CREATE UNIQUE INDEX certifikat_jeden_aktivni ON certifikat (aktivni) WHERE aktivni = 1

-- index:cislo_jedna_rezervace:cislo_dokladu
CREATE UNIQUE INDEX cislo_jedna_rezervace ON cislo_dokladu (stav) WHERE stav = 'REZERVOVANO'

-- index:cislo_pridelen:cislo_dokladu
CREATE INDEX cislo_pridelen ON cislo_dokladu (pridelen)

-- index:export_dat_rok:export_dat
CREATE INDEX export_dat_rok ON export_dat (rok, id)

-- index:pokus_jeden_bezici:pokus_odeslani
CREATE UNIQUE INDEX pokus_jeden_bezici ON pokus_odeslani (trzba_id) WHERE stav = 'PROBIHA'

-- index:pokus_jeden_prvni:pokus_odeslani
CREATE UNIQUE INDEX pokus_jeden_prvni ON pokus_odeslani (trzba_id)
  WHERE prvni_zaslani = 1 AND stav != 'LOKALNI_CHYBA'

-- index:pokus_prijato:pokus_odeslani
CREATE INDEX pokus_prijato ON pokus_odeslani (dat_prij) WHERE stav = 'PRIJATO'

-- index:pokus_trzba:pokus_odeslani
CREATE INDEX pokus_trzba ON pokus_odeslani (trzba_id, id)

-- index:predvolba_poradi:predvolba
CREATE INDEX predvolba_poradi ON predvolba (aktivni, poradi, id)

-- index:trzba_bez_vazby:trzba
CREATE INDEX trzba_bez_vazby ON trzba (puvodni_porad_cis) WHERE puvodni_trzba_id IS NULL AND typ = 'STORNO'

-- index:trzba_cas:trzba
CREATE INDEX trzba_cas ON trzba (dat_trzby, id)

-- index:trzba_fronta:trzba
CREATE INDEX trzba_fronta ON trzba (dat_trzby, id) WHERE stav_eet = 'CEKA'

-- index:trzba_odmitnute:trzba
CREATE INDEX trzba_odmitnute ON trzba (dat_trzby, id) WHERE stav_eet = 'ODMITNUTA'

-- index:trzba_porad_cis:trzba
CREATE UNIQUE INDEX trzba_porad_cis ON trzba (porad_cis)

-- index:trzba_storna:trzba
CREATE INDEX trzba_storna ON trzba (puvodni_trzba_id) WHERE puvodni_trzba_id IS NOT NULL

-- index:udalost_typ:udalost
CREATE INDEX udalost_typ ON udalost (typ, id)

-- trigger:certifikat_aktivace_audit:certifikat
CREATE TRIGGER certifikat_aktivace_audit BEFORE UPDATE OF aktivni ON certifikat
WHEN new.aktivni IS NOT old.aktivni AND new.aktivni IS NOT 0
 AND NOT EXISTS (SELECT 1 FROM udalost u WHERE u.id = (SELECT max(id) FROM udalost) AND u.typ = 'CERTIFIKAT_AKTIVACE'
                 AND substr(u.detail, 1, length('id=' || new.id || ';')) = 'id=' || new.id || ';')
BEGIN SELECT RAISE(ABORT, 'aktivace certifikatu bez auditu'); END

-- trigger:certifikat_alias_presny:certifikat
CREATE TRIGGER certifikat_alias_presny BEFORE INSERT ON certifikat
WHEN (new.alias IS NOT ('eet-pg-' || substr(new.otisk_sha256, 1, 16))
      AND new.alias IS NOT ('eet-prod-' || substr(new.otisk_sha256, 1, 16)))
 OR coalesce(length(CAST(new.alias AS BLOB)) NOT IN (23, 25), 1)
BEGIN SELECT RAISE(ABORT, 'alias certifikatu neodpovida otisku'); END

-- trigger:certifikat_id_nemenne:certifikat
CREATE TRIGGER certifikat_id_nemenne BEFORE UPDATE ON certifikat WHEN new.id IS NOT old.id
BEGIN SELECT RAISE(ABORT, 'id certifikatu je nemenne'); END

-- trigger:certifikat_nemazat:certifikat
CREATE TRIGGER certifikat_nemazat BEFORE DELETE ON certifikat
BEGIN SELECT RAISE(ABORT, 'certifikat nelze smazat'); END

-- trigger:certifikat_nemenny:certifikat
CREATE TRIGGER certifikat_nemenny
BEFORE UPDATE OF alias, der, otisk_sha256, subjekt, eic, vydavatel, vydavatel_aki, root_otisk,
                 politika_oid, platny_od, platny_do, importovan ON certifikat
BEGIN SELECT RAISE(ABORT, 'certifikat je nemenny'); END

-- trigger:certifikat_prostredi:certifikat
CREATE TRIGGER certifikat_prostredi BEFORE INSERT ON certifikat
WHEN NOT EXISTS (SELECT 1 FROM db_info WHERE id = 1 AND (
  (prostredi = 'PLAYGROUND' AND new.alias GLOB 'eet-pg-*') OR (prostredi = 'PRODUKCE' AND new.alias GLOB 'eet-prod-*')))
BEGIN SELECT RAISE(ABORT, 'certifikat neodpovida prostredi databaze'); END

-- trigger:certifikat_vznik_neaktivni:certifikat
CREATE TRIGGER certifikat_vznik_neaktivni BEFORE INSERT ON certifikat
WHEN new.aktivni IS NOT 0
BEGIN SELECT RAISE(ABORT, 'certifikat vznika jen neaktivni'); END

-- trigger:cislo_identita_nemenna:cislo_dokladu
CREATE TRIGGER cislo_identita_nemenna
BEFORE UPDATE OF porad_cis, rok, zarizeni, poradi, ucel, pridelen ON cislo_dokladu
BEGIN SELECT RAISE(ABORT, 'identita cisla je nemenna'); END

-- trigger:cislo_jen_plny:cislo_dokladu
CREATE TRIGGER cislo_jen_plny BEFORE INSERT ON cislo_dokladu
WHEN (SELECT rezim FROM db_info WHERE id = 1) IS NOT 'PLNY'
BEGIN SELECT RAISE(ABORT, 'cislo jen v rezimu PLNY'); END

-- trigger:cislo_konecny_stav:cislo_dokladu
CREATE TRIGGER cislo_konecny_stav BEFORE UPDATE OF stav, uzavren, duvod_propadnuti ON cislo_dokladu
WHEN old.stav IS NOT 'REZERVOVANO'
BEGIN SELECT RAISE(ABORT, 'cislo dokladu je uzavrene'); END

-- trigger:cislo_nemazat:cislo_dokladu
CREATE TRIGGER cislo_nemazat BEFORE DELETE ON cislo_dokladu
WHEN NOT coalesce(old.stav IS NOT 'REZERVOVANO'
  AND old.porad_cis IS NOT (SELECT porad_cis FROM cislo_dokladu WHERE rowid = (SELECT max(rowid) FROM cislo_dokladu))
  AND EXISTS (SELECT 1 FROM udalost u WHERE u.id = (SELECT max(id) FROM udalost) AND u.typ = 'ROCNI_MAZANI'
              AND substr(u.detail, 1, 19) = 'rok=' || old.rok || ';trzba_max='), 0)
BEGIN SELECT RAISE(ABORT, 'cislo nelze smazat'); END

-- trigger:cislo_propadnuti_i:cislo_dokladu
CREATE TRIGGER cislo_propadnuti_i BEFORE INSERT ON cislo_dokladu
WHEN new.duvod_propadnuti IS NOT NULL AND new.duvod_propadnuti NOT IN ('ZRUSENO', 'NEDOKONCENO', 'OBNOVA_ZALOHY')
BEGIN SELECT RAISE(ABORT, 'duvod propadnuti mimo vycet'); END

-- trigger:cislo_propadnuti_u:cislo_dokladu
CREATE TRIGGER cislo_propadnuti_u BEFORE UPDATE ON cislo_dokladu
WHEN new.duvod_propadnuti IS NOT NULL AND new.duvod_propadnuti NOT IN ('ZRUSENO', 'NEDOKONCENO', 'OBNOVA_ZALOHY')
BEGIN SELECT RAISE(ABORT, 'duvod propadnuti mimo vycet'); END

-- trigger:cislo_z_rady:cislo_dokladu
CREATE TRIGGER cislo_z_rady BEFORE INSERT ON cislo_dokladu
WHEN new.poradi IS NOT (SELECT posledni FROM ciselna_rada WHERE rok = new.rok AND zarizeni = new.zarizeni)
BEGIN SELECT RAISE(ABORT, 'cislo neni posledni v rade'); END

-- trigger:db_info_instalace_audit:db_info
CREATE TRIGGER db_info_instalace_audit BEFORE UPDATE OF instalace ON db_info
WHEN new.instalace IS NOT old.instalace AND EXISTS (SELECT 1 FROM db_info WHERE id = 1)
 AND NOT EXISTS (SELECT 1 FROM udalost u WHERE u.id = (SELECT max(id) FROM udalost)
                 AND ((u.typ = 'KLON_INSTALACE' AND substr(u.detail, 1, 8) = 'situace='
                       AND u.cas = (SELECT zmeneno FROM pokladna WHERE id = 1))
                   OR u.typ = 'OBNOVA_ZALOHY'))
BEGIN SELECT RAISE(ABORT, 'zmena instalace bez auditu'); END

-- trigger:db_info_instalace_spotreba:db_info
CREATE TRIGGER db_info_instalace_spotreba AFTER UPDATE OF instalace ON db_info
WHEN new.instalace IS NOT old.instalace
BEGIN
  INSERT INTO udalost (cas, typ, detail)
  VALUES (coalesce((SELECT cas FROM udalost WHERE id = (SELECT max(id) FROM udalost)), 0),
          'KLON_INSTALACE', 'spotrebovano;instalace');
END

-- trigger:db_info_jediny:db_info
CREATE TRIGGER db_info_jediny BEFORE INSERT ON db_info WHEN EXISTS (SELECT 1 FROM db_info)
BEGIN SELECT RAISE(ABORT, 'db_info uz existuje'); END

-- trigger:db_info_nemazat:db_info
CREATE TRIGGER db_info_nemazat BEFORE DELETE ON db_info
BEGIN SELECT RAISE(ABORT, 'db_info nelze smazat'); END

-- trigger:db_info_nemenne:db_info
CREATE TRIGGER db_info_nemenne BEFORE UPDATE OF id, prostredi, rezim, vytvoreno ON db_info
BEGIN SELECT RAISE(ABORT, 'db_info je nemenne'); END

-- trigger:export_dat_doplneni:export_dat
CREATE TRIGGER export_dat_doplneni BEFORE UPDATE OF otisk_sha256, potvrzeno, overeno ON export_dat
WHEN NOT coalesce(
  (old.otisk_sha256 IS NULL AND new.otisk_sha256 IS NOT NULL AND new.potvrzeno IS NULL AND new.overeno IS NULL)
  OR (old.otisk_sha256 IS NOT NULL AND new.otisk_sha256 IS old.otisk_sha256
      AND (old.potvrzeno IS NULL OR new.potvrzeno IS old.potvrzeno)
      AND (old.overeno IS NULL OR new.overeno IS old.overeno)
      AND (new.potvrzeno IS NOT old.potvrzeno OR new.overeno IS NOT old.overeno)),
  0)
BEGIN SELECT RAISE(ABORT, 'export: neplatna zmena'); END

-- trigger:export_dat_id_nemenne:export_dat
CREATE TRIGGER export_dat_id_nemenne BEFORE UPDATE ON export_dat WHEN new.id IS NOT old.id
BEGIN SELECT RAISE(ABORT, 'id exportu je nemenne'); END

-- trigger:export_dat_nemazat:export_dat
CREATE TRIGGER export_dat_nemazat BEFORE DELETE ON export_dat
BEGIN SELECT RAISE(ABORT, 'export nelze smazat'); END

-- trigger:export_dat_nemenny:export_dat
CREATE TRIGGER export_dat_nemenny
BEFORE UPDATE OF rok, verze_formatu, trzba_max, udalost_max, pocet_trzeb, pocet_cisel, vytvoreno ON export_dat
BEGIN SELECT RAISE(ABORT, 'export je nemenny'); END

-- trigger:export_dat_vznik:export_dat
CREATE TRIGGER export_dat_vznik BEFORE INSERT ON export_dat
WHEN NOT coalesce(
  (SELECT rezim FROM db_info WHERE id = 1) IS 'PLNY'
  AND new.otisk_sha256 IS NULL AND new.potvrzeno IS NULL AND new.overeno IS NULL
  AND new.trzba_max <= (SELECT coalesce(max(id), 0) FROM trzba)
  AND new.udalost_max <= (SELECT coalesce(max(id), 0) FROM udalost)
  AND new.rok < CAST(strftime('%Y', new.vytvoreno + 3600, 'unixepoch') AS INTEGER)
  AND (NOT EXISTS (SELECT 1 FROM cislo_dokladu WHERE rok = new.rok)
    OR (new.pocet_cisel = (SELECT count(*) FROM cislo_dokladu WHERE rok = new.rok)
        AND new.pocet_trzeb = (SELECT count(*) FROM cislo_dokladu c JOIN trzba t ON t.porad_cis = c.porad_cis
                               WHERE c.rok = new.rok)
        AND NOT EXISTS (SELECT 1 FROM cislo_dokladu WHERE rok = new.rok AND stav = 'REZERVOVANO')
        AND NOT EXISTS (SELECT 1 FROM cislo_dokladu c JOIN trzba t ON t.porad_cis = c.porad_cis
                        WHERE c.rok = new.rok AND (t.stav_eet IS NOT 'POTVRZENA' OR t.id > new.trzba_max))
        AND NOT EXISTS (SELECT 1 FROM cislo_dokladu c
          JOIN udalost pr ON pr.typ = 'CISLO_PROPADLO' AND pr.detail = 'porad=' || c.porad_cis || ';duvod=NEDOKONCENO;restart=1'
          JOIN udalost v ON v.id = pr.id + 1 AND v.typ = 'RESTART_RADY' AND substr(v.detail, 1, 8) = 'situace='
          WHERE c.rok = new.rok AND c.ucel = 'QR' AND c.stav = 'PROPADLO' AND c.duvod_propadnuti = 'NEDOKONCENO'
            AND EXISTS (SELECT 1 FROM udalost z WHERE z.typ = 'QR_PO_RESTARTU' AND z.detail = 'zaplaceno;porad=' || c.porad_cis)
            AND NOT EXISTS (SELECT 1 FROM udalost u WHERE u.typ = 'QR_PO_RESTARTU'
                            AND (u.detail = 'odmitnuto;puvodni=' || c.porad_cis
                                 OR (substr(u.detail, 1, 6) = 'porad=' AND substr(u.detail, -10) = c.porad_cis)))))),
  0)
BEGIN SELECT RAISE(ABORT, 'export neodpovida stavu databaze'); END

-- trigger:pokladna_z_audit:pokladna
CREATE TRIGGER pokladna_z_audit BEFORE UPDATE OF cislo_zarizeni ON pokladna
WHEN new.cislo_zarizeni IS NOT old.cislo_zarizeni AND EXISTS (SELECT 1 FROM db_info WHERE id = 1)
 AND NOT EXISTS (SELECT 1 FROM udalost u WHERE u.id = (SELECT max(id) FROM udalost)
                 AND u.typ IN ('ROZHODNUTI_ZARIZENI', 'KLON_INSTALACE', 'RESTART_RADY', 'ZMENA_POKLADNY')
                 AND u.cas = new.zmeneno
                 AND instr(u.detail, ';z=' || old.cislo_zarizeni || '->' || new.cislo_zarizeni) > 0)
BEGIN SELECT RAISE(ABORT, 'zmena cisla zarizeni bez auditu'); END

-- trigger:pokladna_z_audit_insert:pokladna
CREATE TRIGGER pokladna_z_audit_insert BEFORE INSERT ON pokladna
WHEN EXISTS (SELECT 1 FROM db_info WHERE id = 1)
 AND NOT EXISTS (SELECT 1 FROM udalost u WHERE u.id = (SELECT max(id) FROM udalost)
                 AND u.typ IN ('ZMENA_POKLADNY', 'ROZHODNUTI_ZARIZENI')
                 AND u.cas = new.zmeneno
                 AND instr(u.detail, 'z=->' || new.cislo_zarizeni) > 0)
BEGIN SELECT RAISE(ABORT, 'nastaveni cisla zarizeni bez auditu'); END

-- trigger:pokladna_z_insert:pokladna
CREATE TRIGGER pokladna_z_insert BEFORE INSERT ON pokladna
WHEN NOT EXISTS (SELECT 1 FROM db_info WHERE id = 1 AND (prostredi = 'PLAYGROUND') = (new.cislo_zarizeni = 0))
BEGIN SELECT RAISE(ABORT, 'cislo zarizeni neodpovida prostredi'); END

-- trigger:pokladna_z_update:pokladna
CREATE TRIGGER pokladna_z_update BEFORE UPDATE OF cislo_zarizeni ON pokladna
WHEN NOT EXISTS (SELECT 1 FROM db_info WHERE id = 1 AND (prostredi = 'PLAYGROUND') = (new.cislo_zarizeni = 0))
BEGIN SELECT RAISE(ABORT, 'cislo zarizeni neodpovida prostredi'); END

-- trigger:pokus_hlavicka_nemenna:pokus_odeslani
CREATE TRIGGER pokus_hlavicka_nemenna
BEFORE UPDATE OF trzba_id, uuid_zpravy, prvni_zaslani, dat_odesl, spoustec, pri_blokaci, certifikat_id
ON pokus_odeslani
BEGIN SELECT RAISE(ABORT, 'hlavicka pokusu je nemenna'); END

-- trigger:pokus_id_nemenne:pokus_odeslani
CREATE TRIGGER pokus_id_nemenne BEFORE UPDATE ON pokus_odeslani WHEN new.id IS NOT old.id
BEGIN SELECT RAISE(ABORT, 'id pokusu je nemenne'); END

-- trigger:pokus_konecny:pokus_odeslani
CREATE TRIGGER pokus_konecny BEFORE UPDATE ON pokus_odeslani WHEN old.stav IS NOT 'PROBIHA'
BEGIN SELECT RAISE(ABORT, 'ukonceny pokus je nemenny'); END

-- trigger:pokus_nemazat:pokus_odeslani
CREATE TRIGGER pokus_nemazat BEFORE DELETE ON pokus_odeslani
WHEN EXISTS (SELECT 1 FROM trzba WHERE id = old.trzba_id)
BEGIN SELECT RAISE(ABORT, 'pokus nelze smazat'); END

-- trigger:pokus_spoustec_i:pokus_odeslani
CREATE TRIGGER pokus_spoustec_i BEFORE INSERT ON pokus_odeslani
WHEN new.spoustec IS NULL
  OR new.spoustec NOT IN ('PRODEJ', 'SIT', 'START', 'POPREDI', 'RUCNE', 'PLAN', 'POZADI', 'UZAVERKA', 'CERTIFIKAT')
BEGIN SELECT RAISE(ABORT, 'spoustec pokusu mimo vycet'); END

-- trigger:pokus_spoustec_u:pokus_odeslani
CREATE TRIGGER pokus_spoustec_u BEFORE UPDATE ON pokus_odeslani
WHEN new.spoustec IS NULL
  OR new.spoustec NOT IN ('PRODEJ', 'SIT', 'START', 'POPREDI', 'RUCNE', 'PLAN', 'POZADI', 'UZAVERKA', 'CERTIFIKAT')
BEGIN SELECT RAISE(ABORT, 'spoustec pokusu mimo vycet'); END

-- trigger:pokus_vysledek_i:pokus_odeslani
CREATE TRIGGER pokus_vysledek_i BEFORE INSERT ON pokus_odeslani
BEGIN
  SELECT RAISE(ABORT, 'duvod pokusu mimo vycet')
   WHERE new.duvod IS NOT NULL AND new.duvod NOT IN (
     'KLIC_DOCASNE_NEDOSTUPNY', 'KLIC_CHYBI', 'PODPIS', 'VELIKOST', 'SESTAVENI', 'ZASTARALA', 'PRED_ODESLANIM',
     'POK_NEPLATNY', 'UUID_NESOUHLASI', 'TEST_PRIZNAK', 'OVERENI_V_OSTREM', 'DAT_PRIJ_NEPLATNY', 'STRUKTURA',
     'PODPIS_NEOVEREN', 'FAULT_SERVER', 'FAULT_CLIENT', 'TIMEOUT', 'SIT', 'HTTP', 'REDIRECT', 'NENI_XML',
     'TELO_PRILIS_VELKE');
  SELECT RAISE(ABORT, 'vysledek pokusu je nekonzistentni')
   WHERE NOT coalesce(
     (new.stav IN ('PROBIHA', 'PRERUSENO', 'PRIJATO') AND new.duvod IS NULL)
     OR (new.stav = 'ODMITNUTO'
         AND ((coalesce(new.kod_chyby > 0 AND new.kod_chyby != 8, 0) AND new.duvod IS NULL)
              OR (new.kod_chyby IS NULL AND new.duvod IS 'FAULT_CLIENT')))
     OR (new.stav = 'DOCASNA_CHYBA'
         AND ((coalesce(new.kod_chyby BETWEEN -999 AND -1 OR new.kod_chyby = 8, 0) AND new.duvod IS NULL)
              OR (new.kod_chyby IS NULL AND new.duvod IS 'FAULT_SERVER')))
     OR (new.stav = 'NEDORUCENO'
         AND coalesce(new.duvod IN ('TIMEOUT', 'SIT', 'HTTP', 'REDIRECT', 'NENI_XML', 'TELO_PRILIS_VELKE'), 0))
     OR (new.stav = 'LOKALNI_CHYBA'
         AND coalesce(new.duvod IN ('KLIC_DOCASNE_NEDOSTUPNY', 'KLIC_CHYBI', 'PODPIS', 'VELIKOST', 'SESTAVENI',
                                    'ZASTARALA', 'PRED_ODESLANIM'), 0))
     OR (new.stav = 'NEPLATNA_ODPOVED'
         AND coalesce(new.duvod IN ('POK_NEPLATNY', 'DAT_PRIJ_NEPLATNY', 'STRUKTURA', 'UUID_NESOUHLASI',
                                    'TEST_PRIZNAK', 'OVERENI_V_OSTREM', 'PODPIS_NEOVEREN'), 0)),
     0);
END

-- trigger:pokus_vysledek_u:pokus_odeslani
CREATE TRIGGER pokus_vysledek_u BEFORE UPDATE ON pokus_odeslani
BEGIN
  SELECT RAISE(ABORT, 'duvod pokusu mimo vycet')
   WHERE new.duvod IS NOT NULL AND new.duvod NOT IN (
     'KLIC_DOCASNE_NEDOSTUPNY', 'KLIC_CHYBI', 'PODPIS', 'VELIKOST', 'SESTAVENI', 'ZASTARALA', 'PRED_ODESLANIM',
     'POK_NEPLATNY', 'UUID_NESOUHLASI', 'TEST_PRIZNAK', 'OVERENI_V_OSTREM', 'DAT_PRIJ_NEPLATNY', 'STRUKTURA',
     'PODPIS_NEOVEREN', 'FAULT_SERVER', 'FAULT_CLIENT', 'TIMEOUT', 'SIT', 'HTTP', 'REDIRECT', 'NENI_XML',
     'TELO_PRILIS_VELKE');
  SELECT RAISE(ABORT, 'vysledek pokusu je nekonzistentni')
   WHERE NOT coalesce(
     (new.stav IN ('PROBIHA', 'PRERUSENO', 'PRIJATO') AND new.duvod IS NULL)
     OR (new.stav = 'ODMITNUTO'
         AND ((coalesce(new.kod_chyby > 0 AND new.kod_chyby != 8, 0) AND new.duvod IS NULL)
              OR (new.kod_chyby IS NULL AND new.duvod IS 'FAULT_CLIENT')))
     OR (new.stav = 'DOCASNA_CHYBA'
         AND ((coalesce(new.kod_chyby BETWEEN -999 AND -1 OR new.kod_chyby = 8, 0) AND new.duvod IS NULL)
              OR (new.kod_chyby IS NULL AND new.duvod IS 'FAULT_SERVER')))
     OR (new.stav = 'NEDORUCENO'
         AND coalesce(new.duvod IN ('TIMEOUT', 'SIT', 'HTTP', 'REDIRECT', 'NENI_XML', 'TELO_PRILIS_VELKE'), 0))
     OR (new.stav = 'LOKALNI_CHYBA'
         AND coalesce(new.duvod IN ('KLIC_DOCASNE_NEDOSTUPNY', 'KLIC_CHYBI', 'PODPIS', 'VELIKOST', 'SESTAVENI',
                                    'ZASTARALA', 'PRED_ODESLANIM'), 0))
     OR (new.stav = 'NEPLATNA_ODPOVED'
         AND coalesce(new.duvod IN ('POK_NEPLATNY', 'DAT_PRIJ_NEPLATNY', 'STRUKTURA', 'UUID_NESOUHLASI',
                                    'TEST_PRIZNAK', 'OVERENI_V_OSTREM', 'PODPIS_NEOVEREN'), 0)),
     0);
END

-- trigger:pokus_vznik:pokus_odeslani
CREATE TRIGGER pokus_vznik BEFORE INSERT ON pokus_odeslani
BEGIN
  SELECT RAISE(ABORT, 'pokus vznika jen jako PROBIHA k cekajici trzbe')
   WHERE new.stav IS NOT 'PROBIHA' OR (SELECT stav_eet FROM trzba WHERE id = new.trzba_id) IS NOT 'CEKA';
  SELECT RAISE(ABORT, 'prvni_zaslani neodpovida historii pokusu')
   WHERE new.prvni_zaslani IS NOT (NOT EXISTS (SELECT 1 FROM pokus_odeslani p
                                               WHERE p.trzba_id = new.trzba_id AND p.stav != 'LOKALNI_CHYBA'));
  SELECT RAISE(ABORT, 'pokus jen s aktivnim certifikatem platnym po odeslani')
   WHERE NOT EXISTS (SELECT 1 FROM certifikat c WHERE c.id = new.certifikat_id AND c.aktivni = 1
                     AND c.platny_od <= new.dat_odesl AND c.platny_do > new.dat_odesl + 600);
END

-- trigger:polozka_id_nemenne:polozka
CREATE TRIGGER polozka_id_nemenne BEFORE UPDATE ON polozka WHEN new.id IS NOT old.id
BEGIN SELECT RAISE(ABORT, 'id polozky je nemenne'); END

-- trigger:polozka_nemazat:polozka
CREATE TRIGGER polozka_nemazat BEFORE DELETE ON polozka
WHEN EXISTS (SELECT 1 FROM trzba WHERE id = old.trzba_id)
BEGIN SELECT RAISE(ABORT, 'polozku nelze smazat'); END

-- trigger:polozka_nemenna:polozka
CREATE TRIGGER polozka_nemenna BEFORE UPDATE ON polozka
BEGIN SELECT RAISE(ABORT, 'polozky jsou nemenne'); END

-- trigger:predvolba_id_nemenne:predvolba
CREATE TRIGGER predvolba_id_nemenne BEFORE UPDATE ON predvolba WHEN new.id IS NOT old.id
BEGIN SELECT RAISE(ABORT, 'id predvolby je nemenne'); END

-- trigger:predvolba_nemazat:predvolba
CREATE TRIGGER predvolba_nemazat BEFORE DELETE ON predvolba
BEGIN SELECT RAISE(ABORT, 'predvolbu nelze smazat'); END

-- trigger:qr_po_restartu:udalost
CREATE TRIGGER qr_po_restartu BEFORE INSERT ON udalost
WHEN new.typ = 'QR_PO_RESTARTU' AND NOT coalesce(
  length(CAST(new.detail AS BLOB)) = length(new.detail) AND (
  (length(new.detail) = 26
   AND new.detail GLOB 'zaplaceno;porad=[0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9]'
   AND EXISTS (SELECT 1 FROM cislo_dokladu c WHERE c.porad_cis = substr(new.detail, 17)
               AND c.ucel = 'QR' AND c.stav = 'REZERVOVANO'))
  OR (
    ((length(new.detail) = 35
      AND new.detail GLOB
        'porad=[0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9];puvodni=[0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9]'
      AND EXISTS (SELECT 1 FROM cislo_dokladu c WHERE c.porad_cis = substr(new.detail, 7, 10)
                  AND c.ucel = 'QR' AND c.stav = 'POUZITO')
      AND EXISTS (SELECT 1 FROM trzba t WHERE t.porad_cis = substr(new.detail, 7, 10))
      AND substr(new.detail, 7, 10) IS (SELECT c.porad_cis FROM cislo_dokladu c
                                        WHERE c.rowid = (SELECT max(rowid) FROM cislo_dokladu))
      AND NOT EXISTS (SELECT 1 FROM udalost u WHERE u.typ = 'QR_PO_RESTARTU'
                      AND substr(u.detail, 1, 17) = substr(new.detail, 1, 17)))
     OR (length(new.detail) = 28
         AND new.detail GLOB 'odmitnuto;puvodni=[0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9]'))
    AND EXISTS (SELECT 1 FROM cislo_dokladu c
                JOIN udalost pr ON pr.typ = 'CISLO_PROPADLO'
                 AND pr.detail = 'porad=' || c.porad_cis || ';duvod=NEDOKONCENO;restart=1'
                JOIN udalost v ON v.id = pr.id + 1 AND v.typ = 'RESTART_RADY' AND substr(v.detail, 1, 8) = 'situace='
                WHERE c.porad_cis = substr(new.detail, -10) AND c.ucel = 'QR' AND c.stav = 'PROPADLO'
                  AND c.duvod_propadnuti = 'NEDOKONCENO'
                  AND EXISTS (SELECT 1 FROM udalost z WHERE z.typ = 'QR_PO_RESTARTU'
                              AND z.detail = 'zaplaceno;porad=' || c.porad_cis AND z.id < pr.id))
    AND NOT EXISTS (SELECT 1 FROM udalost u WHERE u.typ = 'QR_PO_RESTARTU'
                    AND (u.detail = 'odmitnuto;puvodni=' || substr(new.detail, -10)
                         OR (substr(u.detail, 1, 6) = 'porad=' AND substr(u.detail, -10) = substr(new.detail, -10)))))),
  0)
BEGIN SELECT RAISE(ABORT, 'qr po restartu: neplatny zaznam'); END

-- trigger:rada_identita_nemenna:ciselna_rada
CREATE TRIGGER rada_identita_nemenna BEFORE UPDATE OF rok, zarizeni ON ciselna_rada
BEGIN SELECT RAISE(ABORT, 'identita rady je nemenna'); END

-- trigger:rada_jen_plny:ciselna_rada
CREATE TRIGGER rada_jen_plny BEFORE INSERT ON ciselna_rada
WHEN (SELECT rezim FROM db_info WHERE id = 1) IS NOT 'PLNY'
BEGIN SELECT RAISE(ABORT, 'rada jen v rezimu PLNY'); END

-- trigger:rada_neklesa:ciselna_rada
CREATE TRIGGER rada_neklesa BEFORE UPDATE OF posledni ON ciselna_rada
WHEN (new.posledni >= old.posledni) IS NOT 1
BEGIN SELECT RAISE(ABORT, 'ciselna rada nesmi klesnout'); END

-- trigger:rada_nemazat:ciselna_rada
CREATE TRIGGER rada_nemazat BEFORE DELETE ON ciselna_rada
WHEN NOT coalesce(
  EXISTS (SELECT 1 FROM udalost u WHERE u.id = (SELECT max(id) FROM udalost) AND u.typ = 'ROCNI_MAZANI'
          AND substr(u.detail, 1, 16) = 'hotovo;rok=' || old.rok || ';')
  AND EXISTS (SELECT 1 FROM export_dat e WHERE e.rok = old.rok AND e.overeno IS NOT NULL), 0)
BEGIN SELECT RAISE(ABORT, 'radu nelze smazat'); END

-- trigger:rada_od_nuly:ciselna_rada
CREATE TRIGGER rada_od_nuly BEFORE INSERT ON ciselna_rada
WHEN new.posledni IS NOT 0
BEGIN SELECT RAISE(ABORT, 'rada vznika s posledni 0'); END

-- trigger:rada_po_jedne:ciselna_rada
CREATE TRIGGER rada_po_jedne BEFORE UPDATE OF posledni ON ciselna_rada
WHEN new.posledni IS NOT old.posledni + 1
  OR (old.posledni > 0 AND NOT EXISTS (SELECT 1 FROM cislo_dokladu c
                                      WHERE c.rok = old.rok AND c.zarizeni = old.zarizeni AND c.poradi = old.posledni))
BEGIN SELECT RAISE(ABORT, 'rada roste po jedne'); END

-- trigger:rada_smazany_rok:ciselna_rada
CREATE TRIGGER rada_smazany_rok BEFORE INSERT ON ciselna_rada
WHEN EXISTS (SELECT 1 FROM udalost WHERE typ = 'ROCNI_MAZANI' AND substr(detail, 1, 11) = 'hotovo;rok='
             AND CAST(substr(detail, 12, 4) AS INTEGER) >= new.rok)
BEGIN SELECT RAISE(ABORT, 'rok byl smazan'); END

-- trigger:rada_z_prostredi:ciselna_rada
CREATE TRIGGER rada_z_prostredi BEFORE INSERT ON ciselna_rada
WHEN NOT EXISTS (SELECT 1 FROM db_info WHERE id = 1 AND (prostredi = 'PLAYGROUND') = (new.zarizeni = 0))
BEGIN SELECT RAISE(ABORT, 'rada neodpovida prostredi'); END

-- trigger:rezervace_polozka_kontrola:rezervace_polozka
CREATE TRIGGER rezervace_polozka_kontrola BEFORE INSERT ON rezervace_polozka
WHEN coalesce(length(new.nazev) BETWEEN 1 AND 100 AND instr(CAST(new.nazev AS BLOB), zeroblob(1)) = 0
              AND new.mnozstvi_tisicin != 0, 0) = 0
BEGIN SELECT RAISE(ABORT, 'polozka rezervace je neplatna'); END

-- trigger:rezervace_polozka_nemazat:rezervace_polozka
CREATE TRIGGER rezervace_polozka_nemazat BEFORE DELETE ON rezervace_polozka
WHEN (SELECT stav FROM cislo_dokladu WHERE porad_cis = old.porad_cis) IS 'REZERVOVANO'
BEGIN SELECT RAISE(ABORT, 'polozky aktivni rezervace nelze smazat'); END

-- trigger:rezervace_polozka_nemenna:rezervace_polozka
CREATE TRIGGER rezervace_polozka_nemenna BEFORE UPDATE ON rezervace_polozka
BEGIN SELECT RAISE(ABORT, 'polozky rezervace jsou nemenne'); END

-- trigger:rezervace_polozka_vznik:rezervace_polozka
CREATE TRIGGER rezervace_polozka_vznik BEFORE INSERT ON rezervace_polozka
WHEN (SELECT stav FROM cislo_dokladu WHERE porad_cis = new.porad_cis) IS NOT 'REZERVOVANO'
BEGIN SELECT RAISE(ABORT, 'polozky jen k rezervovanemu cislu'); END

-- trigger:rezervace_qr_nemazat:rezervace_qr
CREATE TRIGGER rezervace_qr_nemazat BEFORE DELETE ON rezervace_qr
WHEN NOT coalesce(EXISTS (
  SELECT 1 FROM cislo_dokladu c JOIN udalost u ON u.id = (SELECT max(id) FROM udalost)
  WHERE c.porad_cis = old.porad_cis AND c.stav IS NOT 'REZERVOVANO' AND u.typ = 'ROCNI_MAZANI'
    AND substr(u.detail, 1, 19) = 'rok=' || c.rok || ';trzba_max='), 0)
BEGIN SELECT RAISE(ABORT, 'rezervaci nelze smazat'); END

-- trigger:rezervace_qr_nemenna:rezervace_qr
CREATE TRIGGER rezervace_qr_nemenna BEFORE UPDATE ON rezervace_qr
BEGIN SELECT RAISE(ABORT, 'rezervace je nemenna'); END

-- trigger:rezervace_qr_vznik:rezervace_qr
CREATE TRIGGER rezervace_qr_vznik BEFORE INSERT ON rezervace_qr
WHEN NOT EXISTS (SELECT 1 FROM cislo_dokladu WHERE porad_cis = new.porad_cis AND stav = 'REZERVOVANO' AND ucel = 'QR')
BEGIN SELECT RAISE(ABORT, 'rezervace jen k rezervovanemu cislu QR'); END

-- trigger:trzba_data_nemenna:trzba
CREATE TRIGGER trzba_data_nemenna
BEFORE UPDATE OF prostredi, typ, porad_cis, eic_popl, id_jednotky, id_pokl, dat_trzby, celk_trzba,
                 data_xml, vytvoreno ON trzba
BEGIN SELECT RAISE(ABORT, 'data trzby jsou nemenna'); END

-- trigger:trzba_id_nemenne:trzba
CREATE TRIGGER trzba_id_nemenne BEFORE UPDATE ON trzba WHEN new.id IS NOT old.id
BEGIN SELECT RAISE(ABORT, 'id trzby je nemenne'); END

-- trigger:trzba_nemazat:trzba
CREATE TRIGGER trzba_nemazat BEFORE DELETE ON trzba
WHEN NOT coalesce(old.stav_eet = 'POTVRZENA' AND EXISTS (
  SELECT 1 FROM cislo_dokladu c JOIN udalost u ON u.id = (SELECT max(id) FROM udalost)
  WHERE c.porad_cis = old.porad_cis AND u.typ = 'ROCNI_MAZANI'
    AND substr(u.detail, 1, 19) = 'rok=' || c.rok || ';trzba_max=' AND old.id <= CAST(substr(u.detail, 20) AS INTEGER)
    AND EXISTS (SELECT 1 FROM export_dat e WHERE e.rok = c.rok AND e.overeno IS NOT NULL)), 0)
BEGIN SELECT RAISE(ABORT, 'trzbu nelze smazat'); END

-- trigger:trzba_odmitnuti:trzba
CREATE TRIGGER trzba_odmitnuti BEFORE UPDATE OF stav_eet ON trzba
WHEN new.stav_eet IS 'ODMITNUTA' AND (old.stav_eet IS NOT 'CEKA' OR NOT EXISTS (
  SELECT 1 FROM pokus_odeslani p
  WHERE p.id = (SELECT max(id) FROM pokus_odeslani WHERE trzba_id = new.id AND stav != 'PROBIHA')
    AND p.stav = 'ODMITNUTO' AND p.kod_chyby IS NOT 4))
BEGIN SELECT RAISE(ABORT, 'odmitnuti bez odmitnuteho pokusu'); END

-- trigger:trzba_platba_oprava:trzba
CREATE TRIGGER trzba_platba_oprava BEFORE UPDATE OF castka_hotove, castka_qr ON trzba
BEGIN SELECT RAISE(ABORT, 'zpusob platby nelze zmenit'); END

-- trigger:trzba_potvrzena_konecna:trzba
CREATE TRIGGER trzba_potvrzena_konecna BEFORE UPDATE OF stav_eet, pok, dat_prij ON trzba
WHEN old.stav_eet IS 'POTVRZENA'
BEGIN SELECT RAISE(ABORT, 'potvrzena trzba je konecna'); END

-- trigger:trzba_potvrzeni:trzba
CREATE TRIGGER trzba_potvrzeni BEFORE UPDATE OF stav_eet, pok, dat_prij ON trzba
WHEN new.stav_eet IS 'POTVRZENA' AND (old.stav_eet IS NOT 'CEKA' OR NOT EXISTS (
  SELECT 1 FROM pokus_odeslani p, db_info i WHERE i.id = 1 AND p.trzba_id = new.id AND p.stav = 'PRIJATO'
     AND p.pok = new.pok AND p.dat_prij IS new.dat_prij
     AND ((i.prostredi = 'PLAYGROUND' AND p.test IS 1 AND lower(substr(p.pok, -3)) = '-ff')
       OR (i.prostredi = 'PRODUKCE' AND p.test IS 0 AND lower(substr(p.pok, -3)) != '-ff'))))
BEGIN SELECT RAISE(ABORT, 'potvrzeni bez prijateho pokusu'); END

-- trigger:trzba_potvrzeni_podpis:trzba
CREATE TRIGGER trzba_potvrzeni_podpis BEFORE UPDATE OF stav_eet, pok, dat_prij ON trzba
WHEN new.stav_eet IS 'POTVRZENA'
 AND NOT EXISTS (SELECT 1 FROM db_info WHERE id = 1 AND prostredi = 'PLAYGROUND')
 AND NOT EXISTS (SELECT 1 FROM pokus_odeslani p WHERE p.trzba_id = new.id AND p.stav = 'PRIJATO'
                 AND p.pok = new.pok AND p.dat_prij IS new.dat_prij AND p.podpis_overen IS 1)
BEGIN SELECT RAISE(ABORT, 'potvrzeni bez overeneho podpisu'); END

-- trigger:trzba_shoda_cisla:trzba
CREATE TRIGGER trzba_shoda_cisla BEFORE INSERT ON trzba
WHEN NOT EXISTS (SELECT 1 FROM trzba WHERE porad_cis = new.porad_cis)
 AND NOT EXISTS (SELECT 1 FROM cislo_dokladu c LEFT JOIN rezervace_qr r ON r.porad_cis = c.porad_cis
                 WHERE c.porad_cis = new.porad_cis
                   AND ((c.ucel IN ('HOTOVE', 'STORNO') AND c.pridelen = new.dat_trzby)
                     OR (c.ucel = 'QR' AND c.uzavren = new.dat_trzby AND r.celkem = new.celk_trzba
                         AND r.castka_qr = new.castka_qr)))
BEGIN SELECT RAISE(ABORT, 'trzba neodpovida cislu dokladu'); END

-- trigger:trzba_storno:trzba
CREATE TRIGGER trzba_storno BEFORE INSERT ON trzba WHEN new.typ IS 'STORNO'
BEGIN
  SELECT RAISE(ABORT, 'storno ma bud vazbu na prodej, nebo duvod bez vazby')
   WHERE (new.puvodni_trzba_id IS NULL) = (new.duvod_bez_vazby IS NULL);
  SELECT RAISE(ABORT, 'duvod storna bez vazby mimo vycet')
   WHERE new.duvod_bez_vazby IS NOT NULL AND new.duvod_bez_vazby NOT IN ('JINE_ZARIZENI', 'PRODEJ_NEDOSTUPNY');
  SELECT RAISE(ABORT, 'puvodni porad_cis neni 10 cislic')
   WHERE new.puvodni_porad_cis IS NOT NULL AND new.duvod_bez_vazby IS NOT 'JINE_ZARIZENI'
     AND (length(new.puvodni_porad_cis) != 10 OR new.puvodni_porad_cis GLOB '*[^0-9]*'
          OR length(CAST(new.puvodni_porad_cis AS BLOB)) != 10);
  SELECT RAISE(ABORT, 'puvodni porad_cis neni porad_cis podle XSD')
   WHERE new.puvodni_porad_cis IS NOT NULL AND new.duvod_bez_vazby IS 'JINE_ZARIZENI'
     AND (length(new.puvodni_porad_cis) < 1 OR length(new.puvodni_porad_cis) > 25
          OR new.puvodni_porad_cis GLOB '*[^0-9a-zA-Z.,:;/#_ -]*'
          OR length(CAST(new.puvodni_porad_cis AS BLOB)) != length(new.puvodni_porad_cis));
  SELECT RAISE(ABORT, 'storno musi odkazovat na prodej')
   WHERE new.puvodni_trzba_id IS NOT NULL AND (SELECT typ FROM trzba WHERE id = new.puvodni_trzba_id) IS NOT 'PRODEJ';
  SELECT RAISE(ABORT, 'puvodni porad_cis neodpovida prodeji')
   WHERE new.puvodni_trzba_id IS NOT NULL
     AND new.puvodni_porad_cis IS NOT (SELECT porad_cis FROM trzba WHERE id = new.puvodni_trzba_id);
  SELECT RAISE(ABORT, 'storno prevysuje puvodni trzbu')
   WHERE new.puvodni_trzba_id IS NOT NULL
     AND coalesce((SELECT celk_trzba FROM trzba WHERE id = new.puvodni_trzba_id)
       + (SELECT coalesce(sum(celk_trzba), 0) FROM trzba WHERE puvodni_trzba_id = new.puvodni_trzba_id)
       + (SELECT coalesce(sum(celk_trzba), 0) FROM trzba WHERE puvodni_trzba_id IS NULL AND typ = 'STORNO'
            AND puvodni_porad_cis = (SELECT porad_cis FROM trzba WHERE id = new.puvodni_trzba_id))
       + new.celk_trzba < 0, 1);
  SELECT RAISE(ABORT, 'storno bez vazby k prodeji v databazi')
   WHERE new.duvod_bez_vazby IS NOT NULL
     AND (new.puvodni_porad_cis = new.porad_cis
          OR EXISTS (SELECT 1 FROM trzba WHERE porad_cis = new.puvodni_porad_cis)
          OR EXISTS (SELECT 1 FROM cislo_dokladu WHERE porad_cis = new.puvodni_porad_cis));
END

-- trigger:trzba_vazba_nemenna:trzba
CREATE TRIGGER trzba_vazba_nemenna
BEFORE UPDATE OF puvodni_trzba_id, duvod_bez_vazby, puvodni_porad_cis ON trzba
WHEN NOT coalesce(
  old.typ = 'STORNO' AND old.puvodni_trzba_id IS NOT NULL AND new.puvodni_trzba_id IS NULL
  AND old.duvod_bez_vazby IS NULL AND new.duvod_bez_vazby IS 'PRODEJ_NEDOSTUPNY'
  AND old.puvodni_porad_cis IS NOT NULL AND new.puvodni_porad_cis IS old.puvodni_porad_cis
  AND EXISTS (SELECT 1 FROM trzba p
              JOIN cislo_dokladu cp ON cp.porad_cis = p.porad_cis
              JOIN cislo_dokladu cs ON cs.porad_cis = old.porad_cis
              JOIN (SELECT u.typ AS typ, u.detail AS d, instr(u.detail, ';trzba_max=') AS k FROM udalost u
                    WHERE u.id = (SELECT max(id) FROM udalost)) a
              WHERE p.id = old.puvodni_trzba_id AND p.porad_cis = old.puvodni_porad_cis AND cs.rok > cp.rok
                AND a.typ = 'ROCNI_MAZANI' AND length(CAST(a.d AS BLOB)) = length(a.d)
                AND a.k > 0 AND substr(a.d, 1, a.k - 1) = 'rok=' || cp.rok
                AND length(a.d) - a.k - 10 BETWEEN 1 AND 18 AND substr(a.d, a.k + 11) NOT GLOB '*[^0-9]*'
                AND old.id <= CAST(substr(a.d, a.k + 11) AS INTEGER)),
  0)
BEGIN SELECT RAISE(ABORT, 'data trzby jsou nemenna'); END

-- trigger:trzba_vznik:trzba
CREATE TRIGGER trzba_vznik BEFORE INSERT ON trzba
BEGIN
  SELECT RAISE(ABORT, 'trzba vznika jen jako CEKA') WHERE new.stav_eet IS NOT 'CEKA';
  SELECT RAISE(ABORT, 'prostredi trzby neodpovida databazi')
   WHERE new.prostredi IS NOT (SELECT prostredi FROM db_info WHERE id = 1);
  SELECT RAISE(ABORT, 'databaze jen pro overeni')
   WHERE (SELECT rezim FROM db_info WHERE id = 1) IS NOT 'PLNY';
  SELECT RAISE(ABORT, 'cislo dokladu neni pouzito nebo neodpovida typu')
   WHERE NOT EXISTS (SELECT 1 FROM cislo_dokladu c WHERE c.porad_cis = new.porad_cis AND c.stav = 'POUZITO'
                     AND ((new.typ = 'PRODEJ' AND c.ucel IN ('HOTOVE', 'QR')) OR (new.typ = 'STORNO' AND c.ucel = 'STORNO')));
END

-- trigger:trzba_znovu_audit:trzba
CREATE TRIGGER trzba_znovu_audit BEFORE UPDATE OF stav_eet ON trzba
WHEN old.stav_eet IS 'ODMITNUTA' AND new.stav_eet IS NOT 'ODMITNUTA' AND NOT EXISTS (
  SELECT 1 FROM (SELECT u.detail AS d, instr(u.detail, ';pokus=') AS k FROM udalost u
                 WHERE u.id = (SELECT max(id) FROM udalost) AND u.typ = 'ZASAH_ODMITNUTA') x
  WHERE length(CAST(x.d AS BLOB)) = length(x.d) AND x.k > 0
    AND length(x.d) - x.k - 6 BETWEEN 1 AND 18 AND substr(x.d, x.k + 7) NOT GLOB '*[^0-9]*'
    AND (SELECT max(id) FROM pokus_odeslani WHERE trzba_id = new.id AND stav != 'PROBIHA')
        <= CAST(substr(x.d, x.k + 7) AS INTEGER)
    AND (substr(x.d, 1, x.k - 1) = 'trzba=' || new.id
         OR (substr(x.d, 1, 7) = 'vse;do=' AND x.k - 8 BETWEEN 1 AND 18 AND substr(x.d, 8, x.k - 8) NOT GLOB '*[^0-9]*'
             AND new.id <= CAST(substr(x.d, 8, x.k - 8) AS INTEGER))))
BEGIN SELECT RAISE(ABORT, 'znovuzarazeni bez auditu'); END

-- trigger:udalost_append_only_d:udalost
CREATE TRIGGER udalost_append_only_d BEFORE DELETE ON udalost
BEGIN SELECT RAISE(ABORT, 'udalost je jen pro pripis'); END

-- trigger:udalost_append_only_u:udalost
CREATE TRIGGER udalost_append_only_u BEFORE UPDATE ON udalost
BEGIN SELECT RAISE(ABORT, 'udalost je jen pro pripis'); END

-- trigger:udalost_certifikat_detail:udalost
CREATE TRIGGER udalost_certifikat_detail BEFORE INSERT ON udalost
WHEN new.typ IN ('CERTIFIKAT_IMPORT', 'CERTIFIKAT_AKTIVACE') AND NOT coalesce((
  SELECT z.d GLOB 'id=*' AND length(CAST(z.d AS BLOB)) = length(z.d) AND length(z.d) <= 200 AND z.i > 4
     AND EXISTS (SELECT 1 FROM certifikat WHERE CAST(id AS TEXT) = z.idp)
     AND ((z.t = 'CERTIFIKAT_IMPORT' AND substr(z.r, 1, 7) = ';otisk=' AND length(z.ot) = 16
           AND z.ot NOT GLOB '*[^0-9a-f]*'
           AND ((substr(z.r2, 1, 7) = ';zdroj=' AND z.b > 8
                 AND substr(z.r2, 8, z.b - 8) IN ('ROOT', 'SUBCA', 'AKI', 'ZNAK_TESTU')
                 AND (substr(z.r2, z.b + 11) = '-'
                      OR (length(substr(z.r2, z.b + 11)) BETWEEN 1 AND 120
                          AND replace(replace(replace(replace(replace(',' || substr(z.r2, z.b + 11) || ',',
                                ',OID_NEZNAME,', ','), ',EIC_JINY_NEZ_POKLADNA,', ','), ',EIC_FRONTA_JINY,', ','),
                                ',VYDAVATEL_PG_NEZNAMY,', ','), ',BRZY_KONCI,', ',') = ','
                          AND length(substr(z.r2, z.b + 11)) + 1
                              = (instr(',' || substr(z.r2, z.b + 11) || ',', ',OID_NEZNAME,') > 0) * 12
                              + (instr(',' || substr(z.r2, z.b + 11) || ',', ',EIC_JINY_NEZ_POKLADNA,') > 0) * 22
                              + (instr(',' || substr(z.r2, z.b + 11) || ',', ',EIC_FRONTA_JINY,') > 0) * 16
                              + (instr(',' || substr(z.r2, z.b + 11) || ',', ',VYDAVATEL_PG_NEZNAMY,') > 0) * 21
                              + (instr(',' || substr(z.r2, z.b + 11) || ',', ',BRZY_KONCI,') > 0) * 11)))
             OR (substr(z.r2, 1, 18) = ';opakovany=1;klic=' AND z.c > 19
                 AND substr(z.r2, 19, z.c - 19) IN ('OBNOVEN', 'EXISTOVAL')
                 AND substr(z.r2, z.c + 7) NOT GLOB '*[^0-9]*' AND length(substr(z.r2, z.c + 7)) BETWEEN 1 AND 18
                 AND substr(z.r2, z.c + 7) = CAST(CAST(substr(z.r2, z.c + 7) AS INTEGER) AS TEXT))))
       OR (z.t = 'CERTIFIKAT_AKTIVACE' AND substr(z.r, 1, 11) = ';predchozi=' AND z.e > 12 AND z.f > z.e
           AND (substr(z.r, 12, z.e - 12) = '-'
                OR (substr(z.r, 12, z.e - 12) != z.idp
                    AND EXISTS (SELECT 1 FROM certifikat WHERE CAST(id AS TEXT) = substr(z.r, 12, z.e - 12))))
           AND substr(z.r, z.e + 7, z.f - z.e - 7) IN ('NOVY', 'ZNOVU')
           AND substr(z.r, z.f + 7) NOT GLOB '*[^0-9]*' AND length(substr(z.r, z.f + 7)) BETWEEN 1 AND 18
           AND substr(z.r, z.f + 7) = CAST(CAST(substr(z.r, z.f + 7) AS INTEGER) AS TEXT)))
  FROM (SELECT y.d, y.t, y.i, y.idp, y.r, y.r2, substr(y.r, 8, 16) AS ot, instr(y.r2, ';potvrzeno=') AS b,
               instr(y.r2, ';pokus=') AS c, instr(y.r, ';zmena=') AS e, instr(y.r, ';pokus=') AS f
        FROM (SELECT x.d, x.t, x.i, substr(x.d, 4, x.i - 4) AS idp, substr(x.d, x.i) AS r,
                     substr(x.d, x.i + 23) AS r2
              FROM (SELECT new.detail AS d, new.typ AS t, instr(new.detail, ';') AS i) x) y) z), 0)
BEGIN SELECT RAISE(ABORT, 'audit certifikatu: neplatny detail'); END

-- trigger:udalost_certifikat_rez:udalost
CREATE TRIGGER udalost_certifikat_rez BEFORE INSERT ON udalost
WHEN (new.typ IS 'CERTIFIKAT_AKTIVACE' OR (new.typ IS 'CERTIFIKAT_IMPORT' AND instr(new.detail, ';opakovany=1;') > 0))
 AND NOT coalesce(instr(new.detail, ';pokus=') > 0
                  AND CAST(substr(new.detail, instr(new.detail, ';pokus=') + 7) AS INTEGER)
                      <= (SELECT coalesce(max(id), 0) FROM pokus_odeslani), 0)
BEGIN SELECT RAISE(ABORT, 'audit certifikatu: rez nad poslednim pokusem'); END

-- trigger:udalost_overeni_spojeni:udalost
CREATE TRIGGER udalost_overeni_spojeni BEFORE INSERT ON udalost
WHEN new.typ IS 'OVERENI_SPOJENI' AND NOT coalesce((
  SELECT y.d GLOB 'vysledek=*' AND length(CAST(y.d AS BLOB)) = length(y.d) AND length(y.d) <= 120
     AND y.c > 10 AND (y.k = 0 OR (y.k > 10 AND y.k < y.c)) AND (y.u = 0 OR y.u > y.c)
     AND y.v IN ('OK', 'DOCASNA_CHYBA', 'NEDORUCENO', 'NEPLATNA_ODPOVED', 'ODMITNUTO', 'PRERUSENO', 'LOKALNI_CHYBA',
                 'PROSTREDI')
     AND (y.k > 0 OR y.v NOT IN ('OK', 'ODMITNUTO', 'DOCASNA_CHYBA'))
     AND (y.k = 0 OR (y.kd = CAST(CAST(y.kd AS INTEGER) AS TEXT) AND CAST(y.kd AS INTEGER) BETWEEN -999 AND 999))
     AND (y.v = 'OK') = coalesce(y.k > 0 AND y.kd = '0', 0)
     AND EXISTS (SELECT 1 FROM certifikat WHERE CAST(id AS TEXT) = y.ce)
     AND (y.u = 0 OR (length(y.uu) = 36 AND substr(y.uu, 9, 1) = '-' AND substr(y.uu, 14, 1) = '-'
                      AND substr(y.uu, 19, 1) = '-' AND substr(y.uu, 24, 1) = '-'
                      AND length(replace(y.uu, '-', '')) = 32 AND replace(y.uu, '-', '') NOT GLOB '*[^0-9a-f]*'))
  FROM (SELECT x.d, x.k, x.c, x.u, substr(x.d, 10, (CASE WHEN x.k > 0 THEN x.k ELSE x.c END) - 10) AS v,
               substr(x.d, x.k + 5, x.c - x.k - 5) AS kd,
               substr(x.d || ';uuid=', x.c + 6, instr(substr(x.d || ';uuid=', x.c + 6), ';uuid=') - 1) AS ce,
               substr(x.d, x.u + 6) AS uu
        FROM (SELECT new.detail AS d, instr(new.detail, ';kod=') AS k, instr(new.detail, ';cert=') AS c,
                     instr(new.detail, ';uuid=') AS u) x) y), 0)
BEGIN SELECT RAISE(ABORT, 'overeni spojeni: neplatny detail'); END

-- trigger:udalost_rocni_mazani:udalost
CREATE TRIGGER udalost_rocni_mazani BEFORE INSERT ON udalost
WHEN new.typ IS 'ROCNI_MAZANI' AND NOT coalesce(length(CAST(new.detail AS BLOB)) = length(new.detail) AND (
  EXISTS (SELECT 1 FROM (SELECT CAST(substr(new.detail, 5, 4) AS INTEGER) AS y,
                                CAST(strftime('%Y', new.cas + 3600, 'unixepoch') AS INTEGER) AS ted) x
    WHERE new.detail = 'rok=' || x.y || ';trzba_max=' || (SELECT max(id) FROM trzba)
      AND (SELECT rezim FROM db_info WHERE id = 1) = 'PLNY'
      AND x.y < x.ted AND x.y = (SELECT min(rok) FROM ciselna_rada)
      AND (SELECT rok FROM cislo_dokladu WHERE rowid = (SELECT max(rowid) FROM cislo_dokladu)) > x.y
      AND (SELECT c.rok FROM trzba t JOIN cislo_dokladu c ON c.porad_cis = t.porad_cis
           WHERE t.id = (SELECT max(id) FROM trzba)) > x.y
      AND (SELECT c.rok FROM pokus_odeslani p JOIN trzba t ON t.id = p.trzba_id
             JOIN cislo_dokladu c ON c.porad_cis = t.porad_cis
           WHERE p.id = (SELECT max(id) FROM pokus_odeslani)) > x.y
      AND EXISTS (SELECT 1 FROM pokus_odeslani p JOIN trzba t ON t.id = p.trzba_id
                    JOIN cislo_dokladu c ON c.porad_cis = t.porad_cis
                  WHERE p.stav = 'PRIJATO' AND c.rok > x.y
                    AND p.dat_prij >= CAST(strftime('%s', (x.y + 1) || '-01-01') AS INTEGER) - 3600
                    AND (p.podpis_overen IS 1 OR (SELECT prostredi FROM db_info WHERE id = 1) = 'PLAYGROUND'))
      AND NOT EXISTS (SELECT 1 FROM cislo_dokladu WHERE stav = 'REZERVOVANO')
      AND NOT EXISTS (SELECT 1 FROM cislo_dokladu c JOIN trzba t ON t.porad_cis = c.porad_cis
                      WHERE c.rok = x.y AND (t.stav_eet IS NOT 'POTVRZENA'
                        OR t.dat_trzby >= CAST(strftime('%s', x.ted || '-01-01') AS INTEGER) - 3600))
      AND NOT EXISTS (SELECT 1 FROM cislo_dokladu c
            JOIN udalost pr ON pr.typ = 'CISLO_PROPADLO' AND pr.detail = 'porad=' || c.porad_cis || ';duvod=NEDOKONCENO;restart=1'
            JOIN udalost v ON v.id = pr.id + 1 AND v.typ = 'RESTART_RADY' AND substr(v.detail, 1, 8) = 'situace='
            WHERE c.rok = x.y AND c.ucel = 'QR' AND c.stav = 'PROPADLO' AND c.duvod_propadnuti = 'NEDOKONCENO'
              AND EXISTS (SELECT 1 FROM udalost z WHERE z.typ = 'QR_PO_RESTARTU' AND z.detail = 'zaplaceno;porad=' || c.porad_cis)
              AND NOT EXISTS (SELECT 1 FROM udalost u WHERE u.typ = 'QR_PO_RESTARTU'
                              AND (u.detail = 'odmitnuto;puvodni=' || c.porad_cis
                                   OR (substr(u.detail, 1, 6) = 'porad=' AND substr(u.detail, -10) = c.porad_cis))))
      AND NOT EXISTS (SELECT 1 FROM cislo_dokladu c JOIN trzba s ON s.porad_cis = c.porad_cis
                        JOIN trzba p ON p.id = s.puvodni_trzba_id JOIN cislo_dokladu cp ON cp.porad_cis = p.porad_cis
                      WHERE c.rok = x.y AND cp.rok > x.y)
      AND EXISTS (SELECT 1 FROM export_dat e WHERE e.rok = x.y AND e.overeno IS NOT NULL
            AND e.pocet_cisel = (SELECT count(*) FROM cislo_dokladu WHERE rok = x.y)
            AND e.pocet_trzeb = (SELECT count(*) FROM cislo_dokladu c JOIN trzba t ON t.porad_cis = c.porad_cis
                                 WHERE c.rok = x.y AND t.id <= e.trzba_max)
            AND NOT EXISTS (SELECT 1 FROM udalost u WHERE u.id > e.udalost_max AND (u.typ = 'OBNOVA_ZALOHY'
                            OR (u.typ = 'ROCNI_MAZANI' AND substr(u.detail, 1, 6) = 'hotovo')))))
  OR EXISTS (SELECT 1 FROM (SELECT e.rok, e.pocet_cisel, e.trzba_max, e.udalost_max,
                 'hotovo;rok=' || e.rok || ';trzeb=' || e.pocet_trzeb || ';cisel=' || e.pocet_cisel || ';rady=' AS p
               FROM export_dat e WHERE e.overeno IS NOT NULL) e
             JOIN udalost o ON o.id = (SELECT max(id) FROM udalost)
    WHERE o.typ = 'ROCNI_MAZANI' AND substr(o.detail, 1, 19) = 'rok=' || e.rok || ';trzba_max='
      AND e.trzba_max <= CAST(substr(o.detail, 20) AS INTEGER)
      AND NOT EXISTS (SELECT 1 FROM udalost u WHERE u.id > e.udalost_max AND (u.typ = 'OBNOVA_ZALOHY'
                      OR (u.typ = 'ROCNI_MAZANI' AND substr(u.detail, 1, 6) = 'hotovo')))
      AND NOT EXISTS (SELECT 1 FROM cislo_dokladu WHERE rok = e.rok)
      AND e.pocet_cisel = (SELECT sum(posledni) FROM ciselna_rada WHERE rok = e.rok)
      AND substr(new.detail, 1, length(e.p)) = e.p
      AND NOT EXISTS (SELECT 1 FROM ciselna_rada r WHERE r.rok = e.rok
            AND instr(',' || substr(new.detail, length(e.p) + 1) || ',', ',' || r.zarizeni || ':' || r.posledni || ',') = 0)
      AND length(substr(new.detail, length(e.p) + 1)) + 1
          = (SELECT sum(length(r.zarizeni || ':' || r.posledni) + 1) FROM ciselna_rada r WHERE r.rok = e.rok))), 0)
BEGIN SELECT RAISE(ABORT, 'rocni mazani: neplatny audit'); END

-- trigger:udalost_typ_i:udalost
CREATE TRIGGER udalost_typ_i BEFORE INSERT ON udalost
WHEN new.typ IS NULL OR new.typ NOT IN (
    'ZMENA_POKLADNY', 'ZMENA_PRODEJCE', 'CERTIFIKAT_IMPORT', 'CERTIFIKAT_AKTIVACE',
    'OBNOVA_ZALOHY', 'KLON_INSTALACE', 'RESTART_RADY', 'ROZHODNUTI_ZARIZENI', 'TREZOR_NEDOSTUPNY',
    'TREZOR_ZNACKA_OBNOVENA', 'CISLO_PROPADLO', 'OPRAVA_PLATBY', 'PRERUSENY_POKUS', 'BLOKACE',
    'ZASAH_BLOKACE', 'ZASAH_ODMITNUTA', 'PRVNI_POKUS_BLOKOVAN', 'NEPLATNA_ODPOVED',
    'ZAPIS_POK_SELHAL', 'ODCHYLKA_CASU', 'NEVEROHODNY_CAS', 'MIGRACE',
    'POSKOZENI_NEPOTVRZENO', 'QR_PO_RESTARTU', 'OVERENI_SPOJENI', 'ROCNI_MAZANI', 'NESHODA_SCHEMATU')
BEGIN SELECT RAISE(ABORT, 'typ udalosti mimo vycet'); END

-- trigger:udalost_typ_u:udalost
CREATE TRIGGER udalost_typ_u BEFORE UPDATE ON udalost
WHEN new.typ IS NULL OR new.typ NOT IN (
    'ZMENA_POKLADNY', 'ZMENA_PRODEJCE', 'CERTIFIKAT_IMPORT', 'CERTIFIKAT_AKTIVACE',
    'OBNOVA_ZALOHY', 'KLON_INSTALACE', 'RESTART_RADY', 'ROZHODNUTI_ZARIZENI', 'TREZOR_NEDOSTUPNY',
    'TREZOR_ZNACKA_OBNOVENA', 'CISLO_PROPADLO', 'OPRAVA_PLATBY', 'PRERUSENY_POKUS', 'BLOKACE',
    'ZASAH_BLOKACE', 'ZASAH_ODMITNUTA', 'PRVNI_POKUS_BLOKOVAN', 'NEPLATNA_ODPOVED',
    'ZAPIS_POK_SELHAL', 'ODCHYLKA_CASU', 'NEVEROHODNY_CAS', 'MIGRACE',
    'POSKOZENI_NEPOTVRZENO', 'QR_PO_RESTARTU', 'OVERENI_SPOJENI', 'ROCNI_MAZANI', 'NESHODA_SCHEMATU')
BEGIN SELECT RAISE(ABORT, 'typ udalosti mimo vycet'); END

-- trigger:uzaverka_navaznost:uzaverka
CREATE TRIGGER uzaverka_navaznost BEFORE INSERT ON uzaverka
WHEN NOT coalesce(
  (SELECT rezim FROM db_info WHERE id = 1) IS 'PLNY'
  AND new.trzba_po = coalesce((SELECT trzba_do FROM uzaverka WHERE id = (SELECT max(id) FROM uzaverka)), 0)
  AND (new.trzba_do = new.trzba_po OR new.trzba_do <= (SELECT coalesce(max(id), 0) FROM trzba)),
  0)
BEGIN SELECT RAISE(ABORT, 'uzaverka nenavazuje'); END

-- trigger:uzaverka_nemazat:uzaverka
CREATE TRIGGER uzaverka_nemazat BEFORE DELETE ON uzaverka
BEGIN SELECT RAISE(ABORT, 'uzaverku nelze smazat'); END

-- trigger:uzaverka_nemenna:uzaverka
CREATE TRIGGER uzaverka_nemenna BEFORE UPDATE ON uzaverka
BEGIN SELECT RAISE(ABORT, 'uzaverka je nemenna'); END

-- trigger:varovani_nemazat:varovani
CREATE TRIGGER varovani_nemazat BEFORE DELETE ON varovani
WHEN EXISTS (SELECT 1 FROM pokus_odeslani WHERE id = old.pokus_id)
BEGIN SELECT RAISE(ABORT, 'varovani nelze smazat'); END

-- trigger:varovani_nemenne:varovani
CREATE TRIGGER varovani_nemenne BEFORE UPDATE ON varovani
BEGIN SELECT RAISE(ABORT, 'varovani je nemenne'); END

-- trigger:vydana_uctenka_nemazat:vydana_uctenka
CREATE TRIGGER vydana_uctenka_nemazat BEFORE DELETE ON vydana_uctenka
WHEN EXISTS (SELECT 1 FROM trzba WHERE id = old.trzba_id)
BEGIN SELECT RAISE(ABORT, 'vydanou uctenku nelze smazat'); END

-- trigger:vydana_uctenka_nemenna:vydana_uctenka
CREATE TRIGGER vydana_uctenka_nemenna BEFORE UPDATE ON vydana_uctenka
BEGIN SELECT RAISE(ABORT, 'vydana uctenka je nemenna'); END

-- trigger:vydana_uctenka_popis_povinny:vydana_uctenka
CREATE TRIGGER vydana_uctenka_popis_povinny BEFORE INSERT ON vydana_uctenka
WHEN new.poradi IS 1 AND new.popis_sortimentu IS NULL
 AND NOT EXISTS (SELECT 1 FROM polozka WHERE trzba_id = new.trzba_id)
BEGIN SELECT RAISE(ABORT, 'trzba bez polozek vyzaduje popis sortimentu'); END

-- trigger:vydana_uctenka_popis_prvni:vydana_uctenka
CREATE TRIGGER vydana_uctenka_popis_prvni BEFORE INSERT ON vydana_uctenka
WHEN new.poradi IS NOT 1 AND new.popis_sortimentu IS NOT NULL
BEGIN SELECT RAISE(ABORT, 'popis sortimentu jen u prvniho vydani'); END

-- trigger:vydana_uctenka_poradi:vydana_uctenka
CREATE TRIGGER vydana_uctenka_poradi BEFORE INSERT ON vydana_uctenka
WHEN new.poradi IS NOT (SELECT coalesce(max(poradi), 0) + 1 FROM vydana_uctenka WHERE trzba_id = new.trzba_id)
BEGIN SELECT RAISE(ABORT, 'poradi vydani neni souvisle'); END
