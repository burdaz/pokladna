package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.db.ChybaSouboruException
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.PragmyDb
import cz.ok3nko.pokladna.core.db.SouborDb
import cz.ok3nko.pokladna.core.db.dotazLong
import cz.ok3nko.pokladna.core.db.dotazString
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.db.vAdresari
import cz.ok3nko.pokladna.core.platform.FakeHodiny
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * iOS po výměně DB při obnově (docs/53 kap. 4.2, 5): vyměněná DB je bez `-wal`/`-shm`/`-journal` v režimu `DELETE`
 * a běžné otevření (`IosDriverFactory.otevri`, SQLiter) ji vrátí do WAL se sdíleným indexem (`locking_mode` NORMAL,
 * ne `EXCLUSIVE` z driveru kopie): pragmy na čtecím spojení, souběžné čtení jiným spojením a opakované otevření.
 */
class ObnovaPoVymeneIosTest {
    private val pg = EetEnvironment.PLAYGROUND
    private val nazev = SouborDb(pg).nazev

    @Test
    fun poObnoveBezneOtevreniSWalACtecimSpojenim() = sCore { a ->
        pripravNaplnenou(a)
        val c = Otevirac(a).ok()
        val zip = assertNotNull(c.vytvorNeboNull(), "záloha na iOS").bajty
        val data = c.dataTrzeb()
        c.zavri()
        val novy = platforma.novyAdresar()
        try {
            obnovOk(novy, CAS_ZALOHY, zip, pg)
            val po = platforma.vypis(novy)
            val pomocne = po.filter { it.endsWith("-wal") || it.endsWith("-shm") || it.endsWith("-journal") }
            assertEquals(emptyList(), pomocne, "po výměně: $po")
            val hlavicka = platforma.cti("$novy/$nazev")
            assertEquals(listOf<Byte>(1, 1), listOf(hlavicka[18], hlavicka[19]), "vyměněná DB v režimu DELETE")
            val c2 = Otevirac(novy, FakeHodiny(CAS_ZALOHY)).ok(pg)
            try {
                // mimo transakci = čtecí spojení SQLiteru
                assertEquals(
                    emptyList(),
                    PragmyDb.porovnejNaSpojeni(c2.driver, PragmyDb.OCEKAVANE + PragmyDb.FULLFSYNC),
                )
                assertEquals("normal", c2.driver.dotazString("PRAGMA locking_mode"))
                val soubory = platforma.vypis(novy)
                val walAShm = "$nazev-wal" in soubory && "$nazev-shm" in soubory
                assertTrue(walAShm, "běžný WAL se sdíleným indexem: $soubory")
                assertEquals(data, c2.dataTrzeb())
                // jiné spojení (jen pro čtení) čte souběžně s otevřenou pokladnou
                val trzeb = c2.driver.dotazLong("SELECT count(*) FROM trzba")
                val jine = platforma.uloziste(novy).otevriJenProCteni(SouborDb(pg).db).use {
                    it.dotaz("SELECT count(*) FROM trzba").single().single()
                }
                assertEquals(trzeb.toString(), jine)
            } finally {
                c2.zavri()
            }
            // další běžné otevření po zavření
            val c3 = Otevirac(novy, FakeHodiny(CAS_ZALOHY)).ok(pg)
            try {
                assertEquals(data, c3.dataTrzeb())
                assertEquals("wal", c3.driver.dotazString("PRAGMA journal_mode"))
            } finally {
                c3.zavri()
            }
        } finally {
            platforma.smaz(novy)
        }
    }

    /** Produkční čtení souboru DB pro zálohu: odkaz, chybějící soubor a adresář = [ChybaSouboruException]. */
    @Test
    fun cteniDbSouboruOdmitneOdkazAChybejici() = vAdresari { a ->
        val snimek = SouborDb(pg).snimekZalohy
        val k = BaleniZipKontejner(KompreseZlibIos, ::Sha256CommonCrypto, CteniDbSouboruIos(a))
        val e = assertFailsWith<ChybaSouboruException> { k.otiskSouboru(snimek) }
        assertEquals(ChybaSouboruException.ENOENT, e.kod)
        platforma.zapis("$a/cizi.db", ByteArray(10) { 1 })
        platforma.symlink("$a/${snimek.nazev}", "$a/cizi.db")
        assertFailsWith<ChybaSouboruException> { k.otiskSouboru(snimek) }
        assertFailsWith<ChybaSouboruException> { k.zabal(ByteArray(0), snimek, CAS_ZALOHY) }
        val vAdresari = SouborDb(pg).db
        platforma.mkdir("$a/${vAdresari.nazev}")
        assertFailsWith<ChybaSouboruException> { k.otiskSouboru(vAdresari) }
        // regulární soubor přes víc bloků (64 KiB) = otisk celého obsahu
        val obsah = ByteArray(200_001) { (it % 249).toByte() }
        val tmp = SouborDb(pg).obnovaTmp
        platforma.zapis("$a/${tmp.nazev}", obsah)
        val o = k.otiskSouboru(tmp)
        assertEquals(obsah.size.toLong(), o.bajtu)
        assertEquals(shaTest(obsah), o.sha256)
    }
}
