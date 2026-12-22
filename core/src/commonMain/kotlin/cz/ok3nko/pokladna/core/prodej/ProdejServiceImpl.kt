@file:OptIn(ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.core.prodej

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.DuvodRozhodnuti
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.RozdilRady
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.cas.PotvrzeniOdchylky
import cz.ok3nko.pokladna.core.db.DbZavrenaException
import cz.ok3nko.pokladna.core.db.PokladnaDb
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.db.jePlneUloziste
import cz.ok3nko.pokladna.core.model.Doplnek
import cz.ok3nko.pokladna.core.model.DuvodBezVazby
import cz.ok3nko.pokladna.core.model.DuvodPropadnuti
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.NovaPolozka
import cz.ok3nko.pokladna.core.model.StavEet
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.TypTrzby
import cz.ok3nko.pokladna.core.model.UcelCisla
import cz.ok3nko.pokladna.core.model.ZpusobVraceni
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.qr.Spayd
import cz.ok3nko.pokladna.core.rada.KontextProdeje
import cz.ok3nko.pokladna.core.rada.Predprodej
import cz.ok3nko.pokladna.core.rada.Prideleni
import cz.ok3nko.pokladna.core.rada.PrideleniCisla
import cz.ok3nko.pokladna.core.zaloha.ZaplacenaQr
import cz.ok3nko.pokladna.core.zarizeni.ZarizeniNeovereneException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.update
import kotlin.coroutines.cancellation.CancellationException

/**
 * Implementace [ProdejService] (docs/25 kap. 3.2, 5). Zápisy jen přes [transakce] (`zapis.dispatcher`
 * + `NonCancellable` + `brana.operace`); číslo přiděluje jen `PrideleniCisla` (kontrola Z15).
 */
@Suppress("TooManyFunctions", "LargeClass") // jedna služba = jeden soubor (kontroly Z15, Z15b hlídají cestu prodej/)
internal class ProdejServiceImpl(private val core: PokladnaCore) : ProdejService {
    private val pc get() = core.prideleniCisla

    /** Interní výsledek transakce (oponent 23): navenek [ProdejVysledek]. */
    private sealed interface Interni<out T> {
        class Ok<T>(val hodnota: T, val stav: StavRady? = null, val trzba: TrzbaId? = null) : Interni<T>

        class Restart(val rozdil: RozdilRady) : Interni<Nothing>

        class Odmitnuto(val vysledek: ProdejVysledek<Nothing>) : Interni<Nothing>
    }

    // --- T1 ---

    @Suppress("ReturnCount") // neplatný vstup před transakcí
    override suspend fun prodejHotove(
        polozky: List<NovaPolozka>,
        celkem: Halere,
        doplnek: Doplnek?,
    ): ProdejVysledek<NovaTrzba> {
        if (!ValidaceProdeje.castkaOk(celkem)) return ProdejVysledek.NeplatnyVstup(ChybaVstupu.CastkaMimoRozsah)
        val pravidla = ValidaceProdeje.PravidlaDoplnku(zaokrouhleni = true, spropitne = true, maxSpropitne = null)
        val pol = when (val v = ValidaceProdeje.polozky(polozky, celkem.hodnota, doplnek, pravidla)) {
            is ValidaceProdeje.Vysledek.Chyba -> return ProdejVysledek.NeplatnyVstup(v.chyba)
            is ValidaceProdeje.Vysledek.Ok -> v.polozky
        }
        overPredvolby(pol)?.let { return it }
        return transakce {
            val p = with(pc) { prideleni(UcelCisla.HOTOVE, sestavData = data(celkem.hodnota)) }
            poPrideleni(p) { ok ->
                val castky = Castky(TypTrzby.PRODEJ, celkem.hodnota, celkem.hodnota, 0)
                val id = vlozTrzbu(ok.k, ok.porad, ok.data!!, castky)
                vlozPolozky(id, pol)
                val nova = NovaTrzba(
                    TrzbaId(id),
                    ok.porad,
                    ok.k.ted,
                    ok.k.varovani,
                    Halere(castky.celk),
                    castky.typ,
                )
                Interni.Ok(nova, ok.stav, TrzbaId(id))
            }
        }
    }

    // --- T2, T2a, T2b ---

    @Suppress("ReturnCount") // neplatný vstup před transakcí
    override suspend fun rezervujQr(
        polozky: List<NovaPolozka>,
        celkem: Halere,
        castHotove: Halere,
        doplnek: Doplnek?,
    ): ProdejVysledek<RezervaceQr> {
        // Vypínač QR v PRODUKCI (`QR_V_PRODUKCI`, od 19. 12. 2026 zapnuto): při vypnutí jen nová rezervace, před
        // transakcí (nic se nezapíše). Existující rezervaci jde dál zaplatit i zaevidovat (zaplacenoQr,
        // zaevidujPropadlouQr), aby vypnutí nezablokovalo platbu.
        if (core.qrZakazano()) return ProdejVysledek.ProstrediNepovoleno
        overQr(celkem, castHotove)?.let { return it }
        val ch = castHotove.hodnota
        // U6: SPAYD unese nejvýš 9 999 999,99 Kč; kontrola před spotřebováním čísla
        if (celkem.hodnota - ch > Spayd.MAX_CASTKA_HAL) {
            return ProdejVysledek.NeplatnyVstup(ChybaVstupu.CastkaQrMimoRozsah)
        }
        val pravidla = ValidaceProdeje.PravidlaDoplnku(zaokrouhleni = false, spropitne = true, maxSpropitne = ch)
        val pol = when (val v = ValidaceProdeje.polozky(polozky, celkem.hodnota, doplnek, pravidla)) {
            is ValidaceProdeje.Vysledek.Chyba -> return ProdejVysledek.NeplatnyVstup(v.chyba)
            is ValidaceProdeje.Vysledek.Ok -> v.polozky
        }
        overPredvolby(pol)?.let { return it }
        val castkaQr = celkem.hodnota - ch
        return transakce(poCommitu = { r -> core.rezervaceTohotoBehu.update { it + r.poradCis } }) {
            val p = with(pc) { prideleni(UcelCisla.QR, kontrola = { otevrena() }) }
            poPrideleni(p) { ok ->
                ciselnaRadaQueries.vlozitRezervaci(ok.porad, castkaQr, celkem.hodnota)
                pol.forEachIndexed { i, x ->
                    ciselnaRadaQueries.vlozitRezervacniPolozku(
                        ok.porad,
                        i + 1L,
                        x.nazev,
                        x.mnozstviTisicin,
                        x.cenaJednotkova.hodnota,
                        x.cenaCelkem.hodnota,
                        x.predvolba?.hodnota,
                    )
                }
                Interni.Ok(RezervaceQr(ok.porad, Halere(castkaQr), celkem, ok.k.ted), ok.stav)
            }
        }
    }

    override suspend fun zaplacenoQr(poradCis: String, celkem: Halere, castHotove: Halere): ProdejVysledek<NovaTrzba> {
        overQr(celkem, castHotove)?.let { return it }
        return transakce(poCommitu = {
            poRezervaci(poradCis)
        }) { zaplaceni(poradCis, celkem.hodnota, castHotove.hodnota) }
    }

    override suspend fun zrusQr(poradCis: String): ProdejVysledek<Unit> =
        transakce(poCommitu = { poRezervaci(poradCis) }) {
            // T2b bez predProdejem: zrušení nic neeviduje (docs/25 kap. 5.3)
            if (ciselnaRadaQueries.rezervace(poradCis).executeAsOneOrNull() == null) {
                Interni.Odmitnuto(ProdejVysledek.RezervaceNeplatna)
            } else if (ciselnaRadaQueries.zaplacenoPredRestartem(poradCis).executeAsOne()) {
                // REQ 22: zapsaný stisk Zaplaceno před restartem řady – platba mohla přijít, nezrušit
                Interni.Odmitnuto(ProdejVysledek.ZaplacenoPredRestartem)
            } else {
                propadniZrusenou(poradCis, core.ted())
                Interni.Ok(Unit)
            }
        }

    /** Zrušení otevřené rezervace: číslo propadne, položky pryč, audit `CISLO_PROPADLO`. */
    private fun PokladnaDb.propadniZrusenou(poradCis: String, ted: Long) {
        val duvod = if (poradCis in core.rezervaceTohotoBehu.load()) {
            DuvodPropadnuti.ZRUSENO
        } else {
            DuvodPropadnuti.NEDOKONCENO
        }
        check(ciselnaRadaQueries.propadnout(ted, duvod, poradCis).value == 1L) { "Rezervace se nezměnila" }
        ciselnaRadaQueries.smazatRezervacniPolozky(poradCis)
        AuditProdeje.cisloPropadlo(this, poradCis, duvod, ted)
    }

    // --- QR nepřišla, hotovost je převzatá (docs/50 kap. 2) ---

    override suspend fun zrusQrProdejHotove(poradCis: String): ProdejVysledek<NovaTrzba> =
        transakce(poCommitu = { poRezervaci(poradCis) }) {
            var hotove = 0L
            val kontrola = { _: KontextProdeje ->
                val r = ciselnaRadaQueries.rezervace(poradCis).executeAsOneOrNull()
                when {
                    r == null -> ProdejVysledek.RezervaceNeplatna

                    ciselnaRadaQueries.zaplacenoPredRestartem(poradCis).executeAsOne() ->
                        ProdejVysledek.ZaplacenoPredRestartem

                    else -> {
                        hotove = r.celkem - r.castka_qr
                        overPrevzatou(hotove)
                    }
                }
            }
            prodejPrevzate(poradCis, kontrola, { hotove }) { ted -> propadniZrusenou(poradCis, ted) }
        }

    override suspend fun odmitniPropadlouQrProdejHotove(poradCis: String): ProdejVysledek<NovaTrzba> {
        if (!AuditProdeje.platnePorad(poradCis)) return ProdejVysledek.RezervaceNeplatna
        return transakce(poCommitu = { core.prepocitejPropadleQr() }) {
            var hotove = 0L
            val kontrola = { _: KontextProdeje ->
                val (odmitnuti, r) = kontrolaPropadle(poradCis, 0, 0, zaevidovat = false)
                odmitnuti ?: if (r == null) {
                    ProdejVysledek.RezervaceNeplatna
                } else {
                    hotove = r.celkem - r.castkaQr
                    overPrevzatou(hotove)
                }
            }
            prodejPrevzate(poradCis, kontrola, { hotove }) { ted ->
                ciselnaRadaQueries.smazatRezervacniPolozky(poradCis) // číslo je uzavřené (PROPADLO)
                AuditProdeje.qrPoRestartuOdmitnuta(this, poradCis, ted)
            }
        }
    }

    private fun overPrevzatou(hotove: Long): ProdejVysledek<Nothing>? =
        if (hotove > 0) null else ProdejVysledek.NeplatnyVstup(ChybaVstupu.CastHotoveNeplatna)

    /**
     * Hotovostní tržba na převzatou část pod novým číslem (účel HOTOVE, bez položek). [hotove] je známé až po
     * [kontrola] (běží v `prideleni` před sestavením Dat); [uzavriPuvodni] vyřídí staré číslo QR.
     */
    private fun PokladnaDb.prodejPrevzate(
        puvodni: String,
        kontrola: (KontextProdeje) -> ProdejVysledek<Nothing>?,
        hotove: () -> Long,
        uzavriPuvodni: PokladnaDb.(ted: Long) -> Unit,
    ): Interni<NovaTrzba> {
        val sestav = { k: KontextProdeje, porad: String -> core.sestavData(k.pokladna, porad, k.ted, hotove()) }
        val p = with(pc) { prideleni(UcelCisla.HOTOVE, kontrola, sestav) }
        return poPrideleni(p) { ok ->
            uzavriPuvodni(ok.k.ted)
            val castky = Castky(TypTrzby.PRODEJ, hotove(), hotove(), 0)
            val id = vlozTrzbu(ok.k, ok.porad, ok.data!!, castky)
            AuditProdeje.hotovostZaQr(this, puvodni, ok.porad, ok.k.ted)
            val nova = NovaTrzba(
                TrzbaId(id),
                ok.porad,
                ok.k.ted,
                ok.k.varovani,
                Halere(castky.celk),
                castky.typ,
            )
            Interni.Ok(nova, ok.stav, TrzbaId(id))
        }
    }

    // --- QR zaplacená před restartem řady (docs/25 kap. 0.9; Q1, Q3–Q5 A) ---

    /**
     * Nové QR číslo nového Z a tržba v jedné transakci přes `prideleni`; `dat_trzby` = `uzavren` nového čísla = čas
     * stisku Zaplaceno (Q3 A), Data se stejným časem; vazba `QR_PO_RESTARTU`.
     */
    override suspend fun zaevidujPropadlouQr(
        poradCis: String,
        celkem: Halere,
        castHotove: Halere,
    ): ProdejVysledek<NovaTrzba> {
        val vstup = overQr(celkem, castHotove)
            ?: ProdejVysledek.RezervaceNeplatna.takeUnless { AuditProdeje.platnePorad(poradCis) }
        if (vstup != null) return vstup
        val ch = castHotove.hodnota
        return transakce(poCommitu = { core.prepocitejPropadleQr() }) {
            var puvodni: PropadlaPoRestartu? = null
            val kontrola = { _: KontextProdeje ->
                val (odmitnuti, r) = kontrolaPropadle(poradCis, celkem.hodnota, ch, zaevidovat = true)
                puvodni = r
                odmitnuti
            }
            // Data s časem stisku (kontrola běží v prideleni před sestavením Dat)
            val sestav = { k: KontextProdeje, porad: String ->
                core.sestavData(k.pokladna, porad, checkNotNull(puvodni).stisk, celkem.hodnota)
            }
            val p = with(pc) { prideleni(UcelCisla.QR, kontrola, sestav) }
            poPrideleni(p) { ok -> zaevidujPodNovym(ok, checkNotNull(puvodni), ch) }
        }
    }

    /** Q4 A: obsluha platbu odmítla – audit a smazání položek rezervace (částky zůstanou); bez přidělení čísla. */
    override suspend fun odmitniPropadlouQr(poradCis: String): ProdejVysledek<Unit> {
        if (!AuditProdeje.platnePorad(poradCis)) return ProdejVysledek.RezervaceNeplatna
        return transakce(poCommitu = { core.prepocitejPropadleQr() }) {
            val (odmitnuti, r) = kontrolaPropadle(poradCis, 0, 0, zaevidovat = false)
            if (odmitnuti != null || r == null) {
                Interni.Odmitnuto(odmitnuti ?: ProdejVysledek.RezervaceNeplatna)
            } else {
                ciselnaRadaQueries.smazatRezervacniPolozky(poradCis) // číslo je uzavřené (PROPADLO)
                AuditProdeje.qrPoRestartuOdmitnuta(this, poradCis, core.ted())
                Interni.Ok(Unit)
            }
        }
    }

    override suspend fun zaevidujQrPoObnove(poradCis: String): ProdejVysledek<NovaTrzba> {
        if (!AuditProdeje.platnePorad(poradCis)) return ProdejVysledek.RezervaceNeplatna
        return transakce(poCommitu = { core.prepocitejPropadleQr() }) {
            var puvodni: PropadlaPoRestartu? = null
            val kontrola = { _: KontextProdeje ->
                val (odmitnuti, r) = kontrolaPoObnove(poradCis)
                puvodni = r
                odmitnuti
            }
            val sestav = { k: KontextProdeje, porad: String ->
                val r = checkNotNull(puvodni)
                core.sestavData(k.pokladna, porad, r.stisk, r.celkem)
            }
            val p = with(pc) { prideleni(UcelCisla.QR, kontrola, sestav) }
            poPrideleni(p) { ok ->
                val r = checkNotNull(puvodni)
                val t = zaevidujPodNovym(ok, r, r.celkem - r.castkaQr, auditovat = false)
                AuditProdeje.qrPoObnoveZaevidovana(this, r.porad, ok.porad, ok.k.ted)
                odeberZaplacenou(r.porad)
                t
            }
        }
    }

    override suspend fun odmitniQrPoObnove(poradCis: String): ProdejVysledek<Unit> {
        if (!AuditProdeje.platnePorad(poradCis)) return ProdejVysledek.RezervaceNeplatna
        return transakce(poCommitu = { core.prepocitejPropadleQr() }) {
            val (odmitnuti, r) = kontrolaPoObnove(poradCis)
            if (odmitnuti != null || r == null) {
                Interni.Odmitnuto(odmitnuti ?: ProdejVysledek.RezervaceNeplatna)
            } else {
                ciselnaRadaQueries.smazatRezervacniPolozky(poradCis)
                AuditProdeje.qrPoObnoveOdmitnuta(this, poradCis, core.ted())
                odeberZaplacenou(poradCis)
                Interni.Ok(Unit)
            }
        }
    }

    /** Číslo je v seznamu `obnova.zaplacene_qr` a stále otevřená rezervace nic neblokuje. */
    private fun PokladnaDb.kontrolaPoObnove(porad: String): Pair<ProdejVysledek<Nothing>?, PropadlaPoRestartu?> {
        val zapl = ZaplacenaQr.parsuj(konfiguraceQueries.nastaveni(ZaplacenaQr.KLIC).executeAsOneOrNull())
            .firstOrNull { it.poradCis == porad }
        val r = ciselnaRadaQueries.propadlaPoObnove(porad).executeAsOneOrNull()
        return when {
            zapl == null || r == null -> ProdejVysledek.RezervaceNeplatna to null
            otevrena() != null -> otevrena() to null
            else -> null to PropadlaPoRestartu(porad, r.castka_qr, r.celkem, r.pridelen, zapl.cas)
        }
    }

    private fun PokladnaDb.odeberZaplacenou(porad: String) {
        val zbyva = ZaplacenaQr.parsuj(konfiguraceQueries.nastaveni(ZaplacenaQr.KLIC).executeAsOneOrNull())
            .filter { it.poradCis != porad }
        if (zbyva.isEmpty()) {
            konfiguraceQueries.smazatNastaveni(ZaplacenaQr.KLIC)
        } else {
            konfiguraceQueries.ulozitNastaveni(ZaplacenaQr.KLIC, ZaplacenaQr.format(zbyva))
        }
    }

    /** Způsobilá propadlá QR po restartu (číslo, částky, čas přidělení a stisku Zaplaceno). */
    private class PropadlaPoRestartu(
        val porad: String,
        val castkaQr: Long,
        val celkem: Long,
        val pridelen: Long,
        val stisk: Long,
    )

    /**
     * Způsobilost (shodně s triggerem `qr_po_restartu`): propadlo při volbě Z po `RESTART_RADY`, záznam stisku
     * Zaplaceno, dosud nevyřízeno (`UzVyrizeno`); u zaevidování navíc částky = rezervace a žádná otevřená rezervace.
     */
    @Suppress("ReturnCount") // každé odmítnutí s vlastním výsledkem
    private fun PokladnaDb.kontrolaPropadle(
        porad: String,
        celkem: Long,
        castHotove: Long,
        zaevidovat: Boolean,
    ): Pair<ProdejVysledek<Nothing>?, PropadlaPoRestartu?> {
        val r = ciselnaRadaQueries.propadlaPoRestartu(porad).executeAsOneOrNull()
        val stisk = r?.stisk ?: return ProdejVysledek.RezervaceNeplatna to null
        if (r.zaevidovano != null || r.odmitnuto) return ProdejVysledek.UzVyrizeno(r.zaevidovano) to null
        if (zaevidovat) {
            if (celkem != r.celkem || celkem - castHotove != r.castka_qr) return ProdejVysledek.NesouladCastky to null
            otevrena()?.let { return it to null }
        }
        return null to PropadlaPoRestartu(porad, r.castka_qr, r.celkem, r.pridelen, stisk)
    }

    /** Nová rezervace použitá s časem stisku, tržba, položky propadlé rezervace a audit vazby. */
    private fun PokladnaDb.zaevidujPodNovym(
        ok: Prideleni.Ok,
        r: PropadlaPoRestartu,
        castHotove: Long,
        auditovat: Boolean = true,
    ): Interni<NovaTrzba> {
        ciselnaRadaQueries.vlozitRezervaci(ok.porad, r.castkaQr, r.celkem)
        check(ciselnaRadaQueries.pouzitRezervaci(r.stisk, ok.porad).value == 1L) { "Rezervace se nezměnila" }
        val castky = Castky(TypTrzby.PRODEJ, r.celkem, castHotove, r.castkaQr)
        val id = vlozTrzbu(ok.k, ok.porad, ok.data!!, castky, datTrzby = r.stisk)
        ciselnaRadaQueries.rezervacniPolozky(r.porad).executeAsList().forEach {
            polozkaQueries.vlozit(
                id,
                it.poradi,
                it.nazev,
                it.mnozstvi_tisicin,
                it.cena_jednotkova,
                it.cena_celkem,
                it.predvolba_id,
            )
        }
        ciselnaRadaQueries.smazatRezervacniPolozky(r.porad) // číslo je uzavřené (PROPADLO), položky přešly do tržby
        if (auditovat) AuditProdeje.qrPoRestartuZaevidovana(this, ok.porad, r.porad, ok.k.ted)
        // DokoncenoPozde jako u T2a: čas stisku (dat_trzby) proti přidělení propadlého čísla
        val pozde = VarovaniProdeje.DokoncenoPozde(r.pridelen).takeIf { r.stisk - r.pridelen > POZDE_S }
        val trzba = NovaTrzba(
            TrzbaId(id),
            ok.porad,
            r.stisk,
            ok.k.varovani + listOfNotNull(pozde),
            Halere(castky.celk),
            castky.typ,
        )
        return Interni.Ok(trzba, ok.stav, TrzbaId(id))
    }

    // --- T3 ---

    override suspend fun storno(
        puvodni: TrzbaId,
        castka: Halere,
        zpusob: ZpusobVraceni,
        polozky: List<NovaPolozka>,
        doplnek: Doplnek?,
    ): ProdejVysledek<NovaTrzba> = zapornaTrzba(castka, zpusob, polozky, doplnek, Vazba.SVazbou(puvodni))

    // --- vratka bez vazby (docs/38 kap. 6) ---

    @Suppress("LongParameterList") // API podle docs/38 kap. 6.1
    override suspend fun vratkaBezVazby(
        castka: Halere,
        zpusob: ZpusobVraceni,
        duvod: DuvodBezVazby,
        puvodniPoradCis: String?,
        polozky: List<NovaPolozka>,
        doplnek: Doplnek?,
    ): ProdejVysledek<NovaTrzba> {
        // formát jako trigger trzba_storno, před transakcí (číslo dokladu se nespotřebuje)
        if (puvodniPoradCis != null && !ValidaceProdeje.puvodniCisloOk(duvod, puvodniPoradCis)) {
            return ProdejVysledek.NeplatnyVstup(ChybaVstupu.PuvodniCislo)
        }
        return zapornaTrzba(castka, zpusob, polozky, doplnek, Vazba.BezVazby(duvod, puvodniPoradCis))
    }

    /** Vazba záporné tržby (O10): storno prodeje této DB, nebo vratka bez vazby s důvodem a nepovinným číslem. */
    private sealed interface Vazba {
        class SVazbou(val puvodni: TrzbaId) : Vazba

        class BezVazby(val duvod: DuvodBezVazby, val puvodniPoradCis: String?) : Vazba
    }

    /**
     * T3 a vratka bez vazby (kap. 5.5, docs/38 kap. 6.2): jedna cesta – vstup před transakcí, pak `prideleni(STORNO)`
     * se všemi kontrolami prodeje; liší se jen kontrola vazby v transakci a sloupce vazby tržby.
     */
    @Suppress("ReturnCount") // neplatný vstup před transakcí
    private suspend fun zapornaTrzba(
        castka: Halere,
        zpusob: ZpusobVraceni,
        polozky: List<NovaPolozka>,
        doplnek: Doplnek?,
        vazba: Vazba,
    ): ProdejVysledek<NovaTrzba> {
        if (!ValidaceProdeje.castkaOk(castka)) return ProdejVysledek.NeplatnyVstup(ChybaVstupu.CastkaMimoRozsah)
        val pravidla = ValidaceProdeje.PravidlaDoplnku(zpusob == ZpusobVraceni.HOTOVE, spropitne = false, null)
        val pol = when (val v = ValidaceProdeje.polozky(polozky, -castka.hodnota, doplnek, pravidla)) {
            is ValidaceProdeje.Vysledek.Chyba -> return ProdejVysledek.NeplatnyVstup(v.chyba)
            is ValidaceProdeje.Vysledek.Ok -> v.polozky
        }
        overPredvolby(pol)?.let { return it }
        val celk = -castka.hodnota
        val hot = if (zpusob == ZpusobVraceni.HOTOVE) celk else 0
        val castky = Castky(TypTrzby.STORNO, celk, hot, celk - hot, vazba)
        return transakce {
            var odmitnuta = false
            val kontrola = { k: KontextProdeje ->
                when (vazba) {
                    is Vazba.SVazbou -> {
                        val (v, puvodniOdmitnuta) = kontrolaStorna(vazba.puvodni, castka.hodnota)
                        odmitnuta = puvodniOdmitnuta
                        v
                    }

                    is Vazba.BezVazby -> kontrolaBezVazby(k, vazba.puvodniPoradCis)
                }
            }
            val p = with(pc) { prideleni(UcelCisla.STORNO, kontrola = kontrola, sestavData = data(celk)) }
            poPrideleni(p) { ok ->
                val id = vlozTrzbu(ok.k, ok.porad, ok.data!!, castky)
                vlozPolozky(id, pol)
                val varovani = ok.k.varovani + listOfNotNull(VarovaniProdeje.PuvodniOdmitnuta.takeIf { odmitnuta })
                val nova = NovaTrzba(TrzbaId(id), ok.porad, ok.k.ted, varovani, Halere(castky.celk), castky.typ)
                Interni.Ok(nova, ok.stav, TrzbaId(id))
            }
        }
    }

    /** Kontrola storna (kap. 5.5) v transakci po `predProdejem`; druhá hodnota = původní tržba odmítnuta (P3 A). */
    private fun PokladnaDb.kontrolaStorna(puvodni: TrzbaId, castka: Long): Pair<ProdejVysledek<Nothing>?, Boolean> {
        val t = trzbaQueries.podleId(puvodni.hodnota).executeAsOneOrNull()
        val zbytek = t?.let { it.celk_trzba + trzbaQueries.sumaStoren(it.id).executeAsOne() }
        val duvod = when {
            t == null -> DuvodStorna.PUVODNI_NEEXISTUJE
            t.typ != TypTrzby.PRODEJ -> DuvodStorna.NENI_PRODEJ
            zbytek == null || castka > zbytek -> DuvodStorna.PREVYSUJE_ZBYTEK
            else -> null
        }
        return duvod?.let { ProdejVysledek.StornoNelze(it) } to (t?.stav_eet == StavEet.ODMITNUTA)
    }

    /**
     * Kontrola vratky bez vazby (docs/38 kap. 6.2) v transakci po `predProdejem` (před přidělením čísla):
     * - prodej k číslu (i propadlé QR zaevidované po restartu řady pod novým číslem) → `PRODEJ_V_POKLADNE` s jeho
     *   tržbou (storno z Historie); jiné číslo této DB (storno, vratka, QR bez tržby) → `CISLO_TETO_POKLADNY`;
     *   trigger `trzba_storno` to hlídá taky (fail-closed);
     * - budoucí číslo vlastní řady (`RRZ` z [k], pořadí nad maximem DB i trezoru) → `PuvodniCislo`: takové číslo tato
     *   pokladna teprve vydá (i číslo, které by dostala sama vratka). Čísla mezi posledním v DB a trezorem projdou
     *   (vydala je ztracená DB / restart řady).
     */
    private fun PokladnaDb.kontrolaBezVazby(k: KontextProdeje, puvodniPoradCis: String?): ProdejVysledek<Nothing>? {
        if (puvodniPoradCis == null) return null
        val prodej = trzbaQueries.prodejKCislu(puvodniPoradCis).executeAsOneOrNull()
        val teto = trzbaQueries.cisloVTetoDb(puvodniPoradCis).executeAsOne()
        return when {
            prodej != null -> ProdejVysledek.StornoNelze(DuvodStorna.PRODEJ_V_POKLADNE, TrzbaId(prodej))
            teto -> ProdejVysledek.StornoNelze(DuvodStorna.CISLO_TETO_POKLADNY)
            budouciVlastni(k, puvodniPoradCis) -> ProdejVysledek.NeplatnyVstup(ChybaVstupu.PuvodniCislo)
            else -> null
        }
    }

    /** 10 číslic s prefixem vlastní řady (rok a Z z [k] jako přidělení) a pořadím, které pokladna ještě nevydala. */
    private fun PokladnaDb.budouciVlastni(k: KontextProdeje, cislo: String): Boolean {
        val z = k.pokladna.z
        val prefix = PrideleniCisla.formatPoradCis(k.rok, z, 0).dropLast(DELKA_PORADI)
        val poradi = cislo.drop(prefix.length)
        val vlastni = cislo.length == prefix.length + DELKA_PORADI && cislo.startsWith(prefix) &&
            poradi.all { it in '0'..'9' }
        return vlastni && poradi.toLong() > with(pc) { maxVydanePoradi(k.rok, z) }
    }

    // --- čtení ---

    override suspend fun posledniTrzba(): ProdejVysledek<NovaTrzba?> = cteni {
        trzbaQueries.posledniTrzba().executeAsOneOrNull()?.let {
            NovaTrzba(TrzbaId(it.id), it.porad_cis, it.dat_trzby, emptyList(), Halere(it.celk_trzba), it.typ)
        }
    }

    override suspend fun otevrenaRezervace(): ProdejVysledek<RezervaceQr?> = cteni {
        ciselnaRadaQueries.otevrenaRezervace().executeAsList().firstNotNullOfOrNull { r ->
            if (r.castka_qr == null || r.celkem == null) {
                null
            } else {
                RezervaceQr(r.porad_cis, Halere(r.castka_qr), Halere(r.celkem), r.pridelen)
            }
        }
    }

    override suspend fun propadlaCisla(od: Long, doExkl: Long): ProdejVysledek<List<PropadleCislo>> = cteni {
        ciselnaRadaQueries.propadlaVObdobi(od, doExkl).executeAsList().map {
            PropadleCislo(
                it.porad_cis,
                checkNotNull(it.duvod_propadnuti),
                it.pridelen,
                checkNotNull(it.uzavren),
                it.castka_qr?.let(::Halere),
                it.celkem?.let(::Halere),
                poRestartu = it.po_restartu,
                zaevidovanoJako = it.zaevidovano_jako,
            )
        }
    }

    override suspend fun overCas(): ProdejVysledek<Unit> = transakce {
        with(pc) { overCasBezProdeje() }?.let { Interni.Odmitnuto(it) } ?: Interni.Ok(Unit)
    }

    override suspend fun potvrdCasTelefonu(token: TokenPotvrzeni): ProdejVysledek<Unit> {
        // potvrzení 2a se do paměti (`StavCasu`, spotřeba) dostane až po commitu (docs/29 kap. 3.2; bez „fantomu“)
        var nove: PotvrzeniOdchylky? = null
        return transakce(poCommitu = { nove?.let { core.hlidaniCasu.poPotvrzeni(it) } }) {
            nove = null
            with(pc) { potvrdCas(token) { nove = it } }?.let { Interni.Odmitnuto(it) } ?: Interni.Ok(Unit)
        }
    }

    // --- kostra ---

    /**
     * Kostra prodejní transakce (kap. 3.2): `JEN_OVERENI` nic; v PRODUKCI stav řady z trezoru předem (IO, mimo
     * dispečer); transakce i kroky po commitu v `NonCancellable` na `zapis.dispatcher` pod `brana.operace`.
     * Po commitu vždy `Ok`, i když selže háček nebo zápis do trezoru. Výjimka v transakci = rollback.
     */
    private suspend fun <T> transakce(
        poCommitu: (T) -> Unit = {},
        blok: PokladnaDb.() -> Interni<T>,
    ): ProdejVysledek<T> {
        if (core.rezim == RezimDb.JEN_OVERENI) return ProdejVysledek.JenOvereni
        core.stavRady.nactiJednou()
        return try {
            withContext(core.zapis.dispatcher + NonCancellable) {
                core.brana.operace {
                    when (val r = core.zapis.zapisovaTransakce(blok)) {
                        is Interni.Restart -> {
                            // _rozhodnuti jen na dispečeru; audit RESTART_RADY je commitnutý
                            krokPoCommitu("restart") { core.vystavRestartRady(r.rozdil) }
                            ProdejVysledek.RestartRady
                        }

                        is Interni.Odmitnuto -> r.vysledek

                        is Interni.Ok -> {
                            r.stav?.let { s -> krokPoCommitu("stav") { core.stavRady.poCommitu(s) } }
                            r.trzba?.let { id -> krokPoCommitu("hacek") { core.poVznikuTrzby.poVzniku(id) } }
                            krokPoCommitu("po") { poCommitu(r.hodnota) }
                            ProdejVysledek.Ok(r.hodnota) // po commitu VŽDY Ok (oponent 1)
                        }
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e // na výstupu withContext: commit a kroky po něm proběhly, ztratí se jen návratová hodnota
        } catch (e: ZarizeniNeovereneException) {
            ProdejVysledek.ZarizeniNeovereno(e.duvod)
        } catch (@Suppress("SwallowedException") e: DbZavrenaException) {
            ProdejVysledek.DbNedostupna(core.zdravi.value)
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            // rollback proběhl; zpráva SQLite může nést hodnoty → jen typ
            core.log?.w { "Prodej selhal: ${e::class.simpleName}" }
            if (core.zdravi.value != ZdraviDb.OK) {
                ProdejVysledek.DbNedostupna(core.zdravi.value)
            } else {
                ProdejVysledek.Chyba(e::class.simpleName ?: "?", jePlneUloziste(e))
            }
        }
    }

    /** Krok po commitu: nikdy neblokuje výsledek; selhání jen do logu (typ). */
    private inline fun krokPoCommitu(nazev: String, blok: () -> Unit) {
        try {
            blok()
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            core.log?.w { "Po commitu ($nazev): ${e::class.simpleName}" }
        }
    }

    /**
     * Zadaná předvolba musí existovat (archivovaná také; předvolba se nemaže). Čte se před transakcí, takže odmítnutí
     * nespotřebuje číslo dokladu ani nezaloží rezervaci; neexistující id je [ChybaVstupu.Polozka] (index položky).
     */
    private suspend fun overPredvolby(pol: List<NovaPolozka>): ProdejVysledek<Nothing>? {
        if (pol.none { it.predvolba != null }) return null
        val r = cteni {
            pol.indexOfFirst { p ->
                p.predvolba != null && predvolbaQueries.podleId(p.predvolba.hodnota).executeAsOneOrNull() == null
            }
        }
        return when (r) {
            is ProdejVysledek.Ok -> r.hodnota.takeIf { it >= 0 }
                ?.let { ProdejVysledek.NeplatnyVstup(ChybaVstupu.Polozka(it)) }

            is ProdejVysledek.DbNedostupna -> r

            else -> ProdejVysledek.Chyba("Predvolba")
        }
    }

    /**
     * Čtení přes dispečer a bránu (bezpecak N6). Chyba je typovaná (`DbNedostupna`/`Chyba`), nikdy prázdný
     * výsledek – „žádná tržba“ by UI vedlo k dvojímu prodeji (oponent S2). Ven propadá jen zrušení.
     */
    private suspend fun <T> cteni(blok: PokladnaDb.() -> T): ProdejVysledek<T> = try {
        ProdejVysledek.Ok(
            withContext(core.zapis.dispatcher) { core.brana.operace { core.brana.hlidej { core.db.blok() } } },
        )
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("SwallowedException") e: DbZavrenaException) {
        ProdejVysledek.DbNedostupna(core.zdravi.value)
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        // zpráva SQLite může nést hodnoty → jen typ
        core.log?.w { "Čtení prodeje selhalo: ${e::class.simpleName}" }
        if (core.zdravi.value != ZdraviDb.OK) {
            ProdejVysledek.DbNedostupna(core.zdravi.value)
        } else {
            ProdejVysledek.Chyba(e::class.simpleName ?: "?")
        }
    }

    private fun <T> poPrideleni(p: Prideleni, dal: (Prideleni.Ok) -> Interni<T>): Interni<T> = when (p) {
        is Prideleni.Ok -> dal(p)
        is Prideleni.Restart -> Interni.Restart(p.rozdil)
        is Prideleni.Odmitnuto -> Interni.Odmitnuto(p.vysledek)
    }

    /** Sestavení Dat pro přidělení (injektovatelné v testech přes `core.sestavData`). */
    private fun data(celk: Long): (KontextProdeje, String) -> String? =
        { k, porad -> core.sestavData(k.pokladna, porad, k.ted, celk) }

    private fun PokladnaDb.otevrena(): ProdejVysledek<Nothing>? =
        ciselnaRadaQueries.otevrenaRezervace().executeAsList().firstOrNull()?.let {
            ProdejVysledek.RezervaceExistuje(it.porad_cis)
        }

    private fun overQr(celkem: Halere, castHotove: Halere): ProdejVysledek<Nothing>? = when {
        !ValidaceProdeje.castkaOk(celkem) -> ProdejVysledek.NeplatnyVstup(ChybaVstupu.CastkaMimoRozsah)
        castHotove.hodnota !in 0 until celkem.hodnota -> ProdejVysledek.NeplatnyVstup(ChybaVstupu.CastHotoveNeplatna)
        else -> null
    }

    /** T2a (kap. 5.3): predProdejem → rezervace → kontrola proti trezoru → částky → Data → tržba. */
    @Suppress("ReturnCount", "CyclomaticComplexMethod") // kroky T2a v pořadí kap. 5.3, každý s vlastním výsledkem
    private fun PokladnaDb.zaplaceni(porad: String, celkem: Long, castHotove: Long): Interni<NovaTrzba> {
        // Q7 A: trvající RESTART_RADY (zjištěný při otevření nebo jiným prodejem) – jen záznam stisku, bez predProdejem
        // (čteno na dispečeru v transakci, bez TOCTOU; jiné rozhodnutí dál zastaví predProdejem)
        if (core.prostredi == EetEnvironment.PRODUKCE &&
            core.rozhodnutiZarizeni.value?.duvod == DuvodRozhodnuti.RESTART_RADY
        ) {
            return Interni.Odmitnuto(stiskPriRestartu(porad))
        }
        val k = when (val pp = with(pc) { predProdejem() }) { // [MERGE]
            is Predprodej.Odmitnuto -> return Interni.Odmitnuto(pp.vysledek)

            is Predprodej.Ok -> pp.k
        }
        val r = ciselnaRadaQueries.rezervace(porad).executeAsOneOrNull()
            ?: return Interni.Odmitnuto(ProdejVysledek.RezervaceNeplatna)
        // [MERGE] (oponent 3): rezervace ze starší kopie DB
        with(pc) { overRezervaciProtiTrezoru(r.rok.toInt(), r.zarizeni.toInt(), k.ted) }?.let {
            // Q3 A: obsluha stiskla Zaplaceno – záznam stisku (čas = dat_trzby při pozdějším zaevidování pod novým
            // číslem); commitne se s auditem RESTART_RADY, zapisuje se jednou
            if (!ciselnaRadaQueries.zaplacenoPredRestartem(porad).executeAsOne()) {
                AuditProdeje.zaplacenoPredRestartem(this, porad, k.ted, with(pc) { cteniTrezoruSelhalo() })
            }
            return Interni.Restart(it)
        }
        if (celkem != r.celkem || celkem - castHotove != r.castka_qr) {
            return Interni.Odmitnuto(ProdejVysledek.NesouladCastky)
        }
        val data = core.sestavData(k.pokladna, porad, k.ted, celkem)
            ?: return Interni.Odmitnuto(ProdejVysledek.NeplatnaData) // rezervace zůstává
        check(ciselnaRadaQueries.pouzitRezervaci(k.ted, porad).value == 1L) { "Rezervace se nezměnila" }
        val castky = Castky(TypTrzby.PRODEJ, celkem, castHotove, r.castka_qr)
        val id = vlozTrzbu(k, porad, data, castky)
        ciselnaRadaQueries.rezervacniPolozky(porad).executeAsList().forEach {
            polozkaQueries.vlozit(
                id,
                it.poradi,
                it.nazev,
                it.mnozstvi_tisicin,
                it.cena_jednotkova,
                it.cena_celkem,
                it.predvolba_id,
            )
        }
        ciselnaRadaQueries.smazatRezervacniPolozky(porad)
        val pozde = VarovaniProdeje.DokoncenoPozde(r.pridelen).takeIf { k.ted - r.pridelen > POZDE_S }
        val nova = NovaTrzba(
            TrzbaId(id),
            porad,
            k.ted,
            k.varovani + listOfNotNull(pozde),
            Halere(castky.celk),
            castky.typ,
        )
        return Interni.Ok(nova, trzba = TrzbaId(id))
    }

    /**
     * Q7 A: Zaplaceno při trvajícím `RESTART_RADY` – kontrola hodin (stejné vstupy jako `predProdejem`, nevěrohodný čas
     * → nic se nezapíše), rezervace musí být `REZERVOVANO`, pak záznam stisku `QR_PO_RESTARTU("zaplaceno;porad=…")`
     * jen jednou (commitne se i s výsledkem `RestartRady`); selhalo-li v tomto běhu čtení trezoru, zapíše se hned za
     * stisk i `NEVEROHODNY_CAS("qr;porad=…;hodiny=NEUPLNE")` (Q6 A, jen při zápisu stisku). Částky se nekontrolují –
     * stejně jako v T2a, kde restart vyjde před kontrolou částek; zkontroluje je až `zaevidujPropadlouQr`.
     */
    @Suppress("ReturnCount") // hodiny / rezervace / zapsáno – každé s vlastním výsledkem
    private fun PokladnaDb.stiskPriRestartu(porad: String): ProdejVysledek<Nothing> {
        val ted = core.ted() // tentýž čas pro kontrolu hodin i záznam stisku (kontrolor N1)
        with(pc) { hodinyBezAuditu(ted) }?.let { return it }
        if (ciselnaRadaQueries.rezervace(porad).executeAsOneOrNull() == null) return ProdejVysledek.RezervaceNeplatna
        if (!ciselnaRadaQueries.zaplacenoPredRestartem(porad).executeAsOne()) {
            // Q6 A: selhalo-li čtení trezoru, AuditProdeje zapíše hned za stisk i `hodiny=NEUPLNE`
            AuditProdeje.zaplacenoPredRestartem(this, porad, ted, with(pc) { cteniTrezoruSelhalo() })
        }
        return ProdejVysledek.RestartRady
    }

    /** Po dokončení nebo zrušení rezervace: odebrat ze snímku běhu a přepočítat `NedokoncenaQr`. */
    private fun poRezervaci(porad: String) {
        core.rezervaceTohotoBehu.update { it - porad }
        core.prepocitejNedokonceneQr()
    }

    /** Rozpad tržby: [celk] = `celk_trzba`, [hot] + [qr] = [celk]; [vazba] jen storno (s vazbou nebo bez vazby). */
    private class Castky(val typ: TypTrzby, val celk: Long, val hot: Long, val qr: Long, val vazba: Vazba? = null)

    /** [datTrzby] = `k.ted`, jen QR po restartu čas stisku Zaplaceno (Q3 A). */
    private fun PokladnaDb.vlozTrzbu(
        k: KontextProdeje,
        porad: String,
        data: String,
        c: Castky,
        datTrzby: Long = k.ted,
    ): Long {
        val p = k.pokladna
        val v = c.vazba
        val puvodni = (v as? Vazba.SVazbou)?.puvodni?.hodnota
        val duvodBezVazby = (v as? Vazba.BezVazby)?.duvod
        // O10: storno s vazbou nese číslo prodeje (trzba_storno ho vyžaduje; předpoklad převodu N11), vratka bez vazby
        // nepovinné číslo ze vstupu
        val puvodniPorad = when (v) {
            null -> null
            is Vazba.SVazbou -> trzbaQueries.podleId(v.puvodni.hodnota).executeAsOne().porad_cis
            is Vazba.BezVazby -> v.puvodniPoradCis
        }
        trzbaQueries.vlozit(
            core.prostredi,
            c.typ,
            porad,
            p.eicPopl,
            p.idJednotky.toLong(),
            p.idPokl,
            datTrzby,
            c.celk,
            c.hot,
            c.qr,
            data,
            puvodni,
            duvodBezVazby,
            puvodniPorad,
            k.ted,
        )
        return trzbaQueries.vlozenoId().executeAsOne()
    }

    private fun PokladnaDb.vlozPolozky(trzba: Long, pol: List<NovaPolozka>) {
        pol.forEachIndexed { i, x ->
            polozkaQueries.vlozit(
                trzba,
                i + 1L,
                x.nazev,
                x.mnozstviTisicin,
                x.cenaJednotkova.hodnota,
                x.cenaCelkem.hodnota,
                x.predvolba?.hodnota,
            )
        }
    }

    private companion object {
        /** QR dokončena víc než 1 h po přidělení → varování (kontrolor 5). */
        const val POZDE_S = 3_600L

        /** Číslic pořadí v `RRZNNNNNNN` (R8). */
        const val DELKA_PORADI = 7
    }
}
