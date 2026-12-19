package cz.ok3nko.pokladna.zkouska

import kotlin.test.Test
import kotlin.test.assertEquals

/** docs/45 kap. 3.5, 4: pravidlo spuštění a návratu zkoušky (čistá funkce). */
class PravidloSpusteniTest {
    private fun vstup(
        cerstvy: Boolean = true,
        ulozeny: Boolean = false,
        spusteni: Long? = 100_000,
        ted: Long = 105_000,
        znacka: Boolean = true,
        nova: Boolean? = true,
    ) = VstupSpusteni(cerstvy, ulozeny, spusteni, ted, znacka, nova)

    private fun ukonceno(duvod: DuvodUkonceni) = RozhodnutiSpusteni.Ukoncit(duvod)

    @Test
    fun cerstveSpusteniSNovouSePrijmeSUklidem() {
        assertEquals(RozhodnutiSpusteni.Prijmout(uklidit = true), rozhodniSpusteni(vstup()))
    }

    @Test
    fun pokracovaniABezUdajeNemaze() {
        assertEquals(RozhodnutiSpusteni.Prijmout(uklidit = false), rozhodniSpusteni(vstup(nova = false)))
        assertEquals(RozhodnutiSpusteni.Prijmout(uklidit = false), rozhodniSpusteni(vstup(nova = null)))
    }

    @Test
    fun stariSpusteniHranice0Az30Sekund() {
        val spusteni = 100_000L
        assertEquals(RozhodnutiSpusteni.Prijmout(true), rozhodniSpusteni(vstup(spusteni = spusteni, ted = spusteni)))
        assertEquals(
            RozhodnutiSpusteni.Prijmout(true),
            rozhodniSpusteni(vstup(spusteni = spusteni, ted = spusteni + MAX_STARI_SPUSTENI_MS)),
        )
        assertEquals(
            ukonceno(DuvodUkonceni.SPUSTENI_NENI_CERSTVE),
            rozhodniSpusteni(vstup(spusteni = spusteni, ted = spusteni + MAX_STARI_SPUSTENI_MS + 1)),
        )
        // spuštění „z budoucnosti“ (restart telefonu vrátil hodiny, podvržený údaj) se nepřijme
        assertEquals(
            ukonceno(DuvodUkonceni.SPUSTENI_NENI_CERSTVE),
            rozhodniSpusteni(vstup(spusteni = spusteni, ted = spusteni - 1)),
        )
    }

    @Test
    fun chybejiciCasSpusteniKonci() {
        assertEquals(ukonceno(DuvodUkonceni.CHYBI_CAS_SPUSTENI), rozhodniSpusteni(vstup(spusteni = null)))
    }

    @Test
    fun ulozenyStavCerstvehoProcesuKonci() {
        assertEquals(ukonceno(DuvodUkonceni.ULOZENY_STAV), rozhodniSpusteni(vstup(ulozeny = true)))
    }

    @Test
    fun chybejiciZnackaKonciVzdy() {
        for (cerstvy in listOf(true, false)) {
            assertEquals(
                ukonceno(DuvodUkonceni.CHYBI_ZNACKA),
                rozhodniSpusteni(vstup(cerstvy = cerstvy, znacka = false)),
            )
        }
    }

    /** Žijící proces přijme jen obnovení Activity z uloženého stavu a nikdy nemaže. */
    @Test
    fun zijiciProcesPrijmeJenObnoveniZUlozenehoStavu() {
        for (nova in listOf(true, false, null)) {
            assertEquals(
                RozhodnutiSpusteni.Prijmout(uklidit = false),
                rozhodniSpusteni(vstup(cerstvy = false, ulozeny = true, spusteni = null, nova = nova)),
                "nova=$nova",
            )
        }
    }

    /** Nové spuštění (nová i pokračovat) do žijícího procesu: konec, nic se nemaže. */
    @Test
    fun zijiciProcesBezUlozenehoStavuKonci() {
        for (nova in listOf(true, false, null)) {
            assertEquals(
                ukonceno(DuvodUkonceni.PROCES_UZ_BEZI),
                rozhodniSpusteni(vstup(cerstvy = false, ulozeny = false, nova = nova)),
                "nova=$nova",
            )
        }
    }

    @Test
    fun navratZ0Do30MinutNaPozadiPokracuje() {
        assertEquals(null, rozhodniNavrat(znackaExistuje = true, naPozadiMs = null))
        assertEquals(null, rozhodniNavrat(znackaExistuje = true, naPozadiMs = 0))
        assertEquals(null, rozhodniNavrat(znackaExistuje = true, naPozadiMs = MAX_NA_POZADI_MS))
    }

    @Test
    fun navratPo30MinutachNeboBezZnackyKonci() {
        assertEquals(
            DuvodUkonceni.PRILIS_DLOUHO_NA_POZADI,
            rozhodniNavrat(znackaExistuje = true, naPozadiMs = MAX_NA_POZADI_MS + 1),
        )
        assertEquals(DuvodUkonceni.PRILIS_DLOUHO_NA_POZADI, rozhodniNavrat(true, -1))
        assertEquals(DuvodUkonceni.CHYBI_ZNACKA, rozhodniNavrat(znackaExistuje = false, naPozadiMs = 0))
        assertEquals(DuvodUkonceni.CHYBI_ZNACKA, rozhodniNavrat(znackaExistuje = false, naPozadiMs = null))
    }

    @Test
    fun konstantyOdpovidajiNavrhu() {
        assertEquals(30_000L, MAX_STARI_SPUSTENI_MS)
        assertEquals(1_800_000L, MAX_NA_POZADI_MS)
    }
}
