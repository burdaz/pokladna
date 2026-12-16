package cz.ok3nko.pokladna.core.cas

/** Pásmo odchylky hodin zařízení od času FS (docs/29 kap. 3.1). */
enum class PasmoCasu { NEOVERENO, OK, VAROVANI, KRITICKE }

/**
 * Stav hodin proti FS (docs/29 kap. 3.2). Bez citlivých údajů. Nápovědu („celé hodiny“, AM/PM, datum) odvozuje
 * `shared` z [odchylkaS] a [nejistotaS].
 */
data class StavCasu(
    val pasmo: PasmoCasu,
    /** Čas zařízení − čas FS v s; > 0 = hodiny napřed. */
    val odchylkaS: Long?,
    val nejistotaS: Long?,
    /** `true` = přepočet z kotvy a monotónních hodin; `false` = jen poslední měření. */
    val zivy: Boolean,
    /** = verdikt pravidla 2a: živé `KRITICKE` a odchylka nepotvrzena. UI ho ukáže před zahájením prodeje i QR. */
    val blokujeProdej: Boolean,
    /** `KRITICKE`, ale odchylka potvrzena obsluhou (O-C1 A). */
    val potvrzeno: Boolean,
    /** Poslední zjištěné `dat_trzby − dat_prij` > 120 s v tomto běhu (hodiny byly při prodeji napřed). */
    val trzbaNapredS: Long?,
    /** Kódy varování FS 4 a 5 z odpovědí v tomto běhu. */
    val varovaniFs: Set<Int>,
    /** V tomto běhu se ukázalo, že monotónní hodiny nepočítají spánek (UI [fáze 4]: nápověda k hodinám). */
    val monoNespolehlive: Boolean = false,
) {
    companion object {
        val NEOVERENO = StavCasu(PasmoCasu.NEOVERENO, null, null, false, false, false, null, emptySet())
    }
}
