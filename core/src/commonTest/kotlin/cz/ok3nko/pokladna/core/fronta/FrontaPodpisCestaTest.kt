@file:OptIn(kotlin.concurrent.atomics.ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.core.fronta

import cz.ok3nko.eet.api.EetEnvironment.PLAYGROUND
import cz.ok3nko.eet.api.EetResult
import cz.ok3nko.eet.api.PodpisOdpovedi
import cz.ok3nko.eet.xml.EetResponseParser
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.cas.VypocetCasu
import cz.ok3nko.pokladna.core.db.EIC
import cz.ok3nko.pokladna.core.db.dotazLong
import cz.ok3nko.pokladna.core.db.h
import cz.ok3nko.pokladna.core.db.ok
import cz.ok3nko.pokladna.core.db.pol
import cz.ok3nko.pokladna.core.db.radky
import cz.ok3nko.pokladna.core.db.realne
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.fronta.OdpovedPgVektor.DAT_PRIJ
import cz.ok3nko.pokladna.core.fronta.OdpovedPgVektor.POK
import cz.ok3nko.pokladna.core.fronta.OdpovedPgVektor.UUID
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.rada.KontrolaHodin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * docs/37 kap. 8.2, 8.3, 10.3: celá cesta PLAYGROUND přes frontu se **skutečnou podepsanou odpovědí PG** (vektor
 * `a_prijato`) – fake odesílač vrátí výsledek parseru s prostředím PLAYGROUND (jako `KtorEetOdesilac.mapuj`), fronta
 * vezme ověření ze skutečného zdroje (`zdrojOvereniPro`). Zpráva nese UUID vektoru (injektované
 * `NastaveniFronty.uuid`), tržba vzniká prodejem krátce před `dat_prij` vektoru (hodiny zařízení = čas FS).
 */
class FrontaPodpisCestaTest {
    private companion object {
        /** Jiné platné UUID (první pokus, odpověď jiné zprávy). */
        const val JINE_UUID = "3f1a2b4c-5d6e-4f70-8a9b-0c1d2e3f4a5b"

        /**
         * Prodej 5 s před přijetím na FS, nejdřív ale na hranici verze: ta se při vydání posouvá za pevný čas vektoru
         * a dřívější prodej by odmítla. Tržba s pozdějším časem se odesílá stejně.
         */
        val DAT_TRZBY = maxOf(DAT_PRIJ - 5, KontrolaHodin.MIN_CAS_KODU_S)
    }

    /** Skutečná odpověď s pozměněným bajtem v Body (poslední hex číslice POK) – podpis Body nesedí. */
    private val teloPozmenene: String = OdpovedPgVektor.telo.replace(POK, POK.dropLast(4) + "0-ff").also {
        check(it != OdpovedPgVektor.telo)
    }

    private fun parsuj(telo: String) = EetResponseParser.parse(200, telo, "tx", PLAYGROUND)

    /** Fronta PG s UUID zpráv podle [uuid] (poslední se opakuje), tržba prodejem v [DAT_TRZBY]. */
    private suspend fun FrontaTest.sProdejem(vararg uuid: String): Pair<PokladnaCore, TrzbaId> {
        var i = 0
        hodiny.cas = DAT_TRZBY
        val c = otevri(
            trzeb = 0,
            nastaveni = NastaveniFronty(pasivni = true, uuid = { uuid[minOf(i++, uuid.size - 1)] }),
        )
        val t = realne { c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok() }
        assertEquals(DAT_TRZBY, t.datTrzby)
        hodiny.cas = DAT_PRIJ // hodiny zařízení = čas FS při odeslání
        return c to t.id
    }

    private fun PokladnaCore.pokusyPodpis() = driver.radky(
        "SELECT stav, duvod, pok, dat_prij, prvni_zaslani, podpis_overen, odchylka_casu_s FROM pokus_odeslani " +
            "ORDER BY id",
        7,
    )

    private fun PokladnaCore.trzbaPok() = driver.radky("SELECT stav_eet, pok, dat_prij FROM trzba ORDER BY id", 3)

    private fun PokladnaCore.datPrijOvereny(): Long? = driver.dotazLong(
        "SELECT dat_prij FROM pokus_odeslani WHERE stav = 'PRIJATO' AND odchylka_casu_s IS NOT NULL " +
            "AND abs(odchylka_casu_s) <= ${VypocetCasu.MEZ_DB_S} " +
            "AND (podpis_overen IS 1 OR (SELECT prostredi FROM db_info WHERE id = 1) IS 'PLAYGROUND') " +
            "ORDER BY dat_prij DESC LIMIT 1",
    )

    /** Řádky logu úrovně W. */
    private fun LogFronty.varovani() = zaznamy.load().filter { it.startsWith("Warn ") }

    /**
     * Skutečná podepsaná odpověď → `Overen` → zdroj `true` → `POTVRZENA`, `podpis_overen = 1`; POK a `dat_prij`
     * z odpovědi v tržbě i pokusu. Hlídání času (docs/29): v PG se měří (`odchylka_casu_s`, `datPrijOvereny`),
     * ale `casFs` se nezapisuje (jen PRODUKCE, `HlidaniCasuZaklad.ulozitCasFs`, `StavRadyTrezor.poPrijeti`).
     * Bez logu W k podpisu.
     */
    @Test
    fun skutecnaOdpovedPgPotvrdiSPodpisOveren1() = sCore { a ->
        val f = FrontaTest(a)
        val (c, _) = f.sProdejem(UUID)
        val r = parsuj(OdpovedPgVektor.telo)
        assertIs<PodpisOdpovedi.Overen>(assertIs<EetResult.Prijato>(r).podpis)
        f.odesilac.skript({ z ->
            assertEquals(UUID, z.uuidZpravy)
            r
        })
        assertEquals(VysledekDavky.Hotovo, realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(listOf("POTVRZENA|$POK|$DAT_PRIJ"), c.trzbaPok())
        assertEquals(listOf("PRIJATO|∅|$POK|$DAT_PRIJ|1|1|0"), c.pokusyPodpis())
        assertEquals(DAT_PRIJ, c.datPrijOvereny())
        assertNull(c.stavRady.casFs, "PG casFs nepoužívá")
        assertTrue(f.o.trezor.casyFs.isEmpty())
        assertEquals(emptyList(), f.log.varovani().filter { "Podpis" in it }, f.log.text())
    }

    /**
     * Táž odpověď s jedním pozměněným bajtem v podepsaném Body: `Neoveren(DIGEST)` → zdroj `false` → PG podle Q1 A
     * `POTVRZENA` s `podpis_overen = 0` a log W s důvodem (bez POK, UUID, EIČ a Dat – kap. 8.3).
     */
    @Test
    fun pozmenenyBajtVBodyPotvrdiSPodpisOveren0ALogW() = sCore { a ->
        val f = FrontaTest(a)
        val (c, t) = f.sProdejem(UUID)
        val r = assertIs<EetResult.Prijato>(parsuj(teloPozmenene))
        val podpis = assertIs<PodpisOdpovedi.Neoveren>(r.podpis)
        val pok = r.pok
        assertEquals(POK.dropLast(4) + "0-ff", pok)
        f.odesilac.skript({ r })
        assertEquals(VysledekDavky.Hotovo, realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(listOf("POTVRZENA|$pok|$DAT_PRIJ"), c.trzbaPok())
        assertEquals(listOf("PRIJATO|∅|$pok|$DAT_PRIJ|1|0|0"), c.pokusyPodpis())
        val w = f.log.varovani().filter { "Podpis odpovědi FS" in it }
        assertEquals(listOf("Warn Fronta Podpis odpovědi FS neověřen: ${podpis.duvod} "), w, f.log.text())
        assertEquals("DIGEST", podpis.duvod.name)
        bezCitlivychHodnot(f, c, t, listOf(pok, POK))
    }

    /**
     * Opakování: první pokus nedoručen, druhý (nové UUID, `prvni_zaslani = 0`) dostane skutečnou podepsanou odpověď →
     * `POTVRZENA`, `podpis_overen = 1`; měření času se u opakování nezapíše (`odchylka_casu_s` NULL).
     */
    @Test
    fun opakovaniSeSkutecnouOdpovediPotvrdi() = sCore { a ->
        val f = FrontaTest(a)
        val (c, _) = f.sProdejem(JINE_UUID, UUID)
        f.odesilac.skript(nedoruceno, { parsuj(OdpovedPgVektor.telo) })
        assertIs<VysledekDavky.Backoff>(realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(listOf("CEKA|∅|∅"), c.trzbaPok())
        assertEquals(VysledekDavky.Hotovo, realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(listOf(JINE_UUID, UUID), f.odesilac.odeslane.load().map { it.uuidZpravy })
        assertEquals(listOf("POTVRZENA|$POK|$DAT_PRIJ"), c.trzbaPok())
        assertEquals(
            listOf("NEDORUCENO|SIT|∅|∅|1|∅|∅", "PRIJATO|∅|$POK|$DAT_PRIJ|0|1|∅"),
            c.pokusyPodpis(),
        )
        assertNull(c.datPrijOvereny(), "opakování neměří čas")
    }

    /**
     * Replay celé skutečné odpovědi k jiné zprávě (bod 4): podpis je pravý, ale UUID nesouhlasí s odeslanou zprávou →
     * `UUID_NESOUHLASI` (nekritická), tržba čeká, nic se nepotvrdí ani nezměří. `podpis_overen` se zapisuje jen
     * u výsledku `PRIJATO` (op 6), u neplatné odpovědi je NULL; rozhoduje klasifikace (krok 1 F11).
     */
    @Test
    fun replayOdpovediJineZpravyNepotvrdi() = sCore { a ->
        val f = FrontaTest(a)
        val (c, _) = f.sProdejem(JINE_UUID)
        f.odesilac.skript({ parsuj(OdpovedPgVektor.telo) })
        assertEquals(VysledekDavky.Hotovo, realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(listOf("CEKA|∅|∅"), c.trzbaPok())
        assertEquals(listOf("NEPLATNA_ODPOVED|UUID_NESOUHLASI|∅|∅|1|∅|∅"), c.pokusyPodpis())
        assertNull(c.datPrijOvereny())
        assertTrue(c.fronta.stav.value.blokace.isEmpty())
    }

    /**
     * `Overen` ze skutečné odpovědi přenesený (`copy`) do `Prijato` s hodnotami odeslané zprávy (bod 4, XSW/MITM:
     * podepsané Body jiné zprávy): zdroj `false` → PG `POTVRZENA`, `podpis_overen = 0`, log W „nesouhlasí“ jen
     * s prefixem otisku.
     */
    @Test
    fun overenZJineOdpovediVPrijatoJeNeovereny() = sCore { a ->
        val f = FrontaTest(a)
        val (c, t) = f.sProdejem(JINE_UUID)
        val overen = OdpovedPgVektor.overen
        f.odesilac.skript({ z ->
            (f.odesilac.prijato(z, datPrij = DAT_PRIJ).result as EetResult.Prijato).copy(podpis = overen)
        })
        assertEquals(VysledekDavky.Hotovo, realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        val pok = pokPro(JINE_UUID, PLAYGROUND)
        assertEquals(listOf("POTVRZENA|$pok|$DAT_PRIJ"), c.trzbaPok())
        assertEquals(listOf("PRIJATO|∅|$pok|$DAT_PRIJ|1|0|0"), c.pokusyPodpis())
        val w = f.log.varovani().filter { "Podpis odpovědi FS" in it }
        assertEquals(
            listOf(
                "Warn Fronta Podpis odpovědi FS ověřen, ale hodnoty nesouhlasí " +
                    "(${overen.otiskCertifikatu.take(16)}) ",
            ),
            w,
        )
        assertFalse(f.log.text().contains(overen.otiskCertifikatu), "celý otisk do logu nepatří")
        bezCitlivychHodnot(f, c, t, listOf(pok, POK, UUID, JINE_UUID))
    }

    /**
     * Bod 5: log W (a pro jistotu celý log fronty) nenese POK, UUID zprávy, EIČ ani obsah `<v4:Data>` (číslo účtenky,
     * `data_xml`).
     */
    private fun bezCitlivychHodnot(f: FrontaTest, c: PokladnaCore, t: TrzbaId, dalsi: List<String>) {
        val porad = c.driver.radky("SELECT porad_cis FROM trzba WHERE id = ${t.hodnota}", 1).single()
        val data = c.driver.radky("SELECT data_xml FROM trzba WHERE id = ${t.hodnota}", 1).single()
        val uuidOdeslane = f.odesilac.odeslane.load().map { it.uuidZpravy }
        val zakazane = dalsi + uuidOdeslane + listOf(EIC, data, "celk_trzba", "eic_popl")
        val w = f.log.varovani().joinToString("\n")
        assertTrue(w.isNotEmpty(), "test musí mít log W k ověření")
        for (z in zakazane + porad) assertFalse(w.contains(z), "log W obsahuje '$z':\n$w")
        // celý log fronty: číslo účtenky nese I log pokusu (`logPokusu`, mimo docs/37), POK/UUID/EIČ/Data ne
        for (z in zakazane) assertFalse(f.log.text().contains(z), "log obsahuje '$z':\n${f.log.text()}")
    }
}
