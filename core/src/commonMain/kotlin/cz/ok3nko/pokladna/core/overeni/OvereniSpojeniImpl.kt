package cz.ok3nko.pokladna.core.overeni

import co.touchlab.kermit.Logger
import cz.ok3nko.eet.api.DruhFaultu
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.api.EetResult
import cz.ok3nko.eet.model.TrzbaHlavicka
import cz.ok3nko.eet.odesilani.DruhChybyPripravy
import cz.ok3nko.eet.odesilani.EetOdesilac
import cz.ok3nko.eet.odesilani.OdeslaniVysledek
import cz.ok3nko.eet.odesilani.Priprava
import cz.ok3nko.eet.odesilani.PripravenaZprava
import cz.ok3nko.pokladna.core.db.BranaDb
import cz.ok3nko.pokladna.core.db.DbZavrenaException
import cz.ok3nko.pokladna.core.db.PokladnaDb
import cz.ok3nko.pokladna.core.db.ZapisDb
import cz.ok3nko.pokladna.core.fronta.CertifikatPokusu
import cz.ok3nko.pokladna.core.fronta.Lhuty
import cz.ok3nko.pokladna.core.fronta.PodpisProcesu
import cz.ok3nko.pokladna.core.fronta.PodpisVysledek
import cz.ok3nko.pokladna.core.fronta.PolitikaProstredi
import cz.ok3nko.pokladna.core.log.Tagy
import cz.ok3nko.pokladna.core.model.Pokladna
import cz.ok3nko.pokladna.core.model.TypUdalosti
import cz.ok3nko.pokladna.core.platform.ParametryEet
import cz.ok3nko.pokladna.core.prodej.DataTrzby
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException

/**
 * [OvereniSpojeni] nad DB jedné instance `core`. Nic z číselné řady, `trzba` ani `pokus_odeslani` se nepoužije ani
 * nezapíše; jediný zápis je audit `OVERENI_SPOJENI` (trigger `udalost_overeni_spojeni`, tvar
 * `vysledek=<V>[;kod=<k>];cert=<id>[;uuid=<uuid>]`).
 *
 * Údaje Dat: EIČ, `id_jednotky`, `id_pokl` z pokladny v DB; `porad_cis` = [PORAD_CIS] (ne číslo z řady, nikdy nekoliduje
 * s `RRZNNNNNNN`), `dat_trzby` = `dat_odesl`, `celk_trzba` = [CELKEM_HALERE].
 *
 * Mapování na hodnoty `V` triggeru: kód 0 = `OK`; `test` mimo prostředí = `PROSTREDI`; kladný kód = `ODMITNUTO`;
 * −1…−999 a 8 = `DOCASNA_CHYBA`; SOAP Fault `Server` = `NEDORUCENO` a ostatní Faulty = `NEPLATNA_ODPOVED` (Fault nemá
 * kód, který `ODMITNUTO`/`DOCASNA_CHYBA` vyžadují); chyba přípravy zprávy = `LOKALNI_CHYBA`; výjimka z `odesli` =
 * `PRERUSENO`.
 *
 * @param povoleno B-2 pro ověřovací zprávu; produkce [PolitikaProstredi.overeniPovoleno], jinak jen testy
 */
@Suppress("LongParameterList") // závislosti služby; sestavuje je jediné místo (PokladnaCore)
internal class OvereniSpojeniImpl(
    private val prostredi: EetEnvironment,
    private val zapis: ZapisDb,
    private val brana: BranaDb,
    private val db: PokladnaDb,
    private val p: ParametryEet,
    private val podpis: PodpisProcesu,
    private val ted: () -> Long,
    private val casFs: () -> Long?,
    private val realnyCas: () -> Long,
    private val uuid: () -> String,
    logger: Logger?,
    private val povoleno: (EetEnvironment) -> Boolean = PolitikaProstredi::overeniPovoleno,
) : OvereniSpojeni {
    private val log = logger?.withTag(Tagy.EET)

    /** Ověření se řadí za sebe (jedno rozpracované na DB). */
    private val zamek = Mutex()

    override suspend fun overSpojeni(): VysledekOvereniSpojeni {
        // B-2 před jakýmkoli I/O: do fáze 5 se v PRODUKCI nevytvoří odesílač ani podepisovač
        if (!povoleno(prostredi)) return VysledekOvereniSpojeni.Zavreno
        return zamek.withLock { zachyt { postup() } }.also { log?.i { "Ověření spojení: ${it::class.simpleName}" } }
    }

    @Suppress("TooGenericExceptionCaught") // hranice služby: nikdy nehází kromě zrušení volajícího
    private suspend fun zachyt(blok: suspend () -> VysledekOvereniSpojeni): VysledekOvereniSpojeni = try {
        blok()
    } catch (e: CancellationException) {
        throw e
    } catch (e: DbZavrenaException) {
        VysledekOvereniSpojeni.DbNedostupna(brana.zdravi.value)
    } catch (e: Exception) {
        log?.w { "Ověření spojení selhalo: ${e::class.simpleName}" }
        VysledekOvereniSpojeni.Chyba(e::class.simpleName ?: "?")
    }

    private class Podklad(val pokladna: Pokladna?, val cert: CertifikatPokusu?)

    @Suppress("ReturnCount") // postupné kontroly před odesláním
    private suspend fun postup(): VysledekOvereniSpojeni {
        val podklad = withContext(zapis.dispatcher) { brana.operace { brana.hlidej { db.podklad() } } }
        val pokladna = podklad.pokladna ?: return VysledekOvereniSpojeni.Nenakonfigurovano
        val cert = podklad.cert ?: return VysledekOvereniSpojeni.CertifikatChybi
        val datOdesl = realnyCas()
        if (!certifikatPouzitelny(cert, datOdesl)) return VysledekOvereniSpojeni.CertifikatNepouzitelny
        val dataXml = DataTrzby.sestav(pokladna, PORAD_CIS, datOdesl, CELKEM_HALERE)
            ?: return lokalni(cert, DruhChybyPripravy.SESTAVENI)
        val odesilac = odesilac() ?: return VysledekOvereniSpojeni.Zavreno
        val h = TrzbaHlavicka(uuid(), datOdesl, prvniZaslani = true, overeni = true)
        val zprava = when (val pr = podpis.priprav { priprav(odesilac, cert, h, dataXml) }) {
            is PodpisVysledek.Ok -> when (val r = pr.priprava) {
                is Priprava.Ok -> r.zprava
                is Priprava.Chyba -> return lokalni(cert, r.druh)
            }

            // limit, zaseknutý předchozí podpis nebo výjimka podepisovače (jen typ, zpráva může nést alias)
            else -> return lokalni(cert, DruhChybyPripravy.PODPIS)
        }
        if (!zprava.jeCerstva()) return lokalni(cert, DruhChybyPripravy.SESTAVENI)
        return odesli(odesilac, zprava, cert, pokladna.mezniDobaMs)
    }

    private fun PokladnaDb.podklad(): Podklad = Podklad(
        konfiguraceQueries.pokladna().executeAsOneOrNull()?.let {
            Pokladna(it.eic_popl, it.id_jednotky.toInt(), it.id_pokl, it.cislo_zarizeni.toInt(), it.mezni_doba_ms)
        },
        certifikatQueries.aktivni().executeAsOneOrNull()
            ?.let { CertifikatPokusu(it.id, it.alias, it.der, it.platny_od, it.platny_do, it.otisk_sha256) },
    )

    /** Jako první pokus fronty (docs/28 kap. 6.3): platnost s rezervou a alias svázaný s prostředím a otiskem. */
    private fun certifikatPouzitelny(cert: CertifikatPokusu, datOdesl: Long): Boolean =
        cert.platnyOd <= datOdesl &&
            cert.platnyDo > Lhuty.tedRef(ted(), casFs(), null) + Lhuty.REZERVA_PLATNOSTI_S &&
            PolitikaProstredi.aliasOdpovida(cert.alias, cert.otiskSha256, prostredi)

    @Suppress("TooGenericExceptionCaught", "ReturnCount") // továrna líně staví HTTP klient; viz FrontaEet
    private fun odesilac(): EetOdesilac? = try {
        p.odesilace.vytvor(prostredi).takeIf { it.prostredi == prostredi }
    } catch (e: CancellationException) {
        throw e
    } catch (e: IllegalArgumentException) {
        log?.w { "Odesílač nepovolen: ${e::class.simpleName}" }
        null
    }

    /** Blokující podpis (AndroidKeyStore = IPC) běží v [PodpisProcesu], sdíleném s frontou. */
    private fun priprav(odesilac: EetOdesilac, cert: CertifikatPokusu, h: TrzbaHlavicka, dataXml: String): Priprava =
        odesilac.priprav(p.klice.podepisovac(prostredi, cert.alias, cert.der), h, dataXml)

    @Suppress("ReturnCount")
    private suspend fun odesli(
        odesilac: EetOdesilac,
        zprava: PripravenaZprava,
        cert: CertifikatPokusu,
        mezniDobaMs: Long,
    ): VysledekOvereniSpojeni {
        val timeout = mezniDobaMs.coerceIn(EetOdesilac.MIN_TIMEOUT_MS, EetOdesilac.MAX_TIMEOUT_MS)
        val o = try {
            odesilac.odesli(zprava, timeout)
        } catch (e: CancellationException) {
            throw e // CancellationException je podtřída ISE – první
        } catch (e: IllegalArgumentException) {
            return chybaOdesli(e, cert, zprava)
        } catch (e: IllegalStateException) {
            return chybaOdesli(e, cert, zprava)
        }
        val v = vyhodnot(o, zprava.uuidZpravy)
        zapisAudit(v.audit, v.kod, cert.id, zprava.uuidZpravy)
        return v.vysledek
    }

    private suspend fun chybaOdesli(e: Exception, cert: CertifikatPokusu, zprava: PripravenaZprava):
        VysledekOvereniSpojeni {
        zapisAudit("PRERUSENO", null, cert.id, zprava.uuidZpravy)
        return VysledekOvereniSpojeni.Chyba(e::class.simpleName ?: "?")
    }

    private suspend fun lokalni(cert: CertifikatPokusu, druh: DruhChybyPripravy): VysledekOvereniSpojeni {
        zapisAudit("LOKALNI_CHYBA", null, cert.id, null)
        return VysledekOvereniSpojeni.LokalniChyba(druh)
    }

    private class Verdikt(val vysledek: VysledekOvereniSpojeni, val audit: String, val kod: Int? = null)

    private fun neplatna() = Verdikt(VysledekOvereniSpojeni.NeplatnaOdpoved, "NEPLATNA_ODPOVED")

    private fun prostrediNesedi() = Verdikt(VysledekOvereniSpojeni.ProstrediNesedi, "PROSTREDI")

    /**
     * Pořadí jako `Klasifikace` fronty (F11): UUID, prostředí (`test`), kód. Potvrzení (`Prijato`) není odpověď na
     * ověřovací zprávu → neplatná odpověď (POK se nikam nekopíruje).
     */
    private fun vyhodnot(o: OdeslaniVysledek, uuidOdeslany: String): Verdikt {
        val r = o.result
        val ocekavanyTest = prostredi == EetEnvironment.PLAYGROUND
        if (cizeUuid(r, uuidOdeslany)) return neplatna()
        return when (r) {
            is EetResult.OverenoOk ->
                if (r.test != ocekavanyTest) {
                    prostrediNesedi()
                } else {
                    Verdikt(
                        VysledekOvereniSpojeni.Ok(prostredi, r.varovani.map { it.kod }, o.durationMillis),
                        "OK",
                        KOD_OK,
                    )
                }

            is EetResult.DocasnaChyba -> when {
                r.test != ocekavanyTest -> prostrediNesedi()
                r.kod == KOD_8 || r.kod in MIN_DOCASNY..-1 ->
                    Verdikt(VysledekOvereniSpojeni.DocasnaChyba(r.kod), "DOCASNA_CHYBA", r.kod)

                else -> neplatna()
            }

            is EetResult.Odmitnuto -> when {
                r.test != ocekavanyTest -> prostrediNesedi()
                r.kod in 1..MAX_KOD && r.kod != KOD_8 ->
                    Verdikt(VysledekOvereniSpojeni.Odmitnuto(r.kod), "ODMITNUTO", r.kod)

                else -> neplatna()
            }

            is EetResult.SoapFault ->
                if (r.druh == DruhFaultu.SERVER) {
                    Verdikt(VysledekOvereniSpojeni.DocasnaChyba(null), "NEDORUCENO")
                } else {
                    Verdikt(VysledekOvereniSpojeni.Odmitnuto(null), "NEPLATNA_ODPOVED")
                }

            is EetResult.Nedoruceno -> Verdikt(VysledekOvereniSpojeni.Nedoruceno(r.duvod), "NEDORUCENO")

            is EetResult.Prijato, is EetResult.NeplatnaOdpoved -> neplatna()
        }
    }

    /** Uvedené jiné UUID (bez ohledu na velikost písmen) = odpověď jiné zprávy. */
    private fun cizeUuid(r: EetResult, uuidOdeslany: String): Boolean {
        val prijate = when (r) {
            is EetResult.Prijato -> r.uuidZpravy
            is EetResult.OverenoOk -> r.uuidZpravy
            is EetResult.DocasnaChyba -> r.uuidZpravy
            is EetResult.Odmitnuto -> r.uuidZpravy
            is EetResult.NeplatnaOdpoved -> r.uuidZpravy
            is EetResult.SoapFault, is EetResult.Nedoruceno -> null
        }
        return prijate != null && !prijate.equals(uuidOdeslany, ignoreCase = true)
    }

    /** Selhání auditu výsledek neskrývá (zpráva už odešla); jen log. */
    @Suppress("TooGenericExceptionCaught")
    private suspend fun zapisAudit(vysledek: String, kod: Int?, cert: Long, uuidZpravy: String?) {
        val detail = buildString {
            append("vysledek=").append(vysledek)
            if (kod != null) append(";kod=").append(kod)
            append(";cert=").append(cert)
            if (uuidZpravy != null) append(";uuid=").append(uuidZpravy.lowercase())
        }
        try {
            val cas = ted()
            zapis.zapis { udalostQueries.zapsat(cas, TypUdalosti.OVERENI_SPOJENI, detail) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            log?.w { "Audit ověření spojení selhal: ${e::class.simpleName}" }
        }
    }

    companion object {
        /**
         * Číslo v Datech ověřovací zprávy: písmena nikdy nekolidují s číslem z řady (`RRZNNNNNNN`, 10 číslic) a zpráva
         * se neeviduje, takže unikátnost nehraje roli. Znaky podle XSD `string25`.
         */
        const val PORAD_CIS = "OVERENI"

        /** Celková částka v Datech (1,00 Kč v haléřích) – ověřovací zpráva se neeviduje. */
        const val CELKEM_HALERE = 100L

        private const val KOD_8 = 8
        private const val KOD_OK = 0
        private const val MIN_DOCASNY = -999
        private const val MAX_KOD = 999
    }
}
