package cz.ok3nko.pokladna.core.fronta

/** Lhůty R7 (docs/28 kap. 8.1 [F5], docs/25 kap. 17). */
internal object Lhuty {
    const val H24_S = 86_400L
    const val H48_S = 172_800L

    /** Tržba „v budoucnosti“ nad `tedRef + 300 s` jde do varování 24 h (fail-safe). */
    const val BUDOUCNOST_S = 300L

    /**
     * N15 a [C11 A]: rezerva platnosti certifikátu proti `tedRef` (10 min) – jedna konstanta pro frontu (T4,
     * blokace, časovač) i import (`Prosly`, `JesteNeplati`; docs/28 kap. 6.3, docs/31 kap. 5.2).
     */
    const val REZERVA_PLATNOSTI_S = 600L

    /** `tedRef = max(teď, čas FS, ověřený dat_prij)`. */
    fun tedRef(ted: Long, casFs: Long?, datPrijOvereny: Long?): Long = maxOf(ted, casFs ?: ted, datPrijOvereny ?: ted)

    fun lhuta(datTrzby: Long, tedRef: Long): Lhuta {
        val vek = tedRef - datTrzby
        return when {
            datTrzby > tedRef + BUDOUCNOST_S -> Lhuta.VAROVANI_24H
            vek >= H48_S -> Lhuta.KRITICKE_48H
            vek >= H24_S -> Lhuta.VAROVANI_24H
            else -> Lhuta.OK
        }
    }
}
