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
 * `shared`; [core] drží původní objekt (token) jen pro [ZarizeniCore]. Žádná logika navíc: [volnaZ] a [neuplnost] jsou
 * hodnoty z `core`, [navrhZ] u skutečné volby deleguje na `core.navrhZ`.
 */
class VolbaZ(
    val vyloucena: List<VyloucenaZ>,
    val neuplnost: List<Neuplnost>,
    val volnaZ: List<Int>,
    internal val core: VolbaZVysledek.Volba? = null,
) {
    val uplne: Boolean get() = neuplnost.isEmpty()

    /** iPhone v PRODUKCI (docs/54 R-Z1): UI vysvětlí zálohu telefonu a nabídne zadání dřívějších čísel. */
    val trezorMuzeBytStary: Boolean get() = Neuplnost.TrezorMuzeBytStary in neuplnost

    /** Neúplnost i z jiného důvodu než [trezorMuzeBytStary] (odložená DB, trezor, hodiny). */
    val neuplnaJinak: Boolean get() = neuplnost.any { it != Neuplnost.TrezorMuzeBytStary }

    /** `null` = nic volného nebo neúplná volba (Z se jako výchozí nenabídne, [K3 A]). */
    fun navrhZ(nahoda: Random = Random.Default): Int? =
        core?.navrhZ(nahoda) ?: if (core == null && uplne) volnaZ.randomOrNull(nahoda) else null

    override fun toString() = "VolbaZ(vyloučeno=${vyloucena.size}, neúplnost=${neuplnost.size}, volná=$volnaZ)"
}

/**
 * Výřez `PokladnaCore` pro volbu Z a klon (docs/36 kap. 2.5): jen předání volání, žádná logika. Rozhodnutí [r] se
 * předává výslovně (`null` = volba bez rozhodnutí: onboarding, změna Z v nastavení).
 */
interface ZarizeniPristup {
    /** `null` = `VolbaZVysledek.Neaktualni` (rozhodnutí už neplatí, PLAYGROUND). */
    suspend fun nactiVolbuZ(r: RozhodnutiZarizeni?, rucne: RucniVylouceni): VolbaZ?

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

    /**
     * „Zkusit zapsat značku“ (`core.zkusZapsatZnacku`): idempotentní, nevyhazuje; `false` neříká proč (trvá rozhodnutí,
     * trezor, zavřená DB) – důvody ukazují `rozhodnutiZarizeni` a `upozorneni`.
     */
    suspend fun zkusZapsatZnacku(): Boolean
}

/** Adaptér nad operacemi `core` jako funkce (test adaptéru bez `PokladnaCore`, které nejde vyrobit). */
internal class ZarizeniCore(
    private val nacti: suspend (RozhodnutiZarizeni?, RucniVylouceni) -> VolbaZVysledek,
    private val zaloz: suspend (VolbaZVysledek.Volba, UdajePokladny, Int, OdpovediOnboardingu, Set<VarovaniUdaju>) ->
    ZmenaZVysledek,
    private val zvol: suspend (VolbaZVysledek.Volba, Int, String, OdpovediVolby) -> ZmenaZVysledek,
    private val potvrd: suspend (RozhodnutiZarizeni) -> PotvrzeniZarizeni,
    private val znacka: suspend () -> Boolean,
) : ZarizeniPristup {
    constructor(core: PokladnaCore) : this(
        nacti = { r, rucne -> if (r != null) core.nactiVolbuZ(r, rucne) else core.nactiVolbuZ(rucne) },
        zaloz = { v, udaje, z, o, p -> core.konfigurace.zalozPokladnu(v, udaje, z, o, p) },
        zvol = { v, z, idPokl, o -> core.zvolZ(v, z, idPokl, o) },
        potvrd = { r -> core.potvrdPuvodniTelefon(r) },
        znacka = { core.zkusZapsatZnacku() },
    )

    override suspend fun nactiVolbuZ(r: RozhodnutiZarizeni?, rucne: RucniVylouceni): VolbaZ? =
        (nacti(r, rucne) as? VolbaZVysledek.Volba)?.let { VolbaZ(it.vyloucena, it.neuplnost, it.volnaZ, it) }

    override suspend fun zalozPokladnu(
        volba: VolbaZ,
        udaje: UdajePokladny,
        z: Int,
        onboarding: OdpovediOnboardingu,
        potvrzenaVarovani: Set<VarovaniUdaju>,
    ): ZmenaZVysledek {
        val c = volba.core ?: return ZmenaZVysledek.Chyba(CIZI_VOLBA)
        return zaloz(c, udaje, z, onboarding, potvrzenaVarovani)
    }

    override suspend fun zvolZ(volba: VolbaZ, z: Int, idPokl: String, odpovedi: OdpovediVolby): ZmenaZVysledek {
        val c = volba.core ?: return ZmenaZVysledek.Chyba(CIZI_VOLBA)
        return zvol(c, z, idPokl, odpovedi)
    }

    override suspend fun potvrdPuvodniTelefon(r: RozhodnutiZarizeni): PotvrzeniZarizeni = potvrd(r)

    override suspend fun zkusZapsatZnacku(): Boolean = znacka()

    internal companion object {
        const val CIZI_VOLBA = "CiziVolba"
    }
}
