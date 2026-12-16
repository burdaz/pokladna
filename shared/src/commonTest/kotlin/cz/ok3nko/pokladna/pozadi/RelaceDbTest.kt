package cz.ok3nko.pokladna.pozadi

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.Zalozeni
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.prostredi.PovolenaDb
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

/** `RelaceDb` s falešným `otevriCore` (Ok bez `PokladnaCore` nejde vyrobit – cestu Ok ověří zařízení). */
class RelaceDbTest {

    private val pg = PovolenaDb(EetEnvironment.PLAYGROUND, RezimDb.PLNY)
    private val prod = PovolenaDb(EetEnvironment.PRODUKCE, RezimDb.PLNY)
    private val pgOver = PovolenaDb(EetEnvironment.PLAYGROUND, RezimDb.JEN_OVERENI)

    private class Zaznam(val vysledek: () -> OtevreniVysledek = { OtevreniVysledek.Chybi(emptyList(), false) }) {
        val volani = mutableListOf<Pair<PovolenaDb, Zalozeni>>()

        suspend fun otevri(db: PovolenaDb, z: Zalozeni): OtevreniVysledek {
            volani += db to z
            return vysledek()
        }
    }

    private fun relace(scope: CoroutineScope, povolene: Set<PovolenaDb>, z: Zaznam, produkce: Boolean = true) =
        RelaceDb(povolene, produkce, scope, null, otevriCore = z::otevri)

    @Test
    fun zacinaNeotevrenoABezIo() = runTest {
        val z = Zaznam()
        val r = relace(backgroundScope, setOf(pg), z)
        assertIs<StavRelace.Neotevreno>(r.stav.value)
        assertEquals(pg, r.jedinaPlna())
        assertNull(r.otevrena(EetEnvironment.PLAYGROUND))
        assertEquals(false, r.ceka(EetEnvironment.PLAYGROUND))
        assertEquals(0, z.volani.size)
    }

    @Test
    fun produkceBezPovoleniNaPlatformeNeniOtevrena() = runTest {
        val z = Zaznam()
        val r = relace(backgroundScope, setOf(prod), z, produkce = false)
        assertEquals(OtevreniVysledek.NeocekavanaChyba("NepovolenaDb"), r.otevri(Zalozeni.NEZAKLADAT))
        assertEquals(OtevreniVysledek.NeocekavanaChyba("NepovolenaDb"), r.znovuOtevrit())
        assertEquals(0, z.volani.size)
        // trvalá karta, ne věčné „Načítám…“ (iOS release bez povolené PRODUKCE)
        assertEquals(
            OtevreniVysledek.NeocekavanaChyba("NepovolenaDb"),
            assertIs<StavRelace.Chyba>(r.stav.value).vysledek,
        )
        assertEquals(EetEnvironment.PRODUKCE, r.prostredi)
    }

    @Test
    fun chybiVPgNeniZadnaDbAChybiSOdlozenymiMaPriznak() = runTest {
        val pgChybi = relace(backgroundScope, setOf(pg), Zaznam { OtevreniVysledek.Chybi(emptyList(), false) })
        pgChybi.znovuOtevrit()
        assertIs<StavRelace.Chyba>(pgChybi.stav.value)
        val odlozena = relace(backgroundScope, setOf(prod), Zaznam { OtevreniVysledek.Chybi(listOf("x.db"), false) })
        odlozena.otevri(Zalozeni.NEZAKLADAT)
        assertEquals(StavRelace.ZadnaDb(odlozene = true), odlozena.stav.value)
    }

    @Test
    fun nezdareneOtevreniSeZopakujePriNavratuDoPopredi() = runTest {
        val z = Zaznam { OtevreniVysledek.ChybaIo(kod = 1) }
        val r = relace(backgroundScope, setOf(pg), z)
        r.znovuOtevrit()
        assertIs<StavRelace.Chyba>(r.stav.value)
        r.poNavratu(odemceno = false)
        assertEquals(listOf(pg to Zalozeni.ZALOZIT, pg to Zalozeni.ZALOZIT), z.volani)
    }

    @Test
    fun pojistnyPlanJenPriNarustuCekajicich() = runTest {
        var volani = 0
        hlidejNarust(flowOf(0, 1, 1, 0, 2, 3)) { volani++ }
        assertEquals(3, volani) // 0→1, 0→2, 2→3; první hodnota jen výchozí, pokles ani stejná hodnota nic
        volani = 0
        hlidejNarust(flowOf(5)) { volani++ }
        assertEquals(0, volani)
    }

    @Test
    fun dbMimoPovoleneSeNeotevre() = runTest {
        val z = Zaznam()
        val r = relace(backgroundScope, setOf(pg), z)
        assertEquals(
            OtevreniVysledek.NeocekavanaChyba("NepovolenaDb"),
            r.otevriProPozadi(pgOver, Zalozeni.NEZAKLADAT),
        )
        assertEquals(0, z.volani.size)
    }

    @Test
    fun vyjimkaJeNeocekavanaChybaSNazvemTypu() = runTest {
        val z = Zaznam { throw IllegalStateException("tajná cesta /data/x") }
        val r = relace(backgroundScope, setOf(pg), z)
        val v = r.otevri(Zalozeni.ZALOZIT)
        assertEquals(OtevreniVysledek.NeocekavanaChyba("IllegalStateException"), v)
        assertEquals(v, assertIs<StavRelace.Chyba>(r.stav.value).vysledek)
    }

    @Test
    fun chybiJeZadnaDb() = runTest {
        val r = relace(backgroundScope, setOf(prod), Zaznam())
        r.otevri(Zalozeni.NEZAKLADAT)
        assertIs<StavRelace.ZadnaDb>(r.stav.value)
    }

    @Test
    fun chyboveVysledkyJsouChyba() = runTest {
        val vysledky = listOf(
            OtevreniVysledek.ChybaIo(5),
            OtevreniVysledek.NovejsiSchema(9),
            OtevreniVysledek.NesouladProstredi(EetEnvironment.PRODUKCE),
            OtevreniVysledek.NedostupnaDoOdemceni,
        )
        for (v in vysledky) {
            val r = relace(backgroundScope, setOf(pg), Zaznam { v })
            assertEquals(v, r.otevri(Zalozeni.ZALOZIT))
            assertEquals(v, assertIs<StavRelace.Chyba>(r.stav.value).vysledek)
        }
    }

    @Test
    fun znovuOtevritZakladaJenPlayground() = runTest {
        val zPg = Zaznam()
        relace(backgroundScope, setOf(pg), zPg).znovuOtevrit()
        assertEquals(listOf(pg to Zalozeni.ZALOZIT), zPg.volani)

        val zProd = Zaznam()
        relace(backgroundScope, setOf(prod), zProd).znovuOtevrit()
        assertEquals(listOf(prod to Zalozeni.NEZAKLADAT), zProd.volani)
    }

    @Test
    fun playgroundPoOdlozeniPoskozeneZalozNovouDbHned() = runTest {
        val vysledky = ArrayDeque(
            listOf(OtevreniVysledek.Poskozena("stara.db", odlozeniDokonceno = true), OtevreniVysledek.ChybaIo(kod = 5)),
        )
        val z = Zaznam { vysledky.removeFirst() }
        val r = relace(backgroundScope, setOf(pg), z)
        assertEquals(OtevreniVysledek.ChybaIo(kod = 5), r.znovuOtevrit())
        assertEquals(listOf(pg to Zalozeni.ZALOZIT, pg to Zalozeni.ZALOZIT), z.volani)
    }

    @Test
    fun poskozenaBezNovePriNedokoncenemOdlozeniVProdukciANaPozadi() = runTest {
        val nedokonceno = Zaznam { OtevreniVysledek.Poskozena("stara.db", odlozeniDokonceno = false) }
        relace(backgroundScope, setOf(pg), nedokonceno).znovuOtevrit()
        assertEquals(1, nedokonceno.volani.size)

        val produkce = Zaznam { OtevreniVysledek.Poskozena("stara.db", odlozeniDokonceno = true) }
        relace(backgroundScope, setOf(prod), produkce).otevri(Zalozeni.ZALOZIT)
        assertEquals(1, produkce.volani.size)

        val pozadi = Zaznam { OtevreniVysledek.Poskozena("stara.db", odlozeniDokonceno = true) }
        relace(backgroundScope, setOf(pg), pozadi).otevriProPozadi(pg, Zalozeni.NEZAKLADAT)
        assertEquals(1, pozadi.volani.size)
    }

    @Test
    fun otevreniJeSerializovane() = runTest {
        val brana = CompletableDeferred<Unit>()
        var soucasne = 0
        var nejvic = 0
        val z = Zaznam()
        val r = RelaceDb(setOf(pg), true, backgroundScope, null) { db, zal ->
            soucasne++
            nejvic = maxOf(nejvic, soucasne)
            brana.await()
            soucasne--
            z.otevri(db, zal)
        }
        val a = async { r.otevri(Zalozeni.ZALOZIT) }
        val b = async { r.otevri(Zalozeni.ZALOZIT) }
        testScheduler.runCurrent()
        assertIs<StavRelace.Otevira>(r.stav.value)
        brana.complete(Unit)
        a.await()
        b.await()
        assertEquals(1, nejvic)
    }
}
