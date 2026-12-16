package cz.ok3nko.pokladna.core

import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.core.db.TABULKY_FRONTY
import cz.ok3nko.pokladna.core.db.zmenyTabulek
import cz.ok3nko.pokladna.core.fronta.FrontaEet
import cz.ok3nko.pokladna.core.fronta.NastaveniFronty
import cz.ok3nko.pokladna.core.fronta.ZdrojOvereniPodpisu
import cz.ok3nko.pokladna.core.overeni.OvereniSpojeni
import cz.ok3nko.pokladna.core.overeni.OvereniSpojeniImpl
import cz.ok3nko.pokladna.core.platform.Hodiny
import cz.ok3nko.pokladna.core.platform.ParametryEet
import kotlinx.coroutines.CoroutineScope

/**
 * Služby nad `eet` pro [PokladnaCore]: fronta EET (docs/28) a test spojení ověřovací zprávou (docs/36 REQ 3) nad
 * týmž odesílačem a podpisem. Vyčleněno z [PokladnaCore] jen kvůli velikosti třídy; vzniká v jejím konstruktoru
 * na místě, kde dřív vznikaly obě služby (pořadí inicializace beze změny – používá jen dříve inicializované členy).
 */
internal class SluzbyEet(
    core: PokladnaCore,
    eet: ParametryEet,
    hodiny: Hodiny,
    n: NastaveniFronty,
    scope: CoroutineScope,
    logger: Logger?,
) {
    /**
     * Fronta EET (docs/28): zdroj ověření podpisu odpovědi povinně z [ZdrojOvereniPodpisu.zdrojOvereniPro] (v3.1, bz;
     * tripwire `BranaB2VazbaTest`); jinak jen testy přes `HakyOtevreni.fronta`.
     */
    val fronta = FrontaEet(
        prostredi = core.prostredi,
        rezim = core.rezim,
        zapis = core.zapis,
        brana = core.brana,
        db = core.db,
        zdravi = core.brana.zdravi,
        p = eet,
        hodiny = hodiny,
        hlidani = core.hlidaniCasu,
        casFs = { core.stavRady.casFs },
        zmeny = core.driver.zmenyTabulek(*TABULKY_FRONTY),
        existujiOdlozene = { core.maOdlozeneDb() },
        scope = scope,
        logger = logger,
        zdrojOvereni = n.zdrojOvereni ?: ZdrojOvereniPodpisu.zdrojOvereniPro(core.prostredi),
        n = n,
    )

    /**
     * Test spojení ověřovací zprávou (docs/36 REQ 3): bez čísla, tržby a pokusu; v PRODUKCI do fáze 5 `Zavreno`
     * bez volání `eet`. Podpis sdílí procesní serializaci s frontou ([NastaveniFronty.podpis]).
     */
    val overeni: OvereniSpojeni = OvereniSpojeniImpl(
        prostredi = core.prostredi,
        zapis = core.zapis,
        brana = core.brana,
        db = core.db,
        p = eet,
        zdrojOdesilace = { fronta.odesilacProOvereni() },
        podpis = n.podpis,
        ted = core.ted,
        casFs = { core.stavRady.casFs },
        realnyCas = n.realnyCas,
        uuid = n.uuid,
        logger = logger,
    )
}
