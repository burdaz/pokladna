package cz.ok3nko.pokladna.zkouska

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext

// Vstup do zkoušky a návrat do ostrého provozu v hlavním procesu (docs/45 kap. 3.5).

/** Značka „zkouška proběhla“: dokud je, ostrá navigace se nesloží a místo ní je přechodová obrazovka. */
enum class StavZnacky {
    /** Ještě se nečetla (před prvním `onStart`). */
    NEZJISTENO,
    NENI,

    /** Existuje, nebo se nedala přečíst. */
    JE,
}

/** Jak dopadlo otevření zkoušky. */
enum class VysledekOtevreni {
    OTEVRENA,

    /** Předchozí zkušební proces se nepodařilo ukončit. */
    PROCES_BEZI,

    /** Značka nejde zapsat: bez ní by návrat neukázal přechodovou obrazovku, zkouška se proto neotevře. */
    ZNACKA_NEZAPSANA,

    /** Systém zkušební část nespustil (nebo už otevírání běží). */
    NESPUSTENO,
}

/**
 * Přepínání ostrá část ↔ zkouška: v ostrém provozu na Androidu a v ostrém grafu na iPhonu (i ladicím), jinde
 * [PrepinacNedostupny].
 */
interface PrepinacZkousky {
    /** `false` = zkouška se nikde nenabízí (vývoj na Androidu, zkušební část). */
    val dostupny: Boolean

    val znacka: StateFlow<StavZnacky>

    /** Poslední otevřená zkouška vůbec nezačala (např. neúspěšný úklid); jen text na přechodové obrazovce. */
    val nezacala: StateFlow<Boolean>

    /** Otevře zkoušku: [nova] = s čistými daty, jinak se stejnými. [kontext] = `platformniKontext()`. */
    suspend fun otevri(nova: Boolean, kontext: Any?): VysledekOtevreni

    /** Obsluha potvrdila návrat do ostrého provozu: ukončí zkušební proces a smaže značku. */
    suspend fun potvrdNavrat()
}

internal object PrepinacNedostupny : PrepinacZkousky {
    override val dostupny = false
    override val znacka: StateFlow<StavZnacky> = MutableStateFlow(StavZnacky.NENI)
    override val nezacala: StateFlow<Boolean> = MutableStateFlow(false)

    override suspend fun otevri(nova: Boolean, kontext: Any?) = VysledekOtevreni.NESPUSTENO

    override suspend fun potvrdNavrat() = Unit
}

/** Co pro [PrepinacZkouskyOstry] dělá platforma. Žádná metoda nehází; `false` = nepovedlo se. */
internal interface OperaceZkousky {
    /** Ukončí zkušební proces a počká na jeho konec; neběží-li, hned `true`. */
    suspend fun ukonciProces(): Boolean

    /** Jakákoli chyba čtení = `true`. */
    fun znackaExistuje(): Boolean

    fun zapisZnacku(): Boolean

    fun smazZnacku(): Boolean

    /**
     * Vše, co může selhat a trvá, ještě než ostrá část zmizí: její obrazovka vstupu pak neúspěch ukáže. Android nemá
     * co připravit, o zkoušce rozhodne až její proces.
     */
    suspend fun priprav(nova: Boolean): Boolean = true

    suspend fun spust(nova: Boolean, kontext: Any?): Boolean
}

/**
 * Pořadí kroků je pojistka (docs/45 kap. 3.5): starý zkušební proces musí **skončit** dřív, než vznikne nový (jeho
 * zpožděný konec by zabil novou zkoušku) i než se smaže značka, a značka se zapisuje **před** spuštěním.
 */
internal class PrepinacZkouskyOstry(private val operace: OperaceZkousky) : PrepinacZkousky {
    private val zamek = Mutex()
    private val stav = MutableStateFlow(StavZnacky.NEZJISTENO)
    private val bezZacatku = MutableStateFlow(false)

    /** Návrat je potvrzený, ale značka nešla smazat: do konce procesu se k ní nepřihlíží (prodej se nezablokuje). */
    private var potvrzenoBezSmazani = false

    /** Běží [OperaceZkousky.priprav]; návrat do popředí při ní nesmí ostrou část schovat (jen hlavní vlákno). */
    private var pripravujeSe = false

    override val dostupny = true
    override val znacka: StateFlow<StavZnacky> = stav.asStateFlow()
    override val nezacala: StateFlow<Boolean> = bezZacatku.asStateFlow()

    /** Synchronně v `onStart` hlavní Activity, dřív než se vykreslí první snímek. */
    fun overZnacku() {
        // značka na disku patří zkoušce, která teprve vzniká
        if (pripravujeSe) return
        stav.value = if (!potvrzenoBezSmazani && operace.znackaExistuje()) StavZnacky.JE else StavZnacky.NENI
    }

    /** Zkušební část ohlásila, že spuštění odmítla. */
    fun zkouskaNezacala() {
        bezZacatku.value = true
    }

    override suspend fun otevri(nova: Boolean, kontext: Any?): VysledekOtevreni {
        // druhé ťuknutí během otevírání
        if (!zamek.tryLock()) return VysledekOtevreni.NESPUSTENO
        // zápis značky a spuštění patří k sobě: zrušení volajícího (ViewModel zaniká se zkouškou) je nerozdělí
        return try {
            withContext(NonCancellable) { otevriPodZamkem(nova, kontext) }.also {
                // pokračování se nepovedlo: přechodová obrazovka to řekne (vstup má vlastní hlášky)
                if (it != VysledekOtevreni.OTEVRENA && stav.value == StavZnacky.JE) bezZacatku.value = true
            }
        } finally {
            zamek.unlock()
        }
    }

    @Suppress("ReturnCount") // kroky, z nichž každý končí vlastním výsledkem
    private suspend fun otevriPodZamkem(nova: Boolean, kontext: Any?): VysledekOtevreni {
        if (!operace.ukonciProces()) return VysledekOtevreni.PROCES_BEZI
        if (!operace.zapisZnacku()) return VysledekOtevreni.ZNACKA_NEZAPSANA
        val drivejsi = stav.value
        val drivejsiPotvrzeni = potvrzenoBezSmazani
        val spusteno = priprav(nova) && run {
            potvrzenoBezSmazani = false
            bezZacatku.value = false
            stav.value = StavZnacky.JE
            operace.spust(nova, kontext)
        }
        if (spusteno) return VysledekOtevreni.OTEVRENA
        // nová zkouška se vůbec nespustila: přechodová obrazovka by mluvila o zkoušce, která nebyla
        if (drivejsi == StavZnacky.NENI) {
            potvrzenoBezSmazani = !operace.smazZnacku() || drivejsiPotvrzeni
            stav.value = StavZnacky.NENI
        }
        return VysledekOtevreni.NESPUSTENO
    }

    private suspend fun priprav(nova: Boolean): Boolean {
        pripravujeSe = true
        return try {
            operace.priprav(nova)
        } finally {
            pripravujeSe = false
        }
    }

    override suspend fun potvrdNavrat() {
        if (!zamek.tryLock()) return
        try {
            withContext(NonCancellable) { potvrdPodZamkem() }
        } finally {
            zamek.unlock()
        }
    }

    private suspend fun potvrdPodZamkem() {
        run {
            // nejde-li proces ukončit, skončí sám: bez značky se zkouška po návratu do popředí neudrží
            operace.ukonciProces()
            potvrzenoBezSmazani = !operace.smazZnacku()
            bezZacatku.value = false
            stav.value = StavZnacky.NENI
        }
    }
}
