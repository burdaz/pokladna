package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.konfigurace.StavKlice
import cz.ok3nko.pokladna.core.platform.Trezor
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * `PokladnaCore.stavKliceCertifikatu` (docs/43 kap. 2.3 krok 9, Z3c): jen čtení trezoru (`existujeAlias`), nic se
 * nepodepisuje ani nezapisuje, chyba úložiště je „nezjištěno“. Po obnově na novém telefonu je záznam certifikátu v DB
 * a klíč chybí.
 */
class StavKliceTest {
    @Test
    fun klicVTelefonuJePouzitelny() = sCore { adresar ->
        pripravProdukci(adresar) { it.provoz() }
        val o = Otevirac(adresar)
        o.trezor.aliasy[ALIAS_PROD] = Trezor.Nalezeno(true)
        val c = o.prod()
        assertEquals(StavKlice.POUZITELNY, c.stavKliceCertifikatu())
        c.zavri()
    }

    @Test
    fun zaznamCertifikatuBezKliceJeChybiAbezCekajicichTrzeb() = sCore { adresar ->
        // žádná tržba: výzva k importu se nesmí odvozovat z blokací fronty (ty bez tržeb nevzniknou)
        pripravProdukci(adresar) { it.provoz(trzeb = 0) }
        val o = Otevirac(adresar)
        o.trezor.aliasy[ALIAS_PROD] = Trezor.Nalezeno(false)
        val c = o.prod()
        assertEquals(StavKlice.CHYBI, c.stavKliceCertifikatu())
        c.zavri()
    }

    @Test
    fun cekajiciTrzbyBezKliceJsouChybi() = sCore { adresar ->
        pripravProdukci(adresar) { it.provoz(trzeb = 3) }
        val o = Otevirac(adresar)
        o.trezor.aliasy[ALIAS_PROD] = Trezor.Nalezeno(false)
        val c = o.prod()
        assertEquals(StavKlice.CHYBI, c.stavKliceCertifikatu())
        c.zavri()
    }

    @Test
    fun bezAktivnihoCertifikatuNeniCoCtit() = sCore { adresar ->
        pripravProdukci(adresar) { it.provoz(certifikat = false) }
        val o = Otevirac(adresar)
        val c = o.prod()
        val dotazy = o.trezor.dotazyAlias
        assertEquals(StavKlice.BEZ_CERTIFIKATU, c.stavKliceCertifikatu())
        // trezor se u telefonu bez certifikátu nedotazuje
        assertEquals(dotazy, o.trezor.dotazyAlias)
        c.zavri()
    }

    @Test
    fun nedostupnyTrezorJeNezjisteno() = sCore { adresar ->
        pripravProdukci(adresar) { it.provoz() }
        val o = Otevirac(adresar)
        o.trezor.aliasy[ALIAS_PROD] = Trezor.Nedostupny(-25300)
        val c = o.prod()
        assertEquals(StavKlice.NEZJISTENO, c.stavKliceCertifikatu())
        c.zavri()
    }

    @Test
    fun vyjimkaTrezoruJeNezjistenoBezPropagace() = sCore { adresar ->
        pripravProdukci(adresar) { it.provoz() }
        val o = Otevirac(adresar)
        o.trezor.aliasy[ALIAS_PROD] = Trezor.Nalezeno(true)
        val c = o.prod()
        o.trezor.hazet = setOf("existujeAlias")
        assertEquals(StavKlice.NEZJISTENO, c.stavKliceCertifikatu())
        c.zavri()
    }

    @Test
    fun zavrenaDbJeNezjisteno() = sCore { adresar ->
        pripravProdukci(adresar) { it.provoz() }
        val o = Otevirac(adresar)
        o.trezor.aliasy[ALIAS_PROD] = Trezor.Nalezeno(true)
        val c = o.prod()
        c.zavri()
        assertEquals(StavKlice.NEZJISTENO, c.stavKliceCertifikatu())
    }
}
