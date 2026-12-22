@file:OptIn(JenProTesty::class)

package cz.ok3nko.pokladna.jadro

import cz.ok3nko.pokladna.core.export.CilExportu
import cz.ok3nko.pokladna.core.export.Export
import cz.ok3nko.pokladna.core.export.ExportInfo
import cz.ok3nko.pokladna.core.export.ExportVysledek
import cz.ok3nko.pokladna.core.export.RocniExport
import cz.ok3nko.pokladna.core.export.RokEvidence
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.core.testovani.TestovaciTovarny
import kotlinx.coroutines.CompletableDeferred

/** Fake `Export` (docs/40 kap. 8): řízené výsledky, obsah zapisovaný do cíle a záznam volání. */
class FakeExport : Export {
    var rokyVysledek: ExportVysledek<List<RokEvidence>> = ExportVysledek.Ok(emptyList())
    var zalozVysledek: ExportVysledek<ExportInfo>? = null
    var zapisVysledek: ExportVysledek<ExportInfo>? = null
    var potvrdVysledek: ExportVysledek<ExportInfo>? = null
    var overVysledek: ExportVysledek<ExportInfo>? = null
    var neuplnyVysledek: ExportVysledek<Unit> = ExportVysledek.Ok(Unit)
    var uzaverkyVysledek: ExportVysledek<Unit> = ExportVysledek.Ok(Unit)
    var pripominkyVysledek: ExportVysledek<List<RocniExport>> = ExportVysledek.Ok(emptyList())

    /** Obsah, který `zapis*` pošle do cíle. */
    var obsah: ByteArray = "a;b\n1;2\n".encodeToByteArray()
    var vyjimka: Throwable? = null
    var branaRoky: CompletableDeferred<Unit>? = null

    /** Je-li nastaveno, `zapisRocni` čeká (běží „Pripravuje“ jako při skutečném generování). */
    var branaZapisRocni: CompletableDeferred<Unit>? = null

    /** Výjimka z `potvrd` a `overUlozeny`. */
    var vyjimkaPotvrzeni: Throwable? = null

    /** Je-li nastaveno, `potvrd` a `overUlozeny` po zaznamenání volání čekají. */
    var branaPotvrzeni: CompletableDeferred<Unit>? = null

    /** `overUlozeny` porovná bajty s [obsah] jako `core` s otiskem; neshoda = `NekonzistentniExport`. */
    var overujObsah: Boolean = false

    val volani = mutableListOf<String>()
    val overene = mutableListOf<ByteArray>()

    override suspend fun roky(): ExportVysledek<List<RokEvidence>> {
        volani += "roky"
        vyjimka?.let { throw it }
        branaRoky?.await()
        return rokyVysledek
    }

    override suspend fun zalozRocni(rok: Int): ExportVysledek<ExportInfo> {
        volani += "zalozRocni:$rok"
        vyjimka?.let { throw it }
        return zalozVysledek ?: ExportVysledek.Ok(TestovaciTovarny.exportInfo(id = 11, rok = rok))
    }

    override suspend fun zapisRocni(id: Long, cil: CilExportu): ExportVysledek<ExportInfo> {
        volani += "zapisRocni:$id"
        branaZapisRocni?.await()
        val v = zapisVysledek ?: ExportVysledek.Ok(TestovaciTovarny.exportInfo(id = id))
        if (v is ExportVysledek.Ok) cil.zapis(obsah, 0, obsah.size)
        return v
    }

    override suspend fun potvrd(id: Long): ExportVysledek<ExportInfo> {
        volani += "potvrd:$id"
        vyjimkaPotvrzeni?.let { throw it }
        branaPotvrzeni?.await()
        return potvrdVysledek ?: ExportVysledek.Ok(TestovaciTovarny.exportInfo(id = id, potvrzeno = 1_800_000_100))
    }

    override suspend fun overUlozeny(id: Long, bajty: ByteArray): ExportVysledek<ExportInfo> {
        volani += "overUlozeny:$id"
        overene += bajty
        vyjimkaPotvrzeni?.let { throw it }
        branaPotvrzeni?.await()
        if (overujObsah && !bajty.contentEquals(obsah)) return ExportVysledek.NekonzistentniExport
        return overVysledek ?: ExportVysledek.Ok(
            TestovaciTovarny.exportInfo(id = id, overeno = 1_800_000_200, otisk = "3fa81c0e" + "0".repeat(56)),
        )
    }

    override suspend fun zapisRocniNeuplny(rok: Int, cil: CilExportu): ExportVysledek<Unit> {
        volani += "zapisRocniNeuplny:$rok"
        if (neuplnyVysledek is ExportVysledek.Ok) cil.zapis(obsah, 0, obsah.size)
        return neuplnyVysledek
    }

    override suspend fun zapisObdobi(od: Long, doExkl: Long, cil: CilExportu): ExportVysledek<Unit> {
        volani += "zapisObdobi"
        return ExportVysledek.Ok(Unit)
    }

    override suspend fun zapisUzaverky(od: Long?, doExkl: Long?, cil: CilExportu): ExportVysledek<Unit> {
        volani += "zapisUzaverky"
        if (uzaverkyVysledek is ExportVysledek.Ok) cil.zapis(obsah, 0, obsah.size)
        return uzaverkyVysledek
    }

    /** Je-li nastaveno, `pripominky` po přečtení výsledku čeká (pomalé čtení vrátí starý stav). */
    var branaPripominky: CompletableDeferred<Unit>? = null

    /** Je-li nastaveno, `odloz` před zápisem čeká. */
    var branaOdloz: CompletableDeferred<Unit>? = null

    /** Výjimka z `odloz` (po zaznamenání volání). */
    var vyjimkaOdloz: Throwable? = null

    override suspend fun pripominky(): ExportVysledek<List<RocniExport>> {
        volani += "pripominky"
        vyjimka?.let { throw it }
        val vysledek = pripominkyVysledek
        branaPripominky?.await()
        return vysledek
    }

    /** Úspěšné odložení rok z [pripominkyVysledek] odebere (jako `core`). */
    var odlozVysledek: ExportVysledek<Unit> = ExportVysledek.Ok(Unit)

    override suspend fun odloz(rok: Int): ExportVysledek<Unit> {
        volani += "odloz:$rok"
        branaOdloz?.await()
        vyjimkaOdloz?.let { throw it }
        val p = pripominkyVysledek
        if (odlozVysledek is ExportVysledek.Ok && p is ExportVysledek.Ok) {
            pripominkyVysledek = ExportVysledek.Ok(p.hodnota.filter { it.rok != rok })
        }
        return odlozVysledek
    }
}
