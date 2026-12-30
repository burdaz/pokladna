package cz.ok3nko.pokladna.zkouska

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.UlozisteDb
import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.cas.StavCasu
import cz.ok3nko.pokladna.core.db.maSouboryProstredi
import cz.ok3nko.pokladna.core.fronta.StavFronty
import cz.ok3nko.pokladna.jadro.CtenaPokladna
import cz.ok3nko.pokladna.jadro.Jadro
import cz.ok3nko.pokladna.jadro.KartaProdeje
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.VstupPripravenosti
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import cz.ok3nko.pokladna.jadro.pripravenostProdeje
import cz.ok3nko.pokladna.pozadi.NEPOVOLENA_DB
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

// Co zkouška potřebuje vědět o ostré evidenci: vstup, pruh ostrých upozornění i brána návratu z jednoho místa.

/** Stav otevřené ostré evidence. */
internal class PodkladyOstre(
    val pokladna: CtenaPokladna,
    val zdravi: ZdraviDb,
    val upozorneni: List<UpozorneniPriOtevreni>,
    val fronta: StavFronty,
    val cas: StavCasu,
    val rozhodnutiZarizeniCeka: Boolean,
    /** Ostrá DB je PRODUKCE (odložené DB jsou pak kritické). */
    val produkce: Boolean,
) {
    /** PRODUKCE s odloženou DB: může obsahovat neodeslané tržby. */
    val odlozeneDb: Boolean get() = produkce && upozorneni.any { it is UpozorneniPriOtevreni.OdlozeneDb }

    /** Karta, která v ostré části zastaví prodej (`pripravenostProdeje`). */
    val karta: KartaProdeje?
        get() = pripravenostProdeje(
            VstupPripravenosti(
                zdravi = zdravi,
                rozhodnutiZarizeniCeka = rozhodnutiZarizeniCeka,
                upozorneni = upozorneni,
                cas = cas,
                fronta = fronta,
                pokladnaExistuje = true,
                produkce = produkce,
            ),
        ).karta
}

internal suspend fun Jadro.podkladyOstre() = PodkladyOstre(
    pokladna = pokladna(),
    zdravi = zdravi.value,
    upozorneni = upozorneni.value,
    fronta = fronta.stav.value,
    cas = cas.value,
    rozhodnutiZarizeniCeka = rozhodnutiZarizeni.value != null,
    produkce = prostredi == EetEnvironment.PRODUKCE,
)

/** Vše, co může [podkladyOstre] změnit. */
internal fun Jadro.zmenyOstre(): List<Flow<Any?>> = listOf(fronta.stav, zdravi, upozorneni, cas, rozhodnutiZarizeni)

/** Jsou v ostrém úložišti jakékoli soubory produkční DB? `null` = nejde zjistit. */
internal fun interface SouboryProdukce {
    suspend fun existuji(): Boolean?
}

/** Čte adresář [uloziste] až při dotazu, mimo hlavní vlákno; jakákoli chyba = `null`. */
internal fun souboryProdukce(uloziste: () -> UlozisteDb) = SouboryProdukce {
    withContext(Dispatchers.Default) {
        try {
            uloziste().maSouboryProstredi(EetEnvironment.PRODUKCE)
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
            null
        }
    }
}

/**
 * Ostrý provoz v tomto sestavení není (vypnutá PRODUKCE) a v telefonu po něm nejsou žádná data: jen pak se smí tvrdit,
 * že ostrá pokladna neexistuje (docs/56 kap. 6.1). Nejistota = `false`.
 */
internal suspend fun StavJadra.Chyba.ostryProvozNeni(soubory: SouboryProdukce): Boolean =
    (vysledek as? OtevreniVysledek.NeocekavanaChyba)?.typ == NEPOVOLENA_DB && soubory.existuji() == false

/** Ostrá pokladna z pohledu návratu ze zkoušky. */
internal enum class OstraPokladna {
    ZALOZENA,

    /** Ještě není založená, založit ji jde. */
    NENI,

    /** Tato verze ostrý provoz nemá a nikdy ho v telefonu neměla. */
    NEDOSTUPNA,
}

/**
 * Existuje ostrá pokladna? Čte se pokaždé znovu (stav Startu se po založení pokladny nepřepočítá). Počká, až se
 * evidence otevře; jen výslovné „není“ vrátí [OstraPokladna.NENI] nebo [OstraPokladna.NEDOSTUPNA], chyba evidence
 * i nečitelná pokladna jsou [OstraPokladna.ZALOZENA] (přechodová obrazovka „teď jste v ostrém provozu“).
 */
internal suspend fun ostraPokladna(zdroj: ZdrojJadra, soubory: SouboryProdukce): OstraPokladna =
    when (val s = zdroj.stav.first { it != StavJadra.Neotevreno && it != StavJadra.Otevira }) {
        is StavJadra.ZadnaDb -> OstraPokladna.NENI

        is StavJadra.Otevreno ->
            if (s.jadro.pokladna() == CtenaPokladna.Zadna) OstraPokladna.NENI else OstraPokladna.ZALOZENA

        is StavJadra.Chyba -> if (s.ostryProvozNeni(soubory)) OstraPokladna.NEDOSTUPNA else OstraPokladna.ZALOZENA

        else -> OstraPokladna.ZALOZENA
    }
