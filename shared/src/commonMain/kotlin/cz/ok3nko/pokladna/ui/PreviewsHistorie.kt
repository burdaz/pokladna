@file:Suppress("TooManyFunctions", "MagicNumber") // sada @Preview Historie a Detailu (světlý/tmavý režim, velké písmo)

package cz.ok3nko.pokladna.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.fronta.Lhuta
import cz.ok3nko.pokladna.core.fronta.StavEetTrzby
import cz.ok3nko.pokladna.core.historie.DetailTrzby
import cz.ok3nko.pokladna.core.historie.PokusDetailu
import cz.ok3nko.pokladna.core.historie.PolozkaDetailu
import cz.ok3nko.pokladna.core.historie.RadekHistorie
import cz.ok3nko.pokladna.core.historie.ZpusobPlatby
import cz.ok3nko.pokladna.core.model.DuvodBezVazby
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.core.model.StavEet
import cz.ok3nko.pokladna.core.model.StavPokusu
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.TypTrzby
import cz.ok3nko.pokladna.historie.ChipHistorie
import cz.ok3nko.pokladna.historie.ChybaHistorie
import cz.ok3nko.pokladna.historie.DetailAkce
import cz.ok3nko.pokladna.historie.DetailObsah
import cz.ok3nko.pokladna.historie.DetailUiState
import cz.ok3nko.pokladna.historie.HistorieAkce
import cz.ok3nko.pokladna.historie.HistorieObsah
import cz.ok3nko.pokladna.historie.HistorieUiState
import cz.ok3nko.pokladna.historie.ZpravaHistorie
import cz.ok3nko.pokladna.ui.components.PlaygroundPruh
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme

private const val T0 = 1_797_341_520L // 15. 12. 2026

private fun radek(
    id: Long,
    celkem: Long,
    stav: StavEet,
    typ: TypTrzby = TypTrzby.PRODEJ,
    zpusob: ZpusobPlatby = ZpusobPlatby.HOTOVE,
    lhuta: Lhuta? = null,
    vBudoucnosti: Boolean = false,
) = RadekHistorie(
    id = TrzbaId(id),
    poradCis = "26100001" + id.toString().padStart(2, '0'),
    cas = T0 - id * 1_200,
    celkem = Halere(if (typ == TypTrzby.STORNO) -celkem else celkem),
    typ = typ,
    hotove = Halere(celkem),
    bezhotovostne = Halere(0),
    zpusob = zpusob,
    stavEet = stav,
    bezVazby = false,
    lhuta = lhuta,
    vBudoucnosti = vBudoucnosti,
)

private val RADKY = listOf(
    radek(24, 3_000, StavEet.CEKA, lhuta = Lhuta.VAROVANI_24H, vBudoucnosti = true),
    radek(23, 25_000, StavEet.POTVRZENA, zpusob = ZpusobPlatby.KOMBINOVANA),
    radek(22, 8_000, StavEet.POTVRZENA, typ = TypTrzby.STORNO),
    radek(21, 5_000, StavEet.ODMITNUTA, lhuta = Lhuta.OK),
    radek(20, 18_000, StavEet.CEKA),
    radek(19, 4_500, StavEet.CEKA, lhuta = Lhuta.VAROVANI_24H),
    radek(18, 12_000, StavEet.CEKA, lhuta = Lhuta.KRITICKE_48H),
)

@Composable
private fun Obal(tmave: Boolean = false, pismo: Float = 1f, obsah: @Composable () -> Unit) {
    PokladnaTheme(darkTheme = tmave) {
        CompositionLocalProvider(LocalDensity provides Density(2.75f, pismo)) {
            Column {
                PlaygroundPruh()
                obsah()
            }
        }
    }
}

private fun seznam(chip: ChipHistorie = ChipHistorie.VSE, radky: List<RadekHistorie> = RADKY, odmitnute: Int = 1) =
    HistorieUiState(chip = chip, radky = radky, nacitani = false, odmitnute = odmitnute, maDalsi = true, test = true)

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun HistorieSeznamPreview() = Obal { HistorieObsah(seznam(), HistorieAkce.Zadne) }

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun HistorieSeznamTmavyPreview() = Obal(tmave = true) { HistorieObsah(seznam(), HistorieAkce.Zadne) }

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun HistorieSeznamVelkePismoPreview() = Obal(pismo = 1.3f) {
    HistorieObsah(seznam(ChipHistorie.ODMITNUTO, RADKY.filter { it.stavEet == StavEet.ODMITNUTA }), HistorieAkce.Zadne)
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun HistoriePrazdnaPreview() = Obal {
    HistorieObsah(seznam(radky = emptyList(), odmitnute = 0), HistorieAkce.Zadne)
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun HistorieChybaPreview() = Obal {
    HistorieObsah(
        HistorieUiState(nacitani = false, chyba = ChybaHistorie.CHYBA),
        HistorieAkce.Zadne,
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun HistorieDialogVsePreview() = Obal(pismo = 1.3f) {
    HistorieObsah(seznam(odmitnute = 3).copy(dialogVse = true), HistorieAkce.Zadne)
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun HistorieZpravaPreview() = Obal {
    HistorieObsah(seznam(odmitnute = 0).copy(zprava = ZpravaHistorie.VseZarazeno(3)), HistorieAkce.Zadne)
}

/** Nejdelší částka a nejdelší stav: s velkým písmem se části řádku skládají pod sebe, slovo ani číslo se neláme. */
@Preview(widthDp = 360, heightDp = 640)
@Composable
private fun HistorieNejdelsiPreview() = Obal { HistorieObsah(nejdelsi(), HistorieAkce.Zadne) }

@Preview(widthDp = 360, heightDp = 640)
@Composable
private fun HistorieNejdelsiVelkePismoPreview() = Obal(pismo = 1.3f) {
    HistorieObsah(nejdelsi(), HistorieAkce.Zadne)
}

@Preview(widthDp = 360, heightDp = 640)
@Composable
private fun HistorieNejdelsiNejvetsiPismoPreview() = Obal(pismo = 2f) {
    HistorieObsah(nejdelsi(), HistorieAkce.Zadne)
}

private fun nejdelsi() = seznam(
    radky = listOf(
        radek(31, 9_999_999_999, StavEet.CEKA, typ = TypTrzby.STORNO, vBudoucnosti = true),
        radek(30, 9_999_999_999, StavEet.CEKA, lhuta = Lhuta.KRITICKE_48H),
    ) + RADKY,
)

private fun pokus(id: Long, cas: Long, tx: String, zprava: String?) = PokusDetailu(
    id = id,
    datOdesl = cas,
    ukonceno = cas + 2,
    stav = StavPokusu.ODMITNUTO,
    duvod = null,
    kod = 7,
    prvniZaslani = id == 1L,
    spoustec = if (id == 1L) Spoustec.PRODEJ else Spoustec.RUCNE,
    transactionId = tx,
    zpravaFs = zprava,
    varovani = emptyList(),
)

private fun detailOdmitnuty(): DetailTrzby {
    val odmitnuta = StavEetTrzby.Odmitnuta(7, null, Lhuta.VAROVANI_24H)
    return DetailTrzby(
        radek = radek(21, 5_000, StavEet.ODMITNUTA, lhuta = Lhuta.VAROVANI_24H),
        prostredi = EetEnvironment.PLAYGROUND,
        polozky = emptyList(),
        zbytekKStornu = Halere(5_000),
        storna = emptyList(),
        puvodni = null,
        duvodBezVazby = null,
        puvodniPoradCis = null,
        stavEet = odmitnuta,
        pokusy = listOf(
            pokus(2, T0 - 100, "tx-8f3a", "Chybné údaje"),
            pokus(1, T0 - 3_000, "tx-77b0", null),
        ),
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun DetailOdmitnutaPreview() = Obal {
    val d = detailOdmitnuty()
    DetailObsah(
        DetailUiState(nacitani = false, detail = d, eet = d.stavEet, transactionId = "tx-8f3a", test = true),
        DetailAkce.Zadne,
        sdiletLog = {},
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun DetailOdmitnutaTmavyVelkePismoPreview() = Obal(tmave = true, pismo = 1.3f) {
    val d = detailOdmitnuty()
    DetailObsah(
        DetailUiState(
            nacitani = false,
            detail = d,
            eet = d.stavEet,
            test = true,
        ),
        DetailAkce.Zadne,
        sdiletLog = {
        },
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun DetailZnovuDialogPreview() = Obal {
    val d = detailOdmitnuty()
    DetailObsah(
        DetailUiState(nacitani = false, detail = d, eet = d.stavEet, dialogZnovu = true),
        DetailAkce.Zadne,
        sdiletLog = {},
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun DetailProdejPotvrzenyPreview() = Obal {
    val r = radek(23, 25_000, StavEet.POTVRZENA, zpusob = ZpusobPlatby.KOMBINOVANA)
        .copy(hotove = Halere(10_000), bezhotovostne = Halere(15_000))
    val eet = StavEetTrzby.Potvrzena("a1b2c3d4-e5f6", T0, emptyList())
    val d = DetailTrzby(
        radek = r,
        prostredi = EetEnvironment.PRODUKCE,
        polozky = listOf(
            PolozkaDetailu("Med květový 500 g", 2_000, Halere(18_000), Halere(36_000)),
            PolozkaDetailu("Propolis", 500, Halere(25_000), Halere(12_500)),
        ),
        zbytekKStornu = Halere(25_000),
        storna = listOf(radek(22, 8_000, StavEet.POTVRZENA, typ = TypTrzby.STORNO)),
        puvodni = null,
        duvodBezVazby = null,
        puvodniPoradCis = null,
        stavEet = eet,
        pokusy = emptyList(),
    )
    DetailObsah(DetailUiState(nacitani = false, detail = d, eet = eet), DetailAkce.Zadne, sdiletLog = {})
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun DetailStornoCekaPreview() = Obal(tmave = true) {
    val r = radek(22, 8_000, StavEet.CEKA, typ = TypTrzby.STORNO, lhuta = Lhuta.OK)
    val eet = StavEetTrzby.Ceka(1, StavPokusu.DOCASNA_CHYBA, null, null, false, T0 + 300, Lhuta.OK, false)
    val d = DetailTrzby(
        radek = r,
        prostredi = EetEnvironment.PLAYGROUND,
        polozky = emptyList(),
        zbytekKStornu = null,
        storna = emptyList(),
        puvodni = radek(23, 25_000, StavEet.POTVRZENA),
        duvodBezVazby = DuvodBezVazby.JINE_ZARIZENI,
        puvodniPoradCis = null,
        stavEet = eet,
        pokusy = emptyList(),
    )
    DetailObsah(DetailUiState(nacitani = false, detail = d, eet = eet, test = true), DetailAkce.Zadne, sdiletLog = {})
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun DetailChybaPreview() = Obal {
    DetailObsah(DetailUiState(nacitani = false, chyba = ChybaHistorie.CHYBA), DetailAkce.Zadne)
}
