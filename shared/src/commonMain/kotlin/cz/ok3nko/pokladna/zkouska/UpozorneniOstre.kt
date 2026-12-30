package cz.ok3nko.pokladna.zkouska

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.fronta.AktivitaFronty
import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.fronta.PasmoCertifikatu
import cz.ok3nko.pokladna.core.fronta.StavFronty
import cz.ok3nko.pokladna.jadro.CtenaPokladna
import cz.ok3nko.pokladna.jadro.KartaProdeje
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import cz.ok3nko.pokladna.jadro.blizkyKonecCertifikatu
import cz.ok3nko.pokladna.jadro.cekajiciPres24h
import cz.ok3nko.pokladna.pozadi.StavPozadi
import cz.ok3nko.pokladna.pozadi.StavPozadiPlatformy
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.zk_end_confirm
import cz.ok3nko.pokladna.resources.zk_live_background
import cz.ok3nko.pokladna.resources.zk_live_blocked
import cz.ok3nko.pokladna.resources.zk_live_cert_blocked
import cz.ok3nko.pokladna.resources.zk_live_cert_ends
import cz.ok3nko.pokladna.resources.zk_live_deferred_db
import cz.ok3nko.pokladna.resources.zk_live_evidence
import cz.ok3nko.pokladna.resources.zk_live_future
import cz.ok3nko.pokladna.resources.zk_live_keystore
import cz.ok3nko.pokladna.resources.zk_live_over_24h
import cz.ok3nko.pokladna.resources.zk_live_prefix
import cz.ok3nko.pokladna.resources.zk_live_rejected
import cz.ok3nko.pokladna.resources.zk_live_repeated8
import cz.ok3nko.pokladna.resources.zk_live_time
import cz.ok3nko.pokladna.resources.zk_live_update
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import org.jetbrains.compose.resources.PluralStringResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Problém ostré evidence, o kterém se obsluha musí dozvědět i během zkoušky; pořadí = závažnost. */
internal enum class DruhUpozorneni(val text: StringResource? = null, val mnozne: PluralStringResource? = null) {
    /** Totéž, co vstupu do zkoušky brání jako „evidence neběží“ (kromě trezoru a času, ty mají vlastní text). */
    EVIDENCE_NEBEZI(Res.string.zk_live_evidence),
    TREZOR(Res.string.zk_live_keystore),
    CAS_BLOKUJE(Res.string.zk_live_time),
    CERTIFIKAT_BLOKUJE(Res.string.zk_live_cert_blocked),
    ODESILANI_STOJI(Res.string.zk_live_blocked),
    ODMITNUTE(mnozne = Res.plurals.zk_live_rejected),
    PRES_24H(mnozne = Res.plurals.zk_live_over_24h),
    OPAKOVANA_8(Res.string.zk_live_repeated8),
    AKTUALIZACE(Res.string.zk_live_update),
    ODLOZENA_DB(Res.string.zk_live_deferred_db),
    V_BUDOUCNOSTI(mnozne = Res.plurals.zk_live_future),
    CERTIFIKAT_KONCI(Res.string.zk_live_cert_ends),
    POZADI_OMEZENE(Res.string.zk_live_background),
}

/** Jediné, co ostrý graf předává do zkoušky: neměnná hodnota bez odkazu na evidenci (docs/56 kap. 5.2). */
internal data class UpozorneniOstre(val druh: DruhUpozorneni, val pocet: Int = 0)

/**
 * Nejzávažnější problém ostré evidence, nebo `null`. Stejné podmínky jako vstup do zkoušky ([posudVstup]), navíc
 * blokace bez čekajících tržeb, konec certifikátu do 7 dnů, výzva k aktualizaci a omezené pozadí.
 */
internal fun posudOstrou(p: PodkladyOstre, pozadiOmezene: Boolean): UpozorneniOstre? {
    val druh = when {
        p.zdravi != ZdraviDb.OK || p.pokladna == CtenaPokladna.Nedostupna -> DruhUpozorneni.EVIDENCE_NEBEZI

        p.pokladna == CtenaPokladna.Zadna -> DruhUpozorneni.ODLOZENA_DB.takeIf { p.odlozeneDb }

        p.fronta.aktivni is AktivitaFronty.Neaktivni -> DruhUpozorneni.EVIDENCE_NEBEZI

        // stav fronty není spočítaný, výchozí hodnoty by zakázaly prodej v PRODUKCI
        !p.fronta.prepocteno -> null

        else -> p.karta?.let(::druhKarty) ?: druhFronty(p, pozadiOmezene)
    }
    return druh?.let { UpozorneniOstre(it, pocet(it, p.fronta)) }
}

private fun druhKarty(k: KartaProdeje): DruhUpozorneni = when (k) {
    KartaProdeje.TREZOR -> DruhUpozorneni.TREZOR

    KartaProdeje.CAS_BLOKUJE -> DruhUpozorneni.CAS_BLOKUJE

    KartaProdeje.DB_NEDOSTUPNA, KartaProdeje.ZARIZENI_CEKA, KartaProdeje.ZNACKA, KartaProdeje.ONBOARDING,
    KartaProdeje.PROSTREDI_NEPOVOLENO,
    -> DruhUpozorneni.EVIDENCE_NEBEZI
}

@Suppress("CyclomaticComplexMethod") // výčet podle závažnosti
private fun druhFronty(p: PodkladyOstre, pozadiOmezene: Boolean): DruhUpozorneni? {
    val f = p.fronta
    return when {
        Blokace.CERT_NEPOUZITELNY in f.blokace || Blokace.CERTIFIKAT_ODMITNUT in f.blokace ->
            DruhUpozorneni.CERTIFIKAT_BLOKUJE

        f.blokace.isNotEmpty() -> DruhUpozorneni.ODESILANI_STOJI

        f.odmitnute > 0 -> DruhUpozorneni.ODMITNUTE

        f.cekajiciPres24h() > 0 -> DruhUpozorneni.PRES_24H

        f.opakovana8 > 0 -> DruhUpozorneni.OPAKOVANA_8

        f.vyzvaAktualizace -> DruhUpozorneni.AKTUALIZACE

        p.odlozeneDb -> DruhUpozorneni.ODLOZENA_DB

        f.vBudoucnosti > 0 -> DruhUpozorneni.V_BUDOUCNOSTI

        f.blizkyKonecCertifikatu()?.pasmo == PasmoCertifikatu.VELMI_BRZY -> DruhUpozorneni.CERTIFIKAT_KONCI

        pozadiOmezene && f.cekajici > 0 -> DruhUpozorneni.POZADI_OMEZENE

        else -> null
    }
}

private fun pocet(d: DruhUpozorneni, f: StavFronty): Int = when (d) {
    DruhUpozorneni.ODMITNUTE -> f.odmitnute
    DruhUpozorneni.PRES_24H -> f.cekajiciPres24h()
    DruhUpozorneni.V_BUDOUCNOSTI -> f.vBudoucnosti
    else -> 0
}

/** Upozornění ostré evidence pro pruh zkoušky; žije v ostrém grafu, sleduje se jen za běhu zkoušky. */
internal class ZdrojUpozorneniOstre(
    zdroj: ZdrojJadra,
    private val pozadi: StavPozadiPlatformy,
    private val soubory: SouboryProdukce,
    scope: CoroutineScope,
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    val stav: StateFlow<UpozorneniOstre?> = zdroj.stav
        .flatMapLatest(::posudky)
        .stateIn(scope, SharingStarted.WhileSubscribed(), null)

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun posudky(s: StavJadra): Flow<UpozorneniOstre?> = when (s) {
        is StavJadra.Otevreno ->
            combine(s.jadro.zmenyOstre() + pozadi.stav) { }
                .mapLatest { posudOstrou(s.jadro.podkladyOstre(), pozadi.stav.value == StavPozadi.OMEZENE) }

        is StavJadra.ZadnaDb -> flow { emit(UpozorneniOstre(DruhUpozorneni.ODLOZENA_DB).takeIf { s.odlozene }) }

        is StavJadra.Chyba -> flow {
            emit(if (s.ostryProvozNeni(soubory)) null else UpozorneniOstre(DruhUpozorneni.EVIDENCE_NEBEZI))
        }

        StavJadra.Neotevreno, StavJadra.Otevira -> flow { emit(null) }
    }
}

/**
 * Řádek „OSTRÁ pokladna: …“ hned pod pruhem zkoušky (docs/56 kap. 5.2). V popředí iPhone oznámení neukáže, takže je
 * to jediné místo, kde se obsluha o problému dozví. Ťuknutí kamkoli vede na konec zkoušky.
 */
@Composable
internal fun PruhOstrychUpozorneni(u: UpozorneniOstre, onUkoncit: () -> Unit, modifier: Modifier = Modifier) {
    val barvy = MaterialTheme.colorScheme
    val text = u.druh.mnozne?.let { pluralStringResource(it, u.pocet, u.pocet) }
        ?: stringResource(checkNotNull(u.druh.text))
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(barvy.error)
            .clickable(
                onClickLabel = stringResource(Res.string.zk_end_confirm),
                role = Role.Button,
                onClick = onUkoncit,
            )
            .heightIn(min = PokladnaTheme.rozmery.dotykMin)
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(Res.string.zk_live_prefix, text),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = barvy.onError,
        )
        Text(
            text = "›",
            modifier = Modifier.padding(start = 8.dp),
            style = MaterialTheme.typography.titleLarge,
            color = barvy.onError,
        )
    }
}
