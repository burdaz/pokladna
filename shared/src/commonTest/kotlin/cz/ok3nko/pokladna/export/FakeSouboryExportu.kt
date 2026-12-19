package cz.ok3nko.pokladna.export

/** Umístění pro testy toku: `PlatformFile` se v nich nesmí načíst (viz [VybraneUmisteni]). */
object TestoveUmisteni : VybraneUmisteni

/** Fake `SouboryExportu`: řízené výsledky, záznam volání a zápisů. */
class FakeSouboryExportu : SouboryExportu {
    var zapisVysledek: VysledekSouboru = VysledekSouboru.Ok()
    var zapisVyjimka: Throwable? = null

    /** Je-li nastaveno, `zapis` čeká (běží „Zapisuje“). */
    var branaZapis: kotlinx.coroutines.CompletableDeferred<Unit>? = null

    /** Řízené čtení; výchozí = vrátí naposledy zapsané bajty. */
    var cteni: (suspend (limit: Int) -> CteniSouboru)? = null
    var kopieVysledek: VysledekSouboru? = null

    val zapsane = mutableListOf<ByteArray>()
    val kopie = mutableListOf<Pair<String, Int>>()
    var pocetZapisu = 0
    var pocetPrecti = 0
    var pocetUklid = 0
    var poslednLimit: Int? = null

    override suspend fun zapis(cil: VybraneUmisteni, bajty: ByteArray): VysledekSouboru {
        pocetZapisu++
        branaZapis?.await()
        zapisVyjimka?.let { throw it }
        if (zapisVysledek is VysledekSouboru.Ok) zapsane += bajty
        return zapisVysledek
    }

    override suspend fun precti(zdroj: VybraneUmisteni, limit: Int): CteniSouboru {
        pocetPrecti++
        poslednLimit = limit
        return cteni?.invoke(limit) ?: CteniSouboru.Ok(zapsane.last())
    }

    override suspend fun kopieProSdileni(nazev: String, bajty: ByteArray): VysledekSouboru {
        kopie += nazev to bajty.size
        return kopieVysledek ?: VysledekSouboru.Ok("/cache/export-csv/$nazev")
    }

    override suspend fun uklid() {
        pocetUklid++
    }
}
