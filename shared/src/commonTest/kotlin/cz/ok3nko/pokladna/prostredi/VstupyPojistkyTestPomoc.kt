package cz.ok3nko.pokladna.prostredi

/**
 * Testovací zkratka: hlavní proces. Produkční [VstupyPojistky] má [VstupyPojistky.druhProcesu] povinný a bez výchozí
 * hodnoty; testy hlavního procesu ho tu doplní, ostatní druhy předávají konstruktoru výslovně.
 */
internal fun VstupyPojistky(ladiciBinarka: Boolean?, idAplikace: String?, chybaCteni: String? = null) =
    VstupyPojistky(ladiciBinarka, idAplikace, chybaCteni, DruhProcesu.HLAVNI)
