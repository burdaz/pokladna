package cz.ok3nko.pokladna.prostredi

private const val SEKUND_V_HODINE = 3600L
private const val SEKUND_VE_DNI = 24 * SEKUND_V_HODINE

/** Doba platnosti buildu z TestFlightu od nahrání (docs/54 kap. 5.4). */
internal const val PLATNOST_BUILDU_S: Long = 90 * SEKUND_VE_DNI

/** Pruh s upozorněním se ukáže od tohoto okamžiku před koncem platnosti (a po něm). */
internal const val PRUH_PRED_KONCEM_S: Long = 7 * SEKUND_VE_DNI

/** Hodiny před koncem platnosti, kdy se naplánuje místní oznámení (nejdřív nejdřívější). */
internal val OZNAMENI_PRED_KONCEM_H: List<Int> = listOf(48, 24, 2)

/** Termín místního oznámení: [hodinPredKoncem] (48/24/2) a okamžik [terminS] (s od epochy). */
internal data class TerminOznameniBuildu(val hodinPredKoncem: Int, val terminS: Long)

/**
 * Platnost buildu z TestFlightu: [konecS] (s od epochy) = čas sestavení + 90 dní. Konzervativně od sestavení, ne od
 * nahrání (sestavení je dřív, takže pruh a oznámení přijdou spíš dřív než později).
 */
internal data class PlatnostBuildu(val konecS: Long) {
    /** Pruh se ukáže 7 dní před koncem a zůstane i po konci. */
    fun maSePruh(tedS: Long): Boolean = tedS >= konecS - PRUH_PRED_KONCEM_S

    /** Platnost už skončila (build mohl přestat fungovat). */
    fun jePoKonci(tedS: Long): Boolean = tedS >= konecS

    /** Termíny oznámení 48, 24 a 2 h před koncem, jen ty, které jsou v budoucnosti (`termín > ted`). */
    fun terminyOznameni(tedS: Long): List<TerminOznameniBuildu> =
        OZNAMENI_PRED_KONCEM_H.map { TerminOznameniBuildu(it, konecS - it * SEKUND_V_HODINE) }
            .filter { it.terminS > tedS }

    companion object {
        fun zSestaveni(sestavenoS: Long): PlatnostBuildu = PlatnostBuildu(sestavenoS + PLATNOST_BUILDU_S)
    }
}

/**
 * Zdroj platnosti buildu pro UI. Registruje ho jen iOS (vždy; `null` mimo TestFlight a bez klíče sestavení);
 * Android ho neregistruje a nic se neukáže.
 */
internal fun interface ZdrojPlatnostiBuildu {
    fun platnost(): PlatnostBuildu?
}
