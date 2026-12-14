package cz.ok3nko.pokladna.core.rada

import cz.ok3nko.pokladna.core.DuvodRozhodnuti
import cz.ok3nko.pokladna.core.OdpovediOnboardingu
import cz.ok3nko.pokladna.core.OdpovediVolby
import cz.ok3nko.pokladna.core.RozhodnutiZarizeni
import cz.ok3nko.pokladna.core.RucniVylouceni
import cz.ok3nko.pokladna.core.UdajePokladny
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.zarizeni.Podklad
import cz.ok3nko.pokladna.core.zarizeni.Situace
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Audit volby a výpisy (docs/25 kap. 8; `AuditProdejeTest`, `VypisyProdejTest` pro 5b): detail jen z enumů, čísel
 * a ověřených čísel účtenek, ASCII ≤ 200 znaků i v nejhorším případě; `toString` bez EIČ, instalace, značky
 * a situace.
 */
class AuditVolbyTest {
    private val format = Regex("^[A-Za-z]+(=[A-Za-z0-9_,>-]*)?(;[A-Za-z]+(=[A-Za-z0-9_,>-]*)?)*$")

    /** Nejdelší možný detail (klon, 8 ručně vyloučených Z – 9 by znamenalo vyčerpání, 2 čísla, rok, konec). */
    @Test
    fun nejdelsiDetail() {
        val r =
            RozhodnutiZarizeni(DuvodRozhodnuti.JINA_INSTALACE, 2099, 9, emptyList(), false, false, "0123456789abcdef")
        val s = Situace.spocti(Podklad.CiziZnacka("00000000-0000-4000-8000-000000000000", "znacka"))
        val u = AuditVolby.Udaje(
            Obsluha((1..8).associateWith { null }, setOf("9991234567", "9981234567")),
            neuplna = true,
            rokOdl = 2099,
            konec = "9999999999",
        )
        val d = AuditVolby.vyreseni(r, s, "z=9->8") + ";puvodniProdava=1;idPokl=BEZE_ZMENY" + AuditVolby.spolecne(u)
        assertTrue(d.length <= 200, "${d.length}: $d")
        assertTrue(format.matches(d), d)
        assertTrue(d.startsWith("situace=$s;duvod=JINA_INSTALACE;volba=NOVE_Z;z=9->8;"), d)
        val konec = ";neuplna=1;rucne=1,2,3,4,5,6,7,8;posledni=9981234567,9991234567;rokOdl=2099;konec=9999999999"
        assertTrue(d.endsWith(konec), d)
    }

    /** Do auditu jen ověřená čísla účtenek (bezpecak); prázdné údaje nic nepřidají. */
    @Test
    fun jenOverenaCisla() {
        val u = AuditVolby.Udaje(Obsluha(emptyMap(), setOf("abc;x=1", "2701234567", "2711234567")), false, null, null)
        assertEquals(";posledni=2711234567", AuditVolby.spolecne(u))
        assertEquals("", AuditVolby.spolecne(AuditVolby.Udaje(Obsluha(emptyMap(), emptySet()), false, null, null)))
    }

    /** Výpisy nových typů bez EIČ (bezpecak), token bez situace a značky. */
    @Test
    fun vypisyBezCitlivychHodnot() {
        val eic = "CZ00000019"
        val texty = listOf(
            UdajePokladny(eic, 11, "MOBIL-AB23", 2000).toString(),
            OdpovediOnboardingu(true, RucniVylouceni(setOf(2))).toString(),
            OdpovediVolby(true, false).toString(),
            TokenVolby(
                RozhodnutiZarizeni(DuvodRozhodnuti.NOVA_DB, 2027, 1, emptyList(), false, false, "fedcba9876543210"),
                1,
                2027,
                2027,
                emptyList(),
                emptyList(),
                null,
                RucniVylouceni(),
            ).toString(),
            CteniVolby("inst-uuid", "eet-prod-0000000000000001", Trezor.Nalezeno("tajna-znacka"), null, Trezor.Chybi)
                .toString(),
        )
        for (t in texty) {
            for (tajne in listOf(eic, "fedcba9876543210", "inst-uuid", "tajna-znacka", "eet-prod-")) {
                assertFalse(t.contains(tajne), "$t obsahuje $tajne")
            }
        }
    }
}
