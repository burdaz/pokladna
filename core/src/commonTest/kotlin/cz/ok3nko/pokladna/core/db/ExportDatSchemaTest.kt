package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.model.DuvodPropadnuti
import cz.ok3nko.pokladna.core.model.StavCisla
import cz.ok3nko.pokladna.core.model.TypUdalosti
import cz.ok3nko.pokladna.core.model.UcelCisla
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * `export_dat` (docs/35 kap. 3.6, 7.6, 12): vznik jen v PLNY, úplnost roku, horní meze, QRC (op Z2; přesně
 * `CiselnaRada.propadleQrCekajici` omezené na rok, docs/25 kap. 0.9), životní cyklus otisk → potvrzení/ověření,
 * neměnnost, nemazatelnost, REPLACE.
 */
class ExportDatSchemaTest {

    private val vznik = "export neodpovida stavu databaze"
    private val zmena = "export: neplatna zmena"
    private val chk = "CHECK constraint failed"
    private val tab = "export_dat"

    /** 1. 1. 2028 00:00 v Praze (= 31. 12. 2027 23:00 UTC): první okamžik, kdy rok [ROK] skončil. */
    private val novyRok = 1_830_297_600L - 3600

    /** 1. 1. 2027 00:00 v Praze (= 31. 12. 2026 23:00 UTC): první okamžik, kdy rok [STARSI] skončil. */
    private val konecStarsiho = 1_798_761_600L - 3600

    /** 1. 7. 2027 00:00 UTC (letní čas SELČ, rok [ROK] trvá). */
    private val leto = 1_814_400_000L

    private fun radek(rok: Int = ROK, trzbaMax: Long = 0, trzeb: Long = 0, cisel: Long = 0, vytvoreno: Long = novyRok) =
        mapOf(
            "rok" to "$rok",
            "verze_formatu" to "1",
            "trzba_max" to "$trzbaMax",
            "udalost_max" to "0",
            "pocet_trzeb" to "$trzeb",
            "pocet_cisel" to "$cisel",
            "vytvoreno" to "$vytvoreno",
        )

    private val otisk = "ab".repeat(32)

    /** Řádek exportu roku [rok] s počty a maximy podle aktuálního stavu DB (projde, když je rok úplný a platí QRC). */
    private fun TestDb.platny(rok: Int = STARSI, vytvoreno: Long = cas): Map<String, String> {
        val cisel = d.dotazLong("SELECT count(*) FROM cislo_dokladu WHERE rok = $rok")!!
        val trzeb = d.dotazLong(
            "SELECT count(*) FROM cislo_dokladu c JOIN trzba t ON t.porad_cis = c.porad_cis WHERE c.rok = $rok",
        )!!
        return radek(rok, maxTrzba(), trzeb, cisel, vytvoreno) + ("udalost_max" to "${maxUdalost()}")
    }

    private fun TestDb.maxTrzba() = d.dotazLong("SELECT coalesce(max(id), 0) FROM trzba")!!
    private fun TestDb.maxUdalost() = d.dotazLong("SELECT coalesce(max(id), 0) FROM udalost")!!

    /** Rok [STARSI] s jedním potvrzeným prodejem (hotově) – úplný. */
    private fun TestDb.potvrzenyStarsi(): Long {
        val tr = trzba(porad = cislo(rok = STARSI))
        potvrd(tr)
        return tr
    }

    /** Rok [ROK] s potvrzeným prodejem a propadlým číslem: export (trzba_max, 1 tržba, 2 čísla) projde. */
    @Test
    fun uplnyRocniExport() = sDb { t ->
        val tr = t.trzba()
        t.potvrd(tr)
        t.cislo(UcelCisla.QR, StavCisla.PROPADLO)
        // rok neskončil (o sekundu dřív v Praze ještě 2027)
        t.odmitneSql(vznik, t.insert(tab, radek(trzbaMax = tr, trzeb = 1, cisel = 2, vytvoreno = novyRok - 1)), tab)
        // počty nesedí
        t.odmitneSql(vznik, t.insert(tab, radek(trzbaMax = tr, trzeb = 1, cisel = 1)), tab)
        t.odmitneSql(vznik, t.insert(tab, radek(trzbaMax = tr, trzeb = 2, cisel = 2)), tab)
        // trzba_max nad stavem DB i pod tržbou roku
        t.odmitneSql(vznik, t.insert(tab, radek(trzbaMax = tr + 1, trzeb = 1, cisel = 2)), tab)
        t.odmitneSql(vznik, t.insert(tab, radek(trzbaMax = tr - 1, trzeb = 1, cisel = 2)), tab)
        // otisk ani potvrzení při vzniku ne
        val sOtiskem = radek(trzbaMax = tr, trzeb = 1, cisel = 2) + ("otisk_sha256" to lit(otisk))
        t.odmitneSql(vznik, t.insert(tab, sOtiskem), tab)
        t.db.exportQueries.vlozit(ROK.toLong(), 1, tr, 0, 1, 2, novyRok)
        val e = t.db.exportQueries.podleId(t.maxId(tab)).executeAsOne()
        assertEquals(listOf(ROK.toLong(), tr, 1L, 2L), listOf(e.rok, e.trzba_max, e.pocet_trzeb, e.pocet_cisel))
    }

    /** Nepotvrzená tržba a otevřená rezervace roku export blokují; rok bez čísel projde (obnova smazaného roku). */
    @Test
    fun neuplnyRokARokBezCisel() = sDb { t ->
        val tr = t.trzba()
        t.odmitneSql(vznik, t.insert(tab, radek(trzbaMax = tr, trzeb = 1, cisel = 1)), tab)
        t.potvrd(tr)
        t.rezervace()
        t.odmitneSql(vznik, t.insert(tab, radek(trzbaMax = tr, trzeb = 1, cisel = 2)), tab)
        t.vloz(tab, radek(rok = STARSI, trzbaMax = tr, trzeb = 7, cisel = 7, vytvoreno = t.cas))
        assertEquals(1L, t.pocet(tab))
    }

    /** op D8: jen v režimu PLNY; bez db_info fail-closed. */
    @Test
    fun jenPlny() {
        sDb(rezim = RezimDb.JEN_OVERENI) { t -> t.odmitneSql(vznik, t.insert(tab, radek(rok = STARSI)), tab) }
        sDbBezDbInfo { t -> t.odmitneSql(vznik, t.insert(tab, radek(rok = STARSI)), tab) }
    }

    /** Otisk jednou, pak potvrzení a ověření každé jednou; ostatní sloupce, id a mazání ne. */
    @Test
    fun doplneniANemennost() = sDb { t ->
        t.vloz(tab, radek(rok = STARSI))
        t.odmitneSql(zmena, "UPDATE export_dat SET potvrzeno = 1", tab)
        t.odmitneSql(zmena, "UPDATE export_dat SET otisk_sha256 = '$otisk', overeno = 1", tab)
        t.sql("UPDATE export_dat SET otisk_sha256 = '$otisk'")
        t.odmitneSql(zmena, "UPDATE export_dat SET otisk_sha256 = '${"cd".repeat(32)}'", tab)
        t.odmitneSql(zmena, "UPDATE export_dat SET otisk_sha256 = otisk_sha256", tab)
        t.sql("UPDATE export_dat SET potvrzeno = 2")
        t.odmitneSql(zmena, "UPDATE export_dat SET potvrzeno = 3", tab)
        t.sql("UPDATE export_dat SET overeno = 4")
        t.odmitneSql(zmena, "UPDATE export_dat SET overeno = 5", tab)
        for (s in "rok verze_formatu trzba_max udalost_max pocet_trzeb pocet_cisel vytvoreno".split(" ")) {
            t.odmitneSql("export je nemenny", "UPDATE export_dat SET $s = $s", tab)
        }
        for (s in listOf("id", "rowid")) t.odmitneSql("id exportu je nemenne", "UPDATE export_dat SET $s = 99", tab)
        t.odmitneSql("export nelze smazat", "DELETE FROM export_dat", tab)
        assertEquals(listOf("$otisk|2|4"), t.d.radky("SELECT otisk_sha256, potvrzeno, overeno FROM export_dat", 3))
    }

    // --- rok skončil (hranice 1. 1. v Praze, SEČ/SELČ) ---

    /**
     * Rok skončil podle hranice 1. 1. 00:00 v Praze (SEČ, UTC+1): o sekundu dřív ne, přesně na hranici a po ní ano;
     * v létě (SELČ) téhož roku ne; vytvoreno v dřívějším roce ne; budoucí rok ne.
     */
    @Test
    fun rokSkoncilHranicePraha() = sDb { t ->
        t.potvrzenyStarsi()
        t.odmitneSql(vznik, t.insert(tab, t.platny(vytvoreno = konecStarsiho - 1)), tab)
        // 31. 12. 2026 23:59:59 UTC = 1. 1. 2027 00:59:59 v Praze – rok už skončil (UTC rok by byl ještě 2026)
        t.vloz(tab, t.platny(vytvoreno = konecStarsiho + 3599))
        t.vloz(tab, t.platny(vytvoreno = konecStarsiho))
        // rok ROK: v létě (SELČ) ještě trvá, v roce STARSI teprve začne
        t.odmitneSql(vznik, t.insert(tab, t.platny(rok = ROK, vytvoreno = leto)), tab)
        t.odmitneSql(vznik, t.insert(tab, t.platny(rok = ROK, vytvoreno = konecStarsiho)), tab)
        t.odmitneSql(vznik, t.insert(tab, t.platny(rok = ROK + 1, vytvoreno = novyRok)), tab)
        // 31. 12. 2027 23:59:59 v Praze ne, 00:00:00 ano (rok ROK bez čísel – obnova)
        t.odmitneSql(vznik, t.insert(tab, t.platny(rok = ROK, vytvoreno = novyRok - 1)), tab)
        t.vloz(tab, t.platny(rok = ROK, vytvoreno = novyRok))
        assertEquals(
            listOf("$STARSI|${konecStarsiho + 3599}", "$STARSI|$konecStarsiho", "$ROK|$novyRok"),
            t.d.radky("SELECT rok, vytvoreno FROM export_dat ORDER BY id", 2),
        )
    }

    /** CHECK rok 2026–2099 a fail-closed NULL (trigger běží před NOT NULL – stačí kterékoli odmítnutí). */
    @Test
    fun rozsahANull() = sDb { t ->
        t.potvrzenyStarsi()
        t.odmitneSql(chk, t.insert(tab, t.platny(rok = 2025)), tab)
        t.odmitneNekterou(listOf(chk, vznik), t.insert(tab, t.platny(rok = 2100, vytvoreno = 4_200_000_000)), tab)
        for (s in listOf(
            "rok",
            "trzba_max",
            "udalost_max",
            "pocet_trzeb",
            "pocet_cisel",
            "vytvoreno",
            "verze_formatu",
        )) {
            t.odmitneNekterou(listOf(vznik, "NOT NULL"), t.insert(tab, t.platny() + (s to "NULL")), tab)
        }
        for (s in listOf(
            "verze_formatu" to "0",
            "verze_formatu" to "100",
            "trzba_max" to "-1",
            "udalost_max" to "-1",
        )) {
            t.odmitneNekterou(listOf(chk, vznik), t.insert(tab, t.platny() + s), tab)
        }
        t.vloz(tab, t.platny() + ("verze_formatu" to "99"))
        assertEquals(1L, t.pocet(tab))
    }

    // --- horní meze ---

    /** trzba_max a udalost_max nejvýš aktuální max(id) (rovnost projde), ne nad ním; ani v roce bez čísel. */
    @Test
    fun horniMeze() = sDb { t ->
        val tr = t.potvrzenyStarsi()
        t.udalost()
        val u = t.maxUdalost()
        assertEquals(tr, t.maxTrzba())
        t.odmitneSql(vznik, t.insert(tab, t.platny() + ("trzba_max" to "${tr + 1}")), tab)
        t.odmitneSql(vznik, t.insert(tab, t.platny() + ("udalost_max" to "${u + 1}")), tab)
        // rok bez čísel (obnova) – maxima hlídaná stejně
        t.odmitneSql(vznik, t.insert(tab, radek(rok = ROK, trzbaMax = tr + 1, vytvoreno = novyRok)), tab)
        t.odmitneSql(vznik, t.insert(tab, radek(rok = ROK, vytvoreno = novyRok) + ("udalost_max" to "${u + 1}")), tab)
        t.vloz(tab, t.platny())
        t.vloz(tab, t.platny() + ("udalost_max" to "0"))
        assertEquals(
            listOf("$tr|$u", "$tr|0"),
            t.d.radky("SELECT trzba_max, udalost_max FROM export_dat ORDER BY id", 2),
        )
    }

    // --- úplnost ---

    /**
     * Rok je úplný jen se všemi tržbami POTVRZENA (prodej i storno), bez REZERVOVANO a s přesnými počty; tržby,
     * rezervace a nepotvrzené tržby jiného roku ho neblokují.
     */
    @Test
    fun uplnostRoku() = sDb { t ->
        val prodej = t.potvrzenyStarsi()
        t.cislo(UcelCisla.QR, StavCisla.PROPADLO, STARSI)
        val storno = t.storno(prodej, -4_000, rok = STARSI)
        // storno CEKA blokuje
        t.odmitneSql(vznik, t.insert(tab, t.platny()), tab)
        t.potvrd(storno)
        // jiný rok: čekající tržba, odmítnutá tržba a otevřená rezervace roku ROK nevadí
        val ceka = t.trzba()
        val odm = t.trzba()
        t.odmitni(odm)
        t.rezervace()
        // počty: tržby 2 (prodej + storno), čísla 3 (+ propadlé QR); ±1 ne
        val ok = t.platny()
        assertEquals(listOf("2", "3"), listOf(ok.getValue("pocet_trzeb"), ok.getValue("pocet_cisel")))
        for (s in listOf("pocet_trzeb" to "1", "pocet_trzeb" to "3", "pocet_cisel" to "2", "pocet_cisel" to "4")) {
            t.odmitneSql(vznik, t.insert(tab, ok + s), tab)
        }
        // trzba_max pod stornem roku ne (storno má vyšší id než prodej)
        t.odmitneSql(vznik, t.insert(tab, ok + ("trzba_max" to "$prodej")), tab)
        t.vloz(tab, ok + ("trzba_max" to "$storno"))
        t.vloz(tab, ok)
        assertEquals(listOf("$storno", "$odm"), t.d.radky("SELECT trzba_max FROM export_dat ORDER BY id", 1))
        assertEquals("CEKA", t.d.dotazString("SELECT stav_eet FROM trzba WHERE id = $ceka"))
    }

    /** ODMITNUTA a REZERVOVANO v exportovaném roce blokují. */
    @Test
    fun odmitnutaARezervaceVRoce() {
        sDb { t ->
            t.potvrzenyStarsi()
            t.odmitni(t.trzba(porad = t.cislo(rok = STARSI)))
            t.odmitneSql(vznik, t.insert(tab, t.platny()), tab)
        }
        sDb { t ->
            t.potvrzenyStarsi()
            t.rezervace(rok = STARSI)
            t.odmitneSql(vznik, t.insert(tab, t.platny()), tab)
        }
    }

    // --- QRC (op Z2): přesně propadleQrCekajici omezené na rok ---

    private val restart = "situace=0123456789abcdef;duvod=RESTART_RADY;volba=NOVE_Z;z=1->2"

    private fun TestDb.audit(typ: TypUdalosti, detail: String) = auditZ(detail, typ)
    private fun TestDb.qrPoRestartu(detail: String) = audit(TypUdalosti.QR_PO_RESTARTU, detail)

    /**
     * QR roku [rok] způsobilá podle `propadleQrCekajici` (vzor `QrPoRestartuTest.trigger`): rezervace, stisk Zaplaceno,
     * propadnutí NEDOKONCENO, audit `;restart=1` a hned po něm vyřešení `RESTART_RADY` (`situace=`). Parametry mění
     * jednu podmínku.
     */
    private fun TestDb.propadlaPoRestartu(
        rok: Int = STARSI,
        zaplaceno: Boolean = true,
        duvod: DuvodPropadnuti = DuvodPropadnuti.NEDOKONCENO,
        propadnuti: ((String) -> String)? = { "porad=$it;duvod=NEDOKONCENO;restart=1" },
        mezi: (TestDb.() -> Unit)? = null,
        vyreseni: Pair<TypUdalosti, String>? = TypUdalosti.RESTART_RADY to restart,
    ): String {
        val p = rezervace(rok = rok)
        if (zaplaceno) qrPoRestartu("zaplaceno;porad=$p")
        db.ciselnaRadaQueries.propadnout(cas, duvod, p)
        propadnuti?.let { audit(TypUdalosti.CISLO_PROPADLO, it(p)) }
        mezi?.invoke(this)
        vyreseni?.let { (typ, detail) -> audit(typ, detail) }
        return p
    }

    /** Zaevidování propadlé QR [p] pod novým číslem roku [ROK] (vazba 'porad=<N>;puvodni=<P>'). */
    private fun TestDb.zaeviduj(p: String): Long {
        val n = rezervace(rok = ROK)
        db.ciselnaRadaQueries.pouzitRezervaci(cas, n)
        val tr = trzba(10_000, 0, 10_000, n)
        qrPoRestartu("porad=$n;puvodni=$p")
        return tr
    }

    /**
     * Blokuje QRC export roku [rok]? Řádek má jinak platné počty a maxima. Porovná výsledek triggeru s labelem
     * `propadleQrCekajici` omezeným na rok (op Z2: „přesně“) a vrátí ho. Úspěšný řádek zůstane v DB.
     */
    private fun TestDb.qrcBlokuje(rok: Int = STARSI, vytvoreno: Long = cas): Boolean {
        val cekajici = db.ciselnaRadaQueries.propadleQrCekajici().executeAsList()
            .count {
                d.dotazLong("SELECT rok FROM cislo_dokladu WHERE porad_cis = ${lit(it.porad_cis)}") == rok.toLong()
            }
        val pred = pocet(tab)
        val chyba = runCatching { vloz(tab, platny(rok, vytvoreno)) }.exceptionOrNull()
        chyba?.let { assertTrue(it.zpravy().contains(vznik), "jiná chyba než vznik: ${it.zpravy()}") }
        assertEquals(if (chyba == null) pred + 1 else pred, pocet(tab))
        assertEquals(cekajici > 0, chyba != null, "trigger se liší od propadleQrCekajici (rok $rok)")
        return chyba != null
    }

    /** Způsobilá nevyřízená QR blokuje; po odmítnutí obsluhou export projde (blokovala jen QRC). */
    @Test
    fun qrcZpusobilaBlokujeAzDoOdmitnuti() = sDb { t ->
        val p = t.propadlaPoRestartu()
        assertTrue(t.qrcBlokuje())
        t.qrPoRestartu("odmitnuto;puvodni=$p")
        assertEquals(false, t.qrcBlokuje())
    }

    /** Vyřízení vazbou (zaevidování pod novým číslem v dalším roce) blokaci zruší; nové číslo patří jinému roku. */
    @Test
    fun qrcVyrizenaVazbou() = sDb { t ->
        val p = t.propadlaPoRestartu()
        assertTrue(t.qrcBlokuje())
        val tr = t.zaeviduj(p)
        assertEquals(false, t.qrcBlokuje())
        // tržba nového čísla se do roku STARSI nepočítá
        assertEquals(listOf("0|1|$tr"), t.d.radky("SELECT pocet_trzeb, pocet_cisel, trzba_max FROM export_dat", 3))
    }

    /** Vyřízení jedné ze dvou způsobilých QR nestačí. */
    @Test
    fun qrcVyrizeniJedneNestaci() = sDb { t ->
        val p1 = t.propadlaPoRestartu()
        t.propadlaPoRestartu()
        t.qrPoRestartu("odmitnuto;puvodni=$p1")
        assertTrue(t.qrcBlokuje())
    }

    /**
     * Nezpůsobilá QR neblokuje (op Z2): bez záznamu Zaplaceno, Zaplaceno jiného čísla, propadnutí ZRUSENO, audit bez
     * `;restart=1` nebo k jinému číslu, bez auditu, jiný záznam mezi propadnutím a vyřešením (jiné id + 1), vyřešení
     * bez `situace=`, jiný typ vyřešení, vyřešení před propadnutím.
     */
    @Test
    fun qrcNezpusobilaNeblokuje() {
        val varianty: List<Pair<String, TestDb.() -> Unit>> = listOf(
            "bez Zaplaceno" to { propadlaPoRestartu(zaplaceno = false) },
            "Zaplaceno jiného čísla" to {
                val jina = rezervace(rok = STARSI)
                qrPoRestartu("zaplaceno;porad=$jina")
                db.ciselnaRadaQueries.propadnout(cas, DuvodPropadnuti.ZRUSENO, jina)
                propadlaPoRestartu(zaplaceno = false)
            },
            "ZRUSENO" to { propadlaPoRestartu(duvod = DuvodPropadnuti.ZRUSENO) },
            "bez ;restart=1" to { propadlaPoRestartu(propadnuti = { "porad=$it;duvod=NEDOKONCENO" }) },
            "restart=1 s mezerou" to { propadlaPoRestartu(propadnuti = { "porad=$it;duvod=NEDOKONCENO;restart=1 " }) },
            "audit jiného čísla" to
                { propadlaPoRestartu(propadnuti = { "porad=2699999999;duvod=NEDOKONCENO;restart=1" }) },
            "bez auditu propadnutí" to { propadlaPoRestartu(propadnuti = null) },
            "záznam mezi" to { propadlaPoRestartu(mezi = { audit(TypUdalosti.MIGRACE, "x") }) },
            "bez vyřešení" to { propadlaPoRestartu(vyreseni = null) },
            "vyřešení bez situace=" to {
                propadlaPoRestartu(vyreseni = TypUdalosti.RESTART_RADY to "zjisteno;situace=0123456789abcdef")
            },
            "vyřešení jiného typu" to {
                propadlaPoRestartu(vyreseni = TypUdalosti.ROZHODNUTI_ZARIZENI to restart)
            },
            "vyřešení před propadnutím" to {
                val p = rezervace(rok = STARSI)
                qrPoRestartu("zaplaceno;porad=$p")
                db.ciselnaRadaQueries.propadnout(cas, DuvodPropadnuti.NEDOKONCENO, p)
                audit(TypUdalosti.RESTART_RADY, restart)
                audit(TypUdalosti.CISLO_PROPADLO, "porad=$p;duvod=NEDOKONCENO;restart=1")
            },
            "číslo POUZITO (zaplaceno běžně, potvrzená tržba)" to {
                val p = rezervace(rok = STARSI)
                qrPoRestartu("zaplaceno;porad=$p")
                db.ciselnaRadaQueries.pouzitRezervaci(cas, p)
                potvrd(trzba(10_000, 0, 10_000, p))
                audit(TypUdalosti.CISLO_PROPADLO, "porad=$p;duvod=NEDOKONCENO;restart=1")
                audit(TypUdalosti.RESTART_RADY, restart)
            },
        )
        for ((nazev, priprava) in varianty) {
            sDb { t ->
                t.potvrzenyStarsi()
                t.priprava()
                assertEquals(false, t.qrcBlokuje(), nazev)
            }
        }
    }

    /**
     * Jediná odchylka od labelu: `propadleQrCekajici` spojuje s `rezervace_qr`, trigger ne. Číslo QR bez řádku
     * rezervace (mimo API – T2 zakládá obojí v jedné transakci) trigger blokuje, label ho nevypíše: fail-closed směr,
     * UI by ale neukázalo důvod.
     */
    @Test
    fun qrcCisloBezRezervaceFailClosed() = sDb { t ->
        t.potvrzenyStarsi()
        val p = t.cislo(UcelCisla.QR, StavCisla.REZERVOVANO, STARSI)
        t.qrPoRestartu("zaplaceno;porad=$p")
        t.db.ciselnaRadaQueries.propadnout(t.cas, DuvodPropadnuti.NEDOKONCENO, p)
        t.audit(TypUdalosti.CISLO_PROPADLO, "porad=$p;duvod=NEDOKONCENO;restart=1")
        t.audit(TypUdalosti.RESTART_RADY, restart)
        assertEquals(emptyList(), t.db.ciselnaRadaQueries.propadleQrCekajici().executeAsList().map { it.porad_cis })
        t.odmitneSql(vznik, t.insert(tab, t.platny()), tab)
    }

    /** QRC je omezená na rok čísla: způsobilá QR roku ROK neblokuje export STARSI, ale blokuje export ROK. */
    @Test
    fun qrcJenVRoceCisla() = sDb { t ->
        t.potvrzenyStarsi()
        t.cislo(UcelCisla.QR, StavCisla.PROPADLO, STARSI)
        t.propadlaPoRestartu(rok = ROK)
        assertEquals(false, t.qrcBlokuje(STARSI))
        assertTrue(t.qrcBlokuje(ROK, vytvoreno = novyRok))
    }

    // --- životní cyklus ---

    /**
     * Tvar labelů PR C (docs/35 kap. 3.9): doplnitOtisk jen jednou (druhé volání nic nezmění), potvrdit/overit jen
     * s otiskem; ověření i před potvrzením, obojí najednou; návrat na NULL ne; neplatný otisk (CHECK) ne.
     */
    @Test
    fun zivotniCyklus() = sDb { t ->
        t.vloz(tab, radek(rok = STARSI))
        t.vloz(tab, radek(rok = STARSI))
        val (a, b) = listOf(1L, 2L)
        fun doplnitOtisk(id: Long, o: String) =
            t.sql("UPDATE export_dat SET otisk_sha256 = '$o' WHERE id = $id AND otisk_sha256 IS NULL")
        fun potvrdit(id: Long, kdy: Long) = t.sql(
            "UPDATE export_dat SET potvrzeno = $kdy WHERE id = $id AND potvrzeno IS NULL AND otisk_sha256 IS NOT NULL",
        )
        fun overit(id: Long, kdy: Long) = t.sql(
            "UPDATE export_dat SET overeno = $kdy WHERE id = $id AND overeno IS NULL AND otisk_sha256 IS NOT NULL",
        )
        // potvrzení i ověření bez otisku: label nic nezmění, přímý zápis odmítne trigger (i CHECK)
        potvrdit(a, 10)
        overit(a, 10)
        t.odmitneNekterou(listOf(zmena, chk), "UPDATE export_dat SET overeno = 1 WHERE id = $a", tab)
        // neplatný otisk
        for (o in listOf("AB".repeat(32), "ab".repeat(31) + "a", "ab".repeat(32) + "a", "g" + "a".repeat(63), "")) {
            t.odmitneSql(chk, "UPDATE export_dat SET otisk_sha256 = '$o' WHERE id = $a", tab)
        }
        // otisk spolu s potvrzením ne
        t.odmitneSql(zmena, "UPDATE export_dat SET otisk_sha256 = '$otisk', potvrzeno = 1 WHERE id = $a", tab)
        doplnitOtisk(a, otisk)
        doplnitOtisk(a, "cd".repeat(32))
        // ověření dřív než potvrzení; potvrzení a ověření najednou
        overit(a, 20)
        potvrdit(a, 30)
        potvrdit(a, 31)
        overit(a, 21)
        doplnitOtisk(b, "ef".repeat(32))
        t.sql("UPDATE export_dat SET potvrzeno = 40, overeno = 41 WHERE id = $b")
        // návrat na NULL ani změna ne
        for (s in listOf("otisk_sha256 = NULL", "potvrzeno = NULL", "overeno = NULL", "potvrzeno = 99")) {
            t.odmitneSql(zmena, "UPDATE export_dat SET $s WHERE id = $a", tab)
        }
        // změna bez změny hodnot (no-op) neprojde – přechod musí něco doplnit
        t.odmitneSql(zmena, "UPDATE export_dat SET potvrzeno = potvrzeno WHERE id = $a", tab)
        assertEquals(
            listOf("$otisk|30|20", "${"ef".repeat(32)}|40|41"),
            t.d.radky("SELECT otisk_sha256, potvrzeno, overeno FROM export_dat ORDER BY id", 3),
        )
    }

    /** Hromadný UPDATE s jedním neplatným přechodem se odvolá celý (žádný řádek se nezmění). */
    @Test
    fun hromadnyUpdateCeleOdvolany() = sDb { t ->
        t.vloz(tab, radek(rok = STARSI))
        t.vloz(tab, radek(rok = STARSI))
        t.sql("UPDATE export_dat SET otisk_sha256 = '$otisk' WHERE id = 1")
        t.odmitneSql(zmena, "UPDATE export_dat SET otisk_sha256 = '${"cd".repeat(32)}'", tab)
        assertEquals(listOf(otisk, "∅"), t.d.radky("SELECT otisk_sha256 FROM export_dat ORDER BY id", 1))
    }

    /** Každý sloupec neměnný i se stejnou hodnotou a po doplnění otisku; id ani přes rowid/_rowid_/oid. */
    @Test
    fun nemennostVsechSloupcu() = sDb { t ->
        t.vloz(tab, radek(rok = STARSI))
        t.sql("UPDATE export_dat SET otisk_sha256 = '$otisk'")
        t.sql("UPDATE export_dat SET potvrzeno = 1, overeno = 2")
        val sloupce = t.d.pragma("PRAGMA table_info(export_dat)", 6).map { it.split("|")[1] }
        assertEquals(
            "id rok verze_formatu trzba_max udalost_max pocet_trzeb pocet_cisel vytvoreno " +
                "otisk_sha256 potvrzeno overeno",
            sloupce.joinToString(" "),
        )
        for (s in sloupce - "id") {
            t.odmitneNekterou(
                listOf("export je nemenny", zmena),
                "UPDATE export_dat SET $s = $s + 1",
                tab,
            )
        }
        for (s in listOf("id", "rowid", "_rowid_", "oid")) {
            t.odmitneSql("id exportu je nemenne", "UPDATE export_dat SET $s = $s + 1", tab)
        }
        t.odmitneSql("export nelze smazat", "DELETE FROM export_dat WHERE id = 1", tab)
    }

    /**
     * REPLACE (recursive_triggers): INSERT OR REPLACE / REPLACE INTO s id existujícího exportu projde vznikem a narazí
     * na stráž mazání; UPDATE OR REPLACE na id. Řádek bez kolize projde (kontrola, že REPLACE došel ke konfliktu).
     */
    @Test
    fun replace() = sDb { t ->
        t.potvrzenyStarsi()
        t.vloz(tab, t.platny())
        t.vloz(tab, t.platny())
        t.sql("UPDATE export_dat SET otisk_sha256 = '$otisk' WHERE id = 1")
        val r = mapOf("id" to "1") + t.platny()
        t.odmitneSql("export nelze smazat", t.insert(tab, r, "INSERT OR REPLACE"), tab)
        t.odmitneSql("export nelze smazat", t.insert(tab, r, "REPLACE"), tab)
        for (s in listOf("id", "rowid")) {
            t.odmitneSql("id exportu je nemenne", "UPDATE OR REPLACE export_dat SET $s = 1 WHERE id = 2", tab)
        }
        t.odmitneSql("export je nemenny", "UPDATE OR REPLACE export_dat SET rok = $ROK WHERE id = 2", tab)
        t.odmitneSql(zmena, "UPDATE OR REPLACE export_dat SET otisk_sha256 = NULL WHERE id = 1", tab)
        // INSERT OR IGNORE s kolizí nic nezmění (ignoruje)
        val pred = t.tabulka(tab)
        t.sql(t.insert(tab, r, "INSERT OR IGNORE"))
        assertEquals(pred, t.tabulka(tab))
        t.vloz(tab, mapOf("id" to "7") + t.platny())
        assertEquals(
            listOf("1|$otisk", "2|∅", "7|∅"),
            t.d.radky("SELECT id, otisk_sha256 FROM export_dat ORDER BY id", 2),
        )
    }
}
