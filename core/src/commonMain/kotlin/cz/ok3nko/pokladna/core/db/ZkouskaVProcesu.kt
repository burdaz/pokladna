package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.UlozisteDb
import kotlinx.coroutines.CancellationException

// Zkouška ve stejném procesu jako ostrá evidence (iPhone, docs/56 kap. 3.2–3.4). Adresáře platí pro obě platformy.

/** Název adresáře zkušební DB (Android `noBackupFilesDir`, iOS `Application Support`). */
const val NAZEV_ADRESARE_ZKOUSKY: String = "zkouska"

/** Název adresáře značky „zkouška proběhla“; mimo adresář zkoušky i ostré evidence. */
const val NAZEV_ADRESARE_ZNACKY: String = "zkouska-znacka"

/**
 * Je [jine] tentýž adresář? Zkouška se smí spustit (a uklízet) jen nad jiným adresářem než ostrá evidence: v ladicí
 * verzi mají obě DB stejné názvy souborů.
 */
fun UlozisteDb.stejneUloziste(jine: UlozisteDb): Boolean = klic == jine.klic

/**
 * Drží registr zkušební DB tohoto úložiště (otevřená, otevírá se, nebo se zavírá)? Dokud ano, nesmí se zkušební data
 * uklidit ani otevřít v novém grafu. Volat jen nad úložištěm zkoušky.
 */
suspend fun UlozisteDb.drziZkusebniInstanci(): Boolean = RegistrDb.zaznam(klicZkousky()).obsazeny

/**
 * Zavře zkušební DB, která po konci zkoušky zůstala v registru: otevírání rozběhnuté před koncem nejde zrušit
 * a instanci zapíše až po zavření relace. Počká na zámek záznamu. Volat jen nad úložištěm zkoušky, po konci grafu.
 */
suspend fun UlozisteDb.zavriZkusebniInstanci() {
    val z = RegistrDb.zaznam(klicZkousky())
    z.zamkni {
        // instanci s odesíláním zkouška otevřít nemohla: je cizí, zůstane otevřená
        z.instance?.takeIf { !it.maOdesilani }?.let {
            it.zavriPodZamkem()
            z.instance = null
        }
    }
}

private fun UlozisteDb.klicZkousky(): String = klic + "/" + SouborDb(EetEnvironment.PLAYGROUND).nazev

/**
 * Je v adresáři jakýkoli soubor DB [prostredi] (i odložený, snímek nebo příznak)? `null` = nejde zjistit. Jen čte.
 */
fun UlozisteDb.maSouboryProstredi(prostredi: EetEnvironment): Boolean? = try {
    when (upravy.stavAdresare()) {
        StavAdresare.Neexistuje -> false
        is StavAdresare.Necitelny -> null
        StavAdresare.Citelny -> SouborDb(prostredi).let { s -> upravy.vypis().any(s::patri) }
    }
} catch (e: CancellationException) {
    throw e
} catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
    null
}
