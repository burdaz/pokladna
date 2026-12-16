package cz.ok3nko.pokladna.core.fronta

import cz.ok3nko.eet.api.DruhFaultu
import cz.ok3nko.eet.api.DuvodNedoruceni
import cz.ok3nko.eet.api.DuvodNeplatnosti
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.api.EetResult
import cz.ok3nko.eet.api.PodpisOdpovedi
import cz.ok3nko.eet.odesilani.OdeslaniVysledek
import cz.ok3nko.pokladna.core.model.DuvodPokusu

/**
 * Klasifikace výsledku odeslání (docs/28 kap. 4.2, docs/16 kap. 5.2) – čistá funkce nad skutečnými typy [EetResult].
 *
 * Pořadí kontrol [F11]: (1) UUID – je-li uvedené a jiné než odeslané → `UUID_NESOUHLASI` (nekritická: odpověď jiné
 * zprávy nesmí vést na `ODMITNUTA` ani blokaci); (2) prostředí (`test`, `-ff`, kód 0, podpis certifikátem druhého
 * prostředí – docs/37 kap. 8.2) → kritická; (3) `Prijato` bez UUID → `UUID_NESOUHLASI`; (4) PRODUKCE bez ověřeného
 * podpisu odpovědi → `PODPIS_NEOVEREN` (nekritická, docs/26 D11, docs/37 kap. 8.3); (5) kód. Fronta posílá jen ostrý
 * mód, kód 0 (`OverenoOk`) je vždy kritický.
 */
internal object Klasifikace {
    /** Text pokusu (CHECK ≤ 300 znaků). */
    const val MAX_TEXT = 300

    /** Kód odmítnutí certifikátu (R17): tržba čeká. */
    const val KOD_CERTIFIKAT = 4

    /** Kód EIČ (blokace `EIC`). */
    const val KOD_EIC = 6

    /** Dočasná chyba „opakovat později“ s backoffem tržby (K6). */
    const val KOD_8 = 8

    private const val MIN_DOCASNY = -999

    /**
     * @param uuid odeslané `uuid_zpravy`
     * @param podpisOveren jen z injektovaného `ZdrojOvereniPodpisu` (Z18); `null` = neověřeno
     */
    @Suppress("CyclomaticComplexMethod") // tabulka klasifikace kap. 4.2 v jednom `when` (pořadí je kontrakt, F11)
    fun vyhodnot(o: OdeslaniVysledek, uuid: String, prostredi: EetEnvironment, podpisOveren: Boolean?): Vysledek {
        val r = o.result
        val prod = prostredi == EetEnvironment.PRODUKCE
        cizeUuid(r, uuid)?.let { return it }
        return when (r) {
            is EetResult.Prijato -> prijato(r, prod, podpisOveren)

            is EetResult.OverenoOk -> Vysledek.Neplatna(DuvodPokusu.OVERENI_V_OSTREM, kriticka = true, text = null)

            is EetResult.DocasnaChyba -> when {
                r.test && prod -> Vysledek.Neplatna(DuvodPokusu.TEST_PRIZNAK, kriticka = true, text = "kod=${r.kod}")

                r.kod == KOD_8 || r.kod in MIN_DOCASNY..-1 -> Vysledek.Docasna(r.kod, orez(r.text))

                // parser kód hlídá; jinak fail-safe: tržba čeká (trigger by výsledek odmítl)
                else -> Vysledek.Neplatna(DuvodPokusu.STRUKTURA, kriticka = false, text = "kod=${r.kod}")
            }

            is EetResult.Odmitnuto -> when {
                r.test && prod -> Vysledek.Neplatna(DuvodPokusu.TEST_PRIZNAK, kriticka = true, text = "kod=${r.kod}")
                r.kod > 0 && r.kod != KOD_8 -> Vysledek.Odmitnuto(r.kod, orez(r.text))
                else -> Vysledek.Neplatna(DuvodPokusu.STRUKTURA, kriticka = false, text = "kod=${r.kod}")
            }

            is EetResult.SoapFault -> {
                val text = orez(r.faultcode + ": " + r.faultstring) // až 402 znaků → ořez po spojení
                if (r.druh == DruhFaultu.SERVER) Vysledek.Docasna(null, text) else Vysledek.Odmitnuto(null, text)
            }

            is EetResult.NeplatnaOdpoved -> Vysledek.Neplatna(duvod(r.duvod), kriticka = false, text = textNeplatne(r))

            is EetResult.Nedoruceno -> Vysledek.Nedoruceno(duvod(r.duvod), orez(r.popis))
        }
    }

    /** Krok 1 [F11]: uvedené jiné UUID (bez ohledu na velikost písmen) → `UUID_NESOUHLASI`, nekritická. */
    @Suppress("ReturnCount") // bez UUID ve výsledku, shoda, nesoulad
    private fun cizeUuid(r: EetResult, uuid: String): Vysledek? {
        val (prijate, text) = when (r) {
            is EetResult.Prijato -> r.uuidZpravy to "pok=${r.pok}"
            is EetResult.OverenoOk -> r.uuidZpravy to null
            is EetResult.DocasnaChyba -> r.uuidZpravy to "kod=${r.kod}"
            is EetResult.Odmitnuto -> r.uuidZpravy to "kod=${r.kod}"
            is EetResult.NeplatnaOdpoved -> r.uuidZpravy to textNeplatne(r)
            is EetResult.SoapFault, is EetResult.Nedoruceno -> return null
        }
        if (prijate == null || prijate.equals(uuid, ignoreCase = true)) return null
        return Vysledek.Neplatna(DuvodPokusu.UUID_NESOUHLASI, kriticka = false, text = text?.let(::orez))
    }

    private fun prijato(r: EetResult.Prijato, prod: Boolean, podpisOveren: Boolean?): Vysledek {
        val pokText = orez("pok=${r.pok}")
        val ff = r.pok.endsWith("-ff", ignoreCase = true)
        val jineProstredi = r.podpis as? PodpisOdpovedi.JineProstredi
        return when {
            // krok 2: prostředí (test i -ff); s chybějícím UUID je to kritické (ke v3 1)
            r.test != !prod || ff != !prod -> Vysledek.Neplatna(
                DuvodPokusu.TEST_PRIZNAK,
                kriticka = true,
                text = pokText,
            )

            // krok 2 (docs/37 kap. 8.2, 8.3): podpis certifikátem druhého prostředí – v obou prostředích; `podpis` se
            // tu čte jen pro prostředí, o ověření rozhoduje dál jen zdroj (Z18)
            jineProstredi != null -> Vysledek.Neplatna(
                DuvodPokusu.TEST_PRIZNAK,
                kriticka = true,
                text = orez("podpis: JINE_PROSTREDI ${jineProstredi.prostrediCertifikatu} $pokText"),
            )

            // krok 3
            r.uuidZpravy == null -> Vysledek.Neplatna(DuvodPokusu.UUID_NESOUHLASI, kriticka = false, text = pokText)

            // krok 4 (docs/26 D11, docs/37 kap. 8.3): PG potvrdí i bez ověření (`podpis_overen = 0`, Q1 A)
            prod && podpisOveren != true -> Vysledek.Neplatna(
                DuvodPokusu.PODPIS_NEOVEREN,
                kriticka = false,
                text = textPodpisu(r.podpis),
            )

            else -> Vysledek.Prijato(r.pok, r.datPrij, r.test, r.varovani.take(MAX_VAROVANI), r.varovaniZkracena)
        }
    }

    /**
     * Text `PODPIS_NEOVEREN` (docs/37 kap. 8.2): `podpis: <duvod>[ <detail>]`; `Overen`, které zdroj nepřijal
     * (nesouhlas hodnot s `Prijato` nebo nevěrohodné `dat_prij`), → `podpis: NESOUHLAS`. `detail` je očištěný v `eet`.
     */
    private fun textPodpisu(p: PodpisOdpovedi): String = orez(
        when (p) {
            is PodpisOdpovedi.Neoveren -> "podpis: ${p.duvod}" + p.detail?.let { " $it" }.orEmpty()
            is PodpisOdpovedi.Overen -> "podpis: $NESOUHLAS"
            is PodpisOdpovedi.JineProstredi -> "podpis: JINE_PROSTREDI" // krok 2 ho zachytí dřív
        },
    )

    /** Text pro `Overen`, které zdroj nepřijal. */
    const val NESOUHLAS = "NESOUHLAS"

    private fun textNeplatne(r: EetResult.NeplatnaOdpoved): String = orez(r.surovyPok?.let { "pok=$it" } ?: r.popis)

    fun duvod(d: DuvodNeplatnosti): DuvodPokusu = when (d) {
        DuvodNeplatnosti.POK_NEPLATNY -> DuvodPokusu.POK_NEPLATNY
        DuvodNeplatnosti.DAT_PRIJ_NEPLATNY -> DuvodPokusu.DAT_PRIJ_NEPLATNY
        DuvodNeplatnosti.STRUKTURA -> DuvodPokusu.STRUKTURA
    }

    fun duvod(d: DuvodNedoruceni): DuvodPokusu = when (d) {
        DuvodNedoruceni.TIMEOUT -> DuvodPokusu.TIMEOUT
        DuvodNedoruceni.SIT -> DuvodPokusu.SIT
        DuvodNedoruceni.HTTP -> DuvodPokusu.HTTP
        DuvodNedoruceni.REDIRECT -> DuvodPokusu.REDIRECT
        DuvodNedoruceni.NENI_XML -> DuvodPokusu.NENI_XML
        DuvodNedoruceni.TELO_PRILIS_VELKE -> DuvodPokusu.TELO_PRILIS_VELKE
    }

    fun orez(s: String): String = if (s.length <= MAX_TEXT) s else s.take(MAX_TEXT)

    /** XSD maxOccurs varování. */
    const val MAX_VAROVANI = 10
}
