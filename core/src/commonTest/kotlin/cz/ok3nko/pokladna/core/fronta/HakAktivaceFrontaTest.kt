@file:OptIn(kotlin.concurrent.atomics.ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.core.fronta

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.certifikat.AliasKlice
import cz.ok3nko.eet.certifikat.VarovaniCertifikatu
import cz.ok3nko.eet.crypto.DruhChybyPodpisu
import cz.ok3nko.eet.crypto.EetPodpisException
import cz.ok3nko.eet.crypto.NactenyP12
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.UdajePokladny
import cz.ok3nko.pokladna.core.VarovaniUdaju
import cz.ok3nko.pokladna.core.ZmenaZVysledek
import cz.ok3nko.pokladna.core.db.EIC
import cz.ok3nko.pokladna.core.db.cekejNa
import cz.ok3nko.pokladna.core.db.dotazLong
import cz.ok3nko.pokladna.core.db.exec
import cz.ok3nko.pokladna.core.db.h
import cz.ok3nko.pokladna.core.db.ok
import cz.ok3nko.pokladna.core.db.pol
import cz.ok3nko.pokladna.core.db.radky
import cz.ok3nko.pokladna.core.db.realne
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.konfigurace.FakeSpravaKlicu
import cz.ok3nko.pokladna.core.konfigurace.ImportVysledek
import cz.ok3nko.pokladna.core.konfigurace.PG_A
import cz.ok3nko.pokladna.core.konfigurace.PG_B
import cz.ok3nko.pokladna.core.konfigurace.PoAktivaciCertifikatu
import cz.ok3nko.pokladna.core.konfigurace.SyntetickeCertifikaty
import cz.ok3nko.pokladna.core.konfigurace.ZmenaCertifikatu
import cz.ok3nko.pokladna.core.konfigurace.udaje
import cz.ok3nko.pokladna.core.model.Spoustec
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/**
 * docs/31 kap. 5.7 a 14 (C5 A, rozhodnutí autora 15. 12. 2026) [MERGE]: háček aktivace certifikátu zapojený
 * v `PokladnaCore` a řez certifikátu se **skutečnou** `FrontaEet` a **skutečným** `spravaCertifikatu.importuj`
 * (syntetické PG certifikáty A, B; fake úložiště klíčů). Případy (a)–(e) z kap. 14 + háček neblokuje import.
 */
class HakAktivaceFrontaTest {
    private val aliasA =
        AliasKlice.pro(EetEnvironment.PLAYGROUND, udaje(SyntetickeCertifikaty.LEAF_PG_BEZ_OID).otiskSha256)

    private fun PokladnaCore.maxPokus(): Long = driver.dotazLong("SELECT coalesce(max(id), 0) FROM pokus_odeslani")!!

    private fun PokladnaCore.pocetPokusu(): Long = pocet("SELECT count(*) FROM pokus_odeslani")

    /**
     * Import přes skutečnou správu certifikátu (a tedy skutečný háček). Varování s potvrzením (EIČ fixture pokladny
     * a tržeb ≠ EIČ syntetického certifikátu) potvrdí jako obsluha v dialogu.
     */
    private suspend fun PokladnaCore.importuj(k: FakeSpravaKlicu, p12: NactenyP12): ImportVysledek.Aktivovan {
        val s = spravaCertifikatu(k)
        val r = s.importuj(p12)
        return assertIs(if (r is ImportVysledek.VyzadujePotvrzeni) s.importuj(p12, r.varovani) else r)
    }

    private suspend fun PokladnaCore.blokace(): Set<Blokace> = realne { frontaImpl.blokace() }.blokace

    /** Počká, až dávka doběhne a nic dalšího se nerozběhne. */
    private suspend fun PokladnaCore.klid() {
        cekejNa { !frontaImpl.pruchodBezi }
        realne { delay(300) }
        cekejNa { !frontaImpl.pruchodBezi }
    }

    /**
     * Aktivace certifikátu [id] přímým SQL proti skutečným triggerům (jen test triggerů níže): deaktivace aktivního,
     * audit `CERTIFIKAT_AKTIVACE` a hned `aktivni = 1` na zápisovém dispečeru.
     */
    private suspend fun PokladnaCore.aktivuj(id: Long, zmena: String) = withContext(zapis.dispatcher) {
        val pred = driver.dotazLong("SELECT id FROM certifikat WHERE aktivni = 1")?.takeIf { it != id }
        driver.exec("UPDATE certifikat SET aktivni = 0 WHERE aktivni = 1")
        driver.exec(
            "INSERT INTO udalost (cas, typ, detail) VALUES (1, 'CERTIFIKAT_AKTIVACE', " +
                "'id=$id;predchozi=${pred ?: "-"};zmena=$zmena;pokus=${maxPokus()}')",
        )
        driver.exec("UPDATE certifikat SET aktivni = 1 WHERE id = $id")
    }

    /** Triggery schématu: aktivace bez auditu a řez nad posledním pokusem se odmítnou. */
    @Test
    fun triggeryAktivaceARezu() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1) { t -> t.certifikat(aktivni = false) }
        withContext(c.zapis.dispatcher) {
            c.driver.exec("UPDATE certifikat SET aktivni = 0 WHERE aktivni = 1")
            assertFails { c.driver.exec("UPDATE certifikat SET aktivni = 1 WHERE id = 2") }
            assertFails {
                c.driver.exec(
                    "INSERT INTO udalost (cas, typ, detail) VALUES (1, 'CERTIFIKAT_AKTIVACE', " +
                        "'id=2;predchozi=-;zmena=NOVY;pokus=${c.maxPokus() + 1}')",
                )
            }
        }
        c.aktivuj(2, "NOVY")
        assertEquals(2L, c.driver.dotazLong("SELECT id FROM certifikat WHERE aktivni = 1"))
    }

    /**
     * (d) + `NOVY`: `NOVY` → `CERTIFIKAT` hned a ignoruje globální backoff; `BEZ_ZMENY` → `PLAN` globální backoff
     * respektuje (opakovaný import téhož `.p12` ho neobchází).
     */
    @Test
    fun dNovyIgnorujeBackoffBezZmenyPlan() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1, cert = false)
        val k = FakeSpravaKlicu()
        f.odesilac.skript(nedoruceno)
        assertEquals(ZmenaCertifikatu.NOVY, c.importuj(k, PG_A).zmena)
        cekejNa { f.odesilac.pocet == 1 }
        c.klid()
        assertTrue(c.frontaImpl.backoff.aktivni())
        f.odesilac.skript(prijatoPg())
        assertEquals(ZmenaCertifikatu.BEZ_ZMENY, c.importuj(k, PG_A).zmena)
        realne { delay(500) }
        assertEquals(1, f.odesilac.pocet)
        assertTrue(c.frontaImpl.backoff.aktivni())
        // nový certifikát: CERTIFIKAT globální backoff ignoruje
        assertEquals(ZmenaCertifikatu.NOVY, c.importuj(k, PG_B).zmena)
        cekejNa { c.stavyTrzeb() == listOf("POTVRZENA") }
        assertEquals(2, f.odesilac.pocet)
        assertEquals(emptyList(), c.udalostiTypu("ZASAH_BLOKACE")) // (e)
    }

    /**
     * (a) A → B → A se starou blokací `CERTIFIKAT_ODMITNUT` (kód 4) od A: `ZNOVU_AKTIVOVAN` = změna certifikátu,
     * kód 4 od A neplatí → právě jeden pokus; nový kód 4 blokaci obnoví.
     */
    @Test
    fun aAbaKod4JedenPokus() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 3, cert = false)
        val k = FakeSpravaKlicu()
        f.odesilac.skript(odmitnuto(4))
        val certA = c.kod4OdA(f, k)
        // B bez vlastního pokusu (háček B se neprovede): r1 zůstává pokus s certifikátem A
        c.aktivujBezHacku(k, PG_B)
        // A znovu se skutečným háčkem; odpověď počká, aby šla ověřit blokace před výsledkem pokusu
        val pust = CompletableDeferred<Unit>()
        f.odesilac.odpoved = { z, _ ->
            pust.await()
            f.odesilac.vysledek(odmitnuto(4)(z), z)
        }
        val znovu = c.importuj(k, PG_A)
        assertEquals(ZmenaCertifikatu.ZNOVU_AKTIVOVAN, znovu.zmena)
        assertEquals(certA.id, znovu.id)
        cekejNa { f.odesilac.pocet == 2 } // jen díky řezu aktivace: kód 4 od A (id ≤ řez) neplatí
        assertEquals(emptySet(), c.blokace())
        pust.complete(Unit)
        c.klid()
        assertEquals(2, f.odesilac.pocet) // právě jeden pokus; nový kód 4 blokaci obnovil
        assertEquals(setOf(Blokace.CERTIFIKAT_ODMITNUT), c.blokace())
        assertTrue(c.stavyTrzeb().all { it == "CEKA" }) // R17: kód 4 → tržba čeká
        assertEquals(emptyList(), c.udalostiTypu("ZASAH_BLOKACE")) // (e)
    }

    /**
     * (a) totéž s „pádem“ mezi commitem aktivace A a háčkem (háček se neprovede) a restartem: řez je v DB, blokace
     * neplatí už před dávkou a dávka `START` pošle právě jeden pokus.
     */
    @Test
    fun aRestartMeziCommitemAHackem() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 2, cert = false)
        val k = FakeSpravaKlicu()
        f.odesilac.skript(odmitnuto(4))
        c.kod4OdA(f, k)
        c.aktivujBezHacku(k, PG_B)
        c.poAktivaciCertifikatu = PoAktivaciCertifikatu { } // proces skončí po commitu, před háčkem
        assertEquals(ZmenaCertifikatu.ZNOVU_AKTIVOVAN, c.importuj(k, PG_A).zmena)
        realne { delay(300) }
        assertEquals(1, f.odesilac.pocet)
        assertEquals(emptySet(), c.blokace())
        c.zavri()
        val c2 = f.o.ok()
        assertEquals(emptySet(), c2.blokace()) // řez v DB přežil restart
        assertEquals(
            VysledekDavky.Blokovano(Blokace.CERTIFIKAT_ODMITNUT),
            realne { c2.fronta.zpracuj(Spoustec.START) },
        )
        c2.klid()
        assertEquals(2, f.odesilac.pocet) // právě jeden pokus
        assertEquals(setOf(Blokace.CERTIFIKAT_ODMITNUT), c2.blokace())
        assertTrue(c2.stavyTrzeb().all { it == "CEKA" })
        assertEquals(emptyList(), c2.udalostiTypu("ZASAH_BLOKACE"))
    }

    /** Import A (NOVY) se skutečným háčkem → první pokus s kódem 4 → `CERTIFIKAT_ODMITNUT`, tržby čekají (R17). */
    private suspend fun PokladnaCore.kod4OdA(f: FrontaTest, k: FakeSpravaKlicu): ImportVysledek.Aktivovan {
        val certA = importuj(k, PG_A)
        assertEquals(ZmenaCertifikatu.NOVY, certA.zmena)
        cekejNa { f.odesilac.pocet == 1 }
        klid()
        assertEquals(setOf(Blokace.CERTIFIKAT_ODMITNUT), blokace())
        assertTrue(stavyTrzeb().all { it == "CEKA" })
        return certA
    }

    /** Aktivace bez háčku (žádná dávka, žádný pokus s tímto certifikátem); pak se háček vrátí. */
    private suspend fun PokladnaCore.aktivujBezHacku(k: FakeSpravaKlicu, p12: NactenyP12) {
        val hak = poAktivaciCertifikatu
        poAktivaciCertifikatu = PoAktivaciCertifikatu { }
        importuj(k, p12)
        poAktivaciCertifikatu = hak
    }

    /** (b) `KLIC_OBNOVEN` při blokaci `PODPIS` → právě jeden pokus; s funkčním klíčem tržba projde. */
    @Test
    fun bKlicObnovenPriPodpisu() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1, cert = false)
        val k = FakeSpravaKlicu()
        f.eet.klice.priPodpisu = { throw EetPodpisException(DruhChybyPodpisu.KLIC_CHYBI, null, "X") }
        assertEquals(ZmenaCertifikatu.NOVY, c.importuj(k, PG_A).zmena)
        cekejNa { c.pocetPokusu() == 1L }
        c.klid()
        assertEquals(setOf(Blokace.PODPIS), c.blokace())
        k.klice.remove(aliasA)
        assertEquals(ZmenaCertifikatu.KLIC_OBNOVEN, c.importuj(k, PG_A).zmena)
        cekejNa { c.pocetPokusu() == 2L }
        c.klid()
        assertEquals(2L, c.pocetPokusu()) // právě jeden pokus; nová chyba podpisu blokaci obnovila
        assertEquals(setOf(Blokace.PODPIS), c.blokace())
        f.eet.klice.priPodpisu = {}
        k.klice.remove(aliasA)
        assertEquals(ZmenaCertifikatu.KLIC_OBNOVEN, c.importuj(k, PG_A).zmena)
        cekejNa { c.stavyTrzeb() == listOf("POTVRZENA") }
        assertEquals(emptyList(), c.udalostiTypu("ZASAH_BLOKACE")) // (e)
    }

    /**
     * Kap. 5.7 bod 4: opakovaný import aktivního s funkčním klíčem (`BEZ_ZMENY`, audit `klic=EXISTOVAL`) posune řez
     * klíče → `PODPIS` neplatí a `PLAN` (bez globálního backoffu) pošle právě jeden pokus.
     */
    @Test
    fun bBezZmenyPoPodpisuJedenPokus() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1, cert = false)
        val k = FakeSpravaKlicu()
        f.eet.klice.priPodpisu = { throw EetPodpisException(DruhChybyPodpisu.PODPIS, null, "X") }
        c.importuj(k, PG_A)
        cekejNa { c.pocetPokusu() == 1L }
        c.klid()
        assertEquals(setOf(Blokace.PODPIS), c.blokace())
        assertEquals(ZmenaCertifikatu.BEZ_ZMENY, c.importuj(k, PG_A).zmena)
        cekejNa { c.pocetPokusu() == 2L }
        c.klid()
        assertEquals(2L, c.pocetPokusu())
        assertEquals(setOf(Blokace.PODPIS), c.blokace())
    }

    /** (c) blokace `EIC` nebo `SYSTEMOVA` se aktivací (`NOVY`, `ZNOVU_AKTIVOVAN`) neuvolní → žádný pokus. */
    @Test
    fun cEicASystemovaBezPokusu() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 3, cert = false)
        val k = FakeSpravaKlicu()
        f.odesilac.skript(odmitnuto(6))
        c.importuj(k, PG_A)
        cekejNa { f.odesilac.pocet == 1 }
        c.klid()
        assertEquals(setOf(Blokace.EIC), c.blokace())
        assertEquals(ZmenaCertifikatu.NOVY, c.importuj(k, PG_B).zmena)
        realne { delay(500) }
        assertEquals(1, f.odesilac.pocet)
        assertEquals(setOf(Blokace.EIC), c.blokace())
        // SYSTEMOVA (2× stejný kód) – totéž
        f.odesilac.skript(odmitnuto(3))
        realne { c.fronta.uvolnitBlokaci(Blokace.EIC) }
        cekejNa { f.odesilac.pocet == 2 && !c.frontaImpl.pruchodBezi } // kód 3 → ODMITNUTA, konec
        assertEquals(VysledekDavky.Blokovano(Blokace.SYSTEMOVA), realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        val pred = f.odesilac.pocet
        assertEquals(ZmenaCertifikatu.ZNOVU_AKTIVOVAN, c.importuj(k, PG_A).zmena)
        realne { delay(500) }
        assertEquals(pred, f.odesilac.pocet)
        assertEquals(setOf(Blokace.SYSTEMOVA), c.blokace())
    }

    /**
     * [C11 A] × Q-4b-2 A: import přijme certifikát s `platny_od` do `tedRef + 600 s`; háček (`CERTIFIKAT`) pak
     * skončí blokací `CERT_NEPOUZITELNY` bez pokusu a fronta naplánuje pokus na `platny_od + 60 s`.
     */
    @Test
    fun platnyOdVRezerveImportuPlanujeFronta() = sCore { a ->
        val f = FrontaTest(a)
        val od = udaje(SyntetickeCertifikaty.LEAF_PG_BEZ_OID).platnyOd
        f.hodiny.cas = od - 300
        val c = f.otevri(trzeb = 1, cert = false, nastaveni = NastaveniFronty(realnyCas = { f.hodiny.cas }))
        assertEquals(ZmenaCertifikatu.NOVY, c.importuj(FakeSpravaKlicu(), PG_A).zmena)
        cekejNa { (od + FrontaEet.REZERVA_PLATNOSTI_OD_S - f.hodiny.cas).seconds in f.eet.planovac.plany.load() }
        c.klid()
        assertEquals(setOf(Blokace.CERT_NEPOUZITELNY), c.blokace())
        assertEquals(0L, c.pocetPokusu())
        assertEquals(0, f.eet.klice.podepisovacu.load())
    }

    /**
     * Háček jen zařadí dávku (`scope.launch`): import se vrátí, i když dávka visí v odeslání, a další import během
     * běžící dávky neuvázne na `zamekCertifikatu`.
     */
    @Test
    fun hacekNeblokujeImport() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1, cert = false)
        val k = FakeSpravaKlicu()
        val uvolni = CompletableDeferred<Unit>()
        f.odesilac.odpoved = { z, _ ->
            uvolni.await()
            f.odesilac.prijato(z)
        }
        assertEquals(ZmenaCertifikatu.NOVY, realne(5.seconds) { c.importuj(k, PG_A) }.zmena)
        cekejNa { f.odesilac.pocet == 1 }
        assertEquals(ZmenaCertifikatu.BEZ_ZMENY, realne(5.seconds) { c.importuj(k, PG_A) }.zmena)
        uvolni.complete(Unit)
        cekejNa { c.stavyTrzeb() == listOf("POTVRZENA") }
        assertEquals(1, f.odesilac.pocet)
    }

    /**
     * docs/44 kap. 3: pokus zabraný před výměnou doběhne se starým certifikátem a skončí kódem 4 až **po** aktivaci
     * nového. Nový certifikát to neblokuje a táž `Data` odejdou s novým.
     */
    @Test
    fun kod4StarehoPokusuPoVymeneNeblokujeNovy() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 2, cert = false)
        val k = FakeSpravaKlicu()
        val pust = CompletableDeferred<Unit>()
        f.odesilac.odpoved = { z, _ ->
            if (f.odesilac.pocet == 1) {
                pust.await()
                f.odesilac.vysledek(odmitnuto(4)(z), z)
            } else {
                f.odesilac.prijato(z)
            }
        }
        val certA = c.importuj(k, PG_A)
        cekejNa { f.odesilac.pocet == 1 }
        val certB = c.importuj(k, PG_B)
        assertEquals(ZmenaCertifikatu.NOVY, certB.zmena)
        assertEquals(1, f.odesilac.pocet) // starý pokus pořád běží
        pust.complete(Unit)
        cekejNa { c.stavyTrzeb() == listOf("POTVRZENA", "POTVRZENA") }
        c.klid()
        assertEquals(emptySet(), c.blokace())
        assertEquals(
            listOf("${certA.id}", "${certB.id}", "${certB.id}"),
            c.certifikatyPokusu(),
        )
        val (prvni, ostatni) = f.odesilac.pripravene.load().let { it.first() to it.drop(1) }
        val opakovani = ostatni.single { it.second == prvni.second } // táž `Data`
        assertTrue(prvni.first.prvniZaslani)
        assertFalse(opakovani.first.prvniZaslani)
        assertNotEquals(prvni.first.uuidZpravy, opakovani.first.uuidZpravy)
        assertTrue(ostatni.single { it.second != prvni.second }.first.prvniZaslani) // druhá tržba poprvé
        assertTrue(aliasA in k.klice) // klíč starého certifikátu zůstává (C8 A)
    }

    /**
     * docs/44 kap. 6, podmínka k Q1: změna EIČ téhož poplatníka v pořadí Údaje pokladny → certifikát. Mezi kroky
     * zůstává starý certifikát aktivní a podepisuje; nový pak projde bez `EIC_JINY_NEZ_POKLADNA` (to UI zakazuje).
     */
    @Test
    fun zmenaEicNejdrivUdajePakCertifikat() = sCore { a ->
        val f = FrontaTest(a)
        f.odesilac.skript(nedoruceno)
        val c = f.otevri(trzeb = 1, cert = false) { t ->
            t.vlozCertifikat(t.certifikatRadek(aktivni = true) + ("eic" to "'$EIC'"))
        }
        val k = FakeSpravaKlicu()
        val s = c.spravaCertifikatu(k)
        val stary = s.aktivni().ok()!!.id
        // opačné pořadí: varování, které UI nedovolí potvrdit; nic se nezměnilo
        val predem = assertIs<ImportVysledek.VyzadujePotvrzeni>(s.importuj(PG_A))
        assertTrue(VarovaniCertifikatu.EIC_JINY_NEZ_POKLADNA in predem.varovani)
        assertEquals(stary, s.aktivni().ok()!!.id)

        // 1. údaje pokladny
        val nove = UdajePokladny(SyntetickeCertifikaty.EIC, 11, "pokl-1", 2000)
        // syntetický EIČ certifikátu má chybný kontrolní součet, core ho před certifikátem nepřijme (docs/46 kap. 0)
        assertEquals(
            ZmenaZVysledek.NeplatneUdaje(listOf("eicPopl")),
            c.konfigurace.upravPokladnu(nove, VarovaniUdaju.entries.toSet()),
        )
        // stav, který by jinak vznikl (EIČ změněný před certifikátem), se nahradí přímým zápisem
        c.zapis.zapis { c.driver.exec("UPDATE pokladna SET eic_popl = '${SyntetickeCertifikaty.EIC}'") }

        // mezi kroky: prodej běží a starý certifikát podepisuje
        assertEquals(stary, s.aktivni().ok()!!.id)
        realne { c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok() }
        cekejNa { f.odesilac.pocet >= 1 }
        c.klid()
        assertEquals(setOf("$stary"), c.certifikatyPokusu().toSet())

        // 2. certifikát: zbývá jen potvrdit frontu se starým EIČ
        f.odesilac.skript(prijatoPg())
        val fronta = setOf(VarovaniCertifikatu.EIC_FRONTA_JINY)
        assertEquals(ImportVysledek.VyzadujePotvrzeni(fronta, 1), s.importuj(PG_A))
        val novy = assertIs<ImportVysledek.Aktivovan>(s.importuj(PG_A, fronta))
        assertEquals(novy.id, s.aktivni().ok()!!.id)
        cekejNa { c.stavyTrzeb() == listOf("POTVRZENA", "POTVRZENA") }
        assertEquals("${novy.id}", c.certifikatyPokusu().last())
        // stará tržba odešla s původním EIČ, nová s novým
        val data = f.odesilac.pripravene.load().map { it.second }.toSet()
        assertEquals(2, data.size)
        assertEquals(1, data.count { "eic_popl=\"$EIC\"" in it })
        assertEquals(1, data.count { "eic_popl=\"${SyntetickeCertifikaty.EIC}\"" in it })
    }

    private fun PokladnaCore.certifikatyPokusu(): List<String> =
        driver.radky("SELECT certifikat_id FROM pokus_odeslani ORDER BY id", 1)
}
