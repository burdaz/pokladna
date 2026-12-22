package cz.ok3nko.pokladna.core.prodej

import cz.ok3nko.pokladna.core.RozdilRady
import cz.ok3nko.pokladna.core.cas.AuditCasu
import cz.ok3nko.pokladna.core.db.PokladnaDb
import cz.ok3nko.pokladna.core.model.DuvodPropadnuti
import cz.ok3nko.pokladna.core.model.TypUdalosti
import cz.ok3nko.pokladna.core.rada.VerdiktHodin

/**
 * Audit prodeje (docs/25 kap. 8). Detail skládá jen tento objekt, výhradně z enumů, čísel a zvalidovaného
 * `porad` (bezpecak N4): `klic=hodnota` oddělené `;`, ASCII, ≤ 200 znaků; nikdy EIČ, IČO, instalace, značka,
 * alias ani Data. Volá se uvnitř zápisové transakce. Běžný prodej a storno audit nepíší.
 */
@Suppress("TooManyFunctions") // všechny audity prodeje a času na jednom místě – oprávnění hlídá Z17
internal object AuditProdeje {
    /** `NEVEROHODNY_CAS("duvod=…;ted=…;mez=…")` nejvýš 1× za 10 min pro důvod (budoucí záznam = mimo okno). */
    fun neverohodnyCas(db: PokladnaDb, v: VerdiktHodin.Neverohodne, ted: Long) {
        val prefix = "duvod=${v.duvod};"
        val posledni = db.udalostQueries.posledniTypuSPrefixem(TypUdalosti.NEVEROHODNY_CAS, prefix)
            .executeAsOneOrNull()?.cas
        if (posledni == null || posledni <= ted - OKNO_NEVEROHODNY_S || posledni > ted) {
            db.udalostQueries.zapsat(ted, TypUdalosti.NEVEROHODNY_CAS, "${prefix}ted=$ted;mez=${v.mez}")
        }
    }

    /** `NEVEROHODNY_CAS("potvrzeno;duvod=…;ted=…;idT=…;idC=…")` (P2 A, P1 A; kap. 4.5). */
    fun potvrzeniCasu(
        db: PokladnaDb,
        duvod: DuvodNeverohodnehoCasu,
        ted: Long,
        idT: Long,
        idC: Long,
        mez: Long? = null,
    ) {
        // `mez=` jen u `ROK_PRED_POTVRZENYM`: rok, do kterého potvrzení platí (po obnově ze zálohy, docs/25 kap. 4.3)
        val mezDetail = if (duvod == DuvodNeverohodnehoCasu.ROK_PRED_POTVRZENYM && mez != null) ";mez=$mez" else ""
        db.udalostQueries.zapsat(
            ted,
            TypUdalosti.NEVEROHODNY_CAS,
            "$PREFIX_POTVRZENO" + "duvod=$duvod;ted=$ted;idT=$idT;idC=$idC$mezDetail",
        )
    }

    /**
     * `NEVEROHODNY_CAS("duvod=ODCHYLKA_OD_FS;ted=…;mez=<odhad FS>")` – blokace 2a (docs/29 kap. 4.2). Rate-limit
     * 1× za 10 min řeší volající v paměti podle monotónních hodin (posun `ted` ho neobejde, bz 6).
     */
    fun blokaceOdchylky(db: PokladnaDb, v: VerdiktHodin.Neverohodne, ted: Long) {
        db.udalostQueries.zapsat(ted, TypUdalosti.NEVEROHODNY_CAS, "duvod=${v.duvod};ted=$ted;mez=${v.mez}")
    }

    /**
     * `NEVEROHODNY_CAS("potvrzeno;duvod=ODCHYLKA_OD_FS;ted=…;idT=…;idC=…;odchylka=<ms>;pokus=<id>;kryje=<D+D|->")`
     * (O-C1 A; docs/29 kap. 4.2). Snímek `idT`/`idC` kryje i pravidla 3 a 5 (platí poslední potvrzení, docs/25 4.5).
     */
    fun potvrzeniOdchylky(
        db: PokladnaDb,
        ted: Long,
        idT: Long,
        idC: Long,
        odchylkaMs: Long,
        pokusId: Long?,
        kryje: Set<DuvodNeverohodnehoCasu>,
    ) {
        val k = if (kryje.isEmpty()) "-" else kryje.sorted().joinToString("+")
        db.udalostQueries.zapsat(
            ted,
            TypUdalosti.NEVEROHODNY_CAS,
            PREFIX_POTVRZENO + "duvod=${DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS};ted=$ted;idT=$idT;idC=$idC;" +
                "odchylka=$odchylkaMs;pokus=${pokusId ?: 0};kryje=$k",
        )
    }

    /**
     * Automatické splnění pravidla 3 nebo 5 živou kotvou (O-C8; docs/29 kap. 4.4):
     * `NEVEROHODNY_CAS("potvrzeno;duvod=<D>;ted=…;idT=…;idC=…;zdroj=FS;pokus=<kotva>")`. **Jediný volající
     * `rada/PrideleniCisla.kt`** (Z17, vzor `cisloPropadloPoRestartu`): audit funguje jako oprávnění.
     */
    fun potvrzeniKotvou(db: PokladnaDb, duvod: DuvodNeverohodnehoCasu, ted: Long, idT: Long, idC: Long, pokusId: Long) {
        db.udalostQueries.zapsat(
            ted,
            TypUdalosti.NEVEROHODNY_CAS,
            PREFIX_POTVRZENO + "duvod=$duvod;ted=$ted;idT=$idT;idC=$idC;zdroj=FS;pokus=$pokusId",
        )
    }

    /**
     * `ODCHYLKA_CASU` s hotovým [detail] z `cas/AuditCasu` – spotřeba potvrzení 2a v prodejní transakci (vynucený audit
     * pásma bez anti-flapu, docs/29 kap. 4.2); detail tvoří výhradně `AuditCasu` (Z17).
     */
    fun pasmoFs(db: PokladnaDb, ted: Long, detail: String) {
        require(detail.startsWith(AuditCasu.PREFIX_FS_PASMO)) { "Neplatný detail auditu pásma" }
        db.udalostQueries.zapsat(ted, TypUdalosti.ODCHYLKA_CASU, detail)
    }

    /** `ODCHYLKA_CASU("zdroj=TREZOR;rok=…")` nejvýš 1× za 24 h pro rok. */
    fun odchylkaCasu(db: PokladnaDb, rok: Int, ted: Long) {
        val detail = "zdroj=TREZOR;rok=$rok"
        val posledni = db.udalostQueries.posledniTypuSDetailem(TypUdalosti.ODCHYLKA_CASU, detail).executeAsOneOrNull()
        if (posledni == null || posledni <= ted - OKNO_ODCHYLKA_S || posledni > ted) {
            db.udalostQueries.zapsat(ted, TypUdalosti.ODCHYLKA_CASU, detail)
        }
    }

    /** `RESTART_RADY("zjisteno;rok=…;z=…;vDb=…;vTrezoru=…")` – přidělení (b) nebo T2a. */
    fun restartZjisten(db: PokladnaDb, r: RozdilRady, ted: Long) {
        db.udalostQueries.zapsat(
            ted,
            TypUdalosti.RESTART_RADY,
            "zjisteno;rok=${r.rok};z=${r.z};vDb=${r.vDb ?: 0};vTrezoru=${r.vTrezoru}",
        )
    }

    /** `CISLO_PROPADLO("porad=…;duvod=…")`; [porad] je zvalidované číslo z DB (CHECK formátu). */
    fun cisloPropadlo(db: PokladnaDb, porad: String, duvod: DuvodPropadnuti, ted: Long) {
        db.udalostQueries.zapsat(ted, TypUdalosti.CISLO_PROPADLO, "porad=${porad(porad)};duvod=$duvod")
    }

    /**
     * `CISLO_PROPADLO("porad=…;duvod=NEDOKONCENO;restart=1")` – propadnutí při volbě Z po `RESTART_RADY` (docs/25
     * kap. 0.9, Q1 A). Funguje jako oprávnění k zaevidování zaplacené QR pod novým číslem: volá ho jen `rada/VolbaZ.kt`
     * těsně před auditem vyřešení (Z17; trigger `qr_po_restartu` vyžaduje vyřešení hned po něm).
     */
    fun cisloPropadloPoRestartu(db: PokladnaDb, porad: String, ted: Long) {
        val detail = "porad=${porad(porad)};duvod=${DuvodPropadnuti.NEDOKONCENO};restart=1"
        db.udalostQueries.zapsat(ted, TypUdalosti.CISLO_PROPADLO, detail)
    }

    /**
     * Q3 A: `QR_PO_RESTARTU("zaplaceno;porad=…")` – stisk Zaplaceno, které vrátilo `RestartRady` (čas = stisk).
     * [neuplneHodiny] (Q6 A): čtení trezoru v tomto běhu selhalo → hned za stiskem druhý audit [hodinyNeuplne]; jediné
     * místo zápisu obou záznamů pro obě cesty stisku.
     */
    fun zaplacenoPredRestartem(db: PokladnaDb, porad: String, ted: Long, neuplneHodiny: Boolean) {
        db.udalostQueries.zapsat(ted, TYP_QR_PO_RESTARTU, "zaplaceno;porad=${porad(porad)}")
        if (neuplneHodiny) hodinyNeuplne(db, porad, ted)
    }

    /**
     * Q6 A (docs/32 kap. 3.10): `NEVEROHODNY_CAS("qr;porad=<P>;hodiny=NEUPLNE")` – hned za záznamem stisku, který se
     * zapsal při nenačteném trezoru (kontrola hodin byla neúplná). Prefix `qr;` se neshoduje s žádným čtením
     * `NEVEROHODNY_CAS` (`duvod=…`, `potvrzeno;`), takže nic neblokuje ani nepotvrzuje; jen stopa pro audit.
     */
    private fun hodinyNeuplne(db: PokladnaDb, porad: String, ted: Long) {
        db.udalostQueries.zapsat(ted, TypUdalosti.NEVEROHODNY_CAS, "qr;porad=${porad(porad)};hodiny=NEUPLNE")
    }

    /** Q1, Q5 A: `QR_PO_RESTARTU("porad=<nové>;puvodni=<propadlé>")` – vazba tržby pod novým číslem (jednou). */
    fun qrPoRestartuZaevidovana(db: PokladnaDb, nove: String, puvodni: String, ted: Long) {
        db.udalostQueries.zapsat(ted, TYP_QR_PO_RESTARTU, "porad=${porad(nove)};puvodni=${porad(puvodni)}")
    }

    /** Q4 A: `QR_PO_RESTARTU("odmitnuto;puvodni=…")` – obsluha platbu odmítla (jednou, trigger). */
    fun qrPoRestartuOdmitnuta(db: PokladnaDb, puvodni: String, ted: Long) {
        db.udalostQueries.zapsat(ted, TYP_QR_PO_RESTARTU, "odmitnuto;puvodni=${porad(puvodni)}")
    }

    /**
     * QR zaplacená před restartem řady a propadlá obnovou ze zálohy (docs/43 kap. 2.4) – zaevidována pod novým číslem.
     * Typ `QR_PO_RESTARTU` trigger dovoluje jen pro `NEDOKONCENO`, proto `OPRAVA_PLATBY` (bez triggeru, mimo export).
     */
    fun qrPoObnoveZaevidovana(db: PokladnaDb, puvodni: String, nove: String, ted: Long) {
        val detail = "obnova;zaevidovano=${porad(nove)};puvodni=${porad(puvodni)}"
        db.udalostQueries.zapsat(ted, TypUdalosti.OPRAVA_PLATBY, detail)
    }

    /** QR zaplacená před restartem řady a propadlá obnovou: obsluha platbu odmítla (platba nepřišla). */
    fun qrPoObnoveOdmitnuta(db: PokladnaDb, puvodni: String, ted: Long) {
        db.udalostQueries.zapsat(ted, TypUdalosti.OPRAVA_PLATBY, "obnova;odmitnuto;puvodni=${porad(puvodni)}")
    }

    /**
     * Kombinovaná platba, QR nepřišla a převzatá hotovost se zaevidovala samostatně (docs/50 kap. 2.3):
     * `OPRAVA_PLATBY("hotovost;zaevidovano=<nové>;puvodni=<staré>")`. Prefix `hotovost;` neodpovídá tvaru
     * `obnova;zaevidovano=`, dotazy tedy propadlou QR nepovažují za zaevidovanou.
     */
    fun hotovostZaQr(db: PokladnaDb, puvodni: String, nove: String, ted: Long) {
        val detail = "hotovost;zaevidovano=${porad(nove)};puvodni=${porad(puvodni)}"
        db.udalostQueries.zapsat(ted, TypUdalosti.OPRAVA_PLATBY, detail)
    }

    private fun porad(p: String): String = p.also { require(PORAD.matches(it)) { "Neplatné číslo dokladu" } }

    /** Typ auditu QR po restartu (Q5 A) – na jednom místě, kdyby se měl přejmenovat (i v `.sq`). */
    private val TYP_QR_PO_RESTARTU = TypUdalosti.QR_PO_RESTARTU

    /** Formát `porad_cis` (10 číslic) – vstup z UI před dotazem nebo auditem. */
    fun platnePorad(s: String): Boolean = PORAD.matches(s)

    const val PREFIX_POTVRZENO = "potvrzeno;"
    private const val OKNO_NEVEROHODNY_S = 600L
    private const val OKNO_ODCHYLKA_S = 86_400L
    private val PORAD = Regex("^[0-9]{10}$")
}
