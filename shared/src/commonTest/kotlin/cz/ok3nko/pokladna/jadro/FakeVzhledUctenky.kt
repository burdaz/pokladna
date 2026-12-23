package cz.ok3nko.pokladna.jadro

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
        ulozVysledek?.let { return it }
        vzhled = VzhledUctenky(konec, poskozeno = false)
        return VysledekVzhledu.Ok(Unit)
    }
}
