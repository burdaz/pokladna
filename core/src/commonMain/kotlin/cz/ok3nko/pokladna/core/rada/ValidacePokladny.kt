package cz.ok3nko.pokladna.core.rada

import cz.ok3nko.eet.format.EetValidation
import cz.ok3nko.pokladna.core.UdajePokladny
import cz.ok3nko.pokladna.core.VarovaniUdaju

/**
 * Validace údajů pokladny (docs/25 kap. 6.5) – čistá. Tvrdé chyby vracejí jen názvy polí (nikdy hodnoty EIČ);
 * chybný kontrolní součet nově zadaného EIČ je chyba pole ([eicSoucetChyba], docs/46 kap. 0), poslední cifra
 * `id_jednotky` jen varování.
 */
internal object ValidacePokladny {
    /** Názvy tvrdě neplatných polí (formát XSD a CHECK tabulky `pokladna`); prázdný seznam = v pořádku. */
    fun neplatnaPole(u: UdajePokladny): List<String> = buildList {
        if (!EetValidation.EIC.matches(u.eicPopl)) add(POLE_EIC)
        if (u.idJednotky !in ID_JEDNOTKY_MIN..ID_JEDNOTKY_MAX) add(POLE_ID_JEDNOTKY)
        if (!idPoklOk(u.idPokl)) add(POLE_ID_POKL)
        if (u.mezniDobaMs !in MEZNI_DOBA_MIN_MS..MEZNI_DOBA_MAX_MS) add(POLE_MEZNI_DOBA)
    }

    /** `id_pokl` = STRING20 z XSD (shodně s CHECK `pokladna`). */
    fun idPoklOk(idPokl: String): Boolean = EetValidation.STRING20.matches(idPokl)

    /**
     * Nově zadaný nebo změněný EIČ s chybným kontrolním součtem (docs/46 kap. 0): FS by tržby odmítla (kód 6), proto
     * jde o chybu pole, ne o varování. Výjimka: EIČ shodný s EIČ aktivního certifikátu ([shodnyCertifikat]).
     * Volat jen při zadání nebo změně EIČ a až po [neplatnaPole] (formát EIČ je ověřený).
     */
    fun eicSoucetChyba(eic: String, shodnyCertifikat: () -> Boolean): Boolean =
        !eicKontrolniSoucet(eic) && !shodnyCertifikat()

    /**
     * Varování k údajům ([idJednotky] = zda se pole kontroluje – u úpravy jen změněné pole). Volat až po
     * [neplatnaPole] (formát EIČ je ověřený).
     */
    fun varovani(u: UdajePokladny, idJednotky: Boolean = true): Set<VarovaniUdaju> = buildSet {
        if (idJednotky && !EetValidation.idJednotkyLooksAssigned(u.idJednotky)) {
            add(VarovaniUdaju.ID_JEDNOTKY_NEPRIDELENA)
        }
    }

    /**
     * Kontrolní součet EIČ (`CZ` + číslice): 8 číslic = IČO (vážený součet mod 11); 9 číslic = RČ před rokem 1954
     * (bez kontrolní číslice); 10 číslic = RČ dělitelné 11, nebo výjimka 1954–1985 (zbytek prvních 9 číslic 10
     * a poslední číslice 0). Jiný tvar → `false` (jen varování).
     */
    fun eicKontrolniSoucet(eic: String): Boolean {
        if (!EetValidation.EIC.matches(eic)) return false
        val c = eic.substring(2)
        return when (c.length) {
            DELKA_ICO -> icoOk(c)
            DELKA_RC_STARE -> true
            DELKA_RC -> rcOk(c)
            else -> false
        }
    }

    /** Kontrolní číslice IČO (mod 11); [c] musí být už ověřených 8 číslic. */
    fun icoOk(c: String): Boolean {
        val s = (0 until DELKA_ICO - 1).sumOf { i -> (c[i] - '0') * (DELKA_ICO - i) }
        val kontrolni = (MOD - s % MOD) % DESET
        return kontrolni == c[DELKA_ICO - 1] - '0'
    }

    private fun rcOk(c: String): Boolean {
        if (c.toLong() % MOD == 0L) return true
        return c.take(DELKA_RC - 1).toLong() % MOD == DESET.toLong() && c.last() == '0'
    }

    const val POLE_EIC = "eicPopl"
    const val POLE_ID_JEDNOTKY = "idJednotky"
    const val POLE_ID_POKL = "idPokl"
    const val POLE_MEZNI_DOBA = "mezniDobaMs"

    private const val ID_JEDNOTKY_MIN = 1
    private const val ID_JEDNOTKY_MAX = 999_999_999

    /** § 19 ZoET: mezní doba odezvy ≥ 2 s; horní mez shodně s CHECK `pokladna`. */
    private const val MEZNI_DOBA_MIN_MS = 2_000L
    private const val MEZNI_DOBA_MAX_MS = 20_000L
    private const val DELKA_ICO = 8
    private const val DELKA_RC_STARE = 9
    private const val DELKA_RC = 10
    private const val MOD = 11
    private const val DESET = 10
}
