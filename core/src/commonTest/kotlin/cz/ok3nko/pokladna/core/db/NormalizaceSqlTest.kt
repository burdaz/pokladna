package cz.ok3nko.pokladna.core.db

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/** Strukturní porovnání schématu v generátoru: normalizace jen mimo řetězcové literály. */
class NormalizaceSqlTest {
    @Test
    fun mimoLiteralySlevaBileZnakyAKomentare() {
        assertEquals("CREATE TABLE a ( b INTEGER )", normalizujSql("CREATE   TABLE a (\n  b\tINTEGER -- komentář\n)"))
    }

    @Test
    fun literalZustavaBezZmeny() {
        assertEquals("SELECT 'a  b'", normalizujSql("SELECT   'a  b'"))
        assertNotEquals(normalizujSql("SELECT 'a b'"), normalizujSql("SELECT 'a  b'"))
        assertNotEquals(normalizujSql("SELECT 'a\nb'"), normalizujSql("SELECT 'a b'"))
    }

    @Test
    fun pomlckyVLiteraluSeNerezou() {
        assertEquals("RAISE(ABORT, 'x -- y') z", normalizujSql("RAISE(ABORT, 'x -- y')  z -- konec"))
        assertNotEquals(normalizujSql("SELECT 'x -- y'"), normalizujSql("SELECT 'x'"))
    }

    @Test
    fun zdvojenaUvozovkaJeEscapeAIdentifikator() {
        assertEquals("SELECT 'it''s  ok' x", normalizujSql("SELECT  'it''s  ok'   x"))
        assertEquals("SELECT \"a  b\" x", normalizujSql("SELECT  \"a  b\"  x"))
    }
}
