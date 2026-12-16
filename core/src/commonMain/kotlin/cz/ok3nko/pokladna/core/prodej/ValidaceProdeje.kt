package cz.ok3nko.pokladna.core.prodej

import cz.ok3nko.pokladna.core.model.Doplnek
import cz.ok3nko.pokladna.core.model.DuvodBezVazby
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.NovaPolozka

/**
 * Čistá validace vstupu prodeje (docs/25 kap. 5.1). Částky v haléřích; součiny s kontrolou přetečení
 * (bez `Math.*Exact`, bezpecak N3). Vrací položky k uložení (ořezané názvy, syntetická položka doplňku).
 */
internal object ValidaceProdeje {
    sealed interface Vysledek {
        class Ok(val polozky: List<NovaPolozka>) : Vysledek

        class Chyba(val chyba: ChybaVstupu) : Vysledek
    }

    /** Pravidla doplňku podle cesty (kap. 5.1). */
    class PravidlaDoplnku(val zaokrouhleni: Boolean, val spropitne: Boolean, val maxSpropitne: Long?)

    fun castkaOk(h: Halere): Boolean = h.hodnota in 1..MAX_CASTKA

    /**
     * @param cil součet položek + doplněk musí dát [cil] (prodej `celkem`, storno `−castka`)
     */
    @Suppress("ReturnCount") // první vada rozhoduje (počet, položka, doplněk)
    fun polozky(polozky: List<NovaPolozka>, cil: Long, doplnek: Doplnek?, pravidla: PravidlaDoplnku): Vysledek {
        if (polozky.size > MAX_POLOZEK) return Vysledek.Chyba(ChybaVstupu.PrilisPolozek)
        val ok = polozky.mapIndexed { i, p -> polozka(p) ?: return Vysledek.Chyba(ChybaVstupu.Polozka(i)) }
        val suma = ok.sumOf { it.cenaCelkem.hodnota }
        val x = doplnek?.let { castkaDoplnku(it, suma, pravidla) ?: return Vysledek.Chyba(ChybaVstupu.Doplnek) } ?: 0L
        return when {
            doplnek != null && ok.isEmpty() -> Vysledek.Chyba(ChybaVstupu.Doplnek)
            ok.isNotEmpty() && suma + x != cil -> Vysledek.Chyba(ChybaVstupu.SoucetPolozek)
            x == 0L || doplnek == null -> Vysledek.Ok(ok)
            else -> Vysledek.Ok(ok + syntetickaPolozka(doplnek, x))
        }
    }

    /** Na celé Kč, polovina od nuly – symetricky pro prodej i storno (rozhodnutí 14. 12. 2026); |x| ≤ 50 hal. */
    fun zaokrouhleni(suma: Long): Long = deleniOdNuly(suma, KC) * KC - suma

    private fun castkaDoplnku(d: Doplnek, suma: Long, p: PravidlaDoplnku): Long? = when (d) {
        Doplnek.Zaokrouhleni -> if (p.zaokrouhleni) zaokrouhleni(suma) else null

        is Doplnek.Spropitne -> d.castka.hodnota.takeIf { c ->
            p.spropitne && c in 1..MAX_CASTKA && (p.maxSpropitne == null || c <= p.maxSpropitne)
        }
    }

    private fun syntetickaPolozka(d: Doplnek, x: Long) =
        NovaPolozka(if (d is Doplnek.Spropitne) SPROPITNE else ZAOKROUHLENI, TISICIN_KUS, Halere(x), Halere(x))

    /** Položka (kap. 5.1); `null` = neplatná. Název se ořeže. */
    private fun polozka(p: NovaPolozka): NovaPolozka? {
        val nazev = p.nazev.trim()
        // U10 (docs/34): vyhrazený název doplňku nesmí zadat obsluha, syntetická položka vzniká až po validaci
        if (NazvyDoplnku.jeDoplnek(nazev)) return null
        val m = p.mnozstviTisicin
        val c = p.cenaJednotkova.hodnota
        val cc = p.cenaCelkem.hodnota
        val soucin = if (m in -MAX_MNOZSTVI..MAX_MNOZSTVI && c in -MAX_CENA..MAX_CENA) nasob(m, c) else null
        // id předvolby je kladné (AUTOINCREMENT); 0 a záporné nikdy neexistuje
        val predvolbaOk = p.predvolba == null || p.predvolba.hodnota > 0
        val platna = nazev.length in 1..MAX_NAZEV && !ValidaceTextu.obsahujeZakazany(nazev) && m != 0L &&
            cc in -MAX_CENA..MAX_CENA && soucin != null && cc == deleniOdNuly(soucin, TISICIN_KUS) && predvolbaOk
        return if (platna) p.copy(nazev = nazev) else null
    }

    /**
     * Textový popis (název položky, popis sortimentu účtenky, docs/34 kap. 9.1): ořezaný, 1–[MAX_NAZEV] znaků,
     * bez řídicích znaků, Cf, U+2028/2029 a osamocených náhradních znaků ([ValidaceTextu]); jinak `null`.
     * Vyhrazené názvy doplňku zde nevadí.
     */
    fun ocistiPopis(text: String): String? {
        val t = text.trim()
        return t.takeIf { it.length in 1..MAX_NAZEV && !ValidaceTextu.obsahujeZakazany(it) }
    }

    /**
     * Číslo původního prodeje u vratky bez vazby (docs/38 kap. 6.2) přesně jako trigger `trzba_storno`:
     * `PRODEJ_NEDOSTUPNY` = 10 číslic ASCII; `JINE_ZARIZENI` = `porad_cis` podle XSD, 1–25 znaků `[0-9a-zA-Z.,:;/#_ -]`
     * (jen ASCII). Nic se neořezává (mezera je u cizí pokladny platný znak).
     */
    fun puvodniCisloOk(duvod: DuvodBezVazby, cislo: String): Boolean = when (duvod) {
        DuvodBezVazby.PRODEJ_NEDOSTUPNY -> cislo.length == DELKA_PORAD_CIS && cislo.all { it in '0'..'9' }
        DuvodBezVazby.JINE_ZARIZENI -> cislo.length in 1..MAX_PORAD_CIS_XSD && cislo.all { znakPoradCisXsd(it) }
    }

    private fun znakPoradCisXsd(c: Char): Boolean =
        c in '0'..'9' || c in 'a'..'z' || c in 'A'..'Z' || c in ZNAKY_PORAD_CIS_XSD

    /** Součin s kontrolou přetečení; `null` = přeteklo. */
    fun nasob(a: Long, b: Long): Long? {
        if (a == 0L || b == 0L) return 0L
        val r = a * b
        val preteklo = r / b != a || (a == -1L && b == Long.MIN_VALUE) || (b == -1L && a == Long.MIN_VALUE)
        return if (preteklo) null else r
    }

    /** `x / d` zaokrouhlené na celé, polovina od nuly (d > 0). */
    fun deleniOdNuly(x: Long, d: Long): Long {
        val q = x / d
        val r = x % d
        val zbytek = if (r < 0) -r else r
        return if (zbytek * 2 >= d) q + (if (x < 0) -1 else 1) else q
    }

    const val MAX_CASTKA = 9_999_999_999L
    const val MAX_POLOZEK = 200
    const val MAX_NAZEV = 100
    const val MAX_MNOZSTVI = 99_999_000L
    const val MAX_CENA = 9_999_999_999L
    const val TISICIN_KUS = 1_000L
    const val ZAOKROUHLENI = NazvyDoplnku.ZAOKROUHLENI
    const val SPROPITNE = NazvyDoplnku.SPROPITNE
    private const val KC = 100L
    private const val DELKA_PORAD_CIS = 10
    private const val MAX_PORAD_CIS_XSD = 25

    /** Interpunkce `porad_cis` podle XSD (mimo písmena a číslice). */
    private const val ZNAKY_PORAD_CIS_XSD = ".,:;/#_ -"
}
