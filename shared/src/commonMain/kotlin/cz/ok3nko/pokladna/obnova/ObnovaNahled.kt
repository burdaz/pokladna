package cz.ok3nko.pokladna.obnova

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.restore_err_check
import cz.ok3nko.pokladna.resources.restore_err_during
import cz.ok3nko.pokladna.resources.restore_err_environment
import cz.ok3nko.pokladna.resources.restore_err_file_big
import cz.ok3nko.pokladna.resources.restore_err_flag
import cz.ok3nko.pokladna.resources.restore_err_format
import cz.ok3nko.pokladna.resources.restore_err_generic
import cz.ok3nko.pokladna.resources.restore_err_newer
import cz.ok3nko.pokladna.resources.restore_err_no_cash_register
import cz.ok3nko.pokladna.resources.restore_err_not_empty
import cz.ok3nko.pokladna.resources.restore_err_not_opened
import cz.ok3nko.pokladna.resources.restore_err_read
import cz.ok3nko.pokladna.resources.restore_err_space
import cz.ok3nko.pokladna.resources.restore_err_timeout
import cz.ok3nko.pokladna.resources.restore_err_too_big
import cz.ok3nko.pokladna.resources.restore_err_unsupported
import cz.ok3nko.pokladna.resources.restore_preview_address
import cz.ok3nko.pokladna.resources.restore_preview_created
import cz.ok3nko.pokladna.resources.restore_preview_eic
import cz.ok3nko.pokladna.resources.restore_preview_env_playground
import cz.ok3nko.pokladna.resources.restore_preview_env_production
import cz.ok3nko.pokladna.resources.restore_preview_from
import cz.ok3nko.pokladna.resources.restore_preview_iban
import cz.ok3nko.pokladna.resources.restore_preview_ico
import cz.ok3nko.pokladna.resources.restore_preview_last_sale
import cz.ok3nko.pokladna.resources.restore_preview_no_cash_register
import cz.ok3nko.pokladna.resources.restore_preview_no_iban
import cz.ok3nko.pokladna.resources.restore_preview_qr
import cz.ok3nko.pokladna.resources.restore_preview_qr_amount
import cz.ok3nko.pokladna.resources.restore_preview_replace
import cz.ok3nko.pokladna.resources.restore_preview_replace_body
import cz.ok3nko.pokladna.resources.restore_preview_sales
import cz.ok3nko.pokladna.resources.restore_preview_seller
import cz.ok3nko.pokladna.resources.restore_preview_unit
import cz.ok3nko.pokladna.resources.restore_preview_waiting
import cz.ok3nko.pokladna.resources.restore_preview_waiting_period
import cz.ok3nko.pokladna.resources.restore_preview_waiting_sums
import cz.ok3nko.pokladna.resources.restore_sending_note
import cz.ok3nko.pokladna.ui.formaty.formatDatum
import cz.ok3nko.pokladna.ui.formaty.formatKc
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Co je v záloze (docs/43 kap. 2.8): údaje prodejce a pokladny včetně celého IBAN a EIČ, počty a otevřená QR. */
@Composable
internal fun NahledZalohy(n: NahledUi) {
    val styl = MaterialTheme.typography.bodyLarge
    Text(
        stringResource(Res.string.restore_preview_from),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
    )
    Text(stringResource(Res.string.restore_preview_created, datumACas(n.vytvoreno), stari(n.stariS)), style = styl)
    Text(
        stringResource(
            if (jeProdukce(n.prostredi)) {
                Res.string.restore_preview_env_production
            } else {
                Res.string.restore_preview_env_playground
            },
        ),
        style = styl,
    )
    n.prodejce?.let { p ->
        Text(stringResource(Res.string.restore_preview_seller, p.jmeno), style = styl)
        p.ico?.let { Text(stringResource(Res.string.restore_preview_ico, it), style = styl) }
        Text(stringResource(Res.string.restore_preview_address, p.adresa), style = styl)
        val iban = p.iban
        if (iban == null) {
            Text(stringResource(Res.string.restore_preview_no_iban), style = styl)
        } else {
            val popisek = stringResource(Res.string.restore_preview_iban)
            // celý IBAN po čtyřech znacích a tučně: obsluha ho opisuje a kontroluje
            Text(
                text = buildAnnotatedString {
                    append(popisek)
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(ibanPoCtyrech(iban)) }
                },
                style = styl,
            )
        }
    }
    val pokladna = n.pokladna
    if (pokladna == null) {
        Text(stringResource(Res.string.restore_preview_no_cash_register), style = styl)
    } else {
        Text(stringResource(Res.string.restore_preview_eic, pokladna.eic), style = styl)
        Text(stringResource(Res.string.restore_preview_unit, pokladna.idJednotky, pokladna.idPokl), style = styl)
    }
    Pocty(n)
}

@Composable
private fun Pocty(n: NahledUi) {
    val styl = MaterialTheme.typography.bodyLarge
    Text(stringResource(Res.string.restore_preview_sales, n.pocetTrzeb), style = styl)
    val cislo = n.posledniCislo
    val cas = n.posledniCas
    if (cislo != null && cas != null) {
        Text(stringResource(Res.string.restore_preview_last_sale, cislo, datumACas(cas)), style = styl)
    }
    Text(stringResource(Res.string.restore_preview_waiting, n.ceka, n.odmitnuto), style = styl)
    n.cekajici?.let { c ->
        Text(
            stringResource(Res.string.restore_preview_waiting_sums, formatKc(c.kladne), formatKc(c.zaporne)),
            style = styl,
        )
        Text(stringResource(Res.string.restore_preview_waiting_period, obdobi(c.od, c.doo)), style = styl)
    }
    n.qr?.let { qr ->
        val castka = qr.castkaQr
        Text(
            text = if (castka != null) {
                stringResource(Res.string.restore_preview_qr_amount, qr.poradCis, formatKc(castka))
            } else {
                stringResource(Res.string.restore_preview_qr, qr.poradCis)
            },
            style = styl,
        )
    }
}

/** „3. 1. 2027“, u různých dnů „30. 12. 2026 – 2. 1. 2027“ (pražský čas). */
internal fun obdobi(od: Long, doo: Long): String {
    val prvni = formatDatum(od)
    val posledni = formatDatum(doo)
    return if (prvni == posledni) prvni else "$prvni – $posledni"
}

/** IBAN bez mezer a velkými písmeny, aby šlo porovnat dva zápisy téhož účtu. */
internal fun normalizujIban(iban: String): String = iban.filterNot { it.isWhitespace() }.uppercase()

/** Jde o týž účet (shoda po normalizaci)? */
internal fun stejnyUcet(a: String, b: String): Boolean = normalizujIban(a) == normalizujIban(b)

/** Jsou oba IBAN neprázdné a různé? Jen pak se ukáže varování „Číslo účtu se změní“. */
internal fun jeZmenaUctu(soucasny: String, ze: String): Boolean =
    soucasny.isNotBlank() && ze.isNotBlank() && !stejnyUcet(soucasny, ze)

/** Telefon účet má, záloha ne: obnovou se odstraní. */
internal fun jeZtrataUctu(soucasny: String?, ze: String?): Boolean = !soucasny.isNullOrBlank() && ze.isNullOrBlank()

private const val SKUPINA_IBAN = 4

/** `CZ6508000000192000145399` → `CZ65 0800 0000 1920 0014 5399` (po čtyřech znacích). */
internal fun ibanPoCtyrech(iban: String): String = normalizujIban(iban).chunked(SKUPINA_IBAN).joinToString(" ")

/** Co se v tomto telefonu nahradí (kap. 2.8). */
@Composable
internal fun Zmeny(n: NahledUi) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(PokladnaTheme.rozmery.okraj),
            verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera),
        ) {
            Text(
                stringResource(Res.string.restore_preview_replace),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                stringResource(
                    Res.string.restore_preview_replace_body,
                    n.pocetPredvoleb,
                    n.pocetNastaveni,
                    n.pocetCertifikatu,
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(stringResource(Res.string.restore_sending_note), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Text chyby podle druhu (docs/43 kap. 2.8 a 4); bez cest, názvů souborů a výjimek. */
@Suppress("CyclomaticComplexMethod") // jedna větev na každý druh chyby
internal fun textChyby(druh: DruhChybyObnovy): StringResource = when (druh) {
    DruhChybyObnovy.SOUBOR_NEPRECTEN -> Res.string.restore_err_read
    DruhChybyObnovy.SOUBOR_PRILIS_VELKY -> Res.string.restore_err_file_big
    DruhChybyObnovy.MALO_MISTA -> Res.string.restore_err_space
    DruhChybyObnovy.PRILIS_VELKA -> Res.string.restore_err_too_big
    DruhChybyObnovy.NEPLATNY_FORMAT -> Res.string.restore_err_format
    DruhChybyObnovy.NOVEJSI_VERZE -> Res.string.restore_err_newer
    DruhChybyObnovy.JINE_PROSTREDI -> Res.string.restore_err_environment
    DruhChybyObnovy.KONTROLA_SELHALA -> Res.string.restore_err_check
    DruhChybyObnovy.BEZ_POKLADNY -> Res.string.restore_err_no_cash_register
    DruhChybyObnovy.EVIDENCE_NENI_PRAZDNA -> Res.string.restore_err_not_empty
    DruhChybyObnovy.PRIZNAK_POSKOZENI -> Res.string.restore_err_flag
    DruhChybyObnovy.CASOVY_LIMIT -> Res.string.restore_err_timeout
    DruhChybyObnovy.NEPODPOROVANO -> Res.string.restore_err_unsupported
    DruhChybyObnovy.CHYBA -> Res.string.restore_err_generic
    DruhChybyObnovy.CHYBA_PRI_OBNOVE -> Res.string.restore_err_during
    DruhChybyObnovy.EVIDENCE_NEOTEVRENA -> Res.string.restore_err_not_opened
}

/** Argumenty textu chyby: jen počet MB u [DruhChybyObnovy.MALO_MISTA]. */
internal fun argumentyChyby(chyba: ChybaObnovy): Array<Any> =
    if (chyba.druh == DruhChybyObnovy.MALO_MISTA) arrayOf<Any>(chyba.chybiMb) else emptyArray()
