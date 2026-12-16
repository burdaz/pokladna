package cz.ok3nko.pokladna.core.export

import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.STARSI
import cz.ok3nko.pokladna.core.db.TestDb
import cz.ok3nko.pokladna.core.db.dotazLong
import cz.ok3nko.pokladna.core.db.lit
import cz.ok3nko.pokladna.core.db.pripravDb
import cz.ok3nko.pokladna.core.model.StavCisla
import cz.ok3nko.pokladna.core.model.StavPokusu
import cz.ok3nko.pokladna.core.model.TypUdalosti
import cz.ok3nko.pokladna.core.model.UcelCisla
import kotlin.test.assertIs

// Fixtura golden souboru CSV verze 1 (docs/35 kap. 12): malý, plně deterministický roční export (pevné UUID, časy).

private const val UUID_1 = "11111111-1111-4111-8111-111111111111"
private const val UUID_2 = "22222222-2222-4222-8222-222222222222"
private const val UUID_3 = "33333333-3333-4333-8333-333333333333"
private const val UUID_4 = "44444444-4444-4444-8444-444444444444"

/** Pokus s pevným UUID: [stav] ukončený; PRIJATO potvrdí tržbu. */
private fun TestDb.pokusFixni(trzbaId: Long, uuid: String, stav: StavPokusu): Long {
    vloz("pokus_odeslani", pokusRadek(trzbaId) + ("uuid_zpravy" to lit(uuid)))
    val id = maxId("pokus_odeslani")
    if (stav == StavPokusu.PRIJATO) {
        val pok = pokProstredi(uuid)
        ukonci(id, StavPokusu.PRIJATO, pok = pok, datPrij = cas + 2)
        db.trzbaQueries.potvrdit(pok, cas + 2, trzbaId)
    } else {
        ukonci(id, stav)
    }
    return id
}

/** Rok 2026 s čísly HOTOVE (dva pokusy, dvě položky), propadlé QR a vyřízená QR po restartu + audity všech druhů. */
internal fun TestDb.goldenRok() {
    pokladna()
    audit(TypUdalosti.ZMENA_POKLADNY, "prvni;z=->0;drivePouzivano=0", T1 - 100)
    val prvni = trzbaV(cisloV(STARSI, T1), T1, celkem = 12_345, hotove = 12_345)
    db.polozkaQueries.vlozit(prvni, 1, "=Párek | \"hot-dog\"", 2000, 4_000, 8_000, null)
    db.polozkaQueries.vlozit(prvni, 2, "Káva", 1500, 2_890, 4_345, null)
    pokusFixni(prvni, UUID_1, StavPokusu.DOCASNA_CHYBA)
    val p2 = pokusFixni(prvni, UUID_2, StavPokusu.PRIJATO)
    varovani(p2)
    audit(TypUdalosti.NEVEROHODNY_CAS, "potvrzeno;duvod=OVERIT_DATUM;ted=1;idT=1;idC=1", T1 + 100)
    cisloV(STARSI, T2, UcelCisla.QR, StavCisla.PROPADLO)
    audit(TypUdalosti.ZMENA_POKLADNY, "konce;rady=2600000001,2600000002", T2 + 10)
    val druha = trzbaV(cisloV(STARSI, T3), T3, celkem = 5_000)
    pokusFixni(druha, UUID_3, StavPokusu.PRIJATO)
    pokusFixni(qrPoRestartu(STARSI, vyrizeno = true).second.let { poradTrzbyId(it!!) }, UUID_4, StavPokusu.PRIJATO)
}

private fun TestDb.poradTrzbyId(porad: String): Long =
    d.dotazLong("SELECT id FROM trzba WHERE porad_cis = '$porad'")!!

/** Vytvoří DB s [goldenRok], založí a zapíše úplný export roku 2026; vrací bajty souboru. */
internal suspend fun vytvorGolden(adresar: String): ByteArray {
    pripravDb(adresar) { it.goldenRok() }
    val c: PokladnaCore = Otevirac(adresar).ok()
    val e = assertIs<ExportVysledek.Ok<ExportInfo>>(c.export.zalozRocni(STARSI)).hodnota
    val cil = SbirkaCile()
    assertIs<ExportVysledek.Ok<ExportInfo>>(c.export.zapisRocni(e.id, cil))
    return cil.bajty
}
