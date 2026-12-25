package cz.ok3nko.pokladna.certifikat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import cz.ok3nko.eet.crypto.MAX_P12_B
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.compose.rememberFilePickerLauncher
import io.github.vinceglb.filekit.name
import io.github.vinceglb.filekit.size
import io.github.vinceglb.filekit.source
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/** Proč se vybraný soubor nedostal do paměti. */
enum class ChybaSouboru { PRILIS_VELKY, NECITELNY }

/**
 * Vybraný soubor `.p12` (zašifrovaný heslem) jen v paměti obrazovky (`remember`, nikdy `rememberSaveable` ani
 * `SavedStateHandle`). Zůstává pro nový pokus při špatném hesle; [zahod] ho přepíše nulami.
 */
internal class SouborP12 {
    var nazev by mutableStateOf<String?>(null)
        private set
    var chyba by mutableStateOf<ChybaSouboru?>(null)
        private set

    /** Bajty souboru; vlastní je tento držák, volající je nemění. */
    var bajty: ByteArray? = null
        private set

    /** Pořadí výběru nebo zahození; pomalé čtení staršího souboru podle něj pozná, že už neplatí. */
    private var verze = 0

    /**
     * Načte soubor, předchozí zahodí. Hlášená [velikost] jen ušetří čtení zjevně velkého souboru; poskytovatel ji
     * nemusí znát (−1) nebo ji hlásí nepřesně. Mez proto drží [cti]: dostane limit v bajtech a pro delší soubor vrátí
     * `null` (viz [prectiNejvys]) → [ChybaSouboru.PRILIS_VELKY]. Chyba čtení (soubor z cloudu bez připojení, odebrané
     * oprávnění) → [ChybaSouboru.NECITELNY]; z výjimky se nic neloguje ani neukazuje.
     */
    suspend fun nacti(nazev: () -> String, velikost: () -> Long, cti: suspend (limit: Int) -> ByteArray?) {
        zahod()
        val moje = verze
        try {
            if (velikost() > MAX_P12_B) {
                chyba = ChybaSouboru.PRILIS_VELKY
                return
            }
            val jmeno = nazev()
            val nove = cti(MAX_P12_B)
            when {
                // mezitím novější výběr nebo zahození: tento výsledek už neplatí
                verze != moje -> nove?.fill(0)

                nove == null -> chyba = ChybaSouboru.PRILIS_VELKY

                else -> {
                    bajty = nove
                    this.nazev = jmeno
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
            if (verze == moje) chyba = ChybaSouboru.NECITELNY
        }
    }

    fun zahod() {
        verze++
        bajty?.fill(0)
        bajty = null
        nazev = null
        chyba = null
    }
}

/** Načte vybraný [soubor]; ten zůstává pro nový pokus při špatném hesle. [heslo] se vždy vynuluje. */
internal fun CertifikatViewModel.nacti(soubor: SouborP12, heslo: CharArray) {
    val bajty = soubor.bajty
    if (bajty != null) nacti(bajty, heslo) else heslo.fill('\u0000')
}

/**
 * Držák souboru a spuštění výběru; při opuštění obrazovky se soubor zahodí. [onVybrano] po skutečném výběru (ne po
 * zrušení): volající zahodí dříve načtený `.p12`, jinak by se uložil jiný soubor, než jaký je na obrazovce.
 */
@Composable
internal fun rememberVyberP12(onVybrano: () -> Unit): Pair<SouborP12, () -> Unit> {
    val soubor = remember { SouborP12() }
    val scope = rememberCoroutineScope()
    DisposableEffect(soubor) { onDispose { soubor.zahod() } }
    // Bez filtru přípon: Android převádí přípony na MIME typy a .p12/.pfx by mohly být nevybratelné.
    val picker = rememberFilePickerLauncher(type = FileKitType.File(), onError = {}) { file ->
        if (file != null) {
            onVybrano()
            scope.launch { soubor.nacti({ file.name }, { file.size() }, { prectiNejvys(it) { file.source() } }) }
        }
    }
    return soubor to { picker.launch() }
}
