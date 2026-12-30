package cz.ok3nko.pokladna.prostredi

/**
 * Testovací zkratka: hlavní proces, instalace a zkouška jako na Androidu. Produkční [VstupyPojistky] má
 * [VstupyPojistky.druhProcesu], [VstupyPojistky.instalace] i [VstupyPojistky.zkouskaVGrafu] povinné a bez výchozí
 * hodnoty; jiné hodnoty testy předávají konstruktoru výslovně.
 */
internal fun VstupyPojistky(
    ladiciBinarka: Boolean?,
    idAplikace: String?,
    chybaCteni: String? = null,
    druhProcesu: DruhProcesu = DruhProcesu.HLAVNI,
) = VstupyPojistky(
    ladiciBinarka,
    idAplikace,
    chybaCteni,
    druhProcesu,
    InstalaceIos.NEPOUZIVA_SE,
    zkouskaVGrafu = false,
)
