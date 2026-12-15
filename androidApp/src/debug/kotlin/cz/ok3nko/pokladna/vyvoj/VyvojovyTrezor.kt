package cz.ok3nko.pokladna.vyvoj

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.platform.KOD_VYJIMKA_TREZORU
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.platform.ZarizeniTrezor
import cz.ok3nko.pokladna.prostredi.OvereneProstredi
import java.security.KeyStore

/**
 * VÝVOJOVÁ náhrada [ZarizeniTrezor] (docs/32 kap. 8a.2): jen v debug sestavení, vše v paměti (po restartu procesu
 * zmizí → nová instalace). Jen PLAYGROUND – [require] hodí při jakémkoli jiném prostředí (Koin ji obalí do
 * `InstanceCreationException` a relace skončí v `Chyba(BezPlatformy)`). Stav řady se nepodporuje.
 * Existence aliasu se ptá skutečného AndroidKeyStore (klíče certifikátu playgroundu tam importuje `core`).
 */
class VyvojovyTrezor internal constructor(prostredi: EetEnvironment) : ZarizeniTrezor {

    constructor(overene: OvereneProstredi) : this(overene.prostredi)

    init {
        require(prostredi == EetEnvironment.PLAYGROUND) { "VyvojovyTrezor je jen pro PLAYGROUND" }
    }

    private val znacky = HashMap<EetEnvironment, String>()
    private val casyFs = HashMap<EetEnvironment, Long>()

    override val podporujeStavRady: Boolean = false

    @Synchronized
    override fun znackaInstalace(prostredi: EetEnvironment): Trezor<String> =
        znacky[prostredi]?.let { Trezor.Nalezeno(it) } ?: Trezor.Chybi

    @Synchronized
    override fun ulozZnackuInstalace(prostredi: EetEnvironment, uuid: String): Boolean {
        znacky[prostredi] = uuid
        return true
    }

    override fun stavyRady(prostredi: EetEnvironment): Trezor<List<StavRady>> = Trezor.Nalezeno(emptyList())

    override fun ulozStavRady(prostredi: EetEnvironment, stav: StavRady): Boolean = false

    @Synchronized
    override fun casFs(prostredi: EetEnvironment): Trezor<Long> =
        casyFs[prostredi]?.let { Trezor.Nalezeno(it) } ?: Trezor.Chybi

    @Synchronized
    override fun ulozCasFs(prostredi: EetEnvironment, cas: Long): Boolean {
        if (cas !in ROZSAH_CASU) return false
        casyFs[prostredi] = maxOf(cas, casyFs[prostredi] ?: cas)
        return true
    }

    override fun existujeAlias(alias: String, instalace: String): Trezor<Boolean> = try {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        Trezor.Nalezeno(ks.containsAlias(alias))
    } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
        Trezor.Nedostupny(KOD_VYJIMKA_TREZORU)
    }

    private companion object {
        /** 1. 1. 2026 – 1. 1. 2100 v epoch sekundách (core: roky 2026–2099). */
        val ROZSAH_CASU = 1_767_225_600L until 4_102_444_800L
    }
}
