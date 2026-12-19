package cz.ok3nko.pokladna.core.zaloha

import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import co.touchlab.kermit.StaticConfig
import co.touchlab.kermit.TestLogWriter
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.db.ChybaSouboruException
import cz.ok3nko.pokladna.core.db.CteciDb
import cz.ok3nko.pokladna.core.db.KontrolaZalohyException
import cz.ok3nko.pokladna.core.db.NazevSouboru
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.db.SnimekZalohy
import cz.ok3nko.pokladna.core.db.SouborDb
import cz.ok3nko.pokladna.core.db.TestDb
import cz.ok3nko.pokladna.core.db.UpravySouboruDb
import cz.ok3nko.pokladna.core.db.cekejNa
import cz.ok3nko.pokladna.core.db.h
import cz.ok3nko.pokladna.core.db.odlozProdukci
import cz.ok3nko.pokladna.core.db.ok
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.pol
import cz.ok3nko.pokladna.core.db.pripravDb
import cz.ok3nko.pokladna.core.db.pripravProdukci
import cz.ok3nko.pokladna.core.db.prod
import cz.ok3nko.pokladna.core.db.prodejni
import cz.ok3nko.pokladna.core.db.provoz
import cz.ok3nko.pokladna.core.db.realneNeboNull
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.db.vacuumDoZalohy
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.platform.Trezor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlin.concurrent.Volatile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/** Služba [Zaloha] (docs/41 kap. 3, 4.3, 8.3); na iOS (balení zatím stub) se testy vytvoření přeskočí. */
class ZalohaTest {
    private val pg = EetEnvironment.PLAYGROUND

    /** Brána, kterou test zavře a otevře: balení se v ní zastaví (snímek už existuje, zámek zálohy drží). */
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

    /** Balení s háčky: porucha nebo pozastavení v daném kroku. */
    private class ObalBaleni(private val d: BaleniZalohy) : BaleniZalohy by d {
        var priOtisku: (() -> Unit)? = null
        var priZabaleni: (() -> Unit)? = null
        var zkontrolujNahrada: ((ObsahZip) -> ObsahZip)? = null
        var zkontrolujChyba: Throwable? = null

        override fun otiskSouboru(n: NazevSouboru): OtiskSouboru {
            priOtisku?.invoke()
            return d.otiskSouboru(n)
        }

        override fun zabal(manifest: ByteArray, db: NazevSouboru, cas: Long): ByteArray {
            priZabaleni?.invoke()
            return d.zabal(manifest, db, cas)
        }

        override fun zkontroluj(zip: ByteArray): ObsahZip {
            zkontrolujChyba?.let { throw it }
            val o = d.zkontroluj(zip)
            return zkontrolujNahrada?.invoke(o) ?: o
        }
    }

    private fun zaloha(c: PokladnaCore, uprav: ObalBaleni.() -> Unit = {}): ZalohaDb {
        val obal = ObalBaleni(c.uloziste.baleni).apply(uprav)
        return ZalohaDb(c) { obal }
    }

    private fun PokladnaCore.podporovano() = uloziste.baleni.podporovano

    // --- vytvoření ---

    @Test
    fun vytvoreniVraciInfoAManifest() = sCore { adresar ->
        pripravNaplnenou(adresar)
        val c = Otevirac(adresar).ok()
        val z = c.vytvorNeboNull() ?: return@sCore
        val maxId = TestDb(c.driver, pg).maxId("trzba")
        assertEquals("pokladna_TEST_zaloha_", z.info.nazevSouboru.take(21))
        assertTrue(z.info.nazevSouboru.endsWith("_v1.zip"))
        assertEquals(maxId, z.info.trzbaMax)
        assertEquals(c.uloziste.baleni.otisk(z.bajty), z.info.otisk)
        val obsah = c.uloziste.baleni.zkontroluj(z.bajty)
        val m = ManifestZalohy.parse(obsah.manifest)
        assertEquals("PLAYGROUND", m.prostredi)
        assertEquals("PLNY", m.rezim)
        assertEquals(1L, m.schema)
        assertEquals(obsah.db.bajtu, m.dbBajtu)
        assertEquals(obsah.db.sha256, m.dbSha256)
        assertEquals(TrezorStavZalohy.CHYBI, m.trezorStav)
        assertEquals(0, m.odlozeneDb)
        assertEquals(z.info.vytvoreno, m.vytvoreno)
        assertEquals(emptyList(), zbytkySnimku(adresar, pg))
        // dvě zálohy po sobě: jiné `id`, shodný obsah DB
        val dalsi = c.vytvorNeboNull()!!
        assertNotEquals(m.id, ManifestZalohy.parse(c.uloziste.baleni.zkontroluj(dalsi.bajty).manifest).id)
        assertEquals(emptyList(), zbytkySnimku(adresar, pg))
    }

    @Test
    fun jenOvereniNicNevytvori() = sCore { adresar ->
        pripravDb(adresar, pg, RezimDb.JEN_OVERENI)
        val c = Otevirac(adresar).ok(rezim = RezimDb.JEN_OVERENI)
        assertEquals(ZalohaVysledek.JenOvereni, c.zaloha.vytvor())
        val info = InfoZalohy("x.zip", 1, "a".repeat(64), 1)
        assertEquals(ZalohaVysledek.JenOvereni, c.zaloha.potvrdSdilenou(info))
        assertEquals(ZalohaVysledek.JenOvereni, c.zaloha.zkontrolujUlozenou(info, ByteArray(1)))
        assertEquals(emptyList(), zbytkySnimku(adresar, pg))
    }

    @Test
    fun zbytekPoPaduSeSmazePredNovouZalohou() = sCore { adresar ->
        pripravNaplnenou(adresar)
        val c = Otevirac(adresar).ok()
        if (!c.podporovano()) return@sCore
        val soubor = SouborDb(pg)
        for (n in soubor.snimekZalohyVse) platforma.zapis("$adresar/${n.nazev}", ByteArray(100) { 1 })
        assertIs<ZalohaVysledek.Ok<VytvorenaZaloha>>(c.zaloha.vytvor())
        assertEquals(emptyList(), zbytkySnimku(adresar, pg))
    }

    @Test
    fun uklidSmazeJenZbytekSnimkuAVsechnyJehoSoubory() = sCore { adresar ->
        pripravNaplnenou(adresar)
        val c = Otevirac(adresar).ok()
        val soubor = SouborDb(pg)
        for (n in soubor.snimekZalohyVse) platforma.zapis("$adresar/${n.nazev}", ByteArray(10))
        assertEquals(4, zbytkySnimku(adresar, pg).size)
        c.zaloha.uklid()
        assertEquals(emptyList(), zbytkySnimku(adresar, pg))
        assertTrue(platforma.existuje("$adresar/${soubor.nazev}"), "DB se nesmí smazat")
    }

    @Test
    fun uklidNesmazeRozdelanySnimek() = sCore { adresar ->
        pripravNaplnenou(adresar)
        val c = Otevirac(adresar).ok()
        if (!c.podporovano()) return@sCore
        val zavora = Zavora()
        val z = zaloha(c) { priZabaleni = zavora::pockej }
        val vytvoreni = async(Dispatchers.Default) { z.vytvor() }
        cekejNa { zavora.cekaji > 0 }
        assertEquals(1, zbytkySnimku(adresar, pg).size, "snímek existuje během balení")
        val uklid = async(Dispatchers.Default) { z.uklid() }
        assertNull(realneNeboNull(300.milliseconds) { uklid.await() }, "úklid musí čekat na zámek zálohy")
        assertEquals(1, zbytkySnimku(adresar, pg).size, "úklid nesmí smazat rozdělaný snímek")
        zavora.otevrena = true
        assertIs<ZalohaVysledek.Ok<VytvorenaZaloha>>(vytvoreni.await())
        uklid.await()
        assertEquals(emptyList(), zbytkySnimku(adresar, pg))
    }

    @Test
    fun druhaZalohaCekaNaPrvni() = sCore { adresar ->
        pripravNaplnenou(adresar)
        val c = Otevirac(adresar).ok()
        if (!c.podporovano()) return@sCore
        val zavora = Zavora()
        val z = zaloha(c) { priZabaleni = zavora::pockej }
        val prvni = async(Dispatchers.Default) { z.vytvor() }
        cekejNa { zavora.cekaji > 0 }
        val druha = async(Dispatchers.Default) { z.vytvor() }
        assertNull(realneNeboNull(300.milliseconds) { druha.await() }, "jedna záloha naráz")
        assertEquals(1, zavora.cekaji)
        zavora.otevrena = true
        assertIs<ZalohaVysledek.Ok<VytvorenaZaloha>>(prvni.await())
        assertIs<ZalohaVysledek.Ok<VytvorenaZaloha>>(druha.await())
        assertEquals(emptyList(), zbytkySnimku(adresar, pg))
    }

    // --- selhání jednotlivých kroků: snímek se vždy smaže ---

    @Test
    fun maloMistaVraciMaloMista() = sCore { adresar ->
        pripravNaplnenou(adresar)
        val o = Otevirac(
            adresar,
            upravy = { u ->
                object : UpravySouboruDb by u {
                    override fun volneMisto() = 0L
                }
            },
        )
        val c = o.ok()
        if (!c.podporovano()) return@sCore
        val v = assertIs<ZalohaVysledek.MaloMista>(c.zaloha.vytvor())
        assertTrue(v.potrebaBajtu >= 10L * 1024 * 1024)
        assertEquals(emptyList(), zbytkySnimku(adresar, pg))
    }

    @Test
    fun selhaniVacuumIntoKrokTriSnimekSeSmaze() = sCore { adresar ->
        pripravNaplnenou(adresar)
        val o = Otevirac(
            adresar,
            upravy = { u ->
                object : UpravySouboruDb by u {
                    // soubor snímku už existuje (zakládá ho VACUUM INTO)
                    override fun ochranSnimek(n: NazevSouboru.Smazatelny.CilVacuum) =
                        throw ChybaSouboruException(ChybaSouboruException.EIO, ChybaSouboruException.POSIX, false)
                }
            },
        )
        val c = o.ok()
        if (!c.podporovano()) return@sCore
        assertIs<ZalohaVysledek.Chyba>(c.zaloha.vytvor())
        assertEquals(emptyList(), zbytkySnimku(adresar, pg))
    }

    @Test
    fun selhaniKontrolySnimkuKrokCtyriSnimekSeSmaze() = sCore { adresar ->
        pripravNaplnenou(adresar)
        val o = Otevirac(adresar)
        o.cteni = { puvodni ->
            { n ->
                if (".zaloha" in n.nazev) {
                    throw ChybaSouboruException(ChybaSouboruException.EIO, ChybaSouboruException.POSIX, false)
                }
                puvodni(n)
            }
        }
        val c = o.ok()
        if (!c.podporovano()) return@sCore
        assertIs<ZalohaVysledek.Chyba>(c.zaloha.vytvor())
        assertEquals(emptyList(), zbytkySnimku(adresar, pg))
    }

    @Test
    fun selhaniBaleniKrokPetASest() = sCore { adresar ->
        pripravNaplnenou(adresar)
        val c = Otevirac(adresar).ok()
        if (!c.podporovano()) return@sCore
        // krok 5: otisk snímku
        assertIs<ZalohaVysledek.Chyba>(zaloha(c) { priOtisku = { error("porucha čtení") } }.vytvor())
        assertEquals(emptyList(), zbytkySnimku(adresar, pg))
        // krok 5: limit
        assertEquals(
            ZalohaVysledek.PrilisVelka,
            zaloha(c) { priZabaleni = { throw ZalohaPrilisVelkaException() } }.vytvor(),
        )
        assertEquals(emptyList(), zbytkySnimku(adresar, pg))
        // krok 6: porušený ZIP
        assertEquals(
            ZalohaVysledek.KontrolaSelhala,
            zaloha(c) { zkontrolujChyba = ZalohaZipException("nazev") }.vytvor(),
        )
        assertEquals(emptyList(), zbytkySnimku(adresar, pg))
        // krok 6: jiný otisk DB ve ZIPu
        val jinyOtisk = "0".repeat(64)
        assertEquals(
            ZalohaVysledek.KontrolaSelhala,
            zaloha(c) { zkontrolujNahrada = { ObsahZip(it.manifest, OtiskSouboru(it.db.bajtu, jinyOtisk)) } }.vytvor(),
        )
        assertEquals(emptyList(), zbytkySnimku(adresar, pg))
    }

    @Test
    fun neshodaOtiskuObsahuASchematuKontrolaSnimku() = sCore { adresar ->
        pripravNaplnenou(adresar)
        val c = Otevirac(adresar).ok()
        val snimek = c.snimekZalohy
        vacuumDoZalohy(c.driver, c.uloziste, snimek.nazev)
        try {
            val u = c.uloziste
            val spravny = CteciDb(u.otevriJenProCteni(snimek.nazev)).use { it.otiskObsahu() }
            assertEquals(1L, SnimekZalohy.over(u, snimek.nazev, pg, RezimDb.PLNY, spravny).schema)
            val e = assertFailsWith<KontrolaZalohyException> {
                SnimekZalohy.over(u, snimek.nazev, pg, RezimDb.PLNY, "trzba=1/1")
            }
            assertEquals("obsah", e.kontrola)
            val e2 = assertFailsWith<KontrolaZalohyException> {
                SnimekZalohy.over(u, snimek.nazev, EetEnvironment.PRODUKCE, RezimDb.PLNY, spravny)
            }
            assertEquals("prostredi", e2.kontrola)
        } finally {
            snimek.uklid()
        }
    }

    /** Výjimka z pravidla pragmat (docs/41 kap. 3.2): `foreign_key_check` na čerstvém čtecím spojení porušení najde. */
    @Test
    fun porusenyCiziKlicKontrolaSelze() = sCore { adresar ->
        pripravDb(adresar) { it.pokladna() }
        val soubor = SouborDb(pg)
        val snimek = soubor.snimekZalohy
        platforma.zapis("$adresar/${snimek.nazev}", platforma.cti("$adresar/${soubor.nazev}"))
        // porušení vznikne mimo aplikaci: cizí klíče vypnuté, položka bez tržby (iOS to neumí a záloha tam není)
        if (!platforma.porusCiziKlic("$adresar/${snimek.nazev}")) return@sCore
        val u = platforma.uloziste(adresar)
        val otisk = CteciDb(u.otevriJenProCteni(snimek)).use { it.otiskObsahu() }
        val e = assertFailsWith<KontrolaZalohyException> { SnimekZalohy.over(u, snimek, pg, RezimDb.PLNY, otisk) }
        assertEquals("fk", e.kontrola)
    }

    @Test
    fun bezPorusenehoKlicePrazdnaDbKontroluProjde() = sCore { adresar ->
        pripravDb(adresar) { it.pokladna() }
        val soubor = SouborDb(pg)
        val snimek = soubor.snimekZalohy
        platforma.zapis("$adresar/${snimek.nazev}", platforma.cti("$adresar/${soubor.nazev}"))
        val u = platforma.uloziste(adresar)
        val otisk = CteciDb(u.otevriJenProCteni(snimek)).use { it.otiskObsahu() }
        assertEquals(0L, SnimekZalohy.over(u, snimek, pg, RezimDb.PLNY, otisk).trzbaMax)
    }

    // --- poslední záloha a kontrola uložené ---

    @Test
    fun posledniPoKontroleUlozeneAPoSdileni() = sCore { adresar ->
        pripravNaplnenou(adresar)
        val c = Otevirac(adresar).ok()
        val pred = assertIs<ZalohaVysledek.Ok<PrehledZalohy>>(c.zaloha.posledni()).hodnota
        assertNull(pred.posledni)
        assertEquals(4L, pred.trzebOdPosledni)
        assertEquals(0, pred.odlozeneDb)
        val z = c.vytvorNeboNull() ?: return@sCore
        // vytvoření samo „poslední zálohu“ nezapíše: soubor ještě nikde není
        assertNull(assertIs<ZalohaVysledek.Ok<PrehledZalohy>>(c.zaloha.posledni()).hodnota.posledni)
        assertIs<ZalohaVysledek.Ok<Unit>>(c.zaloha.zkontrolujUlozenou(z.info, z.bajty.copyOf()))
        val po = assertIs<ZalohaVysledek.Ok<PrehledZalohy>>(c.zaloha.posledni()).hodnota
        assertEquals(PotvrzeniZalohy.ZKONTROLOVANO, po.posledni!!.potvrzeni)
        assertEquals(z.info.vytvoreno, po.posledni!!.vytvoreno)
        assertEquals(z.info.otisk, po.posledni!!.otisk)
        assertEquals(z.info.trzbaMax, po.posledni!!.trzbaMax)
        assertEquals(0L, po.trzebOdPosledni)
        // další tržba po záloze
        TestDb(c.driver, pg).trzba()
        assertEquals(1L, assertIs<ZalohaVysledek.Ok<PrehledZalohy>>(c.zaloha.posledni()).hodnota.trzebOdPosledni)
        // sdílení přepíše potvrzení
        assertIs<ZalohaVysledek.Ok<Unit>>(c.zaloha.potvrdSdilenou(z.info))
        val sdilena = assertIs<ZalohaVysledek.Ok<PrehledZalohy>>(c.zaloha.posledni()).hodnota
        assertEquals(PotvrzeniZalohy.SDILENO, sdilena.posledni!!.potvrzeni)
    }

    @Test
    fun jinyObsahPoUlozeniJeNeshoda() = sCore { adresar ->
        pripravNaplnenou(adresar)
        val c = Otevirac(adresar).ok()
        val z = c.vytvorNeboNull() ?: return@sCore
        val zmeneny = z.bajty.copyOf().also { it[it.size / 2] = (it[it.size / 2] + 1).toByte() }
        assertEquals(ZalohaVysledek.Neshoda, c.zaloha.zkontrolujUlozenou(z.info, zmeneny))
        assertEquals(ZalohaVysledek.Neshoda, c.zaloha.zkontrolujUlozenou(z.info, z.bajty.copyOf(z.bajty.size - 1)))
        assertNull(assertIs<ZalohaVysledek.Ok<PrehledZalohy>>(c.zaloha.posledni()).hodnota.posledni)
    }

    @Test
    fun neplatnaInfoANeplatnyZaznam() = sCore { adresar ->
        pripravNaplnenou(adresar)
        val c = Otevirac(adresar).ok()
        val spatna = InfoZalohy("x.zip", 5, "nesmysl", 1)
        assertEquals(ZalohaVysledek.KontrolaSelhala, c.zaloha.potvrdSdilenou(spatna))
        // neplatná hodnota v nastavení = žádná záloha
        c.zapis.zapis { konfiguraceQueries.ulozitNastaveni("zaloha.posledni", "1;5;abc") }
        assertNull(assertIs<ZalohaVysledek.Ok<PrehledZalohy>>(c.zaloha.posledni()).hodnota.posledni)
    }

    @Test
    fun zavrenaDbVraciDbNedostupna() = sCore { adresar ->
        pripravNaplnenou(adresar)
        val c = Otevirac(adresar).ok()
        c.zavri()
        assertIs<ZalohaVysledek.DbNedostupna>(c.zaloha.posledni())
        if (c.podporovano()) {
            assertIs<ZalohaVysledek.DbNedostupna>(c.zaloha.vytvor())
            assertEquals(emptyList(), zbytkySnimku(adresar, pg))
        }
    }

    @Test
    fun zavreniDbBehemBaleniZalohuNerozbijeASnimekSmaze() = sCore { adresar ->
        pripravNaplnenou(adresar)
        val c = Otevirac(adresar).ok()
        if (!c.podporovano()) return@sCore
        val zavora = Zavora()
        val z = zaloha(c) { priZabaleni = zavora::pockej }
        val vytvoreni = async(Dispatchers.Default) { z.vytvor() }
        cekejNa { zavora.cekaji > 0 }
        c.zavri()
        zavora.otevrena = true
        val v = vytvoreni.await()
        assertTrue(v is ZalohaVysledek.Ok || v is ZalohaVysledek.DbNedostupna || v is ZalohaVysledek.Chyba, "$v")
        assertEquals(emptyList(), zbytkySnimku(adresar, pg))
    }

    // --- souběh ---

    @Test
    fun soubehSProdejemAFrontou() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        if (!c.podporovano()) return@sCore
        val prodeje = (1..30).map { async(Dispatchers.Default) { c.prodej.prodejHotove(listOf(pol()), h(4_500)) } }
        val zalohy = (1..3).map { async(Dispatchers.Default) { c.zaloha.vytvor() } }
        prodeje.awaitAll().forEach { it.ok() }
        val vytvorene = zalohy.awaitAll().map { assertIs<ZalohaVysledek.Ok<VytvorenaZaloha>>(it).hodnota }
        val konec = TestDb(c.driver, pg).maxId("trzba")
        assertEquals(30L, konec)
        for (z in vytvorene) {
            assertTrue(z.info.trzbaMax in 0..konec)
            val (kopie, adr) = rozbalDoAdresare(c.uloziste, z.bajty, pg)
            try {
                // ids tržeb jsou souvislá: počet řádků ve snímku = největší id (snímek je konzistentní řez)
                val obsah = precti(kopie, SouborDb(pg).db)
                assertEquals(z.info.trzbaMax, obsah.tabulky.getValue("trzba").size.toLong())
            } finally {
                platforma.smaz(adr)
            }
        }
        assertEquals(emptyList(), zbytkySnimku(adresar, pg))
    }

    // --- PRODUKCE: trezor a odložené DB v manifestu ---

    @Test
    fun manifestPrinasiStavTrezoruAPocetOdlozenych() = sCore { adresar ->
        pripravProdukci(adresar) { it.provoz() }
        odlozProdukci(adresar)
        val o = Otevirac(adresar)
        val c = o.prod()
        if (!c.podporovano()) return@sCore
        fun manifest(z: VytvorenaZaloha) = ManifestZalohy.parse(c.uloziste.baleni.zkontroluj(z.bajty).manifest)

        // bez zapsaného stavu: chybi
        val prvni = manifest(c.vytvorNeboNull()!!)
        assertEquals(TrezorStavZalohy.CHYBI, prvni.trezorStav)
        assertEquals("PRODUKCE", prvni.prostredi)
        assertEquals(1, prvni.odlozeneDb)
        // se stavy řady: ok
        o.trezor.ulozStavRady(EetEnvironment.PRODUKCE, StavRady(2027, 1, 5))
        o.trezor.ulozStavRady(EetEnvironment.PRODUKCE, StavRady(2027, 2, 9))
        val ok = manifest(c.vytvorNeboNull()!!)
        assertEquals(TrezorStavZalohy.OK, ok.trezorStav)
        val stavy = ok.trezor.map { Triple(it.rok, it.z, it.posledni) }
        assertEquals(listOf(Triple(2027, 1, 5L), Triple(2027, 2, 9L)), stavy)
        // nedostupný trezor zálohu nezastaví
        o.trezor.stavyVysledek = Trezor.Nedostupny(-1004)
        val nedostupny = manifest(c.vytvorNeboNull()!!)
        assertEquals(TrezorStavZalohy.NEDOSTUPNY, nedostupny.trezorStav)
        assertEquals(emptyList(), nedostupny.trezor)
        o.trezor.stavyVysledek = null
        o.trezor.hazet = setOf("stavyRady")
        assertEquals(TrezorStavZalohy.NEDOSTUPNY, manifest(c.vytvorNeboNull()!!).trezorStav)
    }

    // --- log ---

    @Test
    fun logNeobsahujeCestyNazvyAniOtisky() = sCore { adresar ->
        pripravNaplnenou(adresar)
        val zachyt = TestLogWriter(Severity.Verbose)
        val o = Otevirac(adresar, logger = Logger(StaticConfig(Severity.Verbose, listOf(zachyt))))
        o.cteni = { puvodni ->
            { n ->
                if (".zaloha" in n.nazev) {
                    throw ChybaSouboruException(ChybaSouboruException.EIO, ChybaSouboruException.POSIX, false)
                }
                puvodni(n)
            }
        }
        val c = o.ok()
        if (!c.podporovano()) return@sCore
        assertIs<ZalohaVysledek.Chyba>(c.zaloha.vytvor())
        val radky = zachyt.logs.map { it.message }.filter { "Záloha" in it }
        assertTrue(radky.isNotEmpty(), "chyba zálohy se loguje")
        assertTrue(radky.single().endsWith("ChybaSouboruException"), radky.single())
        for (r in zachyt.logs.map { it.message }) {
            assertTrue(adresar !in r && "pokladna-" !in r && ".zip" !in r && "manifest" !in r, r)
        }
    }
}
