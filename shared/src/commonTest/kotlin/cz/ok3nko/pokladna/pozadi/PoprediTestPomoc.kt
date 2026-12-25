package cz.ok3nko.pokladna.pozadi

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.prostredi.PovolenaDb
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlin.time.Duration

/** Záznam volání falešného [PlanovacPozadi]. */
internal class ZaznamPozadi : PlanovacPozadi {
    val naplanovano = mutableListOf<Pair<EetEnvironment, Duration>>()
    val vyzvy = mutableListOf<Pair<EetEnvironment, Boolean>>()
    var vyhazovat = false

    override fun naplanuj(p: EetEnvironment, nejdrive: Duration) {
        naplanovano += p to nejdrive
        if (vyhazovat) throw IllegalStateException("pozadi")
    }

    override fun naplanujUpozorneni(p: EetEnvironment, casS: Long) {
        if (vyhazovat) throw IllegalStateException("pozadi")
    }

    override fun zrusUpozorneni(p: EetEnvironment) {
        if (vyhazovat) throw IllegalStateException("pozadi")
    }

    override fun vyzvaAktualizace(p: EetEnvironment, plati: Boolean) {
        if (vyhazovat) throw IllegalStateException("pozadi")
        vyzvy += p to plati
    }

    override fun poStartu(povolene: Set<PovolenaDb>) = Unit

    override fun poObnoveSite(p: EetEnvironment) = Unit
}

/** Sestava [PlanovacPopredi] nad virtuálním časem; záznam spuštění s časem v ms. */
@OptIn(ExperimentalCoroutinesApi::class)
internal class PoprediPomoc(scheduler: TestCoroutineScheduler, scope: CoroutineScope) {
    val stav = MutableStateFlow(Popredi(viditelne = false, odemceno = false))
    val pozadi = ZaznamPozadi()
    val spusteni = mutableListOf<Triple<Long, EetEnvironment, Spoustec>>()
    val prvni = mutableListOf<Long>()
    val navraty = mutableListOf<Pair<Long, Boolean>>()
    var cekajici: Boolean = false

    val planovac = PlanovacPopredi(
        scope = scope,
        stavPopredi = stav,
        monoMs = { scheduler.currentTime },
        spust = { p, s -> spusteni += Triple(scheduler.currentTime, p, s) },
        cekajici = { cekajici },
        prvniPopredi = { prvni += scheduler.currentTime },
        poNavratu = { navraty += scheduler.currentTime to it },
        prostredi = setOf(PG),
        pozadi = pozadi,
        dispatcher = StandardTestDispatcher(scheduler),
    )

    companion object {
        val PG = EetEnvironment.PLAYGROUND
    }
}
