package cz.ok3nko.pokladna.core.platform

import cz.ok3nko.eet.api.EetEnvironment

/**
 * Náhrada trezoru na iOS do fáze „iOS release“ (docs/32 kap. 3.7): PRODUKCE prodej `TREZOR_BEZ_PODPORY`
 * ([podporujeStavRady] = `false`), PRODUKCE se neotevře ([produkcni] = `false`). Paměťový trezor se nepoužije –
 * umožnil by produkci bez perzistence.
 */
internal object NepodporovanyTrezor : ZarizeniTrezor {
    override val podporujeStavRady = false
    override val produkcni = false

    /** ≠ −25308 → otevření pokračuje. */
    override fun znackaInstalace(prostredi: EetEnvironment): Trezor<String> = Trezor.Nedostupny(KOD_TREZOR_NEPODPOROVAN)

    /** PG: ignoruje se (docs/24 kap. 9). */
    override fun ulozZnackuInstalace(prostredi: EetEnvironment, uuid: String) = false

    override fun stavyRady(prostredi: EetEnvironment): Trezor<List<StavRady>> = Trezor.Nalezeno(emptyList())

    override fun ulozStavRady(prostredi: EetEnvironment, stav: StavRady) = false

    override fun casFs(prostredi: EetEnvironment): Trezor<Long> = Trezor.Nedostupny(KOD_TREZOR_NEPODPOROVAN)

    override fun ulozCasFs(prostredi: EetEnvironment, cas: Long) = false

    override fun existujeAlias(alias: String, instalace: String): Trezor<Boolean> =
        Trezor.Nedostupny(KOD_TREZOR_NEPODPOROVAN)
}

/** Trezor iOS pro `shared` (do „iOS release“ náhrada [NepodporovanyTrezor]; PRODUKCE se s ním neotevře). */
fun zarizeniTrezor(): ZarizeniTrezor = NepodporovanyTrezor
