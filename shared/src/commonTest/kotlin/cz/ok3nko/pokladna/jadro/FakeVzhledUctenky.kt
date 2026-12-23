package cz.ok3nko.pokladna.jadro

import cz.ok3nko.pokladna.core.uctenka.LogoUctenky
import cz.ok3nko.pokladna.core.uctenka.OdstavecTextu
import cz.ok3nko.pokladna.core.uctenka.VysledekVzhledu
import cz.ok3nko.pokladna.core.uctenka.VzhledUctenky
import cz.ok3nko.pokladna.core.uctenka.VzhledUctenkyService

/** Fake `VzhledUctenkyService`: řízené výsledky a záznam uložených textů. */
class FakeVzhledUctenky : VzhledUctenkyService {
    var vzhled: VzhledUctenky = VzhledUctenky.ZADNY

    /** Je-li nastaveno, `nacti` vrátí tento výsledek místo [vzhled]. */
    var cteni: VysledekVzhledu<VzhledUctenky>? = null

    /** Je-li nastaveno, `ulozTexty` vrátí tento výsledek a nic nezapíše. */
    var ulozVysledek: VysledekVzhledu<Unit>? = null

    /** Čtení nebo zápis vyhodí výjimku (kontrakt core to nedělá; ověřuje obranu `shared`). */
    var vyjimka: Throwable? = null

    /** Je-li nastaveno, `ulozTexty` po zaznamenání volání čeká na dokončení (řízený souběh dvou uložení). */
    var brana: kotlinx.coroutines.CompletableDeferred<Unit>? = null

    var pocetCteni = 0
    val ulozene = mutableListOf<List<OdstavecTextu>>()

    override suspend fun nacti(): VysledekVzhledu<VzhledUctenky> {
        pocetCteni++
        vyjimka?.let { throw it }
        return cteni ?: VysledekVzhledu.Ok(vzhled)
    }

    override suspend fun ulozTexty(konec: List<OdstavecTextu>): VysledekVzhledu<Unit> {
        vyjimka?.let { throw it }
        ulozene += konec
        brana?.await()
        ulozVysledek?.let { return it }
        vzhled = VzhledUctenky(konec, poskozeno = false, logo = vzhled.logo)
        return VysledekVzhledu.Ok(Unit)
    }

    /** Uložená loga (`null` = odebráno). */
    val ulozenaLoga = mutableListOf<LogoUctenky?>()

    /** Je-li nastaveno, `ulozLogo` po zaznamenání volání čeká na dokončení (běží „Ukládání“). */
    var branaLoga: kotlinx.coroutines.CompletableDeferred<Unit>? = null

    override suspend fun ulozLogo(logo: LogoUctenky?): VysledekVzhledu<Unit> {
        vyjimka?.let { throw it }
        ulozenaLoga += logo
        branaLoga?.await()
        ulozVysledek?.let { return it }
        vzhled = VzhledUctenky(vzhled.konec, vzhled.poskozeno, logo)
        return VysledekVzhledu.Ok(Unit)
    }
}
