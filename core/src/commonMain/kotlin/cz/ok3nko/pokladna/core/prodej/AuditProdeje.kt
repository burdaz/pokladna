package cz.ok3nko.pokladna.core.prodej

import cz.ok3nko.pokladna.core.RozdilRady
import cz.ok3nko.pokladna.core.db.PokladnaDb
import cz.ok3nko.pokladna.core.model.DuvodPropadnuti
import cz.ok3nko.pokladna.core.model.TypUdalosti
import cz.ok3nko.pokladna.core.rada.VerdiktHodin

/**
 * Audit prodeje (docs/25 kap. 8). Detail skládá jen tento objekt, výhradně z enumů, čísel a zvalidovaného
 * `porad` (bezpecak N4): `klic=hodnota` oddělené `;`, ASCII, ≤ 200 znaků; nikdy EIČ, IČO, instalace, značka,
 * alias ani Data. Volá se uvnitř zápisové transakce. Běžný prodej a storno audit nepíší.
 */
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
    fun potvrzeniCasu(db: PokladnaDb, duvod: DuvodNeverohodnehoCasu, ted: Long, idT: Long, idC: Long) {
        db.udalostQueries.zapsat(
            ted,
            TypUdalosti.NEVEROHODNY_CAS,
            "$PREFIX_POTVRZENO" + "duvod=$duvod;ted=$ted;idT=$idT;idC=$idC",
        )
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
        require(PORAD.matches(porad)) { "Neplatné číslo dokladu" }
        db.udalostQueries.zapsat(ted, TypUdalosti.CISLO_PROPADLO, "porad=$porad;duvod=$duvod")
    }

    const val PREFIX_POTVRZENO = "potvrzeno;"
    private const val OKNO_NEVEROHODNY_S = 600L
    private const val OKNO_ODCHYLKA_S = 86_400L
    private val PORAD = Regex("^[0-9]{10}$")
}
