package cz.ok3nko.pokladna.core.vydani

import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.db.BranaDb
import cz.ok3nko.pokladna.core.db.DbZavrenaException
import cz.ok3nko.pokladna.core.db.KodSqlite
import cz.ok3nko.pokladna.core.db.PokladnaDb
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.db.ZapisDb
import cz.ok3nko.pokladna.core.db.sqliteKod
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.prodej.NazvyDoplnku
import cz.ok3nko.pokladna.core.prodej.ValidaceProdeje
import cz.ok3nko.pokladna.core.uctenka.DokladUctenky
import cz.ok3nko.pokladna.core.uctenka.EvidenceUctenek
import cz.ok3nko.pokladna.core.uctenka.KanalUctenky
import cz.ok3nko.pokladna.core.uctenka.PolozkaUctenky
import cz.ok3nko.pokladna.core.uctenka.ProdejceUctenky
import cz.ok3nko.pokladna.core.uctenka.Vydani
import cz.ok3nko.pokladna.core.uctenka.VysledekUctenky
import cz.ok3nko.pokladna.core.uctenka.VzhledUctenky
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException

/**
 * Evidence vydaných účtenek nad DB (docs/35 kap. 5, docs/34 kap. 9.2). Jediné místo `vydanaUctenkaQueries.vlozit`
 * (Z20, kontrola SQL).
 *
 * [zaznamenejVydani] je jedna zápisová transakce: tržba, prodejce, popis, pořadí a „KOPIE“ se čtou a vydání se
 * zapisuje v ní, takže souběh nemůže vydat dvě vydání stejného pořadí. Údaje EET jsou z tržby, nikdy z aktuální
 * konfigurace pokladny; prodejce a rozpad platby jsou aktuální (U2). Řetězec nápravy (docs/26 D1) zatím v DB není,
 * kořenem je proto sama tržba.
 *
 * Vlastní vzhled účtenky (docs/51 kap. 4.3) se čte ve stejném úseku jako prodejce ([nactiVzhled]); neplatná hodnota
 * vzhledu nikdy nezpůsobí chybu vydání (prázdný konec, `poskozeno`), chyby DB se ale nepolykají (docs/51 kap. 16).
 *
 * @param hakPredZapisem test: běží v transakci po výpočtu pořadí těsně před zápisem (simulace souběžného zápisu)
 * @param cistVzhled `false` = zkouška (docs/45, docs/51 kap. 9): [Vydani.vzhled] je vždy [VzhledUctenky.ZADNY]
 */
internal class EvidenceUctenekDb(
    private val zapis: ZapisDb,
    private val db: PokladnaDb,
    private val brana: BranaDb,
    private val rezim: RezimDb = RezimDb.PLNY,
    private val log: Logger? = null,
    private val hakPredZapisem: (PokladnaDb.() -> Unit)? = null,
    private val cistVzhled: Boolean = true,
) : EvidenceUctenek {
    /** Vše, z čeho se vydání sestaví; [poradi] = pořadí příštího vydání, [jeKopie] podle dřívějších vydání (U3). */
    private class Podklad(
        val doklad: DokladUctenky,
        val polozky: List<PolozkaUctenky>,
        val prodejce: ProdejceUctenky,
        val poradi: Long,
        val jeKopie: Boolean,
        val popisPrvniho: String?,
        val vzhled: VzhledUctenky,
    ) {
        fun vydani(popis: String?) = Vydani(poradi.toInt(), jeKopie, doklad, polozky, prodejce, popis, vzhled)
    }

    override suspend fun zaznamenejVydani(
        trzba: TrzbaId,
        kanal: KanalUctenky,
        cas: Long,
        popis: String?,
    ): VysledekUctenky<Vydani> = osetri {
        // R22: DB jen pro ověření nic nezapisuje (fail-closed)
        if (rezim == RezimDb.JEN_OVERENI) {
            VysledekUctenky.Chyba(TYP_JEN_OVERENI)
        } else {
            zapis.zapis { zapisVydani(trzba.hodnota, kanal, cas, popis) }
        }
    }

    override suspend fun nacti(trzba: TrzbaId): VysledekUctenky<Vydani> = osetri {
        withContext(zapis.dispatcher) {
            brana.operace {
                brana.hlidej {
                    when (val p = db.podklad(trzba.hodnota)) {
                        is Nalezeno -> VysledekUctenky.Ok(p.podklad.vydani(p.podklad.popisPrvniho))
                        is Chybi -> p.vysledek
                    }
                }
            }
        }
    }

    @Suppress("ReturnCount") // sled kontrol před zápisem
    private fun PokladnaDb.zapisVydani(
        trzba: Long,
        kanal: KanalUctenky,
        cas: Long,
        popis: String?,
    ): VysledekUctenky<Vydani> {
        val p = when (val n = podklad(trzba)) {
            is Chybi -> return n.vysledek
            is Nalezeno -> n.podklad
        }
        if (p.poradi > MAX_PORADI) return VysledekUctenky.LimitVydani
        // popis jen u prvního vydání tržby bez položek; u tržby s položkami i u dalších vydání se ignoruje
        val prvniBezPolozek = p.poradi == 1L && p.polozky.isEmpty()
        val ulozeny = if (prvniBezPolozek) {
            popis ?: return VysledekUctenky.ChybiPopis
            ValidaceProdeje.ocistiPopis(popis) ?: return VysledekUctenky.NeplatnyPopis
        } else {
            null
        }
        hakPredZapisem?.invoke(this)
        vydanaUctenkaQueries.vlozit(trzba, p.poradi, kanal, cas, ulozeny)
        return VysledekUctenky.Ok(p.vydani(ulozeny ?: p.popisPrvniho))
    }

    private sealed interface VysledekPodkladu

    private class Nalezeno(val podklad: Podklad) : VysledekPodkladu

    private class Chybi(val vysledek: VysledekUctenky<Nothing>) : VysledekPodkladu

    @Suppress("ReturnCount") // sled kontrol: tržba, prodejce
    private fun PokladnaDb.podklad(id: Long): VysledekPodkladu {
        val t = trzbaQueries.podkladUctenky(id).executeAsOneOrNull() ?: return Chybi(VysledekUctenky.TrzbaNeexistuje)
        val pr = konfiguraceQueries.prodejce().executeAsOneOrNull() ?: return Chybi(VysledekUctenky.ProdejceNenastaven)
        val polozky = polozkaQueries.podleTrzby(id).executeAsList().map {
            PolozkaUctenky(it.nazev, it.mnozstvi_tisicin, Halere(it.cena_jednotkova), Halere(it.cena_celkem))
        }
        val doklad = DokladUctenky(
            trzbaId = TrzbaId(id),
            typ = t.typ,
            prostredi = t.prostredi,
            poradCis = t.porad_cis,
            datTrzby = t.dat_trzby,
            celkem = Halere(t.celk_trzba),
            hotove = Halere(t.castka_hotove),
            qr = Halere(t.castka_qr),
            eicPopl = t.eic_popl,
            idJednotky = t.id_jednotky.toInt(),
            idPokl = t.id_pokl,
            stavEet = t.stav_eet,
            pok = t.pok,
            puvodniPoradCis = t.puvodni_porad_cis,
            // VS, kterým zákazník platil QR po restartu řady: z auditu (udalost se nemaže, Q6 A)
            vsPlatby = udalostQueries.vsPlatbyQrPoRestartu(t.porad_cis).executeAsOneOrNull()?.substr,
        )
        val vychoziPopis = NazvyDoplnku.bezVyhrazeneho(pr.vychozi_popis)
        val prodejce = ProdejceUctenky(pr.jmeno, pr.ico, pr.adresa, pr.provozovna, pr.text_paticka, vychoziPopis)
        return Nalezeno(
            Podklad(
                doklad = doklad,
                polozky = polozky,
                prodejce = prodejce,
                poradi = vydanaUctenkaQueries.dalsiPoradi(id).executeAsOne(),
                jeKopie = vydanaUctenkaQueries.existujeVydaniKopie(id).executeAsOne(),
                popisPrvniho = vydanaUctenkaQueries.popisPrvniho(id).executeAsOneOrNull()?.popis_sortimentu,
                // `text_paticka` je přečtená výše (před klíčem), viz [nactiVzhled]
                vzhled = if (cistVzhled) nactiVzhled(log, pr.text_paticka) else VzhledUctenky.ZADNY,
            ),
        )
    }

    private suspend fun <T> osetri(blok: suspend () -> VysledekUctenky<T>): VysledekUctenky<T> = try {
        blok()
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("SwallowedException") e: DbZavrenaException) {
        VysledekUctenky.DbNedostupna(brana.zdravi.value)
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        // do logu jen typ a kód SQLite, nikdy text zprávy (může nést hodnoty); text slouží jen k rozlišení RAISE
        val kod = sqliteKod(e)
        log?.w { "Evidence účtenek selhala: ${e::class.simpleName} kod=$kod" }
        val zdravi = brana.zdravi.value
        if (zdravi != ZdraviDb.OK) {
            VysledekUctenky.DbNedostupna(zdravi)
        } else {
            KlasifikaceVydani.klasifikuj(kod, e.retezecPricin()) ?: VysledekUctenky.Chyba(e::class.simpleName ?: "?")
        }
    }

    private fun Throwable.retezecPricin(): String =
        generateSequence(this) { it.cause }.take(MAX_PRICIN).joinToString(" | ") { it.toString() }

    internal companion object {
        const val MAX_PORADI = 9_999L
        const val MAX_PRICIN = 16

        /** `JEN_OVERENI` (R22): vydání se nezapisuje; `Chyba` spustí nouzové vydání bez záznamu (U17). */
        const val TYP_JEN_OVERENI = "JenOvereni"
    }
}

/**
 * Rozlišení porušení omezení při zápisu vydání (docs/35 kap. 5). Jen `UNIQUE` (2067) a trigger pořadí
 * `vydana_uctenka_poradi` jsou souběh; triggery `_popis_*` jsou `ChybiPopis`; cokoli jiného (CHECK, FK, …) je
 * obecná chyba, aby se uplatnilo nouzové vydání (U17) a chyba se nezamaskovala jako souběh.
 */
internal object KlasifikaceVydani {
    const val KOD_UNIQUE = 2067
    const val RAISE_PORADI = "poradi vydani neni souvisle"
    const val RAISE_POPIS_PRVNI = "popis sortimentu jen u prvniho vydani"
    const val RAISE_POPIS_POVINNY = "trzba bez polozek vyzaduje popis sortimentu"
    private const val UNIQUE_TEXT = "UNIQUE constraint failed: vydana_uctenka"
    private const val KOD_PRIMARNI = 0xFF

    /** `null` = není to rozpoznané porušení omezení vydání. */
    fun klasifikuj(kod: Int?, text: String): VysledekUctenky<Nothing>? = when {
        kod == null || kod and KOD_PRIMARNI != KodSqlite.CONSTRAINT -> null
        kod == KOD_UNIQUE || text.contains(UNIQUE_TEXT) || text.contains(RAISE_PORADI) -> VysledekUctenky.Soubeh
        text.contains(RAISE_POPIS_PRVNI) || text.contains(RAISE_POPIS_POVINNY) -> VysledekUctenky.ChybiPopis
        else -> null
    }
}
