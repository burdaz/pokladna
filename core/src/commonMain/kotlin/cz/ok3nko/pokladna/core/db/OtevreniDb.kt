package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.db.SqlDriver
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.KontrolaDb
import cz.ok3nko.pokladna.core.OtevreniParametry
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.Zalozeni
import cz.ok3nko.pokladna.core.fronta.NastaveniFronty
import cz.ok3nko.pokladna.core.log.Tagy
import cz.ok3nko.pokladna.core.model.TypUdalosti
import cz.ok3nko.pokladna.core.platform.BezpecnyTrezor
import cz.ok3nko.pokladna.core.platform.ERR_SEC_INTERACTION_NOT_ALLOWED
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.zarizeni.KrokZarizeni
import cz.ok3nko.pokladna.core.zarizeni.ZdrojDetekceDb
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.cancellation.CancellationException
import kotlin.uuid.Uuid

/**
 * Testovací háky otevření (migrace bez skutečné v2, docs/22 kap. 7; op N7): [priOtevirani] na začátku
 * otevírání pod zámkem, [kontrolaNaPozadi] v kontrole na pozadí před `quick_check`.
 */
internal class HakyOtevreni(
    val verze: Long = PokladnaDb.Schema.version,
    val migrace: ((SqlDriver, Long, Long) -> Unit)? = null,
    val priOtevirani: (() -> Unit)? = null,
    val kontrolaNaPozadi: (suspend () -> Unit)? = null,
    /** Invariant kroku 7 (docs/24 kap. 10, op N4): těsně před a po kroku 7 nad otevřeným driverem. */
    val predKrokem7: ((SqlDriver) -> Unit)? = null,
    val poKroku7: ((SqlDriver) -> Unit)? = null,
    /** Fronta EET pro testy (docs/28 kap. 15, op 15); produkce výchozí. */
    var fronta: NastaveniFronty = NastaveniFronty(),
    /**
     * Jen testy: prodej v PRODUKCI se nezastaví branou B-2 (REQ U10-1). Neměnná hodnota; produkční výchozí `false`
     * (`PokladnaCore.otevri(p)` háky nepoužívá). Od fáze 5 (brána otevřená) a od zapnutí QR v PRODUKCI
     * (19. 12. 2026) je háček v PRODUKCI prakticky bez účinku; vypínač QR má vlastní háček [qrVProdukci].
     */
    val prodejBezBranyB2: Boolean = false,
    /**
     * Otisky schématu (docs/32 kap. 5); `null` = bez kontroly. Výchozí jen pro skutečnou verzi schématu – testy
     * s falešnou verzí (`verze` = verze kódu + 1) jejich migrace schéma mění, a otisk pro ně neexistuje.
     */
    val otisky: Map<Long, Map<String, Set<String>>>? = if (verze == PokladnaDb.Schema.version) OTISKY else null,
    /**
     * Jen testy: hodnota vypínače QR v PRODUKCI (test zákazu `rezervujQr`); `null` = produkční výchozí, tedy
     * konstanta `PolitikaProstredi.QR_V_PRODUKCI`.
     */
    val qrVProdukci: Boolean? = null,
)

/**
 * Registr instancí (docs/22 kap. 5.1): jeden driver na soubor v procesu. Krátký zámek chrání jen
 * mapu; otevírání, zavírání a odkládání běží pod zámkem záznamu. [scope] je nezávislý na instancích
 * (zavírání po poškození za běhu, bz S1). Předpoklad jednoho procesu (kontrola hlavního procesu PR 7).
 */
internal object RegistrDb {
    /** Výjimku ze zavírání loguje obsluha předaná při `launch` (logger instance); tady jen pojistka bez logu (bz 5). */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + obsluhaVyjimek(null))
    private val zamekMapy = Mutex()
    private val mapa = mutableMapOf<String, Zaznam>()

    suspend fun zaznam(klic: String): Zaznam = zamekMapy.withLock { mapa.getOrPut(klic) { Zaznam(klic) } }

    /** Testy: zavře všechny instance a vyčistí mapu (R10). */
    suspend fun vycistiProTesty() {
        val zaznamy = zamekMapy.withLock { mapa.values.toList().also { mapa.clear() } }
        zaznamy.forEach { z ->
            z.zamkni {
                z.instance?.zavriPodZamkem()
                z.instance = null
            }
        }
    }
}

/** Záznam registru: zámek a instance jednoho souboru. */
internal class Zaznam(private val klic: String) {
    private val mutex = Mutex()
    var instance: PokladnaCore? = null

    /** Záznam má instanci, nebo se právě otevírá či zavírá (bez čekání na zámek). */
    val obsazeny: Boolean get() = mutex.isLocked || instance != null

    /**
     * Jediný způsob zamčení (op N4 2. kola). Zámek **není reentrantní**: vnoření pro tentýž klíč
     * odhalí prvek kontextu [DrzitelZamku] a skončí [IllegalStateException] (op N9). Prvek drží
     * **všechny** zamčené klíče, takže se pozná i vnoření A → B → A (op N6; hlídat u 2c).
     */
    suspend fun <T> zamkni(blok: suspend () -> T): T {
        val drzene = currentCoroutineContext()[DrzitelZamku]?.klice.orEmpty()
        check(klic !in drzene) { "Vnořené zamčení záznamu DB" }
        return mutex.withLock { withContext(DrzitelZamku(drzene + klic)) { blok() } }
    }
}

internal class DrzitelZamku(val klice: Set<String>) : AbstractCoroutineContextElement(Key) {
    companion object Key : CoroutineContext.Key<DrzitelZamku>
}

/**
 * Orchestrace otevření (docs/22 kap. 3.1; docs/16 kap. 3.5 kroky 1–6 a 8), pod zámkem záznamu.
 * Pořadí: 1a trezor → 1b adresář → 2a příznak → 1c předkontrola a 6a `Chybi` (před otevřením –
 * helper i SQLiter soubor založí) → 3 otevření a pragmy, 6b identita a 5 migrace se snímkem (v háku
 * správy schématu) → 4 `quick_check` → 7 klon a restart řady (docs/24) → 8 obnova po pádu → 9 `Ok`.
 * Každá chyba se mapuje fail-closed (kap. 4); odkládá se jen se zavřeným driverem.
 */
internal class OtevreniDb(
    private val p: OtevreniParametry,
    private val zaznam: Zaznam,
    private val haky: HakyOtevreni = HakyOtevreni(),
) {
    private val u = p.uloziste
    private val s = SouborDb(p.prostredi)
    private val odkladani = Odkladani(u.upravy, s, p.hodiny::ted)
    private val log = p.logger?.withTag(Tagy.DB)
    private val trezor = BezpecnyTrezor(p.trezor, log)
    private var nepotvrzenePoskozeni = false

    /** Značka z kroku 1a (výjimka trezoru = `Nedostupny(KOD_VYJIMKA_TREZORU)`, docs/24 nález 14); krok 7 ji použije. */
    private var znacka: Trezor<String> = Trezor.Chybi

    /** Příznak `ZJISTENO` načtený v kroku 2a a dosud nesmazaný (kontrola neproběhla nebo se nepotvrdila, op nový 1). */
    private var cekaPriznak = false

    fun proved(): OtevreniVysledek {
        haky.priOtevirani?.invoke()
        val v = try {
            kroky()
        } catch (@Suppress("TooGenericExceptionCaught") t: Throwable) {
            if (t is CancellationException) throw t
            reakce(t)
        }.let { if (it is OtevreniVysledek.ChybaIo && cekaPriznak) it.copy(cekaPriznak = true) else it }
        when (v) {
            is OtevreniVysledek.Ok -> log?.i { "Otevření DB ${p.prostredi}: Ok, upozornění ${v.upozorneni.size}" }

            is OtevreniVysledek.Poskozena -> log?.e {
                "Otevření DB ${p.prostredi}: poškozená, odložena (dokončeno ${v.odlozeniDokonceno})"
            }

            else -> log?.w { "Otevření DB ${p.prostredi}: $v" }
        }
        return v
    }

    private fun kroky(): OtevreniVysledek {
        // 1a dostupnost: Keychain AfterFirstUnlock (N-1); nic se nezakládá ani nepřejmenovává.
        // Výjimka z trezoru = Nedostupny(KOD_VYJIMKA_TREZORU), ne NeocekavanaChyba (docs/24 nález 14)
        val znacka = trezor.znackaInstalace(p.prostredi)
        this.znacka = znacka
        if (znacka is Trezor.Nedostupny && znacka.kod == ERR_SEC_INTERACTION_NOT_ALLOWED) {
            return OtevreniVysledek.NedostupnaDoOdemceni
        }
        // 1b adresář (lstat; odkaz → chyba, bz N-c); adresář odvozuje core (bz N-l)
        when (val a = u.upravy.stavAdresare()) {
            StavAdresare.Citelny -> Unit
            StavAdresare.Neexistuje -> u.upravy.zalozAdresar()
            is StavAdresare.Necitelny -> throw ChybaSouboruException(a.kod, a.domena, a.pristup)
        }
        return otevriSoubor(pokus = 0)
    }

    private fun otevriSoubor(pokus: Int): OtevreniVysledek {
        // 2a příznak (kap. 6.3, [Q1 A])
        odkladani.nactiPriznak()?.let { prz ->
            cekaPriznak = prz.stav == StavPriznaku.ZJISTENO
            val trvala = { t: Throwable -> jeTrvalaChybaCteni(t, u.jeIos, p.chranenaDataDostupna) }
            val r = vyhodnotPriznak(prz, u.soubory, u.upravy, s, odkladani, haky.verze, u::otevriJenProCteni, trvala)
            when (r) {
                PoPriznaku.Pokracovat -> cekaPriznak = false
                PoPriznaku.Nepotvrzeno -> nepotvrzenePoskozeni = true
                is PoPriznaku.Odlozit -> return odloz(r.duvod, r.priznak)
            }
        }
        // 1c předkontrola bez zápisu + 6a Chybi
        val stav = PredkontrolaDb.proved(u.soubory, s, haky.verze)
        if (stav != StavSouboru.EXISTUJE && p.zalozeni == Zalozeni.NEZAKLADAT) {
            return OtevreniVysledek.Chybi(odkladani.odlozene(), stav == StavSouboru.PRAZDNY)
        }
        // 3 + 5 + 6b
        val brana = BranaDb(odkladani)
        val ted = p.hodiny.ted()
        val sprava = ZalozeniDb(
            ParametryDb(p.prostredi, p.rezim, Uuid.random().toString(), ted),
            povolitZalozeni = p.zalozeni == Zalozeni.ZALOZIT,
            ocekavanyRezim = p.rezim,
            kryti = Snimek.PredMigraci(
                Snimkovac(u, s) { t -> jeTrvalaChybaCteni(t, u.jeIos, p.chranenaDataDostupna) },
            ),
            ted = p.hodiny::ted,
            verze = haky.verze,
            migrace = haky.migrace ?: { d, z, na -> PokladnaDb.Schema.migrate(d, z, na).value },
            otisky = haky.otisky,
        )
        val d = otevriBezPredkontroly(u.tovarna, s, sprava) { brana.hlasPoskozeni(DuvodPoskozeni.SQLITE_CORRUPT) }
        if (brana.poskozeniPriOtevirani) {
            // Android onCorruption + úspěšné znovuotevření (op S5): zavřít, příznak ZJISTENO, krok 2a;
            // druhé onCorruption v témže otevření → rovnou odložit (op N7 2. kola)
            ZaviracDriveru(d, log).zavri()
            if (pokus > 0) return odloz(DuvodPoskozeni.SQLITE_CORRUPT, null)
            odkladani.zapisZjisteno(DuvodPoskozeni.SQLITE_CORRUPT)
            return otevriSoubor(pokus + 1)
        }
        return poOtevreni(d, sprava, brana)
    }

    /**
     * Kroky 4–9 nad otevřeným driverem. Při chybě se driver zavře právě jednou ([ZaviracDriveru]); brána
     * přejde z režimu otevírání ([BranaDb.spust]) až po posledním kroku, který může selhat – poškození
     * zjištěné dřív tak nenaplánuje zavření instance, která nevznikla (op S1, bz 5).
     */
    private fun poOtevreni(d: SqlDriver, sprava: ZalozeniDb, brana: BranaDb): OtevreniVysledek {
        val zavirac = ZaviracDriveru(d, log)
        try {
            val db = pokladnaDb(d)
            // 6b identita: u nové DB a bez migrace (jinak už v háku správy, kap. 3.3)
            sprava.overIdentitu(d)
            // 6c otisk schématu (docs/32 kap. 5.3): před quick_check a před jakýmkoli zápisem, i u právě založené DB;
            // neshoda = výjimka (driver zavře catch níže, reakce ji mapuje)
            overOtisk(d)
            // 4 quick_check: po migraci, dokud značka R5 trvá, nebo vždy; nad právě založenou DB ne
            val ceka = kontrolaPoMigraciCeka(db)
            val synchronne = sprava.provedena != null || ceka || p.kontrola == KontrolaDb.VZDY_SYNCHRONNE
            if (synchronne && !sprava.zalozeno) KontrolaIntegrity.quickCheck(d)
            val zapis = ZapisDb(d, db, u.tovarna::obnovPragmy, brana, PragmyDb.kontrola(u.tovarna))
            if (synchronne && ceka) {
                zapis.zapisovaTransakce { konfiguraceQueries.ulozitNastaveni(ZalozeniDb.KONTROLA_PO_MIGRACI, "0") }
            }
            val jednorazova = mutableListOf<UpozorneniPriOtevreni>()
            sprava.provedena?.let { jednorazova += UpozorneniPriOtevreni.Migrace(it.z, it.na, it.snimek) }
            if (nepotvrzenePoskozeni) {
                zapisNepotvrzene(db, zapis)?.let { jednorazova += it }
                // příznak až po commitu události (op N2): pád nebo chyba dřív → příště kontrola i audit znovu
                runCatching { odkladani.smazPriznak() }
                    .onSuccess { cekaPriznak = false }
                    .onFailure { log?.w { "Smazání příznaku po kontrole selhalo: ${it::class.simpleName}" } }
            }
            auditNeshodySchematuPoNaprave(zapis)
            // 7 klon a restart řady (docs/24 kap. 3): pod zámkem, v režimu otevírání brány (CORRUPT → odložení)
            haky.predKrokem7?.invoke(d)
            val k7 = KrokZarizeni(
                p.prostredi,
                trezor,
                odkladani,
                ZdrojDetekceDb(db, brana),
                zapis,
                p.hodiny::ted,
                u.jeIos,
                log,
            ).proved(znacka, sprava.zalozeno)
            haky.poKroku7?.invoke(d)
            // 8 obnova po pádu (T8)
            ObnovaPoPadu.proved(zapis, p.hodiny.ted())?.let { jednorazova += it }
            // 9
            val core = PokladnaCore(
                zaznam, p.prostredi, p.rezim, d, db, zapis, brana, odkladani, zavirac, p.hodiny::ted,
                jednorazova, p.logger, haky.kontrolaNaPozadi,
                trezor = trezor, uloziste = u, krok7 = k7,
                eet = p.eet, hodiny = p.hodiny, nastaveniFronty = haky.fronta,
                prodejBezBranyB2 = haky.prodejBezBranyB2, qrVProdukci = haky.qrVProdukci,
                cistVzhled = p.cistVzhled,
            )
            core.obnovOdvozenaUpozorneni() // ještě v režimu otevírání: CORRUPT → výjimka a odložení
            val obsluha = obsluhaVyjimek(log)
            brana.spust { RegistrDb.scope.launch(obsluha) { core.zavri() } }
            core.frontaImpl.spust() // až po posledním kroku, který může selhat (docs/28 kap. 6.1)
            if (!synchronne && !sprava.zalozeno) core.spustKontroluNaPozadi()
            return OtevreniVysledek.Ok(core, core.upozorneni.value)
        } catch (@Suppress("TooGenericExceptionCaught") t: Throwable) {
            // jakákoli chyba → zavřít rozpracované a předat dál
            zavirac.zavri()
            throw t
        }
    }

    /**
     * [Q1 A]: audit `POSKOZENI_NEPOTVRZENO` a jednorázové upozornění. Je-li s touto událostí v okně 30 dní
     * aspoň [PokladnaCore.OPAKOVANI_POCET] událostí, jednorázové se nevrací – trvalé `opakovane = true`
     * odvodí [PokladnaCore.obnovOdvozenaUpozorneni].
     */
    private fun zapisNepotvrzene(db: PokladnaDb, zapis: ZapisDb): UpozorneniPriOtevreni.PoskozeniNepotvrzeno? {
        val ted = p.hodiny.ted()
        val pocet = zapis.zapisovaTransakce {
            val pred = PokladnaCore.pocetNepotvrzenychVOkne(this, ted)
            val opakovane = pred + 1 >= PokladnaCore.OPAKOVANI_POCET
            udalostQueries.zapsat(ted, TypUdalosti.POSKOZENI_NEPOTVRZENO, if (opakovane) "opakovane=1" else null)
            pred + 1
        }
        return if (pocet >= PokladnaCore.OPAKOVANI_POCET) null else UpozorneniPriOtevreni.PoskozeniNepotvrzeno(false)
    }

    /**
     * Krok 6c: neshoda otisku schématu = [SchemaNeodpovidaException]. Kontrola otisku běží PŘED krokem 4
     * (`quick_check` po migraci / z konfigurace); při neshodě [OtiskSchematu.vynut] provede `quick_check` se stále
     * otevřeným driverem (poškození má přednost před neshodou), teprve pak hodí výjimku.
     */
    private fun overOtisk(d: SqlDriver) {
        haky.otisky?.let { OtiskSchematu.vynut(d, haky.verze, it) }
    }

    /**
     * Audit po nápravě neshody schématu (docs/32 kap. 5.3): otisk teď sedí a existuje záznam neshody → zápis
     * `udalost` + po commitu smazání záznamu. Typ [TypUdalosti.NESHODA_SCHEMATU] (rozhodnutí autora 16. 12. 2026,
     * varianta A, docs/32 kap. 5.6; `POSKOZENI_NEPOTVRZENO` by falešně zvedal „opakované poškození“), detail
     * `rozdilu=<n>;zjisteno=<cas>` (neplatný záznam → `null`). Chyba čtení záznamu otevření NEZASTAVÍ (evidence má
     * přednost): zaloguje se jen typ výjimky, audit se přeskočí a záznam zůstane; selhání smazání se také jen
     * zaloguje a audit se příště zopakuje.
     */
    private fun auditNeshodySchematuPoNaprave(zapis: ZapisDb) {
        val z = try {
            odkladani.nactiNeshoduSchematu()
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            log?.w { "Čtení záznamu neshody schématu selhalo: ${e::class.simpleName}" }
            null
        } ?: return
        val ted = p.hodiny.ted()
        val detail = if (z.cas != null && z.rozdilu != null) "rozdilu=${z.rozdilu};zjisteno=${z.cas}" else null
        zapis.zapisovaTransakce { udalostQueries.zapsat(ted, TypUdalosti.NESHODA_SCHEMATU, detail) }
        try {
            odkladani.smazNeshoduSchematu()
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            log?.w { "Smazání záznamu neshody schématu selhalo: ${e::class.simpleName}" }
        }
    }

    private fun kontrolaPoMigraciCeka(db: PokladnaDb): Boolean =
        db.konfiguraceQueries.nastaveni(ZalozeniDb.KONTROLA_PO_MIGRACI).executeAsOneOrNull().let {
            it != null &&
                it != "0"
        }

    private fun reakce(t: Throwable): OtevreniVysledek = when (val m = mapuj(t, u.jeIos, p.chranenaDataDostupna)) {
        is Mapovani.Odlozit -> {
            log?.e { "Poškození DB ${p.prostredi}: ${m.duvod}" }
            odloz(m.duvod, null)
        }

        Mapovani.ChybiPrazdny -> runCatching { OtevreniVysledek.Chybi(odkladani.odlozene(), true) }
            .getOrElse { OtevreniVysledek.ChybaIo(KodSqlite.IOERR) }

        is Mapovani.SchemaNeodpovida -> schemaNeodpovida(m)

        else -> m.naVysledek()
    }

    /**
     * Neshoda otisku schématu při `quick_check` v pořádku (driver je už zavřený; docs/32 kap. 5.3). Log jen počty
     * a nejvýš 10 sanitovaných názvů. PLAYGROUND: cesta poškození (odložení, nová DB). PRODUKCE: trvalý záznam
     * mimo DB a `SchemaNeodpovida`; selže-li zápis záznamu, výsledek zůstává stejný.
     */
    private fun schemaNeodpovida(m: Mapovani.SchemaNeodpovida): OtevreniVysledek {
        val n = m.neshoda
        log?.w {
            "Otevření DB ${p.prostredi}: schéma neodpovídá (chybí ${n.chybi.size}, navíc ${n.navic.size}, " +
                "změněno ${n.zmenene.size}): ${n.klice().take(MAX_NAZVU_V_LOGU).map(OtiskSchematu::sanitujNazev)}"
        }
        if (p.prostredi == EetEnvironment.PLAYGROUND) return odloz(DuvodPoskozeni.SCHEMA, null)
        try {
            odkladani.zapisNeshoduSchematu(p.hodiny.ted(), n.pocet)
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            log?.w { "Zápis záznamu neshody schématu selhal: ${e::class.simpleName}" }
        }
        return OtevreniVysledek.SchemaNeodpovida(m.verze, n.pocet)
    }

    /** Odložení pod zámkem se zavřeným driverem (kap. 6.3); chyba výpočtu cíle = I/O, nic se nepřesunulo. */
    private fun odloz(duvod: DuvodPoskozeni, priznak: Priznak?): OtevreniVysledek {
        val rozpracovany = priznak ?: runCatching { odkladani.nactiPriznak() }.getOrNull()
        return try {
            val (t, hotovo) = odkladani.odloz(
                duvod,
                rozpracovany?.takeIf { it.stav == StavPriznaku.ODKLADANI } ?: rozpracovany,
            )
            OtevreniVysledek.Poskozena(t, hotovo)
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            // mapuj() typ klasifikuje; nic nepropadne nezařazené
            when (val m = mapuj(e, u.jeIos, p.chranenaDataDostupna)) {
                is Mapovani.Odlozit, Mapovani.ChybiPrazdny -> OtevreniVysledek.ChybaIo(KodSqlite.IOERR)
                else -> m.naVysledek()
            }
        }
    }
}

/** Nejvýš tolik (sanitovaných) názvů objektů v logu neshody schématu. */
private const val MAX_NAZVU_V_LOGU = 10

private fun Mapovani.naVysledek(): OtevreniVysledek = when (this) {
    is Mapovani.ChybaIo -> OtevreniVysledek.ChybaIo(kod)
    Mapovani.NedostupnaDoOdemceni -> OtevreniVysledek.NedostupnaDoOdemceni
    is Mapovani.NovejsiSchema -> OtevreniVysledek.NovejsiSchema(verze)
    is Mapovani.MigraceSelhala -> OtevreniVysledek.MigraceSelhala(z, na)
    is Mapovani.NesouladProstredi -> OtevreniVysledek.NesouladProstredi(vDb)
    is Mapovani.NesouladRezimu -> OtevreniVysledek.NesouladRezimu(vDb)
    is Mapovani.NevhodnaPlatforma -> OtevreniVysledek.NevhodnaPlatforma(neshody)
    is Mapovani.SchemaNeodpovida -> OtevreniVysledek.SchemaNeodpovida(verze, neshoda.pocet)
    is Mapovani.NeocekavanaChyba -> OtevreniVysledek.NeocekavanaChyba(typ)
    is Mapovani.Odlozit, Mapovani.ChybiPrazdny -> error("řeší volající")
}

/** Obnova po pádu (krok 8, T8; docs/22 kap. 9): `PROBIHA` → `PRERUSENO` + audit za každý pokus, jedna transakce. */
internal object ObnovaPoPadu {
    fun proved(zapis: ZapisDb, ted: Long): UpozorneniPriOtevreni.PrerusenePokusy? {
        val n = zapis.zapisovaTransakce {
            val bezici = pokusQueries.vsechnyBezici().executeAsList()
            for (b in bezici) {
                udalostQueries.zapsat(
                    ted,
                    TypUdalosti.PRERUSENY_POKUS,
                    "pokus=${b.id};trzba=${b.trzba_id}",
                )
            }
            check(pokusQueries.prerusitBezici(ted).value == bezici.size.toLong()) {
                "Obnova po pádu: nesouhlasí počet pokusů"
            }
            bezici.size
        }
        return if (n > 0) UpozorneniPriOtevreni.PrerusenePokusy(n) else null
    }
}
