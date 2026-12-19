package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.eet.api.EetEnvironment

/** Výpočet dat náhledu z manifestu a údajů zdroje (docs/43 kap. 2.8); bez textů, bez I/O. */
internal object NahledSestaveni {
    fun sestav(m: ManifestZalohy, u: UdajeZdroje, ted: Long, prostredi: EetEnvironment): NahledObnovy {
        val z = (m.trezor.map { it.z } + listOfNotNull(u.pokladna?.z?.takeIf { it > 0 })).distinct().sorted()
        val varovani = buildSet {
            add(VarovaniNahledu.PRODEJE_PO_ZALOZE)
            add(VarovaniNahledu.STARY_TELEFON)
            if (u.qr != null) add(VarovaniNahledu.QR_PROPADNE)
        }
        return NahledObnovy(
            idZalohy = m.id,
            prostredi = prostredi,
            vytvoreno = m.vytvoreno,
            stariS = maxOf(0L, ted - m.vytvoreno),
            schema = m.schema,
            verzeAplikace = m.aplikace,
            prodejce = u.prodejce?.let { NahledProdejce(it.jmeno, it.ico, it.adresa, it.iban) },
            pokladna = u.pokladna?.let { NahledPokladny(it.eic, it.idJednotky, it.idPokl, it.z) },
            pocetTrzeb = u.pocetTrzeb,
            posledniCislo = u.posledniCislo,
            posledniCas = u.posledniCas,
            ceka = u.ceka,
            odmitnuto = u.odmitnuto,
            qr = u.qr?.let { NahledQr(it.poradCis, it.castkaQr, it.celkem) },
            pocetPredvoleb = u.pocetPredvoleb,
            pocetNastaveni = u.pocetNastaveni,
            pocetCertifikatu = u.pocetCertifikatu,
            vyloucenaZ = z,
            trezorNedostupny = m.trezorStav == TrezorStavZalohy.NEDOSTUPNY,
            varovani = varovani,
        )
    }
}
