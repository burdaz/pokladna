package cz.ok3nko.pokladna.core.fronta

import cz.ok3nko.pokladna.core.cas.UdalostCasu
import cz.ok3nko.pokladna.core.db.PokladnaDb
import cz.ok3nko.pokladna.core.model.DuvodPokusu
import cz.ok3nko.pokladna.core.model.TypUdalosti

/**
 * Audit fronty (docs/28 kap. 14.3, Z17): jediné místo zápisu `udalost` z fronty, včetně `ODCHYLKA_CASU` z T5.
 * Detail jen `klic=hodnota` oddělené `;`, ASCII, výhradně z výčtů a čísel – nikdy POK, EIČ, Data ani texty FS.
 * Volá se uvnitř zápisové transakce.
 */
@Suppress("TooManyFunctions") // jediné místo zápisu `udalost` z fronty (Z17): jedna funkce na typ auditu
internal object AuditFronty {
    /** Zdroj auditu `BLOKACE`. */
    enum class Zdroj { POKUS, ZAPIS, ODESLI }

    /** `BLOKACE("blokace=<B>;zdroj=<Z>;pokus=<id>;verze=<v>")` – zapisuje se v transakci výsledku, který ji založil. */
    fun blokace(db: PokladnaDb, b: Blokace, zdroj: Zdroj, pokus: Long, verze: Int, ted: Long) {
        db.udalostQueries.zapsat(ted, TypUdalosti.BLOKACE, "blokace=$b;zdroj=$zdroj;pokus=$pokus;verze=$verze")
    }

    /** `PRVNI_POKUS_BLOKOVAN("trzba=<id>;blokace=<B>")` (R27). */
    fun prvniPokusBlokovan(db: PokladnaDb, trzba: Long, b: Blokace, ted: Long) {
        db.udalostQueries.zapsat(ted, TypUdalosti.PRVNI_POKUS_BLOKOVAN, "trzba=$trzba;blokace=$b")
    }

    /** `PRVNI_POKUS_BLOKOVAN("trzba=<id>;duvod=<D>")` – výsledek bez odeslání nebo zavírání (ke 5). */
    fun prvniPokusBlokovan(db: PokladnaDb, trzba: Long, duvod: DuvodPrvnihoPokusu, ted: Long) {
        db.udalostQueries.zapsat(ted, TypUdalosti.PRVNI_POKUS_BLOKOVAN, "trzba=$trzba;duvod=$duvod")
    }

    /** `ZAPIS_POK_SELHAL("pokus=<id>;trzba=<id>")` (T5r) – bez POK, EIČ i Dat. */
    fun zapisPokSelhal(db: PokladnaDb, pokus: Long, trzba: Long, ted: Long) {
        db.udalostQueries.zapsat(ted, TypUdalosti.ZAPIS_POK_SELHAL, "pokus=$pokus;trzba=$trzba")
    }

    /** `PRERUSENY_POKUS("pokus=<id>;trzba=<id>;zdroj=BEH")` – úklid osiřelých `PROBIHA` za běhu (kap. 4.1). */
    fun prerusenyPokus(db: PokladnaDb, pokus: Long, trzba: Long, ted: Long) {
        db.udalostQueries.zapsat(ted, TypUdalosti.PRERUSENY_POKUS, "pokus=$pokus;trzba=$trzba;zdroj=BEH")
    }

    /**
     * `ZASAH_ODMITNUTA("trzba=<id>;pokus=<maxId>")` – oprávnění pro trigger `trzba_znovu_audit`: musí být posledním
     * záznamem `udalost` a v TÉŽE transakci před UPDATE (review schémového PR).
     */
    fun zasahOdmitnuta(db: PokladnaDb, trzba: Long, pokus: Long, ted: Long) {
        db.udalostQueries.zapsat(ted, TypUdalosti.ZASAH_ODMITNUTA, detailZasahuOdmitnuta(trzba, pokus))
    }

    /**
     * `ZASAH_ODMITNUTA("vse;do=<max id tržby>;pokus=<maxId>")` – hromadné zařazení (R29, docs/38 kap. 3); tvar ověřuje
     * trigger `trzba_znovu_audit`, musí být posledním záznamem `udalost` a v téže transakci před UPDATE.
     */
    fun zasahOdmitnutaVse(db: PokladnaDb, doId: Long, pokus: Long, ted: Long) {
        db.udalostQueries.zapsat(ted, TypUdalosti.ZASAH_ODMITNUTA, "vse;do=$doId;pokus=$pokus")
    }

    fun detailZasahuOdmitnuta(trzba: Long, pokus: Long): String = "trzba=$trzba;pokus=$pokus"

    /** `ZASAH_BLOKACE("blokace=<B>;pokus=<maxId>")` – řez pro blokace odvozené z pokusů (op 8). */
    fun zasahBlokace(db: PokladnaDb, b: Blokace, pokus: Long, ted: Long) {
        db.udalostQueries.zapsat(ted, TypUdalosti.ZASAH_BLOKACE, "blokace=$b;pokus=$pokus")
    }

    /** `NEPLATNA_ODPOVED("duvod=<D>")` nejvýš 1×/24 h (O4 B); záznam v budoucnosti (hodiny zpět) = mimo okno (bz 9). */
    fun neplatnaOdpoved(db: PokladnaDb, duvod: DuvodPokusu, ted: Long) {
        val posledni = db.udalostQueries.posledniTypu(TypUdalosti.NEPLATNA_ODPOVED).executeAsOneOrNull()?.cas
        if (posledni == null || posledni <= ted - DEN_S || posledni > ted) {
            db.udalostQueries.zapsat(ted, TypUdalosti.NEPLATNA_ODPOVED, "duvod=$duvod")
        }
    }

    /**
     * `OVERENI_SPOJENI("vysledek=<V>[;kod=<k>];cert=<id>[;uuid=<uuid>]")` – test spojení ověřovací zprávou
     * (`core/overeni`, docs/36 REQ 3); tvar hlídá trigger `udalost_overeni_spojeni`. Nevyvolává číslo ani pokus.
     */
    fun overeniSpojeni(db: PokladnaDb, detail: String, ted: Long) {
        db.udalostQueries.zapsat(ted, TypUdalosti.OVERENI_SPOJENI, detail)
    }

    /** Událost hlídání času z T5 (`ODCHYLKA_CASU`, docs/28 kap. 6.4, 13.3). */
    fun cas(db: PokladnaDb, ted: Long, u: UdalostCasu) {
        // hlídání času smí z T5 zapsat jen ODCHYLKA_CASU (ne NEVEROHODNY_CAS „potvrzeno;“ – oprávnění, Z17, H11)
        require(u.typ == TypUdalosti.ODCHYLKA_CASU) { "Událost času musí být ODCHYLKA_CASU" }
        db.udalostQueries.zapsat(ted, u.typ, u.detail)
    }

    /** Parsování detailu `klic=hodnota;…` (jen pro audity fronty). */
    fun pole(detail: String?): Map<String, String> = detail.orEmpty().split(';').mapNotNull { c ->
        val i = c.indexOf('=')
        if (i <= 0) null else c.substring(0, i) to c.substring(i + 1)
    }.toMap()

    const val DEN_S = 86_400L
}

/** Důvod vynechaného nebo neúspěšného prvního pokusu bez odeslání (audit `PRVNI_POKUS_BLOKOVAN`). */
internal enum class DuvodPrvnihoPokusu { ZAVRENO, KLIC_DOCASNE, LOKALNI_CHYBA, ZASTARALA, PODPIS_ZASEKNUTY, ZAPIS }
