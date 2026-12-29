package cz.ok3nko.pokladna.core.nastaveni

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.db.BranaDb
import cz.ok3nko.pokladna.core.db.Odkladani
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.db.TestDb
import cz.ok3nko.pokladna.core.db.ZapisDb
import cz.ok3nko.pokladna.core.db.otevriDb
import cz.ok3nko.pokladna.core.db.parametry
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.konfigurace.ChybaUctu
import cz.ok3nko.pokladna.core.konfigurace.VarovaniUctu
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.NovaPolozka
import cz.ok3nko.pokladna.core.prodej.ChybaVstupu
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.prodej.ValidaceProdeje
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Údaje prodejce a okamžitá platba QR nad DB (docs/34 kap. 3.2). */
class NastaveniPokladnyDbTest {
    private val uklid = mutableListOf<() -> Unit>()

    @AfterTest
    fun zavri() {
        uklid.asReversed().forEach { it() }
        uklid.clear()
    }

    /** U+200E (kategorie Cf) bez neviditelného znaku ve zdroji. */
    private val lrm = 0x200E.toChar()

    private class Prostredi(val t: TestDb, val brana: BranaDb, val n: NastaveniPokladnyDb)

    private fun otevri(rezim: RezimDb = RezimDb.PLNY): Prostredi {
        val adresar = platforma.novyAdresar()
        val d = otevriDb(platforma.tovarna(adresar), parametry(EetEnvironment.PLAYGROUND))
        uklid += {
            d.close()
            platforma.smaz(adresar)
        }
        val t = TestDb(d, EetEnvironment.PLAYGROUND)
        val brana = BranaDb(Odkladani(platforma.uloziste(adresar).upravy, parametry().soubor, { 0 }))
        val zapis = ZapisDb(d, t.db, { }, brana)
        return Prostredi(t, brana, NastaveniPokladnyDb(zapis, t.db, brana, rezim, { t.cas }))
    }

    private fun udaje(
        jmeno: String = "Jan Novák",
        ico: String? = null,
        adresa: String = "Náměstí 1, Praha",
        provozovna: String? = null,
        paticka: String? = null,
        popis: String? = null,
        iban: String? = null,
        zprava: String? = null,
    ) = UdajeProdejce(jmeno, ico, adresa, provozovna, paticka, popis, iban, zprava)

    private fun chyby(r: VysledekProdejce) = assertIs<VysledekProdejce.NeplatneUdaje>(r, "$r").chyby

    private fun ulozeno(r: VysledekProdejce) = assertIs<VysledekProdejce.Ulozeno>(r, "$r")

    private suspend fun Prostredi.nactene() = assertIs<ProdejVysledek.Ok<UdajeProdejce?>>(n.prodejce()).hodnota

    @Test
    fun beziProdejceJeOkNull() = runTest {
        assertNull(otevri().nactene())
    }

    @Test
    fun ulozeniACteniVsechPoli() = runTest {
        val o = otevri()
        val vstup = udaje(
            "Jan Novák",
            "12345679",
            "Náměstí 1, Praha",
            "Stánek 7",
            "Děkujeme",
            "Zboží",
            "CZ6508000000192000145399",
            "Děkujeme za nákup!",
        )
        val u = ulozeno(o.n.ulozProdejce(vstup)).udaje
        val ocekavane = vstup.copy(qrZprava = "DEKUJEME ZA NAKUP")
        assertEquals(ocekavane, u)
        assertEquals(ocekavane, o.nactene())
    }

    @Test
    fun normalizaceOrezuAPrazdnychVolitelnych() = runTest {
        val o = otevri()
        val u = ulozeno(
            o.n.ulozProdejce(udaje("  Jan  ", " 1234 5679 ", " Adresa ", "   ", "", "\t", "  ", "!!!")),
        ).udaje
        assertEquals(udaje("Jan", "12345679", "Adresa"), u)
        assertEquals(u, o.nactene())
    }

    @Test
    fun ceskeCisloUctuSeUlozeJakoIban() = runTest {
        val o = otevri()
        assertEquals(
            "CZ6508000000192000145399",
            ulozeno(o.n.ulozProdejce(udaje(iban = "19-2000145399/0800"))).udaje.iban,
        )
        assertEquals(
            "CZ6907101781240000004159",
            ulozeno(o.n.ulozProdejce(udaje(iban = "178124-4159/0710"))).udaje.iban,
        )
        assertEquals("CZ6907101781240000004159", o.nactene()?.iban)
    }

    @Test
    fun varovaniVnitrnihoMod11SeUloziAVrati() = runTest {
        val o = otevri()
        // mod 97 platný, číslo účtu 124 neprojde vnitřní kontrolou mod 11 → jen varování, účet se uloží
        val r = ulozeno(o.n.ulozProdejce(udaje(iban = "CZ1108000000000000000124")))
        assertEquals(setOf(VarovaniUctu.VNITRNI_MOD11), r.varovaniUctu)
        assertEquals("CZ1108000000000000000124", o.nactene()?.iban)
        assertEquals(emptySet(), ulozeno(o.n.ulozProdejce(udaje(iban = "19-2000145399/0800"))).varovaniUctu)
    }

    @Test
    fun prepisAZruseniUctu() = runTest {
        val o = otevri()
        o.n.ulozProdejce(udaje(jmeno = "První", iban = "19-2000145399/0800"))
        o.n.ulozProdejce(udaje(jmeno = "Druhý", iban = "19-2000145399/0800"))
        assertEquals(1L, o.t.pocet("prodejce"))
        assertEquals("Druhý", o.nactene()?.jmeno)
        ulozeno(o.n.ulozProdejce(udaje(jmeno = "Druhý", iban = "  ")))
        assertNull(o.nactene()?.iban)
    }

    @Test
    fun povinnaPoleACitelneChyby() = runTest {
        val o = otevri()
        assertEquals(
            mapOf(PoleProdejce.JMENO to ChybaPoleProdejce.Povinne, PoleProdejce.ADRESA to ChybaPoleProdejce.Povinne),
            chyby(o.n.ulozProdejce(udaje(jmeno = "  ", adresa = ""))),
        )
        assertNull(o.nactene())
    }

    @Test
    fun hraniceDelek() = runTest {
        val o = otevri()
        fun s(n: Int) = "x".repeat(n)
        ulozeno(o.n.ulozProdejce(udaje(s(100), null, s(200), s(100), s(200), s(100))))
        val c = chyby(o.n.ulozProdejce(udaje(s(101), null, s(201), s(101), s(201), s(101))))
        assertEquals(
            mapOf(
                PoleProdejce.JMENO to ChybaPoleProdejce.Delka(100),
                PoleProdejce.ADRESA to ChybaPoleProdejce.Delka(200),
                PoleProdejce.PROVOZOVNA to ChybaPoleProdejce.Delka(100),
                PoleProdejce.TEXT_PATICKA to ChybaPoleProdejce.Delka(200),
                PoleProdejce.VYCHOZI_POPIS to ChybaPoleProdejce.Delka(100),
            ),
            c,
        )
    }

    @Test
    fun emojiSeRaditaJakoJedenZnak() = runTest {
        val o = otevri()
        val emoji = "😀" // U+1F600, dvě jednotky UTF-16
        ulozeno(o.n.ulozProdejce(udaje(jmeno = emoji.repeat(100))))
        assertEquals(emoji.repeat(100), o.nactene()?.jmeno)
        assertEquals(
            mapOf(PoleProdejce.JMENO to ChybaPoleProdejce.Delka(100)),
            chyby(o.n.ulozProdejce(udaje(jmeno = emoji.repeat(101)))),
        )
    }

    /** Výchozí popis je návrh popisu sortimentu: uložený musí projít i kontrolou při vydání účtenky (oponent S1). */
    @Test
    fun vychoziPopisJakoNazevPolozky() = runTest {
        val o = otevri()
        val emoji = "😀"
        val popis = ulozeno(o.n.ulozProdejce(udaje(popis = emoji.repeat(50)))).udaje.vychoziPopis
        assertEquals(emoji.repeat(50), ValidaceProdeje.ocistiPopis(checkNotNull(popis)))
        assertEquals(
            mapOf(PoleProdejce.VYCHOZI_POPIS to ChybaPoleProdejce.Delka(100)),
            chyby(o.n.ulozProdejce(udaje(popis = emoji.repeat(51)))),
        )
    }

    /** Výchozí popis je název naťukané částky: uložený musí projít validací položek, jinak neprojde žádná platba. */
    @Test
    fun ulozenyVychoziPopisProjdeValidaciProdeje() = runTest {
        val o = otevri()
        val nbsp = Char(0xA0)
        val spropitneNfd = "Spropitne" + Char(0x301)
        val pravidla = ValidaceProdeje.PravidlaDoplnku(zaokrouhleni = true, spropitne = true, maxSpropitne = null)
        val vyhrazene = listOf("Zaokrouhlení", "Spropitné", "  Spropitné ", "${nbsp}Zaokrouhlení$nbsp")
        val podobne = listOf("spropitné", "ZAOKROUHLENÍ", spropitneNfd, "Spropitné pro kuchaře")
        val ulozene = mutableListOf<String>()
        for (vstup in vyhrazene + podobne) {
            val r = o.n.ulozProdejce(udaje(popis = vstup))
            val popis = (r as? VysledekProdejce.Ulozeno)?.udaje?.vychoziPopis ?: continue
            ulozene += popis
            val p = NovaPolozka(popis, 1000, Halere(1000), Halere(1000))
            val validace = ValidaceProdeje.polozky(listOf(p), 1000, null, pravidla)
            assertFalse(validace is ValidaceProdeje.Vysledek.Chyba, popis)
        }
        assertEquals(podobne, ulozene)
    }

    @Test
    fun vyhrazenyVychoziPopisSeOdmitneANicSeNezapise() = runTest {
        val o = otevri()
        val nbsp = Char(0xA0)
        for (popis in listOf("Zaokrouhlení", "Spropitné", "  Spropitné \t", "${nbsp}Zaokrouhlení$nbsp")) {
            assertEquals(
                mapOf(PoleProdejce.VYCHOZI_POPIS to ChybaPoleProdejce.VyhrazenyNazev),
                chyby(o.n.ulozProdejce(udaje(popis = popis))),
                popis,
            )
        }
        assertEquals(0L, o.t.pocet("prodejce"))
    }

    @Test
    fun podobneVychoziPopisyProjdou() = runTest {
        val o = otevri()
        val nfd = "Spropitne" + Char(0x301)
        for (popis in listOf("spropitné", "ZAOKROUHLENÍ", nfd, "Spropitné pro kuchaře", "Zaokrouhleni")) {
            assertEquals(popis, ulozeno(o.n.ulozProdejce(udaje(popis = popis))).udaje.vychoziPopis)
            assertEquals(popis, o.nactene()?.vychoziPopis)
        }
    }

    /** Hodnota ze starší verze nebo obnovené zálohy: nečte se a další uložení formuláře ji přepíše. */
    @Test
    fun drivUlozenyVyhrazenyPopisSeNacteJakoNullAUlozeniHoSmaze() = runTest {
        val o = otevri()
        val ocekavane = udaje(
            ico = "12345679",
            provozovna = "Stánek 7",
            paticka = "Děkujeme",
            iban = "CZ6508000000192000145399",
            zprava = "DIKY",
        )
        fun ulozenyPopis() = o.t.db.konfiguraceQueries.udajeProdejce().executeAsOne().vychozi_popis
        for (popis in listOf("Spropitné", "Zaokrouhlení")) {
            with(ocekavane) {
                o.t.db.konfiguraceQueries.ulozitProdejce(
                    jmeno, ico, adresa, provozovna, textPaticka, popis, iban, qrZprava, 1,
                )
            }
            val nactene = checkNotNull(o.nactene())
            assertEquals(ocekavane, nactene, popis)
            assertEquals(popis, ulozenyPopis())

            ulozeno(o.n.ulozProdejce(nactene))
            assertNull(ulozenyPopis())
        }
    }

    @Test
    fun zakazaneZnaky() = runTest {
        val o = otevri()
        val vstup =
            udaje(jmeno = "Jan\nNovák", adresa = "Ulice ${lrm}1", provozovna = "a b", paticka = "\uD83D")
        val r = chyby(o.n.ulozProdejce(vstup))
        assertEquals(ChybaPoleProdejce.ZakazaneZnaky, r[PoleProdejce.JMENO])
        assertEquals(ChybaPoleProdejce.ZakazaneZnaky, r[PoleProdejce.ADRESA])
        assertEquals(ChybaPoleProdejce.ZakazaneZnaky, r[PoleProdejce.PROVOZOVNA])
        assertEquals(ChybaPoleProdejce.ZakazaneZnaky, r[PoleProdejce.TEXT_PATICKA])
    }

    @Test
    fun formatIcaAChybaUctuSeSbiraNaraz() = runTest {
        val o = otevri()
        val r = chyby(
            o.n.ulozProdejce(udaje(jmeno = "", ico = "1234567", iban = "CZ6608000000192000145399")),
        )
        assertEquals(ChybaPoleProdejce.Povinne, r[PoleProdejce.JMENO])
        assertEquals(ChybaPoleProdejce.Format, r[PoleProdejce.ICO])
        assertEquals(ChybaPoleProdejce.Ucet(ChybaUctu.IBAN_KONTROLNI_SOUCET), r[PoleProdejce.IBAN])
        assertEquals(3, r.size)
        assertEquals(ChybaPoleProdejce.Format, chyby(o.n.ulozProdejce(udaje(ico = "1234567a")))[PoleProdejce.ICO])
        assertEquals(ChybaPoleProdejce.Format, chyby(o.n.ulozProdejce(udaje(ico = "123456789")))[PoleProdejce.ICO])
    }

    /** Zbytek 0 dává kontrolní číslici 1, zbytek 1 číslici 0 (ručně spočítané vektory, váhy 8 až 2). */
    @Test
    fun icoSKontrolniCislici() = runTest {
        val o = otevri()
        // 12345679: součet 112, zbytek 2 → 9; 10000101: součet 11, zbytek 0 → 1; 00000060: součet 12, zbytek 1 → 0
        for (ico in listOf("12345679", "10000101", "00000060")) {
            assertEquals(ico, ulozeno(o.n.ulozProdejce(udaje(ico = ico))).udaje.ico, ico)
        }
        for (ico in listOf("12345678", "10000100", "10000102", "00000061", "00000069")) {
            assertEquals(
                mapOf(PoleProdejce.ICO to ChybaPoleProdejce.KontrolniCislice),
                chyby(o.n.ulozProdejce(udaje(ico = ico))),
                ico,
            )
        }
        // prázdné IČO core přijímá (povinnost hlídá formulář)
        for (ico in listOf(null, "", "   ")) assertNull(ulozeno(o.n.ulozProdejce(udaje(ico = ico))).udaje.ico)
    }

    /** Aktualizace aplikace: IČO uložené před kontrolní číslicí se načte, ale bez opravy nejde nic uložit. */
    @Test
    fun drivUlozeneNeplatneIcoSeNacteAUlozeniVyzadujeOpravu() = runTest {
        val o = otevri()
        o.t.sql(
            "INSERT INTO prodejce (id, jmeno, ico, adresa, zmeneno) " +
                "VALUES (1, 'Jan Novák', '12345678', 'Náměstí 1, Praha', 1)",
        )
        val stare = checkNotNull(o.nactene())
        assertEquals("12345678", stare.ico)
        val pred = o.t.tabulka("prodejce")

        val sUctem = stare.copy(iban = "19-2000145399/0800")
        assertEquals(
            mapOf(PoleProdejce.ICO to ChybaPoleProdejce.KontrolniCislice),
            chyby(o.n.ulozProdejce(sUctem)),
        )
        assertEquals(pred, o.t.tabulka("prodejce"))

        assertEquals("12345679", ulozeno(o.n.ulozProdejce(sUctem.copy(ico = "12345679"))).udaje.ico)
    }

    @Test
    fun toStringNeprozradiHodnoty() = runTest {
        val o = otevri()
        val vstup = udaje(ico = "12345679", iban = "19-2000145399/0800")
        val s = vstup.toString()
        assertEquals("UdajeProdejce(vyplneno=[jmeno, ico, adresa, iban])", s)
        val u = ulozeno(o.n.ulozProdejce(vstup))
        for (text in listOf(s, u.toString())) {
            for (hodnota in listOf("Novák", "Náměstí", "CZ65", "1234")) assertFalse(text.contains(hodnota), text)
        }
    }

    @Test
    fun okamzitaVychoziTrueAPrepinani() = runTest {
        val o = otevri()
        assertTrue(o.n.qrOkamzita())
        assertEquals(ProdejVysledek.Ok(Unit), o.n.nastavQrOkamzita(false))
        assertFalse(o.n.qrOkamzita())
        assertEquals(ProdejVysledek.Ok(Unit), o.n.nastavQrOkamzita(true))
        assertTrue(o.n.qrOkamzita())
    }

    @Test
    fun jenOvereniNicNemeni() = runTest {
        val o = otevri(RezimDb.JEN_OVERENI)
        assertEquals(VysledekProdejce.JenOvereni, o.n.ulozProdejce(udaje()))
        assertEquals(ProdejVysledek.JenOvereni, o.n.nastavQrOkamzita(false))
        assertEquals(0L, o.t.pocet("prodejce"))
        assertEquals(0L, o.t.pocet("nastaveni"))
    }

    @Test
    fun zavrenaDbVraciDbNedostupna() = runTest {
        val o = otevri()
        o.n.nastavQrOkamzita(false)
        o.brana.zavri()
        val zavrena = ZdraviDb.ZAVRENA
        assertEquals(VysledekProdejce.DbNedostupna(zavrena), o.n.ulozProdejce(udaje()))
        assertEquals(ProdejVysledek.DbNedostupna(zavrena), o.n.prodejce())
        assertEquals(ProdejVysledek.DbNedostupna(zavrena), o.n.nastavQrOkamzita(true))
        assertTrue(o.n.qrOkamzita())
        assertEquals(NastaveniVratky.VYCHOZI, o.n.limitVratkyBezDokladu())
        assertEquals(ProdejVysledek.DbNedostupna(zavrena), o.n.nastavLimitVratkyBezDokladu(Halere(200_000L)))
    }

    /** docs/52 kap. 4.6a: volba displeje je výchozí vypnutá, přežije zápis, cizí hodnota = vypnuto. */
    @Test
    fun nezhasinatDisplejVychoziAUlozeni() = runTest {
        val o = otevri()
        assertFalse(o.n.nezhasinatDisplej())
        assertEquals(ProdejVysledek.Ok(Unit), o.n.nastavNezhasinatDisplej(true))
        assertTrue(o.n.nezhasinatDisplej())
        assertEquals(ProdejVysledek.Ok(Unit), o.n.nastavNezhasinatDisplej(false))
        assertFalse(o.n.nezhasinatDisplej())
        assertEquals(1L, o.t.pocet("nastaveni", "klic = 'displej.nezhasinat'"))
        o.t.sql("INSERT OR REPLACE INTO nastaveni (klic, hodnota) VALUES ('displej.nezhasinat', 'ano')")
        assertFalse(o.n.nezhasinatDisplej())
    }

    @Test
    fun nezhasinatDisplejJenOvereniAZavrenaDb() = runTest {
        val jen = otevri(RezimDb.JEN_OVERENI)
        assertEquals(ProdejVysledek.JenOvereni, jen.n.nastavNezhasinatDisplej(true))
        assertEquals(0L, jen.t.pocet("nastaveni"))
        val o = otevri()
        o.n.nastavNezhasinatDisplej(true)
        o.brana.zavri()
        assertFalse(o.n.nezhasinatDisplej())
        assertEquals(ProdejVysledek.DbNedostupna(ZdraviDb.ZAVRENA), o.n.nastavNezhasinatDisplej(false))
    }

    @Test
    fun limitVratkyVychoziAUlozeni() = runTest {
        val o = otevri()
        assertEquals(Halere(100_000L), o.n.limitVratkyBezDokladu())
        assertEquals(ProdejVysledek.Ok(Unit), o.n.nastavLimitVratkyBezDokladu(Halere(250_000L)))
        assertEquals(Halere(250_000L), o.n.limitVratkyBezDokladu())
        assertEquals(ProdejVysledek.Ok(Unit), o.n.nastavLimitVratkyBezDokladu(NastaveniVratky.MIN))
        assertEquals(NastaveniVratky.MIN, o.n.limitVratkyBezDokladu())
        assertEquals(ProdejVysledek.Ok(Unit), o.n.nastavLimitVratkyBezDokladu(NastaveniVratky.MAX))
        assertEquals(NastaveniVratky.MAX, o.n.limitVratkyBezDokladu())
        assertEquals(1L, o.t.pocet("nastaveni", "klic = 'vratka.limit_bez_dokladu'"))
    }

    @Test
    fun limitVratkyMimoRozsahAHalereSeNezapisi() = runTest {
        val o = otevri()
        o.n.nastavLimitVratkyBezDokladu(Halere(300_000L))
        for (h in listOf(0L, 99L, 150L, 100_050L, 100_000_100L, -100L, Long.MAX_VALUE)) {
            assertEquals(
                ProdejVysledek.NeplatnyVstup(ChybaVstupu.CastkaMimoRozsah),
                o.n.nastavLimitVratkyBezDokladu(Halere(h)),
                "halere=$h",
            )
        }
        assertEquals(Halere(300_000L), o.n.limitVratkyBezDokladu())
    }

    @Test
    fun limitVratkyPoskozenaHodnotaDavaVychozi() = runTest {
        val o = otevri()
        for (h in listOf("abc", "", "-100", "150", "0", "999999999999", "1e5")) {
            o.t.sql("INSERT OR REPLACE INTO nastaveni (klic, hodnota) VALUES ('vratka.limit_bez_dokladu', '$h')")
            assertEquals(NastaveniVratky.VYCHOZI, o.n.limitVratkyBezDokladu(), "hodnota=$h")
        }
    }

    @Test
    fun limitVratkyJenOvereni() = runTest {
        val o = otevri(RezimDb.JEN_OVERENI)
        assertEquals(ProdejVysledek.JenOvereni, o.n.nastavLimitVratkyBezDokladu(Halere(200_000L)))
        assertEquals(NastaveniVratky.VYCHOZI, o.n.limitVratkyBezDokladu())
        assertEquals(0L, o.t.pocet("nastaveni"))
    }
}
