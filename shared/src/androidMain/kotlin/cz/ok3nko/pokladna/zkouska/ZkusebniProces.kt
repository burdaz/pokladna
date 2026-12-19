@file:OptIn(ExperimentalAtomicApi::class, ExperimentalResourceApi::class)

package cz.ok3nko.pokladna.zkouska

import android.app.Application
import android.app.KeyguardManager
import android.content.Context
import android.os.SystemClock
import cz.ok3nko.pokladna.core.db.NAZEV_ADRESARE_ZKOUSKY
import cz.ok3nko.pokladna.pozadi.StavPoprediZkousky
import cz.ok3nko.pokladna.prostredi.Provoz
import cz.ok3nko.pokladna.prostredi.StavStartu
import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.manualFileKitCoreInitialization
import kotlinx.io.files.Path
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.setResourceReaderAndroidContext
import org.koin.mp.KoinPlatform
import java.io.File
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.ExperimentalAtomicApi

/**
 * Android část zkušebního procesu (docs/45 kap. 3.2, 3.5) pro `ZkusebniActivity` (`androidApp`): inicializace knihoven,
 * pravidlo spuštění, značka, úklid a stav popředí. Žádná doménová logika: pravidla jsou v [rozhodniSpusteni],
 * [rozhodniNavrat] a [UklidZkousky]. Vstup do zkoušky z UI zatím nevzniká (T3).
 */
object ZkusebniProces {
    /** Extra intentu: `SystemClock.elapsedRealtime()` spuštění z hlavního procesu (`Long`). */
    const val EXTRA_CAS: String = "cz.ok3nko.pokladna.zkouska.CAS"

    /** Extra intentu: `true` = nová zkouška (smazat zkušební data), `false` = pokračovat; chybí = nemazat. */
    const val EXTRA_NOVA: String = "cz.ok3nko.pokladna.zkouska.NOVA"

    private const val NAZEV_ZNACKY = "zkouska-znacka"
    private const val NAZEV_ADRESARE_OSTRE_EVIDENCE = "pokladna"

    internal val stavDb = StavDbZkousky()
    private val prijato = AtomicBoolean(false)

    @Volatile
    private var naPozadiOd: Long? = null

    /**
     * Compose resources a FileKit se samy inicializují jen v hlavním procesu (ověřeno 19. 12. 2026): zkušební proces
     * je musí inicializovat ručně při startu, jinak spadne. Idempotentní.
     */
    fun inicializujKnihovny(app: Application) {
        setResourceReaderAndroidContext(app)
        FileKit.manualFileKitCoreInitialization(app)
    }

    /** Značka „zkouška proběhla“ v `noBackupFilesDir` (mimo adresář zkoušky i ostré evidence). */
    fun znacka(kontext: Context): ZnackaZkousky = ZnackaZkousky(cestaZnacky(kontext))

    /** Je tento proces zkušební (graf Povoleno s provozem [Provoz.ZKUSEBNI])? Fail-closed: bez grafu `false`. */
    fun jeZkusebniProces(): Boolean =
        (KoinPlatform.getKoinOrNull()?.getOrNull<StavStartu>() as? StavStartu.Povoleno)?.overene?.jeZkusebni == true

    /**
     * Pravidlo spuštění ([rozhodniSpusteni]) + úklid při „nová“ a případném přijetí. `true` = přijmout (zkoušku
     * otevřít), `false` = `finish()` a otevřít ostrou část. Volat v `onCreate` **před** čímkoli, co otevírá DB.
     */
    fun prijmiSpusteni(app: Application, ulozenyStav: Boolean, spusteniMs: Long?, nova: Boolean?): Boolean {
        if (!jeZkusebniProces()) return false
        val rozhodnuti = rozhodniSpusteni(
            VstupSpusteni(
                cerstvyProces = !prijato.load(),
                ulozenyStav = ulozenyStav,
                spusteniMs = spusteniMs,
                tedMs = SystemClock.elapsedRealtime(),
                znackaExistuje = znacka(app).existuje(),
                nova = nova,
            ),
        )
        return when (rozhodnuti) {
            is RozhodnutiSpusteni.Ukoncit -> false

            is RozhodnutiSpusteni.Prijmout -> {
                if (rozhodnuti.uklidit) {
                    UklidZkousky().uklid(
                        provoz = Provoz.ZKUSEBNI,
                        nova = nova,
                        dbOtevrena = stavDb.jeOtevrena(),
                        adresarZkousky = Path(File(app.noBackupFilesDir, NAZEV_ADRESARE_ZKOUSKY).absolutePath),
                        ostryAdresar = Path(File(app.noBackupFilesDir, NAZEV_ADRESARE_OSTRE_EVIDENCE).absolutePath),
                        znacka = cestaZnacky(app),
                    )
                }
                prijato.store(true)
                true
            }
        }
    }

    /**
     * `onStart`: ověří značku a dobu na pozadí ([rozhodniNavrat]) a nastaví stav popředí. `false` = zkouška končí.
     * Stav popředí se nastaví jen při `true`.
     */
    fun priStartu(app: Application): Boolean {
        val odchod = naPozadiOd
        val naPozadi = odchod?.let { SystemClock.elapsedRealtime() - it }
        if (rozhodniNavrat(znacka(app).existuje(), naPozadi) != null) return false
        naPozadiOd = null
        val zamceno = app.getSystemService(KeyguardManager::class.java)?.isDeviceLocked ?: true
        StavPoprediZkousky.nastav(viditelne = true, odemceno = !zamceno)
        return true
    }

    /** `onStop`: zapamatuje čas odchodu na pozadí a zruší stav popředí. */
    fun priZastaveni() {
        if (naPozadiOd == null) naPozadiOd = SystemClock.elapsedRealtime()
        StavPoprediZkousky.nastav(viditelne = false, odemceno = false)
    }

    private fun cestaZnacky(kontext: Context): Path = Path(File(kontext.noBackupFilesDir, NAZEV_ZNACKY).absolutePath)
}
