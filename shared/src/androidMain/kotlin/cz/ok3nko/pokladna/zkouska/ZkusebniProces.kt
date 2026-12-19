@file:OptIn(ExperimentalAtomicApi::class, ExperimentalResourceApi::class)

package cz.ok3nko.pokladna.zkouska

import android.app.Application
import android.app.KeyguardManager
import android.content.Context
import android.os.SystemClock
import cz.ok3nko.pokladna.core.db.VysledekUklidu
import cz.ok3nko.pokladna.core.db.ZnackaZkousky
import cz.ok3nko.pokladna.core.db.uklidZkusebniDb
import cz.ok3nko.pokladna.core.db.ulozisteDbZkousky
import cz.ok3nko.pokladna.core.db.ulozisteZnackyZkousky
import cz.ok3nko.pokladna.pozadi.StavPoprediZkousky
import cz.ok3nko.pokladna.prostredi.Provoz
import cz.ok3nko.pokladna.prostredi.StavStartu
import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.manualFileKitCoreInitialization
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.setResourceReaderAndroidContext
import org.koin.mp.KoinPlatform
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

    /** Značka „zkouška proběhla“ ve vlastním adresáři `noBackupFilesDir/zkouska-znacka` (operace jsou v `core`). */
    fun znacka(kontext: Context): ZnackaZkousky = ZnackaZkousky(ulozisteZnackyZkousky(kontext))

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
                // neuklizená nová zkouška nezačne (cizí obsah, chyba souboru, DB už otevřená)
                val uklizeno = !rozhodnuti.uklidit || uklid(app) == VysledekUklidu.Uklizeno
                if (uklizeno) prijato.store(true)
                uklizeno
            }
        }
    }

    private fun uklid(app: Application): VysledekUklidu? =
        UklidZkousky { ulozisteDbZkousky(app).uklidZkusebniDb() }
            .uklid(Provoz.ZKUSEBNI, nova = true, dbOtevrena = stavDb.jeOtevrena())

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
}
