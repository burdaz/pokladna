package cz.ok3nko.pokladna.export

import co.touchlab.kermit.Logger
import io.github.vinceglb.filekit.PlatformFile
import kotlin.coroutines.cancellation.CancellationException

/** Nejvyšší velikost souboru, který se čte zpět k ověření (64 MiB, docs/35 kap. 7.7). */
const val LIMIT_64_MIB: Int = 64 * 1024 * 1024

/** Typ chyby implementací bez podpory souborů (iOS stub). */
const val TYP_NEPODPOROVANO: String = "Nepodporovano"

/** Výsledek zápisu a kopie pro sdílení. Texty výjimek, URI ani cesty se do výsledků nedostanou (jen typ). */
sealed interface VysledekSouboru {
    /** [cesta] je vyplněná jen u kopie pro sdílení. */
    class Ok(val cesta: String? = null) : VysledekSouboru {
        override fun toString() = "VysledekSouboru.Ok"
    }

    /** Cíl nebo zdroj není povolený `content://` s cizí authority (bez I/O). */
    data object NeplatnyCil : VysledekSouboru

    /** Název neodpovídá žádnému vzoru `NazvyExportu`. */
    data object NeplatnyNazev : VysledekSouboru

    /** [typ] je jen `simpleName` výjimky (`Nepodporovano` na iOS). */
    data class Chyba(val typ: String) : VysledekSouboru
}

/** Výsledek zpětného čtení. */
sealed interface CteniSouboru {
    class Ok(val bajty: ByteArray) : CteniSouboru {
        override fun toString() = "CteniSouboru.Ok"
    }

    /** Soubor je delší než limit (čtení se zastavilo na limit + 1 B). */
    data object PrilisVelky : CteniSouboru

    data object NeplatnyCil : CteniSouboru

    data class Chyba(val typ: String) : CteniSouboru
}

/**
 * Umístění, které obsluha vybrala. Tok ho jen předává implementaci [SouboryExportu] a `PlatformFile` nezná: FileKit
 * 0.15 je přeložený pro Javu 21 a testy toku běží v CI na Javě 17 (na Androidu se třídy převádějí do dexu).
 */
interface VybraneUmisteni

/** Produkční [VybraneUmisteni]: výsledek systémového výběru FileKitu. */
class UmisteniFileKit(val soubor: PlatformFile) : VybraneUmisteni

/**
 * Jediné místo zápisu, čtení a mazání souborů exportu v `shared` (docs/40 kap. 6.3; výjimka Z12/Z12b jen pro
 * Android implementaci). Nic z toho se neloguje kromě typu výjimky.
 */
interface SouboryExportu {
    /**
     * Android: jen `content://` s cizí authority; zápis `"wt"`, ústup na `"w"` se zalogovaným typem. iOS: soubor už
     * do cíle zkopíroval systémový výběr z [pripravUlozeni], tady se jen ověří, že cíl je `file://`.
     */
    suspend fun zapis(cil: VybraneUmisteni, bajty: ByteArray): VysledekSouboru

    /** Po blocích s vlastním počítadlem, nejvýš [limit] + 1 B; víc = [CteniSouboru.PrilisVelky]. */
    suspend fun precti(zdroj: VybraneUmisteni, limit: Int = LIMIT_64_MIB): CteniSouboru

    /**
     * Před systémovým výběrem umístění (jen iOS, docs/53 Q14 B): hotová kopie [bajty] pod [nazev] ve vlastním
     * adresáři, kterou systémový výběr zkopíruje do cíle (`asCopy`). Android nic nedělá (zapisuje [zapis]).
     */
    suspend fun pripravUlozeni(nazev: String, bajty: ByteArray): VysledekSouboru = VysledekSouboru.Ok()

    /**
     * Po výběru (i zrušeném) smaže kopii z [pripravUlozeni]. `false` = kopie dál existuje: ověření se nesmí
     * spustit (mohlo by přečíst vlastní kopii místo uloženého souboru). Android nic nedělá.
     */
    suspend fun uvolniUlozeni(nazev: String): Boolean = true

    /** Kopie ve vlastním adresáři; název ověřený `NazvyExportu.jePlatny`; před zápisem [uklid]. */
    suspend fun kopieProSdileni(nazev: String, bajty: ByteArray): VysledekSouboru

    /** Smaže jen soubory (`isFile`) s platným názvem exportu (i `.tmp`) starší 24 h; bez rekurze. */
    suspend fun uklid()
}

/** Úklid, který nikdy nehodí výjimku (start aplikace, otevření Exportu); chyba jde jen do logu jako `simpleName`. */
suspend fun SouboryExportu.uklidBezpecne(logger: Logger?) {
    try {
        uklid()
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        logger?.w { "export uklid vyjimka=${e::class.simpleName}" }
    }
}

/** Přípona názvu souboru bez tečky (pro systémový výběr umístění; nikde natvrdo `csv`, docs/41 E2). */
fun priponaNazvu(nazev: String): String = nazev.substringAfterLast('.', "")

/** Název bez přípony (návrh názvu pro systémový výběr). */
fun nazevBezPripony(nazev: String): String = nazev.substringBeforeLast('.')
