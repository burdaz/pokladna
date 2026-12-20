package cz.ok3nko.pokladna.core.historie

import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.db.DbZavrenaException
import cz.ok3nko.pokladna.core.db.PokladnaDb
import cz.ok3nko.pokladna.core.db.zmenyHistorie
import cz.ok3nko.pokladna.core.fronta.Lhuty
import cz.ok3nko.pokladna.core.fronta.VarovaniFs
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.StavEet
import cz.ok3nko.pokladna.core.model.StavPokusu
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.TypTrzby
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.transformWhile
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException

/**
 * Implementace [Historie] (docs/38): čtení na zápisovém dispečeru přes bránu jako `UzaverkyDb.cti`; nic se nezapisuje.
 * Lhůty a `vBudoucnosti` se stejným `tedRef` jako fronta; snímek `stavEet` detailu je tentýž výpočet jako
 * `fronta.stavTrzby` (`FrontaEet.snimekStavuTrzby`).
 */
internal class HistorieDb(private val core: PokladnaCore) : Historie {
    /** Změny DB; po zavření (`ZdraviDb.ZAVRENA`) flow skončí, ať nevisí na starém driveru. */
    override val zmeny: Flow<Unit> = merge(
        core.zmenyHistorie().map { true },
        core.zdravi.map { it != ZdraviDb.ZAVRENA }.filter { !it },
    ).transformWhile { pokracovat ->
        if (pokracovat) emit(Unit)
        pokracovat
    }

    override suspend fun seznam(
        filtr: FiltrHistorie,
        kurzor: KurzorHistorie?,
        limit: Int,
    ): HistorieVysledek<StrankaHistorie> = osetri {
        val n = limit.coerceIn(1, MAX_LIMIT)
        val vse = cti {
            val mapper = mapperRadku(tedRef())
            // limit + 1: další stránka existuje právě tehdy, když se vrátí řádek navíc
            // nenullable zarážky (index): první stránka kd = ki = MAX, bez období MIN/MAX
            val kd = kurzor?.datTrzby ?: Long.MAX_VALUE
            val ki = kurzor?.id ?: Long.MAX_VALUE
            val od = filtr.od ?: Long.MIN_VALUE
            val doExkl = filtr.doExkl ?: Long.MAX_VALUE
            val lim = (n + 1).toLong()
            when (filtr.stav) {
                FiltrStavu.VSE -> trzbaQueries.historieVse(kd, ki, od, doExkl, filtr.typ, lim, mapper)
                FiltrStavu.CEKA -> trzbaQueries.historieCeka(kd, ki, od, doExkl, filtr.typ, lim, mapper)
                FiltrStavu.ODMITNUTO -> trzbaQueries.historieOdmitnuto(kd, ki, od, doExkl, filtr.typ, lim, mapper)
                FiltrStavu.PRIJATO -> trzbaQueries.historiePrijato(kd, ki, od, doExkl, filtr.typ, lim, mapper)
            }.executeAsList()
        }
        val polozky = vse.take(n)
        val dalsi = if (vse.size > n) polozky.last().let { KurzorHistorie(it.cas, it.id.hodnota) } else null
        HistorieVysledek.Ok(StrankaHistorie(polozky, dalsi))
    }

    override suspend fun detail(id: TrzbaId): HistorieVysledek<DetailTrzby> = osetri {
        val d = cti { detailTrzby(id.hodnota) }
        if (d == null) HistorieVysledek.NeniTrzba else HistorieVysledek.Ok(d)
    }

    // --- pomocné ---

    private fun PokladnaDb.tedRef(): Long = with(core.frontaImpl) { tedRefLhut() }

    private fun PokladnaDb.detailTrzby(id: Long): DetailTrzby? {
        val ref = tedRef() // jeden tedRef pro lhuty řádků i stavEet
        val mapper = mapperRadku(ref)
        val r = trzbaQueries.historieRadek(id, mapper).executeAsOneOrNull() ?: return null
        val doplnek = trzbaQueries.historieDoplnek(id).executeAsOne()
        val prodej = r.typ == TypTrzby.PRODEJ
        val storna = if (prodej) trzbaQueries.historieStorna(id, mapper).executeAsList() else emptyList()
        val puvodni = doplnek.puvodni_trzba_id?.let { trzbaQueries.historieRadek(it, mapper).executeAsOneOrNull() }
        val polozky = polozkaQueries.podleTrzby(id).executeAsList().map {
            PolozkaDetailu(it.nazev, it.mnozstvi_tisicin, Halere(it.cena_jednotkova), Halere(it.cena_celkem))
        }
        val pokusy = pokusQueries.historiePokusy(id).executeAsList().map { p ->
            PokusDetailu(
                id = p.id,
                datOdesl = p.dat_odesl,
                ukonceno = p.ukonceno,
                stav = p.stav,
                duvod = p.duvod,
                kod = p.kod_chyby?.toInt(),
                prvniZaslani = p.prvni_zaslani != 0L,
                spoustec = p.spoustec,
                transactionId = p.transaction_id,
                // text FS jen u odmítnutí a dočasné chyby; u ostatních stavů je lokální (výjimka)
                zpravaFs = p.text.takeIf { p.stav == StavPokusu.ODMITNUTO || p.stav == StavPokusu.DOCASNA_CHYBA },
                varovani = pokusQueries.varovaniPokusu(p.id).executeAsList().map {
                    VarovaniFs(it.kod.toInt(), it.text)
                },
                umely = p.umely,
            )
        }
        val zbytek = if (prodej) Halere(r.celkem.hodnota + trzbaQueries.sumaStoren(id).executeAsOne()) else null
        return DetailTrzby(
            radek = r,
            prostredi = doplnek.prostredi,
            polozky = polozky,
            zbytekKStornu = zbytek,
            storna = storna,
            puvodni = puvodni,
            duvodBezVazby = doplnek.duvod_bez_vazby,
            puvodniPoradCis = doplnek.puvodni_porad_cis,
            stavEet = core.frontaImpl.snimekStavuTrzby(this, id, ref),
            pokusy = pokusy,
        )
    }

    /** Mapper sloupců řádku (`id, typ, porad_cis, dat_trzby, celk_trzba, castka_hotove, castka_qr, stav, vazba`). */
    private fun mapperRadku(
        ref: Long,
    ): (Long, TypTrzby, String, Long, Long, Long, Long, StavEet, Long?) -> RadekHistorie =
        { id, typ, poradCis, dat, celk, hotove, qr, stav, vazba ->
            val nepotvrzene = stav != StavEet.POTVRZENA
            RadekHistorie(
                id = TrzbaId(id),
                poradCis = poradCis,
                cas = dat,
                celkem = Halere(celk),
                typ = typ,
                hotove = Halere(hotove),
                bezhotovostne = Halere(qr),
                zpusob = when {
                    qr == 0L -> ZpusobPlatby.HOTOVE
                    hotove == 0L -> ZpusobPlatby.BEZHOTOVOSTNE
                    else -> ZpusobPlatby.KOMBINOVANA
                },
                stavEet = stav,
                bezVazby = typ == TypTrzby.STORNO && vazba == null,
                lhuta = if (nepotvrzene) Lhuty.lhuta(dat, ref) else null,
                vBudoucnosti = nepotvrzene && dat > ref + Lhuty.BUDOUCNOST_S,
            )
        }

    private suspend fun <T> cti(blok: PokladnaDb.() -> T): T =
        withContext(core.zapis.dispatcher) { core.brana.operace { core.brana.hlidej { core.db.blok() } } }

    private suspend fun <T> osetri(blok: suspend () -> HistorieVysledek<T>): HistorieVysledek<T> = try {
        blok()
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("SwallowedException") e: DbZavrenaException) {
        // jen skutečně zavřená DB; poškozená (POSKOZENA) i jiný stav = DbNedostupna, jako UzaverkyDb
        val zdravi = core.zdravi.value
        if (zdravi == ZdraviDb.ZAVRENA) HistorieVysledek.Zavreno else HistorieVysledek.DbNedostupna(zdravi)
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        // zpráva SQLite může nést hodnoty → jen typ
        core.log?.w { "Historie selhala: ${e::class.simpleName}" }
        when (val zdravi = core.zdravi.value) {
            ZdraviDb.OK -> HistorieVysledek.Chyba(e::class.simpleName ?: "?")
            ZdraviDb.ZAVRENA -> HistorieVysledek.Zavreno
            else -> HistorieVysledek.DbNedostupna(zdravi)
        }
    }
}
