package cz.ok3nko.pokladna.prostredi

/**
 * Testovací zkratka: hlavní proces, instalace jako na Androidu. Produkční [VstupyPojistky] má
 * [VstupyPojistky.druhProcesu] i [VstupyPojistky.instalace] povinné a bez výchozí hodnoty; jinou instalaci
 * testy předávají konstruktoru výslovně.
 */
internal fun VstupyPojistky(
    ladiciBinarka: Boolean?,
    idAplikace: String?,
    chybaCteni: String? = null,
    druhProcesu: DruhProcesu = DruhProcesu.HLAVNI,
) = VstupyPojistky(ladiciBinarka, idAplikace, chybaCteni, druhProcesu, InstalaceIos.NEPOUZIVA_SE)
