package cz.ok3nko.eet.crypto

import cz.ok3nko.eet.certifikat.DerCteni
import cz.ok3nko.eet.certifikat.MAX_DER_CA_B
import cz.ok3nko.eet.certifikat.VysledekDer
import cz.ok3nko.eet.format.PragueTime

/**
 * Jen testy a diagnostika (docs/31 kap. 4.6): tenký obal nad [P12Import], podpis klíčem **v paměti**
 * (i na Androidu bez AndroidKeyStore). Trvalé uložení klíče = [KlicoveUloziste].
 * Údaje certifikátu z parseru DER (EIČ z CN, konec platnosti i na iOS).
 */
object P12Loader {

    /**
     * BLOKUJÍCÍ (PBKDF `.p12`): volat mimo hlavní vlákno. Chyba → [IllegalStateException] jen s druhem, kódem
     * a `simpleName` příčin (docs/31 kap. 4.5), nikdy s `message` cizí výjimky.
     */
    fun load(p12: ByteArray, password: String): LoadedCertificate {
        val nacteny = when (val v = P12Import.nacti(p12, password.toCharArray())) {
            is VysledekNacteni.Ok -> v.p12
            is VysledekNacteni.Chyba -> error("Načtení .p12: ${v.druh}, kód ${v.platformniKod ?: "-"}, ${v.puvod}")
        }
        val klic = ZAMEK_KLICU.s { nacteny.klic } ?: error("Načtení .p12: BEZ_KLICE")
        val der = nacteny.certifikatDer
        val udaje = (DerCteni.certifikat(der, MAX_DER_CA_B) as? VysledekDer.Ok)?.udaje
        val signer = object : EetSigner {
            override val certificateDer: ByteArray get() = der.copyOf()

            override fun sign(data: ByteArray): ByteArray = try {
                klic.podepis(data)
            } catch (e: EetPodpisException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                // jiná výjimka než EetPodpisException → PODPIS (docs/20 kap. 3.3)
                throw EetPodpisException(DruhChybyPodpisu.PODPIS, null, PuvodChyby.z(e))
            }
        }
        return LoadedCertificate(
            signer = signer,
            subject = udaje?.subjekt?.zobrazeni() ?: "?",
            eic = udaje?.eic,
            notAfter = udaje?.platnyDo?.let { PragueTime.format(it) },
            storage = "paměť (diagnostika, bez trvalého uložení)",
            platnyDo = udaje?.platnyDo,
        )
    }
}
