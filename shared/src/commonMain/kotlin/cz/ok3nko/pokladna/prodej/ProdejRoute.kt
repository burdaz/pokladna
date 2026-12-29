package cz.ok3nko.pokladna.prodej

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.ok3nko.pokladna.cas.AkceCasu
import cz.ok3nko.pokladna.cas.platformniKontext
import cz.ok3nko.pokladna.certifikat.KlicCertifikatuViewModel
import cz.ok3nko.pokladna.certifikat.PruhKlicCertifikatu
import cz.ok3nko.pokladna.export.PripominkaExportuPruh
import cz.ok3nko.pokladna.export.exportDatDostupny
import cz.ok3nko.pokladna.export.pripominkaNabizena
import cz.ok3nko.pokladna.export.pripominkaNerusi
import cz.ok3nko.pokladna.obnova.ZaplaceneQrKarty
import cz.ok3nko.pokladna.prostredi.SestaveniInfo
import cz.ok3nko.pokladna.zkouska.LocalZkusebni
import cz.ok3nko.pokladna.zkouska.rememberBranaProdeje
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

/** Napojení Prodeje na ViewModel; navigace přichází lambdami z NavHostu. */
@Suppress("LongMethod") // jen předání lambd navigace a akcí ViewModelu do `ProdejAkce`
@Composable
fun ProdejRoute(
    onPotvrzeni: (Long) -> Unit,
    onStavEet: () -> Unit,
    onNastaveni: () -> Unit,
    onOnboarding: () -> Unit,
    onPredvolby: () -> Unit,
    onQr: (String) -> Unit,
    onNastaveniProdejce: () -> Unit,
    onHistorie: () -> Unit,
    onUzaverka: () -> Unit,
    onExport: () -> Unit,
    onDetailPosledni: (Long) -> Unit,
    onImportovatCertifikat: () -> Unit,
    onExportRoku: (rok: Int) -> Unit,
    viewModel: ProdejViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val test = koinInject<SestaveniInfo>().jeTest
    // při návratu do popředí se přepočítají hodiny (docs/33 kap. 2.2)
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.priNavratuDoPopredi() }
    // návrat gestem uprostřed přechodu na QR obrazovku nepřinese ON_START, jen ON_RESUME
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.prodejZobrazen() }
    // jednorázová událost (přechod Probiha → Hotovo), ne stav: Potvrzení se po návratu znovu neotevře
    LaunchedEffect(viewModel) { viewModel.otevreniPotvrzeni.collect { onPotvrzeni(it) } }
    // jednorázová událost: QR obrazovka po rezervaci nebo „Dokončit“
    LaunchedEffect(viewModel) { viewModel.otevreniQr.collect { onQr(it) } }
    val kontext = platformniKontext()
    val zkusebni = LocalZkusebni.current
    // zkouška: připomínka před prvním prodejem dne (docs/45 kap. 3.4); jinde jen volá
    val brana = rememberBranaProdeje()
    val akce = remember(viewModel, kontext, brana) {
        ProdejAkce(
            onCislice = viewModel::cislice,
            onDveNuly = viewModel::dveNuly,
            onSmazPosledni = viewModel::smazPosledni,
            onSmazVse = viewModel::smazVse,
            onPredvolba = viewModel::pridejPredvolbu,
            onOdeberJednotku = viewModel::odeberJednotku,
            onHotove = { brana.pust(viewModel::hotove) },
            onZavritHotove = viewModel::zavriHotove,
            onPrijato = viewModel::nastavPrijato,
            onPotvrditHotove = viewModel::potvrditHotove,
            onOverZnovu = viewModel::overZnovu,
            onZahodChybu = viewModel::zahodChybu,
            onZavriUpozorneni = viewModel::zavriUpozorneni,
            onStavEet = onStavEet,
            onNastaveni = onNastaveni,
            onPosledni = onPotvrzeni,
            onDetailPosledni = onDetailPosledni,
            onHistorie = onHistorie,
            onUzaverka = onUzaverka,
            onExport = onExport,
            onCertifikat = onImportovatCertifikat,
            onOnboarding = onOnboarding,
            onNastavitCas = { viewModel.nastavitCas(kontext) },
            onZkusZnacku = viewModel::zkusZapsatZnacku,
            onDalsiPredvolby = viewModel::otevriPredvolby,
            onZavritPredvolby = viewModel::zavriPredvolby,
            onPridatPredvolby = onPredvolby,
            qr = ProdejQrAkce(
                onQr = { brana.pust(viewModel::qr) },
                onQrSCasti = { hotove -> brana.pust { viewModel.qr(hotove) } },
                onZavriHlasku = viewModel::zavriHlaskuQr,
                onNastaveniProdejce = onNastaveniProdejce,
                onDokoncit = { cislo -> brana.pust { viewModel.dokonciQr(cislo) } },
                onZrusit = viewModel::zeptejSeNaZruseniQr,
                onPotvrditZruseni = viewModel::zrusQr,
                onZavritZruseni = viewModel::zavriZruseniQr,
                onPropadlaPrisla = viewModel::zeptejSeNaPropadlou,
                onPotvrditPropadlou = viewModel::zaevidujPropadlou,
                onZavritPropadlou = viewModel::zavriPropadlou,
                onPropadlaNeprisla = viewModel::zeptejSeNaNeprislou,
                onPotvrditNeprislou = viewModel::potvrdNeprislou,
                onZavritNeprislou = viewModel::zavriNeprislou,
                onProdatZaHotove = viewModel::prodatZaHotove,
                onProdatPropadlouZaHotove = viewModel::prodatPropadlouZaHotove,
                onZavritPripominku = viewModel::zavriPripominku,
            ),
            cas = AkceCasu(
                onNastavitCas = { viewModel.nastavitCas(kontext) },
                onHodinySpravne = viewModel::hodinySpravne,
                onVstup = viewModel::zmenVstupCasu,
                onPotvrdit = viewModel::potvrdCas,
                onZavrit = viewModel::zavriDialogCasu,
            ),
        )
    }
    ProdejObsah(
        uiState = uiState,
        test = test,
        akce = akce,
        zaplaceneQr = {
            // trvalý pruh o chybějícím klíči certifikátu (prodej neblokuje) a karty QR zaplacených před obnovou
            // zkouška: certifikát ani obnova v ní nejsou, pruh by jinak hlásil chybějící certifikát (docs/45 kap. 3.7)
            if (!zkusebni) {
                PruhKlicCertifikatu(onImportovatCertifikat)
                ZaplaceneQrKarty()
            }
        },
        pripominka = {
            // zkouška nemá ostré tržby a iOS zatím export neumí: připomínka se ani neskládá
            if (pripominkaNabizena(zkusebni, exportDatDostupny())) {
                val klic by koinViewModel<KlicCertifikatuViewModel>().pruh.collectAsStateWithLifecycle()
                PripominkaExportuPruh(
                    zobrazit = pripominkaNerusi(uiState, klic),
                    onExport = onExportRoku,
                    onStavEet = onStavEet,
                )
            }
        },
    )
}
