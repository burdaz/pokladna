package cz.ok3nko.pokladna.core.fronta

/** Jediné místo prahů upozornění na konec platnosti certifikátu (docs/49 kap. 2.1). Den = 86 400 s. */
object PrahyCertifikatu {
    const val BRZY_S = 30L * 86_400
    const val VELMI_BRZY_S = 7L * 86_400

    /**
     * Pásmo pro `platny_do` proti [ref] (`Lhuty.tedRef`), nebo `null` (platí déle než 30 dní). Hranice patří do
     * přísnějšího pásma; [PasmoCertifikatu.NEPOUZITELNY] od stejné rezervy jako blokace `CERT_NEPOUZITELNY`.
     */
    fun pasmo(platnyDo: Long, ref: Long): PasmoCertifikatu? = when {
        platnyDo <= ref + Lhuty.REZERVA_PLATNOSTI_S -> PasmoCertifikatu.NEPOUZITELNY
        platnyDo <= ref + VELMI_BRZY_S -> PasmoCertifikatu.VELMI_BRZY
        platnyDo <= ref + BRZY_S -> PasmoCertifikatu.BRZY
        else -> null
    }
}
