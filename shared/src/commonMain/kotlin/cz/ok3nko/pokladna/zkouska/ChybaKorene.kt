package cz.ok3nko.pokladna.zkouska

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.pozadi.RelaceDb
import cz.ok3nko.pokladna.prostredi.Provoz
import cz.ok3nko.pokladna.prostredi.StavStartu
import org.koin.core.Koin

/** Proč se zkušební strom nesmí složit; název jde do logu. */
internal enum class ChybaKorene { JINY_KOIN, JINY_PROVOZ, JINA_RELACE, JINE_PROSTREDI }

/**
 * Patří služby, které vidí Compose, opravdu běhu zkoušky? Bez toho by „zkušební“ prodej mohl skončit v ostré evidenci
 * (docs/56 kap. 3.3, vrstva 5). `null` = v pořádku.
 */
internal fun overKoren(beh: ZkusebniBeh, videny: Koin, stav: StavStartu, relace: RelaceDb): ChybaKorene? = when {
    videny !== beh.koin -> ChybaKorene.JINY_KOIN
    (stav as? StavStartu.Povoleno)?.overene?.provoz != Provoz.ZKUSEBNI -> ChybaKorene.JINY_PROVOZ
    relace !== beh.relace -> ChybaKorene.JINA_RELACE
    relace.prostredi != EetEnvironment.PLAYGROUND -> ChybaKorene.JINE_PROSTREDI
    else -> null
}
