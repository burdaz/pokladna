@file:OptIn(ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.core

import app.cash.sqldelight.db.SqlDriver
import co.touchlab.kermit.Logger
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.cas.HlidaniCasuZaklad
import cz.ok3nko.pokladna.core.cas.StavCasu
import cz.ok3nko.pokladna.core.db.BranaDb
import cz.ok3nko.pokladna.core.db.DbZavrenaException
import cz.ok3nko.pokladna.core.db.DuvodPoskozeni
import cz.ok3nko.pokladna.core.db.HakyOtevreni
import cz.ok3nko.pokladna.core.db.KontrolaIntegrity
import cz.ok3nko.pokladna.core.db.NazevSouboru
import cz.ok3nko.pokladna.core.db.Odkladani
import cz.ok3nko.pokladna.core.db.OtevrenaRezervace
import cz.ok3nko.pokladna.core.db.OtevreniDb
import cz.ok3nko.pokladna.core.db.PokladnaDb
import cz.ok3nko.pokladna.core.db.PripravaObnovy
import cz.ok3nko.pokladna.core.db.RegistrDb
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.db.SnimekZalohy
import cz.ok3nko.pokladna.core.db.SouborDb
import cz.ok3nko.pokladna.core.db.TABULKY_FRONTY
import cz.ok3nko.pokladna.core.db.ZapisDb
import cz.ok3nko.pokladna.core.db.ZaviracDriveru
import cz.ok3nko.pokladna.core.db.Zaznam
import cz.ok3nko.pokladna.core.db.existujiOdlozene
import cz.ok3nko.pokladna.core.db.obsluhaVyjimek
import cz.ok3nko.pokladna.core.db.pocetOdlozenych
import cz.ok3nko.pokladna.core.db.zmenyTabulek
import cz.ok3nko.pokladna.core.db.zmenyTabulekSPocatkem
import cz.ok3nko.pokladna.core.export.Export
import cz.ok3nko.pokladna.core.export.ExportDb
import cz.ok3nko.pokladna.core.fronta.EetFronta
import cz.ok3nko.pokladna.core.fronta.FrontaEet
import cz.ok3nko.pokladna.core.fronta.NastaveniFronty
import cz.ok3nko.pokladna.core.fronta.PolitikaProstredi
import cz.ok3nko.pokladna.core.fronta.ZdrojOvereniPodpisu
import cz.ok3nko.pokladna.core.historie.Historie
import cz.ok3nko.pokladna.core.historie.HistorieDb
import cz.ok3nko.pokladna.core.konfigurace.PoAktivaciCertifikatu
import cz.ok3nko.pokladna.core.konfigurace.SpravaCertifikatu
import cz.ok3nko.pokladna.core.konfigurace.SpravaCertifikatuImpl
import cz.ok3nko.pokladna.core.konfigurace.StavKlice
import cz.ok3nko.pokladna.core.konfigurace.ZmenaCertifikatu
import cz.ok3nko.pokladna.core.log.Tagy
import cz.ok3nko.pokladna.core.mazani.RocniMazani
import cz.ok3nko.pokladna.core.mazani.RocniMazaniDb
import cz.ok3nko.pokladna.core.model.Pokladna
import cz.ok3nko.pokladna.core.model.TypUdalosti
import cz.ok3nko.pokladna.core.nastaveni.NastaveniPokladny
import cz.ok3nko.pokladna.core.nastaveni.NastaveniPokladnyDb
import cz.ok3nko.pokladna.core.overeni.OvereniSpojeni
import cz.ok3nko.pokladna.core.overeni.overeniSpojeniPro
import cz.ok3nko.pokladna.core.platform.BezpecnyTrezor
import cz.ok3nko.pokladna.core.platform.ERR_SEC_INTERACTION_NOT_ALLOWED
import cz.ok3nko.pokladna.core.platform.Hodiny
import cz.ok3nko.pokladna.core.platform.KOD_TREZOR_VADNY
import cz.ok3nko.pokladna.core.platform.KOD_VYJIMKA_TREZORU
import cz.ok3nko.pokladna.core.platform.ParametryEet
import cz.ok3nko.pokladna.core.platform.SpravaKlicu
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.platform.ZarizeniTrezor
import cz.ok3nko.pokladna.core.predvolby.Predvolby
import cz.ok3nko.pokladna.core.predvolby.PredvolbyDb
import cz.ok3nko.pokladna.core.prodej.DataTrzby
import cz.ok3nko.pokladna.core.prodej.DuvodBlokaceProdeje
import cz.ok3nko.pokladna.core.prodej.PoVznikuTrzby
import cz.ok3nko.pokladna.core.prodej.ProdejService
import cz.ok3nko.pokladna.core.prodej.ProdejServiceImpl
import cz.ok3nko.pokladna.core.rada.Obsluha
import cz.ok3nko.pokladna.core.rada.PrepocetVolby
import cz.ok3nko.pokladna.core.rada.PrideleniCisla
import cz.ok3nko.pokladna.core.rada.StavRadyTrezor
import cz.ok3nko.pokladna.core.rada.TokenVolby
import cz.ok3nko.pokladna.core.rada.VolbaZ
import cz.ok3nko.pokladna.core.uctenka.EvidenceUctenek
import cz.ok3nko.pokladna.core.uctenka.UctenkyService
import cz.ok3nko.pokladna.core.uctenka.VzhledUctenkyService
import cz.ok3nko.pokladna.core.uzaverka.Uzaverky
import cz.ok3nko.pokladna.core.uzaverka.UzaverkyDb
import cz.ok3nko.pokladna.core.vydani.EvidenceUctenekDb
import cz.ok3nko.pokladna.core.vydani.VzhledUctenkyDb
import cz.ok3nko.pokladna.core.zaloha.VymenaDb
import cz.ok3nko.pokladna.core.zaloha.Zaloha
import cz.ok3nko.pokladna.core.zaloha.ZalohaDb
import cz.ok3nko.pokladna.core.zaloha.ZaplacenaQr
import cz.ok3nko.pokladna.core.zarizeni.CteniZ
import cz.ok3nko.pokladna.core.zarizeni.CteniZarizeni
import cz.ok3nko.pokladna.core.zarizeni.KrokZarizeni
import cz.ok3nko.pokladna.core.zarizeni.NalezZ
import cz.ok3nko.pokladna.core.zarizeni.Podklad
import cz.ok3nko.pokladna.core.zarizeni.Situace
import cz.ok3nko.pokladna.core.zarizeni.StavZnacky
import cz.ok3nko.pokladna.core.zarizeni.VysledekKroku7
import cz.ok3nko.pokladna.core.zarizeni.ZarizeniNeovereneException
import cz.ok3nko.pokladna.core.zarizeni.ZdrojDetekceDb
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import kotlin.concurrent.Volatile
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.TimeSource

/**
 * Parametry otevření (docs/22 kap. 2.1). `JEN_OVERENI` jen v playgroundu (R22).
 *
 * @param zalozeni krok 6: produkci nezakládat potichu (`NEZAKLADAT` před onboardingem)
 * @param chranenaDataDostupna [Q9 A]: iOS – `true` = chráněná data dostupná, I/O je pak `ChybaIo`;
 *   jinak (`false`/`null`) `NedostupnaDoOdemceni`. Jen upřesnění, ne sonda; mimo iOS se nepoužije.
 * @param logger volitelný (Kermit): jen typ výsledku, důvod a kódy – nikdy cesty, instalace ani značky
 * @param cistVzhled `false` = zkouška (docs/45, docs/51 kap. 9): účtenky nečtou vlastní logo a texty, výtisk
 *   zkoušky nemá vypadat jako skutečná účtenka prodejce
 */
class OtevreniParametry(
    val prostredi: EetEnvironment,
    val rezim: RezimDb,
    val uloziste: UlozisteDb,
    val trezor: ZarizeniTrezor,
    val hodiny: Hodiny,
    val zalozeni: Zalozeni,
    /** Fronta EET (docs/28 kap. 2.2) – povinné: zapomenutá fronta = tichý release bez odesílání. */
    val eet: ParametryEet,
    val kontrola: KontrolaDb = KontrolaDb.PODLE_PRAVIDEL,
    val chranenaDataDostupna: () -> Boolean? = { null },
    val logger: Logger? = null,
    val cistVzhled: Boolean = true,
) {
    init {
        require(rezim == RezimDb.PLNY || prostredi == EetEnvironment.PLAYGROUND) {
            "Režim ${rezim.kod} je povolený jen v prostředí PLAYGROUND"
        }
    }
}

/**
 * Otevřená DB jednoho prostředí (docs/22 kap. 2.1): v procesu nejvýš jedna instance na soubor
 * (registr se zámkem pro každý soubor, kap. 5). Veřejné API je minimální; služby (prodej, fronta,
 * historie, konfigurace) přidají PR 5–6, rozhodnutí o zařízení (klon, restart řady) PR 2c – aditivně.
 */
@Suppress("LargeClass") // fasáda nad službami; po sloučení main a zálohy (docs/41) přes 1000 řádků
class PokladnaCore internal constructor(
    private val zaznam: Zaznam,
    val prostredi: EetEnvironment,
    /** Z `db_info`; shoda s parametry ověřena ([Q2 A]). */
    val rezim: RezimDb,
    internal val driver: SqlDriver,
    internal val db: PokladnaDb,
    internal val zapis: ZapisDb,
    internal val brana: BranaDb,
    private val odkladani: Odkladani,
    private val zavirac: ZaviracDriveru,
    internal val ted: () -> Long,
    jednorazova: List<UpozorneniPriOtevreni>,
    logger: Logger?,
    /** Test: běží v kontrole na pozadí před `quick_check` (docs/22 kap. 11, op N7). */
    private val hakKontroly: (suspend () -> Unit)? = null,
    /** Trezor s obranným obalem (docs/24 kap. 2.2). */
    internal val trezor: BezpecnyTrezor,
    internal val uloziste: UlozisteDb,
    /** Výsledek kroku 7 při otevření (docs/24 kap. 3). */
    krok7: VysledekKroku7,
    /** Fronta EET (docs/28 kap. 2.2). */
    private val eet: ParametryEet,
    private val hodiny: Hodiny,
    /** Testy (`HakyOtevreni.fronta`); produkce výchozí. */
    private val nastaveniFronty: NastaveniFronty = NastaveniFronty(),
    /** Testy (`HakyOtevreni.prodejBezBranyB2`): prodej v PRODUKCI bez brány B-2; produkce `false`. */
    private val prodejBezBranyB2: Boolean = false,
    /** Testy (`HakyOtevreni.qrVProdukci`): hodnota vypínače QR v PRODUKCI; produkce `null` = konstanta. */
    private val qrVProdukci: Boolean? = null,
    /** `false` = zkouška: účtenky bez vlastního vzhledu ([OtevreniParametry.cistVzhled]). */
    private val cistVzhled: Boolean = true,
) {
    /** `versionCode` aplikace z povinných parametrů EET (manifest zálohy, docs/41 kap. 2.2); nejde zapomenout. */
    internal val verzeAplikace: Int get() = eet.verzeAplikace

    /** Otevřel instanci graf s odesíláním? (docs/56 kap. 3.4) */
    internal val maOdesilani: Boolean get() = eet.maOdesilani

    /** Poslední výsledek kroku 7 (otevření, registr); mění se jen na `zapis.dispatcher` (docs/24 kap. 8). */
    @Volatile
    internal var krok7: VysledekKroku7 = krok7
        private set

    private val _rozhodnutiZarizeni =
        MutableStateFlow(if (prostredi == EetEnvironment.PRODUKCE) krok7.rozhodnuti else null)

    /**
     * Krok 7 (docs/16 kap. 3.5, 6.6.1; docs/24): `null` = bez rozhodnutí. V PRODUKCI blokuje prodej (PR 5),
     * frontu (doslání `CEKA`) nikdy. Mění se jen na `zapis.dispatcher`; nová instance jen při změně
     * (důvod, situace, rozdíly, `trezorNedostupny`) – stabilní pro `===` (op N-N1). V PLAYGROUNDU vždy `null`.
     */
    val rozhodnutiZarizeni: StateFlow<RozhodnutiZarizeni?> = _rozhodnutiZarizeni.asStateFlow()

    /**
     * Vyloučená a volná Z pro volbu (docs/24 kap. 5; docs/25 kap. 6). Čte vlastní DB, trezor a odložené DB
     * (zpevněně, kap. 5.3) na `Dispatchers.IO` s časovým rozpočtem, **pod zámkem záznamu registru** (op N-V2;
     * nereentrantní – volání zevnitř `otevri`/`zavri` skončí `IllegalStateException`) a v počítadle operací brány.
     * Neplatí-li `r === rozhodnutiZarizeni.value`, vrátí [VolbaZVysledek.Neaktualni]. [rucne] = ruční vyloučení
     * obsluhou (`ZdrojZ.OBSLUHA` tvrdě, kap. 6.2); dřívější ruční vyloučení se čtou z auditu volby.
     */
    suspend fun nactiVolbuZ(r: RozhodnutiZarizeni, rucne: RucniVylouceni = RucniVylouceni()): VolbaZVysledek =
        zaznam.zamkni { withContext(Dispatchers.IO) { volbaPodZamkem(r, rucne) } }

    /**
     * Volba Z **bez rozhodnutí** (docs/25 kap. 6.1 [D]): onboarding PRODUKCE (ř. 7/8) a změna Z v nastavení; stejné
     * čtení pod zámkem jako [nactiVolbuZ] s rozhodnutím. Trvá-li rozhodnutí, nebo v PLAYGROUNDU (Z = 0, volba se
     * neprovádí) → [VolbaZVysledek.Neaktualni].
     */
    suspend fun nactiVolbuZ(rucne: RucniVylouceni = RucniVylouceni()): VolbaZVysledek =
        zaznam.zamkni { withContext(Dispatchers.IO) { volbaPodZamkem(null, rucne) } }

    /**
     * Volba nového Z (docs/25 kap. 6.3): [volba] z [nactiVolbuZ], Z z volných Z přepočtených v transakci. Jedna
     * transakce (`CISLO_PROPADLO` → audit vyřešení → Z a `id_pokl` → u klonu nová instalace), pak rozhodnutí `null`,
     * pak značka. Jen PRODUKCE (`PLAYGROUND` → `Nepovoleno`).
     */
    suspend fun zvolZ(volba: VolbaZVysledek.Volba, z: Int, idPokl: String, odpovedi: OdpovediVolby): ZmenaZVysledek =
        volbaZ.zvolZ(volba, z, idPokl, odpovedi)

    /** `obnova.vylouceno` (`rok:Z,…`) → nálezy; neplatné položky se ignorují (zapisuje ji jen obnova z náhledu). */
    private fun obnovaVylouceno(): List<NalezZ> = brana.hlidej {
        db.konfiguraceQueries.nastaveni(PripravaObnovy.KLIC_VYLOUCENO).executeAsOneOrNull().orEmpty()
    }.split(',').mapNotNull { p ->
        val rok = p.substringBefore(':', "").toIntOrNull()
        val z = p.substringAfter(':', "").toIntOrNull()
        if (rok != null && z != null && z in 1..9) NalezZ(z, rok, ZdrojZ.TREZOR) else null
    }

    /** Neúplnost platí v roce obnovy a v roce po něm (stejně jako vyloučená Z z posledních dvou let). */
    private fun obnovaNeuplna(rokTed: Int?): Boolean {
        val rokObnovy = brana.hlidej {
            db.konfiguraceQueries.nastaveni(PripravaObnovy.KLIC_NEUPLNA).executeAsOneOrNull()
        }?.toIntOrNull() ?: return false
        return rokTed == null || rokTed <= rokObnovy + 1
    }

    /**
     * QR zaplacené před restartem řady starého telefonu, které obnova nechala nezaevidované (docs/43 kap. 2.4):
     * číslo, částka a čas stisku. Přežijí pád po obnově i další obnovu; odebere je `ProdejService.zaevidujQrPoObnove`
     * nebo `odmitniQrPoObnove` (v téže transakci jako tržba a audit).
     */
    suspend fun zaplaceneQrPoObnove(): List<ZaplacenaQr> = withContext(zapis.dispatcher) {
        brana.operace {
            ZaplacenaQr.parsuj(brana.hlidej { db.konfiguraceQueries.nastaveni(ZaplacenaQr.KLIC).executeAsOneOrNull() })
        }
    }

    private fun volbaPodZamkem(r: RozhodnutiZarizeni?, rucne: RucniVylouceni): VolbaZVysledek {
        // po zavri()/poškození: rozhodnutí už neplatí (op 4); PG Z nevolí (docs/24 kap. 9)
        val plati = prostredi == EetEnvironment.PRODUKCE && r === _rozhodnutiZarizeni.value &&
            brana.zdravi.value == ZdraviDb.OK
        return if (plati) brana.operace { volbaVOperaci(r, rucne) } else VolbaZVysledek.Neaktualni
    }

    @Suppress("CyclomaticComplexMethod", "LongMethod") // čtení všech zdrojů volby v pořadí docs/24 kap. 5.1
    private fun volbaVOperaci(r: RozhodnutiZarizeni?, rucne: RucniVylouceni): VolbaZVysledek {
        val generace = generaceVolby // před čtením: souběžně vyřešená volba token zneplatní
        val priznak = runCatching { odkladani.nactiPriznak() }.getOrNull() // jakýkoli stav (op N-V2)
        // op 1: rok podle hodin teď; liší-li se od roku detekce (oprava hodin), základ je menší z obou
        // (řady od min − 1, tvrdě od min) a volba je neúplná
        val rokTed = KrokZarizeni.rokZ(ted())
        val rok = when {
            r == null -> rokTed
            r.rok == null || rokTed == null -> null
            else -> minOf(r.rok, rokTed)
        }
        val hodinySeZmenily = r != null && r.rok != rokTed
        val nalezy = mutableListOf<NalezZ>()
        // obnova ze zálohy: Z z trezoru starého telefonu (`trezor=` manifestu) jako nálezy z trezoru (docs/43 kap. 2.4)
        // platí při každé další volbě Z (druhá změna po obnově, RESTART_RADY, třetí telefon), ne jen při důvodu OBNOVA
        nalezy += obnovaVylouceno()
        val konceOdl = mutableMapOf<Pair<Int, Int>, Long>()
        val rokyOdl = mutableListOf<Int>()
        val neuplnost = mutableListOf<Neuplnost>()
        // trezor starého telefonu byl při záloze nedostupný: vyloučení je neúplné, prodejce potvrdí výslovně
        if (obnovaNeuplna(rokTed)) neuplnost += Neuplnost.TrezorNedostupny(0)
        // iPhone: obnova telefonu ze zálohy vrací starý i prázdný trezor (docs/54 kap. 7.3, R-Z1): vždy neúplná
        val staryTrezor = trezor.muzeVratitStarsiStav
        if (staryTrezor) neuplnost += Neuplnost.TrezorMuzeBytStary
        val zdroj = ZdrojDetekceDb(db, brana)
        val vlastni = PrepocetVolby.nalezyVlastniDb(zdroj, rok)
        val stavy = trezor.stavyRady(prostredi)
        val s = SouborDb(prostredi)
        val cteni = CteniZarizeni(uloziste, s)
        val odl = s.odlozeneZVypisu(uloziste.upravy.vypis())
            .sortedWith(compareByDescending<NazevSouboru.Odlozeny> { it.cas }.thenByDescending { it.n })
        val zacatek = TimeSource.Monotonic.markNow()
        for ((i, n) in odl.withIndex()) {
            val zbyva = rozpocetCelkemMs - zacatek.elapsedNow().inWholeMilliseconds
            if (i >= CteniZarizeni.MAX_ODLOZENYCH || zbyva <= 0) {
                neuplnost += Neuplnost.Limit(odl.size - i)
                break
            }
            if (priznak != null && priznak.cilCas == n.cas && priznak.cilN == n.n) { // nedokončené odložení
                neuplnost += Neuplnost.OdlozenaNecitelna(n.nazev, DuvodNecitelnosti.ODKLADANI_NEDOKONCENO)
                continue
            }
            when (val c = cteni.precti(n, prostredi, minOf(rozpocetSouboruMs, zbyva))) {
                is CteniZ.Precteno -> {
                    nalezy += c.nalezy(rok)
                    // konce řad jen z věrohodně přečtené DB (oponent R-b); nevěrohodná dává jen neúplnost
                    if (!c.neverohodne) for ((k, n) in c.konce) konceOdl[k] = maxOf(n, konceOdl[k] ?: 0L)
                    if (!c.neverohodne) rokyOdl += c.rady.map { it.first }
                    if (c.neverohodne) {
                        neuplnost += Neuplnost.OdlozenaNecitelna(n.nazev, DuvodNecitelnosti.NEVEROHODNA_DATA)
                    }
                }

                is CteniZ.Necitelne -> neuplnost += Neuplnost.OdlozenaNecitelna(n.nazev, c.duvod)
            }
        }
        if (rok == null || hodinySeZmenily) neuplnost += Neuplnost.HodinyNeverohodne
        val rokOdl = rokOdlozenychProKontrolu(rokyOdl, rokTed)
        rokyOdlozenych = rokOdl
        val zAuditu = brana.hlidej { db.udalostQueries.auditVolbyOd(0).executeAsList() }
            .mapNotNull { a -> a.detail?.let { a.cas to it } }
        val t = TokenVolby(r, generace, rokTed, rok, nalezy.toList(), neuplnost.toList(), rokOdl, rucne, konceOdl)
        val obsluha = Obsluha.z(rucne) + Obsluha.zAuditu(zAuditu)
        val v0 = PrepocetVolby.volba(t, vlastni, stavy, obsluha, false)
        // docs/25 kap. 6.1 (a)–(c): NOVA_DB s prázdnou evidencí a úplnou volbou smí nabídnout stávající Z
        // (zvolZ podmínky ověří znovu v transakci)
        val v = if (r?.duvod == DuvodRozhodnuti.NOVA_DB && v0.uplne && zdroj.evidencePrazdna()) {
            PrepocetVolby.volba(t, vlastni, stavy, obsluha, true)
        } else {
            v0
        }
        val duvod = if (staryTrezor) " (trezor může být ze zálohy telefonu)" else ""
        log?.i {
            "Volba Z: vyloučeno ${v.vyloucena.size}, neúplnost ${v.neuplnost.size}$duvod, volná ${v.volnaZ.size}"
        }
        return v
    }

    /**
     * Generace volby Z (docs/25 kap. 10): zvýší se po každém zapsaném novém Z nebo první konfiguraci; token starší
     * volby pak neplatí. Mění se jen na `zapis.dispatcher`.
     */
    @Volatile
    internal var generaceVolby: Long = 0
        private set

    /**
     * Po commitu nového Z nebo první konfigurace (docs/25 kap. 6.3; jen na `zapis.dispatcher`): rozhodnutí `null`,
     * nová generace volby; [znacka] = značka (nové) instalace čeká (`CEKA_BLOKUJE`, prodej stojí do zápisu;
     * oponent 21: ne u `RESTART_RADY`). Přepočet upozornění je po commitu jen doplněk – chyba se nepropaguje.
     */
    internal fun poVyreseniVolby(znacka: Boolean) {
        _rozhodnutiZarizeni.value = null
        generaceVolby++
        // RESTART_RADY z kroku 7: vyřešené rozhodnutí se z výsledku kroku 7 nesmí vrátit (op 2); značka beze změny
        krok7 = when {
            znacka -> krok7.sZnackou(StavZnacky.CEKA_BLOKUJE, audit = null)
            krok7.rozhodnuti != null -> krok7.sZnackou(krok7.znacka, krok7.auditZnacky)
            else -> krok7
        }
        aktualizujUpozorneniZarizeni()
        try {
            obnovOdvozenaUpozorneni()
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            // po commitu je přepočet upozornění jen doplněk (I/O, CORRUPT hlásí brána) – výsledek volby nemění
            log?.w { "Přepočet upozornění po volbě Z selhal: ${e::class.simpleName}" }
        }
    }

    /**
     * [K1 A]: „Tentýž telefon, data nebyla přenesena“ – Z beze změny (docs/24 kap. 7.2). Jen
     * `r.puvodniTelefonPovolen` (`ZNACKA_CHYBI`, Android), nikdy jako výchozí volba. Platí jen za dvou podmínek
     * (docs/22 kap. 8.3, docs/16 kap. 6.6.1): (a) s touto DB se na jiném zařízení neprodává; (b) DB obsahuje
     * všechna čísla, která toto zařízení přidělilo. Detekce se v transakci zopakuje s čerstvými vstupy (op S7);
     * pořadí audit `ROZHODNUTI_ZARIZENI(volba=PUVODNI)` → rozhodnutí `null` → teprve potom zápis značky.
     * `instalace` se nemění. Selže-li zápis značky, prodej stojí a příští otevření se zeptá znovu (fail-closed).
     */
    suspend fun potvrdPuvodniTelefon(r: RozhodnutiZarizeni): PotvrzeniZarizeni = try {
        require(r.puvodniTelefonPovolen) { "Volba „původní telefon“ není povolena" }
        val (aktivni, inst) = withContext(zapis.dispatcher) {
            brana.overOk()
            ZdrojDetekceDb(db, brana).let { it.aktivniAlias() to it.instalace() }
        }
        // trezor čerstvě a mimo zápisový dispečer (op N5)
        val (znacka, alias) = withContext(Dispatchers.IO) {
            trezor.znackaInstalace(prostredi) to aktivni?.let { trezor.existujeAlias(it, inst) }
        }
        val v = withContext(zapis.dispatcher) {
            if (r !== _rozhodnutiZarizeni.value) return@withContext PotvrzeniZarizeni.Neaktualni
            val ted = ted()
            val p = zapis.zapisovaTransakce {
                val znovu = krokZarizeni(this).znovu(znacka, aktivni, alias)
                if (znovu == null || znovu.first != r.duvod || znovu.second != r.situace) {
                    return@zapisovaTransakce PotvrzeniZarizeni.Neaktualni
                }
                udalostQueries.zapsat(
                    ted,
                    TypUdalosti.ROZHODNUTI_ZARIZENI,
                    "situace=${r.situace};duvod=${r.duvod};volba=PUVODNI",
                )
                PotvrzeniZarizeni.Potvrzeno(false)
            }
            if (p is PotvrzeniZarizeni.Potvrzeno) {
                _rozhodnutiZarizeni.value = null
                krok7 = krok7.sZnackou(StavZnacky.CEKA_BLOKUJE, audit = null)
                aktualizujUpozorneniZarizeni()
            }
            p
        }
        if (v !is PotvrzeniZarizeni.Potvrzeno) {
            v
        } else {
            // audit je zapsaný: odtud už jen Potvrzeno (op 3). Zavření mezitím: rozběhnuté potvrzení doběhne,
            // značka nezávisí na DB (docs/24 kap. 8); jiná chyba → značka nezapsaná, prodej stojí
            val ok = try {
                zapisZnackuInterne()
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("SwallowedException") e: DbZavrenaException) {
                trezor.ulozZnackuInstalace(prostredi, inst).ok
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                log?.w { "Zápis značky po potvrzení selhal: ${e::class.simpleName}" }
                false
            }
            PotvrzeniZarizeni.Potvrzeno(ok)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("SwallowedException") e: DbZavrenaException) {
        // zavřená DB je očekávaný stav, ne chyba
        PotvrzeniZarizeni.Zavreno
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        // CancellationException výše; jiná chyba → výsledek Chyba, ne pád
        log?.w { "Potvrzení zařízení selhalo: ${e::class.simpleName}" }
        PotvrzeniZarizeni.Chyba(e::class.simpleName ?: "?")
    }

    /**
     * Opakovaný zápis čekající značky (docs/24 kap. 2.3, 7.1): PR 5 před první konfigurací (ř. 7/8), po vyřešení
     * rozhodnutí („nové Z“, potvrzení) a vrácení instance z registru. **Odmítne** (`false` bez volání trezoru),
     * dokud trvá rozhodnutí (op N-V1): zápis by u `NOVA_DB` (ř. 3) nebo cizí značky rozhodnutí zrušil bez volby Z.
     * Při přeskočené detekci (`NEZJISTENO`) nezapisuje nic (zápis by obešel detekci klonu).
     * @return `true` = značka je zapsaná
     */
    internal suspend fun zapisZnackuInterne(): Boolean = withContext(zapis.dispatcher) {
        if (_rozhodnutiZarizeni.value != null) return@withContext false
        val k = krok7
        when (k.znacka) {
            StavZnacky.ZAPSANA -> return@withContext true
            StavZnacky.NEZJISTENO -> return@withContext false
            StavZnacky.CEKA_BLOKUJE, StavZnacky.CEKA_NEBLOKUJE -> Unit
        }
        brana.overOk()
        val krok = krokZarizeni(db)
        val ok = krok.zapisZnackuZnovu(k.auditZnacky)
        krok7 = krok.poZapisu(k, if (ok) StavZnacky.ZAPSANA else k.znacka)
        aktualizujUpozorneniZarizeni()
        ok
    }

    /**
     * UI (docs/36 kap. 2.5, U10): „Zkusit zapsat značku“ po `ZmenaZVysledek.Zmeneno(znackaZapsana = false)`.
     * Idempotentní: značka už zapsaná → `true` bez zápisu; trvá-li rozhodnutí o zařízení nebo byla detekce přeskočena,
     * nezapíše nic (`false`). Nikdy nevyhazuje (kromě zrušení korutiny): zavřená DB nebo jiná chyba → `false`.
     * `false` neříká proč: UI vedle výsledku sleduje [rozhodnutiZarizeni] (dialog klonu; zápis se do jeho vyřešení
     * odmítá) a [upozorneni] (`ZnackaNezapsana`, `TrezorNedostupny`); selhání trezoru je v nich, ne ve výsledku.
     * V PLAYGROUNDU a `JEN_OVERENI` se jen doplní značka v trezoru, bez auditu a bez zápisu do DB.
     * @return `true` = značka je zapsaná
     */
    suspend fun zkusZapsatZnacku(): Boolean = try {
        zapisZnackuInterne()
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("SwallowedException") e: DbZavrenaException) {
        false
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        log?.w { "Zápis značky selhal: ${e::class.simpleName}" }
        false
    }

    /**
     * REQ U10-1: brána B-2 pro prodej (docs/36 kap. 1 bod 9): v PRODUKCI `true`, pokud `PolitikaProstredi` (stejný
     * predikát jako fronta) vrací blokaci (od fáze 5 jen režim jiný než `PLNY`). PLAYGROUND nikdy;
     * `prodejBezBranyB2` jen testy.
     */
    internal fun prodejZakazanBranouB2() = PolitikaProstredi.prodejZakazan(prostredi, rezim, prodejBezBranyB2)

    /** Nová QR rezervace zakázána jen při vypnutém `PolitikaProstredi.QR_V_PRODUKCI` (zapnuto od 19. 12. 2026). */
    internal fun qrZakazano() = PolitikaProstredi.qrZakazano(prostredi, qrVProdukci)

    /**
     * PR 5: volat **uvnitř `zapis {}`** na jediném místě přidělení čísla (docs/24 kap. 14). V PRODUKCI vyhodí
     * [ZarizeniNeovereneException], trvá-li rozhodnutí, čeká-li blokující značka nebo [K5 A] blokace; fronta
     * (doslání) se nekontroluje nikdy.
     */
    internal fun overZarizeniProProdej() {
        if (prostredi != EetEnvironment.PRODUKCE) return
        val k = krok7
        val duvod = when {
            _rozhodnutiZarizeni.value != null -> DuvodBlokaceProdeje.ROZHODNUTI_ZARIZENI

            k.znacka == StavZnacky.CEKA_BLOKUJE -> DuvodBlokaceProdeje.ZNACKA_NEZAPSANA

            k.k5BlokujeCteni || stavRady.k5Cteni != null -> DuvodBlokaceProdeje.TREZOR_DLOUHODOBE

            k.znackaDlouhodobe -> DuvodBlokaceProdeje.ZNACKA_DLOUHODOBE

            // bezpecak V2: bez podpory stavu řady by kontrola (b) tiše nefungovala → fail-closed (docs/25 kap. 3.4)
            stavRady.podpora == false -> DuvodBlokaceProdeje.TREZOR_BEZ_PODPORY

            else -> return
        }
        throw ZarizeniNeovereneException(duvod)
    }

    /**
     * `RESTART_RADY` zjištěný při přidělení (b) nebo dokončení QR (T2a) – docs/25 kap. 3.3. Jen na `zapis.dispatcher`
     * (po commitu auditu); další prodej zastaví už [overZarizeniProProdej].
     */
    internal fun vystavRestartRady(rozdil: RozdilRady) {
        if (prostredi != EetEnvironment.PRODUKCE) return
        val inst = ZdrojDetekceDb(db, brana).instalace()
        val r = RozhodnutiZarizeni(
            DuvodRozhodnuti.RESTART_RADY,
            KrokZarizeni.rokZ(ted()),
            rozdil.z,
            listOf(rozdil),
            trezorNedostupny = false,
            puvodniTelefonPovolen = false,
            situace = Situace.spocti(Podklad.RestartRady(inst, rozdil.z, listOf(rozdil))),
        )
        nastavRozhodnuti(r)
        aktualizujUpozorneniZarizeni()
        log?.w { "Restart řady zjištěn při prodeji: prodej stojí" }
    }

    /**
     * Nejvyšší rok řady v odložených DB z poslední volby Z v běhu (docs/25 kap. 4.1, 4.3); po restartu procesu
     * ho drží audit volby (`rokOdl`).
     */
    @Volatile
    internal var rokyOdlozenych: Int? = null

    /** Čísla rezervovaná v tomto běhu (neměnný snímek; `NedokoncenaQr` jen z minulých běhů, docs/25 kap. 5.4). */
    internal val rezervaceTohotoBehu = AtomicReference<Set<String>>(emptySet())

    /** Háček po vzniku tržby: PR 6 = první pokus; v PR 5 nic (docs/25 kap. 0.4). */
    @Volatile
    internal var poVznikuTrzby: PoVznikuTrzby = PoVznikuTrzby { }

    /**
     * Vrácení instance z registru (docs/24 kap. 8, op S6), pod zámkem záznamu. Čekající značka bez rozhodnutí
     * **po vyřešení** (potvrzení, potlačení) nebo po úplném běhu: jen nový pokus o zápis – celá detekce se
     * nepřepočítává (op 2, tester 3). Po neúplném běhu (trezor nedostupný, i u ř. 7–9 s čekající značkou) se
     * krok 7 zopakuje celý: zapíše značku a zopakuje i kontrolu restartu řady. Stav se čte až na
     * `zapis.dispatcher` (souběh se `zapisZnackuInterne`); instance rozhodnutí se mění jen při změně situace (op N-N1).
     */
    internal suspend fun opakujKrok7(poOprave: VysledekKroku7? = null) {
        withContext(zapis.dispatcher) {
            // brana.operace: zavření počká (nejvýš `BranaDb.LIMIT_CEKANI`) na rozběhnutý přepočet; zavřená = výjimka
            brana.operace {
                val k = krok7
                val cekaZnacka = k.znacka == StavZnacky.CEKA_BLOKUJE || k.znacka == StavZnacky.CEKA_NEBLOKUJE
                // po opravě vadného souboru se zahazují příznaky čtení – jen z téhož snímku a jen kód vadného souboru
                // (K5 z jiného čtení, např. značky nebo aliasu z KeyStore, se zahazovat nesmí)
                val predchozi = if (poOprave === k && k.trezorNedostupny == KOD_TREZOR_VADNY) k.bezCteniTrezoru() else k
                val novy = when {
                    // jen zápis značky: po vyřešení (op 2), nebo když minulý běh byl úplný; ř. 7–9 po neúplném běhu
                    // (např. nedostupné stavy řady) → celý krok 7 (zapíše značku i zopakuje kontrolu restartu)
                    cekaZnacka && _rozhodnutiZarizeni.value == null && (k.uplny || k.poVyreseni) -> {
                        val krok = krokZarizeni(db)
                        val ok = krok.zapisZnackuZnovu(k.auditZnacky)
                        krok.poZapisu(predchozi, if (ok) StavZnacky.ZAPSANA else k.znacka)
                    }

                    !k.uplny -> {
                        val znacka = trezor.znackaInstalace(prostredi)
                        if (znacka is Trezor.Nedostupny && znacka.kod == ERR_SEC_INTERACTION_NOT_ALLOWED) {
                            return@withContext
                        }
                        krokZarizeni(db).proved(znacka, zalozeno = false)
                    }

                    else -> return@withContext
                }
                krok7 = novy
                nastavRozhodnuti(novy.rozhodnuti)
                aktualizujUpozorneniZarizeni()
            }
        }
    }

    /** Nová instance jen při změně (duvod, situace, rozdíly, trezorNedostupny) – op N-N1; v PG vždy `null`. */
    private fun nastavRozhodnuti(n: RozhodnutiZarizeni?) {
        val cur = _rozhodnutiZarizeni.value
        _rozhodnutiZarizeni.value = when {
            prostredi != EetEnvironment.PRODUKCE || n == null -> null
            cur != null && cur.stejne(n) -> cur
            else -> n
        }
    }

    internal fun krokZarizeni(d: PokladnaDb) =
        KrokZarizeni(prostredi, trezor, odkladani, ZdrojDetekceDb(d, brana), zapis, ted, uloziste.jeIos, log)

    /** Trvalá upozornění z posledního kroku 7 (docs/24 kap. 2.1). */
    private fun upozorneniZarizeni(): List<UpozorneniPriOtevreni> = buildList {
        val k = krok7
        if (prostredi != EetEnvironment.PRODUKCE) return@buildList // PG nic neblokuje ani nehlásí (kap. 9, op 8)
        // blokuje i K5 stavu řady v běhu (oponent N3), jinak by upozornění krok 7 přepsalo blokaci na „neblokuje“
        val k5Behu = stavRady.k5Cteni != null
        k.trezorNedostupny?.let {
            add(UpozorneniPriOtevreni.TrezorNedostupny(it, k.dlouhodobe || k5Behu, k.k5BlokujeCteni || k5Behu))
        }
        // stav řady v běhu (docs/25 kap. 3.4): K5 čtení blokuje, trvale selhávající zápis jen upozorní
        if (k.trezorNedostupny == null) {
            val kod = stavRady.k5Cteni ?: stavRady.zapisDlouhodobe
            kod?.let { add(UpozorneniPriOtevreni.TrezorNedostupny(it, true, stavRady.k5Cteni != null)) }
        }
        when (k.znacka) {
            StavZnacky.CEKA_BLOKUJE -> add(UpozorneniPriOtevreni.ZnackaNezapsana(blokuje = true))
            StavZnacky.CEKA_NEBLOKUJE -> add(UpozorneniPriOtevreni.ZnackaNezapsana(blokuje = k.znackaDlouhodobe))
            StavZnacky.ZAPSANA, StavZnacky.NEZJISTENO -> Unit
        }
    }

    internal fun aktualizujUpozorneniZarizeni() {
        val nova = upozorneniZarizeni()
        _upozorneni.update { l ->
            l.filterNot {
                it is UpozorneniPriOtevreni.TrezorNedostupny || it is UpozorneniPriOtevreni.ZnackaNezapsana
            } + nova
        }
    }

    /** Rozpočty čtení odložených DB ve volbě Z (docs/24 kap. 5.1); testy je zkracují (bez čekání v sekundách). */
    internal var rozpocetSouboruMs: Long = CteniZarizeni.ROZPOCET_SOUBORU_MS
    internal var rozpocetCelkemMs: Long = CteniZarizeni.ROZPOCET_CELKEM_MS

    internal val log = logger?.withTag(Tagy.DB)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + obsluhaVyjimek(log))

    /** Stav řady v trezoru za běhu (docs/25 kap. 3.4; jen PRODUKCE). */
    internal val stavRady =
        StavRadyTrezor(trezor, prostredi, scope, zapis, ted, log) { aktualizujUpozorneniZarizeni() }

    /** Jediné místo přidělení čísla (docs/25 kap. 3). */
    internal val prideleniCisla = PrideleniCisla(this, stavRady)

    /**
     * Oprava vadného souboru stavu řady v trezoru (docs/32 kap. 3.4), jen PRODUKCE (jinak `NeniCo`); UI (potvrzení
     * obsluhou) až ve fázi 4. Odloží vadný soubor stranou (nikdy nemaže), zapíše audit s výsledkem a další prodej
     * načte prázdný stav. `Ok` **neznamená, že je přepočet kroku 7 hotový**: ten běží asynchronně ve scope core
     * (K5 a upozornění `TrezorNedostupny` zmizí až po něm) a čte trezor na zápisovém dispečeru (známé omezení, stejné
     * jako u cesty přes registr).
     */
    suspend fun opravTrezor(): OpravaTrezoru = withContext(NonCancellable) {
        try {
            // brana.operace: zavření DB počká na rozběhnutou opravu; zavřená DB = Selhalo bez přejmenování
            brana.operace {
                val pred = krok7 // snímek před opravou: příznaky čtení se zahodí jen u téhož kroku 7
                val v = stavRady.oprav()
                // po opravě se krok 7 přepočítá (K5 a upozornění `TrezorNedostupny` zmizí), ale asynchronně ve scope
                // core: výsledek opravy nečeká na trezor ani na `zapis.dispatcher`; zavření přepočet zruší
                if (v == OpravaTrezoru.Ok) {
                    prepocetPoOprave = scope.launch {
                        runCatching { opakujKrok7(poOprave = pred) }
                            .onFailure { log?.w { "Přepočet kroku 7: ${it::class.simpleName}" } }
                    }
                }
                v
            }
        } catch (@Suppress("SwallowedException") e: DbZavrenaException) {
            // DB zavřená: nic se nepřejmenovalo (kód = výjimka trezoru; důvod je zavření, ne soubor)
            OpravaTrezoru.Selhalo(KOD_VYJIMKA_TREZORU)
        }
    }

    /** Přepočet kroku 7 po opravě trezoru (testy na něj čekají). */
    @Volatile
    internal var prepocetPoOprave: Job? = null

    /** Sestavení Dat tržby (docs/25 kap. 5.6); testy ho nahradí (`NeplatnaData`, oponent 24). */
    internal var sestavData: (Pokladna, String, Long, Long) -> String? = DataTrzby::sestav

    /** Prodej (docs/25 kap. 5): hotově, QR, storno. V PRODUKCI stojí do vyřešení rozhodnutí o zařízení. */
    val prodej: ProdejService = ProdejServiceImpl(this)

    /** Export CSV (docs/35 kap. 7): roční úplný se záznamem a otiskem, neúplný a průběžný bez nich. */
    val export: Export = ExportDb(this)

    /** Roční mazání tržeb (docs/48): nejstarší ukončený rok po čerstvě ověřeném exportu a opsání roku. */
    val mazani: RocniMazani = RocniMazaniDb(this)

    /** Snímek DB pro zálohu (docs/41 kap. 3.1; `VACUUM INTO` a kontroly jen v `db/`, Z15d, Z21). */
    internal val snimekZalohy = SnimekZalohy(driver, zapis, brana, uloziste, SouborDb(prostredi), prostredi, rezim, ted)

    /** Záloha dat do ZIPu (docs/41): vytvoření, kontrola uloženého souboru, údaj o poslední záloze. Bez obnovy. */
    val zaloha: Zaloha = ZalohaDb(this)

    /** Evidence vydaných účtenek (docs/35 kap. 5); jediný zdroj pro [uctenky]. */
    internal val evidenceUctenek: EvidenceUctenek =
        EvidenceUctenekDb(zapis, db, brana, rezim, log, cistVzhled = cistVzhled)

    /** Předvolby položek (docs/35 kap. 4). */
    val predvolby: Predvolby =
        PredvolbyDb(zapis, db, brana, rezim, driver.zmenyTabulekSPocatkem("predvolba"), ted, log)

    /** Údaje prodejce a QR platba (docs/34 kap. 3.2): prodejce, účet pro QR a okamžitá platba. */
    val nastaveni: NastaveniPokladny = NastaveniPokladnyDb(zapis, db, brana, rezim, ted, log)

    /** Vydání a náhled účtenky (docs/34 kap. 9). */
    val uctenky: UctenkyService = UctenkyService.vytvor(evidenceUctenek, ted, logger)

    /** Vlastní texty účtenky (docs/51): čtení pro editor a uložení textu na konci. */
    val vzhledUctenky: VzhledUctenkyService = VzhledUctenkyDb(zapis, db, brana, rezim, ted, log)

    /** Uzávěrka a přehledy (docs/35 kap. 6). */
    val uzaverky: Uzaverky = UzaverkyDb(this)

    /** Historie tržeb: seznam, detail a signál změn (docs/38). */
    val historie: Historie = HistorieDb(this)

    /** Volba Z a konfigurace pokladny (docs/25 kap. 6); jediné místo změny Z a instalace (kontrola Z15b). */
    internal val volbaZ = VolbaZ(this)

    /** Konfigurace pokladny (docs/25 kap. 6.5, 9): Z jen přes volbu, PLAYGROUND Z = 0. */
    val konfigurace: KonfiguracePokladny get() = volbaZ

    /** Import certifikátu (docs/31 kap. 5.1): jeden zámek na DB – serializuje i importy přes víc instancí správy. */
    internal val zamekCertifikatu = Mutex()

    /** Háček po commitu aktivace certifikátu (docs/31 kap. 5.7); na frontu ho zapojí `init` níže, testy ho nahradí. */
    @Volatile
    internal var poAktivaciCertifikatu: PoAktivaciCertifikatu = PoAktivaciCertifikatu { }

    /**
     * Správa certifikátu nad úložištěm klíčů [klice] (docs/31 kap. 5 [C1 A]; `shared`: `SpravaKlicuPlatforma`).
     * Lehký obal – všechny instance téže DB sdílí [zamekCertifikatu].
     */
    fun spravaCertifikatu(klice: SpravaKlicu): SpravaCertifikatu = SpravaCertifikatuImpl(this, klice)

    /**
     * Je klíč aktivního certifikátu v tomto telefonu? Jen čtení: alias aktivního certifikátu z DB a
     * `ZarizeniTrezor.existujeAlias` (bez načtení klíče); nic se nepodepisuje ani nezapisuje. Po obnově ze zálohy na
     * novém telefonu je záznam certifikátu v DB, klíč ne ([StavKlice.CHYBI]). Chyba DB, trezoru i výjimka =
     * [StavKlice.NEZJISTENO], nikdy výjimka.
     */
    suspend fun stavKliceCertifikatu(): StavKlice = try {
        val (aktivni, inst) = withContext(zapis.dispatcher) {
            brana.overOk()
            ZdrojDetekceDb(db, brana).let { it.aktivniAlias() to it.instalace() }
        }
        if (aktivni == null) {
            StavKlice.BEZ_CERTIFIKATU
        } else if (trezor.podporujeStavRady == false) {
            StavKlice.NEPODPOROVANO
        } else {
            when (val t = withContext(Dispatchers.IO) { trezor.existujeAlias(aktivni, inst) }) {
                is Trezor.Nalezeno -> if (t.hodnota) StavKlice.POUZITELNY else StavKlice.CHYBI
                else -> StavKlice.NEZJISTENO
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
        StavKlice.NEZJISTENO
    }

    /** Počet nevyřešených odložených DB (metadata exportu, docs/35 kap. 7.3); `-1` = nezjištěno. Blokující (výpis). */
    internal fun pocetOdlozenychDb(): Int = odkladani.pocetOdlozenych()

    /**
     * Existují nevyřešené odložené DB (docs/31 kap. 5.2 krok 7 [C8 A]: úklid klíčů pak nic nemaže; fronta
     * `existujiOdlozene`, docs/28). Chyba čtení adresáře = `true` (fail-safe). Blokující (výpis adresáře).
     */
    internal fun maOdlozeneDb(): Boolean = odkladani.existujiOdlozene()

    /** Hlídání času po přijetí (docs/28 kap. 13); `ZapisCasuFs` implementuje stav řady (Z14c). */
    internal val hlidaniCasu = HlidaniCasuZaklad(
        stavRady,
        logger?.withTag(Tagy.CAS),
        prostredi,
        hodiny,
        zapis.dispatcher,
    ) { prepocitejUpozorneniCasu() }

    /** Stav hodin proti času FS (docs/29 kap. 3.2): jediný zdroj odchylky pro UI (O-C6). */
    val cas: StateFlow<StavCasu> get() = hlidaniCasu.stav

    /**
     * Přepočet [cas] z kotvy bez DB (změna hodin nebo časového pásma, návrat do popředí; volá `shared`). Levné,
     * na zápisovém dispečeru (docs/29 kap. 3.2, 11).
     */
    fun prepocitejCas() {
        scope.launch(zapis.dispatcher) { hlidaniCasu.prepocitej() }
    }

    init {
        nactiCasPriOtevreni()
    }

    /** Id poslední tržby (O-C8) a poslední potvrzení odchylky z DB; selhání jen log (kotva i 2a fungují bez nich). */
    private fun nactiCasPriOtevreni() {
        try {
            brana.hlidej { hlidaniCasu.nactiPriOtevreni(db) }
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            log?.w { "Načtení stavu hlídání času: ${e::class.simpleName}" }
        }
    }

    /**
     * Fronta EET (docs/28): zdroj ověření podpisu odpovědi povinně z [ZdrojOvereniPodpisu.zdrojOvereniPro] (v3.1, bz;
     * tripwire `BranaB2VazbaTest`); jinak jen testy přes `HakyOtevreni.fronta`.
     */
    internal val frontaImpl = FrontaEet(
        prostredi = prostredi,
        rezim = rezim,
        zapis = zapis,
        brana = brana,
        db = db,
        zdravi = brana.zdravi,
        p = eet,
        hodiny = hodiny,
        hlidani = hlidaniCasu,
        casFs = { stavRady.casFs },
        zmeny = driver.zmenyTabulek(*TABULKY_FRONTY),
        existujiOdlozene = { maOdlozeneDb() },
        scope = scope,
        logger = logger,
        zdrojOvereni = nastaveniFronty.zdrojOvereni ?: ZdrojOvereniPodpisu.zdrojOvereniPro(prostredi),
        n = nastaveniFronty,
    )

    /** Fronta EET: stav, `zpracuj` (spouštěče PR 7), zásahy. */
    val fronta: EetFronta get() = frontaImpl

    /**
     * Test spojení ověřovací zprávou (docs/36 REQ 3): bez čísla, tržby a pokusu; v PRODUKCI se zavřenou
     * bránou B-2 `Zavreno` bez volání `eet` (od fáze 5 otevřená). Podpis sdílí procesní serializaci s frontou
     * ([NastaveniFronty.podpis]).
     */
    val overeni: OvereniSpojeni = overeniSpojeniPro(this, eet, nastaveniFronty, logger)

    init {
        // docs/25 kap. 0.4: první pokus po commitu prodeje (jen scope.launch, nikdy neblokuje)
        poVznikuTrzby = PoVznikuTrzby { id -> frontaImpl.odesliPrvni(id) }
        // docs/31 kap. 5.7 [C5 A]: NOVY/ZNOVU_AKTIVOVAN/KLIC_OBNOVEN → CERTIFIKAT, BEZ_ZMENY → PLAN; jen zařadí
        // (scope.launch) – volá se pod zamekCertifikatu v NonCancellable, nesmí suspendovat ani volat importuj
        poAktivaciCertifikatu = PoAktivaciCertifikatu { z ->
            frontaImpl.poAktivaciCertifikatu(zmena = z != ZmenaCertifikatu.BEZ_ZMENY)
        }
    }

    /** Přepočet `OdchylkaPoPotvrzeniCasu` po zápisu události času (docs/28 kap. 13.4). */
    private suspend fun prepocitejUpozorneniCasu() {
        try {
            val ano = withContext(zapis.dispatcher) {
                brana.operace { brana.hlidej { HlidaniCasuZaklad.odchylkaPoPotvrzeni(db) } }
            }
            _upozorneni.update { l ->
                l.filterNot { it is UpozorneniPriOtevreni.OdchylkaPoPotvrzeniCasu } +
                    listOfNotNull(UpozorneniPriOtevreni.OdchylkaPoPotvrzeniCasu.takeIf { ano })
            }
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            // jen upozornění; zavřená DB nebo I/O nevadí
            log?.w { "Přepočet upozornění času: ${e::class.simpleName}" }
        }
    }

    private var kontrola: Job? = null
    private var zavreno = false

    /** `OK` | `POSKOZENA` (UI zastaví prodej i frontu) | `ZAVRENA`. */
    val zdravi: StateFlow<ZdraviDb> get() = brana.zdravi

    private val _upozorneni = MutableStateFlow(jednorazova)

    /**
     * Trvalá (odvozená při každém `otevri`: `OdlozeneDb`, `NedokoncenaQr`, `PoskozeniNepotvrzeno(opakovane = true)`)
     * i jednorázová upozornění; jednorázová drží do [potvrd] – i když první `Ok` dostala úloha na pozadí
     * (bz S5, ke V4). Jednorázová se ztratí, když proces skončí před potvrzením, nebo když po zápisu
     * jejich události selže pozdější krok otevření (tester 4; audit v `udalost` zůstane, docs/22 kap. 13 R14).
     */
    val upozorneni: StateFlow<List<UpozorneniPriOtevreni>> = _upozorneni.asStateFlow()

    /** Potvrdí jednorázové upozornění; trvalá potvrdit nejdou. */
    fun potvrd(u: UpozorneniPriOtevreni) {
        if (u.trvale) return
        _upozorneni.update { l -> l.indexOf(u).let { i -> if (i < 0) l else l.toMutableList().apply { removeAt(i) } } }
    }

    /**
     * Přepočítá trvalá upozornění z disku a DB (kap. 3.1, 6.3, 6.6, 9). [Q1 A]: ≥ 2× `POSKOZENI_NEPOTVRZENO`
     * za posledních 30 dní → trvalé `PoskozeniNepotvrzeno(opakovane = true)`; zmizí samo, až v okně zbude
     * méně než 2. Událost s časem v budoucnosti (hodiny posunuté zpět) se počítá do okna (fail-safe).
     */
    internal fun obnovOdvozenaUpozorneni() {
        val odlozene = odkladani.odlozene()
        // jen PRODUKCE: data PLAYGROUNDU nemají právní hodnotu (docs/54 kap. 7.3, R-Z2)
        val dbVZaloze = prostredi == EetEnvironment.PRODUKCE && uloziste.dbVZalozeTelefonu()
        val qr = brana.hlidej { db.ciselnaRadaQueries.otevrenaRezervace().executeAsList() }
        val opakovane = brana.hlidej { pocetNepotvrzenychVOkne(db, ted()) } >= OPAKOVANI_POCET
        val propadle = propadleQrPoRestartu() + zaplaceneQrPoObnoveUpozorneni()
        val trvala = buildList {
            if (dbVZaloze) add(UpozorneniPriOtevreni.DbVZalozeTelefonu)
            if (odlozene.isNotEmpty()) add(UpozorneniPriOtevreni.OdlozeneDb(odlozene))
            addAll(upozorneniZarizeni())
            addAll(nedokonceneQr(qr))
            addAll(propadle)
            if (opakovane) add(UpozorneniPriOtevreni.PoskozeniNepotvrzeno(opakovane = true))
        }
        _upozorneni.update { l -> trvala + l.filterNot { it.trvale } }
        if (odlozene.isNotEmpty()) log?.w { "Odložené DB: ${odlozene.size}" }
    }

    /** `NedokoncenaQr` jen pro rezervace z minulých běhů (snímek [rezervaceTohotoBehu], docs/25 kap. 5.4). */
    private fun nedokonceneQr(qr: List<OtevrenaRezervace>): List<UpozorneniPriOtevreni.NedokoncenaQr> {
        val tohoBehu = rezervaceTohotoBehu.load()
        return qr.filter { it.porad_cis !in tohoBehu }
            .map { UpozorneniPriOtevreni.NedokoncenaQr(it.porad_cis, it.pridelen, it.castka_qr, it.celkem) }
    }

    /** Q4 A: způsobilé a nevyřízené propadlé QR po restartu řady (trvalé upozornění odvozené z DB). */
    private fun propadleQrPoRestartu(): List<UpozorneniPriOtevreni.PropadlaQrPoRestartu> =
        brana.hlidej { db.ciselnaRadaQueries.propadleQrCekajici().executeAsList() }
            .map { UpozorneniPriOtevreni.PropadlaQrPoRestartu(it.porad_cis, it.pridelen, it.castka_qr, it.celkem) }

    /** Nevyřízené QR zaplacené před restartem řady a propadlé obnovou (`obnova.zaplacene_qr`, docs/43 kap. 2.4). */
    private fun zaplaceneQrPoObnoveUpozorneni(): List<UpozorneniPriOtevreni.ZaplacenaQrPoObnove> =
        ZaplacenaQr.parsuj(brana.hlidej { db.konfiguraceQueries.nastaveni(ZaplacenaQr.KLIC).executeAsOneOrNull() })
            .map { UpozorneniPriOtevreni.ZaplacenaQrPoObnove(it.poradCis, it.castka, it.cas) }

    /** Přepočet `PropadlaQrPoRestartu` a `ZaplacenaQrPoObnove` po zaevidování nebo odmítnutí (`zapis.dispatcher`). */
    internal fun prepocitejPropadleQr() {
        val nove = propadleQrPoRestartu() + zaplaceneQrPoObnoveUpozorneni()
        _upozorneni.update { l ->
            l.filterNot {
                it is UpozorneniPriOtevreni.PropadlaQrPoRestartu || it is UpozorneniPriOtevreni.ZaplacenaQrPoObnove
            } + nove
        }
    }

    /** Přepočet `NedokoncenaQr` po dokončení nebo zrušení rezervace (na `zapis.dispatcher`, kap. 5.3). */
    internal fun prepocitejNedokonceneQr() {
        val qr = brana.hlidej { db.ciselnaRadaQueries.otevrenaRezervace().executeAsList() }
        val nove = nedokonceneQr(qr)
        _upozorneni.update { l -> l.filterNot { it is UpozorneniPriOtevreni.NedokoncenaQr } + nove }
    }

    /**
     * Zavře DB pro všechny držitele (kap. 5.3); idempotentní; instance je pak nepoužitelná
     * (`zdravi = ZAVRENA`, `POSKOZENA` zůstane) a další `otevri` vytvoří novou.
     */
    suspend fun zavri() {
        zaznam.zamkni {
            zavriPodZamkem()
            if (zaznam.instance === this) zaznam.instance = null
        }
    }

    /**
     * Pod zámkem záznamu: brána → počkat na rozběhnuté operace brány (docs/25 kap. 10, limit 5 s) → počkat
     * na kontrolu na pozadí (blokující `quick_check` nejde přerušit) → (PR 6: fronta) → zavření driveru na
     * zápisovém dispečeru (po rozběhnutém zápisu) → scope.
     */
    internal suspend fun zavriPodZamkem() = withContext(NonCancellable) {
        if (zavreno) return@withContext
        zavreno = true
        // krok 0 (docs/28 kap. 11.3) [ODCHYLKA docs/22 5.3]: fronta před bránou, aby se výsledek HTTP ještě zapsal
        frontaImpl.zastavAPockej()
        brana.zavri()
        if (!brana.pockejNaOperace()) log?.w { "Zavření: operace DB nedoběhly v limitu" }
        kontrola?.cancelAndJoin()
        stavRady.dokonci() // rozběhnutý zápis stavu řady (limit 2 s)
        withContext(zapis.dispatcher) { zavirac.zavri() } // právě jednou, výjimka se nepropaguje (op S1)
        scope.cancel()
        log?.i { "DB $prostredi zavřena (${zdravi.value})" }
    }

    /**
     * `quick_check` na pozadí na čtecím spojení; I/O, BUSY a zrušení tiše skončí (kap. 3.4).
     * Mimo transakci: výjimka z pravidla docs/16 kap. 3.5 krok 4 – rozhodnutí autora 13. 12. 2026
     * (oponent V1); transakce by po celou kontrolu blokovala prodej, `quick_check` ověřuje schema cookie.
     */
    internal fun spustKontroluNaPozadi() {
        check(kontrola == null) { "Kontrola na pozadí už běží" }
        kontrola = scope.launch {
            try {
                hakKontroly?.invoke()
                if (!brana.hlidej {
                        KontrolaIntegrity.quickCheckOk(driver)
                    }
                ) {
                    brana.hlasPoskozeni(DuvodPoskozeni.KONTROLA)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") _: Exception) {
                // CORRUPT ohlásila brána; ostatní chyby: kontrola proběhne při dalším startu
            }
        }
    }

    /** Pro testy: počká na kontrolu na pozadí. */
    internal suspend fun pockejNaKontrolu() {
        kontrola?.join()
    }

    companion object {
        /** [Q1 A]: okno a počet nepotvrzených poškození pro trvalé upozornění. */
        internal const val OPAKOVANI_OKNO_S = 30L * 86_400
        internal const val OPAKOVANI_POCET = 2L

        /**
         * Rok odložených DB pro kontrolu hodin (docs/25 kap. 4.3, oponent S1): jen z věrohodně přečtených DB
         * a jen roky ≤ rok(teď) + 1 – vadná nebo cizí odložená DB s rokem 2099 nesmí prodej zablokovat natrvalo
         * (pravidlo 5 nejde potvrdit). Nevěrohodné hodiny → nic.
         */
        internal fun rokOdlozenychProKontrolu(roky: List<Int>, rokTed: Int?): Int? =
            rokTed?.let { t -> roky.filter { it <= t + 1 }.maxOrNull() }

        /** Počet `POSKOZENI_NEPOTVRZENO` s `cas ≥ teď − 30 dní` (i budoucí – hodiny zpět, tester 5). */
        internal fun pocetNepotvrzenychVOkne(db: PokladnaDb, ted: Long): Long =
            db.udalostQueries.pocetTypuOd(TypUdalosti.POSKOZENI_NEPOTVRZENO, ted - OPAKOVANI_OKNO_S).executeAsOne()

        /**
         * Otevře DB prostředí (docs/16 kap. 3.5 kroky 1–6 a 8, docs/22 kap. 3). Volatelné z libovolného
         * vlákna; vnitřně `Dispatchers.IO`. Čekání na zámek je zrušitelné, samotné otevírání ne.
         */
        suspend fun otevri(p: OtevreniParametry): OtevreniVysledek = otevri(p, HakyOtevreni())

        internal suspend fun otevri(p: OtevreniParametry, haky: HakyOtevreni): OtevreniVysledek {
            // krok 0 (docs/32 kap. 3.1, O-8a-2): PRODUKCE jen s trvalým trezorem zařízení; bez I/O, před registrem
            val logTrezoru = p.logger?.withTag(Tagy.DB)
            if (p.prostredi == EetEnvironment.PRODUKCE && !BezpecnyTrezor(p.trezor, logTrezoru).produkcni) {
                logTrezoru?.w { "Otevření PRODUKCE odmítnuto: trezor není produkční" }
                return OtevreniVysledek.NeocekavanaChyba("NeprodukcniTrezor")
            }
            val z = RegistrDb.zaznam(klicRegistru(p))
            return z.zamkni {
                withContext(Dispatchers.IO + NonCancellable) {
                    z.instance?.let { c ->
                        // docs/56 kap. 3.4: instance drží `ParametryEet` toho, kdo ji otevřel; jinému druhu grafu se
                        // nevydá ani nezavře (zkouška by získala odesílač, ostrý graf by přestal odesílat)
                        if (c.zdravi.value != ZdraviDb.ZAVRENA && c.maOdesilani != p.eet.maOdesilani) {
                            logTrezoru?.w { "Otevření odmítnuto: DB drží jiný graf" }
                            return@withContext OtevreniVysledek.NeocekavanaChyba("NesouladEet")
                        }
                        if (c.zdravi.value == ZdraviDb.OK) {
                            // [Q2 A]: plná shoda režimu i u instance z registru
                            if (c.rezim != p.rezim) return@withContext OtevreniVysledek.NesouladRezimu(c.rezim)
                            // přechodná chyba přepočtu (I/O) zdravou instanci nezavírá: Ok s posledními
                            // upozorněními (tester 3); CORRUPT přepne bránu na POSKOZENA → znovu od kroku 1
                            runCatching { c.obnovOdvozenaUpozorneni() }.onFailure {
                                c.log?.w { "Přepočet upozornění selhal: ${it::class.simpleName}" }
                            }
                            // krok 7 znovu jen po neúplném běhu nebo s čekající značkou (docs/24 kap. 8);
                            // přechodná chyba instanci nezavírá, CORRUPT přepne bránu (jako přepočet výše)
                            runCatching { c.opakujKrok7() }.onFailure {
                                c.log?.w { "Opakování kroku 7 selhalo: ${it::class.simpleName}" }
                            }
                            if (c.zdravi.value == ZdraviDb.OK) {
                                return@withContext OtevreniVysledek.Ok(c, c.upozorneni.value)
                            }
                        }
                        c.zavriPodZamkem() // POSKOZENA/ZAVRENA → znovu od kroku 1 (op V1, bz N-f)
                        z.instance = null
                    }
                    OtevreniDb(p, z, haky).proved().also {
                        if (it is OtevreniVysledek.Ok) {
                            z.instance = it.core
                            // odsunuté prázdné DB po obnově se mažou při dalším úspěšném otevření, ne z UI
                            runCatching { VymenaDb(p.uloziste, p.prostredi).uklidPredObnovou() }.onFailure { e ->
                                p.logger?.w { "Úklid pred-obnovou selhal: ${e::class.simpleName}" }
                            }
                        }
                    }
                }
            }
        }

        /** Klíč registru: adresář + název souboru ze [SouborDb] (výslovné mapování, ne `name` – kontrolor). */
        internal fun klicRegistru(p: OtevreniParametry): String = p.uloziste.klic + "/" + SouborDb(p.prostredi).nazev
    }
}
