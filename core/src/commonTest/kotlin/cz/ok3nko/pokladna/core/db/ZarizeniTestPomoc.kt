package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.db.SqlDriver
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.Zalozeni
import cz.ok3nko.pokladna.core.model.TypUdalosti
import cz.ok3nko.pokladna.core.platform.FakeTrezor
import cz.ok3nko.pokladna.core.zarizeni.Podklad
import cz.ok3nko.pokladna.core.zarizeni.Situace
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

// Pomůcky testů kroku 7 (docs/24 kap. 10).

internal val PROD = EetEnvironment.PRODUKCE
internal const val ALIAS_PROD = "eet-prod-0000000000000001"

/** Připraví PRODUKČNÍ DB (zavřenou, bez registru) a vrátí její instalaci. */
internal fun pripravProdukci(adresar: String, blok: (TestDb) -> Unit = {}): String {
    var inst = ""
    pripravDb(adresar, PROD) { t ->
        blok(t)
        inst = t.d.dbInfo().instalace
    }
    return inst
}

/** Nakonfigurovaná pokladna (Z), aktivní certifikát [ALIAS_PROD] a [trzeb] tržeb v řadě [ROK]. */
internal fun TestDb.provoz(z: Int = 1, trzeb: Int = 1, certifikat: Boolean = true) {
    pokladna(z)
    if (certifikat) certifikat(ALIAS_PROD, aktivni = true)
    repeat(trzeb) { trzba(porad = cislo(z = z)) }
}

internal suspend fun Otevirac.prod(
    zalozeni: Zalozeni = Zalozeni.ZALOZIT,
    haky: HakyOtevreni = HakyOtevreni(),
): PokladnaCore = assertIs<OtevreniVysledek.Ok>(otevri(PROD, zalozeni = zalozeni, haky = haky)).core

/** Otevře, vrátí krok 7 a zavře. */
internal suspend fun Otevirac.krok7Prod(haky: HakyOtevreni = HakyOtevreni()) = prod(haky = haky).let { c ->
    val k = c.krok7
    c.zavri()
    k
}

/**
 * Události jako `TYP|detail`, bez auditu fixture `TestDb.pokladna` (končí [ZNACKA_FIXTURE]) a bez auditu aktivace
 * certifikátu fixture (`TestDb.aktivujCertifikat`; tvar je pevný, značku nenese – produkční kód ho píše až od PR 4,
 * pak filtr zúžit).
 */
internal fun SqlDriver.udalosti(): List<String> = radky("SELECT typ, detail FROM udalost ORDER BY id", 2)
    .filterNot { it.endsWith(ZNACKA_FIXTURE) || it.startsWith("CERTIFIKAT_AKTIVACE|") }

internal fun PokladnaCore.udalosti(): List<String> = driver.udalosti()

/** Události z uzavřené DB v adresáři (přímé otevření bez registru). */
internal fun udalostiProdukce(adresar: String): List<String> {
    var u = emptyList<String>()
    pripravDb(adresar, PROD) { t -> u = t.d.udalosti() }
    return u
}

/** Odložený soubor PRODUKCE (jen jméno a bajty; krok 7 ho nesmí otevřít). */
internal fun odlozProdukci(
    adresar: String,
    cas: Long = 1_700_000_000L,
    data: ByteArray = ByteArray(4096) { 7 },
): String {
    val n = SouborDb(PROD).odlozeny(cas, 1).nazev
    platforma.zapis(cesta(adresar, n), data)
    return n
}

/** Záznam vyřešení situace (jako PR 5): `situace=<s>;duvod=<d>;volba=<v>`. */
internal fun TestDb.vyreseni(podklad: Podklad, duvod: String, volba: String = "NOVE_Z") {
    db.udalostQueries.zapsat(
        cas,
        TypUdalosti.ROZHODNUTI_ZARIZENI,
        "situace=${Situace.spocti(podklad)};duvod=$duvod;volba=$volba",
    )
}

/**
 * Invariant kroku 7 (docs/24 kap. 10, op N4): obsah všech tabulek kromě `udalost` (a `sqlite_sequence`)
 * se nemění, `udalost` jen přibývá a jen povolené typy; trezor bez zápisu stavu řady.
 */
internal class InvariantKroku7 {
    private var pred: String? = null
    private var po: String? = null
    private var maxPred = 0L
    var nove: List<String> = emptyList()
        private set

    fun haky() = HakyOtevreni(
        predKrokem7 = { d ->
            maxPred = d.dotazLong("SELECT coalesce(max(id), 0) FROM udalost")!!
            pred = obsah(d) + "\nudalost≤max:" + starsiUdalosti(d)
        },
        poKroku7 = { d ->
            po = obsah(d) + "\nudalost≤max:" + starsiUdalosti(d)
            nove = d.radky("SELECT typ, detail FROM udalost WHERE id > $maxPred ORDER BY id", 2)
        },
    )

    /** Otisk starších řádků `udalost` (id ≤ max před krokem 7): nesmí se změnit (op 7). */
    private fun starsiUdalosti(d: SqlDriver): String = sha(
        d.radky(
            "SELECT id, cas, typ, detail FROM udalost WHERE id <= $maxPred ORDER BY id",
            4,
        ).joinToString("\n").encodeToByteArray(),
    )

    fun over(trezor: FakeTrezor) {
        assertTrue(pred != null && po != null, "háky kroku 7 neproběhly")
        assertEquals(pred, po, "krok 7 změnil data mimo nové řádky udalost")
        for (u in nove) {
            val typ = u.substringBefore('|')
            assertTrue(
                typ.startsWith("TREZOR_") || typ == TypUdalosti.ROZHODNUTI_ZARIZENI.kod ||
                    (typ == TypUdalosti.KLON_INSTALACE.kod && u.substringAfter('|').startsWith("zjisteno;")),
                "nepovolená událost kroku 7: $u",
            )
        }
        assertEquals(0, trezor.zapisyStavu, "krok 7 nesmí zapisovat stav řady")
    }

    private fun obsah(d: SqlDriver): String {
        val t = TestDb(d, PROD)
        return d.radky("SELECT name FROM sqlite_master WHERE type = 'table' ORDER BY name", 1)
            .filter { it != "udalost" && it != "sqlite_sequence" }
            .joinToString("\n") { "$it:" + sha(t.tabulka(it).encodeToByteArray()) }
    }
}
