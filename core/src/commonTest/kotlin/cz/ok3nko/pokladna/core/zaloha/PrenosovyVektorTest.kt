@file:OptIn(ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.core.zaloha

import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import co.touchlab.kermit.StaticConfig
import co.touchlab.kermit.TestLogWriter
import cz.ok3nko.eet.format.PragueTime
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.SouborDb
import cz.ok3nko.pokladna.core.db.cekejNa
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.radky
import cz.ok3nko.pokladna.core.db.realne
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.fronta.FakeEet
import cz.ok3nko.pokladna.core.fronta.NastaveniFronty
import cz.ok3nko.pokladna.core.fronta.prijatoPg
import cz.ok3nko.pokladna.core.fronta.skript
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.core.platform.FakeHodiny
import kotlinx.coroutines.delay
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Obnova přenosového vektoru ([PrenosovyVektor], docs/53 kap. 5): záloha z `BaleniZip` (Android) se obnoví na každé
 * platformě (na iOS přes ZIP kontejner nad zlib). Data tržeb se přenesou **bajt po bajtu**, validátor je sestaví znovu
 * v čase `Europe/Prague` nezávisle na pásmu procesu, `CEKA` zůstanou čekat (první odeslání bude opakováním), otevřená
 * QR propadne, storno drží vazbu; `aplikace = 300` projde s verzí 300 a s 299 skončí `NovejsiVerze`.
 */
class PrenosovyVektorTest {
    private val pg = PrenosovyVektor.PG

    @Test
    fun vektorMaOcekavanouVelikost() {
        assertEquals(PrenosovyVektorV1.BAJTU, PrenosovyVektor.zip().size)
    }

    @Test
    fun verzeAplikace300Projde299JeNovejsi() = sCore { _ ->
        val zip = PrenosovyVektor.zip()
        val (v, a) = nactiDoNovehoTelefonu(zip, verzeAplikace = 300)
        platforma.smaz(a)
        assertIs<ObnovaVysledek.Ok<NahledObnovy>>(v, kodVysledku(v))
        val (v2, a2) = nactiDoNovehoTelefonu(zip, verzeAplikace = 299)
        platforma.smaz(a2)
        assertEquals(ObnovaVysledek.NovejsiVerze, v2)
    }

    @Test
    fun obnovaPreneseEvidenci() = obnova(null)

    @Test
    fun obnovaNezavisiNaPasmuProcesu() = obnova("Pacific/Kiritimati")

    @Test
    fun obnovaNezavisiNaPasmuProcesuZapad() = obnova("America/Los_Angeles")

    private fun obnova(pasmo: String?) = sCore { a ->
        val predchozi = pasmo?.let { nastavPasmoProcesu(it) }
        try {
            val zip = PrenosovyVektor.zip()
            val zdroj = zdrojovaEvidence(zip)
            val zachyt = TestLogWriter(Severity.Warn)
            val log = Logger(StaticConfig(Severity.Warn, listOf(zachyt)))
            val o = ObnovaZalohyDb(platforma.uloziste(a), pg, FakeHodiny(CAS_ZALOHY), PrenosovyVektor.APLIKACE, log)
            val n = o.nahled(zip) // validátor Data sestavil znovu a shodují se
            assertEquals(3L, n.pocetTrzeb)
            assertEquals(2L, n.ceka)
            val v = o.obnov(n.token)
            val popis = "${kodVysledku(v)} ${zachyt.logs.map { it.message }}"
            val hodnota = assertIs<ObnovaVysledek.Ok<VysledekObnovy>>(v, popis).hodnota
            assertEquals(1, hodnota.propadlychQr, "rozpracovaná QR propadne")
            assertEquals(PrenosovyVektor.ID_ZALOHY, hodnota.idZalohy)
            overObnovenou(a, zdroj)
        } finally {
            if (pasmo != null) nastavPasmoProcesu(predchozi)
        }
    }

    /**
     * Po obnově vektoru odejdou obě `CEKA` (storno a prodej) přes falešný FS jako **opakování** (`prvni_zaslani=0`,
     * docs/43 kap. 2.5) s novým `uuid_zpravy` a Daty beze změny; potvrzená tržba se znovu neposílá.
     */
    @Test
    fun cekajiciOdejdouJakoOpakovaniSeStejnymiDaty() = sCore { a ->
        val zip = PrenosovyVektor.zip()
        val hodiny = FakeHodiny(CAS_ZALOHY)
        val o = ObnovaZalohyDb(platforma.uloziste(a), pg, hodiny, PrenosovyVektor.APLIKACE, null)
        val n = o.nahled(zip)
        assertIs<ObnovaVysledek.Ok<VysledekObnovy>>(o.obnov(n.token), "obnova")
        val dataPred = dotaz(a, DATA, 2)
        val umele = dotaz(a, "SELECT uuid_zpravy FROM pokus_odeslani WHERE stav = 'PRERUSENO' ORDER BY id", 1)
        assertEquals(2, umele.size, "umělý pokus pro obě CEKA")
        val eet = FakeEet(pg)
        val ot = Otevirac(a, hodiny).also {
            it.eet = eet.parametry
            it.fronta = NastaveniFronty()
        }
        val c = ot.ok(pg)
        try {
            eet.odesilac.skript(prijatoPg())
            realne { c.fronta.zpracuj(Spoustec.RUCNE) }
            cekejNa { !c.frontaImpl.pruchodBezi }
            realne { delay(200) }
            cekejNa { !c.frontaImpl.pruchodBezi }
            val odeslane = eet.odesilac.odeslane.load()
            assertEquals(2, odeslane.size, "odejdou jen dvě CEKA, potvrzená ne")
            assertTrue(odeslane.none { it.prvniZaslani }, "zpráva nese prvni_zaslani=false")
            assertTrue(odeslane.none { it.uuidZpravy in umele || it.uuidZpravy == PrenosovyVektor.UUID_POTVRZENA })
            assertEquals(listOf("POTVRZENA", "POTVRZENA", "POTVRZENA"), c.driver.radky(STAVY, 1))
            val prijate = c.driver.radky(
                "SELECT uuid_zpravy, prvni_zaslani FROM pokus_odeslani WHERE stav = 'PRIJATO' AND uuid_zpravy <> '" +
                    PrenosovyVektor.UUID_POTVRZENA + "' ORDER BY id",
                2,
            )
            assertEquals(odeslane.map { "${it.uuidZpravy}|0" }, prijate)
            assertEquals(dataPred, c.driver.radky(DATA, 2), "Data po odeslání beze změny")
        } finally {
            c.zavri()
        }
    }

    /**
     * Tržby (`porad_cis|typ|stav|pok|hex(data_xml)|dat_trzby`), číslo rezervace, vazba storna a pokus potvrzené tržby
     * (`uuid|stav|prvni_zaslani|pok|dat_odesl|dat_prij`) z DB uvnitř vektoru.
     */
    private class Evidence(
        val trzby: List<String>,
        val rezervace: String,
        val vazba: List<String>,
        val potvrzeny: List<String>,
    )

    private fun dotaz(adresar: String, sql: String, sloupcu: Int): List<String> =
        platforma.uloziste(adresar).otevriJenProCteni(SouborDb(pg).db).use { s ->
            s.dotaz(sql).map { r -> r.take(sloupcu).joinToString("|") { it ?: "-" } }
        }

    private fun evidence(adresar: String, rezervace: String) =
        Evidence(dotaz(adresar, TRZBY, 6), rezervace, dotaz(adresar, VAZBA, 2), dotaz(adresar, POTVRZENY, 6))

    private fun zdrojovaEvidence(zip: ByteArray): Evidence {
        val pomocny = platforma.novyAdresar()
        val (_, adresar) = rozbalDoAdresare(platforma.uloziste(pomocny), zip, pg)
        try {
            val rezervace = dotaz(adresar, "SELECT porad_cis FROM rezervace_qr", 1).single()
            val stav = dotaz(adresar, "SELECT stav FROM cislo_dokladu WHERE porad_cis = '$rezervace'", 1)
            assertEquals(listOf("REZERVOVANO"), stav, "vektor: otevřená QR rezervace")
            val pokusy = dotaz(adresar, "SELECT count(*) FROM pokus_odeslani WHERE trzba_id <> 1", 1)
            assertEquals(listOf("0"), pokusy, "vektor: storno a CEKA bez pokusu")
            return evidence(adresar, rezervace)
        } finally {
            platforma.smaz(adresar)
            platforma.smaz(pomocny)
        }
    }

    private fun overObnovenou(a: String, zdroj: Evidence) {
        val po = evidence(a, zdroj.rezervace)
        // Data, stavy, POK a čas tržby beze změny (data_xml přes hex = bajt po bajtu)
        assertEquals(zdroj.trzby, po.trzby)
        assertEquals(
            listOf("PRODEJ|POTVRZENA", "STORNO|CEKA", "PRODEJ|CEKA"),
            po.trzby.map { it.split("|").let { s -> "${s[1]}|${s[2]}" } },
        )
        assertEquals(zdroj.vazba, po.vazba, "storno s vazbou na původní tržbu")
        assertEquals(1, po.vazba.size)
        // pokus potvrzené tržby (UUID, POK, dat_odesl, dat_prij) beze změny
        assertEquals(zdroj.potvrzeny, po.potvrzeny, "pokus potvrzené tržby")
        assertEquals(1, po.potvrzeny.size)
        val p = po.potvrzeny.single().split("|")
        assertEquals(listOf(PrenosovyVektor.UUID_POTVRZENA, "PRIJATO", "1"), p.take(3))
        assertTrue(p[3] != "-" && p[5] != "-", "POK a dat_prij: $p")
        // dat_trzby v Datech je v čase ČR (+01:00 v zimě), ne v pásmu procesu
        val data = dotaz(a, "SELECT data_xml, dat_trzby FROM trzba ORDER BY id", 2)
        for (radek in data) {
            val (xml, cas) = radek.split("|")
            assertTrue("dat_trzby=\"${PragueTime.format(cas.toLong())}\"" in xml, xml)
            assertTrue("dat_trzby=\"2027-01-15T09:00:00+01:00\"" in xml, xml)
        }
        // CEKA bez skutečného pokusu: jen umělý přerušený pokus z obnovy → první odeslání bude opakováním
        // (umělý pokus má prvni_zaslani = 1, skutečné odeslání pak 0)
        assertEquals(listOf("CEKA|PRERUSENO|1", "CEKA|PRERUSENO|1"), dotaz(a, POKUSY_CEKA, 3))
        assertEquals(listOf("0"), dotaz(a, CEKA_BEZ_POKUSU, 1))
        // otevřená QR rezervace → PROPADLO
        assertEquals(
            listOf("PROPADLO"),
            dotaz(a, "SELECT stav FROM cislo_dokladu WHERE porad_cis = '${zdroj.rezervace}'", 1),
        )
    }

    private companion object {
        const val POKUSY_CEKA = "SELECT t.stav_eet, p.stav, p.prvni_zaslani FROM pokus_odeslani p JOIN trzba t " +
            "ON t.id = p.trzba_id WHERE t.stav_eet = 'CEKA' ORDER BY p.id"
        const val CEKA_BEZ_POKUSU = "SELECT count(*) FROM trzba t WHERE stav_eet = 'CEKA' AND NOT EXISTS " +
            "(SELECT 1 FROM pokus_odeslani p WHERE p.trzba_id = t.id)"
        const val TRZBY = "SELECT porad_cis, typ, stav_eet, pok, hex(data_xml), dat_trzby FROM trzba ORDER BY porad_cis"
        const val VAZBA = "SELECT s.porad_cis, p.porad_cis FROM trzba s JOIN trzba p ON s.puvodni_trzba_id = p.id " +
            "AND s.puvodni_porad_cis = p.porad_cis WHERE s.typ = 'STORNO'"
        const val POTVRZENY = "SELECT p.uuid_zpravy, p.stav, p.prvni_zaslani, p.pok, p.dat_odesl, p.dat_prij " +
            "FROM pokus_odeslani p JOIN trzba t ON t.id = p.trzba_id WHERE t.stav_eet = 'POTVRZENA' ORDER BY p.id"
        const val DATA = "SELECT id, hex(data_xml) FROM trzba ORDER BY id"
        const val STAVY = "SELECT stav_eet FROM trzba ORDER BY id"
    }
}
