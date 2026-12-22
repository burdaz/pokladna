package cz.ok3nko.pokladna.core.export

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.crypto.Sha256
import cz.ok3nko.eet.format.PragueTime
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.db.DbZavrenaException
import cz.ok3nko.pokladna.core.db.Export_dat
import cz.ok3nko.pokladna.core.db.PokladnaDb
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.zaloha.ZaplacenaQr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException

/** Názvy souborů exportů (docs/35 kap. 7.2); `PROD` / `TEST` podle prostředí, verze formátu v názvu. */
object NazvyExportu {
    fun rocni(prostredi: EetEnvironment, rok: Int, exportId: Long, verzeFormatu: Long = Sloupec.VERZE.toLong()) =
        "pokladna_${znacka(prostredi)}_${rok}_e${exportId}_v$verzeFormatu.csv"

    /** Neúplný roční export (bez záznamu): `pokladna_<PROD|TEST>_<rok>_neuplny_v1.csv`. */
    fun rocniNeuplny(prostredi: EetEnvironment, rok: Int) =
        "pokladna_${znacka(prostredi)}_${rok}_neuplny_v${Sloupec.VERZE}.csv"

    /** Průběžný export: `pokladna_<PROD|TEST>_<od>_<do>_v1.csv` (dny `RRRRMMDD` v Praze, `do` = poslední den). */
    fun obdobi(prostredi: EetEnvironment, od: Long, doExkl: Long) =
        "pokladna_${znacka(prostredi)}_${den(od)}_${den(doExkl - 1)}_v${Sloupec.VERZE}.csv"

    /** Export uzávěrek: `pokladna_<PROD|TEST>_uzaverky_<od>_<do>_v1.csv`; chybějící mez = `zacatek` / `dosud`. */
    fun uzaverky(prostredi: EetEnvironment, od: Long?, doExkl: Long?) =
        "pokladna_${znacka(prostredi)}_uzaverky_${od?.let(::den) ?: "zacatek"}_" +
            "${doExkl?.let { den(it - 1) } ?: "dosud"}_v${Sloupec.VERZE}.csv"

    /**
     * Seznam vzorů platných názvů souborů exportů (jen ASCII, bez `/` a `..`); používá ho `shared` při kopii pro
     * sdílení i při úklidu (docs/41 E1). Další druhy souborů (záloha) přidají vlastní vzor.
     */
    private val vzory: List<Regex> = listOf(
        Regex("^pokladna_(PROD|TEST)_[0-9]{4}_e[0-9]{1,18}_v[0-9]{1,3}\\.csv$"),
        Regex("^pokladna_(PROD|TEST)_[0-9]{4}_neuplny_v[0-9]{1,3}\\.csv$"),
        Regex("^pokladna_(PROD|TEST)_[0-9]{8}_[0-9]{8}_v[0-9]{1,3}\\.csv$"),
        Regex("^pokladna_(PROD|TEST)_uzaverky_(zacatek|[0-9]{8})_(dosud|[0-9]{8})_v[0-9]{1,3}\\.csv$"),
        // záloha (docs/41 kap. 2.3): `pokladna_<PROD|TEST>_zaloha_<RRRRMMDD>_<HHMM>_v1.zip`
        Regex("^pokladna_(PROD|TEST)_zaloha_[0-9]{8}_[0-9]{4}_v[0-9]{1,3}\\.zip$"),
    )

    /** `true`, odpovídá-li [nazev] některému vzoru názvu exportu (bez přípony `.tmp`). */
    fun jePlatny(nazev: String): Boolean = vzory.any { it.matches(nazev) }

    private fun znacka(p: EetEnvironment) = if (p == EetEnvironment.PRODUKCE) "PROD" else "TEST"

    private fun den(epochS: Long) = PragueTime.format(epochS).take(DEN_ZNAKU).replace("-", "")

    private const val DEN_ZNAKU = 10
}

/**
 * Odvozená zastaralost exportu (docs/35 kap. 7.6 (a)–(c)); čte DB, volá se ve čtení nebo v zápisové transakci. Jiná
 * verze formátu zastaralost není: po aktualizaci by se znovu připomínaly roky, které obsluha už uložila.
 */
internal fun PokladnaDb.zastaraly(e: Export_dat): Boolean =
    udalostQueries.zastaralostExportu(e.udalost_max).executeAsOne() ||
        ciselnaRadaQueries.pocetCiselRoku(e.rok).executeAsOne() != e.pocet_cisel ||
        trzbaQueries.pocetTrzebRoku(e.rok).executeAsOne() != e.pocet_trzeb ||
        trzbaQueries.maxIdRoku(e.rok).executeAsOne() > e.trzba_max

/** Rok z prvních dvou číslic čísla dokladu `RR…` (2026–2099). */
private const val ROK_ZAKLAD = 2000

/**
 * Rok [rok] má QR, o které obsluha ještě nerozhodla: zaplacená před restartem řady, nebo zaplacená před restartem
 * a propadlá obnovou (`obnova.zaplacene_qr`; rok je v čísle `RR…`).
 */
internal fun PokladnaDb.nevyrizenaQr(rok: Int): Boolean =
    ciselnaRadaQueries.qrCekajiciVRoce(rok.toLong()).executeAsList().isNotEmpty() ||
        ZaplacenaQr.parsuj(konfiguraceQueries.nastaveni(ZaplacenaQr.KLIC).executeAsOneOrNull())
            .any { ROK_ZAKLAD + it.poradCis.substring(0, 2).toInt() == rok }

/**
 * Implementace [Export] nad DB (docs/35 kap. 7). Zápisové labely `exportQueries` (`vlozit`, `doplnitOtisk`, `potvrdit`,
 * `overit`) jen tady (Z20). Čtení běží po stránkách přes dispečer zápisů a bránu ([CteniDb]), ne v jedné dlouhé
 * transakci; konzistenci drží meze snímku (`trzba_max`, `udalost_max`, `rowid`) a konečnost čtených řádků (kap. 7.6).
 */
@Suppress("TooManyFunctions") // jedna služba = jeden soubor (Z20 hlídá cestu export/)
internal class ExportDb(private val core: PokladnaCore) :
    Export,
    CteniDb {
    override suspend fun <T> cti(blok: PokladnaDb.() -> T): T {
        val v = withContext(core.zapis.dispatcher) { core.brana.operace { core.brana.hlidej { core.db.blok() } } }
        poCteni?.invoke()
        return v
    }

    // --- přehled ---

    override suspend fun roky(): ExportVysledek<List<RokEvidence>> = osetri {
        // jako ostatní operace: DB jen pro ověření nic neexportuje (UI ukáže hlášku režimu, docs/40 kap. 4.6)
        if (core.rezim == RezimDb.JEN_OVERENI) return@osetri ExportVysledek.JenOvereni
        val ted = core.ted()
        val aktualniRok = PragueTime.rok(ted)
        val odlozene = odlozene()
        ExportVysledek.Ok(
            cti {
                ciselnaRadaQueries.roky().executeAsList().map { rok ->
                    val stav = trzbaQueries.stavRoku(rok).executeAsOne()
                    RokEvidence(
                        rok.toInt(),
                        ciselnaRadaQueries.pocetCiselRoku(rok).executeAsOne().toInt(),
                        stav.pocet.toInt(),
                        stav.nepotvrzene.toInt(),
                        exportQueries.rocni(rok).executeAsList().map { info(it, zastaraly(it)) },
                        prekazky(rok.toInt(), aktualniRok, stav.nepotvrzene),
                        odlozene,
                    )
                }
            },
        )
    }

    // --- roční úplný export ---

    override suspend fun zalozRocni(rok: Int): ExportVysledek<ExportInfo> = osetri {
        if (core.rezim == RezimDb.JEN_OVERENI) return@osetri ExportVysledek.JenOvereni
        if (rok !in MIN_ROK..MAX_ROK) return@osetri ExportVysledek.NeplatneObdobi
        core.stavRady.nactiJednou() // jako prodej: čas FS z trezoru před transakcí (jen PRODUKCE)
        core.zapis.zapis {
            val ted = core.ted()
            // datum vzniku (export_dat.vytvoreno) se bere až po kontrole hodin (docs/35 kap. 0.1a)
            if (with(core.prideleniCisla) { hodinyBezAuditu(ted) } != null) return@zapis ExportVysledek.NeverohodnyCas
            // rok bez čísel nemá co exportovat (trigger export_dat_vznik takový záznam pro obnovu připouští, API ne)
            if (ciselnaRadaQueries.pocetCiselRoku(rok.toLong()).executeAsOne() == 0L) {
                return@zapis ExportVysledek.Neexistuje
            }
            val stav = trzbaQueries.stavRoku(rok.toLong()).executeAsOne()
            val prekazky = prekazky(rok, PragueTime.rok(ted), stav.nepotvrzene)
            if (prekazky.isNotEmpty()) return@zapis ExportVysledek.NeniUplny(prekazky)
            exportQueries.vlozit(
                rok.toLong(),
                Sloupec.VERZE.toLong(),
                trzbaQueries.maxId().executeAsOne(),
                udalostQueries.maxId().executeAsOne(),
                stav.pocet,
                ciselnaRadaQueries.pocetCiselRoku(rok.toLong()).executeAsOne(),
                ted,
            )
            val id = exportQueries.vlozenoId().executeAsOne()
            ExportVysledek.Ok(info(checkNotNull(exportQueries.podleId(id).executeAsOneOrNull()), false))
        }
    }

    override suspend fun zapisRocni(id: Long, cil: CilExportu): ExportVysledek<ExportInfo> = osetri {
        if (core.rezim == RezimDb.JEN_OVERENI) return@osetri ExportVysledek.JenOvereni
        val e = cti { exportQueries.podleId(id).executeAsOneOrNull() } ?: return@osetri ExportVysledek.Neexistuje
        if (cti { zastaraly(e) }) return@osetri ExportVysledek.Zastaraly
        // generátor píše jen svou verzi formátu; záznam dřívější verze by nikdy nedal týž otisk (docs/48 kap. 5)
        if (e.verze_formatu != Sloupec.VERZE.toLong()) return@osetri ExportVysledek.JinaVerzeFormatu
        val rok = e.rok.toInt()
        val rozsah = RozsahExportu(
            rokOd = rok,
            rokDo = rok,
            od = Long.MIN_VALUE,
            doExkl = Long.MAX_VALUE,
            trzbaMax = e.trzba_max,
            udalostMax = e.udalost_max,
            ridMax = cti { ciselnaRadaQueries.snimekId().executeAsOne().idC },
            casUdalostiOd = zacatekRoku(rok),
            casUdalostiDo = zacatekRoku(rok + 1),
            prisneRada = true,
            metadata = metadata(
                "export=$id;prostredi=${core.prostredi};rok=$rok;stav=uplny;" +
                    "vytvoreno=${PragueTime.format(e.vytvoreno)};trzba_max=${e.trzba_max};udalost_max=${e.udalost_max}",
                // odlozene_db se do úplného exportu nedává: obsah musí být deterministický (kap. 7.6, odchylka)
                odlozene = null,
            ),
        )
        val g = when (val v = generuj(rozsah)) {
            is ExportVysledek.Ok -> v.hodnota
            else -> return@osetri v.bezHodnoty()
        }
        if (g.pocetCisel.toLong() != e.pocet_cisel || g.pocetTrzeb.toLong() != e.pocet_trzeb) {
            return@osetri ExportVysledek.NekonzistentniExport
        }
        val otisk = spocitejOtisk(g.bajty)
        val ulozeny = e.otisk_sha256
        if (ulozeny != null && ulozeny != otisk) return@osetri ExportVysledek.NekonzistentniExport
        val aktualni = if (ulozeny == null) {
            doplnOtisk(id, otisk) ?: return@osetri ExportVysledek.NekonzistentniExport
        } else {
            e
        }
        if (!zapisDoCile(g.bajty, cil)) return@osetri ExportVysledek.ChybaZapisu
        ExportVysledek.Ok(cti { info(aktualni, zastaraly(aktualni)) })
    }

    override suspend fun potvrd(id: Long): ExportVysledek<ExportInfo> = osetri {
        if (core.rezim == RezimDb.JEN_OVERENI) return@osetri ExportVysledek.JenOvereni
        val e = cti { exportQueries.podleId(id).executeAsOneOrNull() } ?: return@osetri ExportVysledek.Neexistuje
        if (cti { zastaraly(e) }) return@osetri ExportVysledek.Zastaraly
        if (e.otisk_sha256 == null) return@osetri ExportVysledek.NekonzistentniExport
        if (e.potvrzeno != null) return@osetri ExportVysledek.Ok(cti { info(e, false) })
        predZapisem?.invoke()
        // zastaralost se zkouší znovu ve stejné transakci jako zápis: export, který zastaral po první kontrole,
        // se nesmí potvrdit
        val po = core.zapis.zapis {
            val aktualni = checkNotNull(exportQueries.podleId(id).executeAsOneOrNull()) { "Export zmizel" }
            if (zastaraly(aktualni)) return@zapis null
            exportQueries.potvrdit(core.ted(), id)
            checkNotNull(exportQueries.podleId(id).executeAsOneOrNull()) { "Export zmizel" }
        } ?: return@osetri ExportVysledek.Zastaraly
        check(po.potvrzeno != null) { "Potvrzení se nezapsalo" }
        ExportVysledek.Ok(cti { info(po, false) })
    }

    override suspend fun overUlozeny(id: Long, bajty: ByteArray): ExportVysledek<ExportInfo> = osetri {
        if (core.rezim == RezimDb.JEN_OVERENI) return@osetri ExportVysledek.JenOvereni
        val e = cti { exportQueries.podleId(id).executeAsOneOrNull() } ?: return@osetri ExportVysledek.Neexistuje
        if (cti { zastaraly(e) }) return@osetri ExportVysledek.Zastaraly
        val otisk = e.otisk_sha256 ?: return@osetri ExportVysledek.NekonzistentniExport
        if (bajty.size > limitBajtu) return@osetri ExportVysledek.PrilisVelky
        if (spocitejOtisk(bajty) != otisk) return@osetri ExportVysledek.NekonzistentniExport
        if (e.overeno != null) return@osetri ExportVysledek.Ok(cti { info(e, false) })
        predZapisem?.invoke()
        // zastaralost se zkouší znovu ve stejné transakci jako zápis `overeno` (podklad mazání roku)
        val po = core.zapis.zapis {
            val aktualni = checkNotNull(exportQueries.podleId(id).executeAsOneOrNull()) { "Export zmizel" }
            if (zastaraly(aktualni)) return@zapis null
            exportQueries.overit(core.ted(), id)
            checkNotNull(exportQueries.podleId(id).executeAsOneOrNull()) { "Export zmizel" }
        } ?: return@osetri ExportVysledek.Zastaraly
        check(po.overeno != null) { "Ověření se nezapsalo" }
        ExportVysledek.Ok(cti { info(po, false) })
    }

    // --- neúplný a průběžný export (bez záznamu a otisku) ---

    override suspend fun zapisRocniNeuplny(rok: Int, cil: CilExportu): ExportVysledek<Unit> = osetri {
        if (core.rezim == RezimDb.JEN_OVERENI) return@osetri ExportVysledek.JenOvereni
        if (rok !in MIN_ROK..MAX_ROK) return@osetri ExportVysledek.NeplatneObdobi
        val s = snimek()
        val rozsah = RozsahExportu(
            rok, rok, Long.MIN_VALUE, Long.MAX_VALUE, s.trzbaMax, s.udalostMax, s.ridMax,
            zacatekRoku(rok), zacatekRoku(rok + 1), prisneRada = true,
            metadata = metadata(
                "export=-;prostredi=${core.prostredi};rok=$rok;stav=neuplny;" +
                    "vytvoreno=${PragueTime.format(core.ted())};trzba_max=${s.trzbaMax};udalost_max=${s.udalostMax}",
                odlozene(),
            ),
        )
        zapisBezZaznamu(rozsah, cil)
    }

    override suspend fun zapisObdobi(od: Long, doExkl: Long, cil: CilExportu): ExportVysledek<Unit> = osetri {
        if (core.rezim == RezimDb.JEN_OVERENI) return@osetri ExportVysledek.JenOvereni
        if (od >= doExkl) return@osetri ExportVysledek.NeplatneObdobi
        val s = snimek()
        val rozsah = RozsahExportu(
            MIN_ROK, MAX_ROK, od, doExkl, s.trzbaMax, s.udalostMax, s.ridMax,
            od, doExkl, prisneRada = false,
            metadata = metadata(
                "export=-;prostredi=${core.prostredi};stav=prubezny;od=${PragueTime.format(od)};" +
                    "do=${PragueTime.format(doExkl)};vytvoreno=${PragueTime.format(core.ted())};" +
                    "trzba_max=${s.trzbaMax};udalost_max=${s.udalostMax}",
                odlozene(),
            ),
        )
        zapisBezZaznamu(rozsah, cil)
    }

    override suspend fun zapisUzaverky(od: Long?, doExkl: Long?, cil: CilExportu): ExportVysledek<Unit> = osetri {
        if (core.rezim == RezimDb.JEN_OVERENI) return@osetri ExportVysledek.JenOvereni
        if (od != null && doExkl != null && od >= doExkl) return@osetri ExportVysledek.NeplatneObdobi
        val radky = cti { uzaverkaQueries.vObdobi(od, doExkl).executeAsList() }
        val info = "format=pokladna-uzaverky;verze=${Sloupec.VERZE};prostredi=${core.prostredi};" +
            "vytvoreno=${PragueTime.format(core.ted())};pocet=${radky.size};neutralizace=apostrof"
        val out = BajtovyBufer(limitBajtu)
        val ok = out.pridej(Csv.BOM) && out.pridej(UzaverkyCsv.hlavicka()) && out.pridej(UzaverkyCsv.metadata(info)) &&
            radky.all { out.pridej(UzaverkyCsv.radek(it)) }
        when {
            !ok -> ExportVysledek.PrilisVelky
            zapisDoCile(out.bajty(), cil) -> ExportVysledek.Ok(Unit)
            else -> ExportVysledek.ChybaZapisu
        }
    }

    override suspend fun pripominky(): ExportVysledek<List<RocniExport>> = osetri {
        if (core.rezim == RezimDb.JEN_OVERENI || core.prostredi != EetEnvironment.PRODUKCE) {
            return@osetri ExportVysledek.Ok(emptyList())
        }
        val ted = core.ted()
        val aktualniRok = PragueTime.rok(ted)
        ExportVysledek.Ok(
            cti {
                ciselnaRadaQueries.roky().executeAsList().filter { it < aktualniRok }.mapNotNull { rok ->
                    val odlozeno = konfiguraceQueries.nastaveni("$KLIC_PRIPOMINKY$rok").executeAsOneOrNull()
                        ?.toLongOrNull()
                    val vyrizeno = exportQueries.rocni(rok).executeAsList()
                        .any { (it.potvrzeno != null || it.overeno != null) && !zastaraly(it) }
                    if (vyrizeno || (odlozeno != null && ted < odlozeno)) {
                        null
                    } else {
                        RocniExport(rok.toInt(), trzbaQueries.stavRoku(rok).executeAsOne().nepotvrzene.toInt())
                    }
                }
            },
        )
    }

    override suspend fun odloz(rok: Int): ExportVysledek<Unit> = osetri {
        if (core.rezim == RezimDb.JEN_OVERENI) return@osetri ExportVysledek.JenOvereni
        if (rok !in MIN_ROK..MAX_ROK) return@osetri ExportVysledek.NeplatneObdobi
        core.zapis.zapis {
            konfiguraceQueries.ulozitNastaveni("$KLIC_PRIPOMINKY$rok", (core.ted() + ODLOZENI_PRIPOMINKY_S).toString())
        }
        ExportVysledek.Ok(Unit)
    }

    private suspend fun zapisBezZaznamu(rozsah: RozsahExportu, cil: CilExportu): ExportVysledek<Unit> {
        val v = generuj(rozsah)
        // čte se po stránkách: smazání roku mezi nimi by dalo soubor s částí dat, který vypadá v pořádku
        val zastaraly = cti { udalostQueries.zastaralostExportu(rozsah.udalostMax).executeAsOne() }
        return when {
            zastaraly -> ExportVysledek.Zastaraly
            v !is ExportVysledek.Ok -> v.bezHodnoty()
            zapisDoCile(v.hodnota.bajty, cil) -> ExportVysledek.Ok(Unit)
            else -> ExportVysledek.ChybaZapisu
        }
    }

    // --- pomocné ---

    /** Horní mez velikosti souboru; testy ji snižují. */
    internal var limitBajtu: Int = ExportGenerator.LIMIT_BAJTU

    /** Jen pro testy: běží po první kontrole zastaralosti a před zápisovou transakcí `potvrd` / `overUlozeny`. */
    internal var predZapisem: (suspend () -> Unit)? = null

    /** Jen pro testy: běží po každém čtení DB (mezi stránkami), mimo dispečer zápisů. */
    internal var poCteni: (suspend () -> Unit)? = null

    private class Snimek(val trzbaMax: Long, val udalostMax: Long, val ridMax: Long)

    private suspend fun snimek(): Snimek = cti {
        Snimek(
            trzbaQueries.maxId().executeAsOne(),
            udalostQueries.maxId().executeAsOne(),
            ciselnaRadaQueries.snimekId().executeAsOne().idC,
        )
    }

    private suspend fun odlozene(): Int = withContext(Dispatchers.IO) { core.pocetOdlozenychDb() }

    /** Metadata: `neutralizace=apostrof` vždy, `odlozene_db` jen když je [odlozene] ≠ null (`-1` = nezjištěno). */
    private fun metadata(zaklad: String, odlozene: Int?): String =
        "format=pokladna-export;verze=${Sloupec.VERZE};$zaklad;neutralizace=apostrof" +
            (odlozene?.let { ";odlozene_db=$it" } ?: "")

    /** Doplní otisk (jednou); `null` = někdo jiný zapsal jiný otisk. */
    private suspend fun doplnOtisk(id: Long, otisk: String): Export_dat? = core.zapis.zapis {
        exportQueries.doplnitOtisk(otisk, id)
        exportQueries.podleId(id).executeAsOneOrNull()?.takeIf { it.otisk_sha256 == otisk }
    }

    /** Zápis do [cil] po částech na `Dispatchers.IO` (volající je často Main; [CilExportu] píše do souboru). */
    private suspend fun zapisDoCile(bajty: ByteArray, cil: CilExportu): Boolean = withContext(Dispatchers.IO) {
        try {
            var od = 0
            while (od < bajty.size) {
                val delka = minOf(CHUNK, bajty.size - od)
                cil.zapis(bajty, od, delka)
                od += delka
            }
            true
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            // zpráva může nést cestu k souboru → jen typ
            core.log?.w { "Zápis exportu selhal: ${e::class.simpleName}" }
            false
        }
    }

    /** SHA-256 (hex) mimo vlákno volajícího (CPU práce přes celý soubor). */
    private suspend fun spocitejOtisk(bajty: ByteArray): String =
        withContext(Dispatchers.Default) { hex(Sha256.digest(bajty)) }

    /** Generování řádků mimo vlákno volajícího; čtení DB si samo přepíná na dispečer zápisů ([cti]). */
    private suspend fun generuj(rozsah: RozsahExportu): ExportVysledek<Vygenerovano> =
        withContext(Dispatchers.Default) { ExportGenerator(this@ExportDb, rozsah, limitBajtu).generuj() }

    private fun PokladnaDb.prekazky(rok: Int, aktualniRok: Int, nepotvrzene: Long): Set<PrekazkaUplnosti> = buildSet {
        if (rok >= aktualniRok) add(PrekazkaUplnosti.ROK_NEUKONCEN)
        if (nepotvrzene > 0) add(PrekazkaUplnosti.NEPOTVRZENE_TRZBY)
        if (ciselnaRadaQueries.rezervovanoVRoce(rok.toLong()).executeAsOne()) add(PrekazkaUplnosti.OTEVRENA_REZERVACE)
        if (nevyrizenaQr(rok)) add(PrekazkaUplnosti.NEVYRIZENA_QR)
    }

    private fun info(e: Export_dat, zastaraly: Boolean) = ExportInfo(
        id = e.id,
        rok = e.rok.toInt(),
        vytvoreno = e.vytvoreno,
        potvrzeno = e.potvrzeno,
        overeno = e.overeno,
        otisk = e.otisk_sha256,
        zastaraly = zastaraly,
        nazevSouboru = NazvyExportu.rocni(core.prostredi, e.rok.toInt(), e.id, e.verze_formatu),
        pocetTrzeb = e.pocet_trzeb.toInt(),
        pocetCisel = e.pocet_cisel.toInt(),
    )

    @Suppress("UNCHECKED_CAST") // jiné než Ok je nezávislé na T (ExportVysledek<out T>)
    private fun <T> ExportVysledek<T>.bezHodnoty(): ExportVysledek<Nothing> = this as ExportVysledek<Nothing>

    private suspend fun <T> osetri(blok: suspend () -> ExportVysledek<T>): ExportVysledek<T> = try {
        blok()
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("SwallowedException") e: DbZavrenaException) {
        ExportVysledek.DbNedostupna(core.zdravi.value)
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        // zpráva SQLite může nést hodnoty → jen typ
        core.log?.w { "Export selhal: ${e::class.simpleName}" }
        if (core.zdravi.value != ZdraviDb.OK) {
            ExportVysledek.DbNedostupna(core.zdravi.value)
        } else {
            ExportVysledek.Chyba(e::class.simpleName ?: "?")
        }
    }

    companion object {
        private const val MIN_ROK = 2026
        private const val MAX_ROK = 2099
        private const val CHUNK = 64 * 1024
        internal const val KLIC_PRIPOMINKY = "pripominka_exportu."

        private const val ODLOZENI_PRIPOMINKY_S = 14 * 86_400L

        /** 1. 1. [rok] 00:00 v Praze (leden = SEČ, UTC+1), epoch s. */
        fun zacatekRoku(rok: Int): Long = dnuOdEpochy(rok) * SEKUND_ZA_DEN - SEC_OFFSET_S

        /** Dny od 1. 1. 1970 do 1. 1. [rok] (proleptický gregoriánský kalendář; algoritmus days_from_civil). */
        @Suppress("MagicNumber") // konstanty algoritmu days_from_civil
        private fun dnuOdEpochy(rok: Int): Long {
            val y = rok - 1L // leden: rok se posouvá o 1 (březnový rok)
            val era = if (y >= 0) y / ROKU_V_ERE else (y - ROKU_V_ERE + 1) / ROKU_V_ERE
            val yoe = y - era * ROKU_V_ERE
            val doy = LEDEN_DOY // (153 * (1 + 9) + 2) / 5 + 1 - 1
            val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
            return era * DNU_V_ERE + doe - POSUN_EPOCHY
        }

        @Suppress("MagicNumber") // bajt na dvě hex číslice
        private fun hex(b: ByteArray): String =
            b.joinToString("") { (it.toInt() and 0xFF).toString(16).padStart(2, '0') }

        private const val SEKUND_ZA_DEN = 86_400L
        private const val SEC_OFFSET_S = 3_600L
        private const val ROKU_V_ERE = 400L
        private const val DNU_V_ERE = 146_097L
        private const val POSUN_EPOCHY = 719_468L
        private const val LEDEN_DOY = 306L
    }
}
