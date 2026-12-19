package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.crypto.Sha256
import cz.ok3nko.pokladna.core.db.dataXml
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.sCore
import kotlinx.coroutines.test.TestResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Mezery validátoru evidence (docs/43 kap. 2.7): podvržené soubory, které dříve **prošly celou obnovou** (výsledek
 * `Ok`), ač by je triggery nebo služby do evidence nepustily. Po doplnění pravidel validátor všechny odmítá, kromě
 * vědomě přijatých případů (označeny „PŘIJATO“ a ověřeny jako `Ok`). Soubory odmítané přesně určeným pravidlem jsou
 * ve [ValidatorEvidenceTest] a [ValidatorOpravyTest].
 */
@Suppress("TooManyFunctions") // jedna mezera = jeden test
class ValidatorMezeryTest {
    private fun odmitne(vararg sql: String): TestResult = sCore { _ ->
        val v = nactiPodvrh(fixturaDb(), sql.toList()) ?: return@sCore
        assertNotEquals("Ok", v.kod, "podvržený soubor prošel obnovou")
    }

    // --- tržby a čísla ---

    /**
     * `ValidatorEvidence.dataTrzeb` čte tržby od `id = 1`, takže Data tržby s `id` ≤ 0 nikdo neporovná. Dopad: fronta
     * odešle do FS Data s jiným časem (nebo jiným obsahem mimo atributy v CHECK), než ukazuje evidence.
     */
    @Test
    fun dataTrzbySNekladnymId() = odmitne(
        *noveCislo(),
        vlozTrzbu(c(7), id = "-1", data = dataXml("2700000007", 10_000, datTrzby = CAS_ZALOHY - 86_400 * 365)),
    )

    /**
     * Opačný směr `trzba_cislo` chybí: číslo `POUZITO` bez tržby (smazaná tržba). Dopad: neodeslaná tržba zmizí
     * z fronty, historie, uzávěrky i součtů bez upozornění; v exportu zůstane prázdný řádek použitého čísla.
     */
    @Test
    fun cisloPouzitoBezTrzby() = odmitne(*noveCislo())

    /** Dopad: náhled otevřenou QR platbu neukáže (JOIN), takže chybí varování, že číslo propadne. */
    @Test
    fun rezervovaneQrBezRezervace() = sCore { _ ->
        val zip = zipPodvrhu(
            fixturaDb(),
            listOf("DELETE FROM rezervace_polozka", "DELETE FROM rezervace_qr"),
            EetEnvironment.PLAYGROUND,
        ) ?: return@sCore
        val (v, novy) = nactiDoNovehoTelefonu(zip)
        platforma.smaz(novy)
        // přijato (obnova se nezastaví), ale náhled otevřené číslo ukáže, jen bez částek
        val n = assertIs<ObnovaVysledek.Ok<NahledObnovy>>(v).hodnota
        val qr = assertNotNull(n.qr, "otevřená QR platba chybí v náhledu")
        assertEquals(null, qr.castkaQr)
        assertTrue(VarovaniNahledu.QR_PROPADNE in n.varovani)
    }

    /**
     * Rok čísla se neporovnává s časem přidělení. Dopad: prodej stojí na `ROK_PRED_POTVRZENYM` až do potvrzení času
     * a tržba z roku 2027 patří do ročního exportu 2099.
     */
    @Test
    fun rokCislaNeodpovidaCasuPrideleni() = odmitne(
        "INSERT INTO ciselna_rada (rok, zarizeni, posledni) VALUES (2099, 0, 1)",
        "INSERT INTO cislo_dokladu (porad_cis, rok, zarizeni, poradi, ucel, stav, pridelen, uzavren) " +
            "VALUES (${c(1, rok = 2099)}, 2099, 0, 1, 'HOTOVE', 'POUZITO', $CAS_ZALOHY, $CAS_ZALOHY)",
        vlozTrzbu(c(1, rok = 2099)),
    )

    /** Trigger `trzba_storno` odmítá vratku bez vazby k číslu z této DB; pravidlo hlídá jen součet do výše prodeje. */
    @Test
    fun vratkaBezVazbyKCisluTetoPokladny() = odmitne(
        *noveCislo(ucel = "STORNO"),
        vlozTrzbu(c(7), castka = -5_000, typ = "STORNO", puvodni = "NULL, 'PRODEJ_NEDOSTUPNY', ${c(1)}"),
    )

    /**
     * Tvar `puvodni_porad_cis` (10 číslic, u `JINE_ZARIZENI` XSD) validátor nekontroluje: projde libovolně dlouhý
     * text, NUL i řídicí znaky. Dopad: cizí text v detailu, na účtence a v exportu (CSV vzorec neutralizuje).
     */
    @Test
    fun puvodniCisloVratkySNulAMimoXsd() = odmitne(
        *noveCislo(ucel = "STORNO"),
        vlozTrzbu(
            c(7),
            castka = -100,
            typ = "STORNO",
            puvodni = "NULL, 'PRODEJ_NEDOSTUPNY', '=HYPERLINK(\"x\")' || char(0) || char(10) || 'ž'",
        ),
    )

    /** `typeof` položek se nekontroluje. Dopad: cena a množství se po obnově čtou jako 0 (účtenka, historie, CSV). */
    @Test
    fun textVCeneAMnozstviPolozky() = odmitne(
        "UPDATE polozka SET cena_jednotkova = 'abc', cena_celkem = 'abc', mnozstvi_tisicin = 'abc' WHERE trzba_id = 2",
    )

    @Test
    fun textVCeneRezervovanePolozky() =
        odmitne("UPDATE rezervace_polozka SET cena_jednotkova = 'abc', cena_celkem = 'abc'")

    /** POK má být u každé tržby jiný. Dopad: neodeslaná tržba vypadá jako přijatá a fronta ji nikdy nepošle. */
    @Test
    fun pokJineTrzbyUPokusuITrzby() = odmitne(
        "UPDATE pokus_odeslani SET stav = 'PRIJATO', duvod = NULL, pok = (SELECT pok FROM trzba WHERE id = 1), " +
            "dat_prij = $CAS_ZALOHY, test = 1, podpis_overen = 1 WHERE id = 2",
        "UPDATE trzba SET stav_eet = 'POTVRZENA', pok = (SELECT pok FROM trzba WHERE id = 1), dat_prij = $CAS_ZALOHY " +
            "WHERE id = 2",
    )

    /** `CEKA` s přijatým pokusem (obě se zapisují v jedné transakci). Dopad: už přijatá tržba se pošle znovu. */
    @Test
    fun prijataTrzbaVracenaDoFronty() =
        odmitne("UPDATE trzba SET stav_eet = 'CEKA', pok = NULL, dat_prij = NULL WHERE id = 1")

    // --- události, které něco povolují ---

    /**
     * Trigger `udalost_certifikat_rez`. Dopad: odmítnutí kódem 4 (a chyby podpisu) spadnou „před řez“, blokace nikdy
     * nevznikne a fronta posílá dál s odmítaným certifikátem: ověřeno 5 odeslání místo 1 (porušení R17).
     */
    @Test
    fun rezCertifikatuNadPoslednimPokusem() =
        odmitne(vlozUdalost("CERTIFIKAT_AKTIVACE", "id=1;predchozi=-;zmena=ZNOVU;pokus=999999999"))

    /** Týž dopad, navíc pro všechny blokace; `ZASAH_BLOKACE` nemá trigger, v tabulce kap. 2.7 proto chybí úplně. */
    @Test
    fun rezZasahuBlokaceNadPoslednimPokusem() =
        odmitne(vlozUdalost("ZASAH_BLOKACE", "blokace=CERTIFIKAT_ODMITNUT;pokus=999999999"))

    /**
     * Trigger `qr_po_restartu`, vazba bez příčiny. Dopad: účtenka tržby 1 nese cizí VS a vratka k číslu 5 se odkáže na
     * tržbu 1. Záznamy `zaplaceno` a `odmitnuto` působí jen spolu s `CISLO_PROPADLO(restart=1)` a `RESTART_RADY`;
     * taková úplná sada je k nerozeznání od skutečné (docs/43 R2) a samotný záznam nic nezmění.
     */
    @Test
    fun qrPoRestartuVazbaBezPriciny() = odmitne(vlozUdalost("QR_PO_RESTARTU", "porad=2700000001;puvodni=2700000005"))

    /** `idT`/`idC` nad evidencí. Dopad: `PRED_POSLEDNIM_ZAZNAMEM` nezasáhne ani s hodinami o 30 dní zpět. */
    @Test
    fun potvrzeniCasuSeSnimkemNadEvidenci() = odmitne(
        vlozUdalost("NEVEROHODNY_CAS", "potvrzeno;duvod=PRED_POSLEDNIM_ZAZNAMEM;ted=1;idT=999999999;idC=999999999"),
    )

    // --- uzávěrky, exporty, certifikáty, čítače ---

    /** Součty uzávěrky se s tržbami rozsahu neporovnávají (platby a typ tržby jsou neměnné, přepočet by seděl vždy). */
    @Test
    fun souctyUzaverkyNeodpovidajiTrzbamProjdou() = sCore { _ ->
        // PŘIJATO: tržby se ročně mažou a součty bez podpisu nelze ověřit (docs/43 R2); uzávěrka je jen informativní
        val v = nactiPodvrh(fixturaDb(), listOf("UPDATE uzaverka SET prodej_hotove = 99999900")) ?: return@sCore
        assertEquals("Ok", v.kod)
    }

    /**
     * Důvod vynechání „po obnově jsou všechny exporty zastaralé“ neplatí: zastaralost se počítá z `OBNOVA_ZALOHY`
     * s `id > udalost_max`. Dopad: podvržený potvrzený export roku zůstane platný.
     */
    @Test
    fun exportRokuSMaximyNadEvidenci() = odmitne(
        "UPDATE export_dat SET udalost_max = 999999999, trzba_max = 999999999, potvrzeno = $CAS_ZALOHY",
    )

    /** `LIMIT 50` v `ZdrojDb.certifikaty`: DER a otisk 51. a dalšího certifikátu nikdo neporovná. */
    @Test
    fun padesatyPrvniCertifikatSVadnymOtiskem() = odmitne(
        *(2..51).map { i ->
            val der = ByteArray(400) { if (it == 0) 0x30 else (i + it).toByte() }
            val otisk = if (i == 51) "f".repeat(64) else Sha256.digest(der).toHexString()
            val hodnoty = "$i, 'eet-pg-${otisk.take(16)}', x'${der.toHexString()}', '$otisk', 'CN=x', 'CN=y', 1, 2, 1"
            "INSERT INTO certifikat (id, alias, der, otisk_sha256, subjekt, vydavatel, platny_od, platny_do, " +
                "importovan) VALUES ($hodnoty)"
        }.toTypedArray(),
    )

    /**
     * Čítač AUTOINCREMENT na konci rozsahu (stačí i řádek s takovým `id`). Dopad: u `trzba` skončí každý prodej
     * výsledkem `Chyba`, u `udalost` každý zápis auditu (zrušení QR, volba Z) – obnovený telefon neprodává.
     */
    @Test
    fun citacTrzebNaKonciRozsahu() =
        odmitne("UPDATE sqlite_sequence SET seq = 9223372036854775807 WHERE name = 'trzba'")

    // --- nastavení: předání pro Z3b ---

    /**
     * Klíče `obnova.*` a `doslani.*` Z3a nehodnotí a ponechá je v dočasné kopii (čistí je příprava v Z3b, docs/43
     * kap. 2.4 řádek 1). Test drží předání: až je validátor začne odmítat, musí se změnit vědomě.
     */
    @Test
    fun kliceObnovyADoslaniProjdouBezHodnoceni() = sCore { _ ->
        val v = nactiPodvrh(
            fixturaDb(),
            listOf("INSERT INTO nastaveni (klic, hodnota) VALUES ('obnova.ceka_volba', 'x'), ('doslani.1', 'x')"),
        ) ?: return@sCore
        assertEquals("Ok", v.kod)
    }
}
