package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.pokladna.core.DuvodRozhodnuti
import cz.ok3nko.pokladna.core.OdpovediVolby
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.PotvrzeniZarizeni
import cz.ok3nko.pokladna.core.VolbaZVysledek
import cz.ok3nko.pokladna.core.ZmenaZVysledek
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.PROD
import cz.ok3nko.pokladna.core.db.ROK
import cz.ok3nko.pokladna.core.db.h
import cz.ok3nko.pokladna.core.db.odlozCitelnou
import cz.ok3nko.pokladna.core.db.odlozProdukci
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.pol
import cz.ok3nko.pokladna.core.db.prod
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.db.volba
import cz.ok3nko.pokladna.core.db.zDb
import cz.ok3nko.pokladna.core.platform.FakeTrezor
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.prodej.NovaTrzba
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Číselná řada po obnově v PRODUKCI (docs/43 kap. 2.4, 6.2): vždy nové Z bez ohledu na značku, alias a trezor, prodej
 * stojí do volby i po restartu a žádné číslo, které mohl vydat starý telefon, se nevydá znovu – ani po restartu, další
 * změně Z a druhé obnově. Na iOS (balení stub) se přeskočí.
 */
class ObnovaCislaTest {
    private val cizi = "99999999-9999-4999-8999-999999999999"

    /** Stavy trezoru nového telefonu: shodný, prázdný, pozadu, napřed, nedostupný. */
    private val stavyTrezoru: Map<String, (FakeTrezor) -> Unit> = mapOf(
        "trezor shodný" to { t -> t.stavy[PROD] = mutableListOf(StavRady(ROK, 1, 3)) },
        "trezor prázdný" to { _ -> },
        "trezor pozadu" to { t -> t.stavy[PROD] = mutableListOf(StavRady(ROK, 1, 1)) },
        "trezor napřed" to { t -> t.stavy[PROD] = mutableListOf(StavRady(ROK, 1, 50), StavRady(ROK, 5, 2)) },
        "trezor nedostupný" to { t -> t.stavyVysledek = Trezor.Nedostupny(7) },
    )

    private suspend fun prodejStoji(c: PokladnaCore, popis: String) {
        val cisel = c.cisla().size
        assertIs<ProdejVysledek.ZarizeniNeovereno>(c.prodej.prodejHotove(listOf(pol()), h(4_500)), popis)
        assertFalse(c.prodej.rezervujQr(listOf(pol()), h(4_500)) is ProdejVysledek.Ok<*>, "$popis: QR")
        assertEquals(cisel, c.cisla().size, "$popis: zastavený prodej spotřeboval číslo")
    }

    /** Pro danou [znacka] projde všechny stavy trezoru: obnova → restart → volba → prodej → restart → prodej. */
    private fun vzdyNoveZ(znacka: (FakeTrezor, StaryTelefon) -> Unit) = sCore { a ->
        val stary = staryTelefon(a) ?: return@sCore
        for ((popis, nastav) in stavyTrezoru) {
            val o = novyTelefonProdukce(stary.hodiny.cas)
            try {
                nastav(o.trezor)
                znacka(o.trezor, stary)
                var c = o.obnovAOtevri(stary.zip)
                val r = assertNotNull(c.rozhodnutiZarizeni.value, popis)
                assertEquals(DuvodRozhodnuti.OBNOVA, r.duvod, popis)
                prodejStoji(c, popis)
                // „původní telefon“ po obnově neexistuje a nic nezmění
                assertFalse(r.puvodniTelefonPovolen)
                assertFalse(c.potvrdPuvodniTelefon(r) is PotvrzeniZarizeni.Potvrzeno, popis)
                c.zavri()
                c = o.prod()
                prodejStoji(c, "$popis po restartu")
                val v = c.volba()
                assertFalse(1 in v.volnaZ, popis)
                assertEquals(
                    ZmenaZVysledek.ZNeniVolne,
                    c.zvolZ(v, 1, "MOBIL-1", OdpovediVolby(null, true)),
                    "$popis: staré Z jde zvolit",
                )
                prodejStoji(c, "$popis po odmítnuté volbě")
                val z = c.zvolPoObnove(popis)
                assertTrue(z != 1)
                val prvni = c.prodejPoPotvrzeni(popis)
                c.zavri()
                c = o.prod()
                assertNull(c.rozhodnutiZarizeni.value, "$popis: po restartu se znovu ptá")
                val druhe = c.prodejPoPotvrzeni("$popis po restartu")
                assertEquals(listOf("27${z}0000001", "27${z}0000002"), listOf(prvni, druhe), popis)
                assertEquals(stary.cisla + prvni + druhe, c.cisla(), popis)
                c.zavri()
            } finally {
                platforma.smaz(o.adresar)
            }
        }
    }

    @Test
    fun noveZPriShodneZnacce() = vzdyNoveZ { t, s ->
        t.znacka = Trezor.Nalezeno(s.instalace)
        t.aliasy[s.alias] = Trezor.Nalezeno(true)
    }

    @Test
    fun noveZPriCiziZnacce() = vzdyNoveZ { t, _ -> t.znacka = Trezor.Nalezeno(cizi) }

    @Test
    fun noveZBezZnackyAAliasu() = vzdyNoveZ { _, _ -> }

    @Test
    fun noveZBezZnackySAliasem() = vzdyNoveZ { t, s -> t.aliasy[s.alias] = Trezor.Nalezeno(true) }

    @Test
    fun noveZPriNedostupneZnacce() = vzdyNoveZ { t, _ -> t.znacka = Trezor.Nedostupny(7) }

    /** Volba načtená před restartem neplatí; otevření bez volby nic nezmění. */
    @Test
    fun volbaPredRestartemNeplati() = sCore { a ->
        val stary = staryTelefon(a) ?: return@sCore
        val o = novyTelefonProdukce(stary.hodiny.cas)
        try {
            var c = o.obnovAOtevri(stary.zip)
            val stara = c.volba()
            val r = c.rozhodnutiZarizeni.value!!
            c.zavri()
            c = o.prod()
            assertEquals(
                ZmenaZVysledek.Neaktualni,
                c.zvolZ(stara, stara.volnaZ.first(), "MOBIL-X", OdpovediVolby(null, true)),
            )
            assertEquals(VolbaZVysledek.Neaktualni, c.nactiVolbuZ(r))
            assertEquals(1L, c.zDb())
            prodejStoji(c, "stará volba")
            c.zavri()
        } finally {
            platforma.smaz(o.adresar)
        }
    }

    /**
     * Pád mezi zápisem nového Z a zápisem značky (značka nejde zapsat): prodej stojí, po restartu se pokladna dostane
     * k prodeji a číslo se neopakuje.
     */
    @Test
    fun znackaSeNezapisePoVolbe() = sCore { a ->
        val stary = staryTelefon(a) ?: return@sCore
        for (puvodni in listOf(stary.instalace, null)) {
            val o = novyTelefonProdukce(stary.hodiny.cas)
            try {
                o.trezor.stavy[PROD] = mutableListOf(StavRady(ROK, 1, 3))
                if (puvodni != null) o.trezor.znacka = Trezor.Nalezeno(puvodni)
                o.trezor.zapisUspeje = false
                var c = o.obnovAOtevri(stary.zip)
                val z = c.zvolPoObnove("značka")
                assertIs<ProdejVysledek.ZarizeniNeovereno>(c.prodej.prodejHotove(listOf(pol()), h(4_500)))
                c.zavri()
                o.trezor.zapisUspeje = true
                c = o.prod()
                val r = c.rozhodnutiZarizeni.value
                if (r != null) {
                    val v = c.volba(r)
                    assertFalse(1 in v.volnaZ || z in v.volnaZ, "nabízí se už použité Z: ${v.volnaZ}")
                    val zm = c.zvolZ(v, v.volnaZ.first(), "MOBIL-Y", OdpovediVolby(false, true))
                    assertEquals(ZmenaZVysledek.Zmeneno(true), zm)
                }
                val cislo = c.prodejPoPotvrzeni("po restartu bez značky")
                assertFalse(cislo in stary.cisla)
                c.zavri()
            } finally {
                platforma.smaz(o.adresar)
            }
        }
    }

    /** Odložená DB v novém telefonu: její Z se nenabídne, nečitelná znamená neúplnou volbu; soubor se nezmění. */
    @Test
    fun odlozenaDbVNovemTelefonu() = sCore { a ->
        val stary = staryTelefon(a) ?: return@sCore
        for (citelna in listOf(true, false)) {
            val o = novyTelefonProdukce(stary.hodiny.cas)
            try {
                val nazev = if (citelna) {
                    odlozCitelnou(o.adresar, 1_700_000_000) { t ->
                        t.pokladna(4)
                        t.trzba(porad = t.cislo(z = 4))
                    }.nazev
                } else {
                    odlozProdukci(o.adresar)
                }
                val pred = platforma.cti("${o.adresar}/$nazev")
                val c = o.obnovAOtevri(stary.zip)
                val v = c.volba()
                assertFalse(1 in v.volnaZ)
                assertEquals(citelna, v.uplne, "${v.neuplnost}")
                if (citelna) assertFalse(4 in v.volnaZ, "Z odložené DB")
                c.zvolPoObnove("odložená DB")
                assertFalse(c.prodejPoPotvrzeni("odložená DB") in stary.cisla)
                c.zavri()
                assertContentEquals(pred, platforma.cti("${o.adresar}/$nazev"))
            } finally {
                platforma.smaz(o.adresar)
            }
        }
    }

    // --- Z známá jen z trezoru starého telefonu (dřívější DB se na něm ztratila) ---

    private suspend fun staryPoZtrateDb(a: String) =
        staryTelefon(a, stavy = listOf(StavRady(ROK, 2, 5)), provoz = { assertFalse(2 in volba(null).volnaZ) })

    /** První volba po obnově Z z manifestu (`trezor=`) nenabídne. */
    @Test
    fun zZTrezoruStarehoTelefonuSeNenabidne() = sCore { a ->
        val stary = staryPoZtrateDb(a) ?: return@sCore
        val o = novyTelefonProdukce(stary.hodiny.cas)
        try {
            val c = o.obnovAOtevri(stary.zip)
            val v = c.volba()
            assertEquals((3..9).toList(), v.volnaZ)
            assertEquals(ZmenaZVysledek.ZNeniVolne, c.zvolZ(v, 2, "MOBIL-2", OdpovediVolby(null, true)))
            c.zavri()
        } finally {
            platforma.smaz(o.adresar)
        }
    }

    /** Pozdější změna Z v nastavení (bez rozhodnutí) nesmí nabídnout Z, jehož čísla už starý telefon vydal. */
    @Test
    fun pozdejsiZmenaZNenabidneZZeZalohy() = sCore { a ->
        val stary = staryPoZtrateDb(a) ?: return@sCore
        val o = novyTelefonProdukce(stary.hodiny.cas)
        try {
            var c = o.obnovAOtevri(stary.zip)
            c.zvolPoObnove("první volba") { 3 }
            c.prodejPoPotvrzeni("první volba")
            c.zavri()
            c = o.prod()
            val v = c.volba(null)
            // důkaz dopadu: pokud volba Z = 2 pustí, prodej vydá číslo, které už starý telefon použil
            if (c.zvolZ(v, 2, "MOBIL-2", OdpovediVolby(null, false)) is ZmenaZVysledek.Zmeneno) {
                val cislo = c.prodejPoPotvrzeni("druhá volba")
                assertFalse(cislo in (1..5).map { "272000000$it" }, "číslo $cislo vydané podruhé")
            }
            assertFalse(2 in v.volnaZ, "Z = 2 už vydalo 2720000001 až 2720000005, volná ${v.volnaZ}")
            c.zavri()
        } finally {
            platforma.smaz(o.adresar)
        }
    }

    /** Druhá obnova (záloha z obnoveného telefonu na třetí telefon): vyloučená Z se nesmí zapomenout. */
    @Test
    fun druhaObnovaNezapomeneVyloucenaZ() = sCore { a ->
        val stary = staryPoZtrateDb(a) ?: return@sCore
        val o = novyTelefonProdukce(stary.hodiny.cas)
        val treti = novyTelefonProdukce(stary.hodiny.cas + 600)
        try {
            var c = o.obnovAOtevri(stary.zip)
            c.zvolPoObnove("druhý telefon") { 3 }
            val druhe = c.prodejPoPotvrzeni("druhý telefon")
            o.hodiny.posun(300)
            val zip = assertNotNull(c.vytvorNeboNull()).bajty
            c.zavri()
            c = treti.obnovAOtevri(zip)
            val v = c.volba()
            assertTrue(1 !in v.volnaZ && 3 !in v.volnaZ, "${v.volnaZ}")
            c.zvolPoObnove("třetí telefon") { it.last() }
            val posledni = c.prodejPoPotvrzeni("třetí telefon")
            assertFalse(posledni in stary.cisla + druhe)
            assertEquals(c.cisla().size, c.cisla().toSet().size)
            c.zavri()
            assertFalse(2 in v.volnaZ, "Z = 2 ze ztracené DB prvního telefonu se po druhé obnově nabízí: ${v.volnaZ}")
        } finally {
            platforma.smaz(o.adresar)
            platforma.smaz(treti.adresar)
        }
    }

    /** Trezor starého telefonu při záloze nešel přečíst: jeho Z neznáme, volba po obnově musí být neúplná. */
    @Test
    fun nedostupnyTrezorPriZalozeDavaNeuplnouVolbu() = sCore { a ->
        val stary = staryTelefon(a, trezorPriZaloze = { it.stavyVysledek = Trezor.Nedostupny(7) }) ?: return@sCore
        val o = novyTelefonProdukce(stary.hodiny.cas)
        try {
            val c = o.obnovAOtevri(stary.zip)
            val v = c.volba()
            val z = v.volnaZ.first()
            assertEquals(
                ZmenaZVysledek.VyzadujePotvrzeni,
                c.zvolZ(v, z, "MOBIL-N", OdpovediVolby(null, false)),
                "Z starého telefonu nejsou známá, a přesto se volba hlásí jako úplná (${v.uplne})",
            )
            c.zavri()
        } finally {
            platforma.smaz(o.adresar)
        }
    }

    /**
     * Hodiny nového telefonu napřed o [posunLet] při volbě Z, pak se opraví na skutečný rok: čísla letošního roku,
     * která vydal starý telefon, se nesmí opakovat.
     */
    private fun opravaHodinPoVolbe(posunLet: Int) = sCore { a ->
        val stary = staryPoZtrateDb(a) ?: return@sCore
        val vydana = stary.cisla + (1..5).map { "272000000$it" }
        val o = novyTelefonProdukce(stary.hodiny.cas + posunLet * 366 * 86_400L)
        try {
            var c = o.obnovAOtevri(stary.zip)
            val z = c.zvolPoObnove("hodiny +$posunLet") { it.first() }
            val napred = c.prodejPoPotvrzeni("hodiny +$posunLet")
            c.zavri()
            o.hodiny.cas = stary.hodiny.cas + 600
            c = o.prod()
            // Z zvolené při hodinách napřed může být v opraveném roce vydané starým telefonem: řada se nezaloží
            // (RestartRady) a prodejce zvolí Z znovu; jinak prodej běží rovnou
            var prvni = c.prodej.prodejHotove(listOf(pol()), h(4_500))
            var pokusu = 0
            while (prvni is ProdejVysledek.NeverohodnyCas && pokusu++ < 3) {
                c.prodej.potvrdCasTelefonu(assertNotNull(prvni.potvrzeni, "čas nejde potvrdit"))
                prvni = c.prodej.prodejHotove(listOf(pol()), h(4_500))
            }
            val uz = mutableListOf<String>()
            if (prvni is ProdejVysledek.RestartRady) {
                // RESTART_RADY: rozhodnutí o zařízení (nebo ruční volba, není-li)
                val v = c.volba(c.rozhodnutiZarizeni.value)
                val nove = v.volnaZ.first()
                var zm = c.zvolZ(v, nove, "MOBIL-NEW$nove", OdpovediVolby(null, false))
                if (zm is ZmenaZVysledek.VyzadujePotvrzeni) {
                    zm = c.zvolZ(v, nove, "MOBIL-NEW$nove", OdpovediVolby(null, true))
                }
                assertIs<ZmenaZVysledek.Zmeneno>(zm, "druhá volba: $zm")
            } else {
                uz += assertIs<ProdejVysledek.Ok<NovaTrzba>>(prvni, "opravené hodiny: $prvni").hodnota.poradCis
            }
            val opravene = uz + List(2) { c.prodejPoPotvrzeni("opravené hodiny") }
            assertTrue(opravene.all { it.startsWith("27") }, "$opravene")
            assertEquals(emptyList(), (opravene + napred).filter { it in vydana }, "číslo vydané podruhé")
            c.zavri()
        } finally {
            platforma.smaz(o.adresar)
        }
    }

    @Test
    fun hodinyNapredORokPriVolbe() = opravaHodinPoVolbe(1)

    @Test
    fun hodinyNapredODvaRokyPriVolbe() = opravaHodinPoVolbe(2)

    /** Záloha bez jediného prodeje jde obnovit a po volbě znovu (evidence je prázdná); volba se pokaždé opakuje. */
    @Test
    fun dveObnovyZalohyBezTrzeb() = sCore { a ->
        val stary = staryTelefon(a, prodeju = 0) ?: return@sCore
        val o = novyTelefonProdukce(stary.hodiny.cas)
        try {
            o.obnovAOtevri(stary.zip).let { c ->
                c.zvolPoObnove("první")
                c.zavri()
            }
            val c = o.obnovAOtevri(stary.zip)
            prodejStoji(c, "druhá obnova")
            val z = c.zvolPoObnove("druhá")
            assertEquals("27${z}0000001", c.prodejPoPotvrzeni("druhá"))
            c.zavri()
        } finally {
            platforma.smaz(o.adresar)
        }
    }

    /** Otevřená QR rezervace ze zálohy: číslo propadne, nejde zaplatit ani vydat znovu. */
    @Test
    fun qrRezervaceZeZalohy() = sCore { a ->
        var porad = ""
        val stary = staryTelefon(a, prodeju = 1, provoz = {
            porad = (prodej.rezervujQr(listOf(pol()), h(4_500)) as ProdejVysledek.Ok).hodnota.poradCis
        }) ?: return@sCore
        val o: Otevirac = novyTelefonProdukce(stary.hodiny.cas)
        try {
            val c = o.obnovAOtevri(stary.zip)
            assertFalse(c.prodej.zaplacenoQr(porad, h(4_500), h(0)) is ProdejVysledek.Ok<*>)
            c.zvolPoObnove("QR")
            assertFalse(c.prodej.zaplacenoQr(porad, h(4_500), h(0)) is ProdejVysledek.Ok<*>)
            assertFalse(c.prodejPoPotvrzeni("QR") in stary.cisla)
            assertTrue(c.prodej.rezervujQr(listOf(pol()), h(4_500)) is ProdejVysledek.Ok<*>, "nová QR platba")
            assertEquals(c.cisla().size, c.cisla().toSet().size)
            c.zavri()
        } finally {
            platforma.smaz(o.adresar)
        }
    }
}
