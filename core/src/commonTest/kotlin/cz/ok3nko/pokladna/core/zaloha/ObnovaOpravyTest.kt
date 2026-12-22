package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.UlozisteDbImpl
import cz.ok3nko.pokladna.core.db.CteciSpojeni
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.SouborDb
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.platform.FakeHodiny
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** Hlavička SQLite: `application_id` je na bajtech 68–71. */
private const val POSLEDNI_BAJT_APPLICATION_ID = 71

/** Opravy po review obnovy ze zálohy (docs/43): porušený CHECK, ověření kopie před použitím, token. */
class ObnovaOpravyTest {
    /**
     * Řádek porušující CHECK (IBAN o 27 znacích, zapsaný při `ignore_check_constraints`) hlásí `integrity_check` jen
     * na spojení pro zápis (SQLite u databáze jen pro čtení CHECK nenačte). Obnova proto kontroluje privátní
     * dočasnou kopii spojením pro zápis a výsledek musí být `integrity`.
     */
    @Test
    fun poruseniCheckSeOdmitneJakoIntegrity() = sCore { adresar ->
        pripravNaplnenou(adresar)
        if (!platforma.uloziste(adresar).baleni.podporovano) return@sCore
        if (!platforma.porusCheck("$adresar/${SouborDb(EetEnvironment.PLAYGROUND).nazev}")) return@sCore
        val (v, novy) = nactiDoNovehoTelefonu(zabalDb(adresar))
        try {
            assertEquals("integrity", assertIs<ObnovaVysledek.KontrolaSelhala>(v).kontrola)
            assertTrue(platforma.vypis(novy).none { it.endsWith(".obnova.tmp") }, "kopie se zahodí")
        } finally {
            platforma.smaz(novy)
        }
    }

    /** Ověřená kopie se před použitím znovu zkontroluje: shodný token projde, změněný soubor ne. */
    @Test
    fun overeniKopiePredPouzitimOdhaliZmenu() = sCore { adresar ->
        pripravNaplnenou(adresar)
        val u = platforma.uloziste(adresar)
        if (!u.baleni.podporovano) return@sCore
        val zip = zabalDb(adresar)
        val novy = platforma.novyAdresar()
        try {
            val o = ObnovaZalohy.vytvor(platforma.uloziste(novy), EetEnvironment.PLAYGROUND, FakeHodiny(CAS_ZALOHY))
            val n = assertIs<ObnovaVysledek.Ok<NahledObnovy>>(o.nacti(zip)).hodnota
            assertIs<ObnovaVysledek.Ok<Unit>>(o.overitKopii(n.token))
            val tmp = "$novy/${SouborDb(EetEnvironment.PLAYGROUND).obnovaTmp.nazev}"
            val bajty = platforma.cti(tmp)
            bajty[bajty.size / 2] = (bajty[bajty.size / 2] + 1).toByte()
            platforma.zapis(tmp, bajty)
            val v = o.overitKopii(n.token)
            assertNotEquals("Ok", kodVysledku(v), "změněná kopie nesmí projít")
            assertTrue(platforma.vypis(novy).none { it.endsWith(".obnova.tmp") }, "po neshodě se kopie zahodí")
        } finally {
            platforma.smaz(novy)
        }
    }

    /**
     * Změní `application_id` v hlavičce kopie: DB zůstane platná a projde vším ostatním, pozná to jen SHA-256.
     */
    private fun zmenHlavicku(cesta: String) {
        val bajty = platforma.cti(cesta)
        bajty[POSLEDNI_BAJT_APPLICATION_ID] = (bajty[POSLEDNI_BAJT_APPLICATION_ID] + 1).toByte()
        platforma.zapis(cesta, bajty)
    }

    /** `obnov` SHA kopie ověřuje sám (bez předchozího `overitKopii`): změna po náhledu, provozní DB zůstane. */
    @Test
    fun obnovSamaOdhaliZmenuKopiePoNahledu() = sCore { adresar ->
        pripravNaplnenou(adresar)
        if (!platforma.uloziste(adresar).baleni.podporovano) return@sCore
        val zip = zabalDb(adresar)
        val s = SouborDb(EetEnvironment.PLAYGROUND)
        val novy = platforma.novyAdresar()
        try {
            assertIs<OtevreniVysledek.Ok>(Otevirac(novy, FakeHodiny(CAS_ZALOHY)).otevri()).core.zavri()
            val pred = platforma.cti("$novy/${s.nazev}")
            val o = obnovaNad(platforma.uloziste(novy), CAS_ZALOHY)
            val n = o.nahled(zip)
            zmenHlavicku("$novy/${s.obnovaTmp.nazev}")
            assertEquals("format_sha", kodVysledku(o.obnov(n.token)))
            assertContentEquals(pred, platforma.cti("$novy/${s.nazev}"))
            assertTrue(platforma.vypis(novy).none { ".obnova.tmp" in it }, "po neshodě se kopie zahodí")
            assertEquals("format_token", kodVysledku(o.obnov(n.token)), "token už neplatí")
        } finally {
            platforma.smaz(novy)
        }
    }

    /** Kontrola integrity otevírá kopii pro zápis: změní-li se při ní soubor, náhled skončí `sha`. */
    @Test
    fun zmenaKopieBehemKontrolyIntegritySeOdhali() = sCore { adresar ->
        pripravNaplnenou(adresar)
        if (!platforma.uloziste(adresar).baleni.podporovano) return@sCore
        val zip = zabalDb(adresar)
        val novy = platforma.novyAdresar()
        try {
            val u = platforma.uloziste(novy)
            var zmen = false
            val sledovane = UlozisteDbImpl(
                u.klic,
                u.tovarna,
                u.upravy,
                u::otevriJenProCteni,
                u.jeIos,
                u.baleni,
                neduveryhodneZapis = { n, r ->
                    val c = u.otevriNeduveryhodnouZapis(n, r)
                    object : CteciSpojeni by c {
                        override fun close() {
                            c.close()
                            if (zmen) zmenHlavicku("$novy/${n.nazev}")
                        }
                    }
                },
                neduveryhodne = u::otevriNeduveryhodnou,
            )
            val o = obnovaNad(sledovane, CAS_ZALOHY)
            assertEquals("Ok", kodVysledku(o.nacti(zip)), "bez změny projde")
            zmen = true
            assertEquals("sha", kodVysledku(o.nacti(zip)))
            assertTrue(platforma.vypis(novy).none { ".obnova.tmp" in it }, "po neshodě se kopie zahodí")
        } finally {
            platforma.smaz(novy)
        }
    }

    /** Ověřená kopie je sdílená jednou na úložiště: token z jedné instance platí v druhé, její úklid ho zruší. */
    @Test
    fun overenaKopieJeSdilenaMeziInstancemiNaStejnemUlozisti() = sCore { adresar ->
        pripravNaplnenou(adresar)
        if (!platforma.uloziste(adresar).baleni.podporovano) return@sCore
        val zip = zabalDb(adresar)
        val novy = platforma.novyAdresar()
        try {
            val a = ObnovaZalohy.vytvor(platforma.uloziste(novy), EetEnvironment.PLAYGROUND, FakeHodiny(CAS_ZALOHY))
            val b = ObnovaZalohy.vytvor(platforma.uloziste(novy), EetEnvironment.PLAYGROUND, FakeHodiny(CAS_ZALOHY))
            val n = assertIs<ObnovaVysledek.Ok<NahledObnovy>>(a.nacti(zip)).hodnota
            assertIs<ObnovaVysledek.Ok<Unit>>(b.overitKopii(n.token))
            b.uklid()
            assertNotEquals("Ok", kodVysledku(a.overitKopii(n.token)))
        } finally {
            platforma.smaz(novy)
        }
    }

    /**
     * Čas telefonu před zálohou (o den, rok, tři roky) obnovu neodmítne: `nacti` vrátí `Ok` s oběma časy a příznakem
     * povinné otázky; bez `potvrdCasTelefonu` `overitKopii` neprojde. Do 5 minut otázka nevzniká.
     */
    @Test
    fun casTelefonuPredZalohouJePovinnaOtazka() = sCore { adresar ->
        pripravNaplnenou(adresar)
        if (!platforma.uloziste(adresar).baleni.podporovano) return@sCore
        val zip = zabalDb(adresar)
        val dny = listOf(1L, 365L, 3 * 365L)
        for (d in dny) {
            val novy = platforma.novyAdresar()
            try {
                val hodiny = FakeHodiny(CAS_ZALOHY - d * 86_400)
                val o = ObnovaZalohy.vytvor(platforma.uloziste(novy), EetEnvironment.PLAYGROUND, hodiny)
                val n = assertIs<ObnovaVysledek.Ok<NahledObnovy>>(o.nacti(zip)).hodnota
                assertTrue(n.casTelefonuDoUvahy, "záloha +$d dní")
                assertEquals(CAS_ZALOHY - d * 86_400, n.casTelefonu)
                assertEquals("format_cas", kodVysledku(o.overitKopii(n.token)))
                assertIs<ObnovaVysledek.Ok<Unit>>(o.potvrdCasTelefonu(n.token))
                assertIs<ObnovaVysledek.Ok<Unit>>(o.overitKopii(n.token))
            } finally {
                platforma.smaz(novy)
            }
        }
        val novy = platforma.novyAdresar()
        try {
            val hodiny = FakeHodiny(CAS_ZALOHY - 300)
            val o = ObnovaZalohy.vytvor(platforma.uloziste(novy), EetEnvironment.PLAYGROUND, hodiny)
            val n = assertIs<ObnovaVysledek.Ok<NahledObnovy>>(o.nacti(zip)).hodnota
            assertTrue(!n.casTelefonuDoUvahy)
            assertIs<ObnovaVysledek.Ok<Unit>>(o.overitKopii(n.token))
        } finally {
            platforma.smaz(novy)
        }
    }

    /** Časový rozpočet čtení: minimum 60 s + 0,5 s na každý MiB DB (512 MiB ≈ 5 min). */
    @Test
    fun casovyRozpocetRosteSVelikostiDb() {
        assertEquals(60_000L, CteniZdroje.rozpocet(0))
        assertEquals(60_000L, CteniZdroje.rozpocet(1_000))
        assertEquals(60_000L + 512 * 500, CteniZdroje.rozpocet(512L * 1024 * 1024))
    }

    /** Po úklidu kopie neexistuje a starý token už neplatí. */
    @Test
    fun poUklidusStarymTokenemSeKopieNepouzije() = sCore { adresar ->
        pripravNaplnenou(adresar)
        if (!platforma.uloziste(adresar).baleni.podporovano) return@sCore
        val zip = zabalDb(adresar)
        val novy = platforma.novyAdresar()
        try {
            val o = ObnovaZalohy.vytvor(platforma.uloziste(novy), EetEnvironment.PLAYGROUND, FakeHodiny(CAS_ZALOHY))
            val n = assertIs<ObnovaVysledek.Ok<NahledObnovy>>(o.nacti(zip)).hodnota
            o.uklid()
            assertNotEquals("Ok", kodVysledku(o.overitKopii(n.token)))
        } finally {
            platforma.smaz(novy)
        }
    }
}
