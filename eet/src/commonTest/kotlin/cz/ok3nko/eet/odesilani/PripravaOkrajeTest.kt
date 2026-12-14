package cz.ok3nko.eet.odesilani

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.crypto.DruhChybyPodpisu
import cz.ok3nko.eet.crypto.EetPodpisException
import cz.ok3nko.eet.crypto.EetSigner
import cz.ok3nko.eet.model.TrzbaHlavicka
import cz.ok3nko.eet.odesilani.Pripravky.CASTKA
import cz.ok3nko.eet.odesilani.Pripravky.EIC
import cz.ok3nko.eet.odesilani.Pripravky.NOW
import cz.ok3nko.eet.odesilani.Pripravky.dataEl
import cz.ok3nko.eet.odesilani.Pripravky.dataVObalce
import cz.ok3nko.eet.odesilani.Pripravky.hlavicka
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** Doplňky k 6.1 (tester, PR 3b): `Error` propadne, Data, která `MiniXml` přijme, ale nejsou kanonická, opakování. */
class PripravaOkrajeTest {

    private val pg = EetEnvironment.PLAYGROUND

    private class TestovaciError : Error("TAJNE-123")

    /** Signer, který místo výjimky vyhodí `Error` (z `sign` nebo z `certificateDer`). */
    private class ErrorSigner(private val zCert: Boolean) : EetSigner {
        override val certificateDer: ByteArray
            get() = if (zCert) throw TestovaciError() else ByteArray(10)

        override fun sign(data: ByteArray): ByteArray = throw TestovaciError()
    }

    /** docs/20 kap. 3.1: nechytá se `Throwable`, `Error` ze signeru se nesmí vydávat za `PODPIS`. */
    @Test
    fun errorZeSigneruPropadne() {
        assertFailsWith<TestovaciError> { EetPriprava.priprav(pg, ErrorSigner(zCert = false), hlavicka(), dataEl) }
        assertFailsWith<TestovaciError> { EetPriprava.priprav(pg, ErrorSigner(zCert = true), hlavicka(), dataEl) }
    }

    @Test
    fun podpisovaVyjimkaZCertifikatuZachovaDruh() {
        val s = FakeSigner(chybaCert = { EetPodpisException(DruhChybyPodpisu.KLIC_CHYBI, -25300, "SecItem") })
        val c = assertIs<Priprava.Chyba>(EetPriprava.priprav(pg, s, hlavicka(), dataEl))
        assertEquals(DruhChybyPripravy.KLIC_CHYBI, c.druh)
    }

    /** Dlouhý původ a extrémní kód: popis i tak nejvýš 200 znaků, bez řídicích znaků. */
    @Test
    fun popisChybyPodpisuOmezeny() {
        val s =
            FakeSigner(chybaSign = {
                EetPodpisException(DruhChybyPodpisu.KLIC_DOCASNE_NEDOSTUPNY, Long.MIN_VALUE, "X\r\n".repeat(300))
            })
        val c = assertIs<Priprava.Chyba>(EetPriprava.priprav(pg, s, hlavicka(), dataEl))
        assertEquals(DruhChybyPripravy.KLIC_DOCASNE_NEDOSTUPNY, c.druh)
        assertTrue(c.popis.length <= 200, "${c.popis.length}")
        assertFalse(c.popis.any { it == '\r' || it == '\n' }, c.popis)
    }

    /**
     * Vstupy, které `MiniXml` přijme (komentář, PI a BOM přeskočí, entity a znakové odkazy dekóduje), ale do
     * podepsaného těla by se dostaly jiné bajty než kanonická Data → zachytí je až zpětná shoda s `EetXml.dataElement`.
     */
    @Test
    fun dataPrijataParseremAleNekanonickaJsouSestaveni() {
        val bezKonce = dataEl.removeSuffix("></v4:Data>")
        val vadna = mapOf(
            "komentář za Daty" to "$dataEl<!-- x -->",
            "komentář uvnitř" to "$bezKonce><!-- x --></v4:Data>",
            "instrukce zpracování" to "<?x y?>$dataEl",
            "BOM" to "\uFEFF$dataEl",
            "mezera na začátku" to " $dataEl",
            "nový řádek na konci" to "$dataEl\n",
            "samouzavírací tag" to "$bezKonce/>",
            "prázdná CDATA" to "$bezKonce><![CDATA[]]></v4:Data>",
            "znakový odkaz" to dataEl.replace("porad_cis=\"2710000123\"", "porad_cis=\"&#50;710000123\""),
            "tabulátor mezi atributy" to dataEl.replace(" porad_cis=", "\tporad_cis="),
            "mezera před =" to dataEl.replace("porad_cis=", "porad_cis ="),
            "mezera v koncovém tagu" to "$bezKonce></v4:Data >",
            "xmlns:v4 navíc" to "$bezKonce xmlns:v4=\"http://fs.mfcr.cz/eet/schema/v4\"></v4:Data>",
        )
        vadna.forEach { (nazev, el) ->
            assertNotEquals(dataEl, el, nazev)
            val s = FakeSigner()
            val c = assertIs<Priprava.Chyba>(EetPriprava.priprav(pg, s, hlavicka(), el), nazev)
            assertEquals(DruhChybyPripravy.SESTAVENI, c.druh, "$nazev: ${c.popis}")
            assertEquals(0, s.volaniSign, nazev)
            assertFalse(
                c.popis.contains(EIC) || c.popis.contains(CASTKA) || c.popis.contains("2710000123"),
                "$nazev: ${c.popis}",
            )
        }
    }

    /** Hodnota v neznámém atributu ani neplatná hodnota se do popisu nedostane (jen jména atributů). */
    @Test
    fun popisBezHodnotNeznamehoANeplatnehoAtributu() {
        val bezKonce = dataEl.removeSuffix("></v4:Data>")
        val nezname = assertIs<Priprava.Chyba>(
            EetPriprava.priprav(pg, FakeSigner(), hlavicka(), "$bezKonce zzz=\"TAJNE-$EIC\"></v4:Data>"),
        )
        assertEquals(DruhChybyPripravy.SESTAVENI, nezname.druh)
        assertTrue(nezname.popis.contains("zzz"), nezname.popis)
        assertFalse(nezname.popis.contains("TAJNE"), nezname.popis)

        val neplatne = assertIs<Priprava.Chyba>(
            EetPriprava.priprav(
                pg,
                FakeSigner(),
                hlavicka(),
                dataEl.replace("id_pokl=\"MOBIL1\"", "id_pokl=\"TAJNE+$EIC\""),
            ),
        )
        assertEquals(DruhChybyPripravy.SESTAVENI, neplatne.druh)
        assertTrue(neplatne.popis.contains("id_pokl"), neplatne.popis)
        assertFalse(neplatne.popis.contains("TAJNE") || neplatne.popis.contains(EIC), neplatne.popis)
    }

    /** Řada opakování téže tržby: Data bajtově stejná, každý pokus nové UUID a vlastní `dat_odesl`, vstup se nemění. */
    @Test
    fun opakovaneZaslaniDataBajtoveStejna() {
        val vstup = dataEl
        val s = FakeSigner()
        val hlavicky = listOf(TrzbaHlavicka.prvni(NOW, overeni = null)) +
            (1..4).map { TrzbaHlavicka.opakovani(NOW + it * 3_600L, overeni = null) } +
            TrzbaHlavicka.opakovani(NOW + 49 * 3_600L, overeni = null) // i po 48 h se pokračuje (ZoET)
        val zpravy = hlavicky.map { h -> assertIs<Priprava.Ok>(EetPriprava.priprav(pg, s, h, vstup)).zprava }
        assertEquals(dataEl, vstup)
        zpravy.forEach { z -> assertEquals(dataEl, dataVObalce(z.bytes.decodeToString()), z.toString()) }
        assertEquals(zpravy.size, zpravy.map { it.uuidZpravy }.toSet().size, "UUID se neopakuje")
        assertEquals(hlavicky.map { it.datOdesl }, zpravy.map { it.datOdesl })
        assertEquals(listOf(true, false, false, false, false, false), zpravy.map { it.prvniZaslani })
        zpravy.zip(hlavicky).forEach { (z, h) ->
            assertTrue(z.bytes.decodeToString().contains("uuid_zpravy=\"${h.uuidZpravy}\""))
        }
    }
}
