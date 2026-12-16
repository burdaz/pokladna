@file:OptIn(kotlin.concurrent.atomics.ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.core.historie

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.api.EetResult
import cz.ok3nko.eet.api.Varovani
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.db.DuvodPoskozeni
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.db.TestDb
import cz.ok3nko.pokladna.core.db.cekejNa
import cz.ok3nko.pokladna.core.db.dotazLong
import cz.ok3nko.pokladna.core.db.dotazString
import cz.ok3nko.pokladna.core.db.exec
import cz.ok3nko.pokladna.core.db.h
import cz.ok3nko.pokladna.core.db.odmitniTrzbu
import cz.ok3nko.pokladna.core.db.ok
import cz.ok3nko.pokladna.core.db.pol
import cz.ok3nko.pokladna.core.db.pripravDb
import cz.ok3nko.pokladna.core.db.prodejni
import cz.ok3nko.pokladna.core.db.realne
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.fronta.AktivitaFronty
import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.fronta.FrontaTest
import cz.ok3nko.pokladna.core.fronta.Lhuta
import cz.ok3nko.pokladna.core.fronta.StavEetTrzby
import cz.ok3nko.pokladna.core.fronta.VarovaniFs
import cz.ok3nko.pokladna.core.fronta.nedoruceno
import cz.ok3nko.pokladna.core.fronta.odmitnuto
import cz.ok3nko.pokladna.core.fronta.pocet
import cz.ok3nko.pokladna.core.fronta.pokPro
import cz.ok3nko.pokladna.core.fronta.prijatoPg
import cz.ok3nko.pokladna.core.fronta.skript
import cz.ok3nko.pokladna.core.model.DuvodBezVazby
import cz.ok3nko.pokladna.core.model.DuvodPokusu
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.core.model.StavEet
import cz.ok3nko.pokladna.core.model.StavPokusu
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.TypTrzby
import cz.ok3nko.pokladna.core.model.TypUdalosti
import cz.ok3nko.pokladna.core.model.ZpusobVraceni
import cz.ok3nko.pokladna.core.prodej.PoVznikuTrzby
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** docs/38 kap. 4 (REQ 17, 8): seznam, detail a signál změn historie tržeb. */
class HistorieTest {
    /** Jádro s aktivním certifikátem a fake FS; první pokus po vzniku tržby se nespouští (testy volají `zpracuj`). */
    private suspend fun otevri(
        a: String,
        trzeb: Int = 0,
        priprava: (TestDb) -> Unit = {},
    ): Pair<FrontaTest, PokladnaCore> {
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = trzeb, priprava = priprava)
        c.poVznikuTrzby = PoVznikuTrzby { }
        return f to c
    }

    private suspend fun PokladnaCore.seznamOk(
        filtr: FiltrHistorie = FiltrHistorie(),
        kurzor: KurzorHistorie? = null,
        limit: Int = VYCHOZI_LIMIT,
    ) = assertIs<HistorieVysledek.Ok<StrankaHistorie>>(realne { historie.seznam(filtr, kurzor, limit) }).hodnota

    private suspend fun PokladnaCore.detailOk(id: Long) =
        assertIs<HistorieVysledek.Ok<DetailTrzby>>(realne { historie.detail(TrzbaId(id)) }).hodnota

    private fun StrankaHistorie.ids() = polozky.map { it.id.hodnota }

    @Test
    fun razeniStrankovaniFiltryAZpusobPlatby() = sCore { a ->
        val (f, c) = otevri(a)
        val t1 = c.prodej.prodejHotove(listOf(pol(cena = 5_000)), h(5_000)).ok()
        f.hodiny.posun(60)
        val t2 = c.prodej.prodejHotove(emptyList(), h(3_000)).ok()
        val qr = c.prodej.rezervujQr(listOf(pol(cena = 8_000)), h(8_000)).ok()
        val tQr = c.prodej.zaplacenoQr(qr.poradCis, h(8_000), h(0)).ok()
        val komb = c.prodej.rezervujQr(listOf(pol(cena = 5_000)), h(5_000), h(2_000)).ok()
        val tKomb = c.prodej.zaplacenoQr(komb.poradCis, h(5_000), h(2_000)).ok()
        f.hodiny.posun(60)
        val s = c.prodej.storno(t1.id, h(1_000), ZpusobVraceni.PREVOD).ok()

        // od nejnovější (dat_trzby, id) sestupně; shodný čas se řadí podle id sestupně
        assertEquals(t2.datTrzby, tQr.datTrzby)
        assertEquals(t2.datTrzby, tKomb.datTrzby)
        assertTrue(t1.datTrzby < t2.datTrzby && t2.datTrzby < s.datTrzby)
        val vse = c.seznamOk()
        assertEquals(listOf(s.id, tKomb.id, tQr.id, t2.id, t1.id).map { it.hodnota }, vse.ids())
        assertNull(vse.dalsi)
        val radky = vse.polozky.associateBy { it.id }
        assertEquals(t1.datTrzby, radky.getValue(t1.id).cas) // cas = dat_trzby
        assertEquals(ZpusobPlatby.HOTOVE, radky.getValue(t1.id).zpusob)
        assertEquals(ZpusobPlatby.BEZHOTOVOSTNE, radky.getValue(tQr.id).zpusob)
        assertEquals(ZpusobPlatby.KOMBINOVANA, radky.getValue(tKomb.id).zpusob)
        val st = radky.getValue(s.id)
        assertEquals(TypTrzby.STORNO, st.typ)
        assertEquals(Halere(-1_000), st.celkem) // storno záporně
        assertEquals(ZpusobPlatby.BEZHOTOVOSTNE, st.zpusob) // vráceno převodem
        assertEquals(Halere(-1_000), st.bezhotovostne)
        assertFalse(st.bezVazby)
        assertEquals(Halere(2_000), radky.getValue(tKomb.id).hotove)
        assertEquals(Halere(3_000), radky.getValue(tKomb.id).bezhotovostne)

        // stránkování: stránky po 2 dají dohromady celý seznam bez duplicit
        val ids = mutableListOf<Long>()
        var kurzor: KurzorHistorie? = null
        var stranek = 0
        do {
            val st2 = c.seznamOk(kurzor = kurzor, limit = 2)
            assertTrue(st2.polozky.size <= 2)
            ids += st2.ids()
            kurzor = st2.dalsi
            stranek++
        } while (kurzor != null)
        assertEquals(vse.ids(), ids)
        assertEquals(3, stranek)
        // plná poslední stránka bez dalšího řádku nemá kurzor
        assertNull(c.seznamOk(limit = 5).dalsi)
        assertNotNull(c.seznamOk(limit = 4).dalsi)
        assertEquals(1, c.seznamOk(limit = 0).polozky.size) // limit se ořízne na 1–200
        assertEquals(1, c.seznamOk(limit = -7).polozky.size)

        // filtr typu a období [od, doExkl)
        assertEquals(listOf(s.id.hodnota), c.seznamOk(FiltrHistorie(typ = TypTrzby.STORNO)).ids())
        assertEquals(4, c.seznamOk(FiltrHistorie(typ = TypTrzby.PRODEJ)).polozky.size)
        assertEquals(listOf(t1.id.hodnota), c.seznamOk(FiltrHistorie(doExkl = t2.datTrzby)).ids())
        assertEquals(3, c.seznamOk(FiltrHistorie(od = t2.datTrzby, doExkl = s.datTrzby)).polozky.size)
        assertEquals(listOf(s.id.hodnota), c.seznamOk(FiltrHistorie(od = s.datTrzby)).ids())
        assertEquals(emptyList(), c.seznamOk(FiltrHistorie(od = s.datTrzby + 1)).ids())
    }

    /** Tržba s vyšším id a nižším `dat_trzby` (hodiny zpět): řazení a stránkování přes tu hranici. */
    @Test
    fun razeniPresHranicuCasuAId() = sCore { a ->
        val (f, c) = otevri(a)
        val t1 = c.prodej.prodejHotove(emptyList(), h(1_000)).ok()
        f.hodiny.posun(100)
        val t2 = c.prodej.prodejHotove(emptyList(), h(2_000)).ok()
        f.hodiny.skok(-50)
        val t3 = c.prodej.prodejHotove(emptyList(), h(3_000)).ok()
        assertTrue(t3.id.hodnota > t2.id.hodnota && t3.datTrzby < t2.datTrzby && t3.datTrzby > t1.datTrzby)
        val ocekavane = listOf(t2.id.hodnota, t3.id.hodnota, t1.id.hodnota)
        assertEquals(ocekavane, c.seznamOk().ids())
        for (limit in 1..2) {
            val ids = mutableListOf<Long>()
            var kurzor: KurzorHistorie? = null
            do {
                val st = c.seznamOk(kurzor = kurzor, limit = limit)
                ids += st.ids()
                kurzor = st.dalsi
            } while (kurzor != null)
            assertEquals(ocekavane, ids, "limit $limit")
        }
        // kurzor je rovný podle hodnot: stejná stránka dvakrát je equal
        assertEquals(c.seznamOk(limit = 1), c.seznamOk(limit = 1))
    }

    @Test
    fun filtrStavuCekaOdmitnutoPrijato() = sCore { a ->
        val (f, c) = otevri(a)
        val t1 = c.prodej.prodejHotove(emptyList(), h(1_000)).ok()
        f.odesilac.skript(prijatoPg())
        realne { c.fronta.zpracuj(Spoustec.RUCNE) }
        f.hodiny.posun(1)
        val t2 = c.prodej.prodejHotove(emptyList(), h(2_000)).ok()
        c.zapis.zapis { c.driver.odmitniTrzbu(t2.id.hodnota) }
        f.hodiny.posun(1)
        val t3 = c.prodej.prodejHotove(emptyList(), h(3_000)).ok()

        assertEquals(listOf(t3.id.hodnota), c.seznamOk(FiltrHistorie(stav = FiltrStavu.CEKA)).ids())
        assertEquals(listOf(t2.id.hodnota), c.seznamOk(FiltrHistorie(stav = FiltrStavu.ODMITNUTO)).ids())
        assertEquals(listOf(t1.id.hodnota), c.seznamOk(FiltrHistorie(stav = FiltrStavu.PRIJATO)).ids())
        assertEquals(3, c.seznamOk(FiltrHistorie(stav = FiltrStavu.VSE)).polozky.size)
        // kombinace filtrů: stav + typ
        assertEquals(emptyList(), c.seznamOk(FiltrHistorie(stav = FiltrStavu.PRIJATO, typ = TypTrzby.STORNO)).ids())
        // stav + kurzor po 1: další CEKA tržby (t4 s vyšším id a stejným časem jako t3)
        val t4 = c.prodej.prodejHotove(emptyList(), h(4_000)).ok()
        val t5 = c.prodej.prodejHotove(emptyList(), h(5_000)).ok()
        val ceka = FiltrHistorie(stav = FiltrStavu.CEKA)
        val ocekavane = listOf(t5.id.hodnota, t4.id.hodnota, t3.id.hodnota)
        val ids = mutableListOf<Long>()
        var kurzor: KurzorHistorie? = null
        do {
            val st = c.seznamOk(ceka, kurzor, limit = 1)
            assertTrue(st.polozky.all { it.stavEet == StavEet.CEKA })
            ids += st.ids()
            kurzor = st.dalsi
        } while (kurzor != null)
        assertEquals(ocekavane, ids)
        assertEquals(
            listOf(t2.id.hodnota),
            c.seznamOk(FiltrHistorie(stav = FiltrStavu.ODMITNUTO), c.seznamOk(limit = 1).dalsi, limit = 1).ids(),
        )
        val r = c.seznamOk().polozky.associateBy { it.id.hodnota }
        assertNull(r.getValue(t1.id.hodnota).lhuta) // potvrzená bez lhůty
        assertFalse(r.getValue(t1.id.hodnota).vBudoucnosti)
        assertEquals(StavEet.ODMITNUTA, r.getValue(t2.id.hodnota).stavEet)
        assertEquals(Lhuta.OK, r.getValue(t2.id.hodnota).lhuta)
        assertEquals(Lhuta.OK, r.getValue(t3.id.hodnota).lhuta)
    }

    @Test
    fun lhutaA24A48HodinAVBudoucnosti() = sCore { a ->
        val (f, c) = otevri(a)
        val t = c.prodej.prodejHotove(emptyList(), h(1_000)).ok()
        val odmitnuta = c.prodej.prodejHotove(emptyList(), h(2_000)).ok()
        c.zapis.zapis { c.driver.odmitniTrzbu(odmitnuta.id.hodnota) }
        val cekajici = t.id.hodnota
        suspend fun radek(id: Long) = c.seznamOk().polozky.first { it.id.hodnota == id }

        assertEquals(Lhuta.OK, radek(cekajici).lhuta)
        f.hodiny.skok(86_400)
        assertEquals(Lhuta.VAROVANI_24H, radek(cekajici).lhuta)
        assertEquals(Lhuta.VAROVANI_24H, radek(cekajici + 1).lhuta) // i odmítnutá (R7)
        f.hodiny.skok(86_400)
        assertEquals(Lhuta.KRITICKE_48H, radek(cekajici).lhuta)
        assertFalse(radek(cekajici).vBudoucnosti)

        // tržba v budoucnosti (hodiny zpět o > 300 s): VAROVANI_24H i vBudoucnosti, jen nepotvrzená
        f.hodiny.skok(-(2 * 86_400L) - 301)
        val r = radek(cekajici)
        assertEquals(Lhuta.VAROVANI_24H, r.lhuta)
        assertTrue(r.vBudoucnosti)
        f.hodiny.skok(1)
        assertFalse(radek(cekajici).vBudoucnosti) // přesně tedRef + 300 s ještě není budoucnost
    }

    @Test
    fun detailProdejeSPolozkamiAStornem() = sCore { a ->
        val (_, c) = otevri(a)
        val p = c.prodej.prodejHotove(listOf(pol(cena = 4_500, m = 2_000), pol("Čaj", cena = 3_000)), h(12_000)).ok()
        val s1 = c.prodej.storno(p.id, h(1_000), ZpusobVraceni.HOTOVE).ok()
        val s2 = c.prodej.storno(p.id, h(2_000), ZpusobVraceni.PREVOD).ok()

        val d = c.detailOk(p.id.hodnota)
        assertEquals(EetEnvironment.PLAYGROUND, d.prostredi)
        assertEquals(
            listOf(
                PolozkaDetailu("Káva", 2_000, Halere(4_500), Halere(9_000)),
                PolozkaDetailu("Čaj", 1_000, Halere(3_000), Halere(3_000)),
            ),
            d.polozky,
        )
        assertEquals(Halere(9_000), d.zbytekKStornu) // 12 000 − 1 000 − 2 000
        assertEquals(listOf(s1.id, s2.id), d.storna.map { it.id })
        assertNull(d.puvodni)
        assertNull(d.duvodBezVazby)
        assertNull(d.puvodniPoradCis)
        assertEquals(p.poradCis, d.radek.poradCis)
        assertEquals(emptyList(), d.pokusy) // žádný pokus
        assertIs<StavEetTrzby.Ceka>(d.stavEet)

        // storno s vazbou: odkaz na původní prodej, bez zbytku a bez storen
        val ds = c.detailOk(s2.id.hodnota)
        assertEquals(p.id, ds.puvodni?.id)
        assertEquals(p.poradCis, ds.puvodniPoradCis)
        assertNull(ds.zbytekKStornu)
        assertEquals(emptyList(), ds.storna)
        assertFalse(ds.radek.bezVazby)
        assertEquals(emptyList(), ds.polozky) // storno částkou

        // prodej částkou (bez položek)
        val bez = c.prodej.prodejHotove(emptyList(), h(500)).ok()
        assertEquals(emptyList(), c.detailOk(bez.id.hodnota).polozky)
        assertEquals(Halere(500), c.detailOk(bez.id.hodnota).zbytekKStornu)
    }

    @Test
    fun detailNeexistujicihoId() = sCore { a ->
        val (_, c) = otevri(a)
        assertEquals(HistorieVysledek.NeniTrzba, realne { c.historie.detail(TrzbaId(42)) })
        assertEquals(emptyList(), c.seznamOk().polozky)
    }

    /** `JEN_OVERENI` čte (prázdná DB) a nic nezapisuje. */
    @Test
    fun jenOvereniCtePrazdnouDb() = sCore { a ->
        val f = FrontaTest(a)
        pripravDb(a, EetEnvironment.PLAYGROUND, RezimDb.JEN_OVERENI)
        val c = assertIs<OtevreniVysledek.Ok>(f.o.otevri(EetEnvironment.PLAYGROUND, RezimDb.JEN_OVERENI)).core
        val udalosti = c.pocet("SELECT count(*) FROM udalost")
        assertEquals(emptyList(), c.seznamOk().polozky)
        assertEquals(HistorieVysledek.NeniTrzba, realne { c.historie.detail(TrzbaId(1)) })
        assertEquals(udalosti, c.pocet("SELECT count(*) FROM udalost"))
        assertEquals(0L, c.pocet("SELECT count(*) FROM trzba"))
    }

    /** Poškozená DB: `DbNedostupna(POSKOZENA)`, ne `Zavreno` ani „žádné tržby“. */
    @Test
    fun dbNedostupnaPoPoskozeni() = sCore { a ->
        val (_, c) = otevri(a, trzeb = 1)
        c.brana.hlasPoskozeni(DuvodPoskozeni.KONTROLA)
        assertEquals(ZdraviDb.POSKOZENA, c.zdravi.value)
        assertEquals(HistorieVysledek.DbNedostupna(ZdraviDb.POSKOZENA), realne { c.historie.seznam() })
        assertEquals(HistorieVysledek.DbNedostupna(ZdraviDb.POSKOZENA), realne { c.historie.detail(TrzbaId(1)) })
    }

    /** Poslední pokus běží (`PROBIHA`), předchozí ukončený má `transactionId`: stav vrací ten předchozí. */
    @Test
    fun transactionIdZPredchozihoUkonceneho() = sCore { a ->
        val (f, c) = otevri(a, trzeb = 1)
        f.odesilac.skript({ z -> EetResult.DocasnaChyba(8, "x", z.uuidZpravy, false, 200, "tx-8") })
        realne { c.fronta.zpracuj(Spoustec.RUCNE) }
        val cert = c.driver.dotazLong("SELECT id FROM certifikat WHERE aktivni = 1")!!
        c.zapis.zapis {
            pokusQueries.zahajit(1L, "00000000-0000-4000-8000-000000000001", 0L, f.hodiny.cas, Spoustec.RUCNE, 0L, cert)
        }
        val s = assertIs<StavEetTrzby.Ceka>(realne { c.fronta.stavTrzby(TrzbaId(1)).first() })
        assertTrue(s.odesilaSe)
        assertEquals("tx-8", s.transactionId)
        val d = c.detailOk(1)
        assertEquals(listOf(StavPokusu.DOCASNA_CHYBA, StavPokusu.PROBIHA), d.pokusy.map { it.stav })
        assertNull(d.pokusy.last().ukonceno)
        assertEquals("tx-8", assertIs<StavEetTrzby.Ceka>(d.stavEet).transactionId)
    }

    @Test
    fun stornoPrevedeneN11AStornoBezVazby() = sCore { a ->
        val o = Otevirac(a)
        val c = o.prodejni()
        val p = c.prodej.prodejHotove(emptyList(), h(1_000)).ok()
        o.hodiny.posun(366L * 86_400)
        val s = c.prodej.storno(p.id, h(600), ZpusobVraceni.HOTOVE).ok()
        val rokProdeje = c.driver.dotazString("SELECT rok FROM cislo_dokladu WHERE porad_cis = '${p.poradCis}'")
        c.zapis.zapis {
            c.driver.exec(
                "INSERT INTO udalost (cas, typ, detail) " +
                    "VALUES (1, 'ROCNI_MAZANI', 'rok=$rokProdeje;trzba_max=${s.id.hodnota}')",
            )
            c.driver.exec(
                "UPDATE trzba SET puvodni_trzba_id = NULL, duvod_bez_vazby = 'PRODEJ_NEDOSTUPNY' " +
                    "WHERE id = ${s.id.hodnota}",
            )
        }
        // prodej vidí převedené storno (N11) a započítá ho do zbytku
        val dp = c.detailOk(p.id.hodnota)
        assertEquals(listOf(s.id), dp.storna.map { it.id })
        assertEquals(Halere(400), dp.zbytekKStornu)
        assertTrue(dp.storna.single().bezVazby)
        // storno bez vazby: důvod, číslo prodeje, žádný odkaz na původní
        val ds = c.detailOk(s.id.hodnota)
        assertTrue(ds.radek.bezVazby)
        assertEquals(DuvodBezVazby.PRODEJ_NEDOSTUPNY, ds.duvodBezVazby)
        assertEquals(p.poradCis, ds.puvodniPoradCis)
        assertNull(ds.puvodni)
        assertNull(ds.zbytekKStornu)
    }

    @Test
    fun stornoBezVazbyJineZarizeni() = sCore { a ->
        val (_, c) = otevri(a) { t -> t.stornoBezVazby(-2_500, "JINE_ZARIZENI", "ABC-123") }
        val d = c.detailOk(1)
        assertTrue(d.radek.bezVazby)
        assertEquals(DuvodBezVazby.JINE_ZARIZENI, d.duvodBezVazby)
        assertEquals("ABC-123", d.puvodniPoradCis)
        assertEquals(Halere(-2_500), d.radek.celkem)
        assertNull(d.puvodni)
        assertEquals(emptyList(), d.storna)
        assertTrue(c.seznamOk(FiltrHistorie(typ = TypTrzby.STORNO)).polozky.single().bezVazby)
    }

    @Test
    fun pokusyKodVarovaniTransactionIdAZpravaFs() = sCore { a ->
        val (f, c) = otevri(a, trzeb = 1)
        f.odesilac.skript(
            nedoruceno,
            { z -> EetResult.DocasnaChyba(-1, "Dočasná chyba FS", z.uuidZpravy, false, 200, "tx-1") },
            { z -> EetResult.Odmitnuto(2, "TEXT-FS odmítnutí", z.uuidZpravy, false, 200, "tx-42") },
        )
        // RUCNE ignoruje backoff tržby: každý průchod = jeden pokus
        repeat(3) { realne { c.fronta.zpracuj(Spoustec.RUCNE) } }
        val d = c.detailOk(1)
        assertEquals(StavEet.ODMITNUTA, d.radek.stavEet)
        assertEquals(
            listOf(StavPokusu.NEDORUCENO, StavPokusu.DOCASNA_CHYBA, StavPokusu.ODMITNUTO),
            d.pokusy.map { it.stav },
        )
        val (p1, p2, p3) = d.pokusy
        // NEDORUCENO: text je lokální (výjimka) a do API nejde
        assertEquals(DuvodPokusu.SIT, p1.duvod)
        assertNull(p1.zpravaFs)
        assertTrue(p1.prvniZaslani)
        // DOCASNA_CHYBA a ODMITNUTO: text FS
        assertEquals(-1, p2.kod)
        assertEquals("Dočasná chyba FS", p2.zpravaFs)
        assertEquals("tx-1", p2.transactionId)
        assertFalse(p2.prvniZaslani)
        assertEquals(2, p3.kod)
        assertEquals("TEXT-FS odmítnutí", p3.zpravaFs)
        assertEquals("tx-42", p3.transactionId)
        assertEquals(Spoustec.RUCNE, p3.spoustec)
        assertNotNull(p3.ukonceno)
        assertTrue(d.pokusy.map { it.id }.zipWithNext().all { (x, y) -> x < y })
        // REQ 8: transactionId posledního ukončeného pokusu ve stavu tržby
        val stav = assertIs<StavEetTrzby.Odmitnuta>(d.stavEet)
        assertEquals("tx-42", stav.transactionId)
        assertEquals(2, stav.kod)
        assertEquals(stav, realne { c.fronta.stavTrzby(TrzbaId(1)).first() }) // detail = tentýž výpočet
    }

    @Test
    fun potvrzenaTrzbaSVarovanimBezPokVPokusu() = sCore { a ->
        val (f, c) = otevri(a, trzeb = 1)
        f.odesilac.skript({ z ->
            EetResult.Prijato(
                pok = pokPro(z.uuidZpravy, EetEnvironment.PLAYGROUND),
                uuidZpravy = z.uuidZpravy,
                datPrij = z.datOdesl,
                test = true,
                varovani = listOf(Varovani(1, "Varování FS")),
                varovaniZkracena = false,
                httpStatus = 200,
                transactionId = "tx-ok",
            )
        })
        realne { c.fronta.zpracuj(Spoustec.RUCNE) }
        val d = c.detailOk(1)
        val p = d.pokusy.single()
        assertEquals(StavPokusu.PRIJATO, p.stav)
        assertEquals(listOf(VarovaniFs(1, "Varování FS")), p.varovani)
        assertEquals("tx-ok", p.transactionId)
        assertNull(p.zpravaFs) // u PRIJATO text FS do API nejde
        val stav = assertIs<StavEetTrzby.Potvrzena>(d.stavEet)
        assertEquals(listOf(VarovaniFs(1, "Varování FS")), stav.varovani)
        assertNull(d.radek.lhuta)
        assertFalse(d.radek.vBudoucnosti)
        // POK je jen ve stavu tržby, ne v řádku ani pokusu
        assertFalse(d.pokusy.toString().contains(stav.pok))
        assertFalse(d.radek.toString().contains(stav.pok))
    }

    @Test
    fun transactionIdVCeka() = sCore { a ->
        val (f, c) = otevri(a, trzeb = 1)
        val bez = assertIs<StavEetTrzby.Ceka>(realne { c.fronta.stavTrzby(TrzbaId(1)).first() })
        assertNull(bez.transactionId) // bez pokusu transactionId není
        f.odesilac.skript({ z -> EetResult.DocasnaChyba(8, "x", z.uuidZpravy, false, 200, "tx-8") })
        realne { c.fronta.zpracuj(Spoustec.RUCNE) }
        val s = assertIs<StavEetTrzby.Ceka>(realne { c.fronta.stavTrzby(TrzbaId(1)).first() })
        assertEquals("tx-8", s.transactionId)
        assertEquals(8, s.kod)
    }

    @Test
    fun zavrenoPoZavreni() = sCore { a ->
        val (_, c) = otevri(a, trzeb = 1)
        c.zavri()
        assertEquals(HistorieVysledek.Zavreno, realne { c.historie.seznam() })
        assertEquals(HistorieVysledek.Zavreno, realne { c.historie.detail(TrzbaId(1)) })
    }

    // ---------------------------------------------------------------- zmeny

    /** Po [akce] přijde další signál `zmeny` (první hodnota hned po přihlášení se přeskočí). */
    private suspend fun PokladnaCore.zmenaPo(popis: String, akce: suspend () -> Unit) {
        val ch = Channel<Unit>(Channel.UNLIMITED)
        val job = CoroutineScope(Dispatchers.Default).launch {
            historie.zmeny.collect { ch.send(it) }
        }
        try {
            realne { ch.receive() } // úvodní hodnota
            // klidový stav fronty: nic neběží ani se nepřepočítává, nepřijde další zápis ze starší akce
            cekejNa {
                frontaImpl.prepocitejStav()
                val s = fronta.stav.value
                s.prepocteno && s.aktivni == AktivitaFronty.Necinna
            }
            while (ch.tryReceive().isSuccess) Unit // zbytky po předchozích zápisech
            akce()
            try {
                realne { ch.receive() }
            } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
                throw AssertionError("zmeny: po „$popis“ žádný signál", e)
            }
        } finally {
            job.cancel()
        }
    }

    @Test
    fun zmenyPoProdejiPokusuPotvrzeniOdmitnutiAZasazich() = sCore { a ->
        val (f, c) = otevri(a)
        c.zmenaPo("prodej") { c.prodej.prodejHotove(emptyList(), h(1_000)).ok() }
        f.odesilac.skript(prijatoPg())
        c.zmenaPo("pokus a potvrzení") { c.fronta.zpracuj(Spoustec.RUCNE) }
        c.prodej.prodejHotove(emptyList(), h(2_000)).ok()
        f.odesilac.skript(odmitnuto(2))
        c.zmenaPo("odmítnutí") { c.fronta.zpracuj(Spoustec.RUCNE) }
        f.odesilac.skript(prijatoPg())
        c.zmenaPo("znovuZaradit") { c.fronta.znovuZaradit(TrzbaId(2)) }
        cekejNa { c.seznamOk().polozky.all { it.stavEet == StavEet.POTVRZENA } }
        // znovuZaraditVse
        c.prodej.prodejHotove(emptyList(), h(3_000)).ok()
        f.odesilac.skript(odmitnuto(3))
        realne { c.fronta.zpracuj(Spoustec.RUCNE) }
        f.odesilac.skript(prijatoPg())
        c.zmenaPo("znovuZaraditVse") { c.fronta.znovuZaraditVse() }
    }

    @Test
    fun zmenyPoUvolneniBlokace() = sCore { a ->
        val (f, c) = otevri(a, trzeb = 1)
        f.odesilac.skript(odmitnuto(2))
        realne { c.fronta.zpracuj(Spoustec.RUCNE) }
        realne { c.fronta.znovuZaraditVse() }
        cekejNa { c.pocet("SELECT count(*) FROM pokus_odeslani WHERE stav = 'ODMITNUTO'") == 2L }
        realne { c.frontaImpl.prepocitejStav() }
        assertEquals(setOf(Blokace.SYSTEMOVA), c.fronta.stav.value.blokace)
        // uvolnitBlokaci zapisuje jen audit do `udalost` – i tak vyvolá signál
        c.zmenaPo("uvolnitBlokaci") { c.fronta.uvolnitBlokaci(Blokace.SYSTEMOVA) }
    }

    /** Signál přímo ze zápisu do `udalost` (bez fronty). */
    @Test
    fun zmenyPoZapisuUdalosti() = sCore { a ->
        val (f, c) = otevri(a)
        c.zmenaPo("udalost") {
            c.zapis.zapis {
                udalostQueries.zapsat(f.hodiny.cas, TypUdalosti.ZASAH_BLOKACE, "blokace=SYSTEMOVA;pokus=0")
            }
        }
    }

    /** Po zavření DB (`ZdraviDb.ZAVRENA`) flow `zmeny` skončí. */
    @Test
    fun zmenySkonciPoZavreni() = sCore { a ->
        val (_, c) = otevri(a)
        val prvni = CompletableDeferred<Unit>()
        val job = CoroutineScope(Dispatchers.Default).launch {
            c.historie.zmeny.collect { prvni.complete(Unit) }
        }
        realne { prvni.await() }
        assertTrue(job.isActive)
        c.zavri()
        realne { job.join() }
        assertTrue(job.isCompleted && !job.isCancelled)
        // nový přihlášený po zavření skončí hned
        realne { c.historie.zmeny.collect { } }
    }
}
