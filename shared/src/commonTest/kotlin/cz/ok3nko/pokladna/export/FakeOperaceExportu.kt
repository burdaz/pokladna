package cz.ok3nko.pokladna.export

import kotlinx.coroutines.CompletableDeferred

/** Fake `OperaceExportu`: řízené výsledky, brána přípravy a záznam stavů přípravy předaných operacím. */
class FakeOperaceExportu : OperaceExportu {
    /** Je-li nastaveno, `priprav` čeká (po obnově běží příprava, zatímco přijde výsledek výběru). */
    var branaPripravy: CompletableDeferred<Unit>? = null
    var obsah: ByteArray = byteArrayOf(1, 2, 3)
    var nazev: String = "pokladna_TEST_2027_e11_v1.csv"
    var pripravaVysledek: VysledekPripravy? = null
    var kontrolaVysledek: VysledekKontroly = VysledekKontroly.Ok(VysledekToku.Overeno("3fa81c0e"))
    var potvrdVysledek: ChybaToku? = null

    val predchoziStavy = mutableListOf<String?>()
    val kontrolaStavy = mutableListOf<String?>()
    val potvrdStavy = mutableListOf<String?>()
    var pocetPriprav = 0
    var potvrzeno = 0

    override suspend fun priprav(prikaz: PrikazExportu, predchoziStav: String?): VysledekPripravy {
        pocetPriprav++
        predchoziStavy += predchoziStav
        branaPripravy?.await()
        pripravaVysledek?.let { return it }
        val rocni = (prikaz as? PrikazExportu.Rocni)?.let { it.copy(exportId = it.exportId ?: 11L) } ?: prikaz
        return VysledekPripravy.Ok(PripravenySoubor(nazev, obsah, rocni, stav = "priprava$pocetPriprav"))
    }

    override suspend fun zkontroluj(
        prikaz: PrikazExportu,
        nacteno: ByteArray,
        zapsanoDelka: Int,
        stavPripravy: String?,
    ): VysledekKontroly {
        kontrolaStavy += stavPripravy
        return kontrolaVysledek
    }

    override fun sdileniPotvrzuje(prikaz: PrikazExportu): Boolean = prikaz is PrikazExportu.Rocni

    override suspend fun potvrdSdileni(prikaz: PrikazExportu, stavPripravy: String?): ChybaToku? {
        potvrdStavy += stavPripravy
        potvrzeno++
        return potvrdVysledek
    }
}
