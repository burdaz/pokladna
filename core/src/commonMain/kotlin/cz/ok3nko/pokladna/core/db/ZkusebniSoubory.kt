package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.UlozisteDb

// Souborové operace zkušebního režimu (docs/45 kap. 3.5) nad [UpravySouboruDb]; mazání a zápis dělají jen
// implementace `UpravySouboru*` (kontrola SQL Z12), tady se volá jen typované rozhraní.

/** Výsledek úklidu zkušební DB; jen [Uklizeno] dovoluje začít novou zkoušku. */
sealed interface VysledekUklidu {
    /** Adresář zkoušky neobsahuje žádný soubor zkušební DB (nebo neexistoval). */
    data object Uklizeno : VysledekUklidu

    /** V adresáři je [pocet] cizích položek (název mimo vzor, podadresář, odkaz): **nic se nesmazalo**. */
    data class CiziObsah(val pocet: Int) : VysledekUklidu

    /** Chyba souborového systému; stav adresáře je nejistý, nová zkouška nezačne. */
    data object Chyba : VysledekUklidu
}

/**
 * Smaže soubory zkušební DB v adresáři tohoto úložiště (`noBackupFilesDir/zkouska`). Maže **jen** názvy přesně podle
 * vzoru `pokladna-playground.…`; objeví-li se cokoli jiného (cizí soubor, podadresář, odkaz), nesmaže se nic a vrátí
 * se [VysledekUklidu.CiziObsah]. Ostrou evidenci (`pokladna`) ani značku tato funkce nevidí: jsou v jiných adresářích.
 */
@Suppress("TooGenericExceptionCaught", "SwallowedException") // chyba souboru = výsledek Chyba, nic nespadne
fun UlozisteDb.uklidZkusebniDb(): VysledekUklidu = try {
    when (upravy.stavAdresare()) {
        StavAdresare.Neexistuje -> VysledekUklidu.Uklizeno
        is StavAdresare.Necitelny -> VysledekUklidu.Chyba
        StavAdresare.Citelny -> uklidCitelny(upravy)
    }
} catch (e: Exception) {
    VysledekUklidu.Chyba
}

private fun uklidCitelny(upravy: UpravySouboruDb): VysledekUklidu {
    val nazvy = upravy.vypis()
    val vzor = nazvy.mapNotNull { ZkusebniNazvy.zkusebniDb(it) }
    val neregularnich = vzor.count { upravy.velikostRegularniho(it) == UpravySouboruDb.NENI_REGULARNI }
    val cizich = (nazvy.size - vzor.size) + neregularnich
    if (cizich > 0) return VysledekUklidu.CiziObsah(cizich)
    // pomocné soubory dřív než hlavní `.db`, ať přerušený úklid nenechá sirotčí žurnál
    for (s in vzor.sortedBy { if (it.nazev.endsWith(".db")) 1 else 0 }) upravy.smaz(s)
    if (vzor.isNotEmpty()) upravy.fsyncAdresare()
    return VysledekUklidu.Uklizeno
}

/**
 * Značka „zkouška proběhla“ (docs/45 kap. 3.5) ve **vlastním adresáři**, mimo adresář zkoušky i ostré evidence
 * (úložiště z `ulozisteZnackyZkousky`). Zapíše ji hlavní proces před otevřením zkoušky, smaže ji jen potvrzení
 * návratu do ostrého provozu. Fail-closed: chyba čtení = existuje; nezapsatelná značka = zkouška se neotevře.
 */
class ZnackaZkousky(private val uloziste: UlozisteDb) {
    private val upravy: UpravySouboruDb get() = uloziste.upravy

    /**
     * Nový soubor + fsync souboru + fsync adresáře; už existující značka je úspěch. `false` = nejde zapsat
     * (zkouška se neotevře).
     */
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    fun zapis(): Boolean = try {
        val znacka = ZkusebniNazvy.znacka
        upravy.zalozAdresar()
        if (!upravy.existuje(znacka)) {
            upravy.zapisNovy(znacka, OBSAH)
            upravy.fsyncAdresare()
        }
        true
    } catch (e: Exception) {
        false
    }

    /** Smaže značku včetně fsync adresáře; neexistující = úspěch. `false` = nejde smazat (zůstane). */
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    fun smaz(): Boolean = try {
        if (upravy.stavAdresare() != StavAdresare.Neexistuje) {
            upravy.smaz(ZkusebniNazvy.znacka)
            upravy.fsyncAdresare()
        }
        true
    } catch (e: Exception) {
        false
    }

    /** Existuje-li značka; **jakákoli chyba čtení (i odkaz místo souboru) = existuje**. */
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    fun existuje(): Boolean = try {
        upravy.stavAdresare() != StavAdresare.Neexistuje && upravy.existuje(ZkusebniNazvy.znacka)
    } catch (e: Exception) {
        true
    }

    override fun toString(): String = "ZnackaZkousky"

    private companion object {
        val OBSAH = byteArrayOf('1'.code.toByte())
    }
}
