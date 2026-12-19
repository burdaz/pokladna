package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.pokladna.core.db.pripravDb
import cz.ok3nko.pokladna.core.db.radky
import cz.ok3nko.pokladna.core.db.sCore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Tabulka triggerů validátoru (docs/43 kap. 2.7): každý trigger schématu má řádek v [MapaTriggeru] a naopak. Nový
 * trigger tak nelze přidat, aniž by se rozhodlo, jak ho validátor pokryje (pravidlo, nebo vědomé vynechání s důvodem).
 */
class MapaTriggeruTest {
    private fun triggeryScheMatu(adresar: String): Set<String> {
        var jmena = emptyList<String>()
        pripravDb(adresar) { t -> jmena = t.d.radky("SELECT name FROM sqlite_master WHERE type = 'trigger'", 1) }
        return jmena.toSet()
    }

    @Test
    fun kazdyTriggerMaRadekAZadnyRadekNadbytecny() = sCore { adresar ->
        val schema = triggeryScheMatu(adresar)
        assertEquals(emptySet(), schema - MapaTriggeru.RADKY.keys, "trigger bez řádku v MapaTriggeru")
        assertEquals(emptySet(), MapaTriggeru.RADKY.keys - schema, "řádek MapaTriggeru bez triggeru ve schématu")
        assertTrue(schema.isNotEmpty())
    }

    @Test
    fun radkyOdkazujiNaExistujiciPravidlaADuvodyNejsouPrazdne() {
        val pocitana = ValidatorEvidence.SQL_PRAVIDLA.toSet() + setOf(
            PravidloValidatoru.CISLO_PROPADNUTI,
            PravidloValidatoru.UDALOST_TYP,
            PravidloValidatoru.CERTIFIKAT_DER,
            PravidloValidatoru.DATA_XML,
        )
        for ((trigger, radek) in MapaTriggeru.RADKY) {
            when (radek) {
                is RadekMapy.Pravidla -> {
                    assertTrue(radek.pravidla.isNotEmpty(), "$trigger: prázdný seznam pravidel")
                    assertTrue(radek.pravidla.all { it in pocitana }, "$trigger: pravidlo, které validátor nespouští")
                }

                is RadekMapy.Vynechano -> assertTrue(radek.duvod.isNotBlank(), "$trigger: chybí důvod")

                is RadekMapy.Nejasne -> assertTrue(radek.duvod.isNotBlank(), "$trigger: chybí důvod")
            }
        }
    }

    @Test
    fun nejasneTriggeryJsouVyjmenovane() {
        val nejasne = MapaTriggeru.RADKY.filterValues { it is RadekMapy.Nejasne }.keys
        assertEquals(
            setOf("qr_po_restartu", "udalost_certifikat_detail", "udalost_certifikat_rez", "udalost_overeni_spojeni"),
            nejasne,
        )
    }
}
