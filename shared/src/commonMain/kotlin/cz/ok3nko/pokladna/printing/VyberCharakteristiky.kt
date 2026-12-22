package cz.ok3nko.pokladna.printing

/** Charakteristika po discovery, nezávislá na BLE knihovně. */
class GattCharakteristika(
    val sluzba: String,
    val charakteristika: String,
    val write: Boolean,
    val writeWithoutResponse: Boolean,
    val notifyIndicate: Boolean,
) {
    override fun toString() = "GattCharakteristika"
}

/**
 * Výběr cíle zápisu (docs/47 kap. 5.1, D8/B1): (1) známé tiskové služby podle docs/10, (2) vzor UART (zápis a
 * notify/indicate ve stejné službě), (3) první zapisovatelná ve službě se 128bitovým UUID. Služby pro aktualizaci
 * firmwaru, HID a ostatní služby SIG se nikdy nepoužijí. Zápis s odezvou má přednost (řízení toku ATT).
 */
object VyberCharakteristiky {
    private const val ZAKLAD_SIG = "-0000-1000-8000-00805f9b34fb"
    private val reUuid = Regex("^[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}$")

    /** Známé služby v pořadí docs/10 s jejich tiskovou charakteristikou. */
    private val ZNAME: List<Pair<String, String>> = listOf(
        "e7810a71-73ae-499d-8c15-faa9aef0c3f2" to "bef8d6c9-9c21-4c9e-b632-bd58c1009f9f",
        "49535343-fe7d-4ae5-8fa9-9fafd205e455" to "49535343-8841-43f4-a8d4-ecbe34729bb3",
        sig("18f0") to sig("2af1"),
        sig("ffe0") to sig("ffe1"),
        sig("ff00") to sig("ff02"),
    )

    /** Jediné 16bitové služby SIG, do kterých se smí zapisovat. */
    private val POVOLENE_SIG = setOf(sig("18f0"), sig("ffe0"), sig("ff00"))

    /**
     * Aktualizace firmwaru (DFU, OTA, SMP) a HID: zápis by mohl rozbít cizí zařízení. Telink OTA je ověřena
     * v nástroji pvvx/TelinkOTA
     * (https://github.com/pvvx/pvvx.github.io/blob/master/ATC_MiThermometer/TelinkOTA.html).
     */
    private val ZAKAZANE = setOf(
        sig("fe59"), // Nordic DFU (secure)
        "00001530-1212-efde-1523-785feabcd123", // Nordic DFU (legacy)
        "8d53dc1d-1db7-4cd3-868b-8a527460aa84", // SMP (MCUmgr)
        "8e400001-f315-4f60-9fb8-838830daea50", // Nordic DFU (starší buttonless)
        "4d434850-253d-46b3-9923-e61b8e8215d7", // Microchip OTAU
        "f000ffc0-0451-4000-b000-000000000000", // TI OAD
        "f000ffd0-0451-4000-b000-000000000000", // TI OAD Reset
        "1d14d6ee-fd63-4fa1-bfa4-8f47b42119f0", // Silabs OTA
        sig("fef5"), // Dialog SUOTA
        "00010203-0405-0607-0809-0a0b0c0d1912", // Telink OTA
        sig("1812"), // HID
    )

    fun jeZnamaSluzba(uuid: String): Boolean = uuid.lowercase().let { u -> ZNAME.any { it.first == u } }

    /**
     * @param ulozeny cíl z profilu: dokud ho tiskárna nabízí včetně typu zápisu, zůstává (obsluha mohla typ zápisu
     * přepnout v průvodci); jinak se vybírá znovu
     */
    fun vyber(vse: List<GattCharakteristika>, ulozeny: BleCil? = null): BleCil? {
        val pouzitelne = vse.mapNotNull(::normalizuj).filter { jePovolena(it.sluzba) }
        if (ulozeny != null && pouzitelne.any { nabizi(it, ulozeny) }) return ulozeny
        val cil = znama(pouzitelne) ?: vzorUart(pouzitelne) ?: pouzitelne.firstOrNull(::zapisovatelna)
        return cil?.let { BleCil(it.sluzba, it.charakteristika, sOdezvou = it.write) }
    }

    private fun nabizi(c: GattCharakteristika, cil: BleCil): Boolean =
        c.sluzba == cil.sluzba.lowercase() && c.charakteristika == cil.charakteristika.lowercase() &&
            (if (cil.sOdezvou) c.write else c.writeWithoutResponse)

    private fun znama(vse: List<GattCharakteristika>): GattCharakteristika? {
        for ((sluzba, tiskova) in ZNAME) {
            val zapisovatelne = vse.filter { it.sluzba == sluzba && zapisovatelna(it) }
            val nalezena = zapisovatelne.firstOrNull { it.charakteristika == tiskova } ?: zapisovatelne.firstOrNull()
            if (nalezena != null) return nalezena
        }
        return null
    }

    private fun vzorUart(vse: List<GattCharakteristika>): GattCharakteristika? {
        val sNotifikaci = vse.filter { it.notifyIndicate }.map { it.sluzba }.toSet()
        return vse.firstOrNull { it.sluzba in sNotifikaci && zapisovatelna(it) }
    }

    private fun zapisovatelna(c: GattCharakteristika) = c.write || c.writeWithoutResponse

    /** Malá písmena; neplatné UUID se zahodí. */
    private fun normalizuj(c: GattCharakteristika): GattCharakteristika? {
        val sluzba = c.sluzba.lowercase()
        val charakteristika = c.charakteristika.lowercase()
        if (!reUuid.matches(sluzba) || !reUuid.matches(charakteristika)) return null
        return GattCharakteristika(sluzba, charakteristika, c.write, c.writeWithoutResponse, c.notifyIndicate)
    }

    private fun jePovolena(sluzba: String): Boolean =
        sluzba !in ZAKAZANE && (!sluzba.endsWith(ZAKLAD_SIG) || sluzba in POVOLENE_SIG)

    private fun sig(kratke: String) = "0000$kratke$ZAKLAD_SIG"
}
