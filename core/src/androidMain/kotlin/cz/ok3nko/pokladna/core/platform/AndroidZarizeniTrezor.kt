package cz.ok3nko.pokladna.core.platform

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import co.touchlab.kermit.Logger
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.certifikat.AliasKlice
import cz.ok3nko.eet.crypto.KlicoveUloziste
import cz.ok3nko.eet.crypto.StavAliasu
import cz.ok3nko.eet.epochSecondsNow
import cz.ok3nko.pokladna.core.log.Tagy
import cz.ok3nko.pokladna.core.platform.SouborTrezoru.Companion.sufix
import java.io.File
import java.security.KeyStore
import javax.crypto.KeyGenerator
import kotlin.coroutines.cancellation.CancellationException

private const val ANDROID_KEYSTORE = "AndroidKeyStore"
private const val HMAC_BITU = 256

/** Jedna instance na proces; adresář `noBackupFilesDir/trezor` odvozuje `core` (docs/32 kap. 3.1). */
fun zarizeniTrezor(context: Context): ZarizeniTrezor = TrezorProcesu.instance(context.applicationContext)

private object TrezorProcesu {
    @Volatile
    private var trezor: ZarizeniTrezor? = null

    fun instance(context: Context): ZarizeniTrezor = trezor ?: synchronized(this) {
        trezor ?: AndroidZarizeniTrezor(
            adresar = File(context.noBackupFilesDir, "trezor"),
            klice = KlicoveUloziste(),
            keyStore = { KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) } },
        ).also { trezor = it }
    }
}

/**
 * Trezor Androidu (docs/32 kap. 3): značka instalace = alias v AndroidKeyStore
 * `eet-instalace-{produkce|playground}-{uuid}` (HMAC-SHA256, jen `PURPOSE_SIGN`, bez autentizace a bez StrongBoxu,
 * klíč se nepoužívá); stav řady a čas FS v souboru ([SouborTrezoru]). **Žádná metoda nehází.** Log jen operace,
 * náš kód a číselný kód KeyStore – nikdy alias, UUID, cesta ani zpráva výjimky.
 */
@Suppress("TooManyFunctions") // implementace smlouvy ZarizeniTrezor (8 metod) + pomocné
internal class AndroidZarizeniTrezor(
    private val adresar: File,
    private val klice: KlicoveUloziste,
    private val keyStore: () -> KeyStore,
    private val ted: () -> Long = ::epochSecondsNow,
    private val log: Logger = Logger.withTag(Tagy.DB),
) : ZarizeniTrezor {
    override val podporujeStavRady = true
    override val prechodneKody = setOf(KOD_KEYSTORE_PRECHODNY)
    override val produkcni = true

    private fun soubor(p: EetEnvironment) = SouborTrezoru(adresar, p)

    // --- značka instalace (AndroidKeyStore) ---

    override fun znackaInstalace(prostredi: EetEnvironment): Trezor<String> = try {
        val ks = keyStore()
        val p = prefix(prostredi)
        val aliasy = ks.aliases().toList().filter { it.startsWith(p) && ALIAS.matches(it) }
        val vybrany = if (aliasy.size > 1) nejnovejsi(ks, aliasy) else aliasy.singleOrNull()
        if (vybrany == null) Trezor.Chybi else Trezor.Nalezeno(vybrany.removePrefix(p))
    } catch (@Suppress("TooGenericExceptionCaught") e: Throwable) {
        pust(e)
        keystoreChyba("znackaInstalace", e)
    }

    /** Nejnovější podle data vzniku; chybějící datum nebo shoda nejnovějších → `null` (= `Chybi`). */
    private fun nejnovejsi(ks: KeyStore, aliasy: List<String>): String? {
        val data = aliasy.map { it to ks.getCreationDate(it)?.time }
        if (data.any { it.second == null }) return null
        val max = data.maxOf { checkNotNull(it.second) }
        val nejnovejsi = data.filter { it.second == max }
        return nejnovejsi.singleOrNull()?.first
    }

    override fun ulozZnackuInstalace(prostredi: EetEnvironment, uuid: String): Boolean = try {
        if (!UUID_PRISNE.matches(uuid)) {
            false
        } else {
            val ks = keyStore()
            val novy = prefix(prostredi) + uuid
            if (!ks.containsAlias(novy)) zaloz(novy)
            smazOstatni(ks, prostredi, novy)
            true
        }
    } catch (@Suppress("TooGenericExceptionCaught") e: Throwable) {
        pust(e)
        keystoreChyba("ulozZnackuInstalace", e)
        false
    }

    /**
     * Klíč značky se nikdy nepoužívá, nese jen alias (docs/32 kap. 3.2). HMAC-SHA256 s `PURPOSE_SIGN` (ne AES
     * `PURPOSE_ENCRYPT`): kontrola klíčů K1 povoluje jen podpisový účel; bez autentizace (výchozí) a bez StrongBoxu.
     */
    private fun zaloz(alias: String) {
        val g = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256, ANDROID_KEYSTORE)
        g.init(
            KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_SIGN)
                .setKeySize(HMAC_BITU)
                .build(),
        )
        g.generateKey()
    }

    /** Maže jen aliasy téhož prostředí, které projdou [ALIAS] (nikdy `eet-prod-*`/`eet-pg-*`); selhání → log W. */
    private fun smazOstatni(ks: KeyStore, prostredi: EetEnvironment, ponechat: String) {
        val p = prefix(prostredi)
        val ostatni = ks.aliases().toList().filter { it != ponechat && it.startsWith(p) && ALIAS.matches(it) }
        for (a in ostatni) {
            try {
                ks.deleteEntry(a)
            } catch (@Suppress("TooGenericExceptionCaught") e: Throwable) {
                pust(e)
                log.w { "Trezor smazání staré značky selhalo: ${e::class.simpleName}, kód ${ciselnyKod(e)}" }
            }
        }
    }

    override fun existujeAlias(alias: String, instalace: String): Trezor<Boolean> = try {
        val p = EetEnvironment.entries.firstOrNull { AliasKlice.platny(it, alias) }
        if (p == null) {
            Trezor.Nalezeno(false)
        } else {
            when (val s = klice.existuje(p, alias, null)) {
                StavAliasu.Ano -> Trezor.Nalezeno(true)

                StavAliasu.Ne -> Trezor.Nalezeno(false)

                // klasifikaci (přechodná chyba) určí přímý dotaz; `KlicoveUloziste` ji nepředává
                is StavAliasu.Nedostupny -> try {
                    val ks = keyStore()
                    Trezor.Nalezeno(ks.containsAlias(alias) && ks.isKeyEntry(alias))
                } catch (@Suppress("TooGenericExceptionCaught") e: Throwable) {
                    pust(e)
                    keystoreChyba("existujeAlias", e, s.kod)
                }
            }
        }
    } catch (@Suppress("TooGenericExceptionCaught") e: Throwable) {
        pust(e)
        keystoreChyba("existujeAlias", e)
    }

    // --- stav řady a čas FS (soubor) ---

    override fun stavyRady(prostredi: EetEnvironment): Trezor<List<StavRady>> = try {
        when (val c = soubor(prostredi).cti()) {
            is SouborTrezoru.Cteni.Ok -> Trezor.Nalezeno(c.obsah.polozky.sortedBy { it.poradi }.map(::stav))
            SouborTrezoru.Cteni.Chybi -> Trezor.Nalezeno(emptyList())
            SouborTrezoru.Cteni.Vadny -> souborChyba("stavyRady", KOD_TREZOR_VADNY)
            SouborTrezoru.Cteni.Io -> souborChyba("stavyRady", KOD_TREZOR_IO)
        }
    } catch (@Suppress("TooGenericExceptionCaught") e: Throwable) {
        pust(e)
        log.w { "Trezor stavyRady: výjimka ${e::class.simpleName}" }
        Trezor.Nedostupny(KOD_TREZOR_IO)
    }

    private fun stav(p: SouborTrezoru.Polozka) = StavRady(p.rok, p.z, p.posledni)

    override fun ulozStavRady(prostredi: EetEnvironment, stav: StavRady): Boolean = bezVyjimky("zapisStavu") {
        soubor(prostredi).uprav { o -> o.sPolozkou(stav) }
    }

    override fun casFs(prostredi: EetEnvironment): Trezor<Long> = try {
        when (val c = soubor(prostredi).cti()) {
            is SouborTrezoru.Cteni.Ok -> c.obsah.casFs?.let { Trezor.Nalezeno(it) } ?: Trezor.Chybi
            SouborTrezoru.Cteni.Chybi -> Trezor.Chybi
            SouborTrezoru.Cteni.Vadny -> souborChyba("casFs", KOD_TREZOR_VADNY)
            SouborTrezoru.Cteni.Io -> souborChyba("casFs", KOD_TREZOR_IO)
        }
    } catch (@Suppress("TooGenericExceptionCaught") e: Throwable) {
        pust(e)
        log.w { "Trezor casFs: výjimka ${e::class.simpleName}" }
        Trezor.Nedostupny(KOD_TREZOR_IO)
    }

    override fun ulozCasFs(prostredi: EetEnvironment, cas: Long): Boolean = bezVyjimky("zapisCasu") {
        SouborTrezoru.casPlatny(cas) && soubor(prostredi).uprav { o -> o.sCasem(cas) }
    }

    override fun odlozVadnyStav(prostredi: EetEnvironment): Boolean = bezVyjimky("odlozVadnyStav") {
        soubor(prostredi).odlozVadny(ted())
    }

    // --- pomocné ---

    private inline fun bezVyjimky(op: String, blok: () -> Boolean): Boolean = try {
        blok()
    } catch (@Suppress("TooGenericExceptionCaught") e: Throwable) {
        pust(e)
        log.w { "Trezor $op: výjimka ${e::class.simpleName}" }
        false
    }

    /** Zrušení korutiny se nikdy nepolyká (smlouva „žádná metoda nehází“ se týká chyb, ne zrušení). */
    private fun pust(e: Throwable) {
        if (e is CancellationException) throw e
    }

    private fun <T> souborChyba(op: String, kod: Int): Trezor<T> {
        log.w { "Trezor $op: soubor nedostupný, kód $kod" }
        return Trezor.Nedostupny(kod)
    }

    private fun keystoreChyba(op: String, e: Throwable, kodZ: Long? = null): Trezor.Nedostupny {
        val kod = if (jePrechodna(e)) KOD_KEYSTORE_PRECHODNY else KOD_KEYSTORE
        log.w { "Trezor $op: KeyStore kód $kod, ${e::class.simpleName}, číselný ${ciselnyKod(e) ?: kodZ}" }
        return Trezor.Nedostupny(kod)
    }

    private fun prefix(p: EetEnvironment) = "eet-instalace-${p.sufix()}-"

    private companion object {
        val ALIAS = Regex("^eet-instalace-(produkce|playground)-[0-9a-f-]{36}$")
        val UUID_PRISNE = Regex("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$")
    }
}

/**
 * `KeyStoreException.isTransientFailure` existuje od API 33; na API 31–32 je výsledek vždy `false` (fail-closed).
 * Hledá se v řetězci příčin (nejvýš 8 úrovní).
 */
private fun jePrechodna(e: Throwable): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
    return try {
        Api33.prechodna(e)
    } catch (@Suppress("SwallowedException") _: LinkageError) {
        false
    }
}

private fun ciselnyKod(e: Throwable): Int? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
    return try {
        Api33.kod(e)
    } catch (@Suppress("SwallowedException") _: LinkageError) {
        null
    }
}

private object Api33 {
    private const val MAX_PRICIN = 8

    @android.annotation.TargetApi(Build.VERSION_CODES.TIRAMISU)
    fun prechodna(e: Throwable): Boolean = najdi(e)?.isTransientFailure == true

    @android.annotation.TargetApi(Build.VERSION_CODES.TIRAMISU)
    fun kod(e: Throwable): Int? = najdi(e)?.numericErrorCode

    @android.annotation.TargetApi(Build.VERSION_CODES.TIRAMISU)
    private fun najdi(e: Throwable): android.security.KeyStoreException? {
        var t: Throwable? = e
        var n = 0
        while (t != null && n < MAX_PRICIN) {
            if (t is android.security.KeyStoreException) return t
            t = t.cause
            n++
        }
        return null
    }
}
