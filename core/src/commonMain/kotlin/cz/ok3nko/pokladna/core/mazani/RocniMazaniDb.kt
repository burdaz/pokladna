package cz.ok3nko.pokladna.core.mazani

import cz.ok3nko.eet.format.PragueTime
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.db.DbZavrenaException
import cz.ok3nko.pokladna.core.db.Export_dat
import cz.ok3nko.pokladna.core.db.PokladnaDb
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.db.SouborDb
import cz.ok3nko.pokladna.core.export.ExportDb
import cz.ok3nko.pokladna.core.export.ExportVysledek
import cz.ok3nko.pokladna.core.export.NazvyExportu
import cz.ok3nko.pokladna.core.export.Sloupec
import cz.ok3nko.pokladna.core.export.nevyrizenaQr
import cz.ok3nko.pokladna.core.export.zastaraly
import cz.ok3nko.pokladna.core.model.Halere
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException

/**
 * Implementace [RocniMazani] (docs/48 kap. 8). Audit `ROCNI_MAZANI` a mazací labely `…Mazani` volá jen tento soubor.
 * Mazání běží v jediné zápisové transakci: oprávnění ověří trigger, řádkové stráže kontrolují shodu s ním a závěrečný
 * audit ověří počty a konce řad. **Mezi oběma audity se do `udalost` nesmí zapsat nic jiného** – spoléhají na to
 * stráže (poslední záznam) i validátor zálohy (`id + 1`).
 */
@Suppress("TooManyFunctions") // jedna služba = jeden soubor
internal class RocniMazaniDb(private val core: PokladnaCore) : RocniMazani {
    /** Krok transakce mazání; po každém jde v testech vyvolat chyba ([poKroku]). */
    internal enum class Krok { OPRAVNENI, STORNA, REZERVACE, TRZBY, CISLA, HOTOVO, RADY }

    /** Jen pro testy: běží v transakci po každém kroku mazání. */
    internal var poKroku: ((Krok) -> Unit)? = null

    override suspend fun prehled(rok: Int): MazaniVysledek<PrehledMazani> = osetri {
        val odlozene = odlozene()
        MazaniVysledek.Ok(cti { sestavPrehled(rok, core.ted(), odlozene) })
    }

    override suspend fun navrh(exportId: Long, ulozenaKopie: ByteArray): MazaniVysledek<NavrhMazani> = osetri {
        val e = cti { exportQueries.podleId(exportId).executeAsOneOrNull() } ?: return@osetri BEZ_EXPORTU
        if (e.verze_formatu != Sloupec.VERZE.toLong()) return@osetri MazaniVysledek.JinaVerzeFormatu
        core.stavRady.nactiJednou() // jako prodej: čas FS z trezoru před kontrolou hodin
        val ted = core.ted()
        if (cti { hodinyNevedou(ted) }) return@osetri MazaniVysledek.NeverohodnyCas
        // otisk kopie proti exportu; první shoda zároveň zapíše `overeno`
        chybaKopie(core.export.overUlozeny(exportId, ulozenaKopie))?.let { return@osetri it }
        val odlozene = odlozene()
        val (p, posledni) = cti { sestavPrehled(e.rok.toInt(), ted, odlozene) to posledniPouzitelny(e.rok)?.id }
        if (p.prekazky.isNotEmpty()) return@osetri MazaniVysledek.Odmitnuto(p.prekazky)
        if (posledni != exportId) return@osetri BEZ_EXPORTU
        MazaniVysledek.Ok(NavrhMazani(p, ted, nazev(e.rok, e.id, e.verze_formatu), exportId, this))
    }

    override suspend fun smaz(navrh: NavrhMazani, opsanyRok: String): MazaniVysledek<SmazanyRok> = osetri {
        val rok = navrh.prehled.rok
        if (opsanyRok != rok.toString()) return@osetri MazaniVysledek.RokNeopsan
        if (!plati(navrh, core.ted())) return@osetri MazaniVysledek.NavrhVyprsel
        val chybi = chybiMista()
        if (chybi > 0) return@osetri MazaniVysledek.MaloMista(chybi)
        core.stavRady.nactiJednou()
        val smazany = try {
            // odchod z obrazovky mazání nepřeruší; zavření pokladny na transakci počká (počítadlo operací brány)
            withContext(NonCancellable) { core.zapis.zapis { smazVTransakci(navrh) } }
        } catch (@Suppress("SwallowedException") e: Zruseno) {
            return@osetri e.vysledek
        }
        core.log?.i { "Roční mazání: rok $rok, tržeb ${smazany.pocetTrzeb}, čísel ${smazany.pocetCisel}" }
        MazaniVysledek.Ok(smazany)
    }

    override suspend fun smazane(): MazaniVysledek<List<SmazanyRok>> = osetri {
        MazaniVysledek.Ok(
            cti {
                udalostQueries.smazaneRoky().executeAsList().map {
                    SmazanyRok(
                        rok = it.rok.toInt(),
                        pocetTrzeb = it.pocet_trzeb.toInt(),
                        pocetCisel = it.pocet_cisel.toInt(),
                        cas = it.cas,
                        nazevSouboru = nazev(it.rok, it.export_id, it.verze_formatu),
                        otisk8 = it.otisk_sha256.orEmpty().take(OTISK_ZNAKU),
                    )
                }
            },
        )
    }

    // --- transakce ---

    /** Důvod, proč se transakce vrací; ven jde jen [vysledek]. */
    private class Zruseno(val vysledek: MazaniVysledek<Nothing>) : Exception()

    private fun zrus(v: MazaniVysledek<Nothing>): Nothing = throw Zruseno(v)

    private fun PokladnaDb.smazVTransakci(navrh: NavrhMazani): SmazanyRok {
        val rok = navrh.prehled.rok
        val ted = core.ted()
        if (!plati(navrh, ted)) zrus(MazaniVysledek.NavrhVyprsel) // čekání na zápisový dispečer
        if (hodinyNevedou(ted)) zrus(MazaniVysledek.NeverohodnyCas)
        val prekazky = sestavPrehled(rok, ted, navrh.prehled.odlozeneDb).prekazky
        if (prekazky.isNotEmpty()) zrus(MazaniVysledek.Odmitnuto(prekazky))
        // právě ten export, jehož kopii obsluha uložila, a zároveň ten, podle kterého počty ověří trigger
        val e = posledniPouzitelny(rok.toLong())
        if (e?.id != navrh.exportId) zrus(BEZ_EXPORTU)
        val blokace = with(core.frontaImpl) { blokaceVTransakci(ted) }
        proved(rok, ted, e)
        if (with(core.frontaImpl) { blokaceVTransakci(ted) } != blokace) {
            zrus(MazaniVysledek.Odmitnuto(setOf(PrekazkaMazani.CEKA_NA_DALSI_PRODEJ)))
        }
        return SmazanyRok(
            rok = rok,
            pocetTrzeb = e.pocet_trzeb.toInt(),
            pocetCisel = e.pocet_cisel.toInt(),
            cas = ted,
            nazevSouboru = nazev(e.rok, e.id, e.verze_formatu),
            otisk8 = e.otisk_sha256.orEmpty().take(OTISK_ZNAKU),
        )
    }

    /** Kroky mazání v závazném pořadí; neshoda počtů = výjimka a návrat celé transakce. */
    private fun PokladnaDb.proved(rok: Int, ted: Long, e: Export_dat) {
        val r = rok.toLong()
        val rady = ciselnaRadaQueries.radyOd(r).executeAsList().filter { it.rok == r }
        val trzbaMax = trzbaQueries.maxId().executeAsOne()
        udalostQueries.zapsatRocniMazani(ted, "rok=$rok;trzba_max=$trzbaMax")
        poKroku?.invoke(Krok.OPRAVNENI)
        trzbaQueries.prevestStornaMazani(r)
        poKroku?.invoke(Krok.STORNA)
        ciselnaRadaQueries.smazatRezervaceMazani(r)
        poKroku?.invoke(Krok.REZERVACE)
        val trzeb = trzbaQueries.smazatRokMazani(r).value
        poKroku?.invoke(Krok.TRZBY)
        val cisel = ciselnaRadaQueries.smazatCislaMazani(r).value
        poKroku?.invoke(Krok.CISLA)
        check(trzeb == e.pocet_trzeb && cisel == e.pocet_cisel) { "Počty se liší od exportu" }
        val konce = rady.joinToString(",") { "${it.zarizeni}:${it.posledni}" }
        udalostQueries.zapsatRocniMazani(ted, "hotovo;rok=$rok;trzeb=$trzeb;cisel=$cisel;rady=$konce")
        poKroku?.invoke(Krok.HOTOVO)
        check(ciselnaRadaQueries.smazatRadyMazani(r).value == rady.size.toLong()) { "Počet řad se liší" }
        poKroku?.invoke(Krok.RADY)
    }

    // --- překážky ---

    private fun PokladnaDb.sestavPrehled(rok: Int, ted: Long, odlozene: Int): PrehledMazani {
        val r = rok.toLong()
        val rokTed = PragueTime.rok(ted)
        val uzavrenoDo = uzaverkaQueries.posledni().executeAsOneOrNull()?.trzba_do ?: 0L
        // běžící rok nejvýš podle času FS: hodiny napřed nesmí pustit rok s QR zaplacenou přes Silvestra. Nejméně
        // rok+1: nepřijala-li FS nic z pozdějšího roku, brání CEKA_NA_DALSI_PRODEJ, ne běžné tržby mazaného roku
        val rokFs = pokusQueries.maxDatPrijMazani().executeAsOneOrNull()?.dat_prij?.let(PragueTime::rok) ?: rokTed
        val bezici = ExportDb.zacatekRoku(maxOf(rok + 1, minOf(rokTed, rokFs)))
        val t = trzbaQueries.stavRokuMazani(bezici, uzavrenoDo, r).executeAsOne()
        val s = trzbaQueries.stornaMazani(r).executeAsOne()
        val prekazky = if (rok >= rokTed) {
            setOf(PrekazkaMazani.ROK_NEUKONCEN)
        } else {
            buildSet {
                if (ciselnaRadaQueries.radyOd(0).executeAsList().minOfOrNull { it.rok } != r) {
                    val nejde = trzbaQueries.starsiRokNejdeMazani(r).executeAsOne()
                    add(if (nejde) PrekazkaMazani.STARSI_ROK_NEJDE else PrekazkaMazani.NENI_NEJSTARSI)
                }
                if (!trzbaQueries.pozdejsiRokPotvrzenMazani(r, ExportDb.zacatekRoku(rok + 1)).executeAsOne()) {
                    add(PrekazkaMazani.CEKA_NA_DALSI_PRODEJ)
                }
                if (t.ceka > 0) add(PrekazkaMazani.CEKAJICI_TRZBY)
                if (t.odmitnute > 0) add(PrekazkaMazani.ODMITNUTE_TRZBY)
                if (t.v_bezicim_roce > 0) add(PrekazkaMazani.TRZBA_V_BEZICIM_ROCE)
                if (s.k_pozdejsimu > 0) add(PrekazkaMazani.STORNO_K_POZDEJSIMU_PRODEJI)
                if (ciselnaRadaQueries.otevrenaRezervace().executeAsList().isNotEmpty()) {
                    add(PrekazkaMazani.OTEVRENA_REZERVACE)
                }
                if (nevyrizenaQr(rok)) add(PrekazkaMazani.NEVYRIZENA_QR)
                if (posledniPouzitelny(r) == null) add(PrekazkaMazani.BEZ_OVERENEHO_EXPORTU)
            }
        }
        return PrehledMazani(
            rok = rok,
            prekazky = prekazky,
            odmitnute = t.odmitnute.toInt(),
            pocetTrzeb = t.pocet.toInt(),
            pocetCisel = ciselnaRadaQueries.pocetCiselRoku(r).executeAsOne().toInt(),
            prevedeStoren = s.prevede.toInt(),
            mimoUzaverku = t.mimo_uzaverku.toInt(),
            odlozeneDb = odlozene,
            poObnove = udalostQueries.idPosledniObnovy().executeAsOne() > 0L,
            castka = Halere(requireNotNull(t.castka)), // `coalesce` NULL nevrátí
        )
    }

    /** Nejnovější ověřený a nezastaralý export roku (`rocni` řadí podle id); jen ten smí být podkladem mazání. */
    private fun PokladnaDb.posledniPouzitelny(rok: Long): Export_dat? =
        exportQueries.rocni(rok).executeAsList().lastOrNull { it.overeno != null && !zastaraly(it) }

    /** Kontrola hodin jako před prodejem, bez auditu. */
    private fun PokladnaDb.hodinyNevedou(ted: Long): Boolean =
        with(core.prideleniCisla) { hodinyBezAuditu(ted) } != null

    /** Návrh vydala tato instance a kontrola souboru není starší než 30 minut (hodiny zpět = vypršel). */
    private fun plati(n: NavrhMazani, ted: Long) = n.vydal === this && ted - n.kontrolovano in 0..PLATNOST_NAVRHU_S

    // --- pomocné ---

    /** Neúspěch kontroly uložené kopie; `null` = kopie je právě tento export. */
    private fun chybaKopie(v: ExportVysledek<*>): MazaniVysledek<Nothing>? = when (v) {
        is ExportVysledek.Ok -> null
        ExportVysledek.NekonzistentniExport, ExportVysledek.PrilisVelky -> MazaniVysledek.SouborNesouhlasi
        ExportVysledek.Zastaraly, ExportVysledek.Neexistuje -> BEZ_EXPORTU
        is ExportVysledek.DbNedostupna -> MazaniVysledek.DbNedostupna(v.zdravi)
        is ExportVysledek.Chyba -> MazaniVysledek.Chyba(v.typ)
        else -> MazaniVysledek.Chyba("Export")
    }

    /** Kolik místa chybí do velikosti DB + 10 MiB (růst WAL při mazání, docs/48 kap. 2 bod 12); ≤ 0 = stačí. */
    private suspend fun chybiMista(): Long = withContext(Dispatchers.IO) {
        val nazev = SouborDb(core.prostredi).nazev
        val soubory = core.uloziste.soubory
        val velikost = (soubory.velikost(nazev) ?: 0L) + (soubory.velikost("$nazev-wal") ?: 0L)
        velikost + REZERVA_B - core.uloziste.upravy.volneMisto()
    }

    private suspend fun odlozene(): Int = withContext(Dispatchers.IO) { core.pocetOdlozenychDb() }

    private fun nazev(rok: Long, exportId: Long, verzeFormatu: Long) =
        NazvyExportu.rocni(core.prostredi, rok.toInt(), exportId, verzeFormatu)

    private suspend fun <T> cti(blok: PokladnaDb.() -> T): T =
        withContext(core.zapis.dispatcher) { core.brana.operace { core.brana.hlidej { core.db.blok() } } }

    private suspend fun <T> osetri(blok: suspend () -> MazaniVysledek<T>): MazaniVysledek<T> = try {
        if (core.rezim == RezimDb.JEN_OVERENI) MazaniVysledek.JenOvereni else blok()
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("SwallowedException") e: DbZavrenaException) {
        MazaniVysledek.DbNedostupna(core.zdravi.value)
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        // zpráva SQLite může nést hodnoty → jen typ
        core.log?.w { "Roční mazání selhalo: ${e::class.simpleName}" }
        if (core.zdravi.value != ZdraviDb.OK) {
            MazaniVysledek.DbNedostupna(core.zdravi.value)
        } else {
            MazaniVysledek.Chyba(e::class.simpleName ?: "?")
        }
    }

    private companion object {
        const val PLATNOST_NAVRHU_S = 30 * 60L
        const val REZERVA_B = 10L * 1024 * 1024
        const val OTISK_ZNAKU = 8
        val BEZ_EXPORTU = MazaniVysledek.Odmitnuto(setOf(PrekazkaMazani.BEZ_OVERENEHO_EXPORTU))
    }
}
