package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.OdpovediOnboardingu
import cz.ok3nko.pokladna.core.OdpovediVolby
import cz.ok3nko.pokladna.core.RucniVylouceni
import cz.ok3nko.pokladna.core.UdajePokladny
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.ZmenaZVysledek
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Souběh volby Z (docs/25 kap. 10; `VolbaZSoubehTest`, `ProdejSoubehTest` pro 5b) – doplněk testera: `zvolZ` ×
 * prodej na dispečeru (žádné číslo staré řady s novým `id_pokl` a naopak), `zvolZ` × `zavri` (jen `Zmeneno` nebo
 * `Zavreno`, stav DB a trezoru tomu odpovídá), `zvolZ` a `pokladna()` v počítadle operací brány.
 */
class VolbaZSoubehDoplnekTest {

    /**
     * `zvolZ` × 30 souběžných prodejů: všechny prodeje projdou; čísla Z 1 pokračují souvisle a všechna vznikla před
     * prvním číslem Z 3 (podle `id` tržby); tržby Z 1 mají staré `id_pokl`, Z 3 nové – změna Z a `id_pokl` je
     * atomická vůči přidělení čísla.
     */
    @Test
    fun zvolZSoucasneSProdeji() = sCore { adresar ->
        val inst = pripravProdukci(adresar) { it.provoz(z = 1) }
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nalezeno(inst)
        val c = o.prod()
        val v = c.volba(null)
        val (prodeje, volba) = realne {
            coroutineScope {
                val p = (1..PRODEJU).map {
                    async(Dispatchers.Default) { c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok().poradCis }
                }
                val z = async(Dispatchers.Default) { c.zvolZ(v, 3, "MOBIL-NEW1", OdpovediVolby(null, false)) }
                p.awaitAll() to z.await()
            }
        }
        assertEquals(ZmenaZVysledek.Zmeneno(true), volba)
        assertEquals(PRODEJU, prodeje.toSet().size)
        val radky = c.driver.radky("SELECT id, porad_cis, id_pokl FROM trzba ORDER BY id", 3).map { it.split('|') }
        val stare = radky.filter { it[1].startsWith("271") }
        val nove = radky.filter { it[1].startsWith("273") }
        assertEquals(PRODEJU + 1, stare.size + nove.size)
        assertTrue(stare.all { it[2] == ID_POKL }, "$stare")
        assertTrue(nove.all { it[2] == "MOBIL-NEW1" }, "$nove")
        if (nove.isNotEmpty()) {
            assertTrue(stare.maxOf { it[0].toLong() } < nove.minOf { it[0].toLong() }, "$radky")
        }
        assertEquals((1..stare.size).map { poradCis(ROK, 1, it.toLong()) }, stare.map { it[1] })
        assertEquals((1..nove.size).map { poradCis(ROK, 3, it.toLong()) }, nove.map { it[1] })
        overInvariantRady(c.driver)
    }

    /**
     * `zvolZ` (klon) × `zavri`: výsledek je jen `Zmeneno(true)`, nebo `Zavreno` (nikdy `Chyba`); po `Zmeneno` je v DB
     * nové Z a v trezoru značka nové instalace, po `Zavreno` se nic nezapsalo.
     */
    @Test
    fun zvolZSoucasneSeZavri() = sCore { adresar ->
        val vysledky = mutableSetOf<String>()
        repeat(OPAKOVANI) { i ->
            val a = cesta(adresar, "b$i").also { platforma.mkdir(it) }
            val stara = pripravProdukci(a) { it.provoz(z = 1) }
            val o = Otevirac(a)
            o.trezor.znacka = Trezor.Nalezeno("cizi-znacka")
            val c = o.prod()
            val v = c.volba()
            val vysledek = realne {
                coroutineScope {
                    val z = async(Dispatchers.Default) { c.zvolZ(v, 2, "MOBIL-AB23", OdpovediVolby(true, false)) }
                    val zavreni = async(Dispatchers.Default) { c.zavri() }
                    zavreni.await()
                    z.await()
                }
            }
            vysledky += vysledek.toString()
            var z = 0L
            var inst = ""
            var posledni = ""
            var predposledni = ""
            pripravDb(a, PROD) { t ->
                z = t.d.dotazLong("SELECT cislo_zarizeni FROM pokladna")!!
                inst = t.d.dbInfo().instalace
                posledni = t.d.udalosti().last()
                predposledni = t.d.udalosti().dropLast(1).lastOrNull().orEmpty()
            }
            when (vysledek) {
                ZmenaZVysledek.Zmeneno(true) -> {
                    assertEquals(2L, z)
                    assertTrue(inst != stara)
                    assertEquals(Trezor.Nalezeno(inst), o.trezor.znackaInstalace(PROD))
                    // audit vyřešení, po něm značka spotřebování změny instalace (Q2 A)
                    assertTrue(predposledni.startsWith("KLON_INSTALACE|situace="), predposledni)
                    assertEquals("KLON_INSTALACE|spotrebovano;instalace", posledni)
                }

                ZmenaZVysledek.Zavreno -> {
                    assertEquals(1L, z)
                    assertEquals(stara, inst)
                    assertTrue(!posledni.startsWith("KLON_INSTALACE|situace="), posledni)
                }

                else -> error("neočekávaný výsledek $vysledek")
            }
            RegistrDb.vycistiProTesty()
        }
        assertTrue(vysledky.isNotEmpty())
    }

    /**
     * Kap. 10: `zvolZ` běží v počítadle operací brány (i po commitu, kde čeká `zavri`); `pokladna()` po zavření
     * vrátí `DbNedostupna(ZAVRENA)` (typovaně, oponent D4); `zvolZ`, `zalozPokladnu` a `upravPokladnu` po zavření
     * → `Zavreno`.
     */
    @Test
    fun branaPocitaVolbuAPoZavreniZavreno() = sCore { adresar ->
        val inst = pripravProdukci(adresar) { it.provoz(z = 1) }
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nalezeno(inst)
        val c = o.prod()
        var operaci = -1
        c.volbaZ.hakPoCommitu = { operaci = c.brana.operaci }
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.zvolZ(c.volba(null), 3, ID_POKL, OdpovediVolby(null, false)))
        assertEquals(1, operaci, "zvolZ po commitu stále v počítadle brány")
        assertEquals(0, c.brana.operaci)
        c.volbaZ.hakPoCommitu = null
        val v = c.volba(null)
        c.zavri()
        assertEquals(ProdejVysledek.DbNedostupna(ZdraviDb.ZAVRENA), c.konfigurace.pokladna())
        assertEquals(ZmenaZVysledek.Zavreno, c.zvolZ(v, 4, ID_POKL, OdpovediVolby(null, false)))
        val udaje = UdajePokladny("CZ00000019", 11, "MOBIL-XY45", 2000)
        assertEquals(ZmenaZVysledek.Zavreno, c.konfigurace.upravPokladnu(udaje, emptySet()))
        assertEquals(
            ZmenaZVysledek.Zavreno,
            c.konfigurace.zalozPokladnu(v, udaje, 4, OdpovediOnboardingu(false, RucniVylouceni()), emptySet()),
        )
        var z = 0L
        pripravDb(adresar, PROD) { t -> z = t.d.dotazLong("SELECT cislo_zarizeni FROM pokladna")!! }
        assertEquals(3L, z)
    }

    /** `zavri()` spuštěné během `zvolZ` (po commitu) počká, až operace doběhne (počítadlo brány). */
    @Test
    fun zavriCekaNaVolbu() = sCore { adresar ->
        val inst = pripravProdukci(adresar) { it.provoz(z = 1) }
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nalezeno(inst)
        val c = o.prod()
        var zavirani: Job? = null
        var zavrenoBehemVolby = false
        val scope = this
        c.volbaZ.hakPoCommitu = {
            zavirani = scope.launch(Dispatchers.Default) { c.zavri() }
            cekejNa { c.zdravi.value == cz.ok3nko.pokladna.core.ZdraviDb.ZAVRENA }
            realne { kotlinx.coroutines.delay(100) }
            zavrenoBehemVolby = zavirani!!.isCompleted
        }
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.zvolZ(c.volba(null), 3, ID_POKL, OdpovediVolby(null, false)))
        realne { zavirani!!.join() }
        assertTrue(!zavrenoBehemVolby, "zavri skončilo dřív, než volba opustila bránu")
    }

    private companion object {
        const val PRODEJU = 30
        const val OPAKOVANI = 6
    }
}
