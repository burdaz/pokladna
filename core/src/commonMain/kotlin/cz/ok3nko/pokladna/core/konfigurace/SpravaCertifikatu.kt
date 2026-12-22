package cz.ok3nko.pokladna.core.konfigurace

import cz.ok3nko.eet.certifikat.ChybaDer
import cz.ok3nko.eet.certifikat.DuvodOdmitnuti
import cz.ok3nko.eet.certifikat.VarovaniCertifikatu
import cz.ok3nko.eet.crypto.NactenyP12
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.fronta.PasmoCertifikatu
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek

// Veřejné typy importu certifikátu (docs/31 kap. 5.1). Výpisy bez EIČ, aliasu a subjektu (docs/31 kap. 4.5).

/**
 * Import a aktivace pokladního certifikátu (docs/31 kap. 5 [C1 A], N13): `PokladnaCore.spravaCertifikatu(klice)`.
 * Souběžné importy téže DB serializuje zámek `PokladnaCore.zamekCertifikatu` (i přes víc instancí).
 */
interface SpravaCertifikatu {
    /**
     * Import [p12] do DB tohoto prostředí (docs/31 kap. 5.2): kontroly, klíč, aktivace s auditem v jedné transakci,
     * háček fronty a úklid klíčů [C8 A]. [p12] **zavírá volající** (i po [ImportVysledek.VyzadujePotvrzeni] ho drží
     * jen po dobu dialogu, docs/31 kap. 5.1). [potvrzena] = **sjednocení všech** varování, která obsluha v tomto
     * dialogu dosud výslovně potvrdila (opakované volání po `VyzadujePotvrzeni` musí nést i dřív potvrzená).
     * Ven propadá jen zrušení před vstupem do transakce; transakce a kroky po commitu běží v `NonCancellable`.
     */
    suspend fun importuj(p12: NactenyP12, potvrzena: Set<VarovaniCertifikatu> = emptySet()): ImportVysledek

    /** Aktivní certifikát: `Ok(null)` = žádný; chyba čtení = `DbNedostupna`/`Chyba`, nikdy výjimka. */
    suspend fun aktivni(): ProdejVysledek<InfoCertifikatu?>
}

/** Co aktivace změnila (docs/31 kap. 5.2 N13, 5.7: vstup háčku fronty). */
enum class ZmenaCertifikatu {
    /** Nový řádek certifikátu, aktivovaný. */
    NOVY,

    /** Dřív importovaný (neaktivní) certifikát znovu aktivovaný. */
    ZNOVU_AKTIVOVAN,

    /** Opakovaný import aktivního certifikátu, klíč byl zapsán znovu (chyběl nebo nepodepisoval). */
    KLIC_OBNOVEN,

    /** Opakovaný import aktivního certifikátu s funkčním klíčem. */
    BEZ_ZMENY,
}

/**
 * Háček po commitu aktivace (docs/31 kap. 5.7 [C5 A]): volá se po každém [ImportVysledek.Aktivovan], nikdy neblokuje
 * (implementace jen zařadí práci: `FrontaEet.poAktivaciCertifikatu` = `scope.launch`). Na frontu ho zapojí
 * `PokladnaCore` (`init`).
 *
 * Volá se **pod zámkem `PokladnaCore.zamekCertifikatu`** a v `NonCancellable`: implementace nesmí suspendovat ani
 * blokovat a nesmí volat [SpravaCertifikatu.importuj] (Mutex není reentrantní → uváznutí).
 */
internal fun interface PoAktivaciCertifikatu {
    fun po(zmena: ZmenaCertifikatu)
}

/** Výsledek [SpravaCertifikatu.importuj] (docs/31 kap. 5.1, 7). */
sealed interface ImportVysledek {
    /** Aktivováno (commit proběhl); [info] = varování bez potvrzení (`VYDAVATEL_PG_NEZNAMY`, `BRZY_KONCI`). */
    data class Aktivovan(val id: Long, val zmena: ZmenaCertifikatu, val info: Set<VarovaniCertifikatu>) :
        ImportVysledek

    /**
     * Nepotvrzená varování ([VarovaniCertifikatu.vyzadujePotvrzeni]); nic se nezapsalo. [neodeslanychJinyEic] = počet
     * `CEKA`/`ODMITNUTA` s jiným EIČ (jen u `EIC_FRONTA_JINY`, [C12 A]).
     */
    data class VyzadujePotvrzeni(val varovani: Set<VarovaniCertifikatu>, val neodeslanychJinyEic: Int = 0) :
        ImportVysledek

    data class Odmitnut(val duvod: DuvodOdmitnutiImportu) : ImportVysledek

    /** Úložiště klíčů dočasně nedostupné (iOS před prvním odemčením); zkusit znovu. */
    data class KlicNedostupny(val kod: Long?) : ImportVysledek

    /** Zápis klíče selhal ([puvod] mj. `typKlice-*`, `vymena`, `atributy`, `vicePolozek`, `produkceVDebug`). */
    data class UlozeniSelhalo(val puvod: String) : ImportVysledek

    /** Uložený klíč neodpovídá certifikátu nebo nepodepisuje (nově zapsaný klíč se při neshodě smaže). */
    data object OvereniPodpisuSelhalo : ImportVysledek

    /** Stav DB se mezi kontrolou a transakcí změnil; nic se neaktivovalo, import zopakovat. */
    data object Neaktualni : ImportVysledek

    data class DbNedostupna(val zdravi: ZdraviDb) : ImportVysledek

    data object Zavreno : ImportVysledek

    /** Chyba programu nebo nejistý commit; [typ] = jen název třídy výjimky. Klíč zůstává, import je idempotentní. */
    data class Chyba(val typ: String) : ImportVysledek
}

/** Důvod odmítnutí importu (docs/31 kap. 5.1, 7). */
sealed interface DuvodOdmitnutiImportu {
    /** Vadný DER; [vRetezci] = ostatní certifikát `.p12` (ne leaf). */
    data class Parser(val chyba: ChybaDer, val vRetezci: Boolean) : DuvodOdmitnutiImportu

    /** Kontrola leaf nebo prostředí (N-4) certifikát odmítla. */
    data class Prostredi(val duvod: DuvodOdmitnuti) : DuvodOdmitnutiImportu

    /** `platny_do ≤ tedRef + 600 s`. */
    data object Prosly : DuvodOdmitnutiImportu

    /** [C11 A] `platny_od > tedRef + 600 s` (UI: zkontrolovat datum a čas v telefonu). */
    data object JesteNeplati : DuvodOdmitnutiImportu

    /** Klíč z `.p12` netvoří pár s certifikátem; nic nezapsáno. */
    data object ParNesouhlasi : DuvodOdmitnutiImportu

    /** Pod aliasem je klíč jiného páru (nikdy se nenahradí). */
    data object KlicNesouhlasi : DuvodOdmitnutiImportu

    /** Alias už patří jinému řádku certifikátu (jiný otisk se stejným prefixem 16 hex). */
    data object KolizeAliasu : DuvodOdmitnutiImportu

    /** `.p12` s víc než [MAX_OSTATNICH] ostatními certifikáty. */
    data object PrilisMnohoCertifikatu : DuvodOdmitnutiImportu

    companion object {
        /** Nejvýš ostatních certifikátů v `.p12` (SubCA, root a rezerva; docs/31 kap. 5.2). */
        const val MAX_OSTATNICH: Int = 8
    }
}

/**
 * Aktivní certifikát pro UI (docs/31 kap. 5.1): [otisk16] = prvních 16 hex SHA-256 DER, [vydavatel] = zobrazení
 * vydavatele. `toString` bez EIČ.
 */
class InfoCertifikatu(
    val id: Long,
    val eic: String?,
    val platnyOd: Long,
    val platnyDo: Long,
    val otisk16: String,
    val vydavatel: String,
    /** Pásmo konce platnosti proti `tedRef` v okamžiku čtení (docs/49), nebo `null`. */
    val pasmo: PasmoCertifikatu? = null,
) {
    override fun toString(): String = "InfoCertifikatu($id, $otisk16, platnyDo=$platnyDo)"
}
