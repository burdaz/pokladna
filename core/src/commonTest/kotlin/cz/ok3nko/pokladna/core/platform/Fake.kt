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

/** Programovatelný trezor (docs/22 kap. 11): vrací nastavené hodnoty, počítá čtení i zápisy. */
internal class FakeTrezor(
    var znacka: Trezor<String> = Trezor.Chybi,
    var zapisUspeje: Boolean = true,
) : ZarizeniTrezor {
    var cteni = 0
    val zapisy = mutableListOf<Pair<EetEnvironment, String>>()

    override fun znackaInstalace(prostredi: EetEnvironment): Trezor<String> {
        cteni++
        return znacka
    }

    override fun ulozZnackuInstalace(prostredi: EetEnvironment, uuid: String): Boolean {
        zapisy += prostredi to uuid
        if (zapisUspeje) znacka = Trezor.Nalezeno(uuid)
        return zapisUspeje
    }
}
