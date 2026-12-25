package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.format.PragueTime

/** Čas tohoto telefonu při načtení a příznak „před zálohou“ (povinná otázka obsluze). */
internal class CasTelefonu(val cas: Long, val doUvahy: Boolean)

/** Výpočet dat náhledu z manifestu a údajů zdroje (docs/43 kap. 2.8); bez textů, bez I/O. */
internal object NahledSestaveni {
    fun sestav(
        m: ManifestZalohy,
        u: UdajeZdroje,
        telefon: CasTelefonu,
        prostredi: EetEnvironment,
        token: TokenObnovy,
        varovaniCasu: VarovaniCasuZalohy?,
    ): NahledObnovy {
        // dvojice (rok, Z) z trezoru zálohy i z ciselna_rada zálohy; letošní Z vybere až Z3b (Z bez roku se nevylučuje)
        // + Z pokladny zálohy v roce jejího vytvoření (řada může být bez čísel, např. po odmítnuté QR po restartu)
        val zPokladny = u.pokladna?.takeIf { prostredi == EetEnvironment.PRODUKCE }
            ?.let { listOf(PragueTime.rok(m.vytvoreno) to it.z) }.orEmpty()
        val rady = (m.trezor.map { it.rok to it.z } + u.rady + zPokladny).distinct()
            .sortedWith(compareBy({ it.first }, { it.second }))
        val varovani = buildSet {
            add(VarovaniNahledu.PRODEJE_PO_ZALOZE)
            add(VarovaniNahledu.STARY_TELEFON)
            if (u.qr != null) add(VarovaniNahledu.QR_PROPADNE)
        }
        return NahledObnovy(
            idZalohy = m.id,
            prostredi = prostredi,
            vytvoreno = m.vytvoreno,
            stariS = maxOf(0L, telefon.cas - m.vytvoreno),
            schema = m.schema,
            verzeAplikace = m.aplikace,
            prodejce = u.prodejce?.let { NahledProdejce(it.jmeno, it.ico, it.adresa, it.iban) },
            pokladna = u.pokladna?.let { NahledPokladny(it.eic, it.idJednotky, it.idPokl, it.z) },
            pocetTrzeb = u.pocetTrzeb,
            posledniCislo = u.posledniCislo,
            posledniCas = u.posledniCas,
            ceka = u.ceka,
            odmitnuto = u.odmitnuto,
            cekajici = u.cekajici?.let { NahledCekajici(it.kladne, it.zaporne, it.od, it.doo) },
            qr = u.qr?.let { NahledQr(it.poradCis, it.castkaQr, it.celkem) },
            pocetPredvoleb = u.pocetPredvoleb,
            pocetNastaveni = u.pocetNastaveni,
            pocetCertifikatu = u.pocetCertifikatu,
            vyloucenaZ = rady.map { (rok, z) -> PouzitaZ(rok, z) },
            trezorNedostupny = m.trezorStav == TrezorStavZalohy.NEDOSTUPNY,
            varovani = varovani,
            token = token,
            varovaniCasu = varovaniCasu,
            casTelefonu = telefon.cas,
            casTelefonuDoUvahy = telefon.doUvahy,
        )
    }
}
