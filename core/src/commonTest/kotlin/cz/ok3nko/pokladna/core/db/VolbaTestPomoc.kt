package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.RozhodnutiZarizeni
import cz.ok3nko.pokladna.core.RucniVylouceni
import cz.ok3nko.pokladna.core.VolbaZVysledek
import kotlin.test.assertIs

// Pomůcky testů volby Z a konfigurace pokladny (docs/25 kap. 11, PR 5b).

/** Volba Z: s aktuálním rozhodnutím ([r] ≠ `null`), jinak bez rozhodnutí. */
internal suspend fun PokladnaCore.volba(
    r: RozhodnutiZarizeni? = rozhodnutiZarizeni.value,
    rucne: RucniVylouceni = RucniVylouceni(),
): VolbaZVysledek.Volba = assertIs<VolbaZVysledek.Volba>(if (r == null) nactiVolbuZ(rucne) else nactiVolbuZ(r, rucne))

/** `pokladna.cislo_zarizeni` (`null` = nenakonfigurováno). */
internal fun PokladnaCore.zDb(): Long? = driver.dotazLong("SELECT cislo_zarizeni FROM pokladna WHERE id = 1")

internal fun PokladnaCore.idPoklDb(): String? = driver.dotazString("SELECT id_pokl FROM pokladna WHERE id = 1")

internal fun PokladnaCore.instalaceDb(): String = driver.dbInfo().instalace

/** Stav čísla dokladu (`REZERVOVANO` / `POUZITO` / `PROPADLO`) a důvod propadnutí. */
internal fun PokladnaCore.stavCisla(porad: String): String? = driver.dotazString(
    "SELECT stav || coalesce('/' || duvod_propadnuti, '') FROM cislo_dokladu WHERE porad_cis = '$porad'",
)

/** Připraví DB v podadresáři a zkopíruje její `.db` jako čitelný odložený soubor PRODUKCE (docs/24 kap. 5.3). */
internal fun odlozCitelnou(adresar: String, cas: Long, blok: (TestDb) -> Unit = {}): NazevSouboru.Odlozeny {
    val zdroj = cesta(adresar, "zdroj-$cas")
    platforma.mkdir(zdroj)
    val t = SouborDb(PROD).odlozeny(cas, 1)
    pripravDb(zdroj, EetEnvironment.PRODUKCE, blok = blok)
    platforma.zapis(cesta(adresar, t.nazev), platforma.cti(cesta(zdroj, SouborDb(PROD).nazev)))
    return t
}
