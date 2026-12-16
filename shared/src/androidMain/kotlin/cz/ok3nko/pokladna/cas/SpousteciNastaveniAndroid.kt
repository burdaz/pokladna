package cz.ok3nko.pokladna.cas

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.provider.Settings
import org.koin.core.module.Module
import org.koin.dsl.module

/**
 * Otevře systémové nastavení data a času (`ACTION_DATE_SETTINGS`; nevyžaduje oprávnění ani `<queries>`).
 * Spouští se z Activity (předává Composable) **bez** `NEW_TASK`, aby Zpět vrátilo obsluhu do pokladny; sám žádný
 * `Context` nedrží.
 */
internal class SpousteciNastaveniAndroid : SpousteciNastaveni {
    override val lzeOtevrit: Boolean = true
    override val navod: NavodCasu = NavodCasu.ANDROID

    // nepodařené otevření (chybí aktivita, SecurityException, jiná chyba systému) = návod v UI; výjimka nenese data
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    override fun otevriNastaveniCasu(kontext: Any?): Boolean {
        val activity = (kontext as? Context)?.najdiActivity() ?: return false
        return try {
            activity.startActivity(Intent(Settings.ACTION_DATE_SETTINGS))
            true
        } catch (e: RuntimeException) {
            false
        }
    }
}

internal tailrec fun Context.najdiActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.najdiActivity()
    else -> null
}

/** Platformní modul Androidu: jen vazba [SpousteciNastaveni] (přidává se do grafu `Povoleno` jako dodatečný modul). */
internal fun modulNastaveniCasu(): Module = module {
    single<SpousteciNastaveni> { SpousteciNastaveniAndroid() }
}
