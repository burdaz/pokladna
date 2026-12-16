package cz.ok3nko.pokladna.core.fronta

import co.touchlab.kermit.Logger
import cz.ok3nko.eet.odesilani.OdeslaniVysledek
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.cas.HlidaniCasu
import cz.ok3nko.pokladna.core.cas.PrijetiFs
import cz.ok3nko.pokladna.core.cas.ZaverCasu
import cz.ok3nko.pokladna.core.db.BranaDb
import cz.ok3nko.pokladna.core.db.KodSqlite
import cz.ok3nko.pokladna.core.db.PokladnaDb
import cz.ok3nko.pokladna.core.db.ZapisDb
import cz.ok3nko.pokladna.core.db.sqliteKod
import cz.ok3nko.pokladna.core.model.DuvodPokusu
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.core.model.StavPokusu
import cz.ok3nko.pokladna.core.model.TypUdalosti
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlin.concurrent.Volatile
import kotlin.coroutines.cancellation.CancellationException
import kotlin.random.Random

/**
 * Jediný soubor se zápisovými labely fronty (Z18; docs/28 kap. 2.3, 4.1, 6.4). Zápisy přes [ZapisDb.zapis], čtení
 * přes `zapis.dispatcher` + `brana.operace` + `brana.hlidej` (kap. 11.2). Počet změněných řádků se kontroluje;
 * nula je deterministická chyba ([NekonzistenceFrontyException]).
 */
@Suppress("TooManyFunctions") // repozitář fronty: všechny zápisy na jednom místě (Z18)
internal class RepozitarFronty(
    private val zapis: ZapisDb,
    private val brana: BranaDb,
    private val db: PokladnaDb,
    private val ted: () -> Long,
    private val verze: Int,
    private val nahoda: Random,
    private val hlidani: HlidaniCasu?,
    private val log: Logger?,
) {
    /** Jen testy (ZapisPokTest): vložení chyby do zápisové transakce dané fáze; v produkci `null`. */
    @Volatile
    internal var hak: ((FazeHaku) -> Unit)? = null

    /** Fáze zápisu pro [hak]. */
    internal enum class FazeHaku { T4, T4A, T5, T6, TICHO }

    // ---------------------------------------------------------------- čtení

    suspend fun <T> cti(blok: PokladnaDb.() -> T): T =
        withContext(zapis.dispatcher) { brana.operace { brana.hlidej { db.blok() } } }

    suspend fun kOdeslani(id: Long): TrzbaKOdeslani? = cti {
        trzbaQueries.kOdeslani(id).executeAsOneOrNull()
            ?.let { TrzbaKOdeslani(it.id, it.prostredi, it.porad_cis, it.data_xml, it.dat_trzby) }
    }

    suspend fun dalsiKOdeslani(tedS: Long, k: Kurzor, ignorujBackoff: Boolean): TrzbaKOdeslani? = cti {
        trzbaQueries.dalsiKOdeslani(k.datTrzby, k.id, if (ignorujBackoff) 1L else 0L, tedS).executeAsOneOrNull()
            ?.let { TrzbaKOdeslani(it.id, it.prostredi, it.porad_cis, it.data_xml, it.dat_trzby) }
    }

    suspend fun aktivniCertifikat(): CertifikatPokusu? = cti { aktivniCert() }

    suspend fun cekajici(): Long = cti { trzbaQueries.pocetCekajicich().executeAsOne() }

    suspend fun mezniDobaMs(): Long? = cti { konfiguraceQueries.pokladna().executeAsOneOrNull()?.mezni_doba_ms }

    /** Podklady blokací (kap. 5.1) v jedné operaci. */
    suspend fun snimekBlokaci(politika: Blokace?): SnimekBlokaci = cti { snimek(politika) }

    fun PokladnaDb.snimek(politika: Blokace?): SnimekBlokaci {
        val zasah = udalostQueries.posledniTypu(TypUdalosti.ZASAH_BLOKACE).executeAsOneOrNull()
        val rez = AuditFronty.pole(zasah?.detail)["pokus"]?.toLongOrNull() ?: 0L
        val idZasahu = zasah?.id ?: 0L
        val rel = relevantni(rez)
        val posledni = pokusQueries.poslednichN(rez, PODKLAD_POSLEDNICH).executeAsList()
            .map { PosledniPokus(it.id, it.stav, it.duvod, it.spoustec, it.ukonceno) }
        val r1 = rel.firstOrNull()?.id
        val surove =
            r1?.let {
                udalostQueries.blokacePokusu(idZasahu, it.toString()).executeAsList().map { a -> a.detail }
            }.orEmpty() +
                udalostQueries.blokaceZBehu(idZasahu).executeAsList().map { it.detail }
        val audity = surove.map { VyhodnoceniBlokaci.audit(it) }
        val c = certifikatQueries.aktivni().executeAsOneOrNull()?.let {
            CertifikatStav(it.id, it.platny_od, it.platny_do)
        }
        val rc = rezCertifikatu(c?.id)
        return SnimekBlokaci(
            rez = rez,
            relevantni = rel,
            posledni = posledni,
            audity = audity,
            maxPrijato = pokusQueries.maxPrijatoId().executeAsOne(),
            certifikat = c,
            eicPokladny = konfiguraceQueries.pokladna().executeAsOneOrNull()?.eic_popl,
            eicR1 = rel.firstOrNull()?.let { trzbaQueries.eicTrzby(it.trzbaId).executeAsOneOrNull() },
            politika = politika,
            rezAktivace = rc.rezAktivace,
            rezKlice = rc.rezKlice,
        )
    }

    /**
     * Řez certifikátu (docs/31 kap. 5.7 body 1, 2): `rezAktivace` = `pokus=` z posledního `CERTIFIKAT_AKTIVACE`
     * s detailem `id=<aktivní>;…`, `rezKlice` = max(`rezAktivace`, `pokus=` z posledního opakovaného
     * `CERTIFIKAT_IMPORT` aktivního certifikátu). Bez aktivního certifikátu nebo s neplatným detailem 0 (fail-closed).
     */
    private fun PokladnaDb.rezCertifikatu(aktivniId: Long?): RezCertifikatu {
        if (aktivniId == null) return RezCertifikatu(null, 0, 0)
        val prefix = "id=$aktivniId;"
        val aktivace = udalostQueries.posledniAktivaceCertifikatu(prefix).executeAsOneOrNull()
        val rezAktivace = VyhodnoceniBlokaci.rezZAuditu(aktivace?.detail)
        val import = udalostQueries.posledniOpakovanyImport(prefix).executeAsOneOrNull()
        val rezImport = VyhodnoceniBlokaci.rezZAuditu(import?.detail)
        return RezCertifikatu(aktivniId, rezAktivace, maxOf(rezAktivace, rezImport))
    }

    private fun PokladnaDb.relevantni(rez: Long): List<RelevantniPokus> =
        pokusQueries.posledniRelevantni(rez).executeAsList().map {
            RelevantniPokus(it.id, it.stav, it.duvod, it.kod_chyby?.toInt(), it.certifikat_id, it.trzba_id, it.ukonceno)
        }

    private fun PokladnaDb.aktivniCert(): CertifikatPokusu? = certifikatQueries.aktivni().executeAsOneOrNull()
        ?.let { CertifikatPokusu(it.id, it.alias, it.der, it.platny_od, it.platny_do, it.otisk_sha256) }

    // ---------------------------------------------------------------- T4

    /**
     * T4 – zabrání (K1, docs/28 kap. 4.1). **Volat přesně `withContext(NonCancellable) { zabrat(…) }`, bez dispečeru**
     * (op 1, v2.1): na `zapis.dispatcher` přepne až [ZapisDb.zapis]; `NonCancellable + dispatcher` by při návratu
     * vyhodil `CancellationException` po commitu a pokus by zůstal `PROBIHA`. [registruj] = registrace běžícího pokusu
     * v témže úseku na dispečeru jako commit (bez suspenze, kap. 4.1).
     */
    suspend fun zabrat(
        t: TrzbaKOdeslani,
        s: Spoustec,
        cert: CertifikatPokusu,
        datOdesl: Long,
        priBlokaci: Boolean,
        uuid: String,
        registruj: (Long) -> Unit,
    ): Zabrani = try {
        zapis.zapis({ zabratVTransakci(t, s, cert, datOdesl, priBlokaci, uuid) }) { z ->
            if (z is Zabrani.Ok) registruj(z.pokus.id)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        // kap. 4.1: deterministické (CONSTRAINT, vlastní kontrola) vs. přechodné; zpráva SQLite může nést hodnoty
        val det = jeDeterministicka(e)
        log?.e { "T4 selhal: ${e::class.simpleName}, kód ${sqliteKod(e)}" }
        if (det) systemovaZeZapisu(null)
        Zabrani.Selhalo(det)
    }

    @Suppress("ReturnCount") // podmínky T4 v pořadí kap. 4.1
    private fun PokladnaDb.zabratVTransakci(
        t: TrzbaKOdeslani,
        s: Spoustec,
        cert: CertifikatPokusu,
        datOdesl: Long,
        priBlokaci: Boolean,
        uuid: String,
    ): Zabrani {
        if (trzbaQueries.kOdeslani(t.id).executeAsOneOrNull() == null) return Zabrani.UzOdeslano
        if (pokusQueries.bezi(t.id).executeAsOne()) return Zabrani.UzBezi
        val prvni = pokusQueries.prvniZaslani(t.id).executeAsOne()
        if (priBlokaci && !prvni) return Zabrani.UzOdeslano // R27: doslá dávka
        val c = aktivniCert()
        val platny = c != null && c.id == cert.id && c.platnyDo > datOdesl + Lhuty.REZERVA_PLATNOSTI_S &&
            c.platnyOd <= datOdesl
        if (!platny) return Zabrani.Certifikat
        pokusQueries.zahajit(t.id, uuid, prvni.cislo(), datOdesl, s, priBlokaci.cislo(), cert.id)
        hak?.invoke(FazeHaku.T4)
        val id = pokusQueries.vlozenoId().executeAsOne()
        return Zabrani.Ok(PokusZabrany(id, t.id, uuid, prvni, cert.id))
    }

    // ---------------------------------------------------------------- T4a, T4b, T9

    /**
     * T4a – lokální chyba (nic neodešlo). **Volat přesně `withContext(NonCancellable) { lokalni(…) }`** (jako T4).
     * Přechodná chyba zápisu → [lokalniTicho] a `ZapisSelhal(false, PO_T4_NEODESLANO)`; deterministická →
     * `prerusit` + `SYSTEMOVA(zdroj=ZAPIS)`.
     */
    suspend fun lokalni(pokus: PokusZabrany, duvod: DuvodPokusu, text: String?, v: Vysledek): Vysledek = try {
        zapis.zapis {
            val t = ted()
            if (pokusQueries.naLokalniChybu(duvod, text?.let(Klasifikace::orez), t, pokus.id).value != 1L) {
                throw NekonzistenceFrontyException("T4a: pokus neběží")
            }
            hak?.invoke(FazeHaku.T4A)
            auditBlokaceZPokusu(pokus, t)
        }
        v
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        // selhání zápisu T4a (op 4, op 13): pokus nesmí zůstat PROBIHA (v2.1)
        selhaniZapisu(e, pokus, ZapisFaze.PO_T4_NEODESLANO) { lokalniTicho(pokus.id, DuvodPokusu.PRED_ODESLANIM) }
    }

    /** T4b (kap. 4.3): `PRERUSENO`, u čerstvé zprávy navíc `SYSTEMOVA(zdroj=ODESLI)`. */
    suspend fun chybaOdesli(pokus: PokusZabrany, systemova: Boolean, v: Vysledek): Vysledek = try {
        zapis.zapis {
            val t = ted()
            if (pokusQueries.prerusit(t, pokus.id).value != 1L) throw NekonzistenceFrontyException("T4b: pokus neběží")
            if (systemova) AuditFronty.blokace(this, Blokace.SYSTEMOVA, AuditFronty.Zdroj.ODESLI, pokus.id, verze, t)
        }
        v
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        // přechodné → prerusitTicho; deterministické → SYSTEMOVA(zdroj=ZAPIS)
        selhaniZapisu(e, pokus, ZapisFaze.PO_ODESLANI) { prerusitTicho(pokus.id) }
    }

    /** T9 a pojistka (v2.1): `PRERUSENO`, chyba jen do logu (úklid osiřelých ji dožene). */
    suspend fun prerusitTicho(pokusId: Long) {
        bezpecne("prerusitTicho") {
            zapis.zapis {
                hak?.invoke(FazeHaku.TICHO)
                pokusQueries.prerusit(ted(), pokusId)
            }
        }
    }

    /** T9 před odesláním (O9 [F1]): `LOKALNI_CHYBA` (`PRED_ODESLANIM`), chyba jen do logu. */
    suspend fun lokalniTicho(pokusId: Long, duvod: DuvodPokusu) {
        bezpecne("lokalniTicho") {
            zapis.zapis {
                hak?.invoke(FazeHaku.TICHO)
                pokusQueries.naLokalniChybu(duvod, null, ted(), pokusId)
            }
        }
    }

    /**
     * Úklid osiřelých `PROBIHA` (kap. 4.1, v3.1): pokus, jehož `id` není ve snímku registru běžících pokusů, se převede
     * na `PRERUSENO` + `PRERUSENY_POKUS(zdroj=BEH)`. [bezici] se vyhodnotí **uvnitř téže zápisové operace** (na
     * dispečeru), takže čerstvě zabraný pokus nikdy není osiřelý.
     */
    suspend fun uklidOsirelych(bezici: () -> Set<Long>): Int = zapis.zapis {
        val drzene = bezici()
        val t = ted()
        var n = 0
        for (p in pokusQueries.vsechnyBezici().executeAsList()) {
            if (p.id in drzene) continue
            if (pokusQueries.prerusit(t, p.id).value == 1L) {
                AuditFronty.prerusenyPokus(this, p.id, p.trzba_id, t)
                n++
            }
        }
        n
    }

    // ---------------------------------------------------------------- T5–T7

    /**
     * T5–T7 v `NonCancellable` (docs/28 kap. 6.4). T5 s hlídáním času: `kontext` → `vyhodnot` → `ukoncit`
     * (+ `odchylka_casu_s`, `podpis_overen`) + varování + `potvrdit` + N10 + události času. Výjimka z hlídání času
     * → rollback a opakování bez času (do T5r se nepočítá). T5r: přechodná chyba až 3×, deterministická hned →
     * `prerusit` + `ZAPIS_POK_SELHAL` (+ `SYSTEMOVA`).
     */
    @Suppress("CyclomaticComplexMethod", "LongMethod") // T5 + T5r podle pseudokódu kap. 6.4
    suspend fun zapisVysledek(
        pokus: PokusZabrany,
        t: TrzbaKOdeslani,
        v: Vysledek,
        o: OdeslaniVysledek,
        podpisOveren: Boolean?,
        prijeti: PrijetiFs?,
        hlidaniAktivni: Boolean,
        zdravi: () -> ZdraviDb,
    ): Vysledek = withContext(NonCancellable) {
        if (v !is Vysledek.Prijato) {
            return@withContext try {
                zapis.zapis { zapisJinak(pokus, v, o) }
                v
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                // T6/T7 (op 4, op 13): přechodné → prerusitTicho, deterministické → SYSTEMOVA
                selhaniZapisu(e, pokus, ZapisFaze.PO_ODESLANI) { prerusitTicho(pokus.id) }
            }
        }
        var bezCasu = false
        var opakovani = 0
        while (true) {
            var vHlidani = false
            var zaver: ZaverCasu? = null
            try {
                zapis.zapis {
                    val h = hlidani?.takeIf { hlidaniAktivni && !bezCasu }
                    if (prijeti != null && h != null) {
                        vHlidani = true
                        zaver = h.vyhodnot(prijeti, h.kontext(this))
                        vHlidani = false
                    }
                    t5(pokus, v, o, zaver?.odchylkaPokusuS, podpisOveren)
                    val tt = ted()
                    // review PR 6 (tester 1, kap. 13.1 bod 3): odmítnutá událost času výsledek pokusu nemění →
                    // stejně jako výjimka z kontext/vyhodnot: rollback a T5 bez času (do T5r se nepočítá)
                    zaver?.udalosti?.takeIf { it.isNotEmpty() }?.let { u ->
                        vHlidani = true
                        u.forEach { AuditFronty.cas(this, tt, it) }
                        vHlidani = false
                    }
                }
                val z = zaver
                val h = hlidani
                if (z != null && prijeti != null && h != null) {
                    // v téže korutině hned po commitu (ne launch) – kap. 13.3; obranně
                    bezpecne("poZapisu") { h.poZapisu(prijeti, z) }
                }
                return@withContext v
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                // klasifikace selhání T5 (docs/16 kap. 5.4): hlídání času → bez času; jinak T5r
                if (vHlidani && !bezCasu) {
                    bezCasu = true
                    log?.w { "Hlídání času selhalo: ${e::class.simpleName}" }
                    continue
                }
                val det = jeDeterministicka(e)
                log?.w { "Zápis PRIJATO selhal: ${e::class.simpleName}, kód ${sqliteKod(e)}" }
                if (det || ++opakovani >= MAX_T5R || zdravi() != ZdraviDb.OK) {
                    bezpecne("T5r") {
                        zapis.zapis {
                            val tt = ted()
                            pokusQueries.prerusit(tt, pokus.id)
                            AuditFronty.zapisPokSelhal(this, pokus.id, t.id, tt)
                            if (det) {
                                AuditFronty.blokace(
                                    this,
                                    Blokace.SYSTEMOVA,
                                    AuditFronty.Zdroj.ZAPIS,
                                    pokus.id,
                                    verze,
                                    tt,
                                )
                            }
                        }
                    }
                    if (det) log?.e { "Zápis PRIJATO deterministicky selhal: pokus ${pokus.id}, SYSTEMOVA" }
                    return@withContext Vysledek.ZapisSelhal(det, ZapisFaze.PO_ODESLANI) // tržba CEKA; POK znovu (D4)
                }
            }
        }
        @Suppress("UNREACHABLE_CODE")
        v
    }

    private fun PokladnaDb.t5(
        pokus: PokusZabrany,
        v: Vysledek.Prijato,
        o: OdeslaniVysledek,
        odchylka: Long?,
        overeno: Boolean?,
    ) {
        val tt = ted()
        val r = o.result
        val n = pokusQueries.ukoncit(
            stav = StavPokusu.PRIJATO,
            duvod = null,
            kodChyby = null,
            text = if (v.zkracena) "varovani zkracena" else null,
            pok = v.pok,
            datPrij = v.datPrij,
            test = v.test.cislo(),
            httpStatus = r.httpStatus?.toLong(),
            transactionId = r.transactionId,
            trvaniMs = o.durationMillis,
            velikostB = o.requestBytes.toLong(),
            odchylkaCasuS = odchylka,
            podpisOveren = overeno?.cislo(),
            ukonceno = tt,
            id = pokus.id,
        ).value
        if (n != 1L) throw NekonzistenceFrontyException("T5: pokus neběží")
        hak?.invoke(FazeHaku.T5)
        v.varovani.forEachIndexed { i, w -> pokusQueries.vlozitVarovani(pokus.id, i.toLong(), w.kod.toLong(), w.text) }
        if (trzbaQueries.potvrdit(v.pok, v.datPrij, pokus.trzbaId).value != 1L) {
            throw NekonzistenceFrontyException("T5: tržba nečeká")
        }
        trzbaQueries.zrusitBackoffKodu8()
    }

    /** T6/T7 v transakci. */
    // T6/T7 v jedné transakci (tabulka kap. 4.2)
    @Suppress("CyclomaticComplexMethod", "LongMethod", "ThrowsCount", "DestructuringDeclarationWithTooManyEntries")
    private fun PokladnaDb.zapisJinak(pokus: PokusZabrany, v: Vysledek, o: OdeslaniVysledek) {
        val tt = ted()
        // docs/37 (op 6): podpis_overen jen u výsledku PRIJATO (t5); jinak NULL – ověření podpisu odpovědi, která
        // tržbu nepotvrdila, nemá v pokusu význam (zápis zůstává ve tvaru, který hlídá kontrola Z18)
        val overeno: Boolean? = null
        val r = o.result
        val (stav, duvod, kod, text) = when (v) {
            is Vysledek.Docasna -> Radek(
                StavPokusu.DOCASNA_CHYBA,
                if (v.kod ==
                    null
                ) {
                    DuvodPokusu.FAULT_SERVER
                } else {
                    null
                },
                v.kod,
                v.text,
            )

            is Vysledek.Odmitnuto -> Radek(
                StavPokusu.ODMITNUTO,
                if (v.kod ==
                    null
                ) {
                    DuvodPokusu.FAULT_CLIENT
                } else {
                    null
                },
                v.kod,
                v.text,
            )

            is Vysledek.Neplatna -> Radek(StavPokusu.NEPLATNA_ODPOVED, v.duvod, null, v.text)

            is Vysledek.Nedoruceno -> Radek(StavPokusu.NEDORUCENO, v.duvod, null, v.text)

            else -> throw NekonzistenceFrontyException("T6/T7: neočekávaný výsledek ${v::class.simpleName}")
        }
        val n = pokusQueries.ukoncit(
            stav = stav,
            duvod = duvod,
            kodChyby = kod?.toLong(),
            text = text,
            pok = null,
            datPrij = null,
            test = null,
            httpStatus = r.httpStatus?.toLong(),
            transactionId = r.transactionId,
            trvaniMs = o.durationMillis,
            velikostB = o.requestBytes.toLong(),
            odchylkaCasuS = null,
            podpisOveren = overeno?.cislo(),
            ukonceno = tt,
            id = pokus.id,
        ).value
        if (n != 1L) throw NekonzistenceFrontyException("T6/T7: pokus neběží")
        hak?.invoke(FazeHaku.T6)
        val backoffTrzby =
            (v is Vysledek.Docasna && v.kod == Klasifikace.KOD_8) || (v is Vysledek.Neplatna && !v.kriticka)
        if (backoffTrzby) {
            val pocet = pokusQueries.pocetNeuspechuTrzby(pokus.trzbaId).executeAsOne()
            trzbaQueries.neuspech(BackoffTrzby.dalsiPokusPo(tt, pocet, nahoda), pokus.trzbaId)
        }
        if (v is Vysledek.Odmitnuto && v.kod != Klasifikace.KOD_CERTIFIKAT) {
            if (trzbaQueries.odmitnout(pokus.trzbaId).value !=
                1L
            ) {
                throw NekonzistenceFrontyException("T7: tržba nečeká")
            }
        }
        auditBlokaceZPokusu(pokus, tt)
    }

    private data class Radek(val stav: StavPokusu, val duvod: DuvodPokusu?, val kod: Int?, val text: String?)

    /**
     * Audit `BLOKACE(zdroj=POKUS)` v transakci výsledku, který blokaci založil (kap. 5.1: verze); pokus s
     * `pri_blokaci` blokaci nezakládá, audit se zapíše jen pro přehled (docs/16 kap. 5.3).
     */
    private fun PokladnaDb.auditBlokaceZPokusu(pokus: PokusZabrany, tt: Long) {
        val radek = pokusQueries.relevantniPokus(pokus.id).executeAsOneOrNull() ?: return
        val zasah = udalostQueries.posledniTypu(TypUdalosti.ZASAH_BLOKACE).executeAsOneOrNull()
        val rez = AuditFronty.pole(zasah?.detail)["pokus"]?.toLongOrNull() ?: 0L
        val predchozi = relevantni(rez).firstOrNull { it.id != pokus.id && it.id < pokus.id }
        val r1 = RelevantniPokus(
            radek.id,
            radek.stav,
            radek.duvod,
            radek.kod_chyby?.toInt(),
            radek.certifikat_id,
            radek.trzba_id,
            radek.ukonceno,
        )
        val eic = trzbaQueries.eicTrzby(pokus.trzbaId).executeAsOneOrNull()
        val eicPokladny = konfiguraceQueries.pokladna().executeAsOneOrNull()?.eic_popl
        val b = VyhodnoceniBlokaci.zPokusu(r1, predchozi, rezCertifikatu(aktivniCert()?.id), eic, eicPokladny) ?: return
        AuditFronty.blokace(this, b, AuditFronty.Zdroj.POKUS, pokus.id, verze, tt)
    }

    // ---------------------------------------------------------------- zásahy, audit

    /** T10: audit první, pak UPDATE – v jedné transakci (trigger `trzba_znovu_audit`). */
    suspend fun znovuZaradit(id: Long): Boolean = zapis.zapis {
        if (trzbaQueries.stavTrzby(id).executeAsOneOrNull()?.stav_eet !=
            cz.ok3nko.pokladna.core.model.StavEet.ODMITNUTA
        ) {
            return@zapis false
        }
        val tt = ted()
        AuditFronty.zasahOdmitnuta(this, id, pokusQueries.maxId().executeAsOne(), tt)
        if (trzbaQueries.znovuZaradit(id).value != 1L) throw NekonzistenceFrontyException("T10: tržba není odmítnutá")
        true
    }

    /**
     * R29 (docs/38 kap. 3): hromadné T10 v jedné transakci – `do` = max id odmítnuté tržby, audit `vse;do=;pokus=`,
     * pak UPDATE všech `ODMITNUTA` s id ≤ `do`. Vrací počet zařazených (0 = nic, bez auditu).
     */
    suspend fun znovuZaraditVse(): Int = zapis.zapis {
        val doId = trzbaQueries.maxIdOdmitnute().executeAsOne()
        if (doId == 0L) return@zapis 0
        AuditFronty.zasahOdmitnutaVse(this, doId, pokusQueries.maxId().executeAsOne(), ted())
        trzbaQueries.znovuZaraditOdmitnute(doId).value.toInt()
    }

    /** Řez zásahu (op 8): `ZASAH_BLOKACE("blokace=<B>;pokus=<maxId>")`. */
    suspend fun uvolnitBlokaci(b: Blokace) {
        zapis.zapis { AuditFronty.zasahBlokace(this, b, pokusQueries.maxId().executeAsOne(), ted()) }
    }

    suspend fun prvniPokusBlokovan(trzba: Long, b: Blokace) {
        bezpecne("audit") { zapis.zapis { AuditFronty.prvniPokusBlokovan(this, trzba, b, ted()) } }
    }

    suspend fun prvniPokusBlokovan(trzba: Long, d: DuvodPrvnihoPokusu) {
        bezpecne("audit") { zapis.zapis { AuditFronty.prvniPokusBlokovan(this, trzba, d, ted()) } }
    }

    suspend fun neplatnaOdpoved(d: DuvodPokusu) {
        bezpecne("audit") { zapis.zapis { AuditFronty.neplatnaOdpoved(this, d, ted()) } }
    }

    // ---------------------------------------------------------------- pomocné

    /** Selhání zápisu (kap. 4.1): deterministické → `prerusit` + `SYSTEMOVA(zdroj=ZAPIS)`; přechodné → [ticho]. */
    private suspend fun selhaniZapisu(
        e: Exception,
        pokus: PokusZabrany,
        faze: ZapisFaze,
        ticho: suspend () -> Unit,
    ): Vysledek {
        val det = jeDeterministicka(e)
        log?.e { "Zápis výsledku selhal: ${e::class.simpleName}, kód ${sqliteKod(e)}, fáze $faze" }
        withContext(NonCancellable) {
            if (det) systemovaZeZapisu(pokus.id) else ticho()
        }
        return Vysledek.ZapisSelhal(det, faze)
    }

    /** `prerusit` (je-li pokus) + `BLOKACE(SYSTEMOVA;zdroj=ZAPIS;pokus=<id|maxId>)`. */
    private suspend fun systemovaZeZapisu(pokus: Long?) {
        bezpecne("SYSTEMOVA") {
            zapis.zapis {
                val tt = ted()
                pokus?.let { pokusQueries.prerusit(tt, it) }
                val p = pokus ?: pokusQueries.maxId().executeAsOne()
                AuditFronty.blokace(this, Blokace.SYSTEMOVA, AuditFronty.Zdroj.ZAPIS, p, verze, tt)
            }
        }
    }

    /** Obranný obal doplňků (audit, tiché zápisy): chyba jen do logu (typ). */
    private suspend fun bezpecne(co: String, blok: suspend () -> Unit) {
        try {
            blok()
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            // doplněk: zavřená/poškozená DB nebo I/O nesmí shodit frontu; jen typ (zpráva může nést hodnoty)
            log?.w { "Fronta ($co): ${e::class.simpleName}" }
        }
    }

    companion object {
        /** T5r: nejvýš 3 pokusy o zápis PRIJATO. */
        const val MAX_T5R = 3

        /** Podklad D-f a smyčky `ZASTARALA`. */
        const val PODKLAD_POSLEDNICH = 6L

        /** Deterministická chyba zápisu: vlastní kontrola nebo SQLite `CONSTRAINT`/`MISUSE`/`RANGE` v příčinách. */
        fun jeDeterministicka(e: Throwable): Boolean = generateSequence(e) { it.cause }.take(MAX_PRICIN).any {
            it is NekonzistenceFrontyException ||
                (sqliteKod(it)?.let { k -> (k and PRIMARNI_KOD) in KodSqlite.PROGRAM } == true)
        }

        /** Primární kód SQLite z rozšířeného. */
        private const val PRIMARNI_KOD = 0xFF

        private const val MAX_PRICIN = 16
    }
}

private fun Boolean.cislo(): Long = if (this) 1L else 0L
