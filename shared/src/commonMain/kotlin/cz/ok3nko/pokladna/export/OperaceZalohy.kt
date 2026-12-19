package cz.ok3nko.pokladna.export

import cz.ok3nko.pokladna.core.zaloha.InfoZalohy
import cz.ok3nko.pokladna.core.zaloha.ZalohaVysledek
import cz.ok3nko.pokladna.jadro.Jadro

private const val BAJTU_V_MB = 1_000_000L
private const val POCET_CASTI = 5
private const val INDEX_VAROVANI = 3
private const val INDEX_NAZVU = 4

/**
 * Příkaz `Zaloha` pro `OperaceExportuCore` (docs/41 kap. 6): příprava = `Zaloha.vytvor()`, kontrola =
 * `zkontrolujUlozenou`, potvrzení sdílení = `potvrdSdilenou`. Stav přípravy (E6) nese čas snímku, otisk, největší id
 * tržby a název souboru; nikdy URI, cestu ani bajty. Po smrti procesu ve výběru se záloha vytvoří znovu a kontrola
 * dostane stav POSLEDNÍ přípravy (E7), takže se porovnává s otiskem právě zapisovaných bajtů.
 */
internal object OperaceZalohy {
    /**
     * `čas;otisk;max id;varování;název` (název je poslední, protože neobsahuje `;`); `varování` = `1`, když kontrola
     * obnovitelnosti nad snímkem našla důvod odmítnutí při obnově (docs/41 kap. 3.1).
     */
    fun zakoduj(i: InfoZalohy, varovani: Boolean = false): String =
        "${i.vytvoreno};${i.otisk};${i.trzbaMax};${if (varovani) "1" else "0"};${i.nazevSouboru}"

    /** Příznak varování obnovitelnosti ze stavu přípravy; chybný stav = bez varování. */
    fun varovani(stav: String?): Boolean = stav?.split(';', limit = POCET_CASTI)?.getOrNull(INDEX_VAROVANI) == "1"

    fun dekoduj(stav: String?): InfoZalohy? {
        val c = stav?.split(';', limit = POCET_CASTI)?.takeIf { it.size == POCET_CASTI } ?: return null
        val otisk = c[1]
        val nazev = c[INDEX_NAZVU]
        val cas = c[0].toLongOrNull()
        val maxId = c[2].toLongOrNull()
        return if (cas == null || maxId == null) {
            null
        } else if (otisk.isEmpty() || nazev.isEmpty()) {
            null
        } else {
            InfoZalohy(nazevSouboru = nazev, vytvoreno = cas, otisk = otisk, trzbaMax = maxId)
        }
    }

    suspend fun priprav(j: Jadro): VysledekPripravy = when (val v = j.zaloha.vytvor()) {
        is ZalohaVysledek.Ok -> {
            val info = v.hodnota.info
            val varovani = v.hodnota.varovani?.odmitnuti != null
            val soubor = PripravenySoubor(
                info.nazevSouboru,
                v.hodnota.bajty,
                PrikazExportu.Zaloha,
                zakoduj(info, varovani),
            )
            VysledekPripravy.Ok(soubor)
        }

        else -> VysledekPripravy.Chyba(v.naChybuZalohy())
    }

    suspend fun zkontroluj(j: Jadro, nacteno: ByteArray, stavPripravy: String?): VysledekKontroly {
        val info = dekoduj(stavPripravy) ?: return VysledekKontroly.Chyba(ChybaToku.ChybaProgramu)
        return when (val v = j.zaloha.zkontrolujUlozenou(info, nacteno)) {
            is ZalohaVysledek.Ok -> {
                val ulozeno = if (varovani(stavPripravy)) VysledekToku.UlozenoSVarovanim else VysledekToku.Ulozeno
                VysledekKontroly.Ok(ulozeno)
            }

            else -> VysledekKontroly.Chyba(v.naChybuZalohy(priKontrole = true))
        }
    }

    /** `null` = potvrzeno. */
    suspend fun potvrdSdileni(j: Jadro, stavPripravy: String?): ChybaToku? {
        val info = dekoduj(stavPripravy) ?: return ChybaToku.ChybaProgramu
        return when (val v = j.zaloha.potvrdSdilenou(info)) {
            is ZalohaVysledek.Ok -> null
            else -> v.naChybuZalohy()
        }
    }
}

/**
 * Mapování výsledků `Zaloha` na chyby toku (docs/41 kap. 6.3; ostatní jako `40` kap. 4.2 a 4.7). Při kontrole uloženého
 * souboru ([priKontrole]) je `PrilisVelka` „uložený soubor je pro ověření příliš velký“, ne chyba vytvoření.
 */
internal fun ZalohaVysledek<*>.naChybuZalohy(priKontrole: Boolean = false): ChybaToku = when (this) {
    is ZalohaVysledek.Ok -> ChybaToku.ChybaProgramu
    ZalohaVysledek.JenOvereni -> ChybaToku.JenOvereni
    ZalohaVysledek.Nepodporovano -> ChybaToku.Nepodporovano
    is ZalohaVysledek.MaloMista -> ChybaToku.MaloMista((potrebaBajtu + BAJTU_V_MB - 1) / BAJTU_V_MB)
    ZalohaVysledek.PrilisVelka -> if (priKontrole) ChybaToku.PrilisVelkyPriOvereni else ChybaToku.ZalohaPrilisVelka
    ZalohaVysledek.KontrolaSelhala -> ChybaToku.ZalohaKontrola
    ZalohaVysledek.Neshoda -> ChybaToku.ZalohaNeshoda
    is ZalohaVysledek.DbNedostupna -> ChybaToku.DbNedostupna
    is ZalohaVysledek.Chyba -> ChybaToku.Neocekavana
}
