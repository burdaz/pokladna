package cz.ok3nko.pokladna.core.export

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.PokladnaDb
import cz.ok3nko.pokladna.core.db.STARSI
import cz.ok3nko.pokladna.core.db.TestDb
import cz.ok3nko.pokladna.core.db.dotazLong
import cz.ok3nko.pokladna.core.db.pripravDb
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.model.TypUdalosti
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Zápisy mezi stránkami čtení generátoru (docs/35 kap. 7.6, op Z3): obsah snímku se nesmí změnit. */
class ExportMeziStrankamiTest {
    /** Po [po]-tém čtení (po vrácení výsledku) zavolá [zasah]; jinak jen deleguje. */
    private class ObalCteni(private val cil: CteniDb, private val po: Int, private val zasah: () -> Unit) : CteniDb {
        var volani = 0
            private set

        override suspend fun <T> cti(blok: PokladnaDb.() -> T): T {
            val v = cil.cti(blok)
            if (++volani == po) zasah()
            return v
        }
    }

    @Test
    fun zapisMeziStrankamiOtiskNezmeni() = sCore { adresar ->
        pripravDb(adresar) { t ->
            t.pokladna()
            t.cisloV(STARSI, T1)
            t.cisloV(STARSI, T2)
            t.potvrd(t.trzbaV(t.cisloV(STARSI, T3), T3))
            t.audit(TypUdalosti.ZMENA_POKLADNY, "prvni;z=->0", T1 - 10)
        }
        val c = Otevirac(adresar).ok()
        val db = c.export as ExportDb
        val snimek = c.driver.let { TestDb(it, EetEnvironment.PLAYGROUND) }
        val rozsah = RozsahExportu(
            STARSI, STARSI, Long.MIN_VALUE, Long.MAX_VALUE,
            trzbaMax = snimek.maxId("trzba"),
            udalostMax = snimek.maxId("udalost"),
            ridMax = snimek.d.dotazLong("SELECT max(rowid) FROM cislo_dokladu")!!,
            casUdalostiOd = ExportDb.zacatekRoku(STARSI),
            casUdalostiDo = ExportDb.zacatekRoku(STARSI + 1),
            prisneRada = true,
            metadata = "x",
        )
        val zaklad = assertIs<ExportVysledek.Ok<Vygenerovano>>(ExportGenerator(db, rozsah, strana = 2).generuj())
        assertEquals(3, zaklad.hodnota.pocetCisel)

        // druhé čtení: po první stránce čísel (3. volání; 1. a 2. jsou stránky událostí) přibude tržba, číslo, událost
        val obal = ObalCteni(db, po = 3) {
            snimek.potvrd(snimek.trzbaV(snimek.cisloV(STARSI, T3 + 5), T3 + 5)) // nové číslo a tržba téhož roku
            snimek.cisloV(2027, T3 + 6) // číslo jiného roku
            snimek.audit(TypUdalosti.ZMENA_POKLADNY, "prvni;z=->0", T2 + 1) // událost roku exportu, id > udalostMax
            snimek.audit(TypUdalosti.NEVEROHODNY_CAS, "potvrzeno;duvod=OVERIT_DATUM;ted=1", T3)
        }
        val druhe = assertIs<ExportVysledek.Ok<Vygenerovano>>(ExportGenerator(obal, rozsah, strana = 2).generuj())
        assertTrue(obal.volani >= 3, "čtení po stránkách: ${obal.volani}")
        assertContentEquals(zaklad.hodnota.bajty, druhe.hodnota.bajty)
        assertEquals(zaklad.hodnota.pocetCisel, druhe.hodnota.pocetCisel)
        assertEquals(zaklad.hodnota.pocetTrzeb, druhe.hodnota.pocetTrzeb)
    }
}
