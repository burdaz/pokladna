package cz.ok3nko.pokladna.pozadi

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.Zalozeni
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.prostredi.PovolenaDb
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * `RelaceDb.sObnovou` (docs/43 kap. 6.3, podmínka Z3c): po každém výsledku, výjimce i zrušení se DB znovu otevře a za
 * běhu obnovy ji nic jiného neotevře. Úspěšné otevření (`Ok`) bez `PokladnaCore` nejde vyrobit; ověřuje se počet a
 * parametry volání `otevriCore` a výsledný stav.
 */
class RelaceDbObnovaTest {
    private val pg = PovolenaDb(EetEnvironment.PLAYGROUND, RezimDb.PLNY)
    private val prod = PovolenaDb(EetEnvironment.PRODUKCE, RezimDb.PLNY)

    private class Zaznam {
        val volani = mutableListOf<Pair<PovolenaDb, Zalozeni>>()
        val udalosti = mutableListOf<String>()

        suspend fun otevri(db: PovolenaDb, z: Zalozeni): OtevreniVysledek {
            volani += db to z
            udalosti += "otevri"
            return OtevreniVysledek.Chybi(emptyList(), false)
        }
    }

    private class Uklid(private val z: Zaznam) : StartovniUklid {
        var pred = 0
        var po = 0

        override suspend fun predOtevrenim() {
            pred++
            z.udalosti += "uklid-pred"
        }

        override suspend fun poOtevreni() {
            po++
        }
    }

    private fun relace(scope: CoroutineScope, db: PovolenaDb, z: Zaznam, uklid: StartovniUklid = StartovniUklid.ZADNY) =
        RelaceDb(setOf(db), true, scope, null, startovniUklid = uklid, otevriCore = z::otevri)

    @Test
    fun poVysledkuSeDbZnovuOtevreAVratiSeVysledekAkce() = runTest {
        val z = Zaznam()
        val r = relace(backgroundScope, prod, z)
        val beh = r.sObnovou { 42 }
        assertEquals(42, beh?.hodnota)
        // otevření vrátilo `Chybi`, ne `Ok`: volající se to musí dozvědět (neříkat „Obnoveno“)
        assertEquals(false, beh?.otevreno)
        // PRODUKCE se nezakládá (zakládá onboarding), prázdná DB po neúspěchu = onboarding a obnova znovu
        assertEquals(listOf(prod to Zalozeni.NEZAKLADAT), z.volani)
        assertEquals(StavRelace.ZadnaDb(odlozene = false), r.stav.value)
    }

    @Test
    fun playgroundSeZnovuOtevreSeZalozenim() = runTest {
        val z = Zaznam()
        val r = relace(backgroundScope, pg, z)
        r.sObnovou { Unit }
        assertEquals(listOf(pg to Zalozeni.ZALOZIT), z.volani)
    }

    @Test
    fun vyjimkaAkcePropagujeAPresToDbSeZnovuOtevre() = runTest {
        val z = Zaznam()
        val r = relace(backgroundScope, prod, z)
        assertFailsWith<IllegalStateException> { r.sObnovou<Unit> { throw IllegalStateException("x") } }
        assertEquals(1, z.volani.size)
        assertIs<StavRelace.ZadnaDb>(r.stav.value)
    }

    @Test
    fun zruseniAkceNeuspiDbOtevrenouNaZnovu() = runTest {
        val z = Zaznam()
        val r = relace(backgroundScope, prod, z)
        val brana = CompletableDeferred<Unit>()
        val uloha = launch { r.sObnovou { brana.await() } }
        runCurrent()
        assertEquals(0, z.volani.size)
        uloha.cancelAndJoin()
        // otevření po zrušení běží nezrušitelně (jinak by zůstala DB zavřená a UI bez stavu)
        assertEquals(1, z.volani.size)
        assertIs<StavRelace.ZadnaDb>(r.stav.value)
    }

    @Test
    fun behemObnovyNicJinehoDbNeotevre() = runTest {
        val z = Zaznam()
        val r = relace(backgroundScope, prod, z)
        val brana = CompletableDeferred<Unit>()
        val obnova = async { r.sObnovou { brana.await() } }
        runCurrent()
        // fronta, pozadí i popředí volají `znovuOtevrit`: čekají na zámek, ne na DB
        val ostatni = async { r.znovuOtevrit() }
        val pozadi = async { r.otevriProPozadi(prod, Zalozeni.NEZAKLADAT) }
        runCurrent()
        assertEquals(0, z.volani.size)
        assertEquals(StavRelace.Otevira, r.stav.value)
        brana.complete(Unit)
        obnova.await()
        ostatni.await()
        pozadi.await()
        // 1× znovuotevření po obnově a po jednom otevření od každého čekajícího (každé selhalo jako `Chybi`)
        assertEquals(3, z.volani.size)
        assertTrue(z.volani.all { it == prod to Zalozeni.NEZAKLADAT })
    }

    @Test
    fun druheSObnovouCekaAZaprvniNeprekryva() = runTest {
        val z = Zaznam()
        val r = relace(backgroundScope, prod, z)
        val poradi = mutableListOf<String>()
        val brana = CompletableDeferred<Unit>()
        val prvni = async {
            r.sObnovou {
                poradi += "1-start"
                brana.await()
                poradi += "1-konec"
            }
        }
        runCurrent()
        val druha = async { r.sObnovou { poradi += "2" } }
        runCurrent()
        assertEquals(listOf("1-start"), poradi)
        brana.complete(Unit)
        prvni.await()
        druha.await()
        assertEquals(listOf("1-start", "1-konec", "2"), poradi)
    }

    @Test
    fun nepovolenaDbObnovuOdmitneBezSpusteniAkce() = runTest {
        val z = Zaznam()
        val r = RelaceDb(setOf(prod), false, backgroundScope, null, otevriCore = z::otevri)
        var spusteno = false
        // nepovolená DB: obnova se odmítne, akce se nespustí ani bez zámku
        assertNull(r.sObnovou { spusteno = true })
        assertEquals(false, spusteno)
        assertEquals(0, z.volani.size)
    }

    @Test
    fun uklidPriStartuJednouPredPrvnimOtevrenimAPoUspechu() = runTest {
        val z = Zaznam()
        val uklid = Uklid(z)
        val r = relace(backgroundScope, prod, z, uklid)
        r.znovuOtevrit()
        r.znovuOtevrit()
        r.sObnovou { Unit }
        assertEquals(1, uklid.pred)
        // před otevřením DB, ne po něm
        assertEquals("uklid-pred", z.udalosti.first())
        // otevření nikdy neuspělo (jen `Chybi`): úklid pred-obnovou se nesmí spustit
        assertEquals(0, uklid.po)
    }

    @Test
    fun selhaniUkliduNebraniOtevreni() = runTest {
        val z = Zaznam()
        val uklid = object : StartovniUklid {
            override suspend fun predOtevrenim() = throw IllegalStateException("tajná cesta")

            override suspend fun poOtevreni() = Unit
        }
        val r = relace(backgroundScope, prod, z, uklid)
        r.znovuOtevrit()
        assertEquals(1, z.volani.size)
    }
}
