package cz.ok3nko.pokladna.certifikat

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.certifikat.OverenyCertifikat
import cz.ok3nko.eet.crypto.DruhChybyPodpisu
import cz.ok3nko.eet.crypto.NactenyP12
import cz.ok3nko.eet.crypto.OvereniKlice
import cz.ok3nko.eet.crypto.UlozeniKlice
import cz.ok3nko.pokladna.core.platform.SpravaKlicu

/**
 * Správa klíčů zkušebního procesu (docs/45 kap. 3.2): nemá žádné úložiště, **každý import odmítne** a nic nemaže.
 * Zkouška nemá certifikát; klíč se do ní nikdy nezapíše.
 */
internal object ZkusebniSpravaKlicu : SpravaKlicu {
    /** Původ odmítnutí pro [UlozeniKlice.Chyba]. */
    const val PUVOD_ODMITNUTO = "zkusebni"

    override fun uloz(overeny: OverenyCertifikat, p12: NactenyP12, instalace: String): UlozeniKlice =
        UlozeniKlice.Chyba(PUVOD_ODMITNUTO)

    override fun overUlozeny(prostredi: EetEnvironment, alias: String, certifikatDer: ByteArray): OvereniKlice =
        OvereniKlice.Chyba(DruhChybyPodpisu.KLIC_CHYBI, null)

    override fun smaz(prostredi: EetEnvironment, alias: String): Boolean = false

    override fun zapsaneVTomtoBehu(): Set<String> = emptySet()

    override fun toString(): String = "ZkusebniSpravaKlicu"
}
