package cz.ok3nko.pokladna.printing

/** Nejdelší čekání na první stav rádia před tiskem (docs/53 kap. 6.3). */
private const val CEKANI_NA_STAV_MS = 2_000L

/** Stav pro UI. Dialog ani centrál nevyvolá: stačí `CBManager.authorization` a poslední známý stav rádia. */
internal fun stavUi(opravneni: OpravneniBt, radio: StavRadia?): StavBluetoothUi = when (opravneni) {
    OpravneniBt.NEURCENO, OpravneniBt.ZAKAZANO -> StavBluetoothUi.CHYBI_OPRAVNENI

    OpravneniBt.OMEZENO -> StavBluetoothUi.OMEZENY

    OpravneniBt.POVOLENO -> when (radio) {
        StavRadia.VYPNUTO -> StavBluetoothUi.VYPNUTY

        StavRadia.NEPODPOROVANO -> StavBluetoothUi.NEDOSTUPNY

        // neznámý stav (centrál ještě není) rozhodne až hledání nebo tisk; `unauthorized` je po právě uděleném
        // povolení zastaralý stav, o oprávnění rozhoduje jen `authorization` (jinak blikne „zamítnuté“)
        StavRadia.ZAPNUTO, StavRadia.NEZNAMY, StavRadia.NEPOVOLENO, null -> StavBluetoothUi.ZAPNUTY
    }
}

/** Podmínky před tiskem (docs/47 kap. 8.3, docs/53 kap. 6.3). Tisk je akce obsluhy: centrál smí vzniknout. */
internal class StavBluetoothIos(private val central: CentralBluetooth) : PodminkyTisku {
    override suspend fun over(druh: DruhPripojeni): ChybaTisku? = when (central.opravneni()) {
        OpravneniBt.NEURCENO, OpravneniBt.ZAKAZANO -> ChybaTisku.CHYBI_OPRAVNENI

        OpravneniBt.OMEZENO -> ChybaTisku.BT_OMEZENY

        OpravneniBt.POVOLENO -> {
            central.zajisti()
            when (central.cekej(CEKANI_NA_STAV_MS)) {
                StavRadia.VYPNUTO -> ChybaTisku.BT_VYPNUTY
                StavRadia.NEPODPOROVANO -> ChybaTisku.BT_NEPODPOROVAN
                StavRadia.ZAPNUTO, StavRadia.NEZNAMY, StavRadia.NEPOVOLENO, null -> null
            }
        }
    }
}

/**
 * Kroky Bluetooth na iPhonu. Zapnout rádio ani otevřít párování z aplikace nejde ([zapni], [otevriParovani] =
 * `false`, UI radí slovně).
 *
 * @param otevriNastaveni otevře nastavení aplikace (`UIApplicationOpenSettingsURLString`)
 */
internal class BluetoothIos(private val central: CentralBluetooth, private val otevriNastaveni: () -> Boolean) :
    BluetoothPlatformy {
    /** Po žádosti o oprávnění ohlásit výsledek; nastaví [rememberBluetooth]. */
    var poZadosti: () -> Unit = {}

    /** Žádost čeká na odpověď uživatele. */
    var cekaNaZadost = false
        private set

    override val ios: Boolean get() = true

    override fun stav(): StavBluetoothUi = stavUi(central.opravneni(), central.posledni())

    override fun zadejOpravneni() {
        cekaNaZadost = true
        if (central.opravneni() == OpravneniBt.NEURCENO) {
            central.zajisti() // systémový dotaz; odpověď ohlásí delegát nebo návrat do popředí
        } else {
            // zamítnuté oprávnění dotaz znovu neukáže: rovnou nabídnout nastavení
            vyridZadost()
        }
    }

    /** Dokončí čekající žádost, je-li už o oprávnění rozhodnuto. `false` = nic nečekalo nebo se ještě rozhoduje. */
    fun vyridZadost(): Boolean {
        if (!cekaNaZadost || central.opravneni() == OpravneniBt.NEURCENO) return false
        cekaNaZadost = false
        poZadosti()
        return true
    }

    override fun zapni(): Boolean = false

    override fun otevriParovani(): Boolean = false

    override fun otevriNastaveniAplikace(): Boolean = otevriNastaveni()
}
