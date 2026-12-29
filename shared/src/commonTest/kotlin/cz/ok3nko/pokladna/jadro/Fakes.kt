package cz.ok3nko.pokladna.jadro

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.certifikat.VarovaniCertifikatu
import cz.ok3nko.eet.crypto.NactenyP12
import cz.ok3nko.pokladna.core.KonfiguracePokladny
import cz.ok3nko.pokladna.core.OdpovediOnboardingu
import cz.ok3nko.pokladna.core.OdpovediVolby
import cz.ok3nko.pokladna.core.PotvrzeniZarizeni
import cz.ok3nko.pokladna.core.RozhodnutiZarizeni
import cz.ok3nko.pokladna.core.RucniVylouceni
import cz.ok3nko.pokladna.core.UdajePokladny
import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.VarovaniUdaju
import cz.ok3nko.pokladna.core.VolbaZVysledek
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.ZmenaZVysledek
import cz.ok3nko.pokladna.core.cas.StavCasu
import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.fronta.EetFronta
import cz.ok3nko.pokladna.core.fronta.HromadnyZasah
import cz.ok3nko.pokladna.core.fronta.StavEetTrzby
import cz.ok3nko.pokladna.core.fronta.StavFronty
import cz.ok3nko.pokladna.core.fronta.VysledekDavky
import cz.ok3nko.pokladna.core.fronta.ZasahVysledek
import cz.ok3nko.pokladna.core.konfigurace.ImportVysledek
import cz.ok3nko.pokladna.core.konfigurace.InfoCertifikatu
import cz.ok3nko.pokladna.core.konfigurace.SpravaCertifikatu
import cz.ok3nko.pokladna.core.konfigurace.StavKlice
import cz.ok3nko.pokladna.core.model.DuvodBezVazby
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.NovaPolozka
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.TypTrzby
import cz.ok3nko.pokladna.core.model.ZpusobVraceni
import cz.ok3nko.pokladna.core.nastaveni.NastaveniPokladny
import cz.ok3nko.pokladna.core.nastaveni.UdajeProdejce
import cz.ok3nko.pokladna.core.nastaveni.VysledekProdejce
import cz.ok3nko.pokladna.core.overeni.OvereniSpojeni
import cz.ok3nko.pokladna.core.overeni.VysledekOvereniSpojeni
import cz.ok3nko.pokladna.core.predvolby.PredvolbyVysledek
import cz.ok3nko.pokladna.core.prodej.NazvyDoplnku
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.prodej.TokenPotvrzeni
import cz.ok3nko.pokladna.core.qr.QrKoder
import cz.ok3nko.pokladna.core.qr.VysledekQr
import cz.ok3nko.pokladna.core.qr.VysledekQrPlatby
import cz.ok3nko.pokladna.core.uctenka.KanalUctenky
import cz.ok3nko.pokladna.core.uctenka.NahledVydani
import cz.ok3nko.pokladna.core.uctenka.Radek
import cz.ok3nko.pokladna.core.uctenka.TextyUctenky
import cz.ok3nko.pokladna.core.uctenka.Uctenka
import cz.ok3nko.pokladna.core.uctenka.UctenkyService
import cz.ok3nko.pokladna.core.uctenka.VydanaUctenka
import cz.ok3nko.pokladna.core.uctenka.VysledekUctenky
import cz.ok3nko.pokladna.core.uctenka.Zarovnani
import cz.ok3nko.pokladna.predvolby.Predvolba
import cz.ok3nko.pokladna.uctenka.PdfUctenky
import cz.ok3nko.pokladna.uctenka.VysledekPdf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map

fun hotova(id: Long = 1, poradCis: String = "2710000001", celkem: Halere? = null) =
    HotovaTrzba(TrzbaId(id), poradCis, 1_800_000_000L, celkem = celkem)

/** Tržba typu storno; [halere] je vrácená částka (kladná), `celkem` je záporné. */
fun hotovoStorno(id: Long = 9, halere: Long = 10_000, poradCis: String = "2710000009") =
    HotovaTrzba(TrzbaId(id), poradCis, 1_800_000_000L, celkem = Halere(-halere), typ = TypTrzby.STORNO)

fun polozka(kc: Long = 100) = NovaPolozka("Zboží", 1_000, Halere(kc * 100), Halere(kc * 100))

class FakeProdej : ProdejPristup {
    var posledni: ProdejVysledek<HotovaTrzba?> = ProdejVysledek.Ok(null)
    var prodej: ProdejVysledek<HotovaTrzba> = ProdejVysledek.Ok(hotova(1))
    var pocetProdeju = 0
    var pocetCteni = 0
    var soucasne = 0
    var maxSoucasne = 0

    /** Je-li nastaveno, `prodejHotove` čeká na dokončení. */
    var brana: CompletableDeferred<Unit>? = null

    /** Změna `posledni` po prodeji (simulace commitu před výjimkou/chybou). */
    var posledniPoProdeji: ProdejVysledek<HotovaTrzba?>? = null
    var vyjimkaPriCteni: Exception? = null
    var vyjimkaPriProdeji: Throwable? = null

    /** Položky posledního volání `prodejHotove`. */
    var poslednePolozky: List<NovaPolozka> = emptyList()

    /** Částka posledního volání `prodejHotove`. */
    var posledniCelkem: Halere? = null

    override suspend fun prodejHotove(polozky: List<NovaPolozka>, celkem: Halere): ProdejVysledek<HotovaTrzba> {
        poslednePolozky = polozky
        posledniCelkem = celkem
        pocetProdeju++
        blokaceCasu?.let { return it }
        soucasne++
        maxSoucasne = maxOf(maxSoucasne, soucasne)
        try {
            brana?.await()
            vyjimkaPriProdeji?.let { throw it }
            posledniPoProdeji?.let { posledni = it }
            return prodej
        } finally {
            soucasne--
        }
    }

    override suspend fun posledniTrzba(): ProdejVysledek<HotovaTrzba?> {
        pocetCteni++
        vyjimkaPriCteni?.let { throw it }
        return posledni
    }

    // --- QR ---

    /** Otevřená rezervace (stav „DB“); `rezervujQr` ji nastaví, `zrusQr` a `zaplacenoQr` zruší. */
    var rezervace: QrRezervace? = null
    var rezervuj: ProdejVysledek<QrRezervace> = ProdejVysledek.Ok(qrRezervace())
    var zaplaceno: ProdejVysledek<HotovaTrzba> = ProdejVysledek.Ok(hotova(5, "2710000002"))
    var zrus: ProdejVysledek<Unit> = ProdejVysledek.Ok(Unit)
    var zaevidujPropadlou: ProdejVysledek<HotovaTrzba> = ProdejVysledek.Ok(hotova(6, "2710000003", Halere(10_000)))
    var odmitniPropadlou: ProdejVysledek<Unit> = ProdejVysledek.Ok(Unit)

    /** Vynucený výsledek čtení `otevrenaRezervace` (chyba čtení). */
    var otevrenaVynucena: ProdejVysledek<QrRezervace?>? = null

    /** Výsledky nejbližších čtení `otevrenaRezervace` po sobě; po vyčerpání platí [otevrenaVynucena] nebo „DB“. */
    val otevrenaPostupne = ArrayDeque<ProdejVysledek<QrRezervace?>>()
    var sestav: ProdejVysledek<VysledekQrPlatby> = ProdejVysledek.Ok(testQr())
    var pocetRezervaci = 0
    var pocetZaplaceno = 0
    val zrusena = mutableListOf<String>()
    val zaplacenoVolani = mutableListOf<Triple<String, Halere, Halere>>()
    val rezervujVolani = mutableListOf<Pair<List<NovaPolozka>, Halere>>()
    val rezervujCastHotove = mutableListOf<Halere>()
    val propadlaZaevidovana = mutableListOf<Triple<String, Halere, Halere>>()
    val propadlaOdmitnuta = mutableListOf<String>()

    /** Je-li nastaveno, `rezervujQr` / `zaplacenoQr` čeká na dokončení (test souběhu pod jedním Mutex). */
    var branaQr: CompletableDeferred<Unit>? = null

    /** Změna `posledni` po `zaevidujPropadlouQr` (simulace commitu před chybou). */
    var posledniPoPropadle: ProdejVysledek<HotovaTrzba?>? = null

    /** Změna `posledni` po `zaplacenoQr` (simulace commitu před chybou). */
    var posledniPoZaplaceno: ProdejVysledek<HotovaTrzba?>? = null

    /** Je-li nastaveno, `rezervujQr` po sobě nechá rezervaci vzniklou, i když vrátí chybu (commit před výjimkou). */
    var rezervaceVznikla: QrRezervace? = null
    var vyjimkaPriZaplaceno: Throwable? = null

    private suspend fun <T> souhrn(blok: suspend () -> T): T {
        soucasne++
        maxSoucasne = maxOf(maxSoucasne, soucasne)
        try {
            branaQr?.await()
            return blok()
        } finally {
            soucasne--
        }
    }

    override suspend fun rezervujQr(
        polozky: List<NovaPolozka>,
        celkem: Halere,
        castHotove: Halere,
    ): ProdejVysledek<QrRezervace> = souhrn {
        pocetRezervaci++
        rezervujVolani += polozky to celkem
        rezervujCastHotove += castHotove
        blokaceCasu?.let { return@souhrn it }
        rezervaceVznikla?.let { rezervace = it }
        val v = rezervuj
        if (v is ProdejVysledek.Ok) rezervace = v.hodnota
        v
    }

    override suspend fun zaplacenoQr(poradCis: String, celkem: Halere, castHotove: Halere) = souhrn {
        pocetZaplaceno++
        zaplacenoVolani += Triple(poradCis, celkem, castHotove)
        blokaceCasu?.let { return@souhrn it }
        vyjimkaPriZaplaceno?.let { throw it }
        posledniPoZaplaceno?.let { posledni = it }
        val v = zaplaceno
        if (v is ProdejVysledek.Ok) {
            rezervace = null
            posledni = ProdejVysledek.Ok(v.hodnota)
        }
        v
    }

    override suspend fun zrusQr(poradCis: String): ProdejVysledek<Unit> = souhrn {
        zrusena += poradCis
        val v = zrus
        if (v is ProdejVysledek.Ok) rezervace = null
        v
    }

    override suspend fun zaevidujPropadlouQr(poradCis: String, celkem: Halere, castHotove: Halere) = souhrn {
        propadlaZaevidovana += Triple(poradCis, celkem, castHotove)
        posledniPoPropadle?.let { posledni = it }
        val v = zaevidujPropadlou
        if (v is ProdejVysledek.Ok) posledni = ProdejVysledek.Ok(v.hodnota)
        v
    }

    override suspend fun odmitniPropadlouQr(poradCis: String): ProdejVysledek<Unit> = souhrn {
        propadlaOdmitnuta += poradCis
        odmitniPropadlou
    }

    // --- prodej převzaté hotovosti (docs/50) ---

    var hotovostZaQr: ProdejVysledek<HotovaTrzba> =
        ProdejVysledek.Ok(hotova(8, "2710000008", Halere(10_000)))
    val zrusenaSHotovosti = mutableListOf<String>()
    val odmitnutaSHotovosti = mutableListOf<String>()

    /** Změna `posledni` po prodeji převzaté hotovosti (simulace commitu před chybou). */
    var posledniPoHotovostiZaQr: ProdejVysledek<HotovaTrzba?>? = null
    var vyjimkaPriHotovostiZaQr: Throwable? = null

    override suspend fun zrusQrProdejHotove(poradCis: String) = prodejZaQr(poradCis, zrusenaSHotovosti)

    override suspend fun odmitniPropadlouQrProdejHotove(poradCis: String) = prodejZaQr(poradCis, odmitnutaSHotovosti)

    private suspend fun prodejZaQr(poradCis: String, volani: MutableList<String>) = souhrn {
        volani += poradCis
        blokaceCasu?.let { return@souhrn it }
        vyjimkaPriHotovostiZaQr?.let { throw it }
        posledniPoHotovostiZaQr?.let { posledni = it }
        val v = hotovostZaQr
        if (v is ProdejVysledek.Ok) {
            rezervace = null
            posledni = ProdejVysledek.Ok(v.hodnota)
        }
        v
    }

    // --- QR zaplacené před obnovou (docs/43) ---

    var zaevidujPoObnove: ProdejVysledek<HotovaTrzba> = ProdejVysledek.Ok(hotova(7, "2810000001", Halere(10_000)))
    var odmitniPoObnove: ProdejVysledek<Unit> = ProdejVysledek.Ok(Unit)
    var vyjimkaPriZaevidovaniPoObnove: Throwable? = null
    val poObnoveZaevidovana = mutableListOf<String>()
    val poObnoveOdmitnuta = mutableListOf<String>()

    /** Zavolá se po úspěšném `zaevidujQrPoObnove` / `odmitniQrPoObnove` (test tak odebere upozornění jako `core`). */
    var poVyrizeniPoObnove: (String) -> Unit = {}

    override suspend fun zaevidujQrPoObnove(poradCis: String): ProdejVysledek<HotovaTrzba> = souhrn {
        // nevěrohodný čas: tržba nevznikne a jádro nic nezapíše (jako `zaplacenoQr`)
        blokaceCasu?.let { return@souhrn it }
        poObnoveZaevidovana += poradCis
        val v = zaevidujPoObnove
        vyjimkaPriZaevidovaniPoObnove?.let {
            // transakce proběhla, výsledek se ztratil
            poVyrizeniPoObnove(poradCis)
            throw it
        }
        if (v is ProdejVysledek.Ok) {
            posledni = ProdejVysledek.Ok(v.hodnota)
            poVyrizeniPoObnove(poradCis)
        }
        v
    }

    override suspend fun odmitniQrPoObnove(poradCis: String): ProdejVysledek<Unit> = souhrn {
        poObnoveOdmitnuta += poradCis
        val v = odmitniPoObnove
        if (v is ProdejVysledek.Ok) poVyrizeniPoObnove(poradCis)
        v
    }

    // --- storno (U4) ---

    var stornoVysledek: ProdejVysledek<HotovaTrzba> = ProdejVysledek.Ok(hotovoStorno(9, 10_000))
    val stornoVolani = mutableListOf<Triple<TrzbaId, Halere, ZpusobVraceni>>()

    /** Změna `posledni` po `storno` (simulace commitu před chybou/výjimkou). */
    var posledniPoStornu: ProdejVysledek<HotovaTrzba?>? = null
    var vyjimkaPriStornu: Throwable? = null

    override suspend fun storno(puvodni: TrzbaId, castka: Halere, zpusob: ZpusobVraceni) = souhrn {
        stornoVolani += Triple(puvodni, castka, zpusob)
        blokaceCasu?.let { return@souhrn it }
        vyjimkaPriStornu?.let { throw it }
        posledniPoStornu?.let { posledni = it }
        val v = stornoVysledek
        if (v is ProdejVysledek.Ok) posledni = ProdejVysledek.Ok(v.hodnota)
        v
    }

    // --- vratka bez vazby (C3-REQ23) ---

    data class VratkaVolani(
        val castka: Halere,
        val zpusob: ZpusobVraceni,
        val duvod: DuvodBezVazby,
        val cislo: String?,
    )

    var vratkaVysledek: ProdejVysledek<HotovaTrzba> = ProdejVysledek.Ok(hotovoStorno(10, 10_000, "2710000010"))
    val vratkaVolani = mutableListOf<VratkaVolani>()

    /** Změna `posledni` po `vratkaBezVazby` (simulace commitu před chybou/výjimkou). */
    var posledniPoVratce: ProdejVysledek<HotovaTrzba?>? = null
    var vyjimkaPriVratce: Throwable? = null

    override suspend fun vratkaBezVazby(
        castka: Halere,
        zpusob: ZpusobVraceni,
        duvod: DuvodBezVazby,
        puvodniPoradCis: String?,
    ) = souhrn {
        vratkaVolani += VratkaVolani(castka, zpusob, duvod, puvodniPoradCis)
        blokaceCasu?.let { return@souhrn it }
        vyjimkaPriVratce?.let { throw it }
        posledniPoVratce?.let { posledni = it }
        val v = vratkaVysledek
        if (v is ProdejVysledek.Ok) posledni = ProdejVysledek.Ok(v.hodnota)
        v
    }

    /** Počet vstupů do `otevrenaRezervace` (test: čtení musí počkat, dokud běží jiná operace pod Mutex). */
    var pocetOtevrena = 0

    override suspend fun otevrenaRezervace(): ProdejVysledek<QrRezervace?> {
        pocetOtevrena++
        otevrenaPostupne.removeFirstOrNull()?.let { return it }
        return otevrenaVynucena ?: ProdejVysledek.Ok(rezervace)
    }

    override suspend fun sestavQr(
        rezervace: QrRezervace,
        iban: String?,
        zprava: String?,
        okamzita: Boolean,
    ): ProdejVysledek<VysledekQrPlatby> = sestav

    // --- čas (docs/36 REQ 1; verdikty z `TestovaciTovarny`) ---

    /**
     * Stav hodin „v core“: je-li nastaven, `overCas`, `prodejHotove` a `zaplacenoQr` vrací tento verdikt (tržba
     * nevznikne). Hodiny „opraví“ test nastavením na `null`; úspěšné `potvrdCasTelefonu` ho vyřeší také.
     */
    var blokaceCasu: ProdejVysledek.NeverohodnyCas? = null

    /** Vynucený výsledek `overCas` (např. `DbNedostupna`); má přednost před [blokaceCasu]. */
    var overCasVynuceny: ProdejVysledek<Unit>? = null

    /** Vynucený výsledek `potvrdCasTelefonu`; `null` = Ok, když token patří k [blokaceCasu], jinak nový verdikt. */
    var potvrdCasVynuceny: ProdejVysledek<Unit>? = null
    var pocetOverCas = 0
    var pocetPotvrdCas = 0
    val potvrzeneTokeny = mutableListOf<TokenPotvrzeni>()

    /** Je-li nastaveno, `potvrdCasTelefonu` čeká na dokončení (dvojí ťuk). */
    var branaPotvrdCas: CompletableDeferred<Unit>? = null

    /** Výjimka z `potvrdCasTelefonu` (selhání pod `Mutex`). */
    var vyjimkaPotvrdCas: Throwable? = null

    override suspend fun overCas(): ProdejVysledek<Unit> {
        pocetOverCas++
        return overCasVynuceny ?: blokaceCasu ?: ProdejVysledek.Ok(Unit)
    }

    override suspend fun potvrdCasTelefonu(token: TokenPotvrzeni): ProdejVysledek<Unit> {
        pocetPotvrdCas++
        potvrzeneTokeny += token
        branaPotvrdCas?.await()
        vyjimkaPotvrdCas?.let { throw it }
        val b = blokaceCasu
        val vynuceny = potvrdCasVynuceny
        return when {
            vynuceny != null -> vynuceny

            b == null -> ProdejVysledek.Ok(Unit)

            b.potvrzeni !== token -> b

            else -> {
                blokaceCasu = null
                ProdejVysledek.Ok(Unit)
            }
        }
    }
}

fun qrRezervace(poradCis: String = "2710000002", kc: Long = 100) =
    QrRezervace(poradCis, Halere(kc * 100), Halere(kc * 100), 1_800_000_000L)

/** Skutečná matice z `QrKoder` (konstruktor `QrMatice` je interní). */
fun testQr(poradCis: String = "2710000002", kc: Long = 100): VysledekQrPlatby.Ok {
    val spayd = "SPD*1.0*ACC:CZ6508000000001920014539*AM:$kc.00*CC:CZK*X-VS:$poradCis"
    val matice = (QrKoder.koduj(spayd) as VysledekQr.Ok).matice
    return VysledekQrPlatby.Ok(spayd, matice, Halere(kc * 100), poradCis, "19-2000145399/0800")
}

/** Fake `NastaveniPokladny` v paměti: `ulozProdejce` je úplná náhrada řádku jako v `core`. */
class FakeNastaveni : NastaveniPokladny {
    var udaje: UdajeProdejce? =
        UdajeProdejce("Jan Novák", "12345679", "Stánková 1, Praha", null, null, null, "19-2000145399/0800", null)
    var cteni: ProdejVysledek<UdajeProdejce?>? = null
    var okamzita = true
    var nastavOkamzitouVysledek: ProdejVysledek<Unit> = ProdejVysledek.Ok(Unit)
    val ulozene = mutableListOf<UdajeProdejce>()

    /** Je-li nastaveno, `ulozProdejce` vrátí tento výsledek a nic nezapíše. */
    var ulozVysledek: VysledekProdejce? = null

    /** Čtení prodejce vyhodí výjimku (kontrakt core to nedělá; ověřuje obranu `shared`). */
    var chybaCteniProdejce = false

    /** Je-li nastaveno, čtení si vezme hodnotu a čeká na dokončení (souběh dvou čtení). */
    var branaCteniProdejce: CompletableDeferred<Unit>? = null

    override suspend fun prodejce(): ProdejVysledek<UdajeProdejce?> {
        check(!chybaCteniProdejce) { "čtení selhalo" }
        val vysledek = cteni ?: ProdejVysledek.Ok(udaje)
        branaCteniProdejce?.await()
        return vysledek
    }

    /** Hodnoty `ponechatPaticku` předané `ulozProdejce` (po jednom na volání). */
    val ponechatPaticku = mutableListOf<Boolean>()

    /** Hodnota hook před zápisem: simuluje `ulozTexty`, které změní patičku mezi načtením formuláře a uložením. */
    var predZapisem: (() -> Unit)? = null

    override suspend fun ulozProdejce(udaje: UdajeProdejce, ponechatPaticku: Boolean): VysledekProdejce {
        ulozene += udaje
        this.ponechatPaticku += ponechatPaticku
        ulozVysledek?.let { return it }
        predZapisem?.invoke()
        val k = if (ponechatPaticku) udaje.copy(textPaticka = this.udaje?.textPaticka) else udaje
        this.udaje = k
        return VysledekProdejce.Ulozeno(k, emptySet())
    }

    /** Uložená volba „Nezhasínat displej“ (iOS). */
    var nezhasinat = false

    override suspend fun nezhasinatDisplej(): Boolean = nezhasinat

    override suspend fun nastavNezhasinatDisplej(zapnuto: Boolean): ProdejVysledek<Unit> {
        nezhasinat = zapnuto
        return ProdejVysledek.Ok(Unit)
    }

    override suspend fun qrOkamzita(): Boolean = okamzita

    override suspend fun nastavQrOkamzita(zapnuto: Boolean): ProdejVysledek<Unit> {
        if (nastavOkamzitouVysledek is ProdejVysledek.Ok) okamzita = zapnuto
        return nastavOkamzitouVysledek
    }

    var limitVratky = Halere(100_000L)
    var nastavLimitVysledek: ProdejVysledek<Unit> = ProdejVysledek.Ok(Unit)
    val ulozeneLimity = mutableListOf<Halere>()

    /** Čtení limitu vyhodí výjimku (kontrakt core to nedělá; ověřuje obranu `shared`). */
    var chybaCteniLimitu = false

    /** Je-li nastaveno, zápis limitu čeká, dokud se nedokončí. */
    var branaZapisuLimitu: CompletableDeferred<Unit>? = null

    override suspend fun limitVratkyBezDokladu(): Halere {
        check(!chybaCteniLimitu) { "čtení selhalo" }
        return limitVratky
    }

    override suspend fun nastavLimitVratkyBezDokladu(limit: Halere): ProdejVysledek<Unit> {
        branaZapisuLimitu?.await()
        ulozeneLimity += limit
        if (nastavLimitVysledek is ProdejVysledek.Ok) limitVratky = limit
        return nastavLimitVysledek
    }
}

/** Fronta po prvním přepočtu (`prepocteno = true`); „před přepočtem“ je `StavFronty.POCATECNI`. */
class FakeFronta(pocatek: StavFronty = StavFronty.POCATECNI.copy(prepocteno = true)) : EetFronta {
    val stavFlow = MutableStateFlow(pocatek)
    override val stav: StateFlow<StavFronty> = stavFlow.asStateFlow()
    val trzby = HashMap<Long, MutableStateFlow<StavEetTrzby>>()
    val zpracuj = mutableListOf<Spoustec>()
    val uvolnene = mutableListOf<Blokace>()
    var vysledekDavky: VysledekDavky = VysledekDavky.Hotovo
    var vysledekZasahu: ZasahVysledek = ZasahVysledek.Ok

    fun trzba(id: Long): MutableStateFlow<StavEetTrzby> = trzby.getOrPut(id) {
        MutableStateFlow(StavEetTrzby.Neexistuje)
    }

    val vlastni = HashMap<Long, Flow<StavEetTrzby>>()

    override fun stavTrzby(id: TrzbaId): Flow<StavEetTrzby> = vlastni[id.hodnota] ?: trzba(id.hodnota).map { it }

    override suspend fun zpracuj(spoustec: Spoustec, limit: kotlin.time.Duration?): VysledekDavky {
        zpracuj += spoustec
        return vysledekDavky
    }

    var vysledekZnovu: ZasahVysledek = ZasahVysledek.NeniCo
    val znovuZarazene = mutableListOf<TrzbaId>()

    /** Je-li nastaveno, `znovuZaradit` čeká na dokončení (test dvojího ťuku). */
    var branaZnovu: CompletableDeferred<Unit>? = null

    override suspend fun znovuZaradit(id: TrzbaId): ZasahVysledek {
        znovuZarazene += id
        branaZnovu?.await()
        return vysledekZnovu
    }

    override suspend fun znovuZaraditVse(): HromadnyZasah = HromadnyZasah(0, ZasahVysledek.NeniCo)

    override suspend fun uvolnitBlokaci(b: Blokace): ZasahVysledek {
        uvolnene += b
        return vysledekZasahu
    }
}

class FakeKonfigurace : KonfiguracePokladny {
    var zalozVysledek: ZmenaZVysledek = ZmenaZVysledek.Zmeneno(true)
    var upravVysledek: ZmenaZVysledek = ZmenaZVysledek.Zmeneno(true)
    val zalozeno = mutableListOf<Pair<UdajePokladny, Set<VarovaniUdaju>>>()
    val upraveno = mutableListOf<Pair<UdajePokladny, Set<VarovaniUdaju>>>()

    override suspend fun pokladna() = ProdejVysledek.Ok(null)

    override suspend fun zalozPokladnu(
        volba: VolbaZVysledek.Volba?,
        udaje: UdajePokladny,
        z: Int,
        onboarding: OdpovediOnboardingu,
        potvrzenaVarovani: Set<VarovaniUdaju>,
    ): ZmenaZVysledek {
        zalozeno += udaje to potvrzenaVarovani
        return zalozVysledek
    }

    override suspend fun upravPokladnu(udaje: UdajePokladny, potvrzenaVarovani: Set<VarovaniUdaju>): ZmenaZVysledek {
        upraveno += udaje to potvrzenaVarovani
        return upravVysledek
    }
}

class FakeCertifikaty : SpravaCertifikatu {
    var aktivniInfo: InfoCertifikatu? = null
    var vysledky = ArrayDeque<ImportVysledek>()
    val importy = mutableListOf<Set<VarovaniCertifikatu>>()

    /** Import počká na dokončení brány (stav „ukládá se“); `null` = hned. */
    var brana: CompletableDeferred<Unit>? = null

    /** Importy, které doběhly (zrušené čekání na bráně se nepočítá). */
    var dokoncenych = 0

    override suspend fun importuj(p12: NactenyP12, potvrzena: Set<VarovaniCertifikatu>): ImportVysledek {
        importy += potvrzena
        brana?.await()
        dokoncenych++
        return vysledky.removeFirstOrNull()
            ?: ImportVysledek.Aktivovan(1, cz.ok3nko.pokladna.core.konfigurace.ZmenaCertifikatu.NOVY, emptySet())
    }

    /** Čtení aktivního certifikátu selže (`DbNedostupna`). */
    var aktivniNedostupny = false

    override suspend fun aktivni(): ProdejVysledek<InfoCertifikatu?> =
        if (aktivniNedostupny) ProdejVysledek.DbNedostupna(ZdraviDb.OK) else ProdejVysledek.Ok(aktivniInfo)
}

/**
 * Fake předvoleb v paměti, sladěný s `PredvolbyDb`: limit 200 aktivních (`PrilisMnoho` při přidání i obnovení
 * archivované), název ořezaný 1–100 znaků bez řídicích znaků a bez vyhrazených názvů doplňku, cena 1 až 9 999 999 999
 * haléřů, `obnov` aktivní předvolby ji nechá na místě, archivovaná jde na konec aktivních.
 */
@Suppress("ReturnCount") // fake: předčasné návraty = vynucený výsledek, neplatný vstup, neexistuje
class FakePredvolby(vararg pocatek: PredvolbaRadek) : PredvolbyPristup {
    private val radky = MutableStateFlow(pocatek.toList())
    private var dalsiId = (pocatek.maxOfOrNull { it.id } ?: 0L) + 1

    /** Je-li nastaveno, každá operace (i čtení `vsechny`) vrátí tento výsledek a nic nezmění. */
    var vynucenyVysledek: PredvolbyVysledek<Nothing>? = null
    val volaniSerad = mutableListOf<List<Long>>()
    var pocetCteni = 0

    /** Je-li nastaveno, `serad` / `vsechny` před provedením suspenduje, dokud se nedokončí (test souběhu). */
    var branaSerad: CompletableDeferred<Unit>? = null
    var branaCteni: CompletableDeferred<Unit>? = null

    /** Totéž pro `pridej` a `uprav`. */
    var branaZapis: CompletableDeferred<Unit>? = null

    /** Je-li `true`, další změna seznamu shodí tok `aktivni` výjimkou (selhání čtení). */
    var chybaCteniAktivnich = false

    override val aktivni: Flow<List<Predvolba>> = radky.map { r ->
        check(!chybaCteniAktivnich) { "čtení selhalo" }
        r.filter { it.aktivni }.map { Predvolba(it.id, it.nazev, it.cena) }
    }

    private fun serazene() = radky.value.filter { it.aktivni } + radky.value.filter { !it.aktivni }

    override suspend fun vsechny(): PredvolbyVysledek<List<PredvolbaRadek>> {
        pocetCteni++
        branaCteni?.await()
        vynucenyVysledek?.let { return it }
        return PredvolbyVysledek.Ok(serazene())
    }

    private fun nazevOk(nazev: String): Boolean {
        val t = nazev.trim()
        return t.length in 1..MAX_NAZEV && t.none { it.isISOControl() } && !NazvyDoplnku.jeDoplnek(t)
    }

    private fun neplatne(nazev: String, cena: Halere): PredvolbyVysledek.NeplatnyVstup? {
        val pole = buildList {
            if (!nazevOk(nazev)) add("nazev")
            if (cena.hodnota !in 1..MAX_CENA) add("cena")
        }
        return if (pole.isEmpty()) null else PredvolbyVysledek.NeplatnyVstup(pole)
    }

    private fun pocetAktivnich() = radky.value.count { it.aktivni }

    override suspend fun pridej(nazev: String, cena: Halere): PredvolbyVysledek<Unit> {
        branaZapis?.await()
        vynucenyVysledek?.let { return it }
        neplatne(nazev, cena)?.let { return it }
        if (pocetAktivnich() >= LIMIT_AKTIVNICH) return PredvolbyVysledek.PrilisMnoho
        radky.value = radky.value + PredvolbaRadek(dalsiId++, nazev.trim(), cena, true)
        return PredvolbyVysledek.Ok(Unit)
    }

    override suspend fun uprav(id: Long, nazev: String, cena: Halere): PredvolbyVysledek<Unit> {
        branaZapis?.await()
        vynucenyVysledek?.let { return it }
        neplatne(nazev, cena)?.let { return it }
        if (radky.value.none { it.id == id && it.aktivni }) return PredvolbyVysledek.Neexistuje
        radky.value = radky.value.map { if (it.id == id) it.copy(nazev = nazev.trim(), cena = cena) else it }
        return PredvolbyVysledek.Ok(Unit)
    }

    override suspend fun archivuj(id: Long): PredvolbyVysledek<Unit> {
        vynucenyVysledek?.let { return it }
        if (radky.value.none { it.id == id }) return PredvolbyVysledek.Neexistuje
        radky.value = radky.value.map { if (it.id == id) it.copy(aktivni = false) else it }
        return PredvolbyVysledek.Ok(Unit)
    }

    override suspend fun obnov(id: Long): PredvolbyVysledek<Unit> {
        vynucenyVysledek?.let { return it }
        val r = radky.value.firstOrNull { it.id == id } ?: return PredvolbyVysledek.Neexistuje
        if (r.aktivni) return PredvolbyVysledek.Ok(Unit)
        if (pocetAktivnich() >= LIMIT_AKTIVNICH) return PredvolbyVysledek.PrilisMnoho
        // obnovená jde na konec aktivních
        val ostatni = radky.value.filter { it.id != id }
        radky.value = ostatni.filter { it.aktivni } + r.copy(aktivni = true) + ostatni.filter { !it.aktivni }
        return PredvolbyVysledek.Ok(Unit)
    }

    override suspend fun serad(poradi: List<Long>): PredvolbyVysledek<Unit> {
        volaniSerad += poradi
        branaSerad?.await()
        vynucenyVysledek?.let { return it }
        val aktivni = radky.value.filter { it.aktivni }
        if (poradi.toSet().size != poradi.size || poradi.any { id -> aktivni.none { it.id == id } }) {
            return PredvolbyVysledek.NeplatnyVstup(listOf("poradi"))
        }
        val nove = poradi.map { id -> aktivni.first { it.id == id } } + aktivni.filter { it.id !in poradi }
        radky.value = nove + radky.value.filter { !it.aktivni }
        return PredvolbyVysledek.Ok(Unit)
    }

    private companion object {
        const val LIMIT_AKTIVNICH = 200
        const val MAX_NAZEV = 100
        const val MAX_CENA = 9_999_999_999L
    }
}

/** Fake volby Z a klonu (U10a): zaznamenává volání, výsledky se nastavují. */
class FakeZarizeni : ZarizeniPristup {
    /** Volba vrácená z `nactiVolbuZ`; `null` = `Neaktualni`. */
    var volba: VolbaZ? = VolbaZ(emptyList(), emptyList(), listOf(1, 2, 3, 4, 5, 6, 7, 8, 9))
    var zalozVysledek: ZmenaZVysledek = ZmenaZVysledek.Zmeneno(true)
    var zvolVysledek: ZmenaZVysledek = ZmenaZVysledek.Zmeneno(true)
    var puvodniVysledek: PotvrzeniZarizeni = PotvrzeniZarizeni.Potvrzeno(true)
    val nactenoRucne = mutableListOf<RucniVylouceni>()
    val zalozeno = mutableListOf<ZalozeniVolani>()
    val zvolenoZ = mutableListOf<ZvolZVolani>()
    val poradi = mutableListOf<String>()
    var pocetPuvodni = 0

    class ZalozeniVolani(
        val udaje: UdajePokladny,
        val z: Int,
        val onboarding: OdpovediOnboardingu,
        val potvrzena: Set<VarovaniUdaju>,
    )

    class ZvolZVolani(val z: Int, val idPokl: String, val odpovedi: OdpovediVolby)

    val nactenoR = mutableListOf<RozhodnutiZarizeni?>()

    /** Je-li nastaveno, `nactiVolbuZ` čeká na dokončení (test souběhu). */
    var branaNacti: CompletableDeferred<Unit>? = null

    override suspend fun nactiVolbuZ(r: RozhodnutiZarizeni?, rucne: RucniVylouceni): VolbaZ? {
        nactenoRucne += rucne
        nactenoR += r
        branaNacti?.await()
        return volba
    }

    override suspend fun zalozPokladnu(
        volba: VolbaZ,
        udaje: UdajePokladny,
        z: Int,
        onboarding: OdpovediOnboardingu,
        potvrzenaVarovani: Set<VarovaniUdaju>,
    ): ZmenaZVysledek {
        zalozeno += ZalozeniVolani(udaje, z, onboarding, potvrzenaVarovani)
        return zalozVysledek
    }

    /** Je-li nastaveno, `zvolZ` čeká na dokončení (vstupy během zápisu). */
    var branaZvol: CompletableDeferred<Unit>? = null

    override suspend fun zvolZ(volba: VolbaZ, z: Int, idPokl: String, odpovedi: OdpovediVolby): ZmenaZVysledek {
        poradi += "zvolZ"
        zvolenoZ += ZvolZVolani(z, idPokl, odpovedi)
        branaZvol?.await()
        return zvolVysledek
    }

    var znackaVysledek = true
    var pocetZnacka = 0

    /** Je-li nastaveno, `zkusZapsatZnacku` čeká na dokončení (tlačítko zakázané během běhu). */
    var branaZnacka: CompletableDeferred<Unit>? = null

    override suspend fun zkusZapsatZnacku(): Boolean {
        pocetZnacka++
        branaZnacka?.await()
        return znackaVysledek
    }

    override suspend fun potvrdPuvodniTelefon(r: RozhodnutiZarizeni): PotvrzeniZarizeni {
        pocetPuvodni++
        return puvodniVysledek
    }
}

/** Fake testu spojení: výsledek se nastavuje, [brana] drží test „v běhu“. */
class FakeOvereni : OvereniSpojeni {
    var vysledek: VysledekOvereniSpojeni = VysledekOvereniSpojeni.Ok(EetEnvironment.PLAYGROUND, emptyList(), 120)
    var brana: CompletableDeferred<Unit>? = null
    var pocet = 0

    override suspend fun overSpojeni(): VysledekOvereniSpojeni {
        pocet++
        brana?.await()
        return vysledek
    }
}

class FakeJadro(
    override val prodej: FakeProdej = FakeProdej(),
    override val predvolby: FakePredvolby = FakePredvolby(),
    override val konfigurace: FakeKonfigurace = FakeKonfigurace(),
    override val fronta: FakeFronta = FakeFronta(),
    override val certifikaty: FakeCertifikaty = FakeCertifikaty(),
    override val nastaveni: FakeNastaveni = FakeNastaveni(),
    override val zarizeni: FakeZarizeni = FakeZarizeni(),
    override val overeni: FakeOvereni = FakeOvereni(),
    override val historie: FakeHistorie = FakeHistorie(fronta),
    override val uzaverky: FakeUzaverky = FakeUzaverky(),
    override val export: FakeExport = FakeExport(),
    override val mazani: FakeMazani = FakeMazani(),
    override val zaloha: FakeZaloha = FakeZaloha(),
    override val uctenky: FakeUctenky = FakeUctenky(),
    override val vzhledUctenky: FakeVzhledUctenky = FakeVzhledUctenky(),
) : Jadro {
    override var prostredi: EetEnvironment = EetEnvironment.PLAYGROUND
    val casFlow = MutableStateFlow(StavCasu.NEOVERENO)
    val zdraviFlow = MutableStateFlow(ZdraviDb.OK)
    val rozhodnutiFlow = MutableStateFlow<RozhodnutiZarizeni?>(null)
    val upozorneniFlow = MutableStateFlow<List<UpozorneniPriOtevreni>>(emptyList())
    var cteniPokladny: CtenaPokladna = CtenaPokladna.Existuje(UdajePokladny("CZ12345678", 1, "MOBIL-ABCD", 2_000))
    var pocetPrepoctuCasu = 0
    val potvrzena = mutableListOf<UpozorneniPriOtevreni>()

    override val cas: StateFlow<StavCasu> = casFlow.asStateFlow()
    override val zdravi: StateFlow<ZdraviDb> = zdraviFlow.asStateFlow()
    override val rozhodnutiZarizeni: StateFlow<RozhodnutiZarizeni?> = rozhodnutiFlow.asStateFlow()
    override val upozorneni: StateFlow<List<UpozorneniPriOtevreni>> = upozorneniFlow.asStateFlow()

    override suspend fun pokladna(): CtenaPokladna = cteniPokladny

    /** Stav klíče aktivního certifikátu v „telefonu“ (výchozí: klíč je). */
    var stavKliceHodnota: StavKlice = StavKlice.POUZITELNY

    override suspend fun stavKlice(): StavKlice = stavKliceHodnota

    override fun prepocitejCas() {
        pocetPrepoctuCasu++
    }

    override fun potvrd(u: UpozorneniPriOtevreni) {
        potvrzena += u
    }
}

class FakeZdroj(pocatek: StavJadra = StavJadra.Neotevreno) : ZdrojJadra {
    val stavFlow = MutableStateFlow(pocatek)
    override val stav: StateFlow<StavJadra> = stavFlow.asStateFlow()

    constructor(jadro: Jadro) : this(StavJadra.Otevreno(jadro))
}

/** Ukázková účtenka pro testy (obsah nezáleží, `toString` je bez údajů). */
fun testUctenka(): Uctenka = Uctenka(
    listOf(
        Radek.Nadpis("Stánek"),
        Radek.Text("Neplátce DPH", Zarovnani.STRED),
        Radek.Oddelovac,
        Radek.Hodnota("Doklad č. 2710000001", "20. 12. 2026 10:00"),
        Radek.Polozka("Párek v rohlíku", "2 × 45,00", "90,00"),
        Radek.Hodnota("CELKEM", "90,00 Kč", tucne = true),
        Radek.Kod("EET POK", "ab12-cd34"),
    ),
)

/** Popisky účtenky pro testy: každé pole nese svůj název, aby šlo poznat, co kam míří. */
fun testTextyUctenky() = TextyUctenky(
    testovaciProstredi = "NEPLATNÝ DOKLAD – TESTOVACÍ PROSTŘEDÍ",
    kopie = "KOPIE",
    ico = "IČO",
    neplatceDph = "Neplátce DPH",
    stornoDokladu = "STORNO dokladu č.",
    stornoVraceni = "STORNO – vrácení",
    doklad = "Doklad č.",
    celkem = "CELKEM",
    zaplacenoHotove = "Zaplaceno hotově",
    zaplacenoQr = "Zaplaceno převodem (QR)",
    vracenoHotove = "Vráceno hotově",
    vracenoQr = "Vráceno převodem (QR)",
    platbaQrVs = "Platba QR, VS",
    eetPok = "EET POK",
    eetCeka = "EET: čeká na potvrzení",
    ej = "EJ",
    pokladna = "pokladna",
    vraceniKDokladu = "Vrácení k dokladu č.",
    vraceni = "Vrácení",
    zbozi = "Zboží",
    mena = "Kč",
    pdfNazev = "Účtenka",
    pdfNazevTest = "Účtenka TEST",
)

/** Fake `UctenkyService`: řízené výsledky a záznam volání (kanál, popis). */
class FakeUctenky : UctenkyService {
    var nahled: VysledekUctenky<NahledVydani> = VysledekUctenky.Ok(NahledVydani(false, false, null))
    var vydani: (KanalUctenky, String?) -> VysledekUctenky<VydanaUctenka> = { _, _ ->
        VysledekUctenky.Ok(VydanaUctenka(testUctenka(), 1, zaznamenano = true, jeKopie = false))
    }
    var vyjimkaPripravit: Throwable? = null
    var pocetPripravit = 0

    /** Je-li nastaveno, `vydej` kanálem PDF čeká na dokončení (souběh dvojího ťuknutí). */
    var branaPdf: CompletableDeferred<Unit>? = null
    val vydaniVolani = mutableListOf<Pair<KanalUctenky, String?>>()

    fun pocet(kanal: KanalUctenky) = vydaniVolani.count { it.first == kanal }

    override suspend fun pripravit(trzba: TrzbaId, texty: TextyUctenky): VysledekUctenky<NahledVydani> {
        pocetPripravit++
        vyjimkaPripravit?.let { throw it }
        return nahled
    }

    override suspend fun vydej(
        trzba: TrzbaId,
        kanal: KanalUctenky,
        popisSortimentu: String?,
        texty: TextyUctenky,
    ): VysledekUctenky<VydanaUctenka> {
        vydaniVolani += kanal to popisSortimentu
        if (kanal == KanalUctenky.PDF) branaPdf?.await()
        return vydani(kanal, popisSortimentu)
    }
}

/** Fake `PdfUctenky`: záznam argumentů a řízený výsledek. */
class FakePdfUctenky : PdfUctenky {
    class Volani(val poradCis: String, val prostredi: EetEnvironment, val jeKopie: Boolean, val poradi: Int?)

    var vysledek: VysledekPdf = VysledekPdf.Ok("/cache/uctenky/uctenka-test-2710000001.pdf")
    var vyjimka: Throwable? = null
    val volani = mutableListOf<Volani>()
    var pocetUklidu = 0

    override fun uklid() {
        pocetUklidu++
    }

    override suspend fun vytvor(
        u: Uctenka,
        poradCis: String,
        prostredi: EetEnvironment,
        jeKopie: Boolean,
        poradi: Int?,
        texty: TextyUctenky,
    ): VysledekPdf {
        volani += Volani(poradCis, prostredi, jeKopie, poradi)
        vyjimka?.let { throw it }
        return vysledek
    }
}
