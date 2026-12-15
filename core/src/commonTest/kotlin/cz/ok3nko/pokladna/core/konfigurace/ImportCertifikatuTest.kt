package cz.ok3nko.pokladna.core.konfigurace

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.certifikat.AliasKlice
import cz.ok3nko.eet.certifikat.ChybaDer
import cz.ok3nko.eet.certifikat.DuvodOdmitnuti
import cz.ok3nko.eet.certifikat.VarovaniCertifikatu
import cz.ok3nko.eet.crypto.DruhChybyPodpisu
import cz.ok3nko.eet.crypto.OvereniKlice
import cz.ok3nko.eet.crypto.UlozeniKlice
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.dotazString
import cz.ok3nko.pokladna.core.db.lit
import cz.ok3nko.pokladna.core.db.prod
import cz.ok3nko.pokladna.core.db.prodejni
import cz.ok3nko.pokladna.core.db.radky
import cz.ok3nko.pokladna.core.db.realne
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/** Import certifikátu v `core` (docs/31 kap. 5.2, 5.4, 5.5, 7, 8.3): kontroly, sloupce, audit, výsledky. */
class ImportCertifikatuTest {
    private companion object {
        const val KOD_NEDOSTUPNY = -25308
    }

    /** Op D-v2-1: první import do prázdné DB → NOVY, 1 řádek, aktivní, `pokus=0`; sloupce podle kap. 5.4. */
    @Test
    fun prvniImportDoPrazdneDb() = sCore { adresar ->
        val c = Otevirac(adresar).ok()
        val k = FakeSpravaKlicu()
        val s = c.spravaCertifikatu(k)
        assertEquals(ProdejVysledek.Ok(null), s.aktivni())
        val r = assertIs<ImportVysledek.Aktivovan>(s.importuj(PG_B))
        assertEquals(ZmenaCertifikatu.NOVY, r.zmena)
        assertEquals(emptySet(), r.info)
        assertEquals(1L, c.pocetCertifikatu())
        assertEquals(r.id, c.aktivniId())
        val leaf = udaje(SyntetickeCertifikaty.LEAF_PG_OID_10_4)
        val o = leaf.otiskSha256.take(16)
        assertEquals(
            listOf(
                "CERTIFIKAT_IMPORT|id=${r.id};otisk=$o;zdroj=ROOT;potvrzeno=-",
                "CERTIFIKAT_AKTIVACE|id=${r.id};predchozi=-;zmena=NOVY;pokus=0",
            ),
            c.auditCertifikatu(),
        )
        assertEquals("CERTIFIKAT_AKTIVACE|id=${r.id};predchozi=-;zmena=NOVY;pokus=0", c.posledniUdalost())
        val sloupce = c.driver.radky(
            "SELECT alias, eic, vydavatel_aki, root_otisk, politika_oid, platny_od, platny_do, otisk_sha256 " +
                "FROM certifikat WHERE id = ${r.id}",
            8,
        ).single()
        assertEquals(
            listOf(
                AliasKlice.pro(EetEnvironment.PLAYGROUND, leaf.otiskSha256),
                SyntetickeCertifikaty.EIC,
                SpravaCertifikatuImpl.hex(leaf.aki!!),
                udaje(VerejneCa.PG_ROOT).otiskSha256,
                "1.2.203.19122063.10.4.102.1",
                "${leaf.platnyOd}",
                "${leaf.platnyDo}",
                leaf.otiskSha256,
            ).joinToString("|"),
            sloupce,
        )
        assertTrue(c.driver.dotazString("SELECT subjekt FROM certifikat WHERE id = ${r.id}")!!.contains("CZ9900000001"))
        val info = assertIs<ProdejVysledek.Ok<InfoCertifikatu?>>(s.aktivni()).hodnota!!
        assertEquals(r.id, info.id)
        assertEquals(o, info.otisk16)
        assertEquals(SyntetickeCertifikaty.EIC, info.eic)
        assertTrue(!info.toString().contains(SyntetickeCertifikaty.EIC))
        assertEquals(listOf(AliasKlice.pro(EetEnvironment.PLAYGROUND, leaf.otiskSha256)), k.klice.keys.toList())
    }

    /** PG certifikát do PRODUKCE → N-4 odmítne, úložiště klíčů se nezavolá (kap. 8.3). */
    @Test
    fun pgDoProdukce() = sCore { adresar ->
        val c = Otevirac(adresar).prod()
        val k = FakeSpravaKlicu()
        val r = c.spravaCertifikatu(k).importuj(PG_A)
        assertEquals(ImportVysledek.Odmitnut(DuvodOdmitnutiImportu.Prostredi(DuvodOdmitnuti.ZNAK_TESTU)), r)
        assertEquals(0, k.pocetUlozeni)
        assertEquals(0L, c.pocetCertifikatu())
    }

    /** Produkční certifikát do PRODUKCE projde a klíč se ukládá s prostředím DB. */
    @Test
    fun produkcniDoProdukce() = sCore { adresar ->
        val c = Otevirac(adresar).prod()
        val k = FakeSpravaKlicu()
        val r = c.spravaCertifikatu(k)
            .importuj(p12(SyntetickeCertifikaty.LEAF_PROD, VerejneCa.PROD_SUB, VerejneCa.PROD_ROOT))
        assertEquals(ZmenaCertifikatu.NOVY, assertIs<ImportVysledek.Aktivovan>(r).zmena)
        assertEquals(listOf(EetEnvironment.PRODUKCE), k.prostrediUlozeni)
        assertTrue(k.klice.keys.single().startsWith("eet-prod-"))
    }

    /** Výsledky úložiště klíčů (kap. 5.2 kroky 3–5): nic se nezapíše do DB. */
    @Test
    fun vysledkyUlozeni() = sCore { adresar ->
        val c = Otevirac(adresar).ok()
        val k = FakeSpravaKlicu()
        val s = c.spravaCertifikatu(k)
        val ocekavane = mapOf(
            UlozeniKlice.ParNesouhlasi to ImportVysledek.Odmitnut(DuvodOdmitnutiImportu.ParNesouhlasi),
            UlozeniKlice.JinyKlicPodAliasem to ImportVysledek.Odmitnut(DuvodOdmitnutiImportu.KlicNesouhlasi),
            UlozeniKlice.Nedostupne(-25308) to ImportVysledek.KlicNedostupny(-25308),
            UlozeniKlice.Chyba("typKlice") to ImportVysledek.UlozeniSelhalo("typKlice"),
        )
        for ((u, v) in ocekavane) {
            k.vysledekUlozeni = u
            assertEquals(v, s.importuj(PG_A), "$u")
        }
        assertEquals(0L, c.pocetCertifikatu())
        assertEquals(emptyList(), c.auditCertifikatu())
    }

    /** `overUlozeny` (op d2): `Nesouhlasi` u nového klíče → smazán; `Chyba` → klíč zůstává. */
    @Test
    fun overeniUlozenehoKlice() = sCore { adresar ->
        val c = Otevirac(adresar).ok()
        val k = FakeSpravaKlicu()
        val s = c.spravaCertifikatu(k)
        val alias = AliasKlice.pro(EetEnvironment.PLAYGROUND, udaje(SyntetickeCertifikaty.LEAF_PG_BEZ_OID).otiskSha256)
        k.overeni = OvereniKlice.Nesouhlasi
        assertEquals(ImportVysledek.OvereniPodpisuSelhalo, s.importuj(PG_A))
        assertEquals(listOf(alias), k.smazane)
        k.overeni = OvereniKlice.Chyba(DruhChybyPodpisu.PODPIS, null)
        assertEquals(ImportVysledek.OvereniPodpisuSelhalo, s.importuj(PG_A))
        assertEquals(listOf(alias), k.smazane, "Chyba ověření klíč nemaže")
        k.overeni = OvereniKlice.Chyba(DruhChybyPodpisu.KLIC_DOCASNE_NEDOSTUPNY, -25308)
        assertEquals(ImportVysledek.KlicNedostupny(-25308), s.importuj(PG_A))
        // klíč existoval (Ulozeno(novy = false)) → ani Nesouhlasi ho nesmaže
        k.overeni = OvereniKlice.Nesouhlasi
        assertEquals(ImportVysledek.OvereniPodpisuSelhalo, s.importuj(PG_A))
        assertEquals(listOf(alias), k.smazane)
        assertEquals(0L, c.pocetCertifikatu())
    }

    /** Parser leaf a řetězce, příliš mnoho certifikátů, neznámý vydavatel (kap. 5.2 krok 1). */
    @Test
    fun kontrolyPredKlicem() = sCore { adresar ->
        val c = Otevirac(adresar).ok()
        val k = FakeSpravaKlicu()
        val s = c.spravaCertifikatu(k)
        val vadny = byteArrayOf(0x30, 0x03, 0x02, 0x01)
        assertIs<DuvodOdmitnutiImportu.Parser>(
            assertIs<ImportVysledek.Odmitnut>(s.importuj(p12(vadny, VerejneCa.PG_SUB))).duvod,
        ).let { assertEquals(false, it.vRetezci) }
        val retezec = assertIs<DuvodOdmitnutiImportu.Parser>(
            assertIs<ImportVysledek.Odmitnut>(
                s.importuj(p12(SyntetickeCertifikaty.LEAF_PG_BEZ_OID, vadny)),
            ).duvod,
        )
        assertEquals(true, retezec.vRetezci)
        val devet = Array(9) { i -> VerejneCa.PG_SUB.copyOf().also { it[it.size - 1] = i.toByte() } }
        assertEquals(
            ImportVysledek.Odmitnut(DuvodOdmitnutiImportu.PrilisMnohoCertifikatu),
            s.importuj(p12(SyntetickeCertifikaty.LEAF_PG_BEZ_OID, *devet)),
        )
        assertEquals(
            ImportVysledek.Odmitnut(DuvodOdmitnutiImportu.Prostredi(DuvodOdmitnuti.NEZNAMY_VYDAVATEL)),
            s.importuj(
                p12(
                    SyntetickeCertifikaty.LEAF_NEZNAMY,
                    SyntetickeCertifikaty.NEZNAMA_SUB,
                    SyntetickeCertifikaty.NEZNAMA_ROOT,
                ),
            ),
        )
        assertEquals(
            ImportVysledek.Odmitnut(DuvodOdmitnutiImportu.Prostredi(DuvodOdmitnuti.KLIC_NENI_RSA)),
            s.importuj(p12(SyntetickeCertifikaty.LEAF_EC, VerejneCa.PG_SUB, VerejneCa.PG_ROOT)),
        )
        assertEquals(0, k.pocetUlozeni)
        // limit leaf (MAX_DER_CERTIFIKATU_B) se kontroluje parserem: velký DER → Parser(PRILIS_VELKY)
        assertEquals(
            ImportVysledek.Odmitnut(DuvodOdmitnutiImportu.Parser(ChybaDer.PRILIS_VELKY, false)),
            s.importuj(p12(ByteArray(7000), VerejneCa.PG_SUB)),
        )
    }

    /**
     * `tedRef` (kap. 5.2, [C11 A]): prošlý a ještě neplatný certifikát podle hodin. Čas FS se čte jako ve frontě
     * (`Lhuty.tedRef` se stavem řady, docs/28 kap. 8.1) – v PLAYGROUNDU tedy ne.
     */
    @Test
    fun platnostProtiTedRef() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.ok()
        val k = FakeSpravaKlicu()
        val s = c.spravaCertifikatu(k)
        val leaf = udaje(SyntetickeCertifikaty.LEAF_PG_BEZ_OID)
        o.hodiny.cas = leaf.platnyDo - 600
        assertEquals(ImportVysledek.Odmitnut(DuvodOdmitnutiImportu.Prosly), s.importuj(PG_A))
        o.hodiny.cas = leaf.platnyOd - 601
        assertEquals(ImportVysledek.Odmitnut(DuvodOdmitnutiImportu.JesteNeplati), s.importuj(PG_A))
        // PLAYGROUND: fronta čas FS nepoužívá (stav řady jen PRODUKCE) → import také ne
        o.trezor.casyFs[EetEnvironment.PLAYGROUND] = leaf.platnyOd + 3600
        assertEquals(ImportVysledek.Odmitnut(DuvodOdmitnutiImportu.JesteNeplati), s.importuj(PG_A))
        o.hodiny.cas = leaf.platnyOd - 600
        assertIs<ImportVysledek.Aktivovan>(s.importuj(PG_A))
        assertEquals(1, k.pocetUlozeni)
    }

    /** PRODUKCE: hodiny pozadu, ale čas FS v trezoru (stav řady) → `tedRef` = čas FS, jako ve frontě. */
    @Test
    fun casFsPosuneTedRefVProdukci() = sCore { adresar ->
        val o = Otevirac(adresar)
        val leaf = udaje(SyntetickeCertifikaty.LEAF_PROD)
        val prod = p12(SyntetickeCertifikaty.LEAF_PROD, VerejneCa.PROD_SUB, VerejneCa.PROD_ROOT)
        o.hodiny.cas = leaf.platnyOd - 601
        o.trezor.casyFs[EetEnvironment.PRODUKCE] = leaf.platnyOd + 3600
        val c = o.prod()
        assertIs<ImportVysledek.Aktivovan>(c.spravaCertifikatu(FakeSpravaKlicu()).importuj(prod))
        assertEquals(leaf.platnyOd + 3600, c.stavRady.casFs) // načetl až import (prodej v běhu nebyl)
    }

    /** PRODUKCE: čas FS za koncem platnosti → prošlý i při hodinách pozadu. */
    @Test
    fun casFsZaKoncemPlatnostiVProdukci() = sCore { adresar ->
        val o = Otevirac(adresar)
        val leaf = udaje(SyntetickeCertifikaty.LEAF_PROD)
        o.hodiny.cas = leaf.platnyOd + 3600
        o.trezor.casyFs[EetEnvironment.PRODUKCE] = leaf.platnyDo
        val prod = p12(SyntetickeCertifikaty.LEAF_PROD, VerejneCa.PROD_SUB, VerejneCa.PROD_ROOT)
        val c = o.prod()
        val k = FakeSpravaKlicu()
        assertEquals(ImportVysledek.Odmitnut(DuvodOdmitnutiImportu.Prosly), c.spravaCertifikatu(k).importuj(prod))
        assertEquals(0, k.pocetUlozeni)
    }

    /**
     * PRODUKCE, čas FS v trezoru nedostupný (review po merge, op 3): import projde s `tedRef` = hodiny. Čas FS
     * v trezoru (za koncem platnosti) by import odmítl – nečte se, protože čtení stavu řady selhalo.
     */
    @Test
    fun trezorNedostupnyTedRefZHodin() = sCore { adresar ->
        val o = Otevirac(adresar)
        val leaf = udaje(SyntetickeCertifikaty.LEAF_PROD)
        o.hodiny.cas = leaf.platnyOd + 3600
        o.trezor.casyFs[EetEnvironment.PRODUKCE] = leaf.platnyDo
        val c = o.prod()
        o.trezor.casFsVysledek = Trezor.Nedostupny(KOD_NEDOSTUPNY)
        val prod = p12(SyntetickeCertifikaty.LEAF_PROD, VerejneCa.PROD_SUB, VerejneCa.PROD_ROOT)
        assertIs<ImportVysledek.Aktivovan>(c.spravaCertifikatu(FakeSpravaKlicu()).importuj(prod))
        assertNull(c.stavRady.casFs)
        assertTrue(o.trezor.cteniCasuFs > 0)
    }

    /** Totéž při zaseknutém trezoru: čtení stavu řady vyprší (limit), import projde s `tedRef` = hodiny. */
    @Test
    fun trezorZaseknutyTedRefZHodin() = sCore { adresar ->
        val o = Otevirac(adresar)
        val leaf = udaje(SyntetickeCertifikaty.LEAF_PROD)
        o.hodiny.cas = leaf.platnyOd + 3600
        o.trezor.casyFs[EetEnvironment.PRODUKCE] = leaf.platnyDo
        val c = o.prod()
        c.stavRady.limitCteni = 200.milliseconds
        o.trezor.priCteniStavu = {
            val z = TimeSource.Monotonic.markNow()
            while (z.elapsedNow() < 1.seconds) { /* zaseknutý Keychain/KeyStore */ }
        }
        val prod = p12(SyntetickeCertifikaty.LEAF_PROD, VerejneCa.PROD_SUB, VerejneCa.PROD_ROOT)
        val r = realne { c.spravaCertifikatu(FakeSpravaKlicu()).importuj(prod) }
        assertIs<ImportVysledek.Aktivovan>(r)
        assertNull(c.stavRady.casFs)
    }

    /** `BRZY_KONCI` je jen informace (bez potvrzení) v `Aktivovan.info`. */
    @Test
    fun brzyKonci() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.ok()
        o.hodiny.cas = udaje(SyntetickeCertifikaty.LEAF_PG_BEZ_OID).platnyDo - 10 * 86_400
        val r = assertIs<ImportVysledek.Aktivovan>(c.spravaCertifikatu(FakeSpravaKlicu()).importuj(PG_A))
        assertEquals(setOf(VarovaniCertifikatu.BRZY_KONCI), r.info)
    }

    /**
     * EIČ jiný než pokladna a [C12 A] fronta s jiným EIČ → `VyzadujePotvrzeni` s počtem; po potvrzení audit
     * `potvrzeno=` v pořadí výčtu. Bez potvrzení se klíč neukládá.
     */
    @Test
    fun eicPokladnyAFronty() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni { t ->
            t.trzba()
            t.trzba()
        }
        val k = FakeSpravaKlicu()
        val s = c.spravaCertifikatu(k)
        val obe = setOf(VarovaniCertifikatu.EIC_JINY_NEZ_POKLADNA, VarovaniCertifikatu.EIC_FRONTA_JINY)
        assertEquals(ImportVysledek.VyzadujePotvrzeni(obe, 2), s.importuj(PG_A))
        assertEquals(
            ImportVysledek.VyzadujePotvrzeni(setOf(VarovaniCertifikatu.EIC_FRONTA_JINY), 2),
            s.importuj(PG_A, setOf(VarovaniCertifikatu.EIC_JINY_NEZ_POKLADNA)),
        )
        assertEquals(0, k.pocetUlozeni)
        val r = assertIs<ImportVysledek.Aktivovan>(s.importuj(PG_A, obe))
        assertEquals(
            "CERTIFIKAT_IMPORT|id=${r.id};otisk=${otisk16(SyntetickeCertifikaty.LEAF_PG_BEZ_OID)};zdroj=ROOT;" +
                "potvrzeno=EIC_JINY_NEZ_POKLADNA,EIC_FRONTA_JINY",
            c.auditCertifikatu().first(),
        )
    }

    /** Alias patří jinému řádku (jiný otisk se stejným prefixem) → `KolizeAliasu`, klíč se neukládá. */
    @Test
    fun kolizeAliasu() = sCore { adresar ->
        val c = Otevirac(adresar).ok()
        val leaf = udaje(SyntetickeCertifikaty.LEAF_PG_BEZ_OID)
        val alias = AliasKlice.pro(EetEnvironment.PLAYGROUND, leaf.otiskSha256)
        val t = c.t()
        t.vlozCertifikat(
            t.certifikatRadek(alias) + ("otisk_sha256" to lit(leaf.otiskSha256.take(16) + "0".repeat(48))),
        )
        val k = FakeSpravaKlicu()
        assertEquals(
            ImportVysledek.Odmitnut(DuvodOdmitnutiImportu.KolizeAliasu),
            c.spravaCertifikatu(k).importuj(PG_A),
        )
        assertEquals(0, k.pocetUlozeni)
    }

    /** Zavřená a poškozená DB → `Zavreno`/`DbNedostupna`, bez klíče. */
    @Test
    fun zavrenaDb() = sCore { adresar ->
        val c = Otevirac(adresar).ok()
        val k = FakeSpravaKlicu()
        val s = c.spravaCertifikatu(k)
        c.zavri()
        assertIs<ImportVysledek.DbNedostupna>(s.importuj(PG_A))
        assertIs<ProdejVysledek.DbNedostupna>(s.aktivni())
        assertEquals(0, k.pocetUlozeni)
        assertNull(k.klice.keys.firstOrNull())
    }
}
