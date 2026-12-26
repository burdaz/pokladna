package cz.ok3nko.pokladna.core.platform

import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import co.touchlab.kermit.StaticConfig
import co.touchlab.kermit.TestLogWriter
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.crypto.StavAliasu
import cz.ok3nko.pokladna.core.platform.KeychainTrezoru.Cteni
import cz.ok3nko.pokladna.core.platform.KeychainTrezoru.Odlozeni
import cz.ok3nko.pokladna.core.platform.KeychainTrezoru.Ucet
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * [IosZarizeniTrezor] s podvrženým [KeychainTrezoru] (docs/52 kap. 2.3, 2.6): chybové kódy Keychainu (−25308 před
 * prvním odemčením, −34018 bez entitlementu), vadný a příliš velký stav (−1002), částečné selhání zápisu, odložení
 * se zachováním obsahu, oddělení prostředí, převod výsledku klíčů a log bez UUID a dat.
 */
class IosZarizeniTrezorTest {
    private val prod = EetEnvironment.PRODUKCE
    private val pg = EetEnvironment.PLAYGROUND
    private val uuid = "0f1e2d3c-4b5a-6978-8796-a5b4c3d2e1f0"

    private class FakeKeychain : KeychainTrezoru {
        val data = mutableMapOf<Pair<EetEnvironment, Ucet>, ByteArray>()
        val odlozene = mutableListOf<Pair<EetEnvironment, ByteArray>>()
        var chybaCteni: Int? = null
        var chybaZapisu: Int? = null
        var odlozeni: Odlozeni? = null
        var vyjimka: Throwable? = null
        var zapisu = 0
        var odlozeniVolani = 0

        override fun cti(p: EetEnvironment, ucet: Ucet, maxBajtu: Int): Cteni {
            vyjimka?.let { throw it }
            val b = data[p to ucet]
            return when {
                chybaCteni != null -> Cteni.Chyba(checkNotNull(chybaCteni))
                b == null -> Cteni.Chybi
                else -> Cteni.Data(if (b.size > maxBajtu) b.copyOf(maxBajtu + 1) else b)
            }
        }

        override fun zapis(p: EetEnvironment, ucet: Ucet, data: ByteArray): Int {
            vyjimka?.let { throw it }
            zapisu++
            chybaZapisu?.let { return it }
            this.data[p to ucet] = data.copyOf()
            return 0
        }

        override fun odlozStav(p: EetEnvironment, epochS: Long): Odlozeni {
            odlozeniVolani++
            odlozeni?.let { return it }
            val b = data.remove(p to Ucet.STAV)
            if (b != null) odlozene += p to b
            return if (b != null) Odlozeni.Ok else Odlozeni.Chyba(-25300)
        }
    }

    private val log = TestLogWriter(Severity.Verbose)
    private var klic: (EetEnvironment, String, String?) -> StavAliasu = { _, _, _ -> StavAliasu.Ne }

    private fun trezor(k: KeychainTrezoru) = IosZarizeniTrezor(
        keychain = k,
        existujeKlic = { p, a, i -> klic(p, a, i) },
        ted = { 1_800_000_000L },
        log = Logger(StaticConfig(Severity.Verbose, listOf(log))),
    )

    @Test
    fun predPrvnimOdemcenimPrechodnyKod() {
        val k = FakeKeychain().apply { chybaCteni = ERR_SEC_INTERACTION_NOT_ALLOWED }
        val t = trezor(k)
        val n = Trezor.Nedostupny(ERR_SEC_INTERACTION_NOT_ALLOWED)
        assertEquals(n, t.znackaInstalace(prod))
        assertEquals(n, t.stavyRady(prod))
        assertEquals(n, t.casFs(prod))
        assertFalse(t.ulozStavRady(prod, StavRady(2027, 1, 1)))
        assertFalse(t.ulozCasFs(prod, 1_800_000_000))
        assertFalse(t.odlozVadnyStav(prod))
        assertEquals(0, k.zapisu, "nečitelný stav se nepřepíše")
        assertEquals(0, k.odlozeniVolani)
        assertTrue(ERR_SEC_INTERACTION_NOT_ALLOWED in t.prechodneKody)
    }

    @Test
    fun bezEntitlementuTrvalyKod() {
        val k = FakeKeychain().apply { chybaCteni = CHYBI_ENTITLEMENT }
        val t = trezor(k)
        assertEquals(Trezor.Nedostupny(CHYBI_ENTITLEMENT), t.znackaInstalace(pg))
        assertEquals(Trezor.Nedostupny(CHYBI_ENTITLEMENT), t.stavyRady(prod))
        assertFalse(CHYBI_ENTITLEMENT in t.prechodneKody, "−34018 je trvalá (K5 po 72 h)")
        k.chybaCteni = null
        k.chybaZapisu = CHYBI_ENTITLEMENT
        assertFalse(t.ulozZnackuInstalace(prod, uuid))
        assertFalse(t.ulozStavRady(prod, StavRady(2027, 1, 1)))
    }

    @Test
    fun vadnyAPrilisVelkyStav() {
        val k = FakeKeychain()
        val t = trezor(k)
        val vadne = listOf(
            "nesmysl".encodeToByteArray(),
            ZlateVzorkyTrezoru.VSE[0].bajty, // prázdný PRODUKCE, ale čte se jako PG → jiné prostředí
            ByteArray(FormatTrezoru.MAX_BAJTU + 1) { 'x'.code.toByte() },
        )
        for ((i, b) in vadne.withIndex()) {
            k.data[pg to Ucet.STAV] = b
            assertEquals(Trezor.Nedostupny(KOD_TREZOR_VADNY), t.stavyRady(pg), "$i")
            assertEquals(Trezor.Nedostupny(KOD_TREZOR_VADNY), t.casFs(pg), "$i")
            assertFalse(t.ulozStavRady(pg, StavRady(2027, 1, 1)), "$i")
            assertFalse(t.ulozCasFs(pg, 1_800_000_000), "$i")
            assertContentEquals(b, k.data[pg to Ucet.STAV], "$i: nepřepsáno")
        }
        assertEquals(0, k.zapisu)
    }

    @Test
    fun odlozeniZachovaObsahAJenVadny() {
        val k = FakeKeychain()
        val t = trezor(k)
        assertFalse(t.odlozVadnyStav(prod), "chybí → false")
        assertTrue(t.ulozStavRady(prod, StavRady(2027, 1, 5)))
        assertFalse(t.odlozVadnyStav(prod), "platný se neodkládá")
        assertEquals(0, k.odlozeniVolani)
        val vadny = "x".encodeToByteArray()
        k.data[prod to Ucet.STAV] = vadny
        assertTrue(t.odlozVadnyStav(prod))
        assertContentEquals(vadny, k.odlozene.single().second, "obsah zachován")
        assertEquals(Trezor.Nalezeno(emptyList()), t.stavyRady(prod))
        for (o in listOf(Odlozeni.VsechnaJmenaObsazena, Odlozeni.Chyba(ERR_SEC_INTERACTION_NOT_ALLOWED))) {
            k.data[prod to Ucet.STAV] = vadny
            k.odlozeni = o
            assertFalse(t.odlozVadnyStav(prod), "$o")
            assertContentEquals(vadny, k.data[prod to Ucet.STAV], "$o: nic se neztratilo")
        }
    }

    @Test
    fun castecneSelhaniZapisuNicNezmeni() {
        val k = FakeKeychain()
        val t = trezor(k)
        assertTrue(t.ulozStavRady(prod, StavRady(2027, 1, 5)))
        val pred = k.data.getValue(prod to Ucet.STAV)
        k.chybaZapisu = ERR_SEC_INTERACTION_NOT_ALLOWED
        assertFalse(t.ulozStavRady(prod, StavRady(2027, 1, 9)))
        assertFalse(t.ulozCasFs(prod, 1_800_000_000))
        assertContentEquals(pred, k.data[prod to Ucet.STAV])
        k.chybaZapisu = null
        assertEquals(Trezor.Nalezeno(listOf(StavRady(2027, 1, 5))), t.stavyRady(prod))
        assertTrue(t.ulozStavRady(prod, StavRady(2027, 1, 3)), "nesnížení = beze změny = true")
        assertEquals(3, k.zapisu, "beze změny se nezapisuje (1 úspěšný + 2 selhané pokusy)")
    }

    @Test
    fun prostrediOddelenaAZnacka() {
        val k = FakeKeychain()
        val t = trezor(k)
        assertTrue(t.ulozZnackuInstalace(prod, uuid))
        assertEquals(Trezor.Nalezeno(uuid), t.znackaInstalace(prod))
        assertEquals(Trezor.Chybi, t.znackaInstalace(pg))
        assertTrue(t.ulozStavRady(prod, StavRady(2027, 1, 5)))
        assertEquals(Trezor.Nalezeno(emptyList()), t.stavyRady(pg))
        for (neplatna in listOf("", uuid.uppercase(), "$uuid ", "x".repeat(36))) {
            k.data[pg to Ucet.ZNACKA] = neplatna.encodeToByteArray()
            assertEquals(Trezor.Chybi, t.znackaInstalace(pg), "neplatná značka = Chybi: $neplatna")
        }
        k.data[pg to Ucet.ZNACKA] = ByteArray(200) { 'a'.code.toByte() }
        assertEquals(Trezor.Chybi, t.znackaInstalace(pg))
        assertFalse(t.ulozZnackuInstalace(pg, uuid.uppercase()))
    }

    @Test
    fun existujeAliasPrevadiStavKlice() {
        val t = trezor(FakeKeychain())
        val alias = "eet-prod-0123456789abcdef"
        var volano = 0
        klic = { p, a, i ->
            volano++
            assertEquals(prod, p)
            assertEquals(alias, a)
            assertEquals("instalace", i, "iOS předává instalaci (K2 A)")
            StavAliasu.Ano
        }
        assertEquals(Trezor.Nalezeno(true), t.existujeAlias(alias, "instalace"))
        klic = { _, _, _ -> StavAliasu.Ne }
        assertEquals(Trezor.Nalezeno(false), t.existujeAlias(alias, "instalace"))
        klic = { _, _, _ -> StavAliasu.Nedostupny(ERR_SEC_INTERACTION_NOT_ALLOWED.toLong()) }
        assertEquals(Trezor.Nedostupny(ERR_SEC_INTERACTION_NOT_ALLOWED), t.existujeAlias(alias, "i"))
        klic = { _, _, _ -> StavAliasu.Nedostupny(null) }
        assertEquals(Trezor.Nedostupny(KOD_VYJIMKA_TREZORU), t.existujeAlias(alias, "i"))
        klic = { _, _, _ -> error("nevolat") }
        assertEquals(Trezor.Nalezeno(false), t.existujeAlias("eet-prod-xyz", "i"), "neplatný alias bez dotazu")
        assertEquals(1, volano)
    }

    @Test
    fun vyjimkyNeprojdouAleZruseniAno() {
        val k = FakeKeychain().apply { vyjimka = IllegalStateException("tajne $UUID_TAJNE") }
        val t = trezor(k)
        assertEquals(Trezor.Nedostupny(KOD_VYJIMKA_TREZORU), t.znackaInstalace(prod))
        assertEquals(Trezor.Nedostupny(KOD_VYJIMKA_TREZORU), t.stavyRady(prod))
        assertFalse(t.ulozStavRady(prod, StavRady(2027, 1, 1)))
        assertFalse(t.ulozZnackuInstalace(prod, uuid))
        k.vyjimka = CancellationException("zrušeno")
        assertFailsWith<CancellationException> { t.znackaInstalace(prod) }
        assertFailsWith<CancellationException> { t.ulozCasFs(prod, 1_800_000_000) }
    }

    @Test
    fun logBezUuidDatANazvuUctu() {
        val k = FakeKeychain()
        val t = trezor(k)
        k.data[prod to Ucet.ZNACKA] = uuid.encodeToByteArray()
        k.data[prod to Ucet.STAV] = "tajny-obsah $uuid".encodeToByteArray()
        t.znackaInstalace(prod)
        t.stavyRady(prod)
        t.ulozStavRady(prod, StavRady(2027, 1, 1))
        k.odlozeni = Odlozeni.Chyba(-25308)
        t.odlozVadnyStav(prod)
        k.chybaCteni = -25308
        t.znackaInstalace(prod)
        k.chybaCteni = null
        k.vyjimka = IllegalStateException("tajne $UUID_TAJNE")
        t.casFs(prod)
        assertTrue(log.logs.isNotEmpty(), "chyby se logují")
        for (z in log.logs.map { it.message }) {
            // názvy metod smlouvy (znackaInstalace, stavyRady) jsou náš kód; účty a data ne
            for (zakazane in listOf(uuid, UUID_TAJNE, "tajny-obsah", "tajne", "stav.vadny", "trezor.PRODUKCE")) {
                assertFalse(zakazane in z, "log obsahuje $zakazane: $z")
            }
        }
    }

    /** docs/54 R-Z1: Keychain se s iPhonem obnoví ze zálohy ve starém stavu → každá volba Z v PRODUKCI neúplná. */
    @Test
    fun trezorMuzeVratitStarsiStav() {
        assertTrue(zarizeniTrezor().muzeVratitStarsiStav)
    }

    private companion object {
        const val CHYBI_ENTITLEMENT = -34018
        const val UUID_TAJNE = "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee"
    }
}
