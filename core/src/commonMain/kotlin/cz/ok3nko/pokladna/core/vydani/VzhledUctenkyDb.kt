package cz.ok3nko.pokladna.core.vydani

import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.db.BranaDb
import cz.ok3nko.pokladna.core.db.DbZavrenaException
import cz.ok3nko.pokladna.core.db.PokladnaDb
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.db.ZapisDb
import cz.ok3nko.pokladna.core.uctenka.KodekVzhledu
import cz.ok3nko.pokladna.core.uctenka.LogoUctenky
import cz.ok3nko.pokladna.core.uctenka.MistoTextu
import cz.ok3nko.pokladna.core.uctenka.OdstavecTextu
import cz.ok3nko.pokladna.core.uctenka.ValidaceVzhledu
import cz.ok3nko.pokladna.core.uctenka.VysledekVzhledu
import cz.ok3nko.pokladna.core.uctenka.VzhledUctenky
import cz.ok3nko.pokladna.core.uctenka.VzhledUctenkyService
import cz.ok3nko.pokladna.core.uctenka.ZnakyUctenky
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException

/**
 * [VzhledUctenkyService] nad tabulkou `nastaveni` (docs/51 kap. 4). Zápis v zápisové transakci ([ZapisDb]), čtení
 * přes dispečer zápisů a bránu jako u ostatních služeb. Do logu jen název klíče a typ chyby, nikdy text.
 */
internal class VzhledUctenkyDb(
    private val zapis: ZapisDb,
    private val db: PokladnaDb,
    private val brana: BranaDb,
    private val rezim: RezimDb,
    private val ted: () -> Long,
    private val log: Logger? = null,
) : VzhledUctenkyService {
    override suspend fun nacti(): VysledekVzhledu<VzhledUctenky> = osetri("Čtení vzhledu účtenky selhalo") {
        val v = withContext(zapis.dispatcher) {
            brana.operace { brana.hlidej { db.nactiVzhled(log) } }
        }
        VysledekVzhledu.Ok(v)
    }

    @Suppress("ReturnCount") // JEN_OVERENI a neplatné údaje před zápisem
    override suspend fun ulozTexty(konec: List<OdstavecTextu>): VysledekVzhledu<Unit> {
        if (rezim == RezimDb.JEN_OVERENI) return VysledekVzhledu.JenOvereni
        val v = ValidaceVzhledu.odstavce(konec, MistoTextu.KONEC)
        val odstavce = v.odstavce ?: return VysledekVzhledu.NeplatneUdaje(v.chyby)
        return osetri("Uložení vzhledu účtenky selhalo") {
            val cas = ted()
            // jedna transakce: klíč konce i vynulování staré patičky (jinak by se po poškození klíče vrátila)
            zapis.zapis {
                konfiguraceQueries.ulozitNastaveni(KLIC_KONEC, KodekVzhledu.zakodujText(odstavce))
                val p = konfiguraceQueries.udajeProdejce().executeAsOneOrNull()
                if (p != null && p.text_paticka != null) {
                    konfiguraceQueries.ulozitProdejce(
                        p.jmeno, p.ico, p.adresa, p.provozovna, null, p.vychozi_popis, p.iban, p.qr_zprava, cas,
                    )
                }
            }
            VysledekVzhledu.Ok(Unit)
        }
    }

    override suspend fun ulozLogo(logo: LogoUctenky?): VysledekVzhledu<Unit> {
        if (rezim == RezimDb.JEN_OVERENI) return VysledekVzhledu.JenOvereni
        return osetri("Uložení loga účtenky selhalo") {
            zapis.zapis {
                if (logo == null) {
                    konfiguraceQueries.smazatNastaveni(KLIC_LOGO)
                } else {
                    konfiguraceQueries.ulozitNastaveni(KLIC_LOGO, KodekVzhledu.zakodujLogo(logo))
                }
            }
            VysledekVzhledu.Ok(Unit)
        }
    }

    private suspend fun <T> osetri(zprava: String, blok: suspend () -> VysledekVzhledu<T>): VysledekVzhledu<T> = try {
        blok()
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("SwallowedException") e: DbZavrenaException) {
        VysledekVzhledu.DbNedostupna(brana.zdravi.value)
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        log?.w { "$zprava: ${e::class.simpleName}" }
        if (brana.zdravi.value != ZdraviDb.OK) {
            VysledekVzhledu.DbNedostupna(brana.zdravi.value)
        } else {
            VysledekVzhledu.Chyba(e::class.simpleName ?: "?")
        }
    }

    internal companion object {
        /** `nastaveni.klic`: text na konci účtenky, formát [KodekVzhledu] (docs/51 kap. 4.2). */
        const val KLIC_KONEC = "uctenka.text.konec"

        /** `nastaveni.klic`: logo na začátku účtenky, formát [KodekVzhledu.zakodujLogo] (docs/51 kap. 4.2). */
        const val KLIC_LOGO = "uctenka.logo"
    }
}

/**
 * Čtení vzhledu pro účtenku (docs/51 kap. 4.3), společné pro [EvidenceUctenekDb] a [VzhledUctenkyDb]:
 * - klíč konce chybí a `text_paticka` je vyplněná a smí se tisknout ([ZnakyUctenky], bez LF) → jeden odstavec
 *   (M, netučně, střed), tedy dnešní vzhled; jinak bez konce;
 * - klíč konce chybí a `text_paticka` je NULL → bez konce;
 * - hodnota je neplatná → prázdný konec, `poskozeno = true`, **bez záložní hodnoty**; do logu jen název klíče;
 * - `poskozeno` znamená **jen** neplatnou hodnotu. Chyby databáze (SQLITE_CORRUPT, IOERR, zavřená DB) se
 *   nechytají: musí dojít k bráně ([cz.ok3nko.pokladna.core.db.BranaDb.hlidej]) a k zápisové transakci vydání.
 *
 * Volající dodá `text_paticka` ze stejného čtení prodejce; ten se čte **před** klíčem, takže souběžné první
 * uložení konce (klíč i `text_paticka = NULL` v jedné transakci) nikdy neukáže „bez konce“ místo starého či nového.
 */
internal fun PokladnaDb.nactiVzhled(log: Logger?, textPaticka: String? = textPaticka()): VzhledUctenky {
    val hodnota = konfiguraceQueries.nastaveni(VzhledUctenkyDb.KLIC_KONEC).executeAsOneOrNull()
    val konec = when {
        hodnota == null -> zalozniPaticka(textPaticka)

        else -> KodekVzhledu.dekodujText(hodnota, MistoTextu.KONEC)?.let { VzhledUctenky(it) }
            ?: poskozenyVzhled(log, VzhledUctenkyDb.KLIC_KONEC)
    }
    return sLogem(konec, log)
}

/**
 * Přidá k [konec] logo z klíče [VzhledUctenkyDb.KLIC_LOGO]: chybí → beze změny; neplatná hodnota → bez loga a
 * `poskozeneLogo = true` (konec i jeho `poskozeno` zůstanou).
 */
private fun PokladnaDb.sLogem(konec: VzhledUctenky, log: Logger?): VzhledUctenky {
    val hodnota = konfiguraceQueries.nastaveni(VzhledUctenkyDb.KLIC_LOGO).executeAsOneOrNull() ?: return konec
    val logo = KodekVzhledu.dekodujLogo(hodnota)
    if (logo == null) log?.w { "Vzhled účtenky: neplatná hodnota klíče ${VzhledUctenkyDb.KLIC_LOGO}" }
    return VzhledUctenky(konec.konec, konec.poskozeno, logo, poskozeneLogo = logo == null)
}

private fun zalozniPaticka(text: String?): VzhledUctenky = when {
    text == null -> VzhledUctenky.ZADNY
    text.all { it != '\n' && ZnakyUctenky.povolen(it.code) } -> VzhledUctenky(listOf(OdstavecTextu(text)))
    else -> VzhledUctenky.ZADNY
}

private fun PokladnaDb.textPaticka(): String? = konfiguraceQueries.prodejce().executeAsOneOrNull()?.text_paticka

private fun poskozenyVzhled(log: Logger?, klic: String): VzhledUctenky {
    log?.w { "Vzhled účtenky: neplatná hodnota klíče $klic" }
    return VzhledUctenky(emptyList(), poskozeno = true)
}
