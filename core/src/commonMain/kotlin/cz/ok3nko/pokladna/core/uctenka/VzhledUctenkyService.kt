package cz.ok3nko.pokladna.core.uctenka

import cz.ok3nko.pokladna.core.ZdraviDb

/**
 * Vlastní vzhled účtenky: texty na konci (docs/51). Uložené v tabulce `nastaveni` ve vlastním totálním formátu
 * ([KodekVzhledu]), schéma DB ani formát zálohy se nemění.
 */
interface VzhledUctenkyService {
    /**
     * Uložený vzhled pro editor: konec, záložní hodnota ze staré patičky prodejce (dokud se konec neuloží) a
     * příznak [VzhledUctenky.poskozeno]. Neplatí pro zkoušku: účtenka se `cistVzhled = false` dostane vždy
     * [VzhledUctenky.ZADNY].
     */
    suspend fun nacti(): VysledekVzhledu<VzhledUctenky>

    /**
     * Ověří a uloží text na konci účtenky **v jedné transakci**; zároveň nastaví `prodejce.text_paticka = NULL`, aby
     * se stará patička po poškození klíče ani po obnově nevrátila (docs/51 kap. 8.4). Prázdný seznam = výslovně
     * prázdný konec (nevrací se záložní patička). V režimu jen pro ověření [VysledekVzhledu.JenOvereni].
     */
    suspend fun ulozTexty(konec: List<OdstavecTextu>): VysledekVzhledu<Unit>

    /**
     * Uloží logo v jedné transakci; `null` logo odebere (smaže klíč). Logo vzniklo z hotových bitů
     * ([LogoUctenky.z], [PrevodLoga]), takže je platné už ze své konstrukce. V režimu jen pro ověření
     * [VysledekVzhledu.JenOvereni].
     */
    suspend fun ulozLogo(logo: LogoUctenky?): VysledekVzhledu<Unit>
}

/** Výsledek operací nad vzhledem účtenky. Bez textů a citlivých údajů. */
sealed interface VysledekVzhledu<out T> {
    data class Ok<T>(val hodnota: T) : VysledekVzhledu<T> {
        override fun toString() = "VysledekVzhledu.Ok"
    }

    /** Databáze jen pro ověření (playground, R22): konfigurace se nemění. */
    data object JenOvereni : VysledekVzhledu<Nothing>

    /** Nic se nezapsalo; chyby všech neplatných odstavců a limitů. */
    data class NeplatneUdaje(val chyby: List<ChybaVzhledu>) : VysledekVzhledu<Nothing>

    data class DbNedostupna(val zdravi: ZdraviDb) : VysledekVzhledu<Nothing>

    /** Jen název typu chyby, nikdy její text. */
    data class Chyba(val typ: String) : VysledekVzhledu<Nothing>
}
