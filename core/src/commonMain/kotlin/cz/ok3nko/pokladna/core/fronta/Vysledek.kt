package cz.ok3nko.pokladna.core.fronta

import cz.ok3nko.eet.api.Varovani
import cz.ok3nko.pokladna.core.model.DuvodPokusu
import cz.ok3nko.pokladna.core.model.Spoustec
import kotlin.time.Duration

/** Fáze selhaného zápisu (docs/28 kap. 2.3, 4.1, v2.1): rozliší, zda zpráva mohla opustit zařízení. */
internal enum class ZapisFaze {
    /** T4 se nezapsal – pokus nevznikl. */
    PRED_T4,

    /** T4a: lokální chyba se nezapsala, nic neodešlo. */
    PO_T4_NEODESLANO,

    /** T5–T7: zpráva odešla, výsledek se nezapsal. */
    PO_ODESLANI,
}

/**
 * Výsledek jednoho pokusu (docs/28 kap. 2.3, 4.2). Objekty nesou POK a texty FS – **nikdy je nelogovat**
 * (`toString` je bez hodnot, bz 11).
 */
internal sealed interface Vysledek {
    // --- ze serveru ---

    /** Přijato; [varovani] nejvýš 10, [zkracena] = přišlo víc. */
    class Prijato(
        val pok: String,
        val datPrij: Long,
        val test: Boolean,
        val varovani: List<Varovani>,
        val zkracena: Boolean,
    ) : Vysledek

    /** Dočasná chyba: [kod] −1…−999 nebo 8; `null` = `FAULT_SERVER`. */
    class Docasna(val kod: Int?, val text: String?) : Vysledek

    /** Odmítnuto: kladný kód kromě 8; `null` = `FAULT_CLIENT` (i nerozpoznaný Fault). */
    class Odmitnuto(val kod: Int?, val text: String?) : Vysledek

    /** Neplatná odpověď; [kriticka] = nesoulad prostředí (`TEST_PRIZNAK`, `OVERENI_V_OSTREM`). */
    class Neplatna(val duvod: DuvodPokusu, val kriticka: Boolean, val text: String?) : Vysledek

    class Nedoruceno(val duvod: DuvodPokusu, val text: String?) : Vysledek

    // --- lokální s pokusem ---

    /** `KLIC_CHYBI`, `PODPIS`, `VELIKOST`, `SESTAVENI`. */
    class LokalniChyba(val duvod: DuvodPokusu) : Vysledek

    data object KlicDocasne : Vysledek

    data object Zastarala : Vysledek

    /** Zrušení před odesláním (O9 [F1]). */
    data object PredOdeslanim : Vysledek

    /** Chyba programu z `odesli` u čerstvé zprávy: `PRERUSENO` + `SYSTEMOVA(zdroj=ODESLI)` (kap. 4.3). */
    data object ChybaOdesli : Vysledek

    /** Zpráva zestárla během výměny: `PRERUSENO` bez `SYSTEMOVA` (v3.1). */
    data object Prerusen : Vysledek

    // --- bez pokusu ---

    /** [planPlatnostOd] = plán na `platny_od` z kontroly T4 (Q-4b-2 A); naplánuje ho `poVysledku`. */
    data class Blokovano(val blokace: Blokace, val planPlatnostOd: Duration? = null) : Vysledek

    data object UzBezi : Vysledek

    data object UzOdeslano : Vysledek

    data object PodpisZaseknuty : Vysledek

    data object Zastaveno : Vysledek

    // --- zápis ---

    data class ZapisSelhal(val deterministicka: Boolean, val faze: ZapisFaze) : Vysledek

    /** Nic neopustilo zařízení (audit `PRVNI_POKUS_BLOKOVAN`, docs/16 kap. 5.3). */
    fun nicNeodeslo(): Boolean = when (this) {
        is Blokovano, KlicDocasne, is LokalniChyba, Zastarala, PredOdeslanim, PodpisZaseknuty, Zastaveno -> true
        is ZapisSelhal -> faze != ZapisFaze.PO_ODESLANI
        else -> false
    }
}

/** Síla spouštěče (N4): `RUCNE` > `CERTIFIKAT` > `SIT` > `PRODEJ` > `POPREDI` = `START` > ostatní. */
internal val Spoustec.sila: Int
    get() = when (this) {
        Spoustec.RUCNE -> SILA_RUCNE
        Spoustec.CERTIFIKAT -> SILA_CERTIFIKAT
        Spoustec.SIT -> SILA_SIT
        Spoustec.PRODEJ -> SILA_PRODEJ
        Spoustec.POPREDI, Spoustec.START -> SILA_POPREDI
        Spoustec.PLAN, Spoustec.POZADI, Spoustec.UZAVERKA -> SILA_PLAN
    }

/** Globální backoff respektují všechny kromě `RUCNE`, `PRODEJ` a `CERTIFIKAT` (docs/28 kap. 2.1). */
internal val Spoustec.respektujeBackoff: Boolean
    get() = this != Spoustec.RUCNE && this != Spoustec.PRODEJ && this != Spoustec.CERTIFIKAT

/** Nejsilnější spouštěč (při shodné síle první). */
internal fun nejsilnejsi(s: Collection<Spoustec>): Spoustec = s.maxBy { it.sila }

private const val SILA_RUCNE = 7
private const val SILA_CERTIFIKAT = 6
private const val SILA_SIT = 5
private const val SILA_PRODEJ = 4
private const val SILA_POPREDI = 3
private const val SILA_PLAN = 2
