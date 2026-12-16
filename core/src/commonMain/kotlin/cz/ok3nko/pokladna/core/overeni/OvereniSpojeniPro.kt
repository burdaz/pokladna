package cz.ok3nko.pokladna.core.overeni

import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.fronta.NastaveniFronty
import cz.ok3nko.pokladna.core.platform.ParametryEet

/**
 * Sestavení [OvereniSpojeni] pro [PokladnaCore] (docs/36 REQ 3): odesílač z fronty ([PokladnaCore.frontaImpl], tentýž
 * jako pro tržby, B-2 ve všech vrstvách), podpis se serializuje s frontou ([NastaveniFronty.podpis]). Vyčleněno
 * z [PokladnaCore] kvůli velikosti třídy; volá se po vzniku fronty.
 */
internal fun overeniSpojeniPro(
    core: PokladnaCore,
    eet: ParametryEet,
    n: NastaveniFronty,
    logger: Logger?,
): OvereniSpojeni = OvereniSpojeniImpl(
    prostredi = core.prostredi,
    zapis = core.zapis,
    brana = core.brana,
    db = core.db,
    p = eet,
    zdrojOdesilace = { core.frontaImpl.odesilacProOvereni() },
    podpis = n.podpis,
    ted = core.ted,
    casFs = { core.stavRady.casFs },
    realnyCas = n.realnyCas,
    uuid = n.uuid,
    logger = logger,
)
