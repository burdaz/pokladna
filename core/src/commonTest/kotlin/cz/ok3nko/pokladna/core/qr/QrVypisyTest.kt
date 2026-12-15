package cz.ok3nko.pokladna.core.qr

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.konfigurace.Iban
import cz.ok3nko.pokladna.core.konfigurace.VysledekUctu
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.prodej.RezervaceQr
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertIs

/** U16 (docs/34): `toString` typů s IBAN a SPAYD je neobsahuje. */
class QrVypisyTest {
    @Test
    fun toStringBezCitlivychHodnot() {
        val u = assertIs<VysledekUctu.Ok>(Iban.parsuj("CZ6508000000192000145399"))
        val platba = PlatbaQr(u.iban, Halere(4_500), "2700000001", "Med", EetEnvironment.PRODUKCE)
        val spayd = Spayd.sestav(platba)
        val qr = QrPlatba.sestav(
            "CZ6508000000192000145399",
            RezervaceQr("2700000001", Halere(4_500), Halere(4_500), 0),
            "Med",
            EetEnvironment.PRODUKCE,
        )
        val kod = QrKoder.koduj((spayd as VysledekSpayd.Ok).text)
        val vsechny = listOf(u.iban, u, platba, spayd, qr, kod, (kod as VysledekQr.Ok).matice)
        for (o in vsechny) {
            val s = o.toString()
            for (zakazano in listOf("CZ65", "0800", "2000145399", "192000145399", "SPD*", "ACC:", "Med")) {
                assertFalse(s.contains(zakazano), "$zakazano v $s")
            }
        }
    }
}
