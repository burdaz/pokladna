@file:OptIn(ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.core.prodej

import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.RozdilRady
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.db.DbZavrenaException
import cz.ok3nko.pokladna.core.db.PokladnaDb
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.model.Doplnek
import cz.ok3nko.pokladna.core.model.DuvodPropadnuti
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.NovaPolozka
import cz.ok3nko.pokladna.core.model.StavEet
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.TypTrzby
import cz.ok3nko.pokladna.core.model.UcelCisla
import cz.ok3nko.pokladna.core.model.ZpusobVraceni
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.rada.KontextProdeje
import cz.ok3nko.pokladna.core.rada.Predprodej
import cz.ok3nko.pokladna.core.rada.Prideleni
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
@Suppress("TooManyFunctions") // jedna služba = jeden soubor (kontroly Z15, Z15b hlídají cestu prodej/)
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
        return transakce {
            val p = with(pc) { prideleni(UcelCisla.HOTOVE, sestavData = data(celkem.hodnota)) }
            poPrideleni(p) { ok ->
                val id =
                    vlozTrzbu(ok.k, ok.porad, ok.data!!, Castky(TypTrzby.PRODEJ, celkem.hodnota, celkem.hodnota, 0))
                vlozPolozky(id, pol)
                Interni.Ok(NovaTrzba(TrzbaId(id), ok.porad, ok.k.ted, ok.k.varovani), ok.stav, TrzbaId(id))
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
        overQr(celkem, castHotove)?.let { return it }
        val ch = castHotove.hodnota
        val pravidla = ValidaceProdeje.PravidlaDoplnku(zaokrouhleni = false, spropitne = true, maxSpropitne = ch)
        val pol = when (val v = ValidaceProdeje.polozky(polozky, celkem.hodnota, doplnek, pravidla)) {
            is ValidaceProdeje.Vysledek.Chyba -> return ProdejVysledek.NeplatnyVstup(v.chyba)
            is ValidaceProdeje.Vysledek.Ok -> v.polozky
        }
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
            } else {
                val duvod = if (poradCis in core.rezervaceTohotoBehu.load()) {
                    DuvodPropadnuti.ZRUSENO
                } else {
                    DuvodPropadnuti.NEDOKONCENO
                }
                val ted = core.ted()
                check(ciselnaRadaQueries.propadnout(ted, duvod, poradCis).value == 1L) { "Rezervace se nezměnila" }
                ciselnaRadaQueries.smazatRezervacniPolozky(poradCis)
                AuditProdeje.cisloPropadlo(this, poradCis, duvod, ted)
                Interni.Ok(Unit)
            }
        }

    /** Q1 A (docs/25 kap. 0.9): QR zaplacená před restartem řady → nové číslo nového Z a tržba v jedné transakci. */
    override suspend fun zaevidujPropadlouQr(
        poradCis: String,
        celkem: Halere,
        castHotove: Halere,
    ): ProdejVysledek<NovaTrzba> {
        val vstup = overQr(celkem, castHotove)
            ?: ProdejVysledek.RezervaceNeplatna.takeUnless { AuditProdeje.platnePorad(poradCis) }
        if (vstup != null) return vstup
        val ch = castHotove.hodnota
        return transakce {
            var puvodni: PropadlaRezervace? = null
            val kontrola = { _: KontextProdeje ->
                val (odmitnuti, r) = kontrolaPropadle(poradCis, celkem.hodnota, ch)
                puvodni = r
                odmitnuti
            }
            val p = with(pc) { prideleni(UcelCisla.QR, kontrola, data(celkem.hodnota)) }
            poPrideleni(p) { ok -> zaevidujPodNovym(ok, checkNotNull(puvodni), ch) }
        }
    }

    /** Propadlá rezervace k zaevidování (číslo, částky, čas přidělení). */
    private class PropadlaRezervace(val porad: String, val castkaQr: Long, val celkem: Long, val pridelen: Long)

    /**
     * Kontrola po `predProdejem` (Q1 A): číslo propadlé při volbě Z po `RESTART_RADY` (audit `;restart=1`), dosud
     * nezaevidované, částky = rezervace, žádná otevřená rezervace (nové číslo je QR).
     */
    @Suppress("ReturnCount") // každé odmítnutí s vlastním výsledkem
    private fun PokladnaDb.kontrolaPropadle(
        porad: String,
        celkem: Long,
        castHotove: Long,
    ): Pair<ProdejVysledek<Nothing>?, PropadlaRezervace?> {
        val r = ciselnaRadaQueries.propadlaRezervace(porad).executeAsOneOrNull()
            ?: return ProdejVysledek.RezervaceNeplatna to null
        val detail = AuditProdeje.detailPropadnuti(porad, DuvodPropadnuti.NEDOKONCENO, poRestartu = true)
        if (!udalostQueries.propadloPoRestartu(detail).executeAsOne()) return ProdejVysledek.RezervaceNeplatna to null
        if (udalostQueries.opravaPlatbyK(porad).executeAsOne()) return ProdejVysledek.UzZaevidovano(porad) to null
        if (celkem != r.celkem || celkem - castHotove != r.castka_qr) return ProdejVysledek.NesouladCastky to null
        otevrena()?.let { return it to null }
        return null to PropadlaRezervace(porad, r.castka_qr, r.celkem, r.pridelen)
    }

    /** Nová rezervace hned použitá, tržba, položky propadlé rezervace a audit vazby `OPRAVA_PLATBY`. */
    private fun PokladnaDb.zaevidujPodNovym(
        ok: Prideleni.Ok,
        r: PropadlaRezervace,
        castHotove: Long,
    ): Interni<NovaTrzba> {
        ciselnaRadaQueries.vlozitRezervaci(ok.porad, r.castkaQr, r.celkem)
        check(ciselnaRadaQueries.pouzitRezervaci(ok.k.ted, ok.porad).value == 1L) { "Rezervace se nezměnila" }
        val id = vlozTrzbu(ok.k, ok.porad, ok.data!!, Castky(TypTrzby.PRODEJ, r.celkem, castHotove, r.castkaQr))
        ciselnaRadaQueries.rezervacniPolozky(r.porad).executeAsList().forEach {
            polozkaQueries.vlozit(id, it.poradi, it.nazev, it.mnozstvi_tisicin, it.cena_jednotkova, it.cena_celkem)
        }
        ciselnaRadaQueries.smazatRezervacniPolozky(r.porad) // číslo je uzavřené (PROPADLO), položky přešly do tržby
        AuditProdeje.opravaPlatby(this, ok.porad, r.porad, ok.k.ted)
        val pozde = VarovaniProdeje.DokoncenoPozde(r.pridelen).takeIf { ok.k.ted - r.pridelen > POZDE_S }
        val trzba = NovaTrzba(TrzbaId(id), ok.porad, ok.k.ted, ok.k.varovani + listOfNotNull(pozde))
        return Interni.Ok(trzba, ok.stav, TrzbaId(id))
    }

    // --- T3 ---

    @Suppress("ReturnCount") // neplatný vstup před transakcí
    override suspend fun storno(
        puvodni: TrzbaId,
        castka: Halere,
        zpusob: ZpusobVraceni,
        polozky: List<NovaPolozka>,
        doplnek: Doplnek?,
    ): ProdejVysledek<NovaTrzba> {
        if (!ValidaceProdeje.castkaOk(castka)) return ProdejVysledek.NeplatnyVstup(ChybaVstupu.CastkaMimoRozsah)
        val pravidla = ValidaceProdeje.PravidlaDoplnku(zpusob == ZpusobVraceni.HOTOVE, spropitne = false, null)
        val pol = when (val v = ValidaceProdeje.polozky(polozky, -castka.hodnota, doplnek, pravidla)) {
            is ValidaceProdeje.Vysledek.Chyba -> return ProdejVysledek.NeplatnyVstup(v.chyba)
            is ValidaceProdeje.Vysledek.Ok -> v.polozky
        }
        val celk = -castka.hodnota
        val castky = if (zpusob == ZpusobVraceni.HOTOVE) {
            Castky(TypTrzby.STORNO, celk, celk, 0, puvodni.hodnota)
        } else {
            Castky(TypTrzby.STORNO, celk, 0, celk, puvodni.hodnota)
        }
        return transakce {
            var odmitnuta = false
            val p = with(pc) {
                prideleni(
                    UcelCisla.STORNO,
                    kontrola = { kontrolaStorna(puvodni, castka.hodnota).also { odmitnuta = it.second }.first },
                    sestavData = data(celk),
                )
            }
            poPrideleni(p) { ok ->
                val id = vlozTrzbu(ok.k, ok.porad, ok.data!!, castky)
                vlozPolozky(id, pol)
                val varovani = ok.k.varovani + listOfNotNull(VarovaniProdeje.PuvodniOdmitnuta.takeIf { odmitnuta })
                Interni.Ok(NovaTrzba(TrzbaId(id), ok.porad, ok.k.ted, varovani), ok.stav, TrzbaId(id))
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

    // --- čtení ---

    override suspend fun posledniTrzba(): ProdejVysledek<NovaTrzba?> = cteni {
        trzbaQueries.posledniTrzba().executeAsOneOrNull()?.let {
            NovaTrzba(TrzbaId(it.id), it.porad_cis, it.dat_trzby, emptyList())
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
            )
        }
    }

    override suspend fun potvrdCasTelefonu(token: TokenPotvrzeni): ProdejVysledek<Unit> = transakce {
        with(pc) { potvrdCas(token) }?.let { Interni.Odmitnuto(it) } ?: Interni.Ok(Unit)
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
                ProdejVysledek.Chyba(e::class.simpleName ?: "?")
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
    @Suppress("ReturnCount") // kroky T2a v pořadí kap. 5.3, každý s vlastním výsledkem
    private fun PokladnaDb.zaplaceni(porad: String, celkem: Long, castHotove: Long): Interni<NovaTrzba> {
        val k = when (val pp = with(pc) { predProdejem() }) { // [MERGE]
            is Predprodej.Odmitnuto -> return Interni.Odmitnuto(pp.vysledek)

            is Predprodej.Ok -> pp.k
        }
        val r = ciselnaRadaQueries.rezervace(porad).executeAsOneOrNull()
            ?: return Interni.Odmitnuto(ProdejVysledek.RezervaceNeplatna)
        // [MERGE] (oponent 3): rezervace ze starší kopie DB
        with(pc) { overRezervaciProtiTrezoru(r.rok.toInt(), r.zarizeni.toInt(), k.ted) }?.let {
            return Interni.Restart(it)
        }
        if (celkem != r.celkem || celkem - castHotove != r.castka_qr) {
            return Interni.Odmitnuto(ProdejVysledek.NesouladCastky)
        }
        val data = core.sestavData(k.pokladna, porad, k.ted, celkem)
            ?: return Interni.Odmitnuto(ProdejVysledek.NeplatnaData) // rezervace zůstává
        check(ciselnaRadaQueries.pouzitRezervaci(k.ted, porad).value == 1L) { "Rezervace se nezměnila" }
        val id = vlozTrzbu(k, porad, data, Castky(TypTrzby.PRODEJ, celkem, castHotove, r.castka_qr))
        ciselnaRadaQueries.rezervacniPolozky(porad).executeAsList().forEach {
            polozkaQueries.vlozit(id, it.poradi, it.nazev, it.mnozstvi_tisicin, it.cena_jednotkova, it.cena_celkem)
        }
        ciselnaRadaQueries.smazatRezervacniPolozky(porad)
        val pozde = VarovaniProdeje.DokoncenoPozde(r.pridelen).takeIf { k.ted - r.pridelen > POZDE_S }
        return Interni.Ok(NovaTrzba(TrzbaId(id), porad, k.ted, k.varovani + listOfNotNull(pozde)), trzba = TrzbaId(id))
    }

    /** Po dokončení nebo zrušení rezervace: odebrat ze snímku běhu a přepočítat `NedokoncenaQr`. */
    private fun poRezervaci(porad: String) {
        core.rezervaceTohotoBehu.update { it - porad }
        core.prepocitejNedokonceneQr()
    }

    /** Rozpad tržby: [celk] = `celk_trzba`, [hot] + [qr] = [celk]; [puvodni] jen storno. */
    private class Castky(val typ: TypTrzby, val celk: Long, val hot: Long, val qr: Long, val puvodni: Long? = null)

    private fun PokladnaDb.vlozTrzbu(k: KontextProdeje, porad: String, data: String, c: Castky): Long {
        val p = k.pokladna
        trzbaQueries.vlozit(
            core.prostredi,
            c.typ,
            porad,
            p.eicPopl,
            p.idJednotky.toLong(),
            p.idPokl,
            k.ted,
            c.celk,
            c.hot,
            c.qr,
            data,
            c.puvodni,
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
            )
        }
    }

    private companion object {
        /** QR dokončena víc než 1 h po přidělení → varování (kontrolor 5). */
        const val POZDE_S = 3_600L
    }
}
