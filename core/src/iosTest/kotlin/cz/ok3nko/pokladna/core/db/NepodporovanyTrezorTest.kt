package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.KontrolaDb
import cz.ok3nko.pokladna.core.OtevreniParametry
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.Zalozeni
import cz.ok3nko.pokladna.core.platform.ERR_SEC_INTERACTION_NOT_ALLOWED
import cz.ok3nko.pokladna.core.platform.KOD_TREZOR_NEPODPOROVAN
import cz.ok3nko.pokladna.core.platform.NepodporovanyTrezor
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.platform.Trezor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * docs/32 kap. 3.7, 11.2: iOS náhrada trezoru do fáze „iOS release“ – `produkcni = false` (PRODUKCE se neotevře, bez
 * I/O), `podporujeStavRady = false`, čtení značky a času FS `Nedostupny(-1005)` (≠ −25308, otevření PG pokračuje),
 * zápisy `false`, odložení `false`.
 */
class NepodporovanyTrezorTest {
    private val t = NepodporovanyTrezor

    @Test
    fun smlouvaNahrady() {
        assertFalse(t.produkcni)
        assertFalse(t.podporujeStavRady)
        assertEquals(emptySet(), t.prechodneKody)
        for (p in EetEnvironment.entries) {
            assertEquals(Trezor.Nedostupny(KOD_TREZOR_NEPODPOROVAN), t.znackaInstalace(p))
            assertFalse(t.ulozZnackuInstalace(p, "11111111-1111-1111-1111-111111111111"))
            assertEquals(Trezor.Nalezeno(emptyList()), t.stavyRady(p))
            assertFalse(t.ulozStavRady(p, StavRady(2027, 1, 1)))
            assertEquals(Trezor.Nalezeno(emptyList()), t.stavyRady(p), "nic se neuložilo")
            assertEquals(Trezor.Nedostupny(KOD_TREZOR_NEPODPOROVAN), t.casFs(p))
            assertFalse(t.ulozCasFs(p, 1_800_000_000L))
            assertFalse(t.odlozVadnyStav(p))
        }
        assertEquals(Trezor.Nedostupny(KOD_TREZOR_NEPODPOROVAN), t.existujeAlias("eet-prod-0000000000000000", "i"))
        val znacka = t.znackaInstalace(EetEnvironment.PRODUKCE)
        assertNotEquals(ERR_SEC_INTERACTION_NOT_ALLOWED, assertIs<Trezor.Nedostupny>(znacka).kod, "otevření pokračuje")
    }

    @Test
    fun produkceSeSNahradouNeotevre() = sCore { a ->
        val o = Otevirac(a)
        val v = PokladnaCore.otevri(parametry(o, EetEnvironment.PRODUKCE))
        assertEquals(OtevreniVysledek.NeocekavanaChyba("NeprodukcniTrezor"), v)
        assertTrue(platforma.vypis(a).isEmpty(), "žádný soubor nevznikl")
    }

    @Test
    fun playgroundSNahradouProjde() = sCore { a ->
        val o = Otevirac(a)
        val v = assertIs<OtevreniVysledek.Ok>(PokladnaCore.otevri(parametry(o, EetEnvironment.PLAYGROUND)))
        v.core.zavri()
    }

    private fun parametry(o: Otevirac, p: EetEnvironment) = OtevreniParametry(
        p,
        RezimDb.PLNY,
        o.uloziste(),
        NepodporovanyTrezor,
        o.hodiny,
        Zalozeni.ZALOZIT,
        o.eet,
        KontrolaDb.PODLE_PRAVIDEL,
        { true },
        null,
    )
}
