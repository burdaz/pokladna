package cz.ok3nko.pokladna.core.vydani

import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.db.BranaDb
import cz.ok3nko.pokladna.core.db.DbZavrenaException
import cz.ok3nko.pokladna.core.db.KodSqlite
import cz.ok3nko.pokladna.core.db.PokladnaDb
import cz.ok3nko.pokladna.core.db.ZapisDb
import cz.ok3nko.pokladna.core.db.sqliteKod
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.prodej.ValidaceProdeje
import cz.ok3nko.pokladna.core.uctenka.DokladUctenky
import cz.ok3nko.pokladna.core.uctenka.EvidenceUctenek
import cz.ok3nko.pokladna.core.uctenka.KanalUctenky
import cz.ok3nko.pokladna.core.uctenka.PolozkaUctenky
import cz.ok3nko.pokladna.core.uctenka.ProdejceUctenky
import cz.ok3nko.pokladna.core.uctenka.Vydani
import cz.ok3nko.pokladna.core.uctenka.VysledekUctenky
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
 * @param hakPredZapisem test: běží v transakci po výpočtu pořadí těsně před zápisem (simulace souběžného zápisu)
 */
internal class EvidenceUctenekDb(
    private val zapis: ZapisDb,
    private val db: PokladnaDb,
    private val brana: BranaDb,
    private val log: Logger? = null,
    private val hakPredZapisem: (PokladnaDb.() -> Unit)? = null,
) : EvidenceUctenek {
    /** Vše, z čeho se vydání sestaví; [poradi] = pořadí příštího vydání, [jeKopie] podle dřívějších vydání (U3). */
    private class Podklad(
        val doklad: DokladUctenky,
        val polozky: List<PolozkaUctenky>,
        val prodejce: ProdejceUctenky,
        val zobrazitEic: Boolean,
        val poradi: Long,
        val jeKopie: Boolean,
        val popisPrvniho: String?,
    ) {
        fun vydani(popis: String?) = Vydani(poradi.toInt(), jeKopie, doklad, polozky, prodejce, popis, zobrazitEic)
    }

    override suspend fun zaznamenejVydani(
        trzba: TrzbaId,
        kanal: KanalUctenky,
        cas: Long,
        popis: String?,
    ): VysledekUctenky<Vydani> = osetri {
        zapis.zapis { zapisVydani(trzba.hodnota, kanal, cas, popis) }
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
            vsPlatby = vydanaUctenkaQueries.vsPlatby(t.porad_cis).executeAsOneOrNull()?.substr,
        )
        val prodejce = ProdejceUctenky(pr.jmeno, pr.ico, pr.adresa, pr.provozovna, pr.text_paticka, pr.vychozi_popis)
        return Nalezeno(
            Podklad(
                doklad = doklad,
                polozky = polozky,
                prodejce = prodejce,
                // P12: jen 0/1, jakákoli jiná hodnota nebo chybějící klíč = 0 (EIČ se netiskne)
                zobrazitEic = konfiguraceQueries.nastaveni(KLIC_EIC).executeAsOneOrNull() == "1",
                poradi = vydanaUctenkaQueries.dalsiPoradi(id).executeAsOne(),
                jeKopie = vydanaUctenkaQueries.existujeVydaniKopie(id).executeAsOne(),
                popisPrvniho = vydanaUctenkaQueries.popisPrvniho(id).executeAsOneOrNull()?.popis_sortimentu,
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
        // zpráva SQLite může nést hodnoty → jen typ; porušení omezení po kontrolách v transakci = souběžný zápis
        if (brana.zdravi.value == ZdraviDb.OK && sqliteKod(e)?.and(KOD_PRIMARNI) == KodSqlite.CONSTRAINT) {
            VysledekUctenky.Soubeh
        } else {
            log?.w { "Evidence účtenek selhala: ${e::class.simpleName}" }
            if (brana.zdravi.value != ZdraviDb.OK) {
                VysledekUctenky.DbNedostupna(brana.zdravi.value)
            } else {
                VysledekUctenky.Chyba(e::class.simpleName ?: "?")
            }
        }
    }

    private companion object {
        const val MAX_PORADI = 9_999L
        const val KLIC_EIC = "uctenka.eic"
        const val KOD_PRIMARNI = 0xFF
    }
}
