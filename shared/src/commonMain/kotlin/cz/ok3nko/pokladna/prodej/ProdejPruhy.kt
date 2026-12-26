package cz.ok3nko.pokladna.prodej

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import cz.ok3nko.pokladna.cas.NastaveniCasuUi
import cz.ok3nko.pokladna.cas.NavodCasu
import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.fronta.KonecCertifikatu
import cz.ok3nko.pokladna.core.fronta.PasmoCertifikatu
import cz.ok3nko.pokladna.jadro.KartaProdeje
import cz.ok3nko.pokladna.jadro.NapovedaCasu
import cz.ok3nko.pokladna.jadro.PruhProdeje
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.bg_strip_text
import cz.ok3nko.pokladna.resources.block_certificate_rejected
import cz.ok3nko.pokladna.resources.block_certificate_unusable
import cz.ok3nko.pokladna.resources.block_eic
import cz.ok3nko.pokladna.resources.block_eic_extra
import cz.ok3nko.pokladna.resources.block_environment_not_allowed
import cz.ok3nko.pokladna.resources.block_note_not_recorded
import cz.ok3nko.pokladna.resources.block_note_will_try
import cz.ok3nko.pokladna.resources.block_response_unrecognized
import cz.ok3nko.pokladna.resources.block_signature_failed
import cz.ok3nko.pokladna.resources.block_signature_retry
import cz.ok3nko.pokladna.resources.block_system
import cz.ok3nko.pokladna.resources.card_db_text
import cz.ok3nko.pokladna.resources.card_db_title
import cz.ok3nko.pokladna.resources.card_device_text
import cz.ok3nko.pokladna.resources.card_device_title
import cz.ok3nko.pokladna.resources.card_environment_text
import cz.ok3nko.pokladna.resources.card_environment_title
import cz.ok3nko.pokladna.resources.card_keystore_text
import cz.ok3nko.pokladna.resources.card_keystore_title
import cz.ok3nko.pokladna.resources.card_onboarding_text
import cz.ok3nko.pokladna.resources.card_onboarding_title
import cz.ok3nko.pokladna.resources.card_tag_text
import cz.ok3nko.pokladna.resources.card_tag_title
import cz.ok3nko.pokladna.resources.card_time_text
import cz.ok3nko.pokladna.resources.card_time_title
import cz.ok3nko.pokladna.resources.cert_end_action
import cz.ok3nko.pokladna.resources.cert_end_soon
import cz.ok3nko.pokladna.resources.cert_end_unusable
import cz.ok3nko.pokladna.resources.cert_end_very_soon
import cz.ok3nko.pokladna.resources.cert_import_action
import cz.ok3nko.pokladna.resources.common_understood
import cz.ok3nko.pokladna.resources.notice_damage_repeated
import cz.ok3nko.pokladna.resources.notice_damage_unconfirmed
import cz.ok3nko.pokladna.resources.notice_db_in_phone_backup
import cz.ok3nko.pokladna.resources.notice_deferred_db
import cz.ok3nko.pokladna.resources.notice_interrupted_attempts
import cz.ok3nko.pokladna.resources.notice_migration
import cz.ok3nko.pokladna.resources.notice_tag_pending
import cz.ok3nko.pokladna.resources.notice_time_after_confirm
import cz.ok3nko.pokladna.resources.notice_trezor
import cz.ok3nko.pokladna.resources.queue_future
import cz.ok3nko.pokladna.resources.queue_over_24h
import cz.ok3nko.pokladna.resources.queue_over_48h
import cz.ok3nko.pokladna.resources.queue_over_48h_blocked
import cz.ok3nko.pokladna.resources.queue_rejected
import cz.ok3nko.pokladna.resources.repeated8_action
import cz.ok3nko.pokladna.resources.repeated8_strip
import cz.ok3nko.pokladna.resources.time_confirmed
import cz.ok3nko.pokladna.resources.time_critical
import cz.ok3nko.pokladna.resources.time_guide_android
import cz.ok3nko.pokladna.resources.time_guide_ios
import cz.ok3nko.pokladna.resources.time_hint_12h
import cz.ok3nko.pokladna.resources.time_hint_date
import cz.ok3nko.pokladna.resources.time_hint_hours
import cz.ok3nko.pokladna.resources.time_last_measurement
import cz.ok3nko.pokladna.resources.time_open_settings
import cz.ok3nko.pokladna.resources.time_warning
import cz.ok3nko.pokladna.resources.update_strip
import cz.ok3nko.pokladna.ui.components.StavovyPruh
import cz.ok3nko.pokladna.ui.components.UrovenStavu
import cz.ok3nko.pokladna.ui.formaty.datumACas
import cz.ok3nko.pokladna.ui.formaty.formatCas
import cz.ok3nko.pokladna.ui.formaty.formatDatum
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import cz.ok3nko.pokladna.zkouska.LocalZkusebni
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Pruhy nad prodejem (docs/33 kap. 2.2 řádky 7–9). Doménu nerozhoduje, jen mapuje na text a barvu. */
@Composable
internal fun ProdejPruhy(
    pruhy: List<PruhProdeje>,
    onZavriUpozorneni: (UpozorneniPriOtevreni) -> Unit,
    modifier: Modifier = Modifier,
    nastaveniCasu: NastaveniCasuUi = NastaveniCasuUi.Zadne,
    onNastavitCas: () -> Unit = {},
    onCertifikat: () -> Unit = {},
    onStavEet: () -> Unit = {},
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera / 2)) {
        pruhy.forEach { p ->
            when (p) {
                is PruhProdeje.Fronta -> PruhFronty(p, onCertifikat, onStavEet)

                PruhProdeje.Aktualizace -> StavovyPruh(
                    UrovenStavu.CHYBA,
                    stringResource(Res.string.update_strip),
                    akce = stringResource(Res.string.repeated8_action),
                    onAkce = onStavEet,
                    celyKlikaci = true,
                )

                // zkouška certifikát nemá (docs/49 kap. 4)
                is PruhProdeje.Certifikat -> if (!LocalZkusebni.current) PruhCertifikatu(p.konec, onCertifikat)

                is PruhProdeje.CasVarovani -> PruhCasuSAkci(
                    textCasu(Res.string.time_warning, p.odchylkaS, p.napoveda),
                    nastaveniCasu,
                    onNastavitCas,
                    UrovenStavu.VAROVANI,
                )

                is PruhProdeje.CasPosledniMereni -> PruhCasuSAkci(
                    textCasu(Res.string.time_last_measurement, p.odchylkaS, p.napoveda),
                    nastaveniCasu,
                    onNastavitCas,
                )

                is PruhProdeje.CasKriticke -> PruhCasuSAkci(
                    textCasu(Res.string.time_critical, p.odchylkaS, p.napoveda),
                    nastaveniCasu,
                    onNastavitCas,
                )

                PruhProdeje.CasPotvrzen ->
                    PruhCasuSAkci(stringResource(Res.string.time_confirmed), nastaveniCasu, onNastavitCas)

                is PruhProdeje.Upozorneni -> PruhUpozorneni(p.upozorneni, onZavriUpozorneni)
            }
        }
    }
}

/** Pruh času s tlačítkem „Nastavit čas“ (Android) a/nebo textovým návodem (iOS, selhání otevření). */
@Composable
private fun PruhCasuSAkci(
    text: String,
    nastaveni: NastaveniCasuUi,
    onNastavit: () -> Unit,
    uroven: UrovenStavu = UrovenStavu.CHYBA,
) {
    val navod = nastaveni.navod?.let { stringResource(textNavoduCasu(it)) }
    StavovyPruh(
        uroven,
        if (navod == null) text else "$text $navod",
        akce = if (nastaveni.tlacitko) stringResource(Res.string.time_open_settings) else null,
        onAkce = if (nastaveni.tlacitko) onNastavit else null,
    )
}

internal fun textNavoduCasu(n: NavodCasu): StringResource = when (n) {
    NavodCasu.ANDROID -> Res.string.time_guide_android
    NavodCasu.IOS -> Res.string.time_guide_ios
}

/** Blížící se konec certifikátu s akcí „Vyměnit certifikát“; Prodej i Stav EET (docs/49 kap. 2.2). */
@Composable
internal fun PruhCertifikatu(konec: KonecCertifikatu, onVymenit: () -> Unit) {
    val velmiBrzy = konec.pasmo == PasmoCertifikatu.VELMI_BRZY
    StavovyPruh(
        if (velmiBrzy) UrovenStavu.CHYBA else UrovenStavu.VAROVANI,
        if (velmiBrzy) {
            stringResource(Res.string.cert_end_very_soon, datumACas(konec.platnyDo))
        } else {
            stringResource(Res.string.cert_end_soon, formatDatum(konec.platnyDo))
        },
        akce = stringResource(Res.string.cert_end_action),
        onAkce = onVymenit,
        celyKlikaci = true,
    )
}

@Composable
private fun PruhFronty(p: PruhProdeje.Fronta, onCertifikat: () -> Unit, onStavEet: () -> Unit) {
    if (p.blokace != null) {
        val importovat = !LocalZkusebni.current &&
            (p.blokace == Blokace.CERT_NEPOUZITELNY || p.blokace == Blokace.CERTIFIKAT_ODMITNUT)
        StavovyPruh(
            UrovenStavu.CHYBA,
            textBlokaceSPoznamkou(p.blokace, p.podpisAutomatPo, p.konecCertifikatu),
            akce = if (importovat) stringResource(Res.string.cert_import_action) else null,
            onAkce = if (importovat) onCertifikat else null,
            celyKlikaci = true,
        )
    }
    if (p.odmitnute > 0) {
        StavovyPruh(UrovenStavu.CHYBA, stringResource(Res.string.queue_rejected, p.odmitnute))
    }
    if (p.po48h > 0) {
        val text = if (p.odesilaniStoji) Res.string.queue_over_48h_blocked else Res.string.queue_over_48h
        StavovyPruh(UrovenStavu.CHYBA, stringResource(text, p.po48h))
    }
    if (p.po24h > 0) {
        StavovyPruh(UrovenStavu.VAROVANI, stringResource(Res.string.queue_over_24h, p.po24h))
    }
    if (p.opakovana8 > 0) {
        val akce = !LocalZkusebni.current
        StavovyPruh(
            UrovenStavu.VAROVANI,
            stringResource(Res.string.repeated8_strip, p.opakovana8),
            akce = if (akce) stringResource(Res.string.repeated8_action) else null,
            onAkce = if (akce) onStavEet else null,
            celyKlikaci = true,
        )
    }
    if (p.vBudoucnosti > 0) {
        StavovyPruh(
            UrovenStavu.INFO,
            pluralStringResource(Res.plurals.queue_future, p.vBudoucnosti, p.vBudoucnosti),
        )
    }
}

@Composable
private fun textCasu(klic: StringResource, odchylkaS: Long?, n: NapovedaCasu): String {
    val minut = ((odchylkaS ?: 0L).let { if (it < 0) -it else it } / SEKUND_V_MINUTE).toInt()
    val zaklad = stringResource(klic, minut)
    val napoveda = when (n) {
        is NapovedaCasu.CeleHodiny ->
            if (n.hodiny == HODIN_AM_PM) {
                stringResource(Res.string.time_hint_12h)
            } else {
                stringResource(Res.string.time_hint_hours, n.hodiny)
            }

        NapovedaCasu.ZkontrolujteDatum -> stringResource(Res.string.time_hint_date)

        NapovedaCasu.Zadna -> null
    }
    return if (napoveda == null) zaklad else "$zaklad $napoveda"
}

@Composable
@Suppress("CyclomaticComplexMethod") // vyčerpávající mapování upozornění na pruhy
private fun PruhUpozorneni(u: UpozorneniPriOtevreni, onZavri: (UpozorneniPriOtevreni) -> Unit) {
    val jednorazove = !u.trvale
    val akce = if (jednorazove) stringResource(Res.string.common_understood) else null
    val onAkce = if (jednorazove) ({ onZavri(u) }) else null
    when (u) {
        is UpozorneniPriOtevreni.OdlozeneDb ->
            // zkouška: odložená DB nemůže obsahovat neodeslané tržby, pruh by tvrdil nepravdu (docs/45 kap. 3.3)
            if (!LocalZkusebni.current) StavovyPruh(UrovenStavu.CHYBA, stringResource(Res.string.notice_deferred_db))

        is UpozorneniPriOtevreni.PoskozeniNepotvrzeno -> StavovyPruh(
            if (u.opakovane) UrovenStavu.CHYBA else UrovenStavu.VAROVANI,
            stringResource(
                if (u.opakovane) Res.string.notice_damage_repeated else Res.string.notice_damage_unconfirmed,
            ),
            akce = akce,
            onAkce = onAkce,
        )

        is UpozorneniPriOtevreni.PrerusenePokusy -> StavovyPruh(
            UrovenStavu.INFO,
            pluralStringResource(Res.plurals.notice_interrupted_attempts, u.pocet, u.pocet),
            akce = akce,
            onAkce = onAkce,
        )

        is UpozorneniPriOtevreni.Migrace -> StavovyPruh(
            UrovenStavu.INFO,
            stringResource(Res.string.notice_migration),
            akce = akce,
            onAkce = onAkce,
        )

        UpozorneniPriOtevreni.OdchylkaPoPotvrzeniCasu ->
            StavovyPruh(UrovenStavu.CHYBA, stringResource(Res.string.notice_time_after_confirm))

        UpozorneniPriOtevreni.DbVZalozeTelefonu ->
            StavovyPruh(UrovenStavu.CHYBA, stringResource(Res.string.notice_db_in_phone_backup))

        // karty „Nedokončená QR“ a „Propadlá QR“ s akcemi vykresluje `QrKarty` (docs/36 kap. 5.4)
        // `ZaplacenaQrPoObnove`: kartu doplní Z3c (feat/ui-obnova), zde jen kompilační větev
        is UpozorneniPriOtevreni.NedokoncenaQr,
        is UpozorneniPriOtevreni.PropadlaQrPoRestartu,
        is UpozorneniPriOtevreni.ZaplacenaQrPoObnove,
        -> Unit

        is UpozorneniPriOtevreni.TrezorNedostupny ->
            StavovyPruh(UrovenStavu.VAROVANI, stringResource(Res.string.notice_trezor))

        is UpozorneniPriOtevreni.ZnackaNezapsana ->
            StavovyPruh(UrovenStavu.VAROVANI, stringResource(Res.string.notice_tag_pending))
    }
}

/**
 * Text blokace + věta, co se stane s novou tržbou (docs/33 kap. 2.5: první pokus se vynechá u 3 blokací). [konec]
 * předává jen Prodej a Stav EET: prošlý certifikát má vlastní celý text (docs/49 kap. 5); jinde obecný.
 */
@Composable
internal fun textBlokaceSPoznamkou(
    b: Blokace,
    podpisAutomatPo: Long? = null,
    konec: KonecCertifikatu? = null,
): String {
    if (b == Blokace.CERT_NEPOUZITELNY && konec?.pasmo == PasmoCertifikatu.NEPOUZITELNY) {
        return stringResource(Res.string.cert_end_unusable, datumACas(konec.platnyDo))
    }
    val retry = if (b == Blokace.PODPIS && podpisAutomatPo != null) {
        " " + stringResource(Res.string.block_signature_retry, formatCas(podpisAutomatPo))
    } else {
        ""
    }
    val zaklad = textBlokace(b) + retry
    val poznamka = when (b) {
        Blokace.PROSTREDI_NEPOVOLENO, Blokace.CERT_NEPOUZITELNY, Blokace.PODPIS ->
            stringResource(Res.string.block_note_not_recorded)

        Blokace.EIC -> stringResource(Res.string.block_note_will_try) + " " + stringResource(Res.string.block_eic_extra)

        Blokace.CERTIFIKAT_ODMITNUT, Blokace.ODPOVED_PROSTREDI, Blokace.SYSTEMOVA ->
            stringResource(Res.string.block_note_will_try)
    }
    return "$zaklad $poznamka"
}

/** Věta o blokaci fronty (bez poznámky o nové tržbě); text FS jen prostý, zkrácený. */
@Composable
internal fun textBlokace(b: Blokace): String = stringResource(
    when (b) {
        Blokace.PROSTREDI_NEPOVOLENO -> Res.string.block_environment_not_allowed
        Blokace.CERT_NEPOUZITELNY -> Res.string.block_certificate_unusable
        Blokace.PODPIS -> Res.string.block_signature_failed
        Blokace.CERTIFIKAT_ODMITNUT -> Res.string.block_certificate_rejected
        Blokace.ODPOVED_PROSTREDI -> Res.string.block_response_unrecognized
        Blokace.SYSTEMOVA -> Res.string.block_system
        Blokace.EIC -> Res.string.block_eic
    },
)

/** Klíče textu karty připravenosti: dvojice (titulek, text). */
internal fun textyKarty(k: KartaProdeje): Pair<StringResource, StringResource> = when (k) {
    KartaProdeje.DB_NEDOSTUPNA -> Res.string.card_db_title to Res.string.card_db_text
    KartaProdeje.ZARIZENI_CEKA -> Res.string.card_device_title to Res.string.card_device_text
    KartaProdeje.TREZOR -> Res.string.card_keystore_title to Res.string.card_keystore_text
    KartaProdeje.ZNACKA -> Res.string.card_tag_title to Res.string.card_tag_text
    KartaProdeje.ONBOARDING -> Res.string.card_onboarding_title to Res.string.card_onboarding_text
    KartaProdeje.CAS_BLOKUJE -> Res.string.card_time_title to Res.string.card_time_text
    KartaProdeje.PROSTREDI_NEPOVOLENO -> Res.string.card_environment_title to Res.string.card_environment_text
}

private const val SEKUND_V_MINUTE = 60L
private const val HODIN_AM_PM = 12

/** Pruh „Na pozadí se tržby neodesílají“ (iPhone, docs/52 kap. 4.6, Q8 A); v Prodeji je pod pruhy EET. */
@Composable
internal fun PruhPozadi() {
    StavovyPruh(UrovenStavu.VAROVANI, stringResource(Res.string.bg_strip_text))
}
