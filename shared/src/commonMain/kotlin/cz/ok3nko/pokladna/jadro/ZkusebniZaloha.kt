package cz.ok3nko.pokladna.jadro

import cz.ok3nko.pokladna.core.fronta.EetFronta
import cz.ok3nko.pokladna.core.zaloha.InfoZalohy
import cz.ok3nko.pokladna.core.zaloha.PrehledZalohy
import cz.ok3nko.pokladna.core.zaloha.VytvorenaZaloha
import cz.ok3nko.pokladna.core.zaloha.Zaloha
import cz.ok3nko.pokladna.core.zaloha.ZalohaVysledek

/**
 * Záloha ve zkušebním režimu (docs/45 kap. 3.7): **žádná**. Zkušební data se nezálohují a obnova je jen v ostrém
 * procesu, proto UI čte [Zaloha] z této náhrady a nikdy ze `core`: přehled je `Nepodporovano` (karta i nabídka po
 * uzávěrce se neukážou) a žádná operace nevytvoří, nezkontroluje ani nepotvrdí soubor. Nemá stav a nic nemaže.
 */
internal object ZkusebniZaloha : Zaloha {
    override suspend fun posledni(): ZalohaVysledek<PrehledZalohy> = ZalohaVysledek.Nepodporovano

    override suspend fun vytvor(): ZalohaVysledek<VytvorenaZaloha> = ZalohaVysledek.Nepodporovano

    override suspend fun zkontrolujUlozenou(info: InfoZalohy, bajty: ByteArray): ZalohaVysledek<Unit> =
        ZalohaVysledek.Nepodporovano

    override suspend fun potvrdSdilenou(info: InfoZalohy): ZalohaVysledek<Unit> = ZalohaVysledek.Nepodporovano

    override suspend fun uklid() = Unit
}

/** Fronta pro UI podle režimu: ve zkoušce [ZkusebniFronta], jinak skutečná fronta `core` (docs/45 kap. 3.3). */
internal fun frontaProUi(zkusebni: Boolean, skutecna: EetFronta): EetFronta =
    if (zkusebni) ZkusebniFronta() else skutecna

/** Záloha pro UI podle režimu: ve zkoušce [ZkusebniZaloha], jinak skutečná záloha `core` (docs/45 kap. 3.7). */
internal fun zalohaProUi(zkusebni: Boolean, skutecna: Zaloha): Zaloha = if (zkusebni) ZkusebniZaloha else skutecna
