package cz.ok3nko.pokladna.jadro

import cz.ok3nko.pokladna.core.Neuplnost
import cz.ok3nko.pokladna.core.OdpovediOnboardingu
import cz.ok3nko.pokladna.core.OdpovediVolby
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.PotvrzeniZarizeni
import cz.ok3nko.pokladna.core.RozhodnutiZarizeni
import cz.ok3nko.pokladna.core.RucniVylouceni
import cz.ok3nko.pokladna.core.UdajePokladny
import cz.ok3nko.pokladna.core.VarovaniUdaju
import cz.ok3nko.pokladna.core.VolbaZVysledek
import cz.ok3nko.pokladna.core.VyloucenaZ
import cz.ok3nko.pokladna.core.ZmenaZVysledek
import kotlin.random.Random

/**
 * UI kopie `VolbaZVysledek.Volba` (docs/36 kap. 2.5). Originál má interní konstruktor, a tak se nedá vyrobit v testech
 * `shared`; [core] drží původní objekt (token) jen pro [JadroCore]. Žádná logika navíc: [volnaZ] a [neuplnost] jsou
 * hodnoty z `core`, [navrhZ] opakuje jeho definici (jen úplná volba, náhodně z volných Z).
 */
class VolbaZ(
    val vyloucena: List<VyloucenaZ>,
    val neuplnost: List<Neuplnost>,
    val volnaZ: List<Int>,
    internal val core: VolbaZVysledek.Volba? = null,
) {
    val uplne: Boolean get() = neuplnost.isEmpty()

    /** `null` = nic volného nebo neúplná volba (Z se jako výchozí nenabídne, [K3 A]). */
    fun navrhZ(nahoda: Random = Random.Default): Int? = if (uplne) volnaZ.randomOrNull(nahoda) else null

    override fun toString() = "VolbaZ(vyloučeno=${vyloucena.size}, neúplnost=${neuplnost.size}, volná=$volnaZ)"
}

/**
 * Výřez `PokladnaCore` pro volbu Z a klon (docs/36 kap. 2.5): jen předání volání, žádná logika. [nactiVolbuZ] bere
 * rozhodnutí z `core` sama (`rozhodnutiZarizeni.value`): při jeho trvání `nactiVolbuZ(r, rucne)`, jinak bez rozhodnutí.
 */
interface ZarizeniPristup {
    /** `null` = `VolbaZVysledek.Neaktualni` (rozhodnutí už neplatí, PLAYGROUND). */
    suspend fun nactiVolbuZ(rucne: RucniVylouceni): VolbaZ?

    /** První konfigurace PRODUKCE (`volba` z [nactiVolbuZ]); `Chyba` při cizí volbě. */
    suspend fun zalozPokladnu(
        volba: VolbaZ,
        udaje: UdajePokladny,
        z: Int,
        onboarding: OdpovediOnboardingu,
        potvrzenaVarovani: Set<VarovaniUdaju>,
    ): ZmenaZVysledek

    suspend fun zvolZ(volba: VolbaZ, z: Int, idPokl: String, odpovedi: OdpovediVolby): ZmenaZVysledek

    /** „Tentýž telefon, data nebyla přenesena“ (jen `puvodniTelefonPovolen`; potvrzovací dialog bez PINu). */
    suspend fun potvrdPuvodniTelefon(r: RozhodnutiZarizeni): PotvrzeniZarizeni
}

internal class ZarizeniCore(private val core: PokladnaCore) : ZarizeniPristup {
    override suspend fun nactiVolbuZ(rucne: RucniVylouceni): VolbaZ? {
        val r = core.rozhodnutiZarizeni.value
        val v = if (r != null) core.nactiVolbuZ(r, rucne) else core.nactiVolbuZ(rucne)
        return (v as? VolbaZVysledek.Volba)?.let { VolbaZ(it.vyloucena, it.neuplnost, it.volnaZ, it) }
    }

    override suspend fun zalozPokladnu(
        volba: VolbaZ,
        udaje: UdajePokladny,
        z: Int,
        onboarding: OdpovediOnboardingu,
        potvrzenaVarovani: Set<VarovaniUdaju>,
    ): ZmenaZVysledek {
        val c = volba.core ?: return ZmenaZVysledek.Chyba(CIZI_VOLBA)
        return core.konfigurace.zalozPokladnu(c, udaje, z, onboarding, potvrzenaVarovani)
    }

    override suspend fun zvolZ(volba: VolbaZ, z: Int, idPokl: String, odpovedi: OdpovediVolby): ZmenaZVysledek {
        val c = volba.core ?: return ZmenaZVysledek.Chyba(CIZI_VOLBA)
        return core.zvolZ(c, z, idPokl, odpovedi)
    }

    override suspend fun potvrdPuvodniTelefon(r: RozhodnutiZarizeni): PotvrzeniZarizeni = core.potvrdPuvodniTelefon(r)

    private companion object {
        const val CIZI_VOLBA = "CiziVolba"
    }
}
