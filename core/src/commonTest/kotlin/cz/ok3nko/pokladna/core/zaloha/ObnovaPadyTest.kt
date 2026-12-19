package cz.ok3nko.pokladna.core.zaloha

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlPreparedStatement
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.db.ChybaSouboruException
import cz.ok3nko.pokladna.core.db.DriverFactory
import cz.ok3nko.pokladna.core.db.NazevSouboru
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.PoruchoveUpravyVse
import cz.ok3nko.pokladna.core.db.ProudovyZapis
import cz.ok3nko.pokladna.core.db.SouborDb
import cz.ok3nko.pokladna.core.db.SpravaSchematu
import cz.ok3nko.pokladna.core.db.TestDb
import cz.ok3nko.pokladna.core.db.UpravySouboruDb
import cz.ok3nko.pokladna.core.db.cesta
import cz.ok3nko.pokladna.core.db.h
import cz.ok3nko.pokladna.core.db.ok
import cz.ok3nko.pokladna.core.db.otiskyAdresare
import cz.ok3nko.pokladna.core.db.overNicSeNesmazalo
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.pol
import cz.ok3nko.pokladna.core.db.pripravDb
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.model.StavCisla
import cz.ok3nko.pokladna.core.model.UcelCisla
import cz.ok3nko.pokladna.core.platform.FakeHodiny
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Výměna DB při obnově (docs/43 kap. 2.2, 2.6): pád a chyba I/O v libovolném místě, i dvakrát po sobě, nesmí nechat
 * telefon s pokladnou, která nejde otevřít, a nesmí ztratit evidenci. Druhá část: telefon, který není prázdný.
 * Na iOS (balení stub) se přeskočí.
 */
@Suppress("TooManyFunctions", "LargeClass") // jeden test na místo pádu nebo stav telefonu
class ObnovaPadyTest {
    private val pg = EetEnvironment.PLAYGROUND
    private val s = SouborDb(pg)
    private val cas = CAS_ZALOHY

    private class Pad(krok: String) : RuntimeException("pád $krok")

    /** Záloha DB s řádky ve všech tabulkách a Data jejích tržeb. */
    private class Zdroj(val zip: ByteArray, val data: List<String>)

    private suspend fun zdroj(a: String): Zdroj? {
        pripravNaplnenou(a)
        val c = assertIs<OtevreniVysledek.Ok>(Otevirac(a).otevri()).core
        val zip = c.vytvorNeboNull()?.bajty
        val data = c.dataTrzeb()
        c.zavri()
        return zip?.let { Zdroj(it, data) }
    }

    /** Telefon po pádu procesu: DB, jejíž poslední změny jsou jen ve `-wal` (a `-shm` existuje). */
    private fun telefonPoPaduProcesu(blok: (TestDb) -> Unit = {}): String {
        val zdroj = platforma.novyAdresar()
        val cil = platforma.novyAdresar()
        pripravDb(zdroj, pg)
        pripravDb(zdroj, pg) { t ->
            t.db.konfiguraceQueries.ulozitNastaveni("ui.zaklad", "1")
            // čtenář drží -wal: zavření posledního zapisujícího spojení (JVM po každém příkazu) ho jinak smaže
            platforma.uloziste(zdroj).otevriJenProCteni(s.db).use { ctenar ->
                ctenar.dotaz("SELECT count(*) FROM nastaveni")
                t.db.konfiguraceQueries.ulozitNastaveni("qr.okamzita", "1")
                blok(t)
                for (n in platforma.vypis(zdroj)) platforma.zapis(cesta(cil, n), platforma.cti(cesta(zdroj, n)))
            }
        }
        platforma.smaz(zdroj)
        assertTrue(platforma.cti(cesta(cil, "${s.nazev}-wal")).isNotEmpty(), "fixtura: -wal má nést data")
        return cil
    }

    private suspend fun prazdnyTelefon(): String {
        val novy = platforma.novyAdresar()
        assertIs<OtevreniVysledek.Ok>(Otevirac(novy, FakeHodiny(cas)).otevri()).core.zavri()
        return novy
    }

    /** Buď prázdný telefon (žádná tržba ani audit obnovy), nebo přesně obnovená evidence; nic mezi tím. */
    private fun overStarouNeboObnovenou(st: StavTelefonu?, z: Zdroj, popis: String) {
        if (st == null) return
        if (st.obnov == 0L) {
            assertEquals(emptyList(), st.data, "$popis: tržby bez auditu obnovy")
        } else {
            assertEquals(1L, st.obnov, popis)
            assertEquals(z.data, st.data, "$popis: obnovená evidence není úplná")
        }
    }

    /** Dokončení uživatelem: není-li ještě obnoveno, zopakuje obnovu; konec = úplná evidence bez zbytků souborů. */
    private suspend fun dokonci(novy: String, z: Zdroj, popis: String) {
        if (restart(novy, cas, popis = popis)?.obnov != 1L) obnovOk(novy, cas, z.zip)
        val st = assertNotNull(restart(novy, cas, popis = popis), popis)
        assertEquals(1L, st.obnov, popis)
        assertEquals(z.data, st.data, popis)
        obnovaNad(platforma.uloziste(novy), cas).uklidPriStartu(dbOtevrena = true)
        val zbytky = platforma.vypis(novy).filter { ".obnova.tmp" in it || ".pred-obnovou-" in it }
        assertEquals(emptyList(), zbytky, popis)
        assertEquals(z.data, assertNotNull(restart(novy, cas, popis = popis)).data, "$popis: po úklidu")
    }

    /**
     * Pád mezi jednotlivými soubory, když telefon má skutečný `-wal` a `-shm` (proces předtím spadl a DB se od té doby
     * neotevřela): po restartu jde pokladna otevřít nebo obnovit znovu.
     */
    @Test
    fun padMeziSouboryPoPaduProcesu() = sCore { a ->
        val z = zdroj(a) ?: return@sCore
        for (krok in (s.sPomocnymi(s.db).drop(1) + s.db).map { "po-odsun:${it.nazev}" }) {
            val novy = telefonPoPaduProcesu()
            try {
                val pad = obnovaNad(platforma.uloziste(novy), cas) { if (it == krok) throw Pad(it) }
                assertIs<ObnovaVysledek.Chyba>(pad.obnov(pad.nahled(z.zip).token), krok)
                obnovaNad(platforma.uloziste(novy), cas).uklidPriStartu(dbOtevrena = false)
                overStarouNeboObnovenou(restart(novy, cas, popis = krok), z, krok)
                dokonci(novy, z, krok)
            } finally {
                platforma.smaz(novy)
            }
        }
    }

    /** Pád, opakovaná obnova, druhý pád jinde (bez úklidu i s ním) a teprve pak dokončení. */
    @Test
    fun druhyPadPriOpakovaneObnove() = sCore { a ->
        val z = zdroj(a) ?: return@sCore
        val db = s.nazev
        val druhe = listOf("pred-priprava", "po-priprava", "po-odsunu", "pred-prejmenovani", "po-prejmenovani")
        for (k1 in listOf("po-priprava", "po-odsun:$db", "pred-prejmenovani")) {
            for ((i, k2) in druhe.withIndex()) {
                val popis = "$k1 a $k2"
                val novy = prazdnyTelefon()
                try {
                    for (k in listOf(k1, k2)) {
                        val pad = obnovaNad(platforma.uloziste(novy), cas) { if (it == k) throw Pad(it) }
                        // bez DB se neodsouvá, háček odsunu pak neproběhne a obnova smí projít
                        pad.obnov(pad.nahled(z.zip).token)
                        if (i % 2 == 0) obnovaNad(platforma.uloziste(novy), cas).uklidPriStartu(dbOtevrena = false)
                        overStarouNeboObnovenou(restart(novy, cas, popis = popis), z, popis)
                    }
                    dokonci(novy, z, popis)
                } finally {
                    platforma.smaz(novy)
                }
            }
        }
    }

    /** Chyba I/O v každé souborové operaci přípravy a výměny (přejmenování, fsync, existence, mazání). */
    @Test
    fun chybaKazdeSouboroveOperace() = sCore { a ->
        val z = zdroj(a) ?: return@sCore
        var k = 1
        var posledni = false
        while (!posledni) {
            val novy = prazdnyTelefon()
            try {
                var p: PoruchoveUpravyVse? = null
                val u = platforma.uloziste(novy) { d -> PoruchoveUpravyVse(d).also { p = it } }
                val o = obnovaNad(u, cas)
                val n = o.nahled(z.zip)
                val porucha = assertNotNull(p)
                porucha.operace.clear()
                porucha.k = k
                val v = o.obnov(n.token)
                posledni = !porucha.nastala
                val popis = "operace $k: ${porucha.operace.lastOrNull()}"
                if (posledni) assertIs<ObnovaVysledek.Ok<VysledekObnovy>>(v)
                val st = restart(novy, cas, popis = popis)
                overStarouNeboObnovenou(st, z, popis)
                if (v is ObnovaVysledek.Ok) assertEquals(1L, st?.obnov, "$popis: Ok bez obnovy")
                dokonci(novy, z, popis)
            } finally {
                platforma.smaz(novy)
            }
            k++
        }
        assertTrue(k > 8, "poruch bylo jen $k")
    }

    /** Pád uprostřed úklidu po úspěšné obnově: evidence zůstane, další úklid zbytek smaže. */
    @Test
    fun padPriUkliduPoObnove() = sCore { a ->
        val z = zdroj(a) ?: return@sCore
        var k = 1
        var posledni = false
        while (!posledni) {
            val novy = telefonPoPaduProcesu()
            try {
                obnovOk(novy, cas, z.zip)
                assertEquals(1L, restart(novy, cas)?.obnov)
                var p: PoruchoveUpravyVse? = null
                val u = platforma.uloziste(novy) { d -> PoruchoveUpravyVse(d, k).also { p = it } }
                val v = runCatching { obnovaNad(u, cas).uklidPriStartu(dbOtevrena = true) }
                posledni = !assertNotNull(p).nastala
                assertEquals(posledni, v.isSuccess)
                dokonci(novy, z, "úklid, operace $k")
            } finally {
                platforma.smaz(novy)
            }
            k++
        }
    }

    // --- plné místo ---

    /** Málo volného místa a plný disk při rozbalení: telefon beze změny, žádná dočasná kopie nezůstane. */
    @Test
    fun plneMistoPriRozbaleni() = sCore { a ->
        val z = zdroj(a) ?: return@sCore
        val novy = prazdnyTelefon()
        try {
            val pred = otiskyAdresare(novy)
            val malo = obnovaNad(platforma.uloziste(novy) { d -> Misto(d, volne = 1_000) }, cas)
            assertIs<ObnovaVysledek.MaloMista>(malo.nacti(z.zip))
            val plno = obnovaNad(platforma.uloziste(novy) { d -> Misto(d, plnoPoB = 8_192) }, cas)
            assertIs<ObnovaVysledek.Chyba>(plno.nacti(z.zip))
            assertFalse(platforma.vypis(novy).any { ".obnova.tmp" in it }, "zbyla dočasná kopie")
            assertEquals(pred, otiskyAdresare(novy))
            dokonci(novy, z, "po uvolnění místa")
        } finally {
            platforma.smaz(novy)
        }
    }

    private class Misto(private val d: UpravySouboruDb, val volne: Long? = null, val plnoPoB: Long? = null) :
        UpravySouboruDb by d {
        override fun volneMisto() = volne ?: d.volneMisto()

        override fun <T> zapisProudove(n: NazevSouboru.Smazatelny.ObnovaTmp, blok: (ProudovyZapis) -> T): T =
            d.zapisProudove(n) { cil ->
                var zapsano = 0L
                blok { b, od, delka ->
                    cil.zapis(b, od, delka)
                    zapsano += delka
                    if (plnoPoB != null && zapsano > plnoPoB) throw plno()
                }
            }

        private fun plno() = ChybaSouboruException(ENOSPC, ChybaSouboruException.POSIX, false)
    }

    /** Chyba zápisu (plný disk) v kterémkoli příkazu přípravy kopie: obnova selže, telefon je beze změny. */
    @Test
    fun plneMistoPriPriprave() = sCore { a ->
        val z = zdroj(a) ?: return@sCore
        var k = 1
        while (true) {
            val novy = prazdnyTelefon()
            try {
                val pred = otiskyAdresare(novy)
                var plna: PlnaTovarna? = null
                val o = Otevirac(novy, FakeHodiny(cas), tovarna = { f -> PlnaTovarna(f, k).also { plna = it } })
                val ob = obnovaNad(o.uloziste(), cas)
                val v = ob.obnov(ob.nahled(z.zip).token)
                if (assertNotNull(plna).prikazu < k) {
                    assertIs<ObnovaVysledek.Ok<VysledekObnovy>>(v)
                    break
                }
                assertIs<ObnovaVysledek.Chyba>(v, "příkaz $k: ${kodVysledku(v)}")
                // čtení evidence smí nechat prázdný -wal, obsah souborů se ale nemění
                overNicSeNesmazalo(pred, otiskyAdresare(novy))
                assertEquals(0L, assertNotNull(restart(novy, cas, popis = "příkaz $k")).obnov)
                assertFalse(platforma.vypis(novy).any { ".poskozena" in it }, "příznak poškození")
                assertFalse(platforma.vypis(novy).any { ".obnova.tmp" in it }, "zbyla dočasná kopie")
                if (k % 5 == 1) dokonci(novy, z, "po uvolnění místa, příkaz $k")
            } finally {
                platforma.smaz(novy)
            }
            k++
        }
        assertTrue(k > 8, "příprava má víc příkazů než $k")
    }

    /** Zapisující příkaz číslo [k] nad kopií obnovy selže jako na plném disku. */
    private class PlnaTovarna(private val f: DriverFactory, private val k: Int) : DriverFactory by f {
        var prikazu = 0
        private var puvodni: SqlDriver? = null

        /** Platformní přepnutí žurnálu (Android přetypuje na vlastní driver) běží nad původním driverem. */
        override fun vratZurnalDoZakladu(driver: SqlDriver) = f.vratZurnalDoZakladu(puvodni ?: driver)

        override fun otevriObnovu(soubor: SouborDb, sprava: SpravaSchematu, priPoskozeni: () -> Unit): SqlDriver {
            val d = f.otevriObnovu(soubor, sprava, priPoskozeni)
            puvodni = d
            return object : SqlDriver by d {
                override fun execute(
                    identifier: Int?,
                    sql: String,
                    parameters: Int,
                    binders: (SqlPreparedStatement.() -> Unit)?,
                ): QueryResult<Long> {
                    check(++prikazu != k) { "database or disk is full" }
                    return d.execute(identifier, sql, parameters, binders)
                }
            }
        }
    }

    // --- zbytky souborů ---

    /** Odsunuté soubory z dřívějška se stejným časem: nic se nepřepíše, úklid je smaže až po otevření. */
    @Test
    fun existujiciPredObnovou() = sCore { a ->
        val z = zdroj(a) ?: return@sCore
        val novy = prazdnyTelefon()
        try {
            val drivejsi = mapOf(
                "${s.nazev}.pred-obnovou-$cas" to byteArrayOf(1, 2, 3),
                "${s.nazev}.pred-obnovou-$cas-2-wal" to byteArrayOf(4, 5),
            )
            drivejsi.forEach { (n, b) -> platforma.zapis(cesta(novy, n), b) }
            val pred = otiskyAdresare(novy)
            obnovOk(novy, cas, z.zip)
            overNicSeNesmazalo(pred, otiskyAdresare(novy))
            drivejsi.forEach { (n, b) -> assertContentEquals(b, platforma.cti(cesta(novy, n)), n) }
            dokonci(novy, z, "dřívější pred-obnovou")
        } finally {
            platforma.smaz(novy)
        }
    }

    /** Cizí pomocné soubory vedle ověřené kopie (`….obnova.tmp-wal`, `-journal`, `-shm`) obnovu nepoškodí. */
    @Test
    fun zbytkyVedleDocasneKopie() = sCore { a ->
        val z = zdroj(a) ?: return@sCore
        for (p in listOf("-wal", "-journal", "-shm")) {
            val novy = prazdnyTelefon()
            try {
                val o = obnovaNad(platforma.uloziste(novy), cas)
                val n = o.nahled(z.zip)
                platforma.zapis(cesta(novy, "${s.nazev}.obnova.tmp$p"), ByteArray(40_000) { it.toByte() })
                val v = o.obnov(n.token)
                val st = restart(novy, cas, popis = p)
                overStarouNeboObnovenou(st, z, p)
                if (v is ObnovaVysledek.Ok) assertEquals(1L, st?.obnov, p)
                o.uklid()
                dokonci(novy, z, p)
            } finally {
                platforma.smaz(novy)
            }
        }
    }

    /** Připravená kopie zmizí těsně před přejmenováním: obnova nesmí hlásit úspěch bez DB. */
    @Test
    fun zmizelaKopieNeniUspech() = sCore { a ->
        val z = zdroj(a) ?: return@sCore
        val novy = prazdnyTelefon()
        try {
            val u = platforma.uloziste(novy)
            val pred = restart(novy, cas)
            val o = obnovaNad(u, cas) { if (it == "pred-prejmenovani") u.upravy.smaz(s.obnovaTmp) }
            val v = o.obnov(o.nahled(z.zip).token)
            assertFalse(v is ObnovaVysledek.Ok<*>, "obnova hlásí úspěch, ale pokladna v telefonu není")
            // odsunutá prázdná DB se vrátí zpět (stav před obnovou), obnovená evidence v telefonu není
            val st = restart(novy, cas)
            assertEquals(pred?.data, st?.data, "tržby jako před obnovou")
            assertEquals(pred?.obnov, st?.obnov, "audit obnovy jako před obnovou")
            assertEquals(pred?.instalace, st?.instalace, "instalace jako před obnovou")
            dokonci(novy, z, "zmizelá kopie")
        } finally {
            platforma.smaz(novy)
        }
    }

    // --- telefon, který není prázdný ---

    /** Tržba existuje jen ve `-wal` (proces spadl hned po prodeji): obnova ji musí vidět a odmítnout. */
    @Test
    fun trzbaJenVeWalObnovuZastavi() = sCore { a ->
        val z = zdroj(a) ?: return@sCore
        val novy = telefonPoPaduProcesu { t ->
            t.pokladna()
            t.trzba()
        }
        try {
            val o = obnovaNad(platforma.uloziste(novy), cas)
            val v = o.obnov(o.nahled(z.zip).token)
            assertEquals(
                DuvodNelzeObnovit.EVIDENCE_NENI_PRAZDNA,
                assertIs<ObnovaVysledek.NelzeObnovit>(v, kodVysledku(v)).duvod,
            )
            o.uklid()
            val st = assertNotNull(restart(novy, cas))
            assertEquals(0L, st.obnov)
            assertEquals(1, st.data.size, "tržba z telefonu zmizela")
        } finally {
            platforma.smaz(novy)
        }
    }

    /** Řada bez tržeb (propadlé nebo rezervované QR číslo, prázdná řada): číslo už mohl vidět zákazník. */
    @Test
    fun radaBezTrzebObnovuZastavi() = sCore { a ->
        val z = zdroj(a) ?: return@sCore
        val pripady = mapOf<String, (TestDb) -> Unit>(
            "prázdná řada" to { it.rada() },
            "rezervace" to { it.rezervace() },
            "propadlé" to { it.cislo(UcelCisla.QR, StavCisla.PROPADLO) },
        )
        for ((popis, blok) in pripady) {
            val novy = platforma.novyAdresar()
            try {
                pripravDb(novy, pg) { t ->
                    t.pokladna()
                    blok(t)
                }
                val o = obnovaNad(platforma.uloziste(novy), cas)
                val v = o.obnov(o.nahled(z.zip).token)
                assertIs<ObnovaVysledek.NelzeObnovit>(v, "$popis: ${kodVysledku(v)}")
                o.uklid()
                assertEquals(0L, assertNotNull(restart(novy, cas)).obnov, popis)
            } finally {
                platforma.smaz(novy)
            }
        }
    }

    /** Prodej v otevřené pokladně mezi náhledem a potvrzením: odmítnout a pokladna prodává dál. */
    @Test
    fun prodejMeziNahledemAPotvrzenim() = sCore { a ->
        val z = zdroj(a) ?: return@sCore
        val novy = platforma.novyAdresar()
        try {
            pripravDb(novy, pg) { it.pokladna() }
            val c = Otevirac(novy, FakeHodiny(cas)).ok()
            val o = obnovaNad(platforma.uloziste(novy), cas)
            val n = o.nahled(z.zip)
            val porad = c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok().poradCis
            repeat(2) {
                val v = o.obnov(n.token) // opakované potvrzení téhož náhledu dopadne stejně
                assertIs<ObnovaVysledek.NelzeObnovit>(v, kodVysledku(v))
            }
            assertNotEquals(porad, c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok().poradCis)
            o.uklid()
            c.zavri()
            val st = assertNotNull(restart(novy, cas))
            assertEquals(2, st.data.size)
            assertEquals(0L, st.obnov)
        } finally {
            platforma.smaz(novy)
        }
    }

    /** Tržba dopsaná těsně před zavřením instance (po první kontrole): druhá kontrola ji zachytí, nic se nepřesune. */
    @Test
    fun trzbaMeziKontrolouAZavrenim() = sCore { a ->
        val z = zdroj(a) ?: return@sCore
        val novy = platforma.novyAdresar()
        try {
            pripravDb(novy, pg) { it.pokladna() }
            var kontrol = 0
            val u = platforma.uloziste(novy) { d ->
                object : UpravySouboruDb by d {
                    override fun velikostRegularniho(n: NazevSouboru): Long? {
                        if (n.nazev == s.nazev && ++kontrol == 2) pripravDb(novy, pg) { it.trzba() }
                        return d.velikostRegularniho(n)
                    }
                }
            }
            val o = obnovaNad(u, cas)
            val v = o.obnov(o.nahled(z.zip).token)
            assertEquals(2, kontrol, "evidence se má ověřit dvakrát")
            assertIs<ObnovaVysledek.NelzeObnovit>(v, kodVysledku(v))
            o.uklid()
            val st = assertNotNull(restart(novy, cas))
            assertEquals(1, st.data.size)
            assertEquals(0L, st.obnov)
        } finally {
            platforma.smaz(novy)
        }
    }

    /** Příznak poškození obnovu zastaví; odložené DB jí nebrání a nezmění se ani o bajt. */
    @Test
    fun priznakAOdlozeneDb() = sCore { a ->
        val z = zdroj(a) ?: return@sCore
        val novy = prazdnyTelefon()
        try {
            val priznak = cesta(novy, s.priznak.nazev)
            for (obsah in listOf("nesmysl", "")) {
                platforma.zapis(priznak, obsah.encodeToByteArray())
                val pred = otiskyAdresare(novy)
                val o = obnovaNad(platforma.uloziste(novy), cas)
                val v = o.obnov(o.nahled(z.zip).token)
                assertEquals(
                    DuvodNelzeObnovit.PRIZNAK_POSKOZENI,
                    assertIs<ObnovaVysledek.NelzeObnovit>(v, kodVysledku(v)).duvod,
                )
                o.uklid()
                assertEquals(pred, otiskyAdresare(novy))
                assertContentEquals(obsah.encodeToByteArray(), platforma.cti(priznak))
            }
            platforma.uloziste(novy).upravy.smaz(s.priznak)
            val odlozena = s.odlozeny(1_700_000_000, 1).nazev
            val bajty = ByteArray(5_000) { 7 }
            for (p in listOf("", "-wal")) platforma.zapis(cesta(novy, odlozena + p), bajty)
            dokonci(novy, z, "s odloženou DB")
            for (p in listOf("", "-wal")) assertContentEquals(bajty, platforma.cti(cesta(novy, odlozena + p)))
        } finally {
            platforma.smaz(novy)
        }
    }

    /** Nečitelná DB v telefonu bez příznaku: obnova ji nesmí odsunout ani smazat. */
    @Test
    fun necitelnaDbSeNeodsune() = sCore { a ->
        val z = zdroj(a) ?: return@sCore
        val novy = platforma.novyAdresar()
        try {
            val smeti = ByteArray(20_000) { (it * 31).toByte() }
            platforma.zapis(cesta(novy, s.nazev), smeti)
            val o = obnovaNad(platforma.uloziste(novy), cas)
            val v = o.obnov(o.nahled(z.zip).token)
            assertFalse(v is ObnovaVysledek.Ok<*>, kodVysledku(v))
            o.uklid()
            assertContentEquals(smeti, platforma.cti(cesta(novy, s.nazev)))
        } finally {
            platforma.smaz(novy)
        }
    }

    /**
     * `.db` chybí (nebo má 0 B), ale `-wal` nese tržby: běžné otevření ho odloží (`OSIRELY_ZURNAL`), obnova spuštěná
     * dřív než otevření ho ale bere jako prázdný telefon a úklid ho smaže.
     */
    @Test
    fun osirelyWalSDatySeNeztrati() = sCore { a ->
        val z = zdroj(a) ?: return@sCore
        for (prazdna in listOf(false, true)) {
            val telefon = telefonPoPaduProcesu { t ->
                t.pokladna()
                t.trzba()
            }
            val novy = platforma.novyAdresar()
            try {
                val wal = platforma.cti(cesta(telefon, "${s.nazev}-wal"))
                platforma.zapis(cesta(novy, "${s.nazev}-wal"), wal)
                val pred = otiskyAdresare(novy)
                if (prazdna) platforma.zapis(cesta(novy, s.nazev), ByteArray(0))
                val o = obnovaNad(platforma.uloziste(novy), cas)
                val v = o.obnov(o.nahled(z.zip).token)
                if (v is ObnovaVysledek.Ok) {
                    restart(novy, cas)
                    o.uklidPriStartu(dbOtevrena = true)
                }
                overNicSeNesmazalo(pred, otiskyAdresare(novy))
            } finally {
                platforma.smaz(telefon)
                platforma.smaz(novy)
            }
        }
    }

    // --- otevřená pokladna a opakovaná obnova ---

    /** Otevřená prázdná pokladna se při obnově zavře; stará instance už nic nezapíše, nová má obnovená data. */
    @Test
    fun otevrenaInstanceSeZavre() = sCore { a ->
        val z = zdroj(a) ?: return@sCore
        val novy = platforma.novyAdresar()
        try {
            pripravDb(novy, pg) { it.pokladna() }
            val ot = Otevirac(novy, FakeHodiny(cas))
            val stara = ot.ok()
            obnovOk(novy, cas, z.zip)
            val p = stara.prodej.prodejHotove(listOf(pol()), h(4_500))
            assertFalse(p is ProdejVysledek.Ok<*>, "stará instance prodala: $p")
            val nova = ot.ok()
            assertTrue(nova !== stara)
            assertEquals(z.data, nova.dataTrzeb())
            nova.zavri()
        } finally {
            platforma.smaz(novy)
        }
    }

    /** Druhá obnova hned po první: token je jednorázový a obnovená evidence s tržbami se nepřepíše. */
    @Test
    fun dveObnovyPoSobe() = sCore { a ->
        val z = zdroj(a) ?: return@sCore
        val novy = prazdnyTelefon()
        try {
            val o = obnovaNad(platforma.uloziste(novy), cas)
            val n = o.nahled(z.zip)
            assertIs<ObnovaVysledek.Ok<VysledekObnovy>>(o.obnov(n.token))
            val instalace = assertNotNull(restart(novy, cas)).instalace
            assertEquals("format_token", kodVysledku(o.obnov(n.token)))
            val v = o.obnov(o.nahled(z.zip).token)
            assertIs<ObnovaVysledek.NelzeObnovit>(v, kodVysledku(v))
            o.uklid()
            val st = assertNotNull(restart(novy, cas))
            assertEquals(1L, st.obnov)
            assertEquals(instalace, st.instalace)
            assertEquals(z.data, st.data)
        } finally {
            platforma.smaz(novy)
        }
    }

    private companion object {
        const val ENOSPC = 28
    }
}
