package cz.ok3nko.pokladna.core.db

import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import co.touchlab.kermit.StaticConfig
import cz.ok3nko.pokladna.core.DuvodNecitelnosti
import cz.ok3nko.pokladna.core.DuvodRozhodnuti
import cz.ok3nko.pokladna.core.Neuplnost
import cz.ok3nko.pokladna.core.PotvrzeniZarizeni
import cz.ok3nko.pokladna.core.RozdilRady
import cz.ok3nko.pokladna.core.RozhodnutiZarizeni
import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.VolbaZVysledek
import cz.ok3nko.pokladna.core.VyloucenaZ
import cz.ok3nko.pokladna.core.ZdrojZ
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.zarizeni.Podklad
import cz.ok3nko.pokladna.core.zarizeni.Situace
import cz.ok3nko.pokladna.core.zarizeni.StavZnacky
import cz.ok3nko.pokladna.core.zarizeni.VstupyZarizeni
import cz.ok3nko.pokladna.core.zarizeni.VysledekKroku7
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Kontrakt výpisů a logů kroku 7 (docs/24 kap. 2.3, 3.3, bz N1): bez instalace, značky, aliasu, podkladu, situace a cest. */
class VypisyZarizeniTest {
    private class Zachyt : LogWriter() {
        val zaznamy = mutableListOf<String>()
        override fun log(severity: Severity, message: String, tag: String, throwable: Throwable?) {
            zaznamy += "$severity $tag $message ${throwable?.stackTraceToString() ?: ""}"
        }
    }

    private val instalace = "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee"
    private val znacka = "99999999-8888-7777-6666-555555555555"

    private fun over(t: String, zakazane: Collection<String>) {
        for (z in zakazane) assertFalse(t.contains(z), "výpis obsahuje citlivou hodnotu: $t")
    }

    @Test
    fun vypisyTypu() = sCore { adresar ->
        val podklady = listOf(
            Podklad.CiziZnacka(instalace, znacka),
            Podklad.NovaDbOdlozene(instalace, listOf("x")),
            Podklad.ZnackaChybi(instalace),
            Podklad.RestartRady(instalace, 1, emptyList()),
        )
        val situace = Situace.spocti(podklady[0])
        val r =
            RozhodnutiZarizeni(
                DuvodRozhodnuti.JINA_INSTALACE,
                2027,
                1,
                listOf(RozdilRady(2027, 1, 2, 3)),
                false,
                false,
                situace,
            )
        val objekty: List<Any> = podklady + listOf(
            r,
            VysledekKroku7(r, -1, StavZnacky.NEZJISTENO, false),
            VstupyZarizeni(
                Trezor.Nalezeno(znacka),
                instalace,
                false,
                listOf("$adresar/x"),
                false,
                true,
                Trezor.Nalezeno(true),
                true,
                false,
                false,
            ),
            VolbaZVysledek.Volba(
                listOf(VyloucenaZ(1, 2027, ZdrojZ.TREZOR, true)),
                listOf(Neuplnost.OdlozenaNecitelna("pokladna-produkce.db.poskozena-1", DuvodNecitelnosti.CHYBA_CTENI)),
            ),
            VolbaZVysledek.Neaktualni,
            Neuplnost.TrezorNedostupny(-1),
            Neuplnost.HodinyNeverohodne,
            Neuplnost.Limit(2),
            StavRady(2027, 1, 5),
            PotvrzeniZarizeni.Potvrzeno(true),
            PotvrzeniZarizeni.Chyba("IllegalStateException"),
            UpozorneniPriOtevreni.TrezorNedostupny(-1, true, true),
            UpozorneniPriOtevreni.ZnackaNezapsana(true),
        )
        for (o in objekty) {
            over(
                o.toString(),
                listOf(instalace, znacka, situace, adresar, "CIZI_ZNACKA|", "ZNACKA_CHYBI|"),
            )
        }
    }

    /** Zachycený výstup loggeru přes řádky rozhodovací tabulky, volbu Z a potvrzení. */
    @Test
    fun logyKroku7() = sCore { adresar ->
        val zachyt = Zachyt()
        val logger = Logger(StaticConfig(minSeverity = Severity.Verbose, logWriterList = listOf(zachyt)))
        val zakazane = mutableSetOf(adresar, znacka, ALIAS_PROD, "/tajna/cesta")
        suspend fun scenar(nazev: String, priprav: (String) -> Unit, nastav: (Otevirac) -> Unit) {
            val a = cesta(adresar, nazev)
            platforma.mkdir(a)
            priprav(a)
            val o = Otevirac(a, logger = logger)
            nastav(o)
            val c = o.prod()
            zakazane += c.driver.dbInfo().instalace
            c.rozhodnutiZarizeni.value?.let { r ->
                zakazane += r.situace
                c.nactiVolbuZ(r)
                if (r.puvodniTelefonPovolen) c.potvrdPuvodniTelefon(r)
            }
            c.zavri()
        }
        scenar("r3", { odlozProdukci(it) }) { }
        scenar("r2", { pripravProdukci(it) { t -> t.provoz() } }) { it.trezor.hazet = setOf("znackaInstalace") }
        scenar("r5", { pripravProdukci(it) { t -> t.provoz() } }) { it.trezor.znacka = Trezor.Nalezeno(znacka) }
        scenar("r9", { pripravProdukci(it) { t -> t.provoz() } }) {
            it.trezor.aliasy[ALIAS_PROD] = Trezor.Nalezeno(true)
            it.trezor.zapisUspeje = false
        }
        scenar("r10", { pripravProdukci(it) { t -> t.provoz() } }) { }
        scenar("r11", { pripravProdukci(it) { t -> t.provoz() } }) { it.trezor.hazet = setOf("existujeAlias") }
        scenar("restart", { pripravProdukci(it) { t -> t.provoz() } }) {
            it.trezor.aliasy[ALIAS_PROD] = Trezor.Nalezeno(true)
            it.trezor.stavy[PROD] = mutableListOf(StavRady(2027, 1, 50))
        }
        assertTrue(zachyt.zaznamy.any { "Krok 7" in it }, "krok 7 neloguje")
        for (z in zachyt.zaznamy) over(z, zakazane)
    }
}
