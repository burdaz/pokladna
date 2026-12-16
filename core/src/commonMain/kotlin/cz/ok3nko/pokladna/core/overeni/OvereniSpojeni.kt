package cz.ok3nko.pokladna.core.overeni

import cz.ok3nko.eet.api.DuvodNedoruceni
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.odesilani.DruhChybyPripravy
import cz.ok3nko.pokladna.core.ZdraviDb

/**
 * Test spojení ověřovací zprávou (`overeni=true`; docs/36 kap. 6.6 a 10.1 REQ 3, docs/20 O14 A, docs/03 kap. 3.4).
 * Ověřovací zpráva se **neeviduje**: nepřidělí číslo z číselné řady, nevytvoří tržbu ani pokus a nezmění frontu.
 * Jediný zápis je audit `OVERENI_SPOJENI` (výsledek, kód, id certifikátu a UUID zprávy – nikdy EIČ, Data ani texty FS).
 */
interface OvereniSpojeni {
    /**
     * Pošle ověřovací zprávu prostředí této DB a vyhodnotí odpověď. Úspěch = chyba 0 při `overeni=true` a `test`
     * v odpovědi odpovídá prostředí (PLAYGROUND `true`, PRODUKCE `false`).
     *
     * **V PRODUKCI do fáze 5 vrací [VysledekOvereniSpojeni.Zavreno] a `eet` se nevolá vůbec** (brána B-2 platí i pro
     * ověřovací mód; ověření podpisu odpovědi FS je podmínkou ostrého provozu). Souběžná volání se řadí za sebe;
     * podpis sdílí procesní serializaci s frontou. Nikdy nehází kromě zrušení volajícího.
     *
     * Fronta se tím nemění (žádné číslo, tržba, pokus ani plán), s jedinou výjimkou: odmítne-li továrna odesílačů
     * prostředí (`IllegalArgumentException`) nebo vrátí odesílač jiného prostředí, nastaví se trvalé
     * `PROSTREDI_NEPOVOLENO` i pro frontu (R1, fail-closed) a výsledek je [VysledekOvereniSpojeni.Nepovoleno].
     * Přechodná chyba továrny je [VysledekOvereniSpojeni.OdesilacNedostupny] a nic neplánuje.
     *
     * [VysledekOvereniSpojeni.Ok] v PRODUKCI po fázi 5 nezávisí na ověřeném podpisu odpovědi FS, protože ověřovací
     * zpráva nedává POK ani čas (chyba 0 je nepodepsaná). Ve fázi 5 to znovu zvážit.
     */
    suspend fun overSpojeni(): VysledekOvereniSpojeni
}

/** Proč je aktivní certifikát nepoužitelný: ještě neplatí, do 10 min vyprší, alias neodpovídá prostředí a otisku. */
enum class DuvodNepouzitelnosti { NEPLATI_JESTE, VYPRSI, ALIAS }

/** Výsledek [OvereniSpojeni.overSpojeni]. Žádná varianta nenese POK, EIČ, Data ani texty FS. */
sealed interface VysledekOvereniSpojeni {
    /** Chyba 0, shodný UUID a `test` odpovídá prostředí. [varovani] = kódy varování FS, [trvaniMs] = doba výměny. */
    data class Ok(val prostredi: EetEnvironment, val varovani: List<Int>, val trvaniMs: Long) : VysledekOvereniSpojeni

    /** Odesílání zatím zavřené: jen brána B-2 (PRODUKCE před fází 5). Nic se neodeslalo, `eet` se nevolalo. */
    data object Zavreno : VysledekOvereniSpojeni

    /** Prostředí je trvale nepovolené (továrna odmítla prostředí, odesílač jiného prostředí). Viz KDoc služby. */
    data object Nepovoleno : VysledekOvereniSpojeni

    /** Přechodná chyba továrny nebo HTTP klienta – „Zkusit znovu“. Nic se neodeslalo. */
    data object OdesilacNedostupny : VysledekOvereniSpojeni

    /** V DB není pokladna (EIČ, id provozovny, id pokladny). */
    data object Nenakonfigurovano : VysledekOvereniSpojeni

    /** V DB není aktivní certifikát. */
    data object CertifikatChybi : VysledekOvereniSpojeni

    /** Certifikát nelze použít z důvodu [duvod]. */
    data class CertifikatNepouzitelny(val duvod: DuvodNepouzitelnosti) : VysledekOvereniSpojeni

    /** Zprávu se nepodařilo sestavit nebo podepsat (klíč chybí/dočasně nedostupný, podpis, velikost, Data). */
    data class LokalniChyba(val druh: DruhChybyPripravy) : VysledekOvereniSpojeni

    /** FS zprávu odmítla: kladný kód ≠ 8 ([kod]), nebo SOAP Fault `Client`/`Sender`/nerozpoznaný ([kod] `null`). */
    data class Odmitnuto(val kod: Int?) : VysledekOvereniSpojeni

    /** Dočasná chyba FS (−1…−999, 8; SOAP Fault `Server`/`Receiver` = [kod] `null`) – zkusit později. */
    data class DocasnaChyba(val kod: Int?) : VysledekOvereniSpojeni

    /** Odpověď nedorazila (timeout, síť, HTTP, 3xx, tělo). */
    data class Nedoruceno(val duvod: DuvodNedoruceni) : VysledekOvereniSpojeni

    /** Odpověď porušuje kontrakt (POK, `dat_prij`, struktura, cizí UUID) nebo přišlo potvrzení místo chyby 0. */
    data object NeplatnaOdpoved : VysledekOvereniSpojeni

    /** `test` v odpovědi neodpovídá prostředí (PLAYGROUND `true`, PRODUKCE `false`). */
    data object ProstrediNesedi : VysledekOvereniSpojeni

    /** DB zavřená nebo poškozená. */
    data class DbNedostupna(val zdravi: ZdraviDb) : VysledekOvereniSpojeni

    /** Neočekávaná chyba programu; [typ] = jen `simpleName` výjimky. */
    data class Chyba(val typ: String) : VysledekOvereniSpojeni
}
