package cz.ok3nko.pokladna.oznameni

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Stav oznámení aplikace v telefonu (docs/44 kap. 8). */
enum class StavOznameni {
    /** Aplikace žádná neposílá (zkouška na iPhonu): v UI se nic neukazuje. */
    NEPODPOROVANO,
    ZAPNUTA,

    /** Android 13+: chybí oprávnění; systém o něj dovolí požádat jen omezeně. */
    CHYBI_OPRAVNENI,

    /** Oprávnění je (nebo na Androidu 12 neexistuje), ale oznámení nebo jejich kanál jsou vypnuté v telefonu. */
    VYPNUTA_V_TELEFONU,
}

/** Co umí platforma; implementace `Oznameni.android.kt` a `Oznameni.ios.kt`. */
internal interface OznameniPlatformy {
    /** iPhone připomíná jen čekající tržby, „evidence neběží“ neposílá; UI podle toho volí text. */
    val jenCekajiciTrzby: Boolean get() = false

    fun stav(): StavOznameni

    /** Systémová žádost o oprávnění; po jejím skončení zavolá [OznameniStav.poZadosti]. */
    fun zadej()

    /** `false` = nastavení telefonu se nepodařilo otevřít. */
    fun otevriNastaveni(): Boolean
}

/**
 * Stav a kroky povolení oznámení, bez ukládání. Trvalé odmítnutí nejde předem poznat (vypadá stejně jako stav před
 * první žádostí), proto rozhoduje výsledek žádosti: skončí-li bez povolení, přibude cesta do nastavení telefonu.
 */
internal class OznameniStav(private val platforma: OznameniPlatformy) {
    val jenCekajiciTrzby: Boolean get() = platforma.jenCekajiciTrzby

    var stav by mutableStateOf(platforma.stav())
        private set

    /** Vysvětlení před systémovou žádostí. */
    var dialog by mutableStateOf(false)
        private set
    var odmitnuto by mutableStateOf(false)
        private set
    var nastaveniSelhalo by mutableStateOf(false)
        private set

    val vypnuta: Boolean get() = stav == StavOznameni.CHYBI_OPRAVNENI || stav == StavOznameni.VYPNUTA_V_TELEFONU

    /** Návrat na obrazovku (i z nastavení telefonu). */
    fun obnov() {
        stav = platforma.stav()
        if (!vypnuta) {
            odmitnuto = false
            nastaveniSelhalo = false
        }
    }

    /** Ťuknutí na řádek nebo pruh: vysvětlení, nebo rovnou nastavení telefonu tam, kde žádost nepomůže. */
    fun zmenit() {
        if (stav == StavOznameni.CHYBI_OPRAVNENI) dialog = true else otevriNastaveni()
    }

    fun povolit() {
        if (!dialog) return
        dialog = false
        platforma.zadej()
    }

    fun tedNe() {
        dialog = false
    }

    fun poZadosti() {
        obnov()
        odmitnuto = stav == StavOznameni.CHYBI_OPRAVNENI
    }

    fun otevriNastaveni() {
        nastaveniSelhalo = !platforma.otevriNastaveni()
    }
}

/** [OznameniStav] pro tuto obrazovku; stav se obnoví při každém návratu. */
@Composable
internal expect fun rememberOznameni(): OznameniStav
