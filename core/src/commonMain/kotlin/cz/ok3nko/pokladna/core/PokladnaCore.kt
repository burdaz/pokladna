package cz.ok3nko.pokladna.core

import app.cash.sqldelight.db.SqlDriver
import co.touchlab.kermit.Logger
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.db.BranaDb
import cz.ok3nko.pokladna.core.db.DuvodPoskozeni
import cz.ok3nko.pokladna.core.db.HakyOtevreni
import cz.ok3nko.pokladna.core.db.KontrolaIntegrity
import cz.ok3nko.pokladna.core.db.Odkladani
import cz.ok3nko.pokladna.core.db.OtevreniDb
import cz.ok3nko.pokladna.core.db.PokladnaDb
import cz.ok3nko.pokladna.core.db.RegistrDb
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.db.ZapisDb
import cz.ok3nko.pokladna.core.db.Zaznam
import cz.ok3nko.pokladna.core.log.Tagy
import cz.ok3nko.pokladna.core.platform.Hodiny
import cz.ok3nko.pokladna.core.platform.ZarizeniTrezor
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
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException

/**
 * Parametry otevření (docs/22 kap. 2.1). `JEN_OVERENI` jen v playgroundu (R22).
 *
 * @param zalozeni krok 6: produkci nezakládat potichu (`NEZAKLADAT` před onboardingem)
 * @param chranenaDataDostupna [Q9 A]: iOS – `true` = chráněná data dostupná, I/O je pak `ChybaIo`;
 *   jinak (`false`/`null`) `NedostupnaDoOdemceni`. Jen upřesnění, ne sonda; mimo iOS se nepoužije.
 * @param logger volitelný (Kermit): jen typ výsledku, důvod a kódy – nikdy cesty, instalace ani značky
 */
class OtevreniParametry(
    val prostredi: EetEnvironment,
    val rezim: RezimDb,
    val uloziste: UlozisteDb,
    val trezor: ZarizeniTrezor,
    val hodiny: Hodiny,
    val zalozeni: Zalozeni,
    val kontrola: KontrolaDb = KontrolaDb.PODLE_PRAVIDEL,
    val chranenaDataDostupna: () -> Boolean? = { null },
    val logger: Logger? = null,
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
    jednorazova: List<UpozorneniPriOtevreni>,
    logger: Logger?,
) {
    private val log = logger?.withTag(Tagy.DB)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var kontrola: Job? = null
    private var zavreno = false

    /** `OK` | `POSKOZENA` (UI zastaví prodej i frontu) | `ZAVRENA`. */
    val zdravi: StateFlow<ZdraviDb> get() = brana.zdravi

    private val _upozorneni = MutableStateFlow(jednorazova)

    /**
     * Trvalá (odvozená při každém `otevri`: `OdlozeneDb`, `NedokoncenaQr`) i jednorázová upozornění;
     * jednorázová drží do [potvrd] – i když první `Ok` dostala úloha na pozadí (bz S5, ke V4).
     */
    val upozorneni: StateFlow<List<UpozorneniPriOtevreni>> = _upozorneni.asStateFlow()

    /** Potvrdí jednorázové upozornění; trvalá potvrdit nejdou. */
    fun potvrd(u: UpozorneniPriOtevreni) {
        if (u.trvale) return
        _upozorneni.update { l -> l.indexOf(u).let { i -> if (i < 0) l else l.toMutableList().apply { removeAt(i) } } }
    }

    /** Přepočítá trvalá upozornění z disku a DB (kap. 3.1, 6.6, 9). */
    internal fun obnovOdvozenaUpozorneni() {
        val odlozene = odkladani.odlozene()
        val qr = brana.hlidej { db.ciselnaRadaQueries.otevrenaRezervace().executeAsList() }
        val trvala = buildList {
            if (odlozene.isNotEmpty()) add(UpozorneniPriOtevreni.OdlozeneDb(odlozene))
            qr.forEach { add(UpozorneniPriOtevreni.NedokoncenaQr(it.porad_cis, it.pridelen, it.castka_qr, it.celkem)) }
        }
        _upozorneni.update { l -> trvala + l.filterNot { it.trvale } }
        if (odlozene.isNotEmpty()) log?.w { "Odložené DB: ${odlozene.size}" }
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
     * Pod zámkem záznamu: brána → počkat na kontrolu na pozadí (blokující `quick_check` nejde přerušit)
     * → (PR 6: fronta) → zavření driveru na zápisovém dispečeru (po rozběhnutém zápisu) → scope.
     */
    internal suspend fun zavriPodZamkem() = withContext(NonCancellable) {
        if (zavreno) return@withContext
        zavreno = true
        brana.zavri()
        kontrola?.cancelAndJoin()
        withContext(zapis.dispatcher) { driver.close() }
        scope.cancel()
        log?.i { "DB $prostredi zavřena (${zdravi.value})" }
    }

    /**
     * `quick_check` na pozadí na čtecím spojení; I/O, BUSY a zrušení tiše skončí (kap. 3.4).
     * Záměrně mimo transakci – pravidlo #26: rozhodnutí autora čeká, viz docs/22 (oponent V1).
     */
    internal fun spustKontroluNaPozadi() {
        kontrola = scope.launch {
            try {
                if (!brana.hlidej {
                        KontrolaIntegrity.quickCheckOk(driver)
                    }
                ) {
                    brana.hlasPoskozeni(DuvodPoskozeni.KONTROLA)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // CORRUPT ohlásila brána; ostatní chyby: kontrola proběhne při dalším startu
            }
        }
    }

    /** Pro testy: počká na kontrolu na pozadí. */
    internal suspend fun pockejNaKontrolu() {
        kontrola?.join()
    }

    companion object {
        /**
         * Otevře DB prostředí (docs/16 kap. 3.5 kroky 1–6 a 8, docs/22 kap. 3). Volatelné z libovolného
         * vlákna; vnitřně `Dispatchers.IO`. Čekání na zámek je zrušitelné, samotné otevírání ne.
         */
        suspend fun otevri(p: OtevreniParametry): OtevreniVysledek = otevri(p, HakyOtevreni())

        internal suspend fun otevri(p: OtevreniParametry, haky: HakyOtevreni): OtevreniVysledek {
            val z = RegistrDb.zaznam(p.uloziste.klic + "/" + p.prostredi.name)
            return z.zamkni {
                withContext(Dispatchers.IO + NonCancellable) {
                    z.instance?.let { c ->
                        if (c.zdravi.value == ZdraviDb.OK) {
                            // [Q2 A]: plná shoda režimu i u instance z registru
                            if (c.rezim != p.rezim) return@withContext OtevreniVysledek.NesouladRezimu(c.rezim)
                            val obnoveno = runCatching { c.obnovOdvozenaUpozorneni() }
                            if (obnoveno.isSuccess && c.zdravi.value == ZdraviDb.OK) {
                                return@withContext OtevreniVysledek.Ok(c, c.upozorneni.value)
                            }
                        }
                        c.zavriPodZamkem() // POSKOZENA/ZAVRENA → znovu od kroku 1 (op V1, bz N-f)
                        z.instance = null
                    }
                    OtevreniDb(p, z, haky).proved().also { if (it is OtevreniVysledek.Ok) z.instance = it.core }
                }
            }
        }
    }
}
