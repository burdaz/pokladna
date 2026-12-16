package cz.ok3nko.pokladna.cas

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import org.koin.core.module.Module
import org.koin.dsl.module

/**
 * Otevře systémové nastavení data a času (`ACTION_DATE_SETTINGS`; nevyžaduje oprávnění ani `<queries>`).
 * Drží aplikační `Context`, proto `FLAG_ACTIVITY_NEW_TASK`.
 */
internal class SpousteciNastaveniAndroid(private val context: Context) : SpousteciNastaveni {
    override val lzeOtevrit: Boolean = true
    override val navod: NavodCasu = NavodCasu.ANDROID

    // nepodařené otevření = návod v UI; výjimka nenese žádná data k logování
    @Suppress("SwallowedException")
    override fun otevriNastaveniCasu(): Boolean = try {
        context.startActivity(Intent(Settings.ACTION_DATE_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}

/** Platformní modul Androidu: jen vazba [SpousteciNastaveni] (přidává se do grafu `Povoleno` jako dodatečný modul). */
internal fun modulNastaveniCasu(context: Context): Module = module {
    single<SpousteciNastaveni> { SpousteciNastaveniAndroid(context) }
}
