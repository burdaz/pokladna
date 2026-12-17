package cz.ok3nko.pokladna.core.fronta

import cz.ok3nko.eet.api.EetEnvironment

/** Tržba k odeslání (Data beze změny, R1: prostředí tržby). `toString` bez Dat. */
internal class TrzbaKOdeslani(
    val id: Long,
    val prostredi: EetEnvironment,
    val poradCis: String,
    val dataXml: String,
    val datTrzby: Long,
) {
    override fun toString(): String = "Trzba($id)"
}

/** Výsledek získání odesílače pro ověřovací zprávu (`FrontaEet.odesilacProOvereni`). */
internal sealed interface OdesilacProOvereni {
    class Ok(val odesilac: cz.ok3nko.eet.odesilani.EetOdesilac) : OdesilacProOvereni

    /** B-2: PRODUKCE se zavřenou bránou (od fáze 5 otevřená). */
    data object Zavreno : OdesilacProOvereni

    /** Trvalé nepovolení prostředí (IAE z továrny, odesílač jiného prostředí). */
    data object Nepovoleno : OdesilacProOvereni

    /** Přechodná chyba továrny nebo HTTP klienta – zkusit znovu. */
    data object Nedostupny : OdesilacProOvereni
}

/** Aktivní certifikát z DB [F7]; klíč je v platformním úložišti pod [alias] (= `AliasKlice.pro(prostředí, otisk)`). */
internal class CertifikatPokusu(
    val id: Long,
    val alias: String,
    val der: ByteArray,
    val platnyOd: Long,
    val platnyDo: Long,
    val otiskSha256: String,
) {
    override fun toString(): String = "Certifikat($id)"
}

/** Zabraný pokus (T4). */
internal class PokusZabrany(
    val id: Long,
    val trzbaId: Long,
    val uuid: String,
    val prvni: Boolean,
    val certifikatId: Long,
)

/** Výsledek T4. */
internal sealed interface Zabrani {
    class Ok(val pokus: PokusZabrany) : Zabrani

    data object UzBezi : Zabrani

    /** Tržba už není `CEKA`, nebo má odeslaný pokus při blokaci (R27). */
    data object UzOdeslano : Zabrani

    /** Aktivní certifikát se mezitím změnil nebo není platný. */
    data object Certifikat : Zabrani

    class Selhalo(val deterministicka: Boolean) : Zabrani
}

/** Kurzor výběru (dat_trzby, id) – op 12. */
internal data class Kurzor(val datTrzby: Long, val id: Long) {
    companion object {
        val ZACATEK = Kurzor(Long.MIN_VALUE, Long.MIN_VALUE)
    }
}

/** Chyba konzistence fronty zjištěná vlastní kontrolou (počet řádků) – deterministická (kap. 4.1). */
internal class NekonzistenceFrontyException(zprava: String) : IllegalStateException(zprava)
