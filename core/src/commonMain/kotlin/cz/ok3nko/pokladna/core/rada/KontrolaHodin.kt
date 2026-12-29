package cz.ok3nko.pokladna.core.rada

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.format.PragueTime
import cz.ok3nko.pokladna.core.cas.OdhadFs
import cz.ok3nko.pokladna.core.cas.PasmoCasu
import cz.ok3nko.pokladna.core.cas.PotvrzeniOdchylky
import cz.ok3nko.pokladna.core.cas.VypocetCasu
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.prodej.DuvodNeverohodnehoCasu
import kotlin.math.abs

/**
 * Vstupy kontroly hodin (docs/25 kap. 4.1), čtené v transakci přidělení. Časy v s od epochy.
 *
 * @param posledniCasDb max(`dat_trzby`, `pridelen`); při potvrzení času jen záznamy po snímku a do meze (kap. 4.5)
 * @param rokyVlastni max(`rok`) čísel v DB (při potvrzení obdobně)
 * @param datPrijOvereny ověřený čas FS z pokusů (platné měření prvního zaslání, |o| + n ≤ 300 s; docs/29 kap. 1.4)
 * @param casFs čas FS z trezoru (P1 A, jen PRODUKCE)
 * @param rokOdlozenych nejvyšší rok řady v odložených DB (poslední volba Z a audit volby)
 * @param stavyTrezoru stavy řady z trezoru (jen PRODUKCE)
 * @param datumOvereno PRODUKCE: čas FS v trezoru, přijatý pokus, nebo potvrzení `OVERIT_DATUM`
 * @param odhadFs odhad rozdílu hodin z živé kotvy (PR 8, docs/29): pravidlo 2a a automatické splnění pravidel 3 a 5;
 *   `null` = kotva nežije (nebo volba Z, která 2a nepoužívá)
 * @param potvrzeniOdchylky poslední potvrzení 2a (včetně spotřeby) – ověřené proti DB volajícím
 */
internal class VstupyHodin(
    val prostredi: EetEnvironment,
    val posledniCasDb: Long?,
    val rokyVlastni: Int?,
    val datPrijOvereny: Long?,
    val casFs: Long?,
    val rokOdlozenych: Int?,
    val stavyTrezoru: List<StavRady>,
    val datumOvereno: Boolean,
    val evidencePrazdna: Boolean,
    val minCasKodu: Long = KontrolaHodin.MIN_CAS_KODU_S,
    val odhadFs: OdhadFs? = null,
    val potvrzeniOdchylky: PotvrzeniOdchylky? = null,
    /**
     * DB obnovená ze zálohy (v evidenci je audit `OBNOVA_ZALOHY`; docs/43, Q3 A): rok z odložených DB nebo z trezoru
     * (slepá ulička po obnově) smí obsluha potvrdit. **Jen** u obnovené pokladny, jinak zákaz trvá.
     */
    val poObnove: Boolean = false,
    /** Obsluha po obnově potvrdila odlehlý rok (`potvrzeno;duvod=ROK_PRED_POTVRZENYM`, id po obnově). */
    val rokPotvrzenObsluhou: Boolean = false,
    /**
     * Rok, do kterého potvrzení platí (`mez=` v auditu potvrzení); `null` = potvrzení bez meze neplatí. Vyšší
     * odlehlý rok vyžádá nové potvrzení. Automatické kotvy (`zdroj=FS`) se sem nepočítají.
     */
    val rokPotvrzenDo: Int? = null,
    /**
     * Poslední smazaný rok (audit `hotovo`, docs/48 kap. 6); `null` = nemazalo se. Číslo tohoto ani staršího roku už
     * nesmí vzniknout, hodiny v něm proto nejde potvrdit.
     */
    val smazanyRok: Int? = null,
)

/** Verdikt kontroly hodin. */
internal sealed interface VerdiktHodin {
    /**
     * [odlehleRoky] = roky v trezoru za aktuálním rokem (`ODCHYLKA_CASU`); varování, prodej pokračuje.
     * [automatickePotvrzeni] = pravidla 3 a 5 (jen vlastní čísla), která splnila živá kotva v pásmu `OK` (O-C8);
     * zápis auditu `potvrzeno;…;zdroj=FS` je na volajícím ([kotvaPokusId]). [odchylkaS] = varování hodin (živá kotva,
     * dolní mez > 120 s; i potvrzená odchylka), `null` = bez varování.
     */
    class Ok(
        val odlehleRoky: Set<Int>,
        val predMinimalnimDatem: Boolean,
        val automatickePotvrzeni: Set<DuvodNeverohodnehoCasu> = emptySet(),
        val kotvaPokusId: Long? = null,
        val odchylkaS: Long? = null,
    ) : VerdiktHodin

    /**
     * [mez] = hranice, kterou čas nesplnil (do auditu); [potvrditLze] = obsluha smí čas potvrdit (P2 A, P1 A).
     * Jen `ODCHYLKA_OD_FS`: [odchylkaMs] odhad (kladná = hodiny napřed), [kryje] = pravidla 3 a 5, která by také
     * zasáhla (potvrzení je kryje), [ocekavanyCas] = odhad času FS (epoch s), [kotvaPokusId] = pokus kotvy.
     */
    class Neverohodne(
        val duvod: DuvodNeverohodnehoCasu,
        val mez: Long,
        val potvrditLze: Boolean,
        val odchylkaMs: Long? = null,
        val kryje: Set<DuvodNeverohodnehoCasu> = emptySet(),
        val ocekavanyCas: Long? = null,
        val kotvaPokusId: Long? = null,
        /** Jen `ODCHYLKA_OD_FS`: meze (`mez` samostatných verdiktů) pravidel z [kryje], pro údaje v UI (REQ 9). */
        val mezeKryje: Map<DuvodNeverohodnehoCasu, Long> = emptyMap(),
    ) : VerdiktHodin
}

/**
 * Kontrola hodin (D-d, docs/25 kap. 4.2) – čistá funkce, pořadí pravidel; první zásah rozhoduje.
 * Pravidlo `ROK_ZA_CASEM_FS` z docs/16 6.2 je vypuštěné [ODCHYLKA] (trvale blokovalo po sezónní pauze).
 * PLAYGROUND: pravidla 1–5 bez trezoru, bez pravidla 6.
 */
internal object KontrolaHodin {
    /**
     * Pořadí pravidel: 1, 2 (nepotvrditelná), **2a** (docs/29, potvrditelné), 3–6. Zasáhne-li 2a, vyhodnotí se i 3–6:
     * nepotvrditelné pravidlo (4, 5 mimo vlastní čísla) má přednost bez tokenu (PIN by prodej stejně neodemkl), jinak
     * verdikt 2a nese `kryje` = potvrditelná pravidla 3 a 5, která by také zasáhla.
     */
    fun vyhodnot(ted: Long, v: VstupyHodin): VerdiktHodin {
        val rok = PragueTime.rok(ted)
        val stavy = if (v.prostredi == EetEnvironment.PRODUKCE) v.stavyTrezoru else emptyList()
        val o = v.odhadFs?.takeIf { it.zivy }
        val zasahy = pravidla(ted, rok, v, stavy)
        val blok2a = o != null && VypocetCasu.jisteNad600(o.odchylkaMs, o.nejistotaMs) &&
            !VypocetCasu.potvrzena(v.potvrzeniOdchylky, ted, o)
        return predOdchylkou(ted, rok, v)
            ?: if (o != null && blok2a) odchylkaOdFs(ted, o, zasahy) else bezBlokace(ted, rok, v, stavy, o, zasahy)
    }

    /** Pravidlo 2a: nepotvrditelné pravidlo 3–6 má přednost (bez tokenu), jinak verdikt 2a s `kryje`. */
    private fun odchylkaOdFs(ted: Long, o: OdhadFs, zasahy: List<Zasah>): VerdiktHodin.Neverohodne {
        val ocekavany = ted - VypocetCasu.divZ(o.odchylkaMs, MS)
        return zasahy.firstOrNull { !it.verdikt.potvrditLze }?.verdikt ?: VerdiktHodin.Neverohodne(
            DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS,
            mez = ocekavany,
            potvrditLze = true,
            odchylkaMs = o.odchylkaMs,
            kryje = zasahy.filter { it.kotva }.map { it.verdikt.duvod }.toSet(),
            ocekavanyCas = ocekavany,
            kotvaPokusId = o.kotvaPokusId,
            mezeKryje = zasahy.filter { it.kotva }.associate { it.verdikt.duvod to it.verdikt.mez },
        )
    }

    /**
     * Bez blokace 2a: první zásah pravidel 3–6 rozhoduje. O-C8: živá kotva z tržby tohoto běhu v pásmu `OK` splní
     * potvrditelná pravidla 3 a 5 (jen vlastní čísla) – ta pak nezasahují a jdou do `automatickePotvrzeni`.
     */
    @Suppress("LongParameterList") // vstupy rozhodnutí kap. 4.2, 4.4 (čistá funkce)
    private fun bezBlokace(
        ted: Long,
        rok: Int,
        v: VstupyHodin,
        stavy: List<StavRady>,
        o: OdhadFs?,
        zasahy: List<Zasah>,
    ): VerdiktHodin {
        val auto = o != null && o.kotvaZTohotoBehu && abs(o.odchylkaMs) + o.nejistotaMs <= VypocetCasu.MEZ_VAROVANI_MS
        val automaticka = if (auto) zasahy.map { it.verdikt.duvod }.toCollection(LinkedHashSet()) else emptySet()
        // varování prodeje z pásma s hysterezí (kap. 4.2): VAROVANI nebo KRITICKE (potvrzená odchylka dál varuje)
        val varovani = o?.takeIf {
            val pasmo = it.pasmo.takeIf { p -> p != PasmoCasu.NEOVERENO }
                ?: VypocetCasu.pasmo(it.odchylkaMs, it.nejistotaMs, PasmoCasu.NEOVERENO)
            pasmo == PasmoCasu.VAROVANI || pasmo == PasmoCasu.KRITICKE
        }
        return zasahy.firstOrNull { !(auto && it.kotva) }?.verdikt ?: VerdiktHodin.Ok(
            odlehleRoky = stavy.map { it.rok }.filter { it > rok }.toSet(),
            predMinimalnimDatem = ted < minimalniDatumTrzby(v.prostredi),
            automatickePotvrzeni = automaticka,
            kotvaPokusId = o?.kotvaPokusId,
            odchylkaS = varovani?.let { VypocetCasu.divZ(it.odchylkaMs, MS) },
        )
    }

    /** Zásah pravidla 3–6; [kotva] = potvrditelné pravidlo 3 nebo 5 (jen vlastní čísla), které může splnit kotva. */
    private class Zasah(val verdikt: VerdiktHodin.Neverohodne, val kotva: Boolean)

    /** Pravidla 1, 2 a rok smazaný ročním mazáním – nepotvrditelná, před 2a. */
    private fun predOdchylkou(ted: Long, rok: Int, v: VstupyHodin): VerdiktHodin.Neverohodne? = when {
        rok !in ROK_MIN..ROK_MAX ->
            VerdiktHodin.Neverohodne(DuvodNeverohodnehoCasu.ROK_MIMO_ROZSAH, rok.toLong(), false)

        ted < v.minCasKodu ->
            VerdiktHodin.Neverohodne(DuvodNeverohodnehoCasu.PRED_VERZI_APLIKACE, v.minCasKodu, false)

        v.smazanyRok != null && rok <= v.smazanyRok ->
            VerdiktHodin.Neverohodne(DuvodNeverohodnehoCasu.ROK_PRED_POTVRZENYM, v.smazanyRok + 1L, false)

        else -> null
    }

    /** Pravidla 3–6 v pořadí (první prvek = dřívější „první zásah“). */
    private fun pravidla(ted: Long, rok: Int, v: VstupyHodin, stavy: List<StavRady>): List<Zasah> {
        fun ne(d: DuvodNeverohodnehoCasu, mez: Long, potvrdit: Boolean) = VerdiktHodin.Neverohodne(d, mez, potvrdit)
        val fs = maxOrNull(v.datPrijOvereny, if (v.prostredi == EetEnvironment.PRODUKCE) v.casFs else null)
        val r = potvrzenyRok(v, stavy, rok)
        return listOfNotNull(
            v.posledniCasDb?.takeIf { ted < it - TOLERANCE_S }?.let {
                Zasah(ne(DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM, it - TOLERANCE_S, true), kotva = true)
            },
            fs?.takeIf { ted < it - TOLERANCE_S }?.let {
                Zasah(ne(DuvodNeverohodnehoCasu.PRED_CASEM_FS, it - TOLERANCE_S, false), kotva = false)
            },
            r?.takeIf { rok < it.rok }?.let {
                val d = DuvodNeverohodnehoCasu.ROK_PRED_POTVRZENYM
                Zasah(ne(d, it.rok.toLong(), it.jenVlastni || v.poObnove), kotva = it.jenVlastni)
            },
            Zasah(ne(DuvodNeverohodnehoCasu.OVERIT_DATUM, 0, true), kotva = false).takeIf {
                v.prostredi == EetEnvironment.PRODUKCE && v.evidencePrazdna && !v.datumOvereno
            },
        )
    }

    private const val MS = 1_000L

    /** Potvrzený rok R (kap. 4.3) a zda plyne jen z vlastních čísel (pak ho lze potvrdit). */
    private class PotvrzenyRok(val rok: Int, val jenVlastni: Boolean)

    private fun potvrzenyRok(v: VstupyHodin, stavy: List<StavRady>, rok: Int): PotvrzenyRok? {
        // rok odložených DB nad rok(teď) + 1 nepotvrzuje nic (oponent S1: vadná odložená DB nesmí blokovat natrvalo)
        val odlozene = v.rokOdlozenych?.takeIf { it <= rok + 1 }
        val zTrezoru = stavy.groupBy { it.rok }.filterValues { l -> l.map { it.z }.toSet().size >= 2 }.keys.maxOrNull()
        // po obnově obsluha odlehlý rok potvrdila: odložené DB a trezor už nic nepotvrzují (jen vlastní čísla)
        val ostatniVse = maxOrNull(odlozene?.toLong(), zTrezoru?.toLong())?.toInt()
        // potvrzení platí jen do potvrzeného roku (mez do auditu); vyšší rok vyžádá nové potvrzení
        // potvrzení bez meze (starý tvar) po obnově neplatí: vydaná verze obnovu nemá, takové potvrzení neexistuje
        val vPotvrzeni = v.rokPotvrzenDo != null && (ostatniVse == null || ostatniVse <= v.rokPotvrzenDo)
        val ostatni = if (v.poObnove && v.rokPotvrzenObsluhou && vPotvrzeni) null else ostatniVse
        val r = maxOrNull(v.rokyVlastni?.toLong(), ostatni?.toLong())?.toInt() ?: return null
        return PotvrzenyRok(r, jenVlastni = v.rokyVlastni == r && (ostatni == null || ostatni < r))
    }

    private fun maxOrNull(a: Long?, b: Long?): Long? = if (a == null) {
        b
    } else if (b == null) {
        a
    } else {
        maxOf(a, b)
    }

    /** Minimální datum tržby prostředí (docs/02 1.1): PRODUKCE 1. 1. 2027, PG 1. 7. 2026 (0:00 Praha). */
    fun minimalniDatumTrzby(p: EetEnvironment): Long =
        if (p == EetEnvironment.PRODUKCE) MIN_DATUM_PRODUKCE_S else MIN_DATUM_PLAYGROUND_S

    /** Tolerance „před posledním záznamem“ a „před časem FS“ (5 min). */
    const val TOLERANCE_S = 300L
    const val ROK_MIN = 2026
    const val ROK_MAX = 2099

    /** [D] 29. 12. 2026 0:00 Praha (0.5.0); aktualizuje se při vydání (checklist docs/21), ne z času buildu. */
    const val MIN_CAS_KODU_S = 1_798_498_800L

    /** 1. 1. 2027 0:00 Praha (CET). */
    const val MIN_DATUM_PRODUKCE_S = 1_798_758_000L

    /** 1. 7. 2026 0:00 Praha (CEST). */
    const val MIN_DATUM_PLAYGROUND_S = 1_782_856_800L
}
