package cz.ok3nko.pokladna.prostredi

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import android.content.pm.ApplicationInfo

/**
 * Adaptér pojistky prostředí (docs/27 kap. 2.3): typ binárky z `FLAG_DEBUGGABLE`, ID = `packageName`
 * (applicationId s příponou; `namespace` se nepoužívá), druh procesu z názvu procesu (docs/45 kap. 3.1).
 * Každé čtení zvlášť; výjimka → `null` + název výjimky.
 */
internal fun vstupyPojistky(kontext: Context): VstupyPojistky {
    val typ = runCatching { jeLadiciSestaveni(kontext) }
    val id = runCatching { kontext.applicationContext.packageName }
    val druh = runCatching { druhProcesu(Application.getProcessName(), kontext.applicationContext.packageName) }
    val chyba = (typ.exceptionOrNull() ?: id.exceptionOrNull() ?: druh.exceptionOrNull())
        ?.let { it::class.simpleName ?: "?" }
    return VstupyPojistky(
        ladiciBinarka = typ.getOrNull(),
        idAplikace = id.getOrNull(),
        chybaCteni = chyba,
        druhProcesu = druh.getOrNull() ?: DruhProcesu.JINY,
        instalace = InstalaceIos.NEPOUZIVA_SE,
        zkouskaVGrafu = false,
    )
}

/**
 * Kontrola za běhu (docs/45 kap. 3.1): trezor a konfigurace WorkManageru smí vzniknout jen v hlavním procesu.
 * Jiný nebo nezjištěný proces = [IllegalStateException] (fail-closed).
 */
internal fun vyzadujHlavniProces(kontext: Context) {
    check(smiTrezorAWorkManager(vstupyPojistky(kontext).druhProcesu)) { "Jen hlavní proces aplikace" }
}

/** Trezor a WorkManager smí vzniknout jen v hlavním procesu (zkouška i jiný proces ne). */
internal fun smiTrezorAWorkManager(druh: DruhProcesu): Boolean = druh == DruhProcesu.HLAVNI

/** Je tento proces zkušební (podle adaptéru pojistky)? Nezjištěný proces = `false`. */
internal fun jeProcesZkousky(kontext: Context): Boolean = vstupyPojistky(kontext).druhProcesu == DruhProcesu.ZKOUSKA

/**
 * Pidy běžících zkušebních procesů této aplikace (systém vrací jen vlastní procesy). Nezjištěno = prázdný seznam:
 * zkušební část se bez existující značky stejně neudrží.
 */
internal fun pidyZkousky(kontext: Context): List<Int> = runCatching {
    val balicek = kontext.applicationContext.packageName
    kontext.getSystemService(ActivityManager::class.java)?.runningAppProcesses.orEmpty()
        .filter { druhProcesu(it.processName, balicek) == DruhProcesu.ZKOUSKA }
        .map { it.pid }
}.getOrDefault(emptyList())

/** Typ binárky za běhu; jediné místo čtení `FLAG_DEBUGGABLE` (hlídá tools/ci/kontrola-prostredi.sh). */
internal fun jeLadiciSestaveni(kontext: Context): Boolean =
    (kontext.applicationContext.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0

/** Přípona názvu zkušebního procesu (`android:process=":zkouska"` v manifestu aplikace). */
internal const val PRIPONA_PROCESU_ZKOUSKY = ":zkouska"

/**
 * Druh procesu z jeho názvu; **jediné místo odvození** (hlídá tools/ci/kontrola-prostredi.sh, P1): přesně `balicek`
 * = hlavní, přesně `balicek:zkouska` = zkouška, cokoli jiného (i `null`, jiná přípona, jiný balíček) = jiný.
 */
internal fun druhProcesu(nazevProcesu: String?, balicek: String): DruhProcesu = when (nazevProcesu) {
    balicek -> DruhProcesu.HLAVNI
    balicek + PRIPONA_PROCESU_ZKOUSKY -> DruhProcesu.ZKOUSKA
    else -> DruhProcesu.JINY
}
