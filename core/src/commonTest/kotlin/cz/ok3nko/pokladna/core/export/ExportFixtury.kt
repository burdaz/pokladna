package cz.ok3nko.pokladna.core.export

import cz.ok3nko.pokladna.core.db.EIC
import cz.ok3nko.pokladna.core.db.ID_POKL
import cz.ok3nko.pokladna.core.db.TestDb
import cz.ok3nko.pokladna.core.db.dataXml
import cz.ok3nko.pokladna.core.db.poradCis
import cz.ok3nko.pokladna.core.model.DuvodPropadnuti
import cz.ok3nko.pokladna.core.model.StavCisla
import cz.ok3nko.pokladna.core.model.TypTrzby
import cz.ok3nko.pokladna.core.model.TypUdalosti
import cz.ok3nko.pokladna.core.model.UcelCisla

// Fixtury DB pro testy exportu: čísla s vlastním časem `pridelen` a tržby s konzistentními Daty.

/** Časy v roce 2026 (rok [cz.ok3nko.pokladna.core.db.STARSI]): 28. 5. 2026 20:26:40 UTC a následující sekundy. */
internal const val T1 = 1_780_000_000L
internal const val T2 = T1 + 1_000
internal const val T3 = T1 + 2_000

/** Čas, kterým fixtura `TestDb` zapisuje pokusy, přijetí a spol. (`TestDb.cas`, 15. 1. 2027); hodiny jádra běží stejně. */
internal const val CAS_PRIPRAVY = 1_800_000_000L

/** Číslo dokladu v řadě roku [rok] s časem [pridelen] (a uzavřením shodným, `PROPADLO` o sekundu později). */
internal fun TestDb.cisloV(
    rok: Int,
    pridelen: Long,
    ucel: UcelCisla = UcelCisla.HOTOVE,
    stav: StavCisla = StavCisla.POUZITO,
    z: Int = zVychozi,
): String {
    val n = dalsiPoradi(rok, z)
    val porad = poradCis(rok, z, n)
    val vznik = if (stav == StavCisla.PROPADLO) StavCisla.REZERVOVANO else stav
    db.ciselnaRadaQueries.vlozitCislo(
        porad,
        rok.toLong(),
        z.toLong(),
        n,
        ucel,
        vznik,
        pridelen,
        if (vznik == StavCisla.REZERVOVANO) null else pridelen,
    )
    if (stav == StavCisla.PROPADLO) {
        db.ciselnaRadaQueries.propadnout(pridelen + 1, DuvodPropadnuti.ZRUSENO, porad)
    }
    return porad
}

/** Tržba k číslu [porad] s `dat_trzby` = [datTrzby] a Daty ve shodě se sloupci; vrací id. */
internal fun TestDb.trzbaV(
    porad: String,
    datTrzby: Long,
    celkem: Long = 10_000,
    hotove: Long = celkem,
    qr: Long = celkem - hotove,
    typ: TypTrzby = TypTrzby.PRODEJ,
): Long {
    db.trzbaQueries.vlozit(
        prostredi!!, typ, porad, EIC, 1, ID_POKL, datTrzby, celkem, hotove, qr,
        dataXml(porad, celkem, datTrzby = datTrzby), null, null, null, datTrzby,
    )
    return maxId("trzba")
}

/** Audit do `udalost` s časem [cas]; vrací id. */
internal fun TestDb.audit(typ: TypUdalosti, detail: String, cas: Long = this.cas): Long {
    db.udalostQueries.zapsat(cas, typ, detail)
    return maxId("udalost")
}

/**
 * QR zaplacená před restartem řady (docs/25 kap. 0.9): rezervace roku [rok] → `zaplaceno` → propadnutí po restartu.
 * [vyrizeno] = obsluha zaevidovala platbu pod novým číslem (QR s tržbou). Vrací (propadlé, nové).
 */
internal fun TestDb.qrPoRestartu(rok: Int, vyrizeno: Boolean): Pair<String, String?> {
    val p = rezervace(rok = rok)
    audit(TypUdalosti.QR_PO_RESTARTU, "zaplaceno;porad=$p")
    audit(TypUdalosti.CISLO_PROPADLO, "porad=$p;duvod=NEDOKONCENO;restart=1")
    audit(TypUdalosti.RESTART_RADY, "situace=${"a".repeat(16)};duvod=TEST")
    db.ciselnaRadaQueries.propadnout(cas, DuvodPropadnuti.NEDOKONCENO, p)
    if (!vyrizeno) return p to null
    val nove = rezervace(rok = rok) // další QR (10 000 hal.), hned zaplacená: POUZITO s tržbou
    db.ciselnaRadaQueries.pouzitRezervaci(cas, nove)
    trzba(porad = nove, celkem = 10_000, hotove = 0, qr = 10_000)
    audit(TypUdalosti.QR_PO_RESTARTU, "porad=$nove;puvodni=$p")
    return p to nove
}
