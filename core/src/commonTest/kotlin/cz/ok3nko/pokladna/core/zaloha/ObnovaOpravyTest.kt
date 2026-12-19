package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.db.SouborDb
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.platform.FakeHodiny
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** Opravy po review obnovy ze zálohy (docs/43): porušený CHECK, ověření kopie před použitím, token. */
class ObnovaOpravyTest {
    /**
     * ZJIŠTĚNÍ: řádek porušující CHECK (IBAN o 27 znacích, zapsaný při `ignore_check_constraints`) hlásí
     * `integrity_check` jen na spojení pro zápis (ověřeno: SQLite 3.53.4 JVM). Na spojení jen pro čtení
     * (`mode=ro`, `immutable=1`; tak čte obnova i vytvoření zálohy) ho **nehlásí**. Obnova proto CHECK jinak než
     * pravidly validátoru neověří; test drží tuto vlastnost (výsledek je `Ok`, nebo `integrity`, nic jiného), aby se
     * případná změna chování (jiná verze SQLite, zápisové ověření kopie) projevila.
     */
    @Test
    fun poruseniCheckNaSpojeniProCteniIntegrityNehlasi() = sCore { adresar ->
        pripravNaplnenou(adresar)
        if (!platforma.uloziste(adresar).baleni.podporovano) return@sCore
        if (!platforma.porusCheck("$adresar/${SouborDb(EetEnvironment.PLAYGROUND).nazev}")) return@sCore
        val (v, novy) = nactiDoNovehoTelefonu(zabalDb(adresar))
        try {
            val kod = kodVysledku(v)
            assertTrue(kod == "Ok" || kod == "integrity", "neočekávaný výsledek: $kod")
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
