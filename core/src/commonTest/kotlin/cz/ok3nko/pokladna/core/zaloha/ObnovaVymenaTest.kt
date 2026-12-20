package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.Zalozeni
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.SouborDb
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.realneNeboNull
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.fronta.stavyTrzeb
import cz.ok3nko.pokladna.core.platform.FakeHodiny
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlin.concurrent.Volatile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * Obnova ze zálohy, část „Výměna“ (docs/43 kap. 2.3 kroky 4–6, 2.6, 6.2): příprava `.tmp`, výměna souboru, pád před i
 * po každém kroku a opakovaný start aplikace. Na iOS (balení zatím stub) se přeskočí.
 */
class ObnovaVymenaTest {
    private val pg = EetEnvironment.PLAYGROUND
    private val s = SouborDb(pg)

    /** Simulovaný pád: výjimka z háku výměny. */
    private class Pad(val krok: String) : RuntimeException("pád")

    private class Zavora {
        @Volatile
        var otevrena = false

        @Volatile
        var vnitr = false

        fun pockej() {
            vnitr = true
            val t0 = TimeSource.Monotonic.markNow()
            while (!otevrena) check(t0.elapsedNow() < 20.seconds) { "Závora se neotevřela" }
        }
    }

    /** Záloha z DB s řádky ve všech tabulkách a čas zálohy; `null` na platformě bez balení. */
    private suspend fun zaloha(adresar: String): Pair<ByteArray, Long>? {
        pripravNaplnenou(adresar)
        val o = Otevirac(adresar)
        val c = o.ok()
        val z = c.vytvorNeboNull()?.bajty
        c.zavri()
        return z?.let { it to o.hodiny.cas }
    }

    private suspend fun Otevirac.ok() = assertIs<OtevreniVysledek.Ok>(otevri()).core

    private suspend fun otevriOk(novy: String, cas: Long) =
        assertIs<OtevreniVysledek.Ok>(Otevirac(novy, FakeHodiny(cas)).otevri()).core

    private fun zbytky(adresar: String) = platforma.vypis(adresar).filter { ".obnova.tmp" in it }

    /** Prázdný telefon: DB bez tržeb a řad (jako po prvním otevření). */
    private suspend fun prazdnyTelefon(cas: Long): String {
        val novy = platforma.novyAdresar()
        otevriOk(novy, cas).zavri()
        return novy
    }

    private fun obnova(adresar: String, cas: Long, hak: (String) -> Unit = {}) = ObnovaZalohyDb(
        platforma.uloziste(adresar),
        pg,
        FakeHodiny(cas),
        0,
        null,
        hakVymeny = hak,
    )

    @Test
    fun obnovaPrenesePlaygroundNaPrazdnyTelefon() = sCore { a ->
        val (zip, cas) = zaloha(a) ?: return@sCore
        val novy = prazdnyTelefon(cas)
        try {
            val o = obnova(novy, cas)
            val n = assertIs<ObnovaVysledek.Ok<NahledObnovy>>(o.nacti(zip)).hodnota
            val v = assertIs<ObnovaVysledek.Ok<VysledekObnovy>>(o.obnov(n.token)).hodnota
            assertEquals(n.idZalohy, v.idZalohy)
            // žádné zbytky `.tmp`, `-wal`, `-shm` po přípravě a výměně
            assertEquals(emptyList(), zbytky(novy))
            // před otevřením je odsunutá prázdná DB ještě na disku, po úspěšném otevření (`PokladnaCore.otevri`) zmizí
            assertTrue(platforma.vypis(novy).any { ".pred-obnovou-" in it })
            val c = otevriOk(novy, cas)
            // rozpracované pokusy byly přerušeny a čekající tržba má umělý pokus (kap. 2.5)
            assertTrue(c.stavyTrzeb().isNotEmpty())
            c.zavri()
            assertFalse(platforma.vypis(novy).any { ".pred-obnovou-" in it })
        } finally {
            platforma.smaz(novy)
        }
    }

    @Test
    fun obnovaOdmitnePokudJsouVTelefonuTrzby() = sCore { a ->
        val (zip, cas) = zaloha(a) ?: return@sCore
        // telefon se tržbami: samotná zdrojová DB
        val o = obnova(a, cas)
        val n = assertIs<ObnovaVysledek.Ok<NahledObnovy>>(o.nacti(zip)).hodnota
        val v = o.obnov(n.token)
        assertEquals(DuvodNelzeObnovit.EVIDENCE_NENI_PRAZDNA, assertIs<ObnovaVysledek.NelzeObnovit>(v).duvod)
        o.uklid()
        assertEquals(emptyList(), zbytky(a))
    }

    @Test
    fun obnovaBezPotvrzeniCasuNeprojde() = sCore { a ->
        val (zip, cas) = zaloha(a) ?: return@sCore
        val novy = prazdnyTelefon(cas)
        try {
            val o = obnova(novy, cas - 86_400)
            val n = assertIs<ObnovaVysledek.Ok<NahledObnovy>>(o.nacti(zip)).hodnota
            assertTrue(n.casTelefonuDoUvahy)
            assertEquals("format_cas", kodVysledku(o.obnov(n.token)))
            assertIs<ObnovaVysledek.Ok<Unit>>(o.potvrdCasTelefonu(n.token))
            assertIs<ObnovaVysledek.Ok<VysledekObnovy>>(o.obnov(n.token))
        } finally {
            platforma.smaz(novy)
        }
    }

    /**
     * Pád před i po každém kroku přípravy a výměny: telefon je buď ve starém stavu (prázdná DB), nebo v obnoveném,
     * nebo bez DB (mezi odsunem a přejmenováním, nabídne se onboarding); po restartu (úklid) a opakované obnově je
     * vždy obnovený.
     */
    @Test
    fun padVKazdemKrokuNechaStaryNeboObnovenyStav() = sCore { a ->
        val (zip, cas) = zaloha(a) ?: return@sCore
        val db = s.nazev
        val kroky = listOf("pred-priprava", "po-priprava") +
            s.sPomocnymi(s.db).drop(1).flatMap { listOf("pred-odsun:${it.nazev}", "po-odsun:${it.nazev}") } +
            listOf(
                "pred-odsun:$db",
                "po-odsun:$db",
                "po-odsunu",
                "pred-kontrola",
                "pred-prejmenovani",
                "po-prejmenovani",
            )
        for (krok in kroky) {
            val novy = prazdnyTelefon(cas)
            try {
                val pad = obnova(novy, cas) { if (it == krok) throw Pad(it) }
                val n = assertIs<ObnovaVysledek.Ok<NahledObnovy>>(pad.nacti(zip)).hodnota
                val r = pad.obnov(n.token)
                assertNotNull(r as? ObnovaVysledek.Chyba, "pád v kroku $krok se musí projevit: $r")
                // restart aplikace: úklid při startu, DB zatím neotevřena
                obnova(novy, cas).uklidPriStartu(dbOtevrena = false)
                assertEquals(emptyList(), zbytky(novy), "po úklidu žádná dočasná kopie ($krok)")
                when (val o = Otevirac(novy, FakeHodiny(cas)).otevri(zalozeni = Zalozeni.NEZAKLADAT)) {
                    is OtevreniVysledek.Ok -> {
                        // přesně podle kroku: obnovený stav až po přejmenování, jinak starý (prázdný), nikdy napůl
                        val st = o.core.stavTelefonu()
                        if (krok == "po-prejmenovani") {
                            assertTrue(st.data.isNotEmpty(), "obnovené tržby ($krok)")
                            assertEquals(1L, st.obnov, "audit obnovy ($krok)")
                        } else {
                            assertEquals(emptyList(), st.data, "starý stav bez tržeb ($krok)")
                            assertEquals(0L, st.obnov, "bez auditu obnovy ($krok)")
                        }
                        o.core.zavri()
                    }

                    is OtevreniVysledek.Chybi -> assertTrue(
                        krok in listOf("po-odsun:$db", "po-odsunu", "pred-kontrola", "pred-prejmenovani"),
                        krok,
                    )

                    else -> error("krok $krok: neočekávané otevření $o")
                }
                // opakovaná obnova z téhož souboru vždy dojde do obnoveného stavu
                val znovu = obnova(novy, cas)
                val n2 = assertIs<ObnovaVysledek.Ok<NahledObnovy>>(znovu.nacti(zip)).hodnota
                val ok = znovu.obnov(n2.token)
                if (ok is ObnovaVysledek.NelzeObnovit) {
                    // pád po přejmenování: DB už je obnovená a obsahuje tržby, druhá obnova se právem odmítne
                    assertEquals(DuvodNelzeObnovit.EVIDENCE_NENI_PRAZDNA, ok.duvod, krok)
                } else {
                    assertIs<ObnovaVysledek.Ok<VysledekObnovy>>(ok, krok)
                }
                znovu.uklid()
                val c = otevriOk(novy, cas)
                assertTrue(c.stavyTrzeb().isNotEmpty(), "po obnově jsou tržby ($krok)")
                c.zavri()
            } finally {
                platforma.smaz(novy)
            }
        }
    }

    /**
     * Ověření kopie a výměna jsou jedno držení zámku úložiště: jiná instance nad stejným úložištěm nemůže kopii
     * nahradit (ani načíst novou) dřív, než výměna skončí.
     */
    @Test
    fun overeniKopieAVymenaJsouPodJednimZamkem() = sCore { a ->
        val (zip, cas) = zaloha(a) ?: return@sCore
        val novy = prazdnyTelefon(cas)
        try {
            val zavora = Zavora()
            val prvni = obnova(novy, cas) { if (it == "pred-priprava") zavora.pockej() }
            val druha = obnova(novy, cas)
            val n = assertIs<ObnovaVysledek.Ok<NahledObnovy>>(prvni.nacti(zip)).hodnota
            val obnoveni = async(Dispatchers.Default) { prvni.obnov(n.token) }
            val t0 = TimeSource.Monotonic.markNow()
            while (!zavora.vnitr) {
                check(t0.elapsedNow() < 20.seconds) { "Obnova nezačala" }
                realneNeboNull(10.milliseconds) { obnoveni.await() }
            }
            val nacteni = async(Dispatchers.Default) { druha.nacti(zip) }
            assertNull(realneNeboNull(300.milliseconds) { nacteni.await() }, "druhá instance musí čekat na zámek")
            zavora.otevrena = true
            assertIs<ObnovaVysledek.Ok<VysledekObnovy>>(obnoveni.await())
            nacteni.await()
            druha.uklid()
            assertNotEquals(emptyList(), platforma.vypis(novy).filter { it == s.nazev })
        } finally {
            platforma.smaz(novy)
        }
    }

    @Test
    fun uklidPriStartuNemazeOdsunutouDbBezOtevreneDb() = sCore { a ->
        val (zip, cas) = zaloha(a) ?: return@sCore
        val novy = prazdnyTelefon(cas)
        try {
            val pad = obnova(novy, cas) { if (it == "pred-prejmenovani") throw Pad(it) }
            val n = assertIs<ObnovaVysledek.Ok<NahledObnovy>>(pad.nacti(zip)).hodnota
            pad.obnov(n.token)
            // DB je odsunutá, nová ještě není: odsunutá zůstává i po úklidu s `dbOtevrena = true`
            obnova(novy, cas).uklidPriStartu(dbOtevrena = true)
            assertTrue(platforma.vypis(novy).any { ".pred-obnovou-" in it })
        } finally {
            platforma.smaz(novy)
        }
    }
}
