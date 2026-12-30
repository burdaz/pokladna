@file:Suppress("MatchingDeclarationName") // typ vstupu + čistá funkce rozhodnutí + hlídač trasy

package cz.ok3nko.pokladna.obnova

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.ok3nko.pokladna.start.StartStav
import cz.ok3nko.pokladna.start.StartViewModel
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

/** Která trasa obnovy se hlídá. */
enum class VstupObnovy {
    /** Otázka „Máte zálohu z předchozího telefonu?“ před onboardingem. */
    OTAZKA,

    /** Obrazovka obnovy otevřená z onboardingu (před založením pokladny). */
    OBNOVA_Z_ONBOARDINGU,

    /** Obrazovka obnovy otevřená z karty Záloha: pokladna existuje už z principu. */
    OBNOVA_Z_KARTY,
}

/**
 * Má se trasa obnovy opustit a jít na Start s vyčištěným zásobníkem? Otázka i obnova z onboardingu patří jen telefonu
 * bez pokladny: po smrti procesu (Android obnoví zásobník tras) mohla výměna mezitím doběhnout nebo pokladna vzniknout,
 * a otázka „Máte zálohu?“ by pak nabízela zničení hotové evidence. Obnova se tím nepřerušuje: za běhu výměny,
 * u náhledu, výsledku, chyby i čtení souboru (stav jiný než `Klid`) se zůstává; z karty Záloha se nevrací nikdy.
 */
fun mamSeVratitNaStart(vstup: VstupObnovy, start: StartStav, obnova: StavObnovy): Boolean {
    val pokladnaJe = start == StartStav.Prodej
    return when (vstup) {
        VstupObnovy.OTAZKA -> pokladnaJe && obnova !is StavObnovy.Obnovuje && obnova !is StavObnovy.Hotovo
        VstupObnovy.OBNOVA_Z_ONBOARDINGU -> pokladnaJe && obnova is StavObnovy.Klid
        VstupObnovy.OBNOVA_Z_KARTY -> false
    }
}

/** Hlídač trasy obnovy: viz [mamSeVratitNaStart]. */
@Composable
internal fun HlidacVstupuObnovy(
    vstup: VstupObnovy,
    onStart: () -> Unit,
    startVm: StartViewModel = koinViewModel(),
    spravce: SpravceObnovy = koinInject(),
) {
    val start by startVm.stav.collectAsStateWithLifecycle()
    val obnova by spravce.stav.collectAsStateWithLifecycle()
    val zpet = mamSeVratitNaStart(vstup, start, obnova)
    LaunchedEffect(zpet) { if (zpet) onStart() }
}
