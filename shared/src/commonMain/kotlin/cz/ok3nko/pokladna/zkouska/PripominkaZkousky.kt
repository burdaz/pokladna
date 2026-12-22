package cz.ok3nko.pokladna.zkouska

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.zk_end_confirm
import cz.ok3nko.pokladna.resources.zk_remind_continue
import cz.ok3nko.pokladna.resources.zk_remind_text
import cz.ok3nko.pokladna.resources.zk_remind_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/**
 * Připomínka před prvním zkušebním prodejem po spuštění zkoušky a pak každý další den (docs/45 kap. 3.4). Pamatuje si
 * ji jen paměť procesu. [dnes] = klíč dnešního dne v Praze.
 */
class PripominkaZkousky(private val dnes: () -> String) {
    private var potvrzenyDen: String? = null

    fun jeTreba(): Boolean = potvrzenyDen != dnes()

    fun potvrd() {
        potvrzenyDen = dnes()
    }
}

/** Pustí akci prodeje, ve zkoušce případně až po připomínce. Mimo zkoušku jen volá. */
class BranaProdeje internal constructor(private val pripominka: PripominkaZkousky?) {
    internal var ceka by mutableStateOf<(() -> Unit)?>(null)
        private set

    fun pust(akce: () -> Unit) {
        if (pripominka?.jeTreba() == true) ceka = akce else akce()
    }

    internal fun pokracuj() {
        val akce = ceka ?: return
        pripominka?.potvrd()
        ceka = null
        akce()
    }

    internal fun zavri() {
        ceka = null
    }
}

/** [BranaProdeje] obrazovky Prodej; ve zkoušce kreslí i dialog připomínky. */
@Composable
internal fun rememberBranaProdeje(): BranaProdeje {
    if (!LocalZkusebni.current) return remember { BranaProdeje(null) }
    val pripominka = koinInject<PripominkaZkousky>()
    val konec = koinInject<KonecZkousky>()
    val brana = remember(pripominka) { BranaProdeje(pripominka) }
    if (brana.ceka != null) {
        DialogPripominky(
            onPokracovat = brana::pokracuj,
            onUkoncit = {
                brana.zavri()
                konec.pozadej()
            },
            onZavrit = brana::zavri,
        )
    }
    return brana
}

@Composable
internal fun DialogPripominky(onPokracovat: () -> Unit, onUkoncit: () -> Unit, onZavrit: () -> Unit) {
    AlertDialog(
        onDismissRequest = onZavrit,
        title = { Text(stringResource(Res.string.zk_remind_title)) },
        text = { Text(stringResource(Res.string.zk_remind_text)) },
        confirmButton = { TextButton(onClick = onPokracovat) { Text(stringResource(Res.string.zk_remind_continue)) } },
        dismissButton = { TextButton(onClick = onUkoncit) { Text(stringResource(Res.string.zk_end_confirm)) } },
    )
}
