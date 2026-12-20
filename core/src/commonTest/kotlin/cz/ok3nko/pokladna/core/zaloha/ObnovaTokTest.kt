package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.cekejNa
import cz.ok3nko.pokladna.core.db.dotazLong
import cz.ok3nko.pokladna.core.db.dotazString
import cz.ok3nko.pokladna.core.db.h
import cz.ok3nko.pokladna.core.db.ok
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.pol
import cz.ok3nko.pokladna.core.db.realne
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.fronta.FrontaTest
import cz.ok3nko.pokladna.core.fronta.NastaveniFronty
import cz.ok3nko.pokladna.core.fronta.prijatoPg
import cz.ok3nko.pokladna.core.fronta.skript
import cz.ok3nko.pokladna.core.fronta.stavyTrzeb
import cz.ok3nko.pokladna.core.model.Spoustec
import kotlinx.coroutines.delay
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull

/**
 * Celý tok po obnově až k POK přes fake FS (docs/43 kap. 6.2): `CEKA` ze zálohy odejde s `prvni_zaslani = 0` a týmiž
 * Daty, nová tržba dostane nové číslo (žádné se neopakuje); i pro obnovu na témže telefonu, kde klíč zůstal v úložišti.
 * Odesílání do PRODUKCE je do brány B-2 vypnuté, proto tok běží v PLAYGROUNDu; volba nového Z v PRODUKCI má test
 * ([ObnovaVolbaZTest]). Na iOS (balení stub) se přeskočí.
 */
class ObnovaTokTest {
    private val pg = EetEnvironment.PLAYGROUND

    private suspend fun PokladnaCore.odesli() {
        realne { fronta.zpracuj(Spoustec.RUCNE) }
        cekejNa { !frontaImpl.pruchodBezi }
        realne { delay(200) }
        cekejNa { !frontaImpl.pruchodBezi }
    }

    private fun PokladnaCore.pokusy(kde: String) = driver.dotazLong("SELECT count(*) FROM pokus_odeslani WHERE $kde")

    private fun tok(stejnyTelefon: Boolean) = sCore { a ->
        // starý telefon: certifikát s klíčem ve fake úložišti a jedna čekající tržba, záloha ze skutečné DB
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 0, cert = false) { t ->
            vlozCertifikat(t)
            t.trzba()
        }
        val zip = c.vytvorNeboNull()?.bajty
        val dataZalohy = c.driver.dotazString("SELECT data_xml FROM trzba WHERE id = 1")
        val cisloZalohy = c.driver.dotazString("SELECT porad_cis FROM trzba WHERE id = 1")
        c.zavri()
        if (zip == null) return@sCore
        val novy = platforma.novyAdresar()
        try {
            // nový telefon: stejné fake úložiště klíčů (klíč zůstal, nebo ho obsluha naimportovala), prázdná DB
            val o2 = Otevirac(novy, f.hodiny, trezor = if (stejnyTelefon) f.o.trezor else Otevirac(novy).trezor)
            o2.eet = f.eet.parametry
            o2.fronta = NastaveniFronty()
            assertIs<OtevreniVysledek.Ok>(o2.otevri(pg)).core.zavri()
            val ob = ObnovaZalohyDb(platforma.uloziste(novy), pg, f.hodiny, 0, null)
            val n = assertIs<ObnovaVysledek.Ok<NahledObnovy>>(ob.nacti(zip)).hodnota
            assertIs<ObnovaVysledek.Ok<VysledekObnovy>>(ob.obnov(n.token))
            val c2 = o2.ok(pg)
            try {
                // čekající tržba ze zálohy má umělý pokus, takže první skutečné odeslání je `prvni_zaslani = 0`
                val umelych = c2.pokusy("stav = 'PRERUSENO' AND trzba_id = 1")
                assertEquals(1L, umelych, "umělý pokus s certifikátem platným při záloze")
                val umelyUuid = c2.driver.dotazString("SELECT uuid_zpravy FROM pokus_odeslani WHERE stav = 'PRERUSENO'")
                val umelyOdesl = c2.driver.dotazLong("SELECT dat_odesl FROM pokus_odeslani WHERE stav = 'PRERUSENO'")
                f.odesilac.skript(prijatoPg())
                c2.odesli()
                assertEquals(listOf("POTVRZENA"), c2.stavyTrzeb())
                assertEquals(
                    0L,
                    c2.driver.dotazLong("SELECT prvni_zaslani FROM pokus_odeslani WHERE stav = 'PRIJATO'"),
                )
                // skutečné odeslání má vlastní UUID zprávy a vlastní čas, ne ty z umělého pokusu
                val uuidPrijato = c2.driver.dotazString("SELECT uuid_zpravy FROM pokus_odeslani WHERE stav = 'PRIJATO'")
                assertNotEquals(umelyUuid, uuidPrijato)
                val odeslPrijato = c2.driver.dotazLong("SELECT dat_odesl FROM pokus_odeslani WHERE stav = 'PRIJATO'")
                assertNotEquals(umelyOdesl, odeslPrijato)
                val dataPo = c2.driver.dotazString("SELECT data_xml FROM trzba WHERE id = 1")
                assertEquals(dataZalohy, dataPo, "stejná Data")
                // nová tržba po obnově: nové číslo, žádné se neopakuje
                c2.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
                val ruznych = c2.driver.dotazLong("SELECT count(DISTINCT porad_cis) FROM trzba")
                assertEquals(2L, ruznych)
                assertNotEquals(cisloZalohy, c2.driver.dotazString("SELECT porad_cis FROM trzba WHERE id = 2"))
                assertNotNull(c2.pokusy("1 = 1"))
            } finally {
                c2.zavri()
            }
        } finally {
            platforma.smaz(novy)
        }
    }

    @Test
    fun cekajiciTrzbaOdejdeJakoOpakovanaANovaDostaneNoveCislo() = tok(stejnyTelefon = false)

    @Test
    fun obnovaNaTemzeTelefonuKdeKlicZustalOdesilaHned() = tok(stejnyTelefon = true)
}
