package cz.ok3nko.eet.certifikat

import cz.ok3nko.eet.api.EetEnvironment.PLAYGROUND
import cz.ok3nko.eet.api.EetEnvironment.PRODUKCE
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Alias klíče `eet-{pg|prod}-{otisk16}` (docs/16 kap. 5.10 bod 4, D12; docs/31 kap. 0.1). */
class AliasKliceTest {

    private val otisk = "7ec806e61e00a9d9851cb9073dbba66da0ae0604a62d62cd02a93c8edc061c05"

    @Test
    fun tvar() {
        assertEquals("eet-pg-7ec806e61e00a9d9", AliasKlice.pro(PLAYGROUND, otisk))
        assertEquals("eet-prod-7ec806e61e00a9d9", AliasKlice.pro(PRODUKCE, otisk))
    }

    @Test
    fun neplatnyOtisk() {
        listOf(otisk.uppercase(), otisk.dropLast(1), otisk + "0", otisk.replaceFirst('7', 'g'), "", "a".repeat(16))
            .forEach { assertFailsWith<IllegalArgumentException>(it) { AliasKlice.pro(PLAYGROUND, it) } }
    }

    @Test
    fun platny() {
        assertTrue(AliasKlice.platny(PLAYGROUND, "eet-pg-7ec806e61e00a9d9"))
        assertTrue(AliasKlice.platny(PRODUKCE, "eet-prod-7ec806e61e00a9d9"))
        listOf(
            "eet-prod-7ec806e61e00a9d9", // jiné prostředí
            "eet-pg-7ec806e61e00a9d", // 15 znaků
            "eet-pg-7ec806e61e00a9d9a", // 17 znaků
            "eet-pg-7EC806E61E00A9D9", // velká písmena
            "eet-pg-7ec806e61e00a9d9/..",
            "eet-instalace-produkce-1",
            "eet-pokladni-certifikat",
            "",
        ).forEach { assertFalse(AliasKlice.platny(PLAYGROUND, it), it) }
        assertFalse(AliasKlice.platny(PRODUKCE, "eet-pg-7ec806e61e00a9d9"))
    }

    @Test
    fun aliasZOtiskuParseru() {
        val u = (DerCteni.certifikat(SyntetickeCertifikaty.LEAF_PROD, MAX_DER_CA_B) as VysledekDer.Ok).udaje
        val a = AliasKlice.pro(PRODUKCE, u.otiskSha256)
        assertTrue(AliasKlice.platny(PRODUKCE, a))
        assertEquals(u.otiskSha256.take(16), a.removePrefix("eet-prod-"))
    }
}
