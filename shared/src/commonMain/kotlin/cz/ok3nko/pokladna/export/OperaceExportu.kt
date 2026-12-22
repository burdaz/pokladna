package cz.ok3nko.pokladna.export

import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.core.export.CilExportu
import cz.ok3nko.pokladna.core.export.ExportVysledek
import cz.ok3nko.pokladna.core.export.NazvyExportu
import cz.ok3nko.pokladna.core.mazani.MazaniVysledek
import cz.ok3nko.pokladna.jadro.Jadro
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import cz.ok3nko.pokladna.jadro.neuspech
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.seconds

/** Připravený soubor: [prikaz] může nést doplněné id exportu, [stav] je krátký textový stav (docs/41 E6). */
class PripravenySoubor(val nazev: String, val bajty: ByteArray, val prikaz: PrikazExportu, val stav: String? = null) {
    override fun toString() = "PripravenySoubor"
}

sealed interface VysledekPripravy {
    class Ok(val soubor: PripravenySoubor) : VysledekPripravy {
        override fun toString() = "VysledekPripravy.Ok"
    }

    /** [prikaz] nese případně doplněné id už založeného exportu, aby opakování nezaložilo další. */
    data class Chyba(val chyba: ChybaToku, val prikaz: PrikazExportu? = null) : VysledekPripravy
}

sealed interface VysledekKontroly {
    data class Ok(val vysledek: VysledekToku) : VysledekKontroly

    data class Chyba(val chyba: ChybaToku) : VysledekKontroly
}

/**
 * Co se děje s konkrétním příkazem (docs/41 E3–E5): `TokUlozeni` nezná `Export` ani `core`, jen tuto operaci.
 * Implementace pro další druhy (záloha) přidá vlastní větve; limit čtení, kontrolu a potvrzení sdílení určuje
 * příkaz, ne obecný tok.
 */
interface OperaceExportu {
    /** Nejvyšší velikost zpětně čteného souboru příkazu (E3). */
    fun limitCteni(prikaz: PrikazExportu): Int = LIMIT_64_MIB

    /**
     * Vygeneruje obsah do paměti. [predchoziStav] je [PripravenySoubor.stav] poslední přípravy (po smrti procesu
     * smí příprava dát jiný obsah, E7). Nezakládá nic, co už příkaz nese (id exportu).
     */
    suspend fun priprav(prikaz: PrikazExportu, predchoziStav: String?): VysledekPripravy

    /**
     * Po zpětném čtení: [nacteno] a [zapsanoDelka] (délka zapsaná do cíle); [stavPripravy] je stav POSLEDNÍ přípravy
     * (E4, E6, E7).
     */
    suspend fun zkontroluj(
        prikaz: PrikazExportu,
        nacteno: ByteArray,
        zapsanoDelka: Int,
        stavPripravy: String?,
    ): VysledekKontroly

    /** Má se po sdílení zeptat „Uložili jste soubor mimo telefon?“ (E5). */
    fun sdileniPotvrzuje(prikaz: PrikazExportu): Boolean

    /** Odpověď „Ano“ na kartě po sdílení ([stavPripravy] poslední přípravy); `null` = hotovo. */
    suspend fun potvrdSdileni(prikaz: PrikazExportu, stavPripravy: String?): ChybaToku?
}

/** Paměťový cíl zápisu `core` (volá se postupně po částech, na jednom vlákně). */
internal class PametovyCil : CilExportu {
    private var data = ByteArray(POCATECNI)
    private var delka = 0

    override fun zapis(bajty: ByteArray, od: Int, delka: Int) {
        if (this.delka + delka > data.size) {
            data = data.copyOf(maxOf(data.size * 2, this.delka + delka))
        }
        bajty.copyInto(data, this.delka, od, od + delka)
        this.delka += delka
    }

    fun naPole(): ByteArray = data.copyOf(delka)

    private companion object {
        const val POCATECNI = 64 * 1024
    }
}

/** [OperaceExportu] nad `Jadro.export` (docs/40 kap. 4.2, 4.7). */
class OperaceExportuCore(
    private val zdroj: ZdrojJadra,
    private val logger: Logger? = null,
    private val generovani: CoroutineDispatcher = Dispatchers.Default,
) : OperaceExportu {
    private fun jadro(): Jadro? = (zdroj.stav.value as? StavJadra.Otevreno)?.jadro

    override suspend fun priprav(prikaz: PrikazExportu, predchoziStav: String?): VysledekPripravy {
        // po obnově procesu se jádro otevírá později než ViewModel: počkat, ne rovnou DbNedostupna
        val j = jadro() ?: withTimeoutOrNull(CEKANI_NA_DB) {
            (zdroj.stav.first { it is StavJadra.Otevreno } as StavJadra.Otevreno).jadro
        } ?: return VysledekPripravy.Chyba(ChybaToku.DbNedostupna)
        return bezpecne(
            "priprav",
            VysledekPripravy.Chyba(ChybaToku.Neocekavana) as VysledekPripravy,
            VysledekPripravy.Chyba(ChybaToku.PrilisVelky),
        ) {
            withContext(generovani) {
                when (prikaz) {
                    is PrikazExportu.Rocni -> pripravRocni(j, prikaz.rok, prikaz.exportId) {
                        PrikazExportu.Rocni(prikaz.rok, it)
                    }

                    is PrikazExportu.KopiePredMazanim -> pripravRocni(j, prikaz.rok, prikaz.exportId) {
                        PrikazExportu.KopiePredMazanim(prikaz.rok, it)
                    }

                    is PrikazExportu.RocniNeuplny -> {
                        val cil = PametovyCil()
                        j.export.zapisRocniNeuplny(prikaz.rok, cil).naPripravu(
                            NazvyExportu.rocniNeuplny(j.prostredi, prikaz.rok),
                            cil,
                            prikaz,
                        )
                    }

                    PrikazExportu.Uzaverky -> {
                        val cil = PametovyCil()
                        j.export.zapisUzaverky(null, null, cil).naPripravu(
                            NazvyExportu.uzaverky(j.prostredi, null, null),
                            cil,
                            prikaz,
                        )
                    }

                    PrikazExportu.Zaloha -> OperaceZalohy.priprav(j)
                }
            }
        }
    }

    /** [sId] = tentýž příkaz s id exportu; nese ho i chyba, aby opakování nezaložilo další export. */
    private suspend fun pripravRocni(
        j: Jadro,
        rok: Int,
        exportId: Long?,
        sId: (Long) -> PrikazExportu,
    ): VysledekPripravy {
        val id = exportId ?: when (val z = j.export.zalozRocni(rok)) {
            is ExportVysledek.Ok -> z.hodnota.id
            else -> return VysledekPripravy.Chyba(z.naChybu())
        }
        val novy = sId(id)
        val cil = PametovyCil()
        return when (val z = j.export.zapisRocni(id, cil)) {
            is ExportVysledek.Ok -> VysledekPripravy.Ok(PripravenySoubor(z.hodnota.nazevSouboru, cil.naPole(), novy))
            else -> VysledekPripravy.Chyba(z.naChybu(), novy)
        }
    }

    private fun ExportVysledek<Unit>.naPripravu(
        nazev: String,
        cil: PametovyCil,
        prikaz: PrikazExportu,
    ): VysledekPripravy = when (this) {
        is ExportVysledek.Ok -> VysledekPripravy.Ok(PripravenySoubor(nazev, cil.naPole(), prikaz))
        else -> VysledekPripravy.Chyba(naChybu())
    }

    override suspend fun zkontroluj(
        prikaz: PrikazExportu,
        nacteno: ByteArray,
        zapsanoDelka: Int,
        stavPripravy: String?,
    ): VysledekKontroly = when (prikaz) {
        is PrikazExportu.Rocni -> kontrolaRocni(prikaz, nacteno)

        is PrikazExportu.KopiePredMazanim -> kontrolaKopie(prikaz, nacteno)

        PrikazExportu.Zaloha -> kontrolaZalohy(nacteno, stavPripravy)

        // neúplný export a uzávěrky: bez záznamu a otisku v DB, jen délka přečteného = délka zapsaného
        else -> if (nacteno.size == zapsanoDelka) {
            VysledekKontroly.Ok(VysledekToku.Ulozeno)
        } else {
            VysledekKontroly.Chyba(ChybaToku.Zbytek)
        }
    }

    private suspend fun kontrolaZalohy(nacteno: ByteArray, stavPripravy: String?): VysledekKontroly {
        val j = jadro() ?: return VysledekKontroly.Chyba(ChybaToku.DbNedostupna)
        return bezpecne(
            "zalohaKontrola",
            VysledekKontroly.Chyba(ChybaToku.Neocekavana),
            VysledekKontroly.Chyba(ChybaToku.PrilisVelkyPriOvereni),
        ) { OperaceZalohy.zkontroluj(j, nacteno, stavPripravy) }
    }

    private suspend fun kontrolaRocni(prikaz: PrikazExportu.Rocni, nacteno: ByteArray): VysledekKontroly {
        val id = prikaz.exportId
        val j = jadro()
        return when {
            id == null -> VysledekKontroly.Chyba(ChybaToku.ChybaProgramu)

            j == null -> VysledekKontroly.Chyba(ChybaToku.DbNedostupna)

            else -> bezpecne(
                "overUlozeny",
                VysledekKontroly.Chyba(ChybaToku.Neocekavana),
                VysledekKontroly.Chyba(ChybaToku.PrilisVelkyPriOvereni),
            ) {
                when (val v = j.export.overUlozeny(id, nacteno)) {
                    // export zastaralý během ověření není ověřený: „vytvořte nový“
                    is ExportVysledek.Ok -> if (v.hodnota.zastaraly) {
                        VysledekKontroly.Chyba(ChybaToku.Zastaraly)
                    } else {
                        val otisk8 = v.hodnota.otisk.orEmpty().take(OTISK_ZNAKU)
                        VysledekKontroly.Ok(VysledekToku.Overeno(otisk8))
                    }

                    is ExportVysledek.NekonzistentniExport -> VysledekKontroly.Chyba(ChybaToku.UlozenyNeodpovida)

                    is ExportVysledek.PrilisVelky -> VysledekKontroly.Chyba(ChybaToku.PrilisVelkyPriOvereni)

                    else -> VysledekKontroly.Chyba(v.naChybu())
                }
            }
        }
    }

    /** Bajty zpětně přečtené z cíle jdou rovnou do `navrh`; nic jiného za kontrolu kopie neplatí (docs/48 kap. 5). */
    private suspend fun kontrolaKopie(
        prikaz: PrikazExportu.KopiePredMazanim,
        nacteno: ByteArray,
    ): VysledekKontroly {
        val id = prikaz.exportId
        val j = jadro()
        return when {
            id == null -> VysledekKontroly.Chyba(ChybaToku.ChybaProgramu)

            j == null -> VysledekKontroly.Chyba(ChybaToku.DbNedostupna)

            else -> bezpecne(
                "navrhMazani",
                VysledekKontroly.Chyba(ChybaToku.Neocekavana),
                VysledekKontroly.Chyba(ChybaToku.PrilisVelkyPriOvereni),
            ) {
                when (val v = j.mazani.navrh(id, nacteno)) {
                    is MazaniVysledek.Ok -> VysledekKontroly.Ok(VysledekToku.KopieZkontrolovana(v.hodnota))
                    else -> VysledekKontroly.Chyba(ChybaToku.KopieOdmitnuta(v.neuspech()))
                }
            }
        }
    }

    override fun sdileniPotvrzuje(prikaz: PrikazExportu): Boolean =
        prikaz is PrikazExportu.Rocni || prikaz == PrikazExportu.Zaloha

    override suspend fun potvrdSdileni(prikaz: PrikazExportu, stavPripravy: String?): ChybaToku? {
        val j = jadro()
        val id = (prikaz as? PrikazExportu.Rocni)?.exportId
        return when {
            prikaz == PrikazExportu.Zaloha && j == null -> ChybaToku.DbNedostupna

            prikaz == PrikazExportu.Zaloha && j != null ->
                bezpecne("zalohaPotvrd", ChybaToku.Neocekavana as ChybaToku?) {
                    OperaceZalohy.potvrdSdileni(j, stavPripravy)
                }

            prikaz !is PrikazExportu.Rocni -> null

            id == null -> ChybaToku.ChybaProgramu

            j == null -> ChybaToku.DbNedostupna

            else -> bezpecne("potvrd", ChybaToku.Neocekavana as ChybaToku?) {
                when (val r = j.export.potvrd(id)) {
                    is ExportVysledek.Ok -> if (r.hodnota.zastaraly) ChybaToku.Zastaraly else null
                    else -> r.naChybu()
                }
            }
        }
    }

    /** Výjimka z `core` (chyba programu) nesmí shodit aplikaci; do logu jen `simpleName`, výsledek je [pad]. */
    private suspend fun <T> bezpecne(operace: String, pad: T, padPamet: T = pad, blok: suspend () -> T): T = try {
        blok()
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught") e: Throwable) {
        // nedostatek paměti při přípravě (až 64 MiB) je „příliš velký“, ne pád; jiná chyba programu (`Error`) se nechá
        if (e is Error && !jeNedostatekPameti(e)) throw e
        val typ = e::class.simpleName ?: "Throwable"
        logger?.w { "export $operace vyjimka=$typ" }
        if (jeNedostatekPameti(e)) padPamet else pad
    }

    private companion object {
        const val OTISK_ZNAKU = 8
        val CEKANI_NA_DB = 30.seconds
    }
}

/** Mapování negativních větví `ExportVysledek` (docs/40 kap. 4.7). */
@Suppress("CyclomaticComplexMethod") // vyčerpávající `when` nad `ExportVysledek`: jedna větev = jedna chyba
internal fun ExportVysledek<*>.naChybu(): ChybaToku = when (this) {
    is ExportVysledek.Ok -> ChybaToku.ChybaProgramu
    ExportVysledek.Neexistuje -> ChybaToku.Neexistuje
    is ExportVysledek.NeniUplny -> ChybaToku.NeniUplny(prekazky)
    ExportVysledek.Zastaraly -> ChybaToku.Zastaraly
    ExportVysledek.NeplatneObdobi -> ChybaToku.ChybaProgramu
    ExportVysledek.PrilisVelky -> ChybaToku.PrilisVelky
    ExportVysledek.NekonzistentniExport, ExportVysledek.JinaVerzeFormatu -> ChybaToku.ObsahSeZmenil
    is ExportVysledek.NekonzistentniRada -> ChybaToku.NekonzistentniRada(rok, z)
    is ExportVysledek.NekonzistentniData -> ChybaToku.NekonzistentniData
    ExportVysledek.ChybaZapisu -> ChybaToku.Priprava
    ExportVysledek.JenOvereni -> ChybaToku.JenOvereni
    ExportVysledek.NeverohodnyCas -> ChybaToku.NeverohodnyCas
    is ExportVysledek.DbNedostupna -> ChybaToku.DbNedostupna
    is ExportVysledek.Chyba -> ChybaToku.Neocekavana
}
