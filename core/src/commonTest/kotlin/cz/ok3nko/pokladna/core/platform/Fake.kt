package cz.ok3nko.pokladna.core.platform

import cz.ok3nko.eet.api.EetEnvironment

/** Hodiny pro testy: [ted] nastavitelné, monotónní čas roste s [posun]. */
internal class FakeHodiny(var cas: Long = 1_800_000_000L) : Hodiny {
    var monotonic = 0L
    override fun ted(): Long = cas
    override fun monotonicMs(): Long = monotonic
    fun posun(sekund: Long) {
        cas += sekund
        monotonic += sekund * 1000
    }
}

/**
 * Programovatelný trezor (docs/22 kap. 11, docs/24 kap. 10): vrací nastavené hodnoty, počítá čtení
 * i zápisy a plní smlouvu [ZarizeniTrezor] (`FakeTrezorKontraktTest`).
 *
 * - [znacka] = značka pro prostředí bez vlastního zápisu; nastavení zahodí zapsané značky;
 * - [znackaJakoDb] = režim „značka = instalace DB“ pro testy 2b: [znackaInstalace] vrátí
 *   `Nalezeno(instalaceDb())`, je-li známá (jinak [znacka]);
 * - [hazet] = názvy metod, které vyhodí výjimku (se zprávou obsahující [tajemstvi] – test logů).
 */
internal class FakeTrezor(
    znacka: Trezor<String> = Trezor.Chybi,
    var zapisUspeje: Boolean = true,
    var podpora: Boolean = true,
) : ZarizeniTrezor {
    var znacka: Trezor<String> = znacka
        set(v) {
            field = v
            zapsane.clear()
        }
    private val zapsane = mutableMapOf<EetEnvironment, Trezor<String>>()

    var znackaJakoDb: Boolean = false
    var instalaceDb: () -> String? = { null }

    /** Stavy řady podle prostředí v pořadí prvního zápisu. */
    val stavy = mutableMapOf<EetEnvironment, MutableList<StavRady>>()

    /** Přepíše výsledek [stavyRady] (např. `Nedostupny`). */
    var stavyVysledek: Trezor<List<StavRady>>? = null

    /** Alias → výsledek [existujeAlias]; neznámý alias = `Nalezeno(false)`. */
    val aliasy = mutableMapOf<String, Trezor<Boolean>>()
    var hazet: Set<String> = emptySet()
    var tajemstvi: String = "/tajna/cesta"
    override var prechodneKody: Set<Int> = emptySet()

    var cteniZnacky = 0
    var zapisyZnacky = 0
    var cteniStavu = 0
    var zapisyStavu = 0
    var dotazyAlias = 0
    val zapisy = mutableListOf<Pair<EetEnvironment, String>>()

    /** Před vrácením značky (souběh mezi detekcí a potvrzením). */
    var priCteniZnacky: (() -> Unit)? = null

    /** Při zápisu značky (pořadí audit → trezor). */
    var priZapisuZnacky: (() -> Unit)? = null

    private fun hod(metoda: String) {
        if (metoda in hazet) throw IllegalStateException("Trezor $metoda: $tajemstvi")
    }

    override fun znackaInstalace(prostredi: EetEnvironment): Trezor<String> {
        cteniZnacky++
        priCteniZnacky?.invoke()
        hod("znackaInstalace")
        zapsane[prostredi]?.let { return it }
        if (znackaJakoDb) instalaceDb()?.let { return Trezor.Nalezeno(it) }
        return znacka
    }

    override fun ulozZnackuInstalace(prostredi: EetEnvironment, uuid: String): Boolean {
        zapisyZnacky++
        zapisy += prostredi to uuid
        priZapisuZnacky?.invoke()
        hod("ulozZnackuInstalace")
        if (zapisUspeje) zapsane[prostredi] = Trezor.Nalezeno(uuid)
        return zapisUspeje
    }

    override val podporujeStavRady: Boolean get() = podpora

    override fun stavyRady(prostredi: EetEnvironment): Trezor<List<StavRady>> {
        cteniStavu++
        hod("stavyRady")
        if (!podpora) return Trezor.Nalezeno(emptyList())
        stavyVysledek?.let { return it }
        return Trezor.Nalezeno(stavy[prostredi].orEmpty().toList())
    }

    override fun ulozStavRady(prostredi: EetEnvironment, stav: StavRady): Boolean {
        zapisyStavu++
        hod("ulozStavRady")
        if (!podpora) return false
        val l = stavy.getOrPut(prostredi) { mutableListOf() }
        val i = l.indexOfFirst { it.rok == stav.rok && it.z == stav.z }
        if (i >= 0) {
            if (stav.posledni > l[i].posledni) l[i] = stav // nikdy nesníží, pořadí prvního zápisu zůstane
        } else {
            l += stav
            while (l.size > ZarizeniTrezor.MAX_STAVU_RADY) l.removeAt(0) // odpadne nejdříve založená
        }
        return true
    }

    override fun existujeAlias(alias: String, instalace: String): Trezor<Boolean> {
        dotazyAlias++
        hod("existujeAlias")
        return aliasy[alias] ?: Trezor.Nalezeno(false)
    }
}
