package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.db.EIC
import cz.ok3nko.pokladna.core.db.ID_POKL
import cz.ok3nko.pokladna.core.db.ROK
import cz.ok3nko.pokladna.core.db.SouborDb
import cz.ok3nko.pokladna.core.db.dataXml
import cz.ok3nko.pokladna.core.db.lit
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.poradCis
import cz.ok3nko.pokladna.core.db.pripravDb
import cz.ok3nko.pokladna.core.db.radky

// Podvržené soubory pro testy validátoru obnovy (docs/43 kap. 2.7, 6.2): fixtura všech tabulek, v níž se při
// vypnutých triggerech změní data; schéma (otisk), CHECK, UNIQUE a cizí klíče přitom platí dál.

/** Nejpozdější přípustný čas v evidenci zálohy z [CAS_ZALOHY] (kap. 2.7: 5 min po záloze). */
internal const val MEZ_CASU = CAS_ZALOHY + 300

/**
 * Podvrh: úpravy [sql] jsou v souboru, který jinak projde. [pravidlo] = očekávaný kód, [navic] = další SQL pravidla,
 * která tatáž úprava nutně poruší také (bez nich by důkaz „právě tímto pravidlem“ nebyl úplný).
 */
internal class Podvrh(val pravidlo: String, vararg val sql: String, val navic: Set<String> = emptySet())

/** Výsledek načtení podvrhu: [kod] (`Ok`, kód kontroly, jinak název výsledku) a [porusena] SQL pravidla. */
internal class VysledekPodvrhu(val kod: String, val porusena: Set<String>)

/** Bajty zavřené DB s fixturou [priprava] (výchozí = řádky ve všech tabulkách). */
internal fun fixturaDb(
    prostredi: EetEnvironment = EetEnvironment.PLAYGROUND,
    priprava: (cz.ok3nko.pokladna.core.db.TestDb) -> Unit = { naplnVsechnyTabulky(it) },
): ByteArray {
    val adresar = platforma.novyAdresar()
    try {
        pripravDb(adresar, prostredi, blok = priprava)
        // jako výstup `VACUUM INTO`: ne ve WAL (obnova otevírá kopii pro zápis a WAL hlavičku by přepsala)
        platforma.naNeWal("$adresar/${SouborDb(prostredi).nazev}")
        return platforma.cti("$adresar/${SouborDb(prostredi).nazev}")
    } finally {
        platforma.smaz(adresar)
    }
}

/** ZIP z DB [zaklad] po úpravách [sql] bez triggerů (vrácených v původním znění); `null` = platforma bez balení. */
internal fun zipPodvrhu(zaklad: ByteArray, sql: List<String>, prostredi: EetEnvironment): ByteArray? {
    val adresar = platforma.novyAdresar()
    try {
        if (!platforma.uloziste(adresar).baleni.podporovano) return null
        platforma.zapis("$adresar/${SouborDb(prostredi).nazev}", zaklad)
        pripravDb(adresar, prostredi) { t ->
            val triggery = t.d.radky("SELECT name FROM sqlite_master WHERE type = 'trigger'", 1)
            t.bezTriggeru(*triggery.toTypedArray()) { sql.forEach { t.sql(it) } }
        }
        return zabalDb(adresar, prostredi)
    } finally {
        platforma.smaz(adresar)
    }
}

/** Načte podvrh celou cestou obnovy a zvlášť vyjmenuje všechna porušená SQL pravidla; `null` = bez balení. */
internal suspend fun nactiPodvrh(
    zaklad: ByteArray,
    sql: List<String>,
    prostredi: EetEnvironment = EetEnvironment.PLAYGROUND,
    cas: Long = CAS_ZALOHY,
): VysledekPodvrhu? {
    val zip = zipPodvrhu(zaklad, sql, prostredi) ?: return null
    val (v, novy) = nactiDoNovehoTelefonu(zip, prostredi, cas = cas)
    platforma.smaz(novy)
    return VysledekPodvrhu(kodVysledku(v), porusenaPravidla(zip, prostredi))
}

internal fun kodVysledku(v: ObnovaVysledek<*>): String = when (v) {
    is ObnovaVysledek.Ok<*> -> "Ok"
    is ObnovaVysledek.KontrolaSelhala -> v.kontrola
    is ObnovaVysledek.NeplatnyFormat -> "format_${v.kontrola}"
    else -> v::class.simpleName ?: "?"
}

private fun porusenaPravidla(zip: ByteArray, prostredi: EetEnvironment): Set<String> {
    val adresar = platforma.novyAdresar()
    try {
        val u = platforma.uloziste(adresar)
        val tmp = SouborDb(prostredi).obnovaTmp
        platforma.zapis("$adresar/${tmp.nazev}", u.baleni.rozbalDb(zip))
        return CteniZdroje(u).otevri(tmp, immutable = true) { z ->
            ValidatorEvidence.SQL_PRAVIDLA.filter { z.porusena(it) != 0L }.map { it.kod }.toSet()
        }
    } finally {
        platforma.smaz(adresar)
    }
}

// --- SQL podvrhů; fixtura PLAYGROUND má v řadě (2027, 0) čísla 1–6, tržby 1–4 a pokusy 1–3 ---

/** Číslo dokladu fixtury s pořadím [n] jako SQL literál. */
internal fun c(n: Long, z: Int = 0, rok: Int = ROK): String = lit(poradCis(rok, z, n))

/** Použité číslo za koncem řady fixtury a zvýšení řady. */
internal fun noveCislo(n: Long = 7, ucel: String = "HOTOVE", pridelen: Long = CAS_ZALOHY, uzavren: Long = pridelen) =
    arrayOf(
        "UPDATE ciselna_rada SET posledni = $n WHERE rok = $ROK",
        "INSERT INTO cislo_dokladu (porad_cis, rok, zarizeni, poradi, ucel, stav, pridelen, uzavren) " +
            "VALUES (${c(n)}, $ROK, 0, $n, '$ucel', 'POUZITO', $pridelen, $uzavren)",
    )

/** Tržba `CEKA` k číslu [porad] (SQL literál) s Daty ve shodě se sloupci, není-li uvedeno jinak ([data]). */
@Suppress("LongParameterList") // sloupce podvrženého řádku
internal fun vlozTrzbu(
    porad: String,
    castka: Long = 10_000,
    qr: Long = 0,
    cas: Long = CAS_ZALOHY,
    typ: String = "PRODEJ",
    id: String = "NULL",
    puvodni: String = "NULL, NULL, NULL",
    prostredi: String = "PLAYGROUND",
    data: String = dataXml(porad.trim('\''), castka, datTrzby = cas),
): String = "INSERT INTO trzba (id, prostredi, typ, porad_cis, eic_popl, id_jednotky, id_pokl, dat_trzby, " +
    "celk_trzba, castka_hotove, castka_qr, data_xml, puvodni_trzba_id, duvod_bez_vazby, puvodni_porad_cis, " +
    "vytvoreno) VALUES ($id, '$prostredi', '$typ', $porad, '$EIC', 1, '$ID_POKL', $cas, $castka, " +
    "${castka - qr}, $qr, ${lit(data)}, $puvodni, $cas)"

/** Ukončený pokus tržby [trzba]; [vysledek] = `stav, duvod, kod_chyby` jako SQL literály. */
internal fun vlozPokus(trzba: Int, vysledek: String, prvni: Int = 0, uuid: Int = 1): String =
    "INSERT INTO pokus_odeslani (trzba_id, uuid_zpravy, prvni_zaslani, dat_odesl, spoustec, certifikat_id, stav, " +
        "duvod, kod_chyby, ukonceno) VALUES ($trzba, '00000000-0000-4000-8000-00000000000$uuid', $prvni, " +
        "$CAS_ZALOHY, 'RUCNE', 1, $vysledek, $CAS_ZALOHY)"

/** Audit s časem zálohy. */
internal fun vlozUdalost(typ: String, detail: String): String =
    "INSERT INTO udalost (cas, typ, detail) VALUES ($CAS_ZALOHY, '$typ', ${lit(detail)})"
