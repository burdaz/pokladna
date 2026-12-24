@file:OptIn(ExperimentalForeignApi::class)

package cz.ok3nko.eet.crypto

import cz.ok3nko.eet.api.EetEnvironment
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.readBytes
import kotlinx.cinterop.reinterpret
import platform.CoreFoundation.CFDataGetBytePtr
import platform.CoreFoundation.CFDataGetLength
import platform.CoreFoundation.CFDataRef
import platform.CoreFoundation.CFMutableDictionaryRef
import platform.CoreFoundation.kCFBooleanTrue
import platform.Security.kSecAttrAccount
import platform.Security.kSecAttrService
import platform.Security.kSecClass
import platform.Security.kSecClassGenericPassword
import platform.Security.kSecMatchLimit
import platform.Security.kSecMatchLimitAll
import platform.Security.kSecMatchLimitOne
import platform.Security.kSecReturnAttributes
import platform.Security.kSecReturnData
import platform.Security.kSecValueData

/**
 * Položky trezoru zařízení `core` v Keychainu (docs/52 kap. 2.1–2.2, Q3 A): adaptér je **veřejný jen kvůli `core`**
 * (`KeychainTrezoruSystem`) a je zúžený, aby se atributy Keychainu dál nastavovaly na jediném místě
 * ([zakladniAtributy]) a [KeychainApi] zůstal `internal`:
 * - třída natvrdo `kSecClassGenericPassword` (jiná třída je v tomto souboru porušením CI K2, Q19 A);
 * - služba přesně `cz.ok3nko.pokladna.trezor.<PRODUKCE|PLAYGROUND>`, účty jen z výčtu [Ucet] (`znacka`, `stav`) a
 *   odložené `stav.vadny-<epoch s>[-n]`, které vznikají jen přes [odlozStav];
 * - každý zápis i přejmenování přes [zakladniAtributy] (`AfterFirstUnlockThisDeviceOnly`, bez synchronizace,
 *   bez access group) a po zápisu zpětné čtení atributů s opravou;
 * - **žádné mazání** (API ho nemá). Adaptér nehází (kromě chyby volajícího v [dotaz]) a nic neloguje;
 *   rozhraní `core` neimplementuje (`eet` na `core` nezávisí).
 */
class PolozkyKeychainu internal constructor(private val api: KeychainApi) {
    /** Jediné zapisovatelné účty trezoru. */
    enum class Ucet(internal val nazev: String) { ZNACKA("znacka"), STAV("stav") }

    sealed interface Cteni {
        /** Data položky; delší než `maxBajtu` = jen prvních `maxBajtu + 1` bajtů (volající pozná překročení). */
        class Data(val bajty: ByteArray) : Cteni {
            override fun toString(): String = "Data(${bajty.size} B)"
        }

        data object Chybi : Cteni

        data class Chyba(val osStatus: Int) : Cteni
    }

    sealed interface Odlozeni {
        data object Ok : Odlozeni

        /** `stav.vadny-<s>` i všechny přípony `-1` … `-1000` existují; nic se nezměnilo. */
        data object VsechnaJmenaObsazena : Odlozeni

        data class Chyba(val osStatus: Int) : Odlozeni
    }

    /** Data položky (docs/52 Q19 A: jediné čtení dat Keychainu mimo `ulozenyCertifikat`). */
    fun cti(p: EetEnvironment, ucet: Ucet, maxBajtu: Int): Cteni = CfObor().use { cf ->
        val q = dotaz(cf, p, ucet.nazev)
        q.nastav(kSecReturnData, kCFBooleanTrue)
        q.nastav(kSecMatchLimit, kSecMatchLimitOne)
        val n = api.najdi(q)
        cf.drz(n.hodnota)
        when (n.status) {
            OsStatus.USPECH -> jakoData(n.hodnota)?.let { Cteni.Data(nejvys(it, maxBajtu)) }
                ?: Cteni.Chyba(OsStatus.DEKODOVANI)

            OsStatus.NENALEZENO -> Cteni.Chybi

            else -> Cteni.Chyba(n.status)
        }
    }

    /**
     * Přepíše data položky (jedna položka na účet = „nahradí předchozí“): `SecItemUpdate`, při −25300 `SecItemAdd`
     * (souběžné založení −25299 → znovu `SecItemUpdate`), pak zpětné čtení atributů a případná oprava. Vrací
     * OSStatus; [CHYBA_ATRIBUTU], když atributy nesedí ani po opravě. Při [CHYBA_ATRIBUTU] **už data zapsaná jsou**,
     * ale trezor hlásí `false` – bezpečný směr: hodnota se jen zvýšila a volající zápis nepovažuje za potvrzený.
     */
    fun zapis(p: EetEnvironment, ucet: Ucet, data: ByteArray): Int = CfObor().use { cf ->
        val hodnota = cf.data(data)
        val zmeny = cf.slovnik()
        zmeny.nastav(kSecValueData, hodnota)
        zakladniAtributy(zmeny)
        var s = api.uprav(dotaz(cf, p, ucet.nazev), zmeny)
        if (s == OsStatus.NENALEZENO) {
            val a = dotaz(cf, p, ucet.nazev)
            a.nastav(kSecValueData, hodnota)
            zakladniAtributy(a)
            s = api.pridej(a)
            if (s == OsStatus.DUPLICITA) s = api.uprav(dotaz(cf, p, ucet.nazev), zmeny)
        }
        if (s != OsStatus.USPECH) s else overAtributy(cf, p, ucet.nazev)
    }

    /**
     * Cesta opravy vadného stavu (Q4 A): přejmenuje účet `stav` na první volné `stav.vadny-<epochS>`, pak `-1` …
     * `-1000` (kolize řeší jen adaptér, výsledek je jeden). `SecItemUpdate` mění jen `kSecAttrAccount` (+
     * [zakladniAtributy]), data zůstávají; nikdy nemaže. Jiný stav než −25300/0 při hledání jména → [Odlozeni.Chyba].
     */
    fun odlozStav(p: EetEnvironment, epochS: Long): Odlozeni = CfObor().use { cf ->
        val zaklad = "${Ucet.STAV.nazev}$PRIPONA_VADNY$epochS"
        var cil: String? = null
        for (i in 0..MAX_KOLIZI) {
            val jmeno = if (i == 0) zaklad else "$zaklad-$i"
            when (val s = existuje(cf, p, jmeno)) {
                OsStatus.NENALEZENO -> {
                    cil = jmeno
                    break
                }

                OsStatus.USPECH -> Unit

                else -> return Odlozeni.Chyba(s)
            }
        }
        if (cil == null) return Odlozeni.VsechnaJmenaObsazena
        val zmeny = cf.slovnik()
        zmeny.nastav(kSecAttrAccount, cf.text(cil))
        zakladniAtributy(zmeny)
        val s = api.uprav(dotaz(cf, p, Ucet.STAV.nazev), zmeny)
        if (s == OsStatus.USPECH) Odlozeni.Ok else Odlozeni.Chyba(s)
    }

    /** Existence položky bez vrácení dat: 0 = existuje, −25300 = volné, jinak chyba. */
    private fun existuje(cf: CfObor, p: EetEnvironment, ucet: String): Int {
        val q = dotaz(cf, p, ucet)
        q.nastav(kSecMatchLimit, kSecMatchLimitOne)
        val n = api.najdi(q)
        cf.drz(n.hodnota)
        return n.status
    }

    /** 0 = atributy v pořádku (případně po opravě), jinak OSStatus čtení/opravy nebo [CHYBA_ATRIBUTU]. */
    private fun overAtributy(cf: CfObor, p: EetEnvironment, ucet: String): Int {
        val prvni = atributy(cf, p, ucet)
        if (prvni != CHYBA_ATRIBUTU) return prvni
        val zmeny = cf.slovnik()
        zakladniAtributy(zmeny)
        val s = api.uprav(dotaz(cf, p, ucet), zmeny)
        return if (s != OsStatus.USPECH) s else atributy(cf, p, ucet)
    }

    private fun atributy(cf: CfObor, p: EetEnvironment, ucet: String): Int {
        val q = dotaz(cf, p, ucet)
        q.nastav(kSecReturnAttributes, kCFBooleanTrue)
        q.nastav(kSecMatchLimit, kSecMatchLimitAll)
        val n = api.najdi(q)
        cf.drz(n.hodnota)
        if (n.status != OsStatus.USPECH) return n.status
        val polozky = polozkyPole(n.hodnota).mapNotNull { slovnikZ(it) }
        return if (polozky.isNotEmpty() && polozky.all { spravneAtributy(it) }) OsStatus.USPECH else CHYBA_ATRIBUTU
    }

    /**
     * Dotaz na položku trezoru: třída GenericPassword, služba prostředí, účet jen `znacka`, `stav` nebo
     * `stav.vadny-…`; jiný účet je chyba volajícího ([IllegalArgumentException]).
     */
    internal fun dotaz(cf: CfObor, p: EetEnvironment, ucet: String): CFMutableDictionaryRef {
        require(ucet == Ucet.ZNACKA.nazev || ucet == Ucet.STAV.nazev || ODLOZENY.matches(ucet)) {
            "Neplatný účet trezoru"
        }
        val d = cf.slovnik()
        d.nastav(kSecClass, kSecClassGenericPassword)
        d.nastav(kSecAttrService, cf.text(sluzbaTrezoru(p)))
        d.nastav(kSecAttrAccount, cf.text(ucet))
        return d
    }

    companion object {
        /**
         * Vlastní kód adaptéru: atributy položky nesedí ani po opravě. Mimo kódy Security (−25xxx, −26xxx, −34xxx,
         * −67xxx) i vlastní kódy trezoru `core` (`KOD_TREZOR_*` −1001 … −1005) a nekoliduje s −1 v logu chyb souborů.
         */
        const val CHYBA_ATRIBUTU: Int = -1101

        internal const val MAX_KOLIZI = 1000
        private const val PRIPONA_VADNY = ".vadny-"
        private val ODLOZENY = Regex("^stav\\.vadny-[0-9]{1,19}(-[0-9]{1,4})?$")
        private val SYSTEMOVE = PolozkyKeychainu(SystemovyKeychain)

        fun systemove(): PolozkyKeychainu = SYSTEMOVE

        /** `kSecAttrService` trezoru prostředí (jiná služba než metadata klíčů `cz.ok3nko.pokladna.eet.*`). */
        internal fun sluzbaTrezoru(p: EetEnvironment): String = "cz.ok3nko.pokladna.trezor." + p.name
    }
}

/** Nejvýš `max + 1` bajtů `CFData` (delší obsah se nekopíruje celý). */
private fun nejvys(d: CFDataRef, max: Int): ByteArray {
    if (CFDataGetLength(d) <= max) return bajty(d)
    val p: CPointer<ByteVar>? = CFDataGetBytePtr(d)?.reinterpret()
    return p?.readBytes(max + 1) ?: ByteArray(0)
}
