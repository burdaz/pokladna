package cz.ok3nko.eet.odesilani

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.crypto.DruhChybyPodpisu
import cz.ok3nko.eet.crypto.EetPodpisException
import cz.ok3nko.eet.model.TrzbaData
import cz.ok3nko.eet.model.TrzbaHlavicka
import cz.ok3nko.eet.odesilani.Pripravky.CASTKA
import cz.ok3nko.eet.odesilani.Pripravky.EIC
import cz.ok3nko.eet.odesilani.Pripravky.NOW
import cz.ok3nko.eet.odesilani.Pripravky.data
import cz.ok3nko.eet.odesilani.Pripravky.dataEl
import cz.ok3nko.eet.odesilani.Pripravky.dataVObalce
import cz.ok3nko.eet.odesilani.Pripravky.hlavicka
import cz.ok3nko.eet.xml.EetMessageBuilder
import cz.ok3nko.eet.xml.EetXml
import cz.ok3nko.eet.xml.MessageIds
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource
import kotlin.time.TimeSource

/** `EetPriprava.priprav` (docs/20 kap. 3.1, test 6.1). */
class EetPripravaTest {

    private val pg = EetEnvironment.PLAYGROUND

    private fun ok(p: Priprava): PripravenaZprava = assertIs<Priprava.Ok>(p, "$p").zprava

    private fun chyba(p: Priprava, druh: DruhChybyPripravy): Priprava.Chyba {
        val c = assertIs<Priprava.Chyba>(p, "$p")
        assertEquals(druh, c.druh, c.popis)
        assertTrue(c.popis.length <= 200, c.popis)
        return c
    }

    private fun xml(z: PripravenaZprava) = z.bytes.decodeToString()

    // 6.1/1
    @Test
    fun dataBajtoveBezeZmenyPriPrvnimIOpakovani() {
        val s = FakeSigner()
        val z1 = ok(EetPriprava.priprav(pg, s, TrzbaHlavicka.prvni(NOW, null), dataEl))
        val z2 = ok(EetPriprava.priprav(pg, s, TrzbaHlavicka.opakovani(NOW + 60, null), dataEl))
        assertEquals(dataEl, dataVObalce(xml(z1)))
        assertEquals(dataEl, dataVObalce(xml(z2)))
    }

    /** Nepovinné atributy a znaky, které masky XSD připouštějí (`# / ; : , .` a mezera). */
    @Test
    fun dataSNepovinnymiAtributyBezeZmeny() {
        val d = TrzbaData(
            eicPopl = EIC,
            idJednotky = 181,
            idPokl = "A/1 #2;x:y",
            poradCis = "2710000123.,-_",
            datTrzby = 1_799_465_128,
            celkTrzbaHalere = -1,
            eicPoverujiciho = "CZ683555118",
            povereniVicePopl = true,
            urcenoCerpZuctHalere = 10_000,
            cerpZuctHalere = 0,
        )
        val el = EetXml.dataElement(EetXml.dataAttributes(d))
        val z = ok(EetPriprava.priprav(pg, FakeSigner(), hlavicka(), el))
        assertEquals(el, dataVObalce(xml(z)))
    }

    /**
     * Odchylka od návrhu 6.1/1: `&amp;` a `&quot;` žádná maska XSD v Datech nepřipouští, kontrola vstupu
     * (v2, K1) je proto odmítne jako `SESTAVENI` – Data se neopravují.
     */
    @Test
    fun escapovaneZnakyVDatechNeprojdouKontrolou() {
        val el = EetXml.dataElement(EetXml.dataAttributes(data.copy(poradCis = "A&B\"C")))
        assertTrue(el.contains("&amp;") && el.contains("&quot;"), el)
        val c = chyba(EetPriprava.priprav(pg, FakeSigner(), hlavicka(), el), DruhChybyPripravy.SESTAVENI)
        assertTrue(c.popis.contains("porad_cis"), c.popis)
        assertFalse(c.popis.contains("A&B"), c.popis)
    }

    // 6.1/2
    @Test
    fun opakovaniNoveUuidPrvniZaslaniFalseDatOdeslAOvereni() {
        val s = FakeSigner()
        val h1 = TrzbaHlavicka.prvni(NOW, overeni = true)
        val h2 = TrzbaHlavicka.opakovani(NOW + 120, overeni = true)
        assertNotEquals(h1.uuidZpravy, h2.uuidZpravy)
        val z1 = ok(EetPriprava.priprav(pg, s, h1, dataEl))
        val z2 = ok(EetPriprava.priprav(pg, s, h2, dataEl))
        assertEquals(h2.uuidZpravy, z2.uuidZpravy)
        assertEquals(NOW + 120, z2.datOdesl)
        assertFalse(z2.prvniZaslani)
        assertTrue(z1.prvniZaslani)
        assertEquals(true, z2.overeni)
        val x2 = xml(z2)
        assertTrue(x2.contains("prvni_zaslani=\"false\""), x2)
        assertTrue(x2.contains("overeni=\"true\""), x2)
        assertTrue(x2.contains("uuid_zpravy=\"${h2.uuidZpravy}\""), x2)
        assertTrue(x2.contains("dat_odesl=\"${cz.ok3nko.eet.format.EetFormat.dateTime(NOW + 120)}\""), x2)
        assertTrue(xml(z1).contains("prvni_zaslani=\"true\""))

        val z3 = ok(EetPriprava.priprav(pg, s, TrzbaHlavicka.opakovani(NOW + 180, overeni = null), dataEl))
        assertFalse(xml(z3).contains("overeni="), "ostrý mód: atribut overeni chybí")
        assertEquals(null, z3.overeni)
    }

    // 6.1/3
    @Test
    fun kazdyPokusNovaObalkaASignerJednou() {
        val s = FakeSigner()
        val h = hlavicka()
        val x1 = xml(ok(EetPriprava.priprav(pg, s, h, dataEl)))
        assertEquals(1, s.volaniSign)
        val x2 = xml(ok(EetPriprava.priprav(pg, s, h, dataEl)))
        assertEquals(2, s.volaniSign)
        fun bodyId(x: String) = Regex("wsu:Id=\"(id-[0-9A-F]+)\"").find(x)!!.groupValues[1]
        fun sig(x: String) = x.substringAfter("<ds:SignatureValue>").substringBefore("</")
        assertNotEquals(bodyId(x1), bodyId(x2))
        assertNotEquals(sig(x1), sig(x2))
    }

    // 6.1/4
    @Test
    fun hraniceLimitu() {
        // Velikost obálky je deterministická (pevné délky ID, UUID, času, digestu a podpisu);
        // certifikát ji nastaví hrubě (po 4 B Base64), porad_cis a id_pokl po 1 B.
        fun velikost(cert: Int, porad: Int, pokl: Int): Int = EetMessageBuilder(FakeSigner(ByteArray(cert)))
            .build(EetXml.hlavickaAttributes(hlavicka()), el(porad, pokl), MessageIds.random()).bytes.size
        var nalez: Triple<Int, Int, Int>? = null
        var cert = 6_000
        while (nalez == null) {
            val zaklad = velikost(cert, 1, 1)
            assertTrue(zaklad <= LIMIT_ZPRAVY_B, "certifikát $cert B: $zaklad B")
            val chybi = LIMIT_ZPRAVY_B - zaklad
            if (chybi in 1..(24 + 18)) {
                val porad = 1 + minOf(chybi, 24)
                nalez = Triple(cert, porad, 1 + (chybi - (porad - 1)))
            }
            cert += 3
        }
        val (c, porad, pokl) = nalez
        assertEquals(LIMIT_ZPRAVY_B, velikost(c, porad, pokl))

        val presne = ok(EetPriprava.priprav(pg, FakeSigner(ByteArray(c)), hlavicka(), el(porad, pokl)))
        assertEquals(LIMIT_ZPRAVY_B, presne.velikostB)
        chyba(
            EetPriprava.priprav(pg, FakeSigner(ByteArray(c)), hlavicka(), el(porad, pokl + 1)),
            DruhChybyPripravy.VELIKOST,
        )
    }

    private fun el(porad: Int, pokl: Int) =
        EetXml.dataElement(EetXml.dataAttributes(data.copy(poradCis = "9".repeat(porad), idPokl = "P".repeat(pokl))))

    @Test
    fun dataDelsiNezLimitBezSigneru() {
        val s = FakeSigner()
        chyba(EetPriprava.priprav(pg, s, hlavicka(), "x".repeat(LIMIT_ZPRAVY_B + 1)), DruhChybyPripravy.VELIKOST)
        assertEquals(0, s.volaniSign)
    }

    // 6.1/5
    @Test
    fun kontrolaDatSestaveniBezSigneru() {
        val bezKonce = dataEl.removeSuffix("></v4:Data>")
        val prerazene = Regex(" ([a-z_]+)=\"([^\"]*)\"").findAll(dataEl).map { it.value }.toList()
        val vadna = mapOf(
            "vložená Trzba" to "$bezKonce></v4:Data></v4:Trzba><v4:Trzba><v4:Data celk_trzba=\"1.00\"></v4:Data>",
            "jiné pořadí atributů" to "<v4:Data" + prerazene.reversed().joinToString("") + "></v4:Data>",
            "mezera navíc" to dataEl.replace("<v4:Data ", "<v4:Data  "),
            "apostrofy" to dataEl.replace('"', '\''),
            "neescapované >" to dataEl.replace("porad_cis=\"2710000123\"", "porad_cis=\"27>1\""),
            "&gt; místo >" to dataEl.replace("porad_cis=\"2710000123\"", "porad_cis=\"27&gt;1\""),
            "neznámý atribut" to "$bezKonce zzz=\"1\"></v4:Data>",
            "namespace navíc" to "$bezKonce xmlns:x=\"urn:x\"></v4:Data>",
            "jiný prefix" to dataEl.replace("v4:Data", "x:Data"),
            "jiný kořen" to dataEl.replace("v4:Data", "v4:Hlavicka"),
            "prefixovaný atribut" to dataEl.replace(" eic_popl=", " v4:eic_popl="),
            "dva elementy" to dataEl + dataEl,
            "dítě" to "$bezKonce><v4:X></v4:X></v4:Data>",
            "text" to "$bezKonce>t</v4:Data>",
            "mezera jako text" to "$bezKonce> </v4:Data>",
            "neplatné celk_trzba" to dataEl.replace("celk_trzba=\"$CASTKA\"", "celk_trzba=\"$CASTKA.5\""),
            "neplatné eic_popl" to dataEl.replace("eic_popl=\"$EIC\"", "eic_popl=\"${EIC}0000\""),
            "chybí celk_trzba" to dataEl.replace(" celk_trzba=\"$CASTKA\"", ""),
            "povereni_vice_popl" to
                "<v4:Data" + (prerazene + " povereni_vice_popl=\"1\"").sorted().joinToString("") + "></v4:Data>",
            "prázdné" to "",
            "ne-XML" to "<v4:Data",
        )
        vadna.forEach { (nazev, el) ->
            val s = FakeSigner()
            val c = chyba(EetPriprava.priprav(pg, s, hlavicka(), el), DruhChybyPripravy.SESTAVENI)
            assertEquals(0, s.volaniSign, nazev)
            assertFalse(c.popis.contains(EIC), "$nazev: ${c.popis}")
            assertFalse(c.popis.contains(CASTKA), "$nazev: ${c.popis}")
            assertFalse(c.popis.contains("2710000123"), "$nazev: ${c.popis}")
        }
    }

    @Test
    fun neplatnaHlavickaJeSestaveni() {
        val vadne = listOf(
            TrzbaHlavicka("neplatne-uuid", NOW, prvniZaslani = true, overeni = null),
            TrzbaHlavicka("", NOW, prvniZaslani = true, overeni = null),
            TrzbaHlavicka(hlavicka().uuidZpravy, Long.MAX_VALUE, prvniZaslani = true, overeni = null),
            TrzbaHlavicka(hlavicka().uuidZpravy, -400_000_000_000L, prvniZaslani = true, overeni = null),
        )
        vadne.forEach { h ->
            val s = FakeSigner()
            val c = chyba(EetPriprava.priprav(pg, s, h, dataEl), DruhChybyPripravy.SESTAVENI)
            assertEquals(0, s.volaniSign, "$h")
            assertFalse(c.popis.contains("neplatne-uuid"), c.popis)
        }
    }

    // 6.1/6
    @Test
    fun chybySigneru() {
        DruhChybyPodpisu.entries.forEach { d ->
            val s = FakeSigner(chybaSign = { EetPodpisException(d, -1, "Test") })
            val c = assertIs<Priprava.Chyba>(EetPriprava.priprav(pg, s, hlavicka(), dataEl))
            assertEquals(d.name, c.druh.name)
            assertTrue(c.popis.contains(d.name), c.popis)
        }
        val zeSign = chyba(
            EetPriprava.priprav(pg, FakeSigner(chybaSign = { RuntimeException("TAJNE-123") }), hlavicka(), dataEl),
            DruhChybyPripravy.PODPIS,
        )
        assertFalse(zeSign.popis.contains("TAJNE"), zeSign.popis)
        assertTrue(zeSign.popis.contains("RuntimeException"), zeSign.popis)
        val zCert = chyba(
            EetPriprava.priprav(pg, FakeSigner(chybaCert = { IllegalStateException("TAJNE-123") }), hlavicka(), dataEl),
            DruhChybyPripravy.PODPIS,
        )
        assertFalse(zCert.popis.contains("TAJNE"), zCert.popis)
    }

    @Test
    fun chybaVlastnihoKoduJeSestaveni() {
        val s = FakeSigner()
        val c = chyba(
            EetPriprava.priprav(pg, s, hlavicka(), dataEl, TimeSource.Monotonic, { NOW }, ids = { error("TAJNE-123") }),
            DruhChybyPripravy.SESTAVENI,
        )
        assertFalse(c.popis.contains("TAJNE"), c.popis)
        assertTrue(c.popis.contains("IllegalStateException"), c.popis)
        assertEquals(0, s.volaniSign)
    }

    // 6.1/7
    @Test
    fun toStringBezDatAVelikost() {
        val z = ok(EetPriprava.priprav(pg, FakeSigner(), hlavicka(), dataEl))
        val t = z.toString()
        assertFalse(t.contains(EIC) || t.contains(CASTKA) || t.contains("2710000123"), t)
        assertEquals(z.bytes.size, z.velikostB)
        assertEquals(pg, z.prostredi)
        assertFalse(Priprava.Ok(z).toString().contains(EIC))
    }

    @Test
    fun cerstvostZpravy() {
        val cas = TestTimeSource()
        val z = ok(EetPriprava.priprav(pg, FakeSigner(), hlavicka(), dataEl, cas, { NOW }))
        assertTrue(z.jeCerstva())
        cas += 50.seconds
        assertTrue(z.jeCerstva())
        cas += 1.milliseconds
        assertFalse(z.jeCerstva()) // hystereze: 50 s, pojistka v odesli až 60 s
    }

    @Test
    fun odesilacPripravujeProSvoje() {
        val o = KtorEetOdesilac(EetEnvironment.PLAYGROUND, mockKlient { error("nevolat") })
        val z = ok(o.priprav(FakeSigner(), hlavicka(), dataEl))
        assertEquals(EetEnvironment.PLAYGROUND, z.prostredi)
    }
}
