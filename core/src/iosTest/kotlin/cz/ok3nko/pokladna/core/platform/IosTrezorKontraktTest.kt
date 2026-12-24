package cz.ok3nko.pokladna.core.platform

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.crypto.KlicoveUloziste
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Smlouva [ZarizeniTrezor] (docs/24 kap. 2.2) nad skutečným [IosZarizeniTrezor] a Keychainem simulátoru – podmínka
 * merge PR A (docs/52 kap. 2.6, Q20 B; kontrakt na iPhonu až PR C). [novy] smaže služby
 * `cz.ok3nko.pokladna.trezor.*` testovací binárky.
 */
internal class IosTrezorKontraktTest : ZarizeniTrezorKontrakt() {
    override val ocekavaneProdukcni = true

    private val klice = KlicoveUloziste()

    override fun novy(): ZarizeniTrezor {
        TrezorKeychainTestPomoc.uklid()
        return IosZarizeniTrezor(KeychainTrezoruSystem, klice::existuje, ted = { TED })
    }

    @AfterTest
    fun uklid() = TrezorKeychainTestPomoc.uklid()

    @Test
    fun jednaInstanceNaProces() {
        assertSame(zarizeniTrezor(), zarizeniTrezor())
        assertTrue(zarizeniTrezor().produkcni)
        assertTrue(zarizeniTrezor().podporujeStavRady)
        assertEquals(setOf(ERR_SEC_INTERACTION_NOT_ALLOWED), zarizeniTrezor().prechodneKody)
    }

    /** Vadný stav (jen v Keychainu) → −1002; odložení přejmenuje účet a zachová obsah; pak prázdný stav. */
    @Test
    fun odlozeniVadnehoStavuVKeychainu() {
        val t = novy()
        val prod = EetEnvironment.PRODUKCE
        val vadny = "POKLADNA-TREZOR 1\npoškozeno\n".encodeToByteArray()
        assertEquals(0, KeychainTrezoruSystem.zapis(prod, KeychainTrezoru.Ucet.STAV, vadny))
        assertEquals(Trezor.Nedostupny(KOD_TREZOR_VADNY), t.stavyRady(prod))
        assertEquals(Trezor.Nedostupny(KOD_TREZOR_VADNY), t.casFs(prod))
        assertEquals(false, t.ulozStavRady(prod, StavRady(2027, 1, 1)), "vadný se nepřepíše")
        assertTrue(t.odlozVadnyStav(prod))
        assertContentEquals(vadny, TrezorKeychainTestPomoc.data(prod, "stav.vadny-$TED"), "obsah zachován")
        assertEquals(null, TrezorKeychainTestPomoc.data(prod, "stav"))
        assertEquals(Trezor.Nalezeno(emptyList()), t.stavyRady(prod))
        assertTrue(t.ulozStavRady(prod, StavRady(2027, 1, 1)))
        // druhé odložení téže sekundy → přípona -1
        assertEquals(0, KeychainTrezoruSystem.zapis(prod, KeychainTrezoru.Ucet.STAV, vadny))
        assertTrue(t.odlozVadnyStav(prod))
        assertNotNull(TrezorKeychainTestPomoc.data(prod, "stav.vadny-$TED-1"))
        assertEquals(Trezor.Chybi, t.znackaInstalace(EetEnvironment.PLAYGROUND), "PG nedotčeno")
    }

    /** Uložený stav má bajty sdíleného formátu (stejné jako soubor na Androidu, Q2 B). */
    @Test
    fun stavVKeychainuVeFormatuV1() {
        val t = novy()
        val prod = EetEnvironment.PRODUKCE
        assertTrue(t.ulozStavRady(prod, StavRady(2027, 1, 5)))
        assertTrue(t.ulozCasFs(prod, 1_800_000_000))
        val ocekavane = ZlateVzorkyTrezoru.VSE.first { it.nazev == "položka a čas" }.bajty
        assertContentEquals(ocekavane, TrezorKeychainTestPomoc.data(prod, "stav"))
    }

    private companion object {
        const val TED = 1_800_000_123L
    }
}
