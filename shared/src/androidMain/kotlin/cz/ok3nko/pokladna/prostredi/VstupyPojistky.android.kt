package cz.ok3nko.pokladna.prostredi

import android.content.Context
import android.content.pm.ApplicationInfo

/**
 * Adaptér pojistky prostředí (docs/27 kap. 2.3): typ binárky z `FLAG_DEBUGGABLE`, ID = `packageName`
 * (applicationId s příponou; `namespace` se nepoužívá). Každé čtení zvlášť; výjimka → `null` + název výjimky.
 */
internal fun vstupyPojistky(kontext: Context): VstupyPojistky {
    val typ = runCatching { jeLadiciSestaveni(kontext) }
    val id = runCatching { kontext.applicationContext.packageName }
    val chyba = (typ.exceptionOrNull() ?: id.exceptionOrNull())?.let { it::class.simpleName ?: "?" }
    return VstupyPojistky(ladiciBinarka = typ.getOrNull(), idAplikace = id.getOrNull(), chybaCteni = chyba)
}

/** Typ binárky za běhu; jediné místo čtení `FLAG_DEBUGGABLE` (hlídá tools/ci/kontrola-prostredi.sh). */
internal fun jeLadiciSestaveni(kontext: Context): Boolean =
    (kontext.applicationContext.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
