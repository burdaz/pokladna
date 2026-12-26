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
        if (pripravaVysledek != null) udalosti += "zapis"
        branaZapis?.await()
        zapisVyjimka?.let { throw it }
        if (zapisVysledek is VysledekSouboru.Ok) zapsane += bajty
        return zapisVysledek
    }

    override suspend fun precti(zdroj: VybraneUmisteni, limit: Int): CteniSouboru {
        pocetPrecti++
        if (pripravaVysledek != null) udalosti += "precti"
        poslednLimit = limit
        return cteni?.invoke(limit) ?: CteniSouboru.Ok(zapsane.last())
    }

    /** Je-li nastaveno, `pripravUlozeni` (iOS kopie před výběrem) se zaznamenává; jinak výchozí no-op (Android). */
    var pripravaVysledek: VysledekSouboru? = null
    var uvolneniVysledek: Boolean = true
    var pripravaVyjimka: Throwable? = null
    var uvolneniVyjimka: Throwable? = null

    /** Pořadí volání `priprav:<název>`, `uvolni:<název>`, `zapis`, `precti` (jen když je [pripravaVysledek]). */
    val udalosti = mutableListOf<String>()

    override suspend fun pripravUlozeni(nazev: String, bajty: ByteArray): VysledekSouboru {
        val v = pripravaVysledek ?: return super.pripravUlozeni(nazev, bajty)
        udalosti += "priprav:$nazev:${bajty.size}"
        pripravaVyjimka?.let { throw it }
        return v
    }

    override suspend fun uvolniUlozeni(nazev: String): Boolean {
        if (pripravaVysledek == null) return super.uvolniUlozeni(nazev)
        udalosti += "uvolni:$nazev"
        uvolneniVyjimka?.let { throw it }
        return uvolneniVysledek
    }

    override suspend fun kopieProSdileni(nazev: String, bajty: ByteArray): VysledekSouboru {
        kopie += nazev to bajty.size
        return kopieVysledek ?: VysledekSouboru.Ok("/cache/export-csv/$nazev")
    }

    override suspend fun uklid() {
        pocetUklid++
    }
}
