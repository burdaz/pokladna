package cz.ok3nko.pokladna.core.db

import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import co.touchlab.kermit.StaticConfig
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.OdpovediOnboardingu
import cz.ok3nko.pokladna.core.OdpovediVolby
import cz.ok3nko.pokladna.core.RucniVylouceni
import cz.ok3nko.pokladna.core.UdajePokladny
import cz.ok3nko.pokladna.core.VarovaniUdaju
import cz.ok3nko.pokladna.core.ZmenaZVysledek
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.prodej.DuvodNeverohodnehoCasu
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Audit a výpisy volby Z end-to-end (docs/25 kap. 8; `AuditProdejeTest`, `VypisyProdejTest` pro 5b; kontrakt
 * `Konfigurace.kt` „VypisyVolbyTest“): detaily auditu všech cest volby bez EIČ, instalace, značky a aliasu, ve
 * formátu `klic=hodnota;…`; logy chyb jen s typem výjimky (ne `e.message`); `toString` výsledků a volby.
 */
class VypisyVolbyTest {
    private class Zachyt : LogWriter() {
        val zaznamy = mutableListOf<String>()
        override fun log(severity: Severity, message: String, tag: String, throwable: Throwable?) {
            zaznamy += "$severity $tag $message ${throwable?.stackTraceToString() ?: ""}"
        }
    }

    private val detail = Regex("^[A-Za-z0-9_;=,>-]{1,200}$")
    private val typyVolby =
        setOf("ROZHODNUTI_ZARIZENI", "KLON_INSTALACE", "RESTART_RADY", "ZMENA_POKLADNY", "CISLO_PROPADLO")

    /**
     * Klon s rezervací (propadne), ruční vyloučení, nastavení, úprava EIČ: žádný detail ani log neobsahuje EIČ
     * (staré ani nové), starou ani novou instalaci, značku ani alias certifikátu.
     */
    @Test
    fun auditALogyCestVolbyBezCitlivychHodnot() = sCore { adresar ->
        val zachyt = Zachyt()
        val o = Otevirac(adresar, logger = Logger(StaticConfig(Severity.Verbose, listOf(zachyt))))
        val stara = pripravProdukci(adresar) { t ->
            t.provoz(z = 1)
            t.rezervace()
        }
        o.trezor.znacka = Trezor.Nalezeno(ZNACKA)
        o.trezor.stavy[PROD] = mutableListOf(StavRady(ROK, 1, 3))
        val c = o.prod()
        val v = c.volba(rucne = RucniVylouceni(setOf(4), "2751234567"))
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.zvolZ(v, 2, "MOBIL-AB23", OdpovediVolby(true, false)))
        val nova = c.instalaceDb()
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.zvolZ(c.volba(null), 3, "MOBIL-AB23", OdpovediVolby(null, false)))
        val noveEic = "CZ8551015704"
        val udaje = UdajePokladny(noveEic, 11, "MOBIL-CD67", 3_000)
        assertEquals(
            ZmenaZVysledek.Zmeneno(true),
            c.konfigurace.upravPokladnu(udaje, setOf(VarovaniUdaju.EIC_NEODESLANE_TRZBY)),
        )
        val tajne = listOf(EIC, noveEic, stara, nova, ZNACKA, ALIAS_PROD)
        val u = c.udalosti()
        val volby = u.filter { it.substringBefore('|') in typyVolby }
        assertTrue(volby.size >= 4, "$u")
        for (z in volby) {
            assertTrue(detail.matches(z.substringAfter('|')), "detail: $z")
            for (s in tajne) assertFalse(z.contains(s), "$z obsahuje citlivou hodnotu")
        }
        assertTrue(u.all { e -> tajne.none { e.contains(it) } }, "$u")
        val logy = zachyt.zaznamy.joinToString("\n")
        for (s in tajne) assertFalse(logy.contains(s), "log obsahuje citlivou hodnotu")
    }

    /**
     * Chyba v transakci volby, první konfigurace a úpravy (zpráva SQLite nese citlivé hodnoty) → `Chyba(typ)`,
     * rollback, log jen s názvem typu výjimky (bez `e.message`).
     */
    @Test
    fun chybaTransakceLogJenTyp() = sCore { adresar ->
        val zachyt = Zachyt()
        val o = Otevirac(adresar, logger = Logger(StaticConfig(Severity.Verbose, listOf(zachyt))))
        val inst = pripravProdukci(adresar) { it.provoz(z = 1) }
        o.trezor.znacka = Trezor.Nalezeno(inst)
        val c = o.prod()
        c.zapis.zapis {
            c.driver.execute(
                null,
                "CREATE TRIGGER tajny BEFORE INSERT ON udalost " +
                    "WHEN new.detail LIKE 'zmena;%' OR new.detail LIKE 'pole=%' " +
                    "BEGIN SELECT RAISE(ABORT, '$TAJNE'); END",
                0,
            )
        }
        val pred = c.udalosti()
        val volba = assertIs<ZmenaZVysledek.Chyba>(c.zvolZ(c.volba(null), 3, ID_POKL, OdpovediVolby(null, false)))
        val uprava = assertIs<ZmenaZVysledek.Chyba>(
            c.konfigurace.upravPokladnu(UdajePokladny(EIC, 11, "MOBIL-CD67", 2_000), emptySet()),
        )
        assertEquals(1L, c.zDb())
        assertEquals(ID_POKL, c.idPoklDb())
        assertEquals(pred, c.udalosti())
        for (t in listOf(volba.typ, uprava.typ)) assertFalse(t.contains("TAJNE"), t)
        val logy = zachyt.zaznamy.joinToString("\n")
        assertTrue(logy.contains("Volba Z selhala: ${volba.typ}"), logy)
        assertTrue(logy.contains("Úprava pokladny selhala: ${uprava.typ}"), logy)
        assertFalse(logy.contains("TAJNE") || logy.contains(EIC), logy)
        c.zapis.zapis { c.driver.execute(null, "DROP TRIGGER tajny", 0) }
    }

    /** Totéž pro první konfiguraci PLAYGROUND (audit `prvni;z=->0`). */
    @Test
    fun chybaPrvniKonfiguraceLogJenTyp() = sCore { adresar ->
        val zachyt = Zachyt()
        val o = Otevirac(adresar, logger = Logger(StaticConfig(Severity.Verbose, listOf(zachyt))))
        val pg = o.ok(EetEnvironment.PLAYGROUND)
        pg.zapis.zapis {
            pg.driver.execute(
                null,
                "CREATE TRIGGER tajny BEFORE INSERT ON pokladna BEGIN SELECT RAISE(ABORT, '$TAJNE'); END",
                0,
            )
        }
        val ch = pg.konfigurace.zalozPokladnu(
            null,
            UdajePokladny(EIC, 11, "MOBIL-AB23", 2_000),
            0,
            OdpovediOnboardingu(false, RucniVylouceni()),
            emptySet(),
        )
        val typ = assertIs<ZmenaZVysledek.Chyba>(ch).typ
        assertEquals(null, pg.zDb())
        assertTrue(pg.udalosti().none { it.contains("prvni;") }, "audit se vrátil s transakcí")
        val logy = zachyt.zaznamy.joinToString("\n")
        assertTrue(logy.contains("První konfigurace selhala: $typ"), logy)
        assertFalse(logy.contains("TAJNE") || logy.contains(EIC), logy)
        pg.zapis.zapis { pg.driver.execute(null, "DROP TRIGGER tajny", 0) }
    }

    /** `toString` výsledků a volby z běžící instance: bez EIČ, `situace`, instalace a značky. */
    @Test
    fun toStringVysledkuAVolby() = sCore { adresar ->
        val stara = pripravProdukci(adresar) { it.provoz(z = 1) }
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nalezeno(ZNACKA)
        val c = o.prod()
        val r = c.rozhodnutiZarizeni.value!!
        val v = c.volba(r)
        val texty = listOf(
            v.toString(),
            v.token.toString(),
            r.toString(),
            ZmenaZVysledek.VyzadujePotvrzeniUdaju(VarovaniUdaju.entries.toSet(), 3).toString(),
            ZmenaZVysledek.NeverohodnyCas(DuvodNeverohodnehoCasu.PRED_CASEM_FS).toString(),
            ZmenaZVysledek.NeplatneUdaje(listOf("eicPopl")).toString(),
            UdajePokladny(EIC, 11, "MOBIL-AB23", 2_000).copy(eicPopl = "CZ8551015704").toString(),
            c.konfigurace.pokladna().toString(),
        )
        for (t in texty) {
            for (s in listOf(EIC, "CZ8551015704", r.situace, stara, ZNACKA)) {
                assertFalse(t.contains(s), "$t obsahuje citlivou hodnotu")
            }
        }
    }

    private companion object {
        const val ZNACKA = "cizi-znacka-tajna"
        const val TAJNE = "TAJNE CZ00000019 /tajna/cesta"
    }
}
