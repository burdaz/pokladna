package cz.ok3nko.pokladna.printing

import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.core.log.Tagy
import cz.ok3nko.pokladna.core.uctenka.TextovaUctenka
import cz.ok3nko.pokladna.core.uctenka.VydanaUctenka
import cz.ok3nko.pokladna.core.uctenka.VysledekUctenky
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.TimeSource
import cz.ok3nko.pokladna.core.uctenka.Uctenka as ObsahUctenky

/**
 * Stavový automat tisku (docs/47 kap. 8.3). V procesu běží nejvýš jedna úloha, mezi procesy ji hlídá [ZamekTisku].
 * Pořadí: kontroly → zámek → připojení → `ESC @` → teprve pak [VydavatelTisku.vydej] (jediný zápis do DB) → data →
 * dotisk. Na konci se spojení zavře, zámek uvolní a až potom se nastaví koncový stav.
 *
 * Tisk nesmí shodit proces: každá chyba skončí stavem [StavTisku.Chyba]. Do logu jdou jen druh, režim, fáze, počty,
 * doba, id tržby a typ chyby; nikdy adresa, název, obsah účtenky ani text výjimky.
 *
 * @param textyStranky popisky zkušební stránky z Compose resources
 */
@Suppress("TooManyFunctions", "LongParameterList") // kroky jednoho automatu a jeho porty
class TiskovaSluzba(
    private val transporty: List<TransportTisku>,
    private val uloziste: UlozisteTiskarny,
    private val zamek: ZamekTisku,
    private val kreslic: KreslicRastru,
    private val vydavatel: VydavatelTisku,
    private val podminky: PodminkyTisku,
    private val textyStranky: suspend () -> TextyZkusebniStranky,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    private val cas: TimeSource = TimeSource.Monotonic,
    logger: Logger? = null,
) {
    private val log = logger?.withTag(Tagy.TISK)

    /** Poslední pojistka: výjimka mimo automat neshodí proces (B4). */
    private val pojistka = CoroutineExceptionHandler { _, e -> log?.e { "Tisk: neošetřená ${e::class.simpleName}" } }

    private class Uloha(val zadani: ZadaniTisku) {
        val zrusit = MutableStateFlow(false)

        /** Úloha skončila a zbývá jí jen zapsat koncový stav; další smí začít, až ve [stav] opravdu je. */
        val dokonceno = MutableStateFlow(false)
        var vydana: VydanaUctenka? = null
        val zapsano get() = vydana?.zaznamenano == true
        var faze = "kontrola"
    }

    private val aktivni = MutableStateFlow<Uloha?>(null)
    private val mStav = MutableStateFlow<StavTisku>(StavTisku.Necinny)
    val stav: StateFlow<StavTisku> = mStav.asStateFlow()

    /** `false` = v procesu běží jiná úloha, nebo graf s [scope] už skončil (zkouška na iPhonu). */
    @Suppress("ReturnCount") // dvě vstupní podmínky
    fun tiskni(z: ZadaniTisku): Boolean {
        if (!scope.isActive) return false
        val predchozi = aktivni.value
        val uloha = Uloha(z)
        // obě podmínky: `tiskni` smí volat i pozorovatel koncového stavu a starý konec nesmí přepsat stav nové úlohy
        val volno = predchozi == null || (predchozi.dokonceno.value && !mStav.value.bezi())
        if (!volno || !aktivni.compareAndSet(predchozi, uloha)) return false
        mStav.value = StavTisku.Pripojovani(z)
        scope.launch(pojistka) { proved(uloha) }
        return true
    }

    /**
     * Zruší běžící úlohu. Po odeslání všech dat (dotisk) ukončí jen čekání na potvrzení konce u tiskárny, která
     * konec potvrzuje (UI tam „Zrušit“ nabízí); jinak už nic neudělá.
     */
    fun zrus() {
        aktivni.value?.zrusit?.value = true
    }

    /** Vlastník zadání uzavře koncový stav (K1). */
    fun potvrd(z: ZadaniTisku) {
        val s = mStav.value
        if ((s is StavTisku.Hotovo || s is StavTisku.Chyba) && z.stejne(s.zadani)) {
            mStav.compareAndSet(s, StavTisku.Necinny)
        }
    }

    private suspend fun proved(u: Uloha) {
        var konec: StavTisku = chyba(u, ChybaTisku.JINA)
        try {
            konec = prubeh(u)
        } catch (e: CancellationException) {
            konec = chyba(u, ChybaTisku.ZRUSENO)
            currentCoroutineContext().ensureActive()
            // cizí zrušení (knihovna), úloha sama zrušená není
            konec = chyba(u, ChybaTisku.JINA)
            log?.w { "Tisk: ${e::class.simpleName} (faze=${u.faze})" }
        } catch (@Suppress("TooGenericExceptionCaught") e: Throwable) {
            // záměrně i Error (B4): text výjimky může nést adresu, do logu jen typ
            log?.w { "Tisk: ${e::class.simpleName} (faze=${u.faze})" }
            konec = chyba(u, ChybaTisku.JINA)
        } finally {
            zaznamenej(u, konec)
            u.dokonceno.value = true
            mStav.value = konec
            aktivni.compareAndSet(u, null)
        }
    }

    private fun StavTisku.bezi() =
        this is StavTisku.Pripojovani || this is StavTisku.Odesilani || this is StavTisku.Dotisk

    private fun zaznamenej(u: Uloha, konec: StavTisku) {
        if (konec is StavTisku.Chyba) {
            log?.w { "Tisk: ${konec.druh} (faze=${u.faze}, zapsano=${konec.vydaniZapsano}${trzba(u.zadani)})" }
        }
    }

    private fun trzba(z: ZadaniTisku) = if (z is ZadaniTisku.Uctenka) ", trzba=${z.trzbaId.hodnota}" else ""

    private fun chyba(u: Uloha, druh: ChybaTisku) = StavTisku.Chyba(u.zadani, druh, u.zapsano, u.vydana)

    @Suppress("ReturnCount") // jedna kontrola = jeden návrat
    private suspend fun prubeh(u: Uloha): StavTisku {
        val profil = uloziste.nacti() ?: return chyba(u, ChybaTisku.BEZ_TISKARNY)
        log?.i { "Tisk: start (druh=${profil.druh}, rezim=${profil.rezim}${trzba(u.zadani)})" }
        zkontroluj(u.zadani, profil)?.let { return chyba(u, it) }
        val transport = transporty.first { it.druh == profil.druh }
        return zamek.pod { seSpojenim(u, profil, transport) } ?: chyba(u, ChybaTisku.TISKNE_JINDE)
    }

    /** Rychlé kontroly bez připojení a bez zápisu. */
    @Suppress("ReturnCount") // jedna kontrola = jeden návrat
    private suspend fun zkontroluj(z: ZadaniTisku, p: ProfilTiskarny): ChybaTisku? {
        if (z is ZadaniTisku.Uctenka && !p.overeno) return ChybaTisku.NEOVERENO
        podminky.over(p.druh)?.let { return it }
        val rastr = p.rezim == RezimTisku.RASTR
        if (transporty.none { it.druh == p.druh } || (rastr && !kreslic.podporovano)) {
            return ChybaTisku.NEPODPOROVANO_PLATFORMOU
        }
        // D1: délka se ověří před zápisem vydání, s rezervou na „KOPIE“
        val dlouha = z is ZadaniTisku.Uctenka && rastr &&
            kreslic.plan(z.nahled, p.sirkaBodu).vyska + REZERVA_RADKU > LIMIT_RADKU
        return if (dlouha) ChybaTisku.PRILIS_DLOUHA else null
    }

    private suspend fun seSpojenim(u: Uloha, p: ProfilTiskarny, transport: TransportTisku): StavTisku {
        u.faze = "pripojeni"
        var vysledek: VysledekPripojeni? = null
        try {
            pripoj(u, p, transport) { vysledek = it }
            val v = vysledek
            return when {
                u.zrusit.value -> chyba(u, ChybaTisku.ZRUSENO)

                v is VysledekPripojeni.Ok -> naSpojeni(u, p, v)

                v == null || v == VysledekPripojeni.Nedostupna -> chyba(u, ChybaTisku.NEDOSTUPNA)

                v == VysledekPripojeni.Nekompatibilni -> chyba(u, ChybaTisku.NEKOMPATIBILNI)

                else -> {
                    log?.w { "Tisk: připojení selhalo (${(v as? VysledekPripojeni.Chyba)?.typ})" }
                    chyba(u, ChybaTisku.JINA)
                }
            }
        } finally {
            (vysledek as? VysledekPripojeni.Ok)?.let { zavri(it.spojeni) }
        }
    }

    /**
     * Připojení s timeoutem a zrušením. Výsledek se ukládá uvnitř bloku ([nastav]): návratová hodnota
     * `withTimeoutOrNull` by hotové spojení mohla zahodit nezavřené.
     */
    private suspend fun pripoj(
        u: Uloha,
        p: ProfilTiskarny,
        transport: TransportTisku,
        nastav: (VysledekPripojeni) -> Unit,
    ) {
        withTimeoutOrNull(PRIPOJENI_MS) {
            coroutineScope {
                val pripojovani = launch {
                    // běžící hledání BLE ruší připojení (BLE i SPP) a zpomaluje přenos
                    transporty.forEach { it.zastavHledani() }
                    nastav(transport.pripoj(p))
                }
                val hlidac = launch {
                    u.zrusit.first { it }
                    pripojovani.cancel()
                }
                pripojovani.join()
                hlidac.cancel()
            }
        }
    }

    private suspend fun zavri(spojeni: PripojeniTisku) {
        withContext(NonCancellable) {
            withTimeoutOrNull(ZAVRENI_MS) {
                try {
                    spojeni.zavri()
                } catch (@Suppress("TooGenericExceptionCaught") e: Throwable) {
                    // zavření nesmí změnit výsledek tisku
                    log?.w { "Tisk: zavření spojení (${e::class.simpleName})" }
                }
            }
        }
    }

    @Suppress("ReturnCount") // cíl BLE → příprava → tisk
    private suspend fun naSpojeni(u: Uloha, profil: ProfilTiskarny, ok: VysledekPripojeni.Ok): StavTisku {
        val blok = Odesilac.blok(profil.paketB, ok.maxZapisB)
        log?.i { "Tisk: spojeno (blok=$blok, zabezpecene=${anoNe(ok.zabezpecene)})" }
        var p = profil
        if (p.druh == DruhPripojeni.BLE) {
            // bez cíle by se nedalo ověřit, kam se tiskne
            val zjisteny = ok.zjistenyBle ?: return chyba(u, ChybaTisku.NEKOMPATIBILNI)
            if (zjisteny != p.ble) {
                // D10: účtenka jen na ověřený cíl
                if (u.zadani is ZadaniTisku.Uctenka) {
                    uprav(p) { it.copy(overeno = false) }
                    return chyba(u, ChybaTisku.NEOVERENO)
                }
                p = p.sCilem(zjisteny)
                uprav(p) { it.sCilem(zjisteny) }
            }
        }
        val odesilac = Odesilac(ok.spojeni, blok, p.prodlevaMs, cas) { u.zrusit.value }
        priprav(u, p, odesilac)?.let { return it }
        return when (val z = u.zadani) {
            is ZadaniTisku.Uctenka -> tiskUctenky(u, z, p, odesilac, ok.spojeni)
            ZadaniTisku.ZkusebniStranka -> tiskStranky(u, p, odesilac, ok.spojeni)
        }
    }

    private fun anoNe(b: Boolean?) = when (b) {
        true -> "ano"
        false -> "ne"
        null -> "neznámo"
    }

    /**
     * Nulová výplň a `ESC @`; bez nich se nezapisuje vydání (D2, K2). U SPP vždy (docs/47 kap. 13.4, O2: po
     * useknutém konci nebo po zrušení může tiskárna ležet uprostřed příkazu a příznak se nespoléhá), u BLE podle
     * příznaku `mozneRozpracovano`. `null` = lze pokračovat.
     */
    private suspend fun priprav(u: Uloha, p: ProfilTiskarny, odesilac: Odesilac): StavTisku? {
        u.faze = "priprava"
        val davky = sequence {
            if (p.druh == DruhPripojeni.SPP || p.mozneRozpracovano) yield(EscPos.vypln())
            yield(EscPos.init())
        }
        return chybySpojeni(
            priChybe = { e ->
                val druh = if (e is ZapisOdmitnut) ChybaTisku.NEKOMPATIBILNI else ChybaTisku.NEDOSTUPNA
                chyba(u, druh)
            },
        ) {
            if (odesilac.posli(davky) is VysledekOdeslani.Zruseno) chyba(u, ChybaTisku.ZRUSENO) else null
        }
    }

    /**
     * Výjimky spojení (a watchdog) zpracuje [priChybe]; `RuntimeException` je chyba programu a probublá (B4).
     * `CancellationException` od knihovny při běžící úloze je taky chyba spojení.
     */
    private suspend fun <T> chybySpojeni(priChybe: (Exception) -> T, blok: suspend () -> T): T = try {
        blok()
    } catch (e: CancellationException) {
        currentCoroutineContext().ensureActive()
        priChybe(e)
    } catch (@Suppress("TooGenericExceptionCaught") e: RuntimeException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        log?.w { "Tisk: chyba spojení ${e::class.simpleName}" }
        priChybe(e)
    }

    @Suppress("ReturnCount") // zrušení před vydáním, po něm a výsledek vydání
    private suspend fun tiskUctenky(
        u: Uloha,
        z: ZadaniTisku.Uctenka,
        p: ProfilTiskarny,
        odesilac: Odesilac,
        spojeni: PripojeniTisku,
    ): StavTisku {
        if (u.zrusit.value) return chyba(u, ChybaTisku.ZRUSENO)
        u.faze = "vydani"
        val vysledek = withContext(NonCancellable) { vydej(u, z) }
        if (vysledek !is VysledekUctenky.Ok) return chyba(u, chybaVydani(vysledek))
        currentCoroutineContext().ensureActive()
        if (u.zrusit.value) return chyba(u, ChybaTisku.ZRUSENO)
        val vydana = vysledek.hodnota
        return odesli(u, p, odesilac, spojeni, obsah(vydana.uctenka, p)) { o, nepotvrzeny ->
            hotovo(u, vydana, o, nepotvrzeny)
        }
    }

    /** Výjimka zápisu = `null` (ZAPIS_VYDANI). */
    private suspend fun vydej(u: Uloha, z: ZadaniTisku.Uctenka): VysledekUctenky<VydanaUctenka>? = try {
        vydavatel.vydej(z.trzbaId, z.popisSortimentu).also {
            if (it is VysledekUctenky.Ok) u.vydana = it.hodnota
        }
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        log?.w { "Tisk: vydání selhalo (${e::class.simpleName})" }
        null
    }

    private fun chybaVydani(v: VysledekUctenky<VydanaUctenka>?) = when (v) {
        VysledekUctenky.LimitVydani -> ChybaTisku.LIMIT
        VysledekUctenky.Soubeh -> ChybaTisku.SOUBEH
        else -> ChybaTisku.ZAPIS_VYDANI
    }

    private fun hotovo(u: Uloha, v: VydanaUctenka, o: VysledekOdeslani.Odeslano, nepotvrzenyKonec: Boolean) =
        StavTisku.Hotovo(
            u.zadani,
            kopie = v.jeKopie,
            nouzove = !v.zaznamenano,
            dobaMs = o.dobaMs,
            vydana = v,
            nepotvrzenyKonec = nepotvrzenyKonec,
            blokB = o.blokB,
        )

    /** Tiskne se vydaná účtenka, ne náhled; proti limitu se už neporovnává. */
    private fun obsah(uctenka: ObsahUctenky, p: ProfilTiskarny): ObsahTisku = when (p.rezim) {
        RezimTisku.RASTR -> {
            val plan = kreslic.plan(uctenka, p.sirkaBodu)
            val rastr = EscPos.rastr(plan, p.sirkaBodu, p.prikazRastru, p.preskakovatPrazdne)
            ObsahTisku(rastr + EscPos.konec(), plan.vyska)
        }

        RezimTisku.TEXT_BEZ_DIAKRITIKY -> {
            val radky = TextovaUctenka.vykresliAscii(uctenka, p.znakuNaRadek).split('\n')
            ObsahTisku(EscPos.text(radky) + EscPos.konec(), radky.size)
        }
    }

    private suspend fun tiskStranky(
        u: Uloha,
        p: ProfilTiskarny,
        odesilac: Odesilac,
        spojeni: PripojeniTisku,
    ): StavTisku {
        val obsah = ZkusebniStranka.vytvor(p, textyStranky(), kreslic)
        return odesli(u, p, odesilac, spojeni, obsah) { o, nepotvrzeny ->
            val bps = (o.bajtu * MS_V_S / o.dobaMs.coerceAtLeast(1)).coerceIn(1L, BPS_MAX).toInt()
            uprav(p) { it.copy(zmerenoBps = bps) }
            StavTisku.Hotovo(
                u.zadani,
                kopie = false,
                nouzove = false,
                dobaMs = o.dobaMs,
                nepotvrzenyKonec = nepotvrzeny,
                blokB = o.blokB,
            )
        }
    }

    private suspend fun odesli(
        u: Uloha,
        p: ProfilTiskarny,
        odesilac: Odesilac,
        spojeni: PripojeniTisku,
        obsah: ObsahTisku,
        naKonci: suspend (VysledekOdeslani.Odeslano, nepotvrzenyKonec: Boolean) -> StavTisku,
    ): StavTisku {
        u.faze = "odesilani"
        // zapsáno už před daty: pokryje i zabití procesu uprostřed tisku; u SPP se příznak nepoužívá (výplň vždy)
        if (p.druh == DruhPripojeni.BLE) uprav(p) { it.copy(mozneRozpracovano = true) }
        mStav.value = StavTisku.Odesilani(u.zadani, 0, obsah.radku)
        val vysledek = chybySpojeni<VysledekOdeslani?>(priChybe = { null }) {
            odesilac.posli(obsah.davky) { mStav.value = StavTisku.Odesilani(u.zadani, it, obsah.radku) }
        }
        return when (vysledek) {
            null -> chyba(u, ChybaTisku.PRERUSENO)

            is VysledekOdeslani.Zruseno -> {
                // jen zápis s odezvou potvrdil, že dopsaný pruh a ESC @ přijal modul tiskárny; bez odezvy mohou při
                // zavření zůstat ve frontě telefonu, další úloha proto začne výplní (docs/47 kap. 13.4 O2, 13.6)
                if (vysledek.dopsano && p.druh == DruhPripojeni.BLE && p.ble?.sOdezvou == true) {
                    uprav(p) { it.copy(mozneRozpracovano = false) }
                }
                chyba(u, ChybaTisku.ZRUSENO)
            }

            is VysledekOdeslani.Odeslano -> dotisk(u, p, spojeni, obsah, vysledek, naKonci)
        }
    }

    /**
     * Po odeslání dat: u transportu, který čte (SPP), čeká na potvrzení konce ([CekaniNaKonec]), jinak jen na dobu
     * tisku. Pak ještě `dotiskNavicMs`, spojení je po celou dobu otevřené.
     */
    @Suppress("ReturnCount") // chyba spojení a běžný konec
    private suspend fun dotisk(
        u: Uloha,
        p: ProfilTiskarny,
        spojeni: PripojeniTisku,
        obsah: ObsahTisku,
        vysledek: VysledekOdeslani.Odeslano,
        naKonci: suspend (VysledekOdeslani.Odeslano, nepotvrzenyKonec: Boolean) -> StavTisku,
    ): StavTisku {
        u.faze = "dotisk"
        val prijem = spojeni.prijem
        // „Zrušit“ platí jen tam, kde ho UI v dotisku nabízí; pozdní zrušení z odesílání se zahodí (data už odešla)
        val zrusitelne = prijem != null && p.potvrzujeKonec
        u.zrusit.value = false
        mStav.value = StavTisku.Dotisk(u.zadani, cekaNaPotvrzeni = zrusitelne)
        log?.i { "Tisk: odesláno (radku=${obsah.radku}, bajtu=${vysledek.bajtu}, doba=${vysledek.dobaMs} ms)" }
        val zruseno = { zrusitelne && u.zrusit.value }
        val cekani = CekaniNaKonec(cas)
        val konec = cekejNaKonec(cekani, p, spojeni, prijem, vysledek, dotiskMs(p.rezim, obsah.radku), zruseno)
            ?: return chyba(u, ChybaTisku.PRERUSENO)
        val dal = konec != KonecUlohy.UKONCENO_OBSLUHOU && !zruseno() && !cekani.socketZavren
        if (dal) delay(p.dotiskNavicMs.toLong())
        // příznak rozpracování zůstane, další úloha začne výplní
        if (!spojeni.spojeno) {
            log?.w { "Tisk: spojení se rozpadlo během dotisku" }
            return chyba(u, ChybaTisku.PRERUSENO)
        }
        // až po dotisku: do té doby mohou být data v bufferu a konec procesu by je utrhl
        if (p.druh == DruhPripojeni.BLE) uprav(p) { it.copy(mozneRozpracovano = false) }
        nauc(p, konec)
        val nepotvrzeny = konec == KonecUlohy.UKONCENO_OBSLUHOU ||
            (konec == KonecUlohy.NEPOTVRZENO && p.potvrzujeKonec)
        return naKonci(vysledek, nepotvrzeny)
    }

    /** Učení `potvrzujeKonec` z každé úlohy; zrušení obsluhou ani transport bez čtení ho nemění. */
    private suspend fun nauc(p: ProfilTiskarny, konec: KonecUlohy) {
        when (konec) {
            KonecUlohy.POTVRZENO -> if (!p.potvrzujeKonec) uprav(p) { it.copy(potvrzujeKonec = true) }
            KonecUlohy.NEPOTVRZENO -> if (p.potvrzujeKonec) uprav(p) { it.copy(potvrzujeKonec = false) }
            KonecUlohy.UKONCENO_OBSLUHOU, KonecUlohy.BEZ_DOTAZU -> Unit
        }
    }

    /** `null` = chyba spojení při čekání (výjimku už zaznamenal [chybySpojeni]). */
    @Suppress("LongParameterList")
    private suspend fun cekejNaKonec(
        cekani: CekaniNaKonec,
        p: ProfilTiskarny,
        spojeni: PripojeniTisku,
        prijem: PrijemTisku?,
        vysledek: VysledekOdeslani.Odeslano,
        dobaTiskuMs: Long,
        zruseno: () -> Boolean,
    ): KonecUlohy? = chybySpojeni<KonecUlohy?>(priChybe = { null }) {
        if (prijem == null) {
            // po větších blocích mohou data ještě ležet v modulu a odpojení by useklo konec (docs/47 kap. 13.7)
            val velkyBlok = p.druh == DruhPripojeni.BLE && vysledek.blokB > ProfilTiskarny.PAKET_BLE
            delay(if (velkyBlok) maxOf(dobaTiskuMs, rezerva(vysledek)) else dobaTiskuMs)
            return@chybySpojeni KonecUlohy.BEZ_DOTAZU
        }
        val limit = if (p.potvrzujeKonec) limitPotvrzeni(vysledek.bajtu) else rezerva(vysledek)
        // čeká se nejméně dobu tisku (spodní mez), i bez odpovědi; „Zrušit“ ji zkrátí
        val konec = cekani.over(spojeni, prijem, limit, dobaTiskuMs, zruseno)
        log?.i { "Tisk: konec $konec (prijato=${cekani.prijato}, cekaniMs=${cekani.cekaniMs})" }
        konec
    }

    /** Tiskárna, která už odpověděla: nejvýš `min(20 s, 3 s + bajtů / 2 kB/s)`. */
    private fun limitPotvrzeni(bajtu: Int): Long =
        minOf(LIMIT_POTVRZENI_MAX_MS, LIMIT_POTVRZENI_ZAKLAD_MS + bajtu * MS_V_S / LIMIT_POTVRZENI_BPS)

    /** Rezerva podle objemu pro tiskárnu, která neodpovídá: `clamp(bajtů / R_MIN − doba zápisu, 1 s, 10 s)`. */
    private fun rezerva(v: VysledekOdeslani.Odeslano): Long =
        (v.bajtu * MS_V_S / R_MIN_BPS - v.dobaMs).coerceIn(REZERVA_MIN_MS, REZERVA_MAX_MS)

    /** Doba, než tiskárna dotiskne: výška / 8 bodů na mm / 60 mm/s, nejvýš 5 s. */
    private fun dotiskMs(rezim: RezimTisku, radku: Int): Long {
        val bodu = if (rezim == RezimTisku.RASTR) radku else radku * BODU_NA_RADEK_TEXTU
        return (bodu * MS_V_S / BODU_ZA_S).coerceAtMost(DOTISK_MAX_MS)
    }

    /**
     * Změna profilu vždy nad čerstvě načteným a jen pro tutéž tiskárnu (souběžná změna ani zapomenutí se nepřepíše).
     * Selhání tisk nezastaví.
     */
    private suspend fun uprav(puvodni: ProfilTiskarny, zmena: (ProfilTiskarny) -> ProfilTiskarny) {
        try {
            val ulozeno = uloziste.uprav { aktualni ->
                val stejna = aktualni.adresa == puvodni.adresa && aktualni.druh == puvodni.druh
                if (stejna) zmena(aktualni) else null
            }
            if (!ulozeno) log?.w { "Tisk: profil se neuložil" }
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            log?.w { "Tisk: profil se neuložil (${e::class.simpleName})" }
        }
    }

    private companion object {
        const val PRIPOJENI_MS = 12_000L
        const val ZAVRENI_MS = 5_000L
        const val LIMIT_RADKU = 40_000
        const val REZERVA_RADKU = 200
        const val BODU_ZA_S = 480L // 8 bodů/mm × 60 mm/s
        const val BODU_NA_RADEK_TEXTU = 30
        const val DOTISK_MAX_MS = 5_000L
        const val MS_V_S = 1000L
        const val BPS_MAX = 100_000_000L
        const val LIMIT_POTVRZENI_MAX_MS = 20_000L
        const val LIMIT_POTVRZENI_ZAKLAD_MS = 3_000L
        const val LIMIT_POTVRZENI_BPS = 2_000L
        const val R_MIN_BPS = 4_000L
        const val REZERVA_MIN_MS = 1_000L
        const val REZERVA_MAX_MS = 10_000L
    }
}
