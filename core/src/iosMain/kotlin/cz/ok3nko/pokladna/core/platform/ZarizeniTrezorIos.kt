package cz.ok3nko.pokladna.core.platform

import co.touchlab.kermit.Logger
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.certifikat.AliasKlice
import cz.ok3nko.eet.crypto.KlicoveUloziste
import cz.ok3nko.eet.crypto.StavAliasu
import cz.ok3nko.eet.epochSecondsNow
import cz.ok3nko.pokladna.core.log.Tagy
import cz.ok3nko.pokladna.core.platform.KeychainTrezoru.Cteni
import cz.ok3nko.pokladna.core.platform.KeychainTrezoru.Ucet
import platform.Foundation.NSRecursiveLock
import kotlin.coroutines.cancellation.CancellationException

/** Trezor iOS pro `shared`: jedna instance na proces (docs/52 kap. 2.1). */
fun zarizeniTrezor(): ZarizeniTrezor = TrezorProcesuIos.instance

internal object TrezorProcesuIos {
    val instance: ZarizeniTrezor by lazy {
        val klice = KlicoveUloziste()
        IosZarizeniTrezor(keychain = KeychainTrezoruSystem, existujeKlic = klice::existuje)
    }
}

/**
 * Trezor iOS v Keychainu (docs/52 kap. 2, Q1 A): položky `kSecClassGenericPassword` pod službou
 * `cz.ok3nko.pokladna.trezor.<prostředí>` (`AfterFirstUnlockThisDeviceOnly`, bez synchronizace a access group;
 * nastavuje adaptér `PolozkyKeychainu` v `eet`) – účet `znacka` (UUID) a `stav` (stav řady a čas FS ve formátu
 * [FormatTrezoru] sdíleném s Androidem). Před prvním odemčením Keychain vrací −25308 ([prechodneKody], K5).
 * Vadný stav se odkládá přejmenováním účtu na `stav.vadny-<s>[-n]` (Q4 A), nikdy se nemaže.
 *
 * **Žádná metoda nehází** (kromě zrušení korutiny). Log jen operace, náš kód a OSStatus – nikdy UUID, data, alias
 * ani název účtu.
 *
 * @param existujeKlic `KlicoveUloziste.existuje` (K2 A: `true` jen s aktuální instalací v metadatech certifikátu)
 */
@Suppress("TooManyFunctions") // implementace smlouvy ZarizeniTrezor (8 metod) + pomocné
internal class IosZarizeniTrezor(
    private val keychain: KeychainTrezoru,
    private val existujeKlic: (EetEnvironment, String, String?) -> StavAliasu,
    private val ted: () -> Long = ::epochSecondsNow,
    private val log: Logger = Logger.withTag(Tagy.DB),
) : ZarizeniTrezor {
    override val podporujeStavRady = true
    override val prechodneKody = setOf(ERR_SEC_INTERACTION_NOT_ALLOWED)
    override val produkcni = true

    /** Záloha iPhonu vrací položky `…ThisDeviceOnly` do téhož telefonu ve stavu ze zálohy (docs/54 kap. 7.1). */
    override val muzeVratitStarsiStav = true

    // --- značka instalace ---

    override fun znackaInstalace(prostredi: EetEnvironment): Trezor<String> = bezpecne("znackaInstalace") {
        when (val c = keychain.cti(prostredi, Ucet.ZNACKA, MAX_ZNACKY)) {
            // neplatná značka = Chybi (jako filtr aliasů na Androidu; směr „nové Z“ je bezpečný)
            is Cteni.Data -> c.bajty.decodeToString().takeIf { UUID_PRISNE.matches(it) }
                ?.let { Trezor.Nalezeno(it) } ?: Trezor.Chybi

            Cteni.Chybi -> Trezor.Chybi

            is Cteni.Chyba -> nedostupny("znackaInstalace", c.osStatus)
        }
    }

    override fun ulozZnackuInstalace(prostredi: EetEnvironment, uuid: String): Boolean = bezVyjimky("ulozZnacku") {
        UUID_PRISNE.matches(uuid) &&
            zapsano("ulozZnacku", keychain.zapis(prostredi, Ucet.ZNACKA, uuid.encodeToByteArray()))
    }

    // --- stav řady a čas FS ---

    override fun stavyRady(prostredi: EetEnvironment): Trezor<List<StavRady>> = bezpecne("stavyRady") {
        when (val s = stav(prostredi)) {
            is Stav.Ok -> Trezor.Nalezeno(s.obsah.stavy())
            Stav.Chybi -> Trezor.Nalezeno(emptyList())
            Stav.Vadny -> nedostupny("stavyRady", KOD_TREZOR_VADNY)
            is Stav.Chyba -> nedostupny("stavyRady", s.osStatus)
        }
    }

    override fun casFs(prostredi: EetEnvironment): Trezor<Long> = bezpecne("casFs") {
        when (val s = stav(prostredi)) {
            is Stav.Ok -> s.obsah.casFs?.let { Trezor.Nalezeno(it) } ?: Trezor.Chybi
            Stav.Chybi -> Trezor.Chybi
            Stav.Vadny -> nedostupny("casFs", KOD_TREZOR_VADNY)
            is Stav.Chyba -> nedostupny("casFs", s.osStatus)
        }
    }

    override fun ulozStavRady(prostredi: EetEnvironment, stav: StavRady): Boolean = bezVyjimky("zapisStavu") {
        uprav(prostredi, "zapisStavu") { it.sPolozkou(stav) }
    }

    override fun ulozCasFs(prostredi: EetEnvironment, cas: Long): Boolean = bezVyjimky("zapisCasu") {
        FormatTrezoru.casPlatny(cas) && uprav(prostredi, "zapisCasu") { it.sCasem(cas) }
    }

    /**
     * Cesta opravy (Q4 A, [ODCHYLKA] smlouvy „bez Keychain“): pod zámkem znovu přečte stav a **jen je-li stále
     * vadný** přejmenuje účet `stav` na `stav.vadny-<s>[-n]` (kolize řeší adaptér). Nikdy nemaže.
     */
    override fun odlozVadnyStav(prostredi: EetEnvironment): Boolean = bezVyjimky("odlozVadnyStav") {
        drz {
            if (stav(prostredi) != Stav.Vadny) return@drz false
            when (val o = keychain.odlozStav(prostredi, ted())) {
                KeychainTrezoru.Odlozeni.Ok -> true

                KeychainTrezoru.Odlozeni.VsechnaJmenaObsazena -> {
                    log.w { "Trezor odlozVadnyStav: všechna jména obsazena" }
                    false
                }

                is KeychainTrezoru.Odlozeni.Chyba -> {
                    log.w { "Trezor odlozVadnyStav: OSStatus ${o.osStatus}" }
                    false
                }
            }
        }
    }

    // --- klíč certifikátu ---

    override fun existujeAlias(alias: String, instalace: String): Trezor<Boolean> = bezpecne("existujeAlias") {
        val p = EetEnvironment.entries.firstOrNull { AliasKlice.platny(it, alias) }
        if (p == null) {
            Trezor.Nalezeno(false)
        } else {
            when (val s = existujeKlic(p, alias, instalace)) {
                StavAliasu.Ano -> Trezor.Nalezeno(true)
                StavAliasu.Ne -> Trezor.Nalezeno(false)
                is StavAliasu.Nedostupny -> nedostupny("existujeAlias", s.kod?.toInt() ?: KOD_VYJIMKA_TREZORU)
            }
        }
    }

    // --- pomocné ---

    private sealed interface Stav {
        class Ok(val obsah: FormatTrezoru.Obsah) : Stav

        data object Chybi : Stav

        data object Vadny : Stav

        data class Chyba(val osStatus: Int) : Stav
    }

    private fun stav(p: EetEnvironment): Stav = when (val c = keychain.cti(p, Ucet.STAV, FormatTrezoru.MAX_BAJTU)) {
        is Cteni.Data -> if (c.bajty.size > FormatTrezoru.MAX_BAJTU) {
            Stav.Vadny
        } else {
            FormatTrezoru.rozloz(c.bajty, p)?.let { Stav.Ok(it) } ?: Stav.Vadny
        }

        Cteni.Chybi -> Stav.Chybi

        is Cteni.Chyba -> Stav.Chyba(c.osStatus)
    }

    /** Read-modify-write; nečitelný nebo vadný stav → `false` bez přepisu; `null` od [zmena] = beze změny (`true`). */
    private fun uprav(p: EetEnvironment, op: String, zmena: (FormatTrezoru.Obsah) -> FormatTrezoru.Obsah?): Boolean =
        drz {
            val obsah = when (val s = stav(p)) {
                is Stav.Ok -> s.obsah

                Stav.Chybi -> FormatTrezoru.Obsah.PRAZDNY

                Stav.Vadny -> {
                    log.w { "Trezor $op: stav vadný, kód $KOD_TREZOR_VADNY" }
                    return@drz false
                }

                is Stav.Chyba -> {
                    log.w { "Trezor $op: OSStatus ${s.osStatus}" }
                    return@drz false
                }
            }
            val novy = zmena(obsah) ?: return@drz true
            val bajty = FormatTrezoru.serializuj(p, novy)
            bajty.size <= FormatTrezoru.MAX_BAJTU && zapsano(op, keychain.zapis(p, Ucet.STAV, bajty))
        }

    private fun zapsano(op: String, osStatus: Int): Boolean {
        if (osStatus != 0) log.w { "Trezor $op: OSStatus $osStatus" }
        return osStatus == 0
    }

    private fun <T> nedostupny(op: String, kod: Int): Trezor<T> {
        log.w { "Trezor $op: nedostupný, kód $kod" }
        return Trezor.Nedostupny(kod)
    }

    private inline fun <T> drz(blok: () -> T): T {
        ZAMEK_PROCESU.lock()
        try {
            return blok()
        } finally {
            ZAMEK_PROCESU.unlock()
        }
    }

    private inline fun <T> bezpecne(op: String, blok: () -> Trezor<T>): Trezor<T> = try {
        blok()
    } catch (@Suppress("TooGenericExceptionCaught") e: Throwable) {
        if (e is CancellationException) throw e
        log.w { "Trezor $op: výjimka ${e::class.simpleName}" }
        Trezor.Nedostupny(KOD_VYJIMKA_TREZORU)
    }

    private inline fun bezVyjimky(op: String, blok: () -> Boolean): Boolean = try {
        blok()
    } catch (@Suppress("TooGenericExceptionCaught") e: Throwable) {
        if (e is CancellationException) throw e
        log.w { "Trezor $op: výjimka ${e::class.simpleName}" }
        false
    }

    private companion object {
        /**
         * Read-modify-write stavu i odložení pod **jedním zámkem procesu** pro všechny instance (jako `ZAMKY` na
         * Androidu): Keychain je sdílený, dvě instance s vlastními zámky by mohly ztratit zvýšení řady.
         */
        val ZAMEK_PROCESU = NSRecursiveLock()

        /** UUID má 36 znaků; víc se nečte. */
        const val MAX_ZNACKY = 64
        val UUID_PRISNE = Regex("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$")
    }
}
