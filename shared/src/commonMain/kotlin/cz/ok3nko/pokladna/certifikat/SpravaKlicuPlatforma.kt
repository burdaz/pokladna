package cz.ok3nko.pokladna.certifikat

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.certifikat.OverenyCertifikat
import cz.ok3nko.eet.crypto.EetSigner
import cz.ok3nko.eet.crypto.KlicoveUloziste
import cz.ok3nko.eet.crypto.NactenyP12
import cz.ok3nko.eet.crypto.OvereniKlice
import cz.ok3nko.eet.crypto.UlozeniKlice
import cz.ok3nko.pokladna.core.platform.SpravaKlicu
import cz.ok3nko.pokladna.prostredi.SestaveniInfo

/**
 * Tenký obal [KlicoveUloziste] (finální třída `eet`) kvůli testům `shared` – ViewModel diagnostiky a adaptér
 * [SpravaKlicuPlatforma] se testují s fake. Metody jsou BLOKUJÍCÍ (AndroidKeyStore, Keychain).
 */
internal interface UlozisteKlicuPlatformy {
    fun uloz(overeny: OverenyCertifikat, p12: NactenyP12, instalace: String): UlozeniKlice
    fun overUlozeny(prostredi: EetEnvironment, alias: String, certifikatDer: ByteArray): OvereniKlice
    fun smaz(prostredi: EetEnvironment, alias: String): Boolean
    fun zapsaneVTomtoBehu(): Set<String>
    fun seznam(prostredi: EetEnvironment): List<String>
    fun ulozenyCertifikat(prostredi: EetEnvironment, alias: String): ByteArray?
    fun podepisovac(prostredi: EetEnvironment, alias: String, certifikatDer: ByteArray): EetSigner
    fun smazAliasSpiku(): Boolean
}

/** Delegace na [KlicoveUloziste] (zámek klíčů `ZamekKlicu` drží `eet` uvnitř každé metody). */
internal class KlicoveUlozisteObal(private val u: KlicoveUloziste) : UlozisteKlicuPlatformy {
    override fun uloz(overeny: OverenyCertifikat, p12: NactenyP12, instalace: String) = u.uloz(overeny, p12, instalace)

    override fun overUlozeny(prostredi: EetEnvironment, alias: String, certifikatDer: ByteArray) =
        u.overUlozeny(prostredi, alias, certifikatDer)

    override fun smaz(prostredi: EetEnvironment, alias: String) = u.smaz(prostredi, alias)

    override fun zapsaneVTomtoBehu() = u.zapsaneVTomtoBehu()

    override fun seznam(prostredi: EetEnvironment) = u.seznam(prostredi)

    override fun ulozenyCertifikat(prostredi: EetEnvironment, alias: String) = u.ulozenyCertifikat(prostredi, alias)

    override fun podepisovac(prostredi: EetEnvironment, alias: String, certifikatDer: ByteArray) =
        u.podepisovac(prostredi, alias, certifikatDer)

    override fun smazAliasSpiku() = u.smazAliasSpiku()
}

/**
 * Úložiště klíčů pro import certifikátu v `core` (docs/31 kap. 6.1, [C1 A]): delegace na [KlicoveUloziste].
 *
 * **V ladicím sestavení odmítne `overeny.prostredi == PRODUKCE` bez I/O** (`Chyba("produkceVDebug")`, bz 2):
 * produkční klíč se do úložiště debug buildu nikdy nezapíše. Pojistka navíc k tomu, že debug graf PRODUKCE DB nemá
 * (docs/27). DI (`spravaCertifikatu`, `UlozisteKlicu`) zapojí PR 7.
 */
class SpravaKlicuPlatforma internal constructor(
    private val uloziste: UlozisteKlicuPlatformy,
    private val jeLadici: Boolean,
) : SpravaKlicu {

    constructor(uloziste: KlicoveUloziste, sestaveni: SestaveniInfo) :
        this(KlicoveUlozisteObal(uloziste), sestaveni.jeLadici)

    override fun uloz(overeny: OverenyCertifikat, p12: NactenyP12, instalace: String): UlozeniKlice =
        if (jeLadici && overeny.prostredi == EetEnvironment.PRODUKCE) {
            UlozeniKlice.Chyba(PRODUKCE_V_DEBUG)
        } else {
            uloziste.uloz(overeny, p12, instalace)
        }

    override fun overUlozeny(prostredi: EetEnvironment, alias: String, certifikatDer: ByteArray): OvereniKlice =
        uloziste.overUlozeny(prostredi, alias, certifikatDer)

    override fun smaz(prostredi: EetEnvironment, alias: String): Boolean = uloziste.smaz(prostredi, alias)

    override fun zapsaneVTomtoBehu(): Set<String> = uloziste.zapsaneVTomtoBehu()

    override fun toString(): String = "SpravaKlicuPlatforma(ladici=$jeLadici)"

    internal companion object {
        /** Původ odmítnutí produkčního klíče v ladicím sestavení (docs/31 kap. 4.1, 6.1). */
        const val PRODUKCE_V_DEBUG = "produkceVDebug"
    }
}
