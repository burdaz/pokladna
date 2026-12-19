package cz.ok3nko.pokladna.jadro

import cz.ok3nko.pokladna.core.zaloha.InfoZalohy
import cz.ok3nko.pokladna.core.zaloha.PosledniZaloha
import cz.ok3nko.pokladna.core.zaloha.PotvrzeniZalohy
import cz.ok3nko.pokladna.core.zaloha.PrehledZalohy
import cz.ok3nko.pokladna.core.zaloha.VytvorenaZaloha
import cz.ok3nko.pokladna.core.zaloha.Zaloha
import cz.ok3nko.pokladna.core.zaloha.ZalohaVysledek
import kotlinx.coroutines.CompletableDeferred

/** Fake `Zaloha` (docs/41 kap. 8.3): řízené výsledky, počítadla a otisk, který se mění s každým vytvořením. */
class FakeZaloha : Zaloha {
    var prehled: ZalohaVysledek<PrehledZalohy> = ZalohaVysledek.Ok(PrehledZalohy(null, 0, 0))
    var vytvorVysledek: ZalohaVysledek<VytvorenaZaloha>? = null
    var kontrolaVysledek: ZalohaVysledek<Unit> = ZalohaVysledek.Ok(Unit)
    var potvrdVysledek: ZalohaVysledek<Unit> = ZalohaVysledek.Ok(Unit)
    var vyjimka: Throwable? = null
    var branaVytvor: CompletableDeferred<Unit>? = null
    var obsah: ByteArray = ByteArray(32) { it.toByte() }

    val volani = mutableListOf<String>()
    val zkontrolovane = mutableListOf<Pair<InfoZalohy, Int>>()
    var pocetVytvoreni = 0
    var pocetUklid = 0

    override suspend fun posledni(): ZalohaVysledek<PrehledZalohy> {
        volani += "posledni"
        vyjimka?.let { throw it }
        return prehled
    }

    override suspend fun vytvor(): ZalohaVysledek<VytvorenaZaloha> {
        volani += "vytvor"
        pocetVytvoreni++
        vyjimka?.let { throw it }
        branaVytvor?.await()
        return vytvorVysledek ?: ZalohaVysledek.Ok(
            VytvorenaZaloha(
                InfoZalohy(
                    nazevSouboru = "pokladna_TEST_zaloha_20261219_1805_v1.zip",
                    vytvoreno = 1_800_000_000L + pocetVytvoreni,
                    otisk = "ab12".repeat(16) + pocetVytvoreni,
                    trzbaMax = 40L + pocetVytvoreni,
                ),
                obsah,
            ),
        )
    }

    override suspend fun zkontrolujUlozenou(info: InfoZalohy, bajty: ByteArray): ZalohaVysledek<Unit> {
        volani += "zkontrolujUlozenou:${info.otisk.takeLast(1)}"
        zkontrolovane += info to bajty.size
        return kontrolaVysledek
    }

    override suspend fun potvrdSdilenou(info: InfoZalohy): ZalohaVysledek<Unit> {
        volani += "potvrdSdilenou:${info.otisk.takeLast(1)}"
        return potvrdVysledek
    }

    /** Je-li nastaveno, `uklid` ji vyhodí. */
    var vyjimkaUklid: Throwable? = null

    override suspend fun uklid() {
        pocetUklid++
        vyjimkaUklid?.let { throw it }
    }

    /** Přehled s poslední zálohou a počtem tržeb od ní. */
    fun nastavPosledni(
        vytvoreno: Long,
        trzeb: Long,
        odlozene: Int = 0,
        p: PotvrzeniZalohy = PotvrzeniZalohy.ZKONTROLOVANO,
    ) {
        prehled = ZalohaVysledek.Ok(PrehledZalohy(PosledniZaloha(vytvoreno, "otisk", 1, p), trzeb, odlozene))
    }
}
