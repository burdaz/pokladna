package cz.ok3nko.pokladna.core.uzaverka

import cz.ok3nko.eet.format.PragueTime
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.db.DbZavrenaException
import cz.ok3nko.pokladna.core.db.PokladnaDb
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.fronta.FrontaEet
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.core.model.TrzbaId
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import cz.ok3nko.pokladna.core.db.Uzaverka as RadekUzaverky

/**
 * Implementace [Uzaverky] (docs/35 kap. 6). Zápisový label `uzaverkaQueries.vlozit` jen tady. `uzavri` běží v jedné
 * zápisové transakci: rozsah, součty i stav fronty (lhůty a blokace se stejným `tedRef`, 0.1a) se čtou v ní.
 */
@Suppress("TooManyFunctions") // jedna služba = jeden soubor
internal class UzaverkyDb(private val core: PokladnaCore) : Uzaverky {
    override suspend fun prehled(od: Long, doExkl: Long): UzaverkaVysledek<SouhrnTrzeb> {
        if (od >= doExkl) return UzaverkaVysledek.NeplatnyVstup(listOf("obdobi"))
        return osetri {
            UzaverkaVysledek.Ok(
                cti {
                    val p = ciselnaRadaQueries.pocetPropadlychVObdobi(od, doExkl).executeAsOne().toInt()
                    trzbaQueries.souhrnObdobi(od, doExkl, ::souhrn).executeAsOne().let { it(p) }
                },
            )
        }
    }

    override suspend fun prehledDne(ted: Long): UzaverkaVysledek<SouhrnTrzeb> {
        val od = zacatekDne(ted)
        return prehled(od, zacatekDne(od + DEN_S + DEN_S / 2))
    }

    override suspend fun navrh(limitDoslani: Duration?): UzaverkaVysledek<NavrhUzaverky> {
        if (core.rezim == RezimDb.JEN_OVERENI) return UzaverkaVysledek.JenOvereni
        return osetri {
            // doslání je nepovinné: výsledek dávky návrh neovlivní, nehází (kromě zrušení volajícího);
            // výchozí limit se čte z DB, proto je uvnitř `osetri`
            core.fronta.zpracuj(Spoustec.UZAVERKA, limitDoslani ?: vychoziLimit())
            val n = cti {
                val po = uzaverkaQueries.posledni().executeAsOneOrNull()
                val rozsah = rozsah(po)
                val p = ciselnaRadaQueries.pocetPropadlychOd(po?.vytvoreno ?: 0, core.ted()).executeAsOne().toInt()
                val s = trzbaQueries.souhrnRozsahu(rozsah.first, rozsah.second, ::souhrn).executeAsOne()(p)
                val nepotvrzene = trzbaQueries.nepotvrzeneVRozsahu(rozsah.first, rozsah.second, MAX_NEPOTVRZENYCH)
                    .executeAsList()
                    .map { TrzbaKratce(TrzbaId(it.id), it.porad_cis, it.stav_eet, Halere(it.celk_trzba), it.dat_trzby) }
                NavrhUzaverky(
                    rozsah.first,
                    rozsah.second,
                    po?.id ?: 0L,
                    s,
                    nepotvrzene,
                    core.fronta.stav.value,
                    po?.hotovost_konec?.let(::Halere),
                )
            }
            UzaverkaVysledek.Ok(n)
        }
    }

    @Suppress("ReturnCount") // strážní podmínky před zápisem
    override suspend fun uzavri(
        navrh: NavrhUzaverky,
        hotovostPocatek: Halere?,
        hotovostKonec: Halere?,
    ): UzaverkaVysledek<Uzaverka> {
        if (core.rezim == RezimDb.JEN_OVERENI) return UzaverkaVysledek.JenOvereni
        val neplatna = listOfNotNull(
            "hotovostPocatek".takeIf { !hotovostOk(hotovostPocatek) },
            "hotovostKonec".takeIf { !hotovostOk(hotovostKonec) },
        )
        if (neplatna.isNotEmpty()) return UzaverkaVysledek.NeplatnyVstup(neplatna)
        return osetri {
            core.zapis.zapis {
                otevrenaRezervace()?.let { return@zapis UzaverkaVysledek.OtevrenaRezervace(it) }
                val ted = core.ted()
                val posledni = uzaverkaQueries.posledni().executeAsOneOrNull()
                val rozsah = rozsah(posledni)
                if (rozsah.first != navrh.trzbaPo || rozsah.second != navrh.trzbaDo ||
                    (posledni?.id ?: 0L) != navrh.posledniId
                ) {
                    return@zapis UzaverkaVysledek.Neaktualni
                }
                val od = posledni?.vytvoreno ?: 0
                val propadlych = ciselnaRadaQueries.pocetPropadlychOd(od, ted).executeAsOne().toInt()
                val s = trzbaQueries.souhrnRozsahu(rozsah.first, rozsah.second, ::souhrn).executeAsOne()(propadlych)
                // stejný rozsah, jiná data (roční mazání po návrhu): neuzavírat součty, které obsluha neviděla
                if (soucty(s) != soucty(navrh.souhrn)) return@zapis UzaverkaVysledek.Neaktualni
                val fronta = with(core.frontaImpl) { podkladyUzaverky(ted) }
                // křížová kontrola eet × fronta: jen log (náprava D1 nebo souběh smí rozdíl způsobit, CHECK není)
                if (s.eetCeka > fronta.ceka || s.eetOdmitnuto > fronta.odmitnuto) {
                    core.log?.w { "Uzávěrka: EET rozsahu (${s.eetCeka}/${s.eetOdmitnuto}) nad frontou" }
                }
                val blokace = fronta.blokace.map { it.name }.sorted().joinToString(",").ifEmpty { null }
                uzaverkaQueries.vlozit(
                    ted, rozsah.first, rozsah.second, s.casOd, s.casDo, s.pocetProdeju.toLong(), s.pocetStoren.toLong(),
                    s.prodejHotove.hodnota, s.prodejQr.hodnota, s.stornoHotove.hodnota, s.stornoPrevod.hodnota,
                    s.vratkyBezVazby.hodnota, s.pocetPropadlych.toLong(), s.eetPotvrzeno.toLong(), s.eetCeka.toLong(),
                    s.eetOdmitnuto.toLong(), fronta.ceka.toLong(), fronta.odmitnuto.toLong(), fronta.po24h.toLong(),
                    fronta.po48h.toLong(), blokace, hotovostPocatek?.hodnota, hotovostKonec?.hodnota, VERZE.toLong(),
                )
                val id = uzaverkaQueries.vlozenoId().executeAsOne()
                UzaverkaVysledek.Ok(model(checkNotNull(uzaverkaQueries.podleId(id).executeAsOneOrNull())))
            }
        }
    }

    override suspend fun seznam(predId: Long?, limit: Int): UzaverkaVysledek<List<Uzaverka>> {
        if (limit !in 1..MAX_SEZNAM) return UzaverkaVysledek.NeplatnyVstup(listOf("limit"))
        return osetri {
            UzaverkaVysledek.Ok(cti { uzaverkaQueries.seznam(predId, limit.toLong()).executeAsList().map(::model) })
        }
    }

    override suspend fun podleId(id: Long): UzaverkaVysledek<Uzaverka?> = osetri {
        UzaverkaVysledek.Ok(cti { uzaverkaQueries.podleId(id).executeAsOneOrNull()?.let(::model) })
    }

    // --- pomocné ---

    /** Timeout opakování fronty (z mezní doby pokladny) + rezerva fronty + rezerva uzávěrky: fronta pokus začne. */
    private suspend fun vychoziLimit(): Duration =
        (core.frontaImpl.timeoutOpakovani() + FrontaEet.REZERVA_MS).milliseconds + REZERVA_UZAVERKY

    private suspend fun <T> cti(blok: PokladnaDb.() -> T): T =
        withContext(core.zapis.dispatcher) { core.brana.operace { core.brana.hlidej { core.db.blok() } } }

    /** Rozsah (po, do]: `po` = konec poslední uzávěrky, `do` = max(id) tržeb, nejméně `po` (po smazání tržeb). */
    private fun PokladnaDb.rozsah(posledni: RadekUzaverky?): Pair<Long, Long> {
        val po = posledni?.trzba_do ?: 0L
        return po to maxOf(po, trzbaQueries.maxId().executeAsOne())
    }

    private fun PokladnaDb.otevrenaRezervace(): String? =
        ciselnaRadaQueries.otevrenaRezervace().executeAsList().firstOrNull()?.porad_cis

    /** Počty a částky k porovnání s návrhem; stavy EET ne, ty mezitím mění fronta. */
    private fun soucty(s: SouhrnTrzeb): List<Long> = listOf(
        s.pocetProdeju.toLong(),
        s.pocetStoren.toLong(),
        s.pocetPropadlych.toLong(),
        s.prodejHotove.hodnota,
        s.prodejQr.hodnota,
        s.stornoHotove.hodnota,
        s.stornoPrevod.hodnota,
        s.vratkyBezVazby.hodnota,
    )

    private fun hotovostOk(h: Halere?) = h == null || h.hodnota in 0..MAX_HOTOVOST

    @Suppress("LongParameterList") // mapper SQLDelight: jeden sloupec = jeden parametr
    private fun souhrn(
        prodeju: Long,
        storen: Long,
        prodejHotove: Long?,
        prodejQr: Long?,
        stornoHotove: Long?,
        stornoPrevod: Long?,
        vratky: Long?,
        potvrzeno: Long,
        ceka: Long,
        odmitnuto: Long,
        casOd: Long?,
        casDo: Long?,
    ): (Int) -> SouhrnTrzeb = { propadlych ->
        SouhrnTrzeb(
            prodeju.toInt(), storen.toInt(), Halere(prodejHotove ?: 0), Halere(prodejQr ?: 0),
            Halere(stornoHotove ?: 0), Halere(stornoPrevod ?: 0), Halere(vratky ?: 0), propadlych,
            potvrzeno.toInt(), ceka.toInt(), odmitnuto.toInt(), casOd, casDo,
        )
    }

    private fun model(r: RadekUzaverky) = Uzaverka(
        id = r.id,
        vytvoreno = r.vytvoreno,
        souhrn = SouhrnTrzeb(
            r.pocet_prodeju.toInt(), r.pocet_storen.toInt(), Halere(r.prodej_hotove), Halere(r.prodej_qr),
            Halere(r.storno_hotove), Halere(r.storno_prevod), Halere(r.vratky_bez_vazby), r.pocet_propadlych.toInt(),
            r.eet_potvrzeno.toInt(), r.eet_ceka.toInt(), r.eet_odmitnuto.toInt(), r.cas_od, r.cas_do,
        ),
        frontaCeka = r.fronta_ceka.toInt(),
        frontaOdmitnuto = r.fronta_odmitnuto.toInt(),
        frontaPo24h = r.fronta_po24h.toInt(),
        frontaPo48h = r.fronta_po48h.toInt(),
        blokace = r.fronta_blokace?.split(',')?.mapNotNull { n -> Blokace.entries.firstOrNull { it.name == n } }
            ?.toSet() ?: emptySet(),
        hotovostPocatek = r.hotovost_pocatek?.let(::Halere),
        hotovostKonec = r.hotovost_konec?.let(::Halere),
    )

    private suspend fun <T> osetri(blok: suspend () -> UzaverkaVysledek<T>): UzaverkaVysledek<T> = try {
        blok()
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("SwallowedException") e: DbZavrenaException) {
        UzaverkaVysledek.DbNedostupna(core.zdravi.value)
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        // zpráva SQLite může nést hodnoty → jen typ
        core.log?.w { "Uzávěrka selhala: ${e::class.simpleName}" }
        if (core.zdravi.value != ZdraviDb.OK) {
            UzaverkaVysledek.DbNedostupna(core.zdravi.value)
        } else {
            UzaverkaVysledek.Chyba(e::class.simpleName ?: "?")
        }
    }

    companion object {
        private const val VERZE = 1
        private val REZERVA_UZAVERKY = 3.seconds
        private const val MAX_NEPOTVRZENYCH = 50L
        private const val MAX_SEZNAM = 200
        private const val MAX_HOTOVOST = 9_999_999_999L
        private const val DEN_S = 86_400L

        /**
         * Začátek kalendářního dne (Europe/Prague) okamžiku [ted], epoch s. Místní půlnoc leží před přechodem
         * SEČ/SELČ (ten je v 01:00 UTC), takže stačí zkusit offset SELČ a jinak SEČ.
         */
        fun zacatekDne(ted: Long): Long {
            val mistni = ted + PragueTime.offsetSeconds(ted)
            val pulnocUtc = mistni.floorDiv(DEN_S) * DEN_S
            val letni = pulnocUtc - SELC_S
            return if (PragueTime.offsetSeconds(letni) == SELC_S.toInt()) letni else pulnocUtc - SEC_S
        }

        private const val SELC_S = 7_200L
        private const val SEC_S = 3_600L
    }
}
