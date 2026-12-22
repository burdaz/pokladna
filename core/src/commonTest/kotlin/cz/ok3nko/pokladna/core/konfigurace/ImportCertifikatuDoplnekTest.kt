package cz.ok3nko.pokladna.core.konfigurace

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.certifikat.AliasKlice
import cz.ok3nko.eet.certifikat.OverenyCertifikat
import cz.ok3nko.eet.certifikat.VarovaniCertifikatu
import cz.ok3nko.eet.crypto.NactenyP12
import cz.ok3nko.eet.crypto.OvereniKlice
import cz.ok3nko.eet.crypto.UlozeniKlice
import cz.ok3nko.pokladna.core.db.EIC
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.cekejNa
import cz.ok3nko.pokladna.core.db.dotazString
import cz.ok3nko.pokladna.core.db.lit
import cz.ok3nko.pokladna.core.db.realne
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.fronta.KonecCertifikatu
import cz.ok3nko.pokladna.core.fronta.PasmoCertifikatu
import cz.ok3nko.pokladna.core.model.StavPokusu
import cz.ok3nko.pokladna.core.platform.SpravaKlicu
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Doplněk testů importu (tester, docs/31 kap. 5.2, 5.3, 8.3): `Neaktualni` a kolize aliasu mezi kontrolou
 * a transakcí, `tedRef` z ověřeného `dat_prij`, hranice platnosti a `BRZY_KONCI`, `VYDAVATEL_PG_NEZNAMY`,
 * počet fronty jen `CEKA`/`ODMITNUTA`, hranice a poruchy úklidu, zrušení před transakcí (osiřelý klíč → NOVY).
 */
class ImportCertifikatuDoplnekTest {

    private val leafA = udaje(SyntetickeCertifikaty.LEAF_PG_BEZ_OID)
    private val aliasA = AliasKlice.pro(EetEnvironment.PLAYGROUND, leafA.otiskSha256)
    private val fronta = setOf(VarovaniCertifikatu.EIC_FRONTA_JINY)

    /** Obal fake úložiště: [poUlozeni] běží po `uloz` (simulace změny DB mezi kontrolou a transakcí). */
    private class ObalKlicu(val k: FakeSpravaKlicu) : SpravaKlicu by k {
        var poUlozeni: () -> Unit = {}
        var smaz: ((String) -> Boolean)? = null
        val smazane = mutableListOf<String>()

        override fun uloz(overeny: OverenyCertifikat, p12: NactenyP12, instalace: String): UlozeniKlice =
            k.uloz(overeny, p12, instalace).also { poUlozeni() }

        override fun smaz(prostredi: EetEnvironment, alias: String): Boolean {
            smazane += alias
            return smaz?.invoke(alias) ?: k.smaz(prostredi, alias)
        }
    }

    /** Řádek s otiskem certifikátu A vznikne po kontrole (mimo zámek) → `Neaktualni`, klíč zůstává, bez auditu. */
    @Test
    fun neaktualniPriZmeneMeziKontrolouATransakci() = sCore { adresar ->
        val c = Otevirac(adresar).ok()
        val zmeny = mutableListOf<ZmenaCertifikatu>()
        c.poAktivaciCertifikatu = PoAktivaciCertifikatu { zmeny += it }
        val k = ObalKlicu(FakeSpravaKlicu())
        val t = c.t()
        k.poUlozeni = {
            t.vlozCertifikat(t.certifikatRadek(aliasA) + ("otisk_sha256" to lit(leafA.otiskSha256)))
        }
        val s = c.spravaCertifikatu(k)
        assertEquals(ImportVysledek.Neaktualni, s.importuj(PG_A))
        assertEquals(1L, c.pocetCertifikatu(), "jen řádek vložený „zvenku“")
        assertNull(c.aktivniId())
        assertEquals(emptyList(), c.auditCertifikatu())
        assertEquals(emptyList(), k.smazane, "klíč ověřeného páru se při Neaktualni nemaže")
        assertEquals(setOf(aliasA), k.k.klice.keys)
        assertEquals(emptyList(), zmeny, "háček jen po aktivaci")
        // opakovaný import: řádek s otiskem existuje (neaktivní) → ZNOVU, klíč existoval → jen AKTIVACE
        k.poUlozeni = {}
        val r = assertIs<ImportVysledek.Aktivovan>(s.importuj(PG_A))
        assertEquals(ZmenaCertifikatu.ZNOVU_AKTIVOVAN, r.zmena)
        assertEquals(listOf("CERTIFIKAT_AKTIVACE|id=${r.id};predchozi=-;zmena=ZNOVU;pokus=0"), c.auditCertifikatu())
        assertEquals(listOf(ZmenaCertifikatu.ZNOVU_AKTIVOVAN), zmeny)
    }

    /** Alias obsadí jiný otisk až po kontrole → v transakci `KolizeAliasu`, nic se neaktivuje. */
    @Test
    fun kolizeAliasuVTransakci() = sCore { adresar ->
        val c = Otevirac(adresar).ok()
        val k = ObalKlicu(FakeSpravaKlicu())
        val t = c.t()
        k.poUlozeni = {
            // jiný otisk se stejným otiskem16 = týž alias (certifikat_alias_presny, docs/35 kap. 3.7)
            t.vlozCertifikat(
                t.certifikatRadek(aliasA) + ("otisk_sha256" to lit(leafA.otiskSha256.take(16) + "c".repeat(48))),
            )
        }
        assertEquals(
            ImportVysledek.Odmitnut(DuvodOdmitnutiImportu.KolizeAliasu),
            c.spravaCertifikatu(k).importuj(PG_A),
        )
        assertNull(c.aktivniId())
        assertEquals(emptyList(), c.auditCertifikatu())
    }

    /**
     * `tedRef` = max(hodiny, čas FS, ověřený `dat_prij`) (kap. 5.2): hodiny pozadu před `platny_od`, ale přijatý
     * pokus s platným měřením času (label `datPrijOvereny`, PR 8) posune `tedRef` → import projde. Potvrzená
     * tržba se do `EIC_FRONTA_JINY` nepočítá.
     */
    @Test
    fun tedRefZOverenehoDatPrij() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.ok()
        val t = c.t()
        assertTrue(leafA.platnyOd < t.cas - 600 && leafA.platnyDo > t.cas + 600, "předpoklad vektoru")
        o.hodiny.cas = leafA.platnyOd - 601
        val s = c.spravaCertifikatu(FakeSpravaKlicu())
        assertEquals(ImportVysledek.Odmitnut(DuvodOdmitnutiImportu.JesteNeplati), s.importuj(PG_A))
        t.potvrd(t.trzba(), odchylkaCasuS = 0) // dat_prij = dat_odesl = t.cas, platné měření
        val r = assertIs<ImportVysledek.Aktivovan>(s.importuj(PG_A))
        assertEquals(ZmenaCertifikatu.NOVY, r.zmena)
        assertEquals(emptySet(), r.info)
    }

    /**
     * Neověřený `dat_prij` (`|odchylka_casu_s|` > `VypocetCasu.MEZ_DB_S` = 287 s – label `datPrijOvereny` po PR 8,
     * týž jako fronta) se do `tedRef` nepočítá.
     */
    @Test
    fun neoverenyDatPrijSeNepocita() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.ok()
        val t = c.t()
        val a = t.trzba()
        val p = t.pokus(a)
        val pok = t.pokProstredi(t.uuid(p))
        // odchylka = čas zařízení (dat_odesl = t.cas) − čas FS (dat_prij)
        t.ukonci(p, StavPokusu.PRIJATO, pok = pok, datPrij = t.cas + 288, odchylkaCasuS = -288)
        o.hodiny.cas = leafA.platnyOd - 601
        val s = c.spravaCertifikatu(FakeSpravaKlicu())
        assertEquals(ImportVysledek.Odmitnut(DuvodOdmitnutiImportu.JesteNeplati), s.importuj(PG_A, fronta))
        // kontrola: ověřený dat_prij (odchylka na mezi 287 s) tedRef posune
        val b = t.trzba()
        val pb = t.pokus(b)
        t.ukonci(pb, StavPokusu.PRIJATO, pok = t.pokProstredi(t.uuid(pb)), datPrij = t.cas + 287, odchylkaCasuS = -287)
        assertIs<ImportVysledek.Aktivovan>(s.importuj(PG_A, fronta))
    }

    /** Hranice `Prosly` (≤ tedRef + 600) a `JesteNeplati` (> tedRef + 600): těsně uvnitř import projde. */
    @Test
    fun hranicePlatnosti() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.ok()
        val s = c.spravaCertifikatu(FakeSpravaKlicu())
        o.hodiny.cas = leafA.platnyDo - 601
        assertEquals(ZmenaCertifikatu.NOVY, assertIs<ImportVysledek.Aktivovan>(s.importuj(PG_A)).zmena)
        o.hodiny.cas = leafA.platnyOd - 600
        assertEquals(ZmenaCertifikatu.BEZ_ZMENY, assertIs<ImportVysledek.Aktivovan>(s.importuj(PG_A)).zmena)
    }

    /** `BRZY_KONCI` = `platny_do ≤ tedRef + 30 dní` (docs/49); jen informace, i u `BEZ_ZMENY`. */
    @Test
    fun hraniceBrzyKonci() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.ok()
        val s = c.spravaCertifikatu(FakeSpravaKlicu())
        o.hodiny.cas = leafA.platnyDo - 30L * 86_400 - 1
        assertEquals(emptySet(), assertIs<ImportVysledek.Aktivovan>(s.importuj(PG_A)).info)
        o.hodiny.cas += 1
        val r = assertIs<ImportVysledek.Aktivovan>(s.importuj(PG_A))
        assertEquals(ZmenaCertifikatu.BEZ_ZMENY, r.zmena)
        assertEquals(setOf(VarovaniCertifikatu.BRZY_KONCI), r.info)
    }

    /** Aktivace nového certifikátu pásmo ve frontě zruší (docs/49 kap. 7). */
    @Test
    fun novyCertifikatPasmoZrusi() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.ok()
        val t = c.t()
        o.hodiny.cas = leafA.platnyDo - 40L * 86_400
        val stary = o.hodiny.cas + 5L * 86_400
        t.vlozCertifikat(t.certifikatRadek(aktivni = true) + ("platny_do" to "$stary"))
        suspend fun konec(): KonecCertifikatu? {
            realne { c.frontaImpl.prepocitejStav() }
            return c.fronta.stav.value.konecCertifikatu
        }
        assertEquals(KonecCertifikatu(PasmoCertifikatu.VELMI_BRZY, stary), konec())
        assertIs<ImportVysledek.Aktivovan>(c.spravaCertifikatu(FakeSpravaKlicu()).importuj(PG_A))
        assertNull(konec())
    }

    /**
     * Varování s potvrzením a informace zároveň: `VyzadujePotvrzeni` nese jen varování s potvrzením, audit
     * `potvrzeno=` jen je; `BRZY_KONCI` přijde v `Aktivovan.info`.
     */
    @Test
    fun potvrzeniBezInformaci() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.ok()
        val t = c.t()
        t.trzba()
        o.hodiny.cas = leafA.platnyDo - 86_400
        val s = c.spravaCertifikatu(FakeSpravaKlicu())
        assertEquals(ImportVysledek.VyzadujePotvrzeni(fronta, 1), s.importuj(PG_A))
        // potvrzení navíc (nevyžadované) nevadí
        val r = assertIs<ImportVysledek.Aktivovan>(s.importuj(PG_A, fronta + VarovaniCertifikatu.OID_NEZNAME))
        assertEquals(setOf(VarovaniCertifikatu.BRZY_KONCI), r.info)
        assertEquals(
            "CERTIFIKAT_IMPORT|id=${r.id};otisk=${leafA.otiskSha256.take(16)};zdroj=ROOT;potvrzeno=EIC_FRONTA_JINY",
            c.auditCertifikatu().first(),
        )
    }

    /** [C12 A] počítají se jen `CEKA` a `ODMITNUTA` s jiným EIČ; tržba se stejným EIČ ani potvrzená ne. */
    @Test
    fun frontaJenCekaAOdmitnutaSJinymEic() = sCore { adresar ->
        val c = Otevirac(adresar).ok()
        val t = c.t()
        // stejné EIČ jako certifikát, CEKA → nepočítá se
        val r0 = t.trzbaRadek()
        t.vloz(
            "trzba",
            r0 + ("eic_popl" to lit(SyntetickeCertifikaty.EIC)) +
                ("data_xml" to r0.getValue("data_xml").replace(EIC, SyntetickeCertifikaty.EIC)),
        )
        t.potvrd(t.trzba())
        val s = c.spravaCertifikatu(FakeSpravaKlicu())
        val r = assertIs<ImportVysledek.Aktivovan>(s.importuj(PG_A))
        assertEquals(ZmenaCertifikatu.NOVY, r.zmena)
        // ODMITNUTA s jiným EIČ → počítá se (B, jiný otisk); nová TestDb = pokus s aktivním certifikátem A
        val t2 = c.t()
        t2.odmitni(t2.trzba())
        assertEquals(ImportVysledek.VyzadujePotvrzeni(fronta, 1), s.importuj(PG_B))
        t.trzba()
        assertEquals(ImportVysledek.VyzadujePotvrzeni(fronta, 2), s.importuj(PG_B))
    }

    /** Neznámá PG CA se znakem testu [C10 A]: jen informace `VYDAVATEL_PG_NEZNAMY`, zdroj `ZNAK_TESTU`. */
    @Test
    fun vydavatelPgNeznamy() = sCore { adresar ->
        val c = Otevirac(adresar).ok()
        val k = FakeSpravaKlicu()
        val nova = p12(
            SyntetickeCertifikaty.LEAF_NOVA_PG,
            SyntetickeCertifikaty.NOVA_PG_SUB,
            SyntetickeCertifikaty.NOVA_PG_ROOT,
        )
        val r = assertIs<ImportVysledek.Aktivovan>(c.spravaCertifikatu(k).importuj(nova))
        assertEquals(ZmenaCertifikatu.NOVY, r.zmena)
        assertEquals(setOf(VarovaniCertifikatu.VYDAVATEL_PG_NEZNAMY), r.info)
        val o16 = otisk16(SyntetickeCertifikaty.LEAF_NOVA_PG)
        assertEquals(
            "CERTIFIKAT_IMPORT|id=${r.id};otisk=$o16;zdroj=ZNAK_TESTU;potvrzeno=-",
            c.auditCertifikatu().first(),
        )
        assertNull(c.driver.dotazString("SELECT root_otisk FROM certifikat WHERE id = ${r.id}"))
        assertEquals(1, k.pocetUlozeni)
    }

    /** Leaf bez AKI: `vydavatel_aki` NULL; bez politik `politika_oid` NULL. */
    @Test
    fun leafBezAkiABezPolitik() = sCore { adresar ->
        val c = Otevirac(adresar).ok()
        val r = assertIs<ImportVysledek.Aktivovan>(
            c.spravaCertifikatu(FakeSpravaKlicu())
                .importuj(p12(SyntetickeCertifikaty.LEAF_PG_BEZ_AKI, VerejneCa.PG_SUB, VerejneCa.PG_ROOT)),
        )
        assertNull(c.driver.dotazString("SELECT vydavatel_aki FROM certifikat WHERE id = ${r.id}"))
        assertNull(c.driver.dotazString("SELECT politika_oid FROM certifikat WHERE id = ${r.id}"))
        val info = assertIs<ProdejVysledek.Ok<InfoCertifikatu?>>(c.spravaCertifikatu(FakeSpravaKlicu()).aktivni())
        assertEquals(r.id, info.hodnota?.id)
    }

    /** Úklid [C8 A] ostře `platny_do < tedRef`: rovno tedRef zůstane, o sekundu dřív se smaže. */
    @Test
    fun hraniceUklidu() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.ok()
        val t = c.t()
        val rovno = t.aliasProstredi()
        val driv = t.aliasProstredi()
        t.vlozCertifikat(t.certifikatRadek(rovno) + ("platny_do" to "${o.hodiny.cas}"))
        t.vlozCertifikat(t.certifikatRadek(driv) + ("platny_do" to "${o.hodiny.cas - 1}"))
        val k = FakeSpravaKlicu()
        assertIs<ImportVysledek.Aktivovan>(c.spravaCertifikatu(k).importuj(PG_A))
        assertEquals(listOf(driv), k.smazane)
    }

    /** Selhání úklidu (false i výjimka) výsledek ani háček nezmění; aktivní klíč se nikdy nemaže. */
    @Test
    fun poruchaUkliduNemeniVysledek() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.ok()
        val t = c.t()
        val prosly = t.aliasProstredi()
        t.vlozCertifikat(t.certifikatRadek(prosly) + ("platny_do" to "1750000000"))
        val zmeny = mutableListOf<ZmenaCertifikatu>()
        c.poAktivaciCertifikatu = PoAktivaciCertifikatu { zmeny += it }
        val k = ObalKlicu(FakeSpravaKlicu())
        val s = c.spravaCertifikatu(k)
        k.smaz = { false }
        assertEquals(ZmenaCertifikatu.NOVY, assertIs<ImportVysledek.Aktivovan>(s.importuj(PG_A)).zmena)
        k.smaz = { error("Keychain CZ9900000001") }
        assertEquals(ZmenaCertifikatu.BEZ_ZMENY, assertIs<ImportVysledek.Aktivovan>(s.importuj(PG_A)).zmena)
        assertEquals(listOf(prosly, prosly), k.smazane, "úklid se opakuje při každém importu")
        assertEquals(listOf(ZmenaCertifikatu.NOVY, ZmenaCertifikatu.BEZ_ZMENY), zmeny)
        assertTrue(aliasA !in k.smazane)
    }

    /**
     * Zrušení během ukládání klíče (před transakcí): zrušení propadne, DB beze změny, zámek se uvolní; osiřelý
     * klíč při dalším importu → `NOVY` s `Ulozeno(novy = false)` (kap. 5.3 „pád mezi 5 a 6“), audit nového tvaru.
     */
    @Test
    fun zruseniPredTransakciOsirelyKlic() = sCore { adresar ->
        val c = Otevirac(adresar).ok()
        val k = FakeSpravaKlicu()
        k.cekaniMs = 300
        val s = c.spravaCertifikatu(k)
        realne {
            coroutineScope {
                val j = launch(Dispatchers.Default) { s.importuj(PG_A) }
                cekejNa { k.pocetUlozeni == 1 }
                j.cancel()
                j.join()
                assertTrue(j.isCancelled)
            }
        }
        assertEquals(0L, c.pocetCertifikatu())
        assertEquals(emptyList(), c.auditCertifikatu())
        assertEquals(setOf(aliasA), k.klice.keys, "osiřelý klíč zůstal")
        k.cekaniMs = 0
        val r = assertIs<ImportVysledek.Aktivovan>(realne { s.importuj(PG_A) })
        assertEquals(ZmenaCertifikatu.NOVY, r.zmena)
        assertEquals(2, k.pocetUlozeni)
        assertEquals(1, k.zapsane.size, "druhé uložení klíč jen našlo")
        assertEquals(
            "CERTIFIKAT_IMPORT|id=${r.id};otisk=${leafA.otiskSha256.take(16)};zdroj=ROOT;potvrzeno=-",
            c.auditCertifikatu().first(),
        )
    }

    /** `overUlozeny` po řízené výměně (`Ulozeno(novy, vymenen)`) s `Nesouhlasi` → nově zapsaný klíč se smaže. */
    @Test
    fun nesouhlasiPoVymeneSmaze() = sCore { adresar ->
        val c = Otevirac(adresar).ok()
        val k = FakeSpravaKlicu()
        k.vysledekUlozeni = UlozeniKlice.Ulozeno(novy = true, vymenen = true)
        k.overeni = OvereniKlice.Nesouhlasi
        assertEquals(ImportVysledek.OvereniPodpisuSelhalo, c.spravaCertifikatu(k).importuj(PG_A))
        assertEquals(listOf(aliasA), k.smazane)
        assertEquals(0L, c.pocetCertifikatu())
    }
}
