package cz.ok3nko.pokladna.core.export

import cz.ok3nko.eet.format.PragueTime
import cz.ok3nko.pokladna.core.db.CislaRokuProExport
import cz.ok3nko.pokladna.core.db.PodleRozsahuTrzeb
import cz.ok3nko.pokladna.core.db.PokladnaDb
import cz.ok3nko.pokladna.core.db.SouhrnProExport
import cz.ok3nko.pokladna.core.model.StavPokusu
import cz.ok3nko.pokladna.core.model.TypUdalosti

/** Čtení DB po stránkách mimo jednu dlouhou transakci (zapisovací dispečer se mezi stránkami uvolní). */
internal interface CteniDb {
    suspend fun <T> cti(blok: PokladnaDb.() -> T): T
}

/**
 * Rozsah a meze generovaného souboru (docs/35 kap. 7.2, 7.6). Roční export: [rokOd] = [rokDo], [od]/[doExkl] bez
 * omezení; průběžný: roky bez omezení, `pridelen` v `[od, doExkl)`. Čtení jen v mezích snímku ([trzbaMax],
 * [udalostMax], [ridMax]); [prisneRada] = kontrola souvislosti řady (jen celé roky).
 */
internal class RozsahExportu(
    val rokOd: Int,
    val rokDo: Int,
    val od: Long,
    val doExkl: Long,
    val trzbaMax: Long,
    val udalostMax: Long,
    val ridMax: Long,
    val casUdalostiOd: Long,
    val casUdalostiDo: Long,
    val prisneRada: Boolean,
    val metadata: String,
)

/** Hotový soubor v paměti a počty pro kontrolu snímku. */
internal class Vygenerovano(val bajty: ByteArray, val pocetCisel: Int, val pocetTrzeb: Int)

/** Číslo dokladu s doplněnými údaji tržby, pokusů a položek (jedna stránka čtení). */
private class CisloSTrzbou(
    val c: CislaRokuProExport,
    val souhrn: SouhrnProExport?,
    val blokovan: Boolean,
    val varovani: List<Long>,
    val polozky: List<PodleRozsahuTrzeb>,
)

private class UdalostExportu(val cas: Long, val radek: RadekCsv)

/**
 * Generátor souboru CSV verze 1 (docs/35 kap. 7). Deterministický: výstup závisí jen na řádcích DB v mezích
 * [RozsahExportu] (`rowid ≤ ridMax`, `trzba.id ≤ trzbaMax`, `udalost.id ≤ udalostMax`) a na `rozsah.metadata`.
 */
internal class ExportGenerator(
    private val db: CteniDb,
    private val r: RozsahExportu,
    private val limitBajtu: Int = LIMIT_BAJTU,
    private val strana: Int = STRANA,
) {
    @Suppress("CyclomaticComplexMethod", "ReturnCount") // jeden průchod: limit, souvislost řady, Data, slévání událostí
    suspend fun generuj(): ExportVysledek<Vygenerovano> {
        val out = BajtovyBufer(limitBajtu)
        val metadata = RadekCsv("EXPORT").also { it[Sloupec.INFO] = Csv.text(r.metadata) }
        if (!(out.pridej(Csv.BOM) && out.pridej(Sloupec.hlavicka()) && out.pridej(metadata.serializuj()))) {
            return ExportVysledek.PrilisVelky
        }
        val udalosti = nactiUdalosti()
        var iu = 0
        var po = 0L
        var cisel = 0
        var trzeb = 0
        val posledniPoradi = mutableMapOf<Pair<Long, Long>, Long>()
        while (true) {
            val stranaCisel = db.cti { nactiStranu(po) }
            if (stranaCisel.isEmpty()) break
            for (cislo in stranaCisel) {
                val c = cislo.c
                while (iu < udalosti.size && udalosti[iu].cas <= c.pridelen) {
                    if (!out.pridej(udalosti[iu++].radek.serializuj())) return ExportVysledek.PrilisVelky
                }
                if (r.prisneRada) {
                    val klic = c.rok to c.zarizeni
                    if (c.poradi != (posledniPoradi[klic] ?: 0L) + 1) {
                        return ExportVysledek.NekonzistentniRada(c.rok.toInt(), c.zarizeni.toInt())
                    }
                    posledniPoradi[klic] = c.poradi
                }
                val radek = radekCisla(cislo) ?: return ExportVysledek.NekonzistentniData(c.trzba_id!!)
                if (!out.pridej(radek.serializuj())) return ExportVysledek.PrilisVelky
                cisel++
                if (c.trzba_id != null) trzeb++
            }
            po = stranaCisel.last().c.rid
        }
        while (iu < udalosti.size) {
            if (!out.pridej(udalosti[iu++].radek.serializuj())) return ExportVysledek.PrilisVelky
        }
        return ExportVysledek.Ok(Vygenerovano(out.bajty(), cisel, trzeb))
    }

    // --- čísla dokladu ---

    private fun PokladnaDb.nactiStranu(po: Long): List<CisloSTrzbou> {
        val cisla = ciselnaRadaQueries.cislaRokuProExport(
            r.udalostMax, r.trzbaMax, po, r.ridMax, r.rokOd.toLong(), r.rokDo.toLong(), r.od, r.doExkl, strana.toLong(),
        ).executeAsList()
        // souhrn pokusů a položky celé stránky dvěma dotazy (ne dotazem na řádek: každý dotaz stojí desetiny ms)
        val ids = cisla.mapNotNull { it.trzba_id }
        val souhrny = if (ids.isEmpty()) {
            emptyMap()
        } else {
            pokusQueries.souhrnProExport(r.udalostMax, ids.min(), ids.max()).executeAsList().associateBy { it.trzba_id }
        }
        val polozky = if (ids.isEmpty()) {
            emptyMap()
        } else {
            polozkaQueries.podleRozsahuTrzeb(ids.min(), ids.max()).executeAsList().groupBy { it.trzba_id }
        }
        return cisla.map { c ->
            val id = c.trzba_id
            val souhrn = id?.let { souhrny[it] }
            CisloSTrzbou(
                c,
                souhrn,
                blokovan = souhrn?.prvni_blokace == 1L || souhrn?.blokovan_audit == true,
                // 'poradi:kod' řazeno číselně podle poradi
                varovani = souhrn?.varovani?.takeIf { it.isNotEmpty() }?.split('|')
                    ?.sortedBy { it.substringBefore(':').toLong() }
                    ?.map { it.substringAfter(':').toLong() }
                    ?: emptyList(),
                polozky = id?.let { polozky[it] } ?: emptyList(),
            )
        }
    }

    /** `null` = `dat_trzby` v uložených Datech se liší od sloupce (fail-closed, `ke` D-5). */
    private fun radekCisla(cislo: CisloSTrzbou): RadekCsv? {
        val c = cislo.c
        val radek = RadekCsv("CISLO")
        radek[Sloupec.PORAD_CIS] = Csv.text(c.porad_cis)
        radek[Sloupec.ROK] = Csv.cislo(c.rok)
        radek[Sloupec.Z] = Csv.cislo(c.zarizeni)
        radek[Sloupec.PORADI] = Csv.cislo(c.poradi)
        radek[Sloupec.STAV_CISLA] = Csv.text(c.stav.kod)
        radek[Sloupec.UCEL] = Csv.text(c.ucel.kod)
        radek[Sloupec.PRIDELEN] = Csv.cas(c.pridelen)
        radek[Sloupec.UZAVREN] = Csv.cas(c.uzavren)
        radek[Sloupec.DUVOD_PROPADNUTI] = Csv.text(c.duvod_propadnuti?.kod)
        radek[Sloupec.QR_RESTART] = if (c.po_restartu) "1" else "0"
        radek[Sloupec.ZAEVIDOVANO_JAKO] = Csv.text(c.zaevidovano_jako)
        radek[Sloupec.QR_PUVODNI_PORAD] = Csv.text(c.qr_puvodni_porad)
        radek[Sloupec.REZERVACE_QR_KC] = Csv.castka(c.rez_qr)
        radek[Sloupec.REZERVACE_CELKEM_KC] = Csv.castka(c.rez_celkem)
        radek[Sloupec.PRVNI_POKUS_BLOKOVAN] = if (cislo.blokovan) "1" else "0"
        val datTrzby = c.dat_trzby
        if (c.trzba_id != null && datTrzby != null) {
            val zData = atributDatTrzby(c.data_xml)
            if (zData == null || zData != PragueTime.format(datTrzby)) return null
            radek[Sloupec.TYP_TRZBY] = Csv.text(c.trzba_typ?.kod)
            radek[Sloupec.DAT_TRZBY] = zData
            radek[Sloupec.CELK_TRZBA_KC] = Csv.castka(c.celk_trzba)
            radek[Sloupec.HOTOVE_KC] = Csv.castka(c.castka_hotove)
            radek[Sloupec.PREVOD_KC] = Csv.castka(c.castka_qr)
            radek[Sloupec.EIC_POPL] = Csv.text(c.eic_popl)
            radek[Sloupec.ID_JEDNOTKY] = Csv.cislo(c.id_jednotky)
            radek[Sloupec.ID_POKL] = Csv.text(c.id_pokl)
            radek[Sloupec.STAV_EET] = Csv.text(c.stav_eet?.kod)
            radek[Sloupec.POK] = Csv.text(c.pok)
            radek[Sloupec.DAT_PRIJ] = Csv.cas(c.dat_prij)
            radek[Sloupec.PRIJETI_PO_S] = Csv.cislo(c.dat_prij?.let { it - datTrzby })
            radek[Sloupec.PUVODNI_PORAD_CIS] = Csv.text(c.puvodni_porad_cis)
            radek[Sloupec.DUVOD_BEZ_VAZBY] = Csv.text(c.duvod_bez_vazby?.kod)
            radek[Sloupec.POLOZKY] = Csv.text(polozky(cislo.polozky))
            pokusy(radek, cislo)
        }
        return radek
    }

    private fun pokusy(radek: RadekCsv, cislo: CisloSTrzbou) {
        val s = cislo.souhrn ?: return
        radek[Sloupec.ODCHYLKA_CASU_S] = Csv.cislo(s.prvni_odchylka)
        radek[Sloupec.POCET_POKUSU] = Csv.cislo(s.pocet)
        // umělý pokus z obnovy ze zálohy: čas prázdný, výsledek `DOPLNENO_OBNOVOU` (docs/43 kap. 2.5, docs/35 kap. 7.3)
        if (s.prvni_umely == true) {
            radek[Sloupec.PRVNI_POKUS_VYSLEDEK] = Csv.text(DOPLNENO_OBNOVOU)
        } else {
            radek[Sloupec.PRVNI_POKUS_ODESL] = Csv.cas(s.prvni_odesl)
            radek[Sloupec.PRVNI_POKUS_VYSLEDEK] = Csv.text(vysledek(s.prvni_stav, s.prvni_duvod?.kod, s.prvni_kod))
        }
        radek[Sloupec.PRIJATO_UUID] = Csv.text(s.prijato_uuid)
        radek[Sloupec.PRIJATO_DAT_ODESL] = Csv.cas(s.prijato_odesl)
        radek[Sloupec.PRIJATO_TRANSACTION_ID] = Csv.text(s.prijato_transaction?.takeIf { TRANSACTION_ID.matches(it) })
        radek[Sloupec.POSLEDNI_VYSLEDEK] = Csv.text(
            if (s.posledni_umely == true) {
                DOPLNENO_OBNOVOU
            } else {
                vysledek(s.posledni_stav, s.posledni_duvod?.kod, s.posledni_kod)
            },
        )
        if (cislo.varovani.isNotEmpty()) radek[Sloupec.VAROVANI_FS] = Csv.text(cislo.varovani.joinToString("|"))
    }

    /** `stav[:kód]`: kód chyby FS, jinak důvod; texty FS se nevypisují. */
    private fun vysledek(stav: StavPokusu?, duvod: String?, kod: Long?): String? = when {
        stav == null -> null
        kod != null -> "${stav.kod}:$kod"
        duvod != null -> "${stav.kod}:$duvod"
        else -> stav.kod
    }

    private fun polozky(p: List<PodleRozsahuTrzeb>): String = p.joinToString(" | ") {
        "${escapuj(it.nazev)} ${mnozstvi(it.mnozstvi_tisicin)} × ${Csv.castka(it.cena_jednotkova)} = " +
            Csv.castka(it.cena_celkem)
    }

    // --- události ---

    private suspend fun nactiUdalosti(): List<UdalostExportu> {
        val vsechny = mutableListOf<UdalostExportu>()
        var po = 0L
        while (true) {
            val d = db.cti {
                udalostQueries.udalostiProExport(po, r.udalostMax, r.casUdalostiOd, r.casUdalostiDo, strana.toLong())
                    .executeAsList().map { u -> Triple(u, radekUdalosti(u.typ, u.cas, u.detail), u.id) }
            }
            if (d.isEmpty()) break
            d.forEach { (u, radek, _) -> if (radek != null) vsechny += UdalostExportu(u.cas, radek) }
            po = d.last().third
        }
        // stabilní řazení: čas, pak id (pořadí čtení je podle id)
        return vsechny.sortedBy { it.cas }
    }

    /** Řádek události, nebo `null` (audit se do exportu nedostane); detail jen přes allowlist klíčů. */
    private fun PokladnaDb.radekUdalosti(typ: TypUdalosti, cas: Long, detail: String?): RadekCsv? {
        val d = DetailAuditu(detail)
        val rok = PragueTime.rok(cas)
        return when {
            typ == TypUdalosti.ZMENA_POKLADNY && d.ma("konce") -> konceRad(d, cas, rok)
            typ == TypUdalosti.NEVEROHODNY_CAS -> potvrzeniCasu(d, cas, rok)
            typ in PRECHODY_Z -> prechodZ(typ, d, cas, rok)
            else -> null
        }
    }

    private fun konceRad(d: DetailAuditu, cas: Long, rok: Int): RadekCsv? {
        val neuplna = d.hodnota("neuplna", Regex("1")) != null
        // prázdné `rady=` je platné jen s `neuplna=1` (NOVA_DB bez čitelných zdrojů, docs/25 kap. 0.9 Q8 A)
        val tvar = if (neuplna) Regex("([0-9]{10}(,[0-9]{10}){0,15})?") else Regex("[0-9]{10}(,[0-9]{10}){0,15}")
        val rady = d.hodnota("rady", tvar) ?: return null
        return RadekCsv("KONCE_RAD").also {
            it[Sloupec.ROK] = Csv.cislo(rok.toLong())
            it[Sloupec.CAS_UDALOSTI] = Csv.cas(cas)
            it[Sloupec.NEUPLNE] = if (neuplna) "1" else "0"
            it[Sloupec.INFO] = Csv.text("rady=$rady")
        }
    }

    @Suppress("ReturnCount") // strážní podmínky allowlistu
    private fun potvrzeniCasu(d: DetailAuditu, cas: Long, rok: Int): RadekCsv? {
        if (!d.ma("potvrzeno")) return null
        val duvod = d.hodnota("duvod", DetailAuditu.VYCET) ?: return null
        // ODCHYLKA_OD_FS platí 24 h od potvrzení (docs/29 kap. 4.2), ostatní důvody do prvního měření
        val platnost = if (duvod == "ODCHYLKA_OD_FS") Csv.cas(cas + PLATNOST_2A_S) else "do_mereni"
        val zdroj = d.hodnota("zdroj", Regex("FS"))?.let { ";zdroj=$it" } ?: ""
        return RadekCsv("POTVRZENI_CASU").also {
            it[Sloupec.ROK] = Csv.cislo(rok.toLong())
            it[Sloupec.CAS_UDALOSTI] = Csv.cas(cas)
            it[Sloupec.DUVOD_UDALOSTI] = Csv.text(duvod)
            it[Sloupec.INFO] = Csv.text("duvod=$duvod;platnost=$platnost$zdroj")
        }
    }

    @Suppress("ReturnCount") // strážní podmínky allowlistu
    private fun PokladnaDb.prechodZ(typ: TypUdalosti, d: DetailAuditu, cas: Long, rok: Int): RadekCsv? {
        val z = d.hodnota("z", DetailAuditu.PRECHOD) ?: return null
        val prechod = DetailAuditu.PRECHOD.matchEntire(z) ?: return null
        val puvodni = prechod.groupValues[1]
        val nove = prechod.groupValues[2]
        if (puvodni == nove) return null
        val duvod = d.hodnota("duvod", DetailAuditu.VYCET)
        val prvni = ciselnaRadaQueries.prvniCisloRady(rok.toLong(), nove.toLong(), cas).executeAsOneOrNull()
        return RadekCsv("PRECHOD_Z").also {
            it[Sloupec.ROK] = Csv.cislo(rok.toLong())
            it[Sloupec.Z] = nove
            it[Sloupec.CAS_UDALOSTI] = Csv.cas(cas)
            it[Sloupec.Z_PUVODNI] = puvodni
            it[Sloupec.KONEC_STARE_RADY] = Csv.text(d.hodnota("konec", DetailAuditu.PORAD))
            it[Sloupec.PRVNI_NOVE_RADY] = Csv.text(prvni)
            it[Sloupec.DUVOD_UDALOSTI] = Csv.text(if (duvod == null) typ.kod else "${typ.kod}:$duvod")
            it[Sloupec.NEUPLNE] = if (d.hodnota("neuplna", Regex("1")) != null) "1" else "0"
        }
    }

    companion object {
        /** Soubor se drží v paměti (kap. 7.6). */
        const val LIMIT_BAJTU = 64 * 1024 * 1024
        const val STRANA = 500
        private const val PLATNOST_2A_S = 86_400L
        private val PRECHODY_Z = setOf(
            TypUdalosti.ZMENA_POKLADNY,
            TypUdalosti.ROZHODNUTI_ZARIZENI,
            TypUdalosti.KLON_INSTALACE,
            TypUdalosti.RESTART_RADY,
        )

        /** `transaction_id` jen tisknutelné ASCII bez mezery (`[\x21-\x7E]`), jinak prázdné (docs/35 kap. 0.1a). */
        val TRANSACTION_ID = Regex("[\\u0021-\\u007E]{1,64}")

        /** `prvni_pokus_vysledek` u pokusu doplněného při obnově ze zálohy (neodeslaného). */
        const val DOPLNENO_OBNOVOU = "DOPLNENO_OBNOVOU"

        /** `dat_trzby="…"` z uložených Dat (`<v4:Data … />`); `null` = atribut chybí nebo je nejednoznačný. */
        @Suppress("ReturnCount") // strážní podmínky
        fun atributDatTrzby(dataXml: String?): String? {
            if (dataXml == null) return null
            val klic = " dat_trzby=\""
            val i = dataXml.indexOf(klic)
            if (i < 0 || dataXml.indexOf(klic, i + 1) >= 0) return null
            val konec = dataXml.indexOf('"', i + klic.length)
            return if (konec < 0) null else dataXml.substring(i + klic.length, konec)
        }

        fun escapuj(nazev: String): String = nazev.replace("\\", "\\\\").replace("|", "\\|")

        /** Množství z tisícin: `2`, `1,5`, `0,25`; záporné se znaménkem. */
        fun mnozstvi(tisicin: Long): String {
            // po složkách: `-x` pro Long.MIN_VALUE přetéká (zbytek dělení má znaménko dělence)
            val cele = tisicin / 1000
            val zbytek = tisicin % 1000
            val zlomek = if (tisicin < 0) -zbytek else zbytek
            val z = if (zlomek == 0L) "" else "," + zlomek.toString().padStart(3, '0').trimEnd('0')
            return (if (tisicin < 0) "-" else "") + (if (tisicin < 0) -cele else cele) + z
        }
    }
}
