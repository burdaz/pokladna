package cz.ok3nko.pokladna.core.konfigurace

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.certifikat.AliasKlice
import cz.ok3nko.eet.certifikat.VarovaniCertifikatu
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.sCore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/**
 * N13 (docs/31 kap. 5.2, 5.3, 8.3): větve NOVY / BEZ_ZMENY / KLIC_OBNOVEN / ZNOVU_AKTIVOVAN, pořadí auditu a řez
 * `pokus=`. Všechny větve projdou skutečnými triggery `certifikat_aktivace_audit`, `udalost_certifikat_detail`
 * a `udalost_certifikat_rez` ze schématu v1.
 */
class N13Test {

    private val oA = otisk16(SyntetickeCertifikaty.LEAF_PG_BEZ_OID)
    private val oB = otisk16(SyntetickeCertifikaty.LEAF_PG_OID_10_4)
    private val aliasA = AliasKlice.pro(
        EetEnvironment.PLAYGROUND,
        udaje(SyntetickeCertifikaty.LEAF_PG_BEZ_OID).otiskSha256,
    )

    /** A → A → A (bez klíče) → B → A → (A bez klíče, aktivní B) → A: stavy, audit a háček. */
    @Test
    fun abaVsechnyVetve() = sCore { adresar ->
        val c = Otevirac(adresar).ok()
        val k = FakeSpravaKlicu()
        val zmeny = mutableListOf<ZmenaCertifikatu>()
        c.poAktivaciCertifikatu = PoAktivaciCertifikatu { zmeny += it }
        val s = c.spravaCertifikatu(k)

        val a = assertIs<ImportVysledek.Aktivovan>(s.importuj(PG_A))
        assertEquals(ZmenaCertifikatu.NOVY, a.zmena)
        val idA = a.id

        // opakovaný import aktivního s funkčním klíčem: jen IMPORT opakovaný, žádná AKTIVACE
        assertEquals(ZmenaCertifikatu.BEZ_ZMENY, assertIs<ImportVysledek.Aktivovan>(s.importuj(PG_A)).zmena)
        assertEquals(
            "CERTIFIKAT_IMPORT|id=$idA;otisk=$oA;opakovany=1;klic=EXISTOVAL;pokus=0",
            c.posledniUdalost(),
        )

        // aktivní, klíč chybí → KLIC_OBNOVEN
        k.klice.remove(aliasA)
        assertEquals(ZmenaCertifikatu.KLIC_OBNOVEN, assertIs<ImportVysledek.Aktivovan>(s.importuj(PG_A)).zmena)
        assertEquals("CERTIFIKAT_IMPORT|id=$idA;otisk=$oA;opakovany=1;klic=OBNOVEN;pokus=0", c.posledniUdalost())

        // pokus s A → řez se posune
        val t = c.t()
        val pokus = t.pokus(t.trzba(porad = t.cislo()))

        // jiný certifikát → NOVY, A neaktivní, klíč A zůstává [C8 A]
        // tržba fixture má jiný EIČ než syntetický certifikát → EIC_FRONTA_JINY [C12 A] potvrzeno
        val fronta = setOf(VarovaniCertifikatu.EIC_FRONTA_JINY)
        assertIs<ImportVysledek.VyzadujePotvrzeni>(s.importuj(PG_B))
        val b = assertIs<ImportVysledek.Aktivovan>(s.importuj(PG_B, fronta))
        assertEquals(ZmenaCertifikatu.NOVY, b.zmena)
        assertEquals(b.id, c.aktivniId())
        assertEquals(
            listOf(
                "CERTIFIKAT_IMPORT|id=${b.id};otisk=$oB;zdroj=ROOT;potvrzeno=EIC_FRONTA_JINY",
                "CERTIFIKAT_AKTIVACE|id=${b.id};predchozi=$idA;zmena=NOVY;pokus=$pokus",
            ),
            c.auditCertifikatu().takeLast(2),
        )
        assertEquals(emptyList(), k.smazane)

        // A znovu, klíč existuje → jen AKTIVACE ZNOVU
        val pocetAuditu = c.auditCertifikatu().size
        val znovu = assertIs<ImportVysledek.Aktivovan>(s.importuj(PG_A, fronta))
        assertEquals(ZmenaCertifikatu.ZNOVU_AKTIVOVAN, znovu.zmena)
        assertEquals(idA, znovu.id)
        assertEquals(idA, c.aktivniId())
        assertEquals(
            listOf("CERTIFIKAT_AKTIVACE|id=$idA;predchozi=${b.id};zmena=ZNOVU;pokus=$pokus"),
            c.auditCertifikatu().drop(pocetAuditu),
        )

        // B znovu s nově zapsaným klíčem (op D-v2-3): IMPORT → AKTIVACE → deaktivovat → aktivovat (trigger)
        k.klice.remove(
            AliasKlice.pro(EetEnvironment.PLAYGROUND, udaje(SyntetickeCertifikaty.LEAF_PG_OID_10_4).otiskSha256),
        )
        val pred = c.auditCertifikatu().size
        val znovuB = assertIs<ImportVysledek.Aktivovan>(s.importuj(PG_B, fronta))
        assertEquals(ZmenaCertifikatu.ZNOVU_AKTIVOVAN, znovuB.zmena)
        assertEquals(b.id, c.aktivniId())
        assertEquals(
            listOf(
                "CERTIFIKAT_IMPORT|id=${b.id};otisk=$oB;opakovany=1;klic=OBNOVEN;pokus=$pokus",
                "CERTIFIKAT_AKTIVACE|id=${b.id};predchozi=$idA;zmena=ZNOVU;pokus=$pokus",
            ),
            c.auditCertifikatu().drop(pred),
        )
        assertEquals(2L, c.pocetCertifikatu())
        assertEquals(
            listOf(
                ZmenaCertifikatu.NOVY,
                ZmenaCertifikatu.BEZ_ZMENY,
                ZmenaCertifikatu.KLIC_OBNOVEN,
                ZmenaCertifikatu.NOVY,
                ZmenaCertifikatu.ZNOVU_AKTIVOVAN,
                ZmenaCertifikatu.ZNOVU_AKTIVOVAN,
            ),
            zmeny,
        )
    }

    /** Háček se nevolá bez aktivace; výjimka z háčku výsledek nezmění. */
    @Test
    fun hacekJenPoAktivaci() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.ok()
        val zmeny = mutableListOf<ZmenaCertifikatu>()
        c.poAktivaciCertifikatu = PoAktivaciCertifikatu { zmeny += it }
        val k = FakeSpravaKlicu()
        val s = c.spravaCertifikatu(k)
        k.vysledekUlozeni = cz.ok3nko.eet.crypto.UlozeniKlice.ParNesouhlasi
        assertIs<ImportVysledek.Odmitnut>(s.importuj(PG_A))
        k.vysledekUlozeni = null
        o.hodiny.cas = udaje(SyntetickeCertifikaty.LEAF_PG_BEZ_OID).platnyDo
        assertIs<ImportVysledek.Odmitnut>(s.importuj(PG_A))
        assertEquals(emptyList(), zmeny)
        o.hodiny.cas = 1_800_000_000L
        c.poAktivaciCertifikatu = PoAktivaciCertifikatu { error("háček") }
        assertEquals(ZmenaCertifikatu.NOVY, assertIs<ImportVysledek.Aktivovan>(s.importuj(PG_A)).zmena)
    }

    /** Selhání transakce (op d5): klíč se nemaže, DB beze změny; další import → NOVY s existujícím klíčem. */
    @Test
    fun selhaniTransakceKlicZustane() = sCore { adresar ->
        val c = Otevirac(adresar).ok()
        val k = FakeSpravaKlicu()
        val s = assertIs<SpravaCertifikatuImpl>(c.spravaCertifikatu(k))
        s.hakVTransakci = { error("porucha transakce") }
        assertEquals(ImportVysledek.Chyba("IllegalStateException"), s.importuj(PG_A))
        assertEquals(0L, c.pocetCertifikatu())
        assertEquals(emptyList(), c.auditCertifikatu())
        assertEquals(setOf(aliasA), k.klice.keys)
        assertEquals(emptyList(), k.smazane)
        s.hakVTransakci = null
        assertEquals(ZmenaCertifikatu.NOVY, assertIs<ImportVysledek.Aktivovan>(s.importuj(PG_A)).zmena)
        assertEquals(1, k.zapsane.size)
    }
}
