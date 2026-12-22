package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.UlozisteDb
import cz.ok3nko.pokladna.core.UlozisteDbImpl
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.db.EIC
import cz.ok3nko.pokladna.core.db.FALESNA_VERZE
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.ProudovyZapis
import cz.ok3nko.pokladna.core.db.SouborDb
import cz.ok3nko.pokladna.core.db.UpravySouboruDb
import cz.ok3nko.pokladna.core.db.cekejNa
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.pripravDb
import cz.ok3nko.pokladna.core.db.pripravProdukci
import cz.ok3nko.pokladna.core.db.prod
import cz.ok3nko.pokladna.core.db.provoz
import cz.ok3nko.pokladna.core.db.realneNeboNull
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.platform.FakeHodiny
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlin.concurrent.Volatile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * Obnova ze zálohy, část „Vstup“ (docs/43 kap. 2.3 kroky 1–2, 6.2). Vstupem je **skutečný výstup `Zaloha.vytvor()`**
 * nad DB s řádky ve všech tabulkách. Na iOS (balení zatím stub) se přeskočí.
 */
class ObnovaTest {
    private val pg = EetEnvironment.PLAYGROUND

    private fun tmp(adresar: String) = "$adresar/${SouborDb(pg).obnovaTmp.nazev}"

    /** Záloha z DB s řádky ve všech tabulkách; `null` na platformě bez balení. */
    private suspend fun zaloha(adresar: String): ByteArray? {
        pripravNaplnenou(adresar)
        val c = Otevirac(adresar).ok()
        val z = c.vytvorNeboNull()?.bajty
        c.zavri()
        return z
    }

    private fun jenSnimek(adresar: String) = platforma.vypis(adresar).filter { ".obnova" in it }.sorted()

    @Test
    fun skutecnaZalohaProjdeAVratiNahled() = sCore { adresar ->
        val zip = zaloha(adresar) ?: return@sCore
        val (v, novy) = nactiDoNovehoTelefonu(zip)
        try {
            val n = assertIs<ObnovaVysledek.Ok<NahledObnovy>>(v).hodnota
            assertEquals(CAS_ZALOHY, n.vytvoreno)
            assertEquals(0L, n.stariS)
            assertEquals(4L, n.pocetTrzeb)
            assertEquals(2L, n.ceka, "tržba CEKA a storno ve stavu CEKA")
            assertEquals(1L, n.odmitnuto)
            assertEquals(1L, n.pocetPredvoleb)
            assertEquals(1L, n.pocetCertifikatu)
            assertNotNull(n.posledniCislo)
            assertEquals("Prodejce", n.prodejce!!.jmeno)
            assertEquals("CZ6508000000192000145399", n.prodejce!!.iban)
            assertEquals(EIC_FIXTURY, n.pokladna!!.eic)
            assertNotNull(n.qr, "otevřená QR rezervace ze zálohy")
            assertEquals(
                setOf(VarovaniNahledu.PRODEJE_PO_ZALOZE, VarovaniNahledu.STARY_TELEFON, VarovaniNahledu.QR_PROPADNE),
                n.varovani,
            )
            // DB se do telefonu nedostala: jen dočasná kopie
            assertFalse(platforma.existuje("$novy/${SouborDb(pg).nazev}"))
            assertTrue(platforma.existuje(tmp(novy)))
        } finally {
            platforma.smaz(novy)
        }
    }

    @Test
    fun nahledNevypisujeCitliveUdaje() = sCore { adresar ->
        val zip = zaloha(adresar) ?: return@sCore
        val (v, novy) = nactiDoNovehoTelefonu(zip)
        try {
            val n = assertIs<ObnovaVysledek.Ok<NahledObnovy>>(v).hodnota
            val text = listOf(n, n.prodejce, n.pokladna, n.qr).joinToString(" ")
            for (zakazano in listOf("CZ6508", EIC_FIXTURY, "Ulice", "Obec", n.qr!!.poradCis, n.idZalohy)) {
                assertFalse(zakazano in text, "toString nesmí obsahovat $zakazano")
            }
        } finally {
            platforma.smaz(novy)
        }
    }

    @Test
    fun obnovaNeMeniOtevrenouDbAUklidSmazeKopii() = sCore { adresar ->
        pripravNaplnenou(adresar)
        val c = Otevirac(adresar).ok()
        val z = c.vytvorNeboNull() ?: return@sCore
        val pred = precti(c.uloziste, SouborDb(pg).db)
        // obnova nad úložištěm běžící DB: DB se nesmí změnit ani zavřít
        val o = ObnovaZalohy.vytvor(c.uloziste, pg, FakeHodiny(CAS_ZALOHY))
        assertIs<ObnovaVysledek.Ok<NahledObnovy>>(o.nacti(z.bajty))
        assertTrue(platforma.existuje(tmp(adresar)))
        val po = precti(c.uloziste, SouborDb(pg).db)
        assertEquals(pred.tabulky, po.tabulky)
        assertEquals(pred.schema, po.schema)
        assertEquals(ZdraviDb.OK, c.zdravi.value)
        o.uklid()
        assertEquals(emptyList(), jenSnimek(adresar))
        assertTrue(platforma.existuje("$adresar/${SouborDb(pg).nazev}"), "DB se uklidem nesmí smazat")
    }

    @Test
    fun druheNactiNahradiPrvniAZbytekPoPaduSeSmaze() = sCore { adresar ->
        val zip = zaloha(adresar) ?: return@sCore
        val novy = platforma.novyAdresar()
        try {
            val u = platforma.uloziste(novy)
            val soubor = SouborDb(pg)
            for (n in soubor.obnovaTmpVse) platforma.zapis("$novy/${n.nazev}", ByteArray(7))
            val o = ObnovaZalohy.vytvor(u, pg, FakeHodiny(CAS_ZALOHY))
            assertIs<ObnovaVysledek.Ok<NahledObnovy>>(o.nacti(zip))
            // zbytky -wal/-shm/-journal po pádu jsou pryč
            assertEquals(listOf(soubor.obnovaTmp.nazev), jenSnimek(novy))
            assertIs<ObnovaVysledek.Ok<NahledObnovy>>(o.nacti(zip))
            assertEquals(listOf(soubor.obnovaTmp.nazev), jenSnimek(novy))
        } finally {
            platforma.smaz(novy)
        }
    }

    @Test
    fun neplatnaVstupyNezanechajiKopii() = sCore { adresar ->
        val zip = zaloha(adresar) ?: return@sCore
        val poskozeny = zip.copyOf().also { it[it.size / 2] = (it[it.size / 2].toInt() xor 0x55).toByte() }
        val (v1, n1) = nactiDoNovehoTelefonu(poskozeny)
        val (v2, n2) = nactiDoNovehoTelefonu(ByteArray(100) { 3 })
        val (v3, n3) = nactiDoNovehoTelefonu(ByteArray(0))
        try {
            assertIs<ObnovaVysledek.NeplatnyFormat>(v1)
            assertIs<ObnovaVysledek.NeplatnyFormat>(v2)
            assertIs<ObnovaVysledek.NeplatnyFormat>(v3)
            for (n in listOf(n1, n2, n3)) assertEquals(emptyList(), jenSnimek(n))
        } finally {
            listOf(n1, n2, n3).forEach { platforma.smaz(it) }
        }
    }

    @Test
    fun jineProstrediANovejsiVerze() = sCore { adresar ->
        val zip = zaloha(adresar) ?: return@sCore
        val (v1, n1) = nactiDoNovehoTelefonu(zip, prostredi = EetEnvironment.PRODUKCE)
        try {
            assertIs<ObnovaVysledek.JineProstredi>(v1)
            assertEquals(emptyList(), jenSnimek(n1))
        } finally {
            platforma.smaz(n1)
        }
        val db = platforma.novyAdresar()
        try {
            pripravDb(db) { it.pokladna() }
            val novejsiAplikace = zabalDb(db, aplikace = 50)
            val (v2, n2) = nactiDoNovehoTelefonu(novejsiAplikace, verzeAplikace = 40)
            val (v3, n3) = nactiDoNovehoTelefonu(novejsiAplikace, verzeAplikace = 50)
            val (v4, n4) = nactiDoNovehoTelefonu(zabalDb(db, schema = FALESNA_VERZE))
            try {
                assertIs<ObnovaVysledek.NovejsiVerze>(v2)
                assertIs<ObnovaVysledek.Ok<NahledObnovy>>(v3, "stejná verze aplikace projde")
                assertIs<ObnovaVysledek.NovejsiVerze>(v4)
            } finally {
                listOf(n2, n3, n4).forEach { platforma.smaz(it) }
            }
        } finally {
            platforma.smaz(db)
        }
    }

    @Test
    fun maloMistaNeobnovi() = sCore { adresar ->
        val zip = zaloha(adresar) ?: return@sCore
        val novy = platforma.novyAdresar()
        try {
            val u = platforma.uloziste(novy) { puvodni ->
                object : UpravySouboruDb by puvodni {
                    override fun volneMisto() = 0L
                }
            }
            val o = ObnovaZalohy.vytvor(u, pg, FakeHodiny(CAS_ZALOHY))
            val v = assertIs<ObnovaVysledek.MaloMista>(o.nacti(zip))
            assertTrue(v.chybiBajtu >= 10L * 1024 * 1024)
            assertEquals(emptyList(), jenSnimek(novy))
        } finally {
            platforma.smaz(novy)
        }
    }

    @Test
    fun casovyRozpocetCteniCizihoSouboru() = sCore { adresar ->
        val zip = zaloha(adresar) ?: return@sCore
        val novy = platforma.novyAdresar()
        try {
            val o = ObnovaZalohyDb(platforma.uloziste(novy), pg, FakeHodiny(CAS_ZALOHY), 0, null, rozpocetMs = 0)
            assertIs<ObnovaVysledek.CasovyLimit>(o.nacti(zip))
            assertEquals(emptyList(), jenSnimek(novy))
        } finally {
            platforma.smaz(novy)
        }
    }

    /** Úklid i druhé načtení čekají na zámek; rozdělané rozbalení se nesmí smazat (docs/43 kap. 2.3, 5). */
    @Test
    fun uklidCekaNaRozdelanouObnovu() = sCore { adresar ->
        val zip = zaloha(adresar) ?: return@sCore
        val novy = platforma.novyAdresar()
        try {
            val zakladni = platforma.uloziste(novy)
            val zavora = Zavora()
            val obal = object : BaleniZalohy by zakladni.baleni {
                override fun rozbal(zip: ByteArray, db: ProudovyZapis): ObsahZip {
                    zavora.pockej()
                    return zakladni.baleni.rozbal(zip, db)
                }
            }
            val u: UlozisteDb = UlozisteDbImpl(
                klic = zakladni.klic,
                tovarna = zakladni.tovarna,
                upravy = zakladni.upravy,
                cteni = zakladni::otevriJenProCteni,
                jeIos = zakladni.jeIos,
                baleni = obal,
                neduveryhodne = zakladni::otevriNeduveryhodnou,
                neduveryhodneZapis = zakladni::otevriNeduveryhodnouZapis,
            )
            val o = ObnovaZalohy.vytvor(u, pg, FakeHodiny(CAS_ZALOHY))
            val nacteni = async(Dispatchers.Default) { o.nacti(zip) }
            cekejNa { zavora.cekaji > 0 }
            val uklid = async(Dispatchers.Default) { o.uklid() }
            assertNull(realneNeboNull(300.milliseconds) { uklid.await() }, "úklid musí čekat na zámek")
            assertEquals(listOf(SouborDb(pg).obnovaTmp.nazev), jenSnimek(novy), "rozdělaná kopie existuje")
            zavora.otevrena = true
            assertIs<ObnovaVysledek.Ok<NahledObnovy>>(nacteni.await())
            uklid.await()
            assertEquals(emptyList(), jenSnimek(novy))
        } finally {
            platforma.smaz(novy)
        }
    }

    @Test
    fun produkcniZalohaProjdeSVlastnimProstredim() = sCore { adresar ->
        pripravNaplnenou(adresar, EetEnvironment.PRODUKCE)
        val c = Otevirac(adresar).prod()
        val z = c.vytvorNeboNull() ?: return@sCore
        c.zavri()
        val (v, novy) = nactiDoNovehoTelefonu(z.bajty, prostredi = EetEnvironment.PRODUKCE)
        try {
            val n = assertIs<ObnovaVysledek.Ok<NahledObnovy>>(v).hodnota
            assertEquals(EetEnvironment.PRODUKCE, n.prostredi)
            assertEquals(listOf(1), n.vyloucenaZ.map { it.z }, "Z původního telefonu se vylučuje")
        } finally {
            platforma.smaz(novy)
        }
    }

    /** `TestDb.certifikat` má smyšlený otisk DER: validátor ho právem odmítne (import ukládá SHA-256 DER). */
    @Test
    fun certifikatSeSmyslenymOtiskemSeOdmitne() = sCore { adresar ->
        pripravProdukci(adresar) { it.provoz(trzeb = 2) }
        val c = Otevirac(adresar).prod()
        val z = c.vytvorNeboNull() ?: return@sCore
        c.zavri()
        val (v, novy) = nactiDoNovehoTelefonu(z.bajty, prostredi = EetEnvironment.PRODUKCE)
        try {
            assertEquals("validator_certifikat_der", assertIs<ObnovaVysledek.KontrolaSelhala>(v).kontrola)
            assertEquals(emptyList(), jenSnimek(novy))
        } finally {
            platforma.smaz(novy)
        }
    }

    @Test
    fun dotazSParametremVeZpevnenemSpojeni() = sCore { adresar ->
        pripravNaplnenou(adresar)
        val c = Otevirac(adresar).ok()
        val z = c.vytvorNeboNull() ?: return@sCore
        c.zavri()
        val (v, novy) = nactiDoNovehoTelefonu(z.bajty)
        try {
            assertIs<ObnovaVysledek.Ok<NahledObnovy>>(v)
            val u = platforma.uloziste(novy)
            CteniZdroje(u).otevri(SouborDb(pg).obnovaTmp, immutable = true) { zdroj ->
                assertEquals(4, zdroj.trzby(1, 4).size)
                assertEquals(2, zdroj.trzby(3, 4).size)
                assertEquals(0, zdroj.trzby(5, 100).size)
                assertEquals(1, zdroj.trzby(4, 4).size)
            }
        } finally {
            platforma.smaz(novy)
        }
    }

    /** Doba validace 10 000 tržeb (opt-in měření v `MereniZalohyTest`; zde jen rozumná mez na malé DB). */
    @Test
    fun validaceMalehoSouboruJeRychla() = sCore { adresar ->
        val zip = zaloha(adresar) ?: return@sCore
        val t0 = TimeSource.Monotonic.markNow()
        val (v, novy) = nactiDoNovehoTelefonu(zip)
        try {
            assertIs<ObnovaVysledek.Ok<NahledObnovy>>(v)
            assertTrue(t0.elapsedNow() < 30.seconds)
        } finally {
            platforma.smaz(novy)
        }
    }

    @Test
    fun porusenyCiziKlicVZalozeSeOdmitne() = sCore { adresar ->
        pripravNaplnenou(adresar)
        if (!platforma.uloziste(adresar).baleni.podporovano) return@sCore
        if (!platforma.porusCiziKlic("$adresar/${SouborDb(pg).nazev}")) return@sCore
        val (v, novy) = nactiDoNovehoTelefonu(zabalDb(adresar))
        try {
            assertEquals("fk", assertIs<ObnovaVysledek.KontrolaSelhala>(v).kontrola)
            assertEquals(emptyList(), jenSnimek(novy))
        } finally {
            platforma.smaz(novy)
        }
    }

    /** Statistiky plánovače mají přesné DDL a otisk je vynechává: soubor po `ANALYZE` projde. */
    @Test
    fun statistikyPlanovaceSPresnymDdlProjdou() = sCore { adresar ->
        pripravDb(adresar) { t ->
            naplnVsechnyTabulky(t)
            t.sql("ANALYZE")
        }
        if (!platforma.uloziste(adresar).baleni.podporovano) return@sCore
        val (v, novy) = nactiDoNovehoTelefonu(zabalDb(adresar))
        try {
            assertIs<ObnovaVysledek.Ok<NahledObnovy>>(v)
        } finally {
            platforma.smaz(novy)
        }
    }

    /** Tabulka, kterou otisk vynechává, s jiným DDL než známým je u cizího souboru odmítnuta. */
    @Test
    fun vynechanaTabulkaSJinymDdlSeOdmitne() = sCore { adresar ->
        if (platforma.frameworkoveTabulky.isNotEmpty()) return@sCore // Android: android_metadata už zakládá framework
        pripravDb(adresar) { t ->
            naplnVsechnyTabulky(t)
            t.sql("CREATE TABLE android_metadata (locale TEXT, navic TEXT)")
        }
        if (!platforma.uloziste(adresar).baleni.podporovano) return@sCore
        val (v, novy) = nactiDoNovehoTelefonu(zabalDb(adresar))
        try {
            assertEquals("schema", assertIs<ObnovaVysledek.KontrolaSelhala>(v).kontrola)
        } finally {
            platforma.smaz(novy)
        }
    }

    private class Zavora {
        @Volatile
        var otevrena = false

        @Volatile
        var cekaji = 0

        fun pockej() {
            cekaji++
            val t0 = TimeSource.Monotonic.markNow()
            while (!otevrena) check(t0.elapsedNow() < 20.seconds) { "Závora se neotevřela" }
        }
    }

    private companion object {
        /** Smyšlené EIČ fixtury `TestDb` (žádný skutečný poplatník). */
        const val EIC_FIXTURY: String = EIC
    }
}
