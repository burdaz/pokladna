package cz.ok3nko.pokladna.obnova

import co.touchlab.kermit.Logger
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.zaloha.ObnovaVysledek
import cz.ok3nko.pokladna.core.zaloha.VysledekObnovy
import cz.ok3nko.pokladna.export.CteniSouboru
import cz.ok3nko.pokladna.export.SouboryExportu
import cz.ok3nko.pokladna.export.VybraneUmisteni
import cz.ok3nko.pokladna.pozadi.ObnovaBeh
import cz.ok3nko.pokladna.pozadi.ObnovaRelace
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.concurrent.Volatile
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** Časový limit čtení vybraného souboru (jako ověření v `TokUlozeni`). */
private val LIMIT_CTENI = 60.seconds

/** Typ chyby čtení při vypršení časového limitu (interní, jen mezi [SpravceObnovy.precti] a mapováním). */
private const val TYP_VYPRSELO = "Vyprselo"

/** Odpověď obsluhy na „Je čas tohoto telefonu správný?“ (docs/43 kap. 2.8). */
enum class OdpovedCasu { NEZODPOVEZENO, ANO, NE }

/** Stav obnovy ze zálohy; žije v [SpravceObnovy] (aplikační scope), ne ve ViewModelu. */
sealed interface StavObnovy {
    /** Nic neběží; čeká se na výběr souboru. */
    data object Klid : StavObnovy

    /**
     * Čte se a ověřuje vybraný soubor (nebo se uklízí po zrušení). Každá instance je jedinečná: výsledek zastaralé
     * úlohy ji nenahradí, pokud mezitím nastal jiný přechod (porovnává se identita).
     */
    class Cte : StavObnovy {
        override fun toString() = "StavObnovy.Cte"
    }

    /** Náhled ověřené zálohy čeká na potvrzení. [nahled] obsahuje celý IBAN a EIČ: jen na obrazovku. */
    class Nahled(val nahled: NahledUi, val cas: OdpovedCasu = OdpovedCasu.NEZODPOVEZENO) : StavObnovy {
        override fun toString() = "StavObnovy.Nahled"
    }

    /** Běží výměna databáze; nejde odejít ani začít znovu. */
    data object Obnovuje : StavObnovy

    /** [produkce] = záloha (a DB) je z ostrého provozu: čeká volba čísla zařízení; v playgroundu se Z nevolí. */
    class Hotovo(val vysledek: VysledekObnovy, val produkce: Boolean = true, val cekajici: Long = 0) : StavObnovy {
        override fun toString() = "StavObnovy.Hotovo"
    }

    class Chyba(val chyba: ChybaObnovy) : StavObnovy {
        override fun toString() = "StavObnovy.Chyba($chyba)"
    }
}

/**
 * Obnova ze zálohy v aplikačním scope (docs/43 kap. 2.3, 6.3 Z3c): výběr souboru, náhled a výměna běží mimo
 * `ViewModel`, takže je nepřeruší otočení ani opuštění obrazovky. Stav jde jen přes atomické přechody
 * (`compareAndSet`): druhé ťuknutí nic nespustí. Výměnu (`obnov`) provede [relace] pod zámkem relace a po **každém**
 * výsledku DB znovu otevře. Do logu jen typy výsledků; soubor, jeho obsah ani názvy se nelogují.
 */
@Suppress("TooManyFunctions") // akce obrazovky obnovy a jejich úlohy na jednom místě
class SpravceObnovy internal constructor(
    private val obnova: ObnovaPristup,
    private val soubory: SouboryExportu,
    private val relace: ObnovaRelace,
    private val scope: CoroutineScope,
    private val logger: Logger? = null,
    private val io: CoroutineDispatcher = Dispatchers.Default,
    private val limitCteni: Duration = LIMIT_CTENI,
    private val dokonceni: DokonceniNaPozadi = DokonceniNaPozadi.Zadne,
) {
    private val stavFlow = MutableStateFlow<StavObnovy>(StavObnovy.Klid)
    val stav: StateFlow<StavObnovy> = stavFlow.asStateFlow()

    private val certifikatKrokFlow = MutableStateFlow(false)

    /** Po potvrzení výsledku čeká druhý krok „Importujte certifikát“ (sám se ukáže až po volbě čísla zařízení). */
    val certifikatKrok: StateFlow<Boolean> = certifikatKrokFlow.asStateFlow()

    /**
     * Obsluha potvrdila výsledek ([Zvolit číslo zařízení]): od teď se může ukázat dialog volby Z a po něm krok s
     * certifikátem. Výsledek se zahodí (stav `Klid`).
     */
    fun potvrdVysledek() {
        if (stavFlow.value is StavObnovy.Hotovo) {
            certifikatKrokFlow.value = true
            zrusit()
        }
    }

    /** Krok s certifikátem skončil ([Importovat certifikát], [Později]) nebo není třeba. */
    fun zavritCertifikatKrok() {
        certifikatKrokFlow.value = false
    }

    /** Úloha čtení souboru nebo úklidu (jen ta jde zrušit); výměna se neruší. */
    @Volatile
    private var cteni: Job? = null

    /** Obsluha vybrala soubor ([umisteni] `null` = výběr zrušen, nic se nemění). Spustí se jen z `Klid`/`Chyba`. */
    fun vybrano(umisteni: VybraneUmisteni?) {
        if (umisteni == null) return
        val s = stavFlow.value
        val cte = StavObnovy.Cte()
        val volne = s is StavObnovy.Klid || s is StavObnovy.Chyba
        if (!volne || !stavFlow.compareAndSet(s, cte)) return
        cteni = scope.launch { nactiSoubor(umisteni, cte) }
    }

    /** Výsledek se zapíše jen tehdy, je-li stav stále [cte]: zrušení mezitím úlohu zneplatnilo. */
    private suspend fun nactiSoubor(umisteni: VybraneUmisteni, cte: StavObnovy.Cte) {
        val vysledek = try {
            nactiVysledek(umisteni)
        } catch (e: CancellationException) {
            // zrušení čtení (Zrušit): úklid a stav řeší [zrusit]
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            logger?.w { "obnova nacteni vyjimka=${e::class.simpleName}" }
            uklidBezpecne()
            StavObnovy.Chyba(ChybaObnovy(DruhChybyObnovy.CHYBA))
        }
        stavFlow.compareAndSet(cte, vysledek)
    }

    private suspend fun nactiVysledek(umisteni: VybraneUmisteni): StavObnovy {
        // předchozí kopie (po chybě) se nikdy nenechá ležet
        uklidBezpecne()
        return when (val c = precti(umisteni)) {
            is CteniSouboru.Ok -> nactiZip(c.bajty)

            CteniSouboru.PrilisVelky -> StavObnovy.Chyba(ChybaObnovy(DruhChybyObnovy.SOUBOR_PRILIS_VELKY))

            CteniSouboru.NeplatnyCil -> StavObnovy.Chyba(ChybaObnovy(DruhChybyObnovy.SOUBOR_NEPRECTEN))

            is CteniSouboru.Chyba -> {
                val vyprselo = c.typ == TYP_VYPRSELO
                StavObnovy.Chyba(
                    ChybaObnovy(if (vyprselo) DruhChybyObnovy.CASOVY_LIMIT else DruhChybyObnovy.SOUBOR_NEPRECTEN),
                )
            }
        }
    }

    /**
     * Čtení jako v `TokUlozeni`: samostatná úloha na [io] s limitem 64 MiB (`precti` čte nejvýš limit + 1 B) a
     * časovým limitem; blokující čtení nezdrží [zrusit] ani stav, pozdní výsledek se zahodí a zrušená úloha se uvolní.
     */
    private suspend fun precti(umisteni: VybraneUmisteni): CteniSouboru {
        val cteni = scope.async(io) { ctiBezpecne(umisteni) }
        return try {
            withTimeout(limitCteni) { cteni.await() }
        } catch (@Suppress("SwallowedException") e: TimeoutCancellationException) {
            cteni.cancel()
            CteniSouboru.Chyba(TYP_VYPRSELO)
        } catch (e: CancellationException) {
            cteni.cancel()
            throw e
        }
    }

    /** Výjimka (i nedostatek paměti) se zachytí uvnitř úlohy; do logu jen typ. */
    private suspend fun ctiBezpecne(umisteni: VybraneUmisteni): CteniSouboru = try {
        soubory.precti(umisteni)
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught") e: Throwable) {
        logger?.w { "obnova cteni vyjimka=${e::class.simpleName}" }
        if (e::class.simpleName == "OutOfMemoryError") CteniSouboru.PrilisVelky else CteniSouboru.Chyba("Vyjimka")
    }

    private suspend fun nactiZip(bajty: ByteArray): StavObnovy {
        val v = try {
            obnova.nacti(bajty)
        } finally {
            // nešifrovaná data zálohy v paměti nenechávat ani po výjimce nebo zrušení
            bajty.fill(0)
        }
        logger?.i { "obnova nacteni: ${v::class.simpleName}" }
        return when (v) {
            is ObnovaVysledek.Ok -> StavObnovy.Nahled(v.hodnota)
            else -> StavObnovy.Chyba(v.naChybu(priObnove = false))
        }
    }

    /**
     * Odpověď na „Je čas tohoto telefonu správný?“. Ano = `potvrdCasTelefonu` v jádru; Ne = obsluha má nastavit čas
     * a vybrat zálohu znovu (kopie se smaže přes [zrusit]).
     */
    fun odpovezCas(ano: Boolean) {
        val s = stavFlow.value as? StavObnovy.Nahled
        if (s == null || s.cas != OdpovedCasu.NEZODPOVEZENO) return
        if (ano) {
            val cte = StavObnovy.Cte()
            if (stavFlow.compareAndSet(s, cte)) cteni = scope.launch { potvrdCas(s, cte) }
        } else {
            stavFlow.compareAndSet(s, StavObnovy.Nahled(s.nahled, OdpovedCasu.NE))
        }
    }

    private suspend fun potvrdCas(puvodni: StavObnovy.Nahled, cte: StavObnovy.Cte) {
        val vysledek = try {
            val v = obnova.potvrdCasTelefonu()
            if (v is ObnovaVysledek.Ok) {
                StavObnovy.Nahled(puvodni.nahled, OdpovedCasu.ANO)
            } else {
                uklidBezpecne()
                StavObnovy.Chyba(v.naChybu(priObnove = false))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            logger?.w { "obnova cas vyjimka=${e::class.simpleName}" }
            uklidBezpecne()
            StavObnovy.Chyba(ChybaObnovy(DruhChybyObnovy.CHYBA))
        }
        stavFlow.compareAndSet(cte, vysledek)
    }

    /**
     * Spustí výměnu databáze. Jen z `Nahled`; [udajeSpravne] = zaškrtnuté „Údaje a číslo účtu jsou správné“ a u
     * náhledu s [NahledUi.casTelefonuDoUvahy] musí být čas potvrzen. Druhé ťuknutí (stav už je `Obnovuje`) nic neudělá.
     */
    fun obnov(udajeSpravne: Boolean) {
        val s = stavFlow.value as? StavObnovy.Nahled ?: return
        val casOk = !s.nahled.casTelefonuDoUvahy || s.cas == OdpovedCasu.ANO
        if (!udajeSpravne || !casOk || !stavFlow.compareAndSet(s, StavObnovy.Obnovuje)) return
        scope.launch { proved(s.nahled) }
    }

    private suspend fun proved(nahled: NahledUi) {
        var vysledek: StavObnovy = StavObnovy.Chyba(ChybaObnovy(DruhChybyObnovy.CHYBA_PRI_OBNOVE, poVymene = true))
        try {
            // výměna DB je nejdelší a nejcitlivější krok: na iOS pod systémovou úlohou na pozadí (Android: beze změny)
            vysledek = mapuj(dokonceni.pod { relace.sObnovou { obnova.obnov() } }, nahled)
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            logger?.w { "obnova vyjimka=${e::class.simpleName}" }
        } finally {
            // po každém výsledku i zrušení: kopie nesmí zůstat; stav se nastaví, ať proces skončí jakkoli
            withContext(NonCancellable) {
                uklidBezpecne()
                stavFlow.value = vysledek
            }
        }
    }

    /** `null` = DB tohoto sestavení není povolená, výměna se nespustila. */
    private fun mapuj(beh: ObnovaBeh<ObnovaVysledek<VysledekObnovy>>?, nahled: NahledUi): StavObnovy {
        if (beh == null) return StavObnovy.Chyba(ChybaObnovy(DruhChybyObnovy.NEPODPOROVANO))
        val v = beh.hodnota
        logger?.i { "obnova vysledek: ${v::class.simpleName} otevreno=${beh.otevreno}" }
        return when {
            // záloha je v telefonu, ale evidence se neotevřela: „Obnoveno“ by lhalo
            v is ObnovaVysledek.Ok && !beh.otevreno ->
                StavObnovy.Chyba(ChybaObnovy(DruhChybyObnovy.EVIDENCE_NEOTEVRENA, poVymene = true))

            v is ObnovaVysledek.Ok ->
                StavObnovy.Hotovo(v.hodnota, nahled.prostredi == EetEnvironment.PRODUKCE, nahled.ceka)

            else -> v.naChybu(priObnove = true).let {
                StavObnovy.Chyba(ChybaObnovy(it.druh, it.chybiMb, poVymene = true))
            }
        }
    }

    /**
     * Zrušení náhledu, opuštění obrazovky nebo „Vybrat znovu“: zruší čtení, smaže kopii a teprve potom vrátí `Klid`
     * (do té doby je stav `Cte`, takže nový výběr nesmaže úklid ze zrušení). Za běhu výměny (`Obnovuje`) se nedá
     * odejít (vrací `false`).
     */
    fun zrusit(): Boolean {
        val s = stavFlow.value
        val uklizeni = StavObnovy.Cte()
        if (s is StavObnovy.Obnovuje || !stavFlow.compareAndSet(s, uklizeni)) return false
        val stary = cteni
        cteni = scope.launch {
            stary?.cancelAndJoin()
            uklidBezpecne()
            stavFlow.compareAndSet(uklizeni, StavObnovy.Klid)
        }
        return true
    }

    private suspend fun uklidBezpecne() {
        try {
            obnova.uklid()
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            logger?.w { "obnova uklid vyjimka=${e::class.simpleName}" }
        }
    }
}
