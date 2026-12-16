package cz.ok3nko.pokladna.core.fronta

/** Stav fronty pro uzávěrku (docs/35 kap. 6.2): počty čekajících a odmitnutých, lhůty 24/48 h (R7) a blokace. */
internal class PodkladyUzaverky(
    val ceka: Int,
    val odmitnuto: Int,
    val po24h: Int,
    val po48h: Int,
    val blokace: Set<Blokace>,
)
