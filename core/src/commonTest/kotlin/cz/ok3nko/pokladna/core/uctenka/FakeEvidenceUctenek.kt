package cz.ok3nko.pokladna.core.uctenka

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.StavEet
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.TypTrzby

/** Fake portu [EvidenceUctenek] v paměti; je zároveň přípravou kontraktu ([PripravaUctenek]). */
internal class FakeEvidenceUctenek :
    EvidenceUctenek,
    PripravaUctenek {
    private class Zaznam(val kanal: KanalUctenky, val popis: String?)

    private class Trzba(
        val id: TrzbaId,
        val polozky: List<PolozkaUctenky>,
        var celkem: Long,
        var hotove: Long,
        val nahrazuje: TrzbaId?,
        var pok: String? = null,
        var vsPlatby: String? = null,
        val typ: TypTrzby = TypTrzby.PRODEJ,
        val puvodniPoradCis: String? = null,
        val prostredi: EetEnvironment = EetEnvironment.PRODUKCE,
        /** Údaje EET se při vzniku tržby uloží k ní: pozdější změna konfigurace je nemění. */
        val eicPopl: String,
        val idJednotky: Int,
        val idPokl: String,
    )

    private class Konfigurace(var eicPopl: String, var idJednotky: Int, var idPokl: String)

    private val trzby = LinkedHashMap<Long, Trzba>()
    private val zaznamy = HashMap<Long, MutableList<Zaznam>>() // klíč = kořen řetězce
    private val soubeh = HashSet<Long>()
    private var dalsiId = 1L
    private var prodejce: ProdejceUctenky? = ProdejceUctenky(JMENO_PRODEJCE, "12345678", "Medová 1", null, null)
    private val konfigurace = Konfigurace("CZ12345678", 181, "MOBIL-K7M3")

    /** Selhání zápisu / čtení (nouzové vydání v [UctenkyServiceTest]). */
    var zapis: VysledekUctenky<Nothing>? = null
    var cteni: VysledekUctenky<Nothing>? = null
    var cteniVyhodi: Exception? = null
    var pocetNacteni = 0
    var pocetZapisu = 0

    override val evidence: EvidenceUctenek get() = this

    private fun koren(t: Trzba): Trzba = t.nahrazuje?.let { n -> trzby[n.hodnota]?.let(::koren) } ?: t

    private fun posledni(koren: Trzba): Trzba {
        var t = koren
        while (true) t = trzby.values.firstOrNull { it.nahrazuje == t.id } ?: return t
    }

    @Suppress("ReturnCount") // sled kontrol jako v portu
    override suspend fun zaznamenejVydani(
        trzba: TrzbaId,
        kanal: KanalUctenky,
        cas: Long,
        popis: String?,
    ): VysledekUctenky<Vydani> {
        pocetZapisu++
        zapis?.let { return it }
        val t = trzby[trzba.hodnota] ?: return VysledekUctenky.TrzbaNeexistuje
        val koren = koren(t)
        if (prodejce == null) return VysledekUctenky.ProdejceNenastaven
        val seznam = zaznamy.getOrPut(koren.id.hodnota) { mutableListOf() }
        val pouzityPopis = when {
            // popis u tržby s položkami se ignoruje
            koren.polozky.isNotEmpty() -> null

            seznam.isEmpty() -> popis

            else -> seznam.first().popis
        }
        if (seznam.size >= MAX_PORADI) return VysledekUctenky.LimitVydani
        if (koren.polozky.isEmpty() && pouzityPopis == null) return VysledekUctenky.ChybiPopis
        if (soubeh.remove(koren.id.hodnota)) return VysledekUctenky.Soubeh
        val vydani = sestav(koren, seznam, pouzityPopis)
        seznam += Zaznam(kanal, pouzityPopis.takeIf { seznam.isEmpty() })
        return VysledekUctenky.Ok(vydani)
    }

    @Suppress("ReturnCount")
    override suspend fun nacti(trzba: TrzbaId): VysledekUctenky<Vydani> {
        pocetNacteni++
        cteniVyhodi?.let { throw it }
        cteni?.let { return it }
        val t = trzby[trzba.hodnota] ?: return VysledekUctenky.TrzbaNeexistuje
        val koren = koren(t)
        if (prodejce == null) return VysledekUctenky.ProdejceNenastaven
        val seznam = zaznamy[koren.id.hodnota].orEmpty()
        return VysledekUctenky.Ok(sestav(koren, seznam, seznam.firstOrNull()?.popis))
    }

    private fun sestav(koren: Trzba, seznam: List<Zaznam>, popis: String?): Vydani {
        val posledni = posledni(koren)
        val doklad = DokladUctenky(
            trzbaId = koren.id,
            typ = koren.typ,
            prostredi = koren.prostredi,
            poradCis = "27100000" + koren.id.hodnota.toString().padStart(2, '0'),
            datTrzby = 1_799_332_320,
            celkem = Halere(koren.celkem),
            hotove = Halere(koren.hotove),
            qr = Halere(koren.celkem - koren.hotove),
            eicPopl = koren.eicPopl,
            idJednotky = koren.idJednotky,
            idPokl = koren.idPokl,
            stavEet = if (posledni.pok != null) StavEet.POTVRZENA else StavEet.CEKA,
            pok = posledni.pok,
            puvodniPoradCis = koren.puvodniPoradCis,
            vsPlatby = koren.vsPlatby,
        )
        val prodejce = checkNotNull(prodejce)
        return Vydani(
            poradi = seznam.size + 1,
            jeKopie = seznam.any { it.kanal.zakladaKopii },
            doklad = doklad,
            polozky = koren.polozky,
            prodejce = prodejce,
            popisSortimentu = popis,
            vzhled = vzhled(prodejce.paticka),
        )
    }

    /** Pravidla docs/51 kap. 4.3: uložený konec, jinak stará patička, poškozený = prázdný bez záložní hodnoty. */
    private fun vzhled(paticka: String?): VzhledUctenky {
        val k = konec
        return when {
            konecPoskozen -> VzhledUctenky(emptyList(), poskozeno = true)
            k != null -> VzhledUctenky(k)
            paticka != null -> VzhledUctenky(listOf(OdstavecTextu(paticka)))
            else -> VzhledUctenky.ZADNY
        }
    }

    private var konec: List<OdstavecTextu>? = null
    private var konecPoskozen = false

    override suspend fun nastavKonec(odstavce: List<OdstavecTextu>?) {
        konec = odstavce
        konecPoskozen = false
    }

    override suspend fun nastavPaticku(text: String?) {
        prodejce = prodejce?.copy(paticka = text)
    }

    override suspend fun poskodKonec() {
        konecPoskozen = true
    }

    // ---- příprava kontraktu

    override suspend fun trzba(
        polozky: List<PolozkaUctenky>,
        celkem: Long,
        hotove: Long,
        prostredi: EetEnvironment,
    ): TrzbaId {
        check(polozky.isEmpty() || polozky.sumOf { it.cenaCelkem.hodnota } == celkem) { "součet položek ≠ celkem" }
        val id = TrzbaId(dalsiId++)
        trzby[id.hodnota] = Trzba(
            id, polozky, celkem, hotove, nahrazuje = null, prostredi = prostredi,
            eicPopl = konfigurace.eicPopl, idJednotky = konfigurace.idJednotky, idPokl = konfigurace.idPokl,
        )
        return id
    }

    override suspend fun zmenKonfiguraciPokladny(eicPopl: String, idJednotky: Int, idPokl: String) {
        konfigurace.eicPopl = eicPopl
        konfigurace.idJednotky = idJednotky
        konfigurace.idPokl = idPokl
    }

    override suspend fun pripravLimit(trzba: TrzbaId): Boolean {
        val koren = koren(trzby.getValue(trzba.hodnota))
        zaznamy[koren.id.hodnota] = MutableList(MAX_PORADI) { Zaznam(KanalUctenky.DISPLEJ, null) }
        return true
    }

    override suspend fun trzbaStorno(polozky: List<PolozkaUctenky>, celkem: Long, puvodniPoradCis: String?): TrzbaId {
        check(celkem < 0 && (polozky.isEmpty() || polozky.sumOf { it.cenaCelkem.hodnota } == celkem))
        val id = TrzbaId(dalsiId++)
        trzby[id.hodnota] = Trzba(
            id,
            polozky,
            celkem,
            celkem,
            nahrazuje = null,
            typ = TypTrzby.STORNO,
            puvodniPoradCis = puvodniPoradCis,
            eicPopl = konfigurace.eicPopl,
            idJednotky = konfigurace.idJednotky,
            idPokl = konfigurace.idPokl,
        )
        return id
    }

    override suspend fun bezProdejce() {
        prodejce = null
    }

    /** Jen fake: výchozí popis sortimentu prodejce (`ProdejceUctenky.vychoziPopis`). */
    fun nastavVychoziPopis(popis: String?) {
        prodejce = prodejce?.copy(vychoziPopis = popis)
    }

    override suspend fun zmenProdejce(jmeno: String) {
        prodejce = prodejce?.copy(jmeno = jmeno) ?: ProdejceUctenky(jmeno, null, "Adresa", null, null)
    }

    override suspend fun opravPlatbu(trzba: TrzbaId, hotove: Long) {
        trzby.getValue(trzba.hodnota).hotove = hotove
    }

    /** Jen fake: smazání tržby smaže kaskádou i vydání (nad DB ho přímý DELETE nevyvolá, trigger `trzba_nemazat`). */
    fun smaz(trzba: TrzbaId) {
        trzby.remove(trzba.hodnota)
        zaznamy.remove(trzba.hodnota)
    }

    override suspend fun potvrd(trzba: TrzbaId, pok: String): String {
        trzby.getValue(trzba.hodnota).pok = pok
        return pok
    }

    override suspend fun qrPoRestartu(trzba: TrzbaId, vs: String) {
        trzby.getValue(trzba.hodnota).vsPlatby = vs
    }

    override val podporujeNapravu: Boolean get() = true

    override suspend fun naprava(puvodni: TrzbaId): TrzbaId {
        val p = trzby.getValue(puvodni.hodnota)
        val id = TrzbaId(dalsiId++)
        trzby[id.hodnota] = Trzba(
            id, p.polozky, p.celkem, p.hotove, nahrazuje = puvodni, prostredi = p.prostredi,
            eicPopl = p.eicPopl, idJednotky = p.idJednotky, idPokl = p.idPokl,
        )
        return id
    }

    override suspend fun pripravSoubeh(trzba: TrzbaId): Boolean {
        soubeh += koren(trzby.getValue(trzba.hodnota)).id.hodnota
        return true
    }

    private companion object {
        const val MAX_PORADI = 9_999
    }
}
