package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment

/**
 * Režim DB (docs/16 kap. 7, R22): `JEN_OVERENI` jen v playgroundu, bez prodeje. [kod] = hodnota v `db_info`.
 * Skrytý vývojářský režim ve vydané aplikaci je zrušený (docs/45 kap. 2): `shared` `JEN_OVERENI` nepovoluje,
 * hodnota zůstává ve schématu a v `core` (ověřovací zprávy).
 */
enum class RezimDb(val kod: String) {
    PLNY("PLNY"),
    JEN_OVERENI("JEN_OVERENI"),
}

/**
 * Hodnota `db_info.prostredi`. Výslovné mapování, ne `name`: přejmenování konstanty v `eet`
 * nesmí potichu změnit data ani název souboru (kontrolor-eet).
 */
internal val EetEnvironment.kodDb: String
    get() = when (this) {
        EetEnvironment.PLAYGROUND -> "PLAYGROUND"
        EetEnvironment.PRODUKCE -> "PRODUKCE"
    }

/**
 * Jediný zdroj prostředí a režimu DB (O3): název souboru ([soubor]) i řádek `db_info`
 * vznikají z téhož objektu. `instalace` (UUID) a `vytvoreno` (epoch s) dodá volající.
 * Záměrně ne `data class`: `toString()` nesmí vypsat `instalace` (B7).
 */
internal class ParametryDb(
    val prostredi: EetEnvironment,
    val rezim: RezimDb,
    val instalace: String,
    val vytvoreno: Long,
) {
    init {
        // zrcadlí CHECK (rezim = 'PLNY' OR prostredi = 'PLAYGROUND') v db_info
        require(rezim == RezimDb.PLNY || prostredi == EetEnvironment.PLAYGROUND) {
            "Režim ${rezim.kod} je povolený jen v prostředí PLAYGROUND"
        }
    }

    val soubor: SouborDb get() = SouborDb(prostredi)
}

/**
 * Soubor DB jednoho prostředí. Názvy vznikají jen výslovným mapováním z enumu (B5), nikdy ze vstupu
 * (docs/22 kap. 6.1). Snímky před migrací, odložené poškozené soubory a příznak poškození leží ve
 * stejném adresáři (B3):
 * - `pokladna-<p>.db` (+ `-wal`, `-shm`, `-journal`);
 * - příznak `pokladna-<p>.poskozena` (+ `.tmp` pro atomický zápis);
 * - odložený `pokladna-<p>.db.poskozena-<epoch s>[-n]` (+ pomocné soubory se stejnými příponami);
 * - snímek `pokladna-<p>.db.pred-migraci-v<z>[-n]` (+ `.tmp`);
 * - záznam neshody schématu `pokladna-<p>.neshoda-schematu` (+ `.tmp`; docs/32 kap. 5.3).
 * Pořadí `n` začíná 1 (bez přípony), kolize → `-2`, `-3` … (nejvýš [MAX_N]).
 */
internal class SouborDb(val prostredi: EetEnvironment) {
    private val zaklad: String
        get() = when (prostredi) {
            EetEnvironment.PLAYGROUND -> "pokladna-playground"
            EetEnvironment.PRODUKCE -> "pokladna-produkce"
        }

    val nazev: String get() = "$zaklad.db"

    /** Patří soubor [nazevSouboru] k DB tohoto prostředí (DB, pomocné, odložené, snímky i příznaky)? */
    fun patri(nazevSouboru: String): Boolean = nazevSouboru.startsWith("$zaklad.")

    val db: NazevSouboru.Db get() = NazevSouboru.Db.zeSouboruDb(nazev)
    val priznak: NazevSouboru.Smazatelny.Priznak
        get() = NazevSouboru.Smazatelny.Priznak.zeSouboruDb("$zaklad.poskozena")
    val priznakTmp: NazevSouboru.Smazatelny.PriznakTmp
        get() = NazevSouboru.Smazatelny.PriznakTmp.zeSouboruDb("$zaklad.poskozena.tmp")

    /** Záznam neshody schématu mimo DB (docs/32 kap. 5.3) a jeho `.tmp` pro atomický zápis. */
    val neshodaSchematu: NazevSouboru.Smazatelny.NeshodaSchematu
        get() = NazevSouboru.Smazatelny.NeshodaSchematu.zeSouboruDb("$zaklad.neshoda-schematu")
    val neshodaSchematuTmp: NazevSouboru.Smazatelny.NeshodaSchematuTmp
        get() = NazevSouboru.Smazatelny.NeshodaSchematuTmp.zeSouboruDb("$zaklad.neshoda-schematu.tmp")

    fun odlozeny(cas: Long, n: Int): NazevSouboru.Odlozeny {
        require(cas in 0..MAX_CAS && n in 1..MAX_N) { "Neplatný název odloženého souboru" }
        return NazevSouboru.Odlozeny.zeSouboruDb("$nazev.poskozena-$cas${pripona(n)}", cas, n)
    }

    fun snimek(z: Long, n: Int): NazevSouboru.Snimek {
        require(z >= 1 && n in 1..MAX_N) { "Neplatný název snímku" }
        return NazevSouboru.Snimek.zeSouboruDb("$nazev.pred-migraci-v$z${pripona(n)}", z, n)
    }

    fun snimekTmp(z: Long, n: Int): NazevSouboru.Smazatelny.SnimekTmp =
        NazevSouboru.Smazatelny.SnimekTmp.zeSouboruDb(snimek(z, n).nazev + ".tmp")

    /** Dočasný snímek zálohy (docs/41 kap. 3.3): pevný název `pokladna-<p>.db.zaloha.tmp`. */
    val snimekZalohy: NazevSouboru.Smazatelny.SnimekZalohy
        get() = NazevSouboru.Smazatelny.SnimekZalohy.zeSouboruDb("$nazev.zaloha.tmp")

    /** Dočasná kopie DB ze zálohy při obnově (docs/43 kap. 2.3): pevný název `pokladna-<p>.db.obnova.tmp`. */
    val obnovaTmp: NazevSouboru.Smazatelny.ObnovaTmp
        get() = NazevSouboru.Smazatelny.ObnovaTmp.zeSouboruDb("$nazev.obnova.tmp")

    /** Dočasná kopie obnovy a její `-journal`, `-wal`, `-shm` (úklid, docs/43 kap. 2.7). */
    val obnovaTmpVse: List<NazevSouboru.Smazatelny.ObnovaTmp>
        get() = listOf(obnovaTmp) + POMOCNE.map {
            NazevSouboru.Smazatelny.ObnovaTmp.zeSouboruDb("$nazev.obnova.tmp$it")
        }

    /** `pokladna-<p>.db.pred-obnovou-<čas>[-n]` (n ≥ 2 při kolizi). */
    fun predObnovou(cas: Long, n: Int): NazevSouboru.Smazatelny.PredObnovou {
        require(cas in 0..MAX_CAS && n in 1..MAX_N) { "Neplatný název odsunuté DB" }
        return NazevSouboru.Smazatelny.PredObnovou.zeSouboruDb("$nazev.pred-obnovou-$cas${pripona(n)}")
    }

    /** Odsunutá DB [t] a její pomocné soubory (`-journal`, `-wal`, `-shm`) v pořadí odsunu: pomocné, DB nakonec. */
    fun predObnovouVse(t: NazevSouboru.Smazatelny.PredObnovou): List<NazevSouboru.Smazatelny.PredObnovou> =
        POMOCNE.map { NazevSouboru.Smazatelny.PredObnovou.zeSouboruDb(t.nazev + it) } + t

    /** Všechny odsunuté DB tohoto prostředí z výpisu adresáře (včetně pomocných souborů). */
    fun predObnovouZVypisu(nazvy: Collection<String>): List<NazevSouboru.Smazatelny.PredObnovou> = nazvy
        .filter { it.startsWith("$nazev.pred-obnovou-") }
        .mapNotNull { runCatching { NazevSouboru.Smazatelny.PredObnovou.zeSouboruDb(it) }.getOrNull() }

    /** Snímek zálohy a jeho `-journal`, `-wal`, `-shm` (úklid zbytku po pádu, docs/41 kap. 3.3). */
    val snimekZalohyVse: List<NazevSouboru.Smazatelny.SnimekZalohy>
        get() = listOf(snimekZalohy) + POMOCNE.map {
            NazevSouboru.Smazatelny.SnimekZalohy.zeSouboruDb("$nazev.zaloha.tmp$it")
        }

    /** Hlavní soubor DB nebo odložený soubor a jeho `-wal`, `-shm`, `-journal` (pořadí přesunu, kap. 6.3). */
    fun sPomocnymi(hlavni: NazevSouboru): List<NazevSouboru> =
        listOf(hlavni) + POMOCNE.map { NazevSouboru.Pomocny.zeSouboruDb(hlavni.nazev + it) }

    /** Odložené soubory tohoto prostředí z výpisu adresáře (kotvený regex, bz N-b, op N2). */
    fun odlozeneZVypisu(nazvy: Collection<String>): List<NazevSouboru.Odlozeny> = nazvy.mapNotNull { n ->
        val m = ODLOZENY.matchEntire(n) ?: return@mapNotNull null
        if (m.groupValues[1] != zaklad) return@mapNotNull null
        val cas = m.groupValues[2].toLong()
        val poradi = m.groupValues[3].ifEmpty { "1" }.toInt()
        if (poradi !in 1..MAX_N) null else odlozeny(cas, poradi)
    }.distinctBy { it.nazev }.sortedWith(compareBy({ it.cas }, { it.n }))

    companion object {
        const val MAX_N = 9999
        const val MAX_CAS = 999_999_999_999L
        val POMOCNE = listOf("-wal", "-shm", "-journal")

        // hlavní soubor i jeho pomocné (u OSIRELY_ZURNAL existuje jen T-wal) → jeden záznam (cas, n)
        private val ODLOZENY =
            Regex(
                """^(pokladna-(?:playground|produkce))\.db\.poskozena-(\d{1,12})(?:-(\d{1,4}))?(?:-wal|-shm|-journal)?$""",
            )

        private fun pripona(n: Int) = if (n == 1) "" else "-$n"
    }
}

/**
 * Názvy souborů zkušebního režimu (docs/45): tovární funkce `zeSouboruDb` smí volat jen tento soubor (Z13).
 * Výpis adresáře zkoušky je nedůvěryhodný: cokoli mimo vzor je „cizí“ a úklid to nesmaže.
 */
internal object ZkusebniNazvy {
    val znacka: NazevSouboru.Smazatelny.ZkusebniZnacka
        get() = NazevSouboru.Smazatelny.ZkusebniZnacka.zeSouboruDb(NazevSouboru.Smazatelny.ZkusebniZnacka.NAZEV)

    /** Soubor zkušební DB podle názvu z výpisu; `null` = název mimo vzor (cizí soubor). */
    fun zkusebniDb(nazev: String): NazevSouboru.Smazatelny.ZkusebniDbSoubor? =
        if (NazevSouboru.Smazatelny.ZkusebniDbSoubor.TVAR.matches(nazev)) {
            NazevSouboru.Smazatelny.ZkusebniDbSoubor.zeSouboruDb(nazev)
        } else {
            null
        }
}

/**
 * Typovaný název souboru v adresáři DB (docs/22 kap. 6.1); vzniká jen ze [SouborDb]. Mazat lze jen
 * [Smazatelny] (příznak, jeho `.tmp` a `.tmp` snímku) – typově, žádný jiný soubor (bz pož. 2).
 * Konstruktory jsou soukromé, tovární funkce `zeSouboruDb` volá **jen [SouborDb]** (bz 3); u
 * [Smazatelny] navíc běhová kontrola tvaru názvu kotveným regexem. `toString` = název (ne cesta).
 * Každý název musí mít tvar [TVAR] bez `..` (bz, ověření oprav 2b): žádné `/` ani odkaz mimo adresář DB
 * (např. `Odlozeny.zeSouboruDb("../x")` by přes `presun` vyvedl DB mimo adresář).
 */
internal sealed class NazevSouboru(val nazev: String) {
    init {
        require(TVAR.matches(nazev) && ".." !in nazev) { "Neplatný název souboru DB" }
    }

    override fun toString(): String = nazev

    class Db private constructor(nazev: String) : NazevSouboru(nazev) {
        internal companion object {
            fun zeSouboruDb(nazev: String) = Db(nazev)
        }
    }

    class Pomocny private constructor(nazev: String) : NazevSouboru(nazev) {
        internal companion object {
            fun zeSouboruDb(nazev: String) = Pomocny(nazev)
        }
    }

    class Odlozeny private constructor(nazev: String, val cas: Long, val n: Int) : NazevSouboru(nazev) {
        internal companion object {
            fun zeSouboruDb(nazev: String, cas: Long, n: Int) = Odlozeny(nazev, cas, n)
        }
    }

    class Snimek private constructor(nazev: String, val z: Long, val n: Int) : NazevSouboru(nazev) {
        internal companion object {
            fun zeSouboruDb(nazev: String, z: Long, n: Int) = Snimek(nazev, z, n)
        }
    }

    sealed class Smazatelny(nazev: String, tvar: Regex) : NazevSouboru(nazev) {
        init {
            require(tvar.matches(nazev)) { "Neplatný název smazatelného souboru" }
        }

        /** Smazatelné soubory, jejichž obsah se čte ([UpravySouboruDb.ctiSmazatelny]): příznak a záznam neshody. */
        sealed class Cteny(nazev: String, tvar: Regex) : Smazatelny(nazev, tvar)

        class Priznak private constructor(nazev: String) : Cteny(nazev, PRIZNAK) {
            internal companion object {
                fun zeSouboruDb(nazev: String) = Priznak(nazev)
            }
        }

        class PriznakTmp private constructor(nazev: String) : Smazatelny(nazev, PRIZNAK_TMP) {
            internal companion object {
                fun zeSouboruDb(nazev: String) = PriznakTmp(nazev)
            }
        }

        /** Soubor, který zakládá `VACUUM INTO` (cesta pro SQLite, ochrana iOS): [SnimekTmp], [SnimekZalohy]. */
        sealed class CilVacuum(nazev: String, tvar: Regex) : Smazatelny(nazev, tvar)

        class SnimekTmp private constructor(nazev: String) : CilVacuum(nazev, SNIMEK_TMP) {
            internal companion object {
                fun zeSouboruDb(nazev: String) = SnimekTmp(nazev)
            }
        }

        /** Dočasná kopie DB ze zálohy při obnově (docs/43) nebo její `-journal`, `-wal`, `-shm`. */
        class ObnovaTmp private constructor(nazev: String) : Smazatelny(nazev, OBNOVA_TMP) {
            internal companion object {
                fun zeSouboruDb(nazev: String) = ObnovaTmp(nazev)
            }
        }

        /** Dočasný snímek zálohy (docs/41 kap. 3.3) nebo jeho `-journal`, `-wal`, `-shm`. */
        class SnimekZalohy private constructor(nazev: String) : CilVacuum(nazev, SNIMEK_ZALOHY) {
            internal companion object {
                fun zeSouboruDb(nazev: String) = SnimekZalohy(nazev)
            }
        }

        /** Odsunutá prázdná DB před obnovou (docs/43 kap. 2.6) nebo její `-journal`, `-wal`, `-shm`. */
        class PredObnovou private constructor(nazev: String) : Smazatelny(nazev, PRED_OBNOVOU) {
            internal companion object {
                fun zeSouboruDb(nazev: String) = PredObnovou(nazev)
            }
        }

        class NeshodaSchematu private constructor(nazev: String) : Cteny(nazev, NESHODA) {
            internal companion object {
                fun zeSouboruDb(nazev: String) = NeshodaSchematu(nazev)
            }
        }

        class NeshodaSchematuTmp private constructor(nazev: String) : Smazatelny(nazev, NESHODA_TMP) {
            internal companion object {
                fun zeSouboruDb(nazev: String) = NeshodaSchematuTmp(nazev)
            }
        }

        /**
         * Soubor zkušební DB (docs/45 kap. 3.5): **jen playground**, nikdy produkce. Smí ho smazat jen úklid zkoušky
         * ([uklidZkusebniDb]); stávající regexy výše se tím nerozšiřují.
         */
        class ZkusebniDbSoubor private constructor(nazev: String) : Smazatelny(nazev, TVAR) {
            internal companion object {
                val TVAR = Regex(
                    """^pokladna-playground\.(?:db(?:-wal|-shm|-journal)?""" +
                        """|db\.poskozena-\d{1,12}(?:-\d{1,4})?(?:-wal|-shm|-journal)?""" +
                        """|db\.pred-migraci-v\d{1,19}(?:-\d{1,4})?(?:\.tmp(?:-journal)?)?""" +
                        """|db\.zaloha\.tmp(?:-wal|-shm|-journal)?""" +
                        """|poskozena(?:\.tmp)?|neshoda-schematu(?:\.tmp)?)$""",
                )

                fun zeSouboruDb(nazev: String) = ZkusebniDbSoubor(nazev)
            }
        }

        /** Značka „zkouška proběhla“ (docs/45 kap. 3.5): jediný přesný název, leží ve vlastním adresáři. */
        class ZkusebniZnacka private constructor(nazev: String) : Smazatelny(nazev, TVAR) {
            internal companion object {
                const val NAZEV = "pokladna-playground.zkouska-probehla"
                val TVAR = Regex("""^pokladna-playground\.zkouska-probehla$""")

                fun zeSouboruDb(nazev: String) = ZkusebniZnacka(nazev)
            }
        }

        private companion object {
            val NESHODA = Regex("""^pokladna-(?:playground|produkce)\.neshoda-schematu$""")
            val NESHODA_TMP = Regex("""^pokladna-(?:playground|produkce)\.neshoda-schematu\.tmp$""")
            val PRIZNAK = Regex("""^pokladna-(?:playground|produkce)\.poskozena$""")
            val PRIZNAK_TMP = Regex("""^pokladna-(?:playground|produkce)\.poskozena\.tmp$""")
            val OBNOVA_TMP =
                Regex("""^pokladna-(?:playground|produkce)\.db\.obnova\.tmp(?:-journal|-wal|-shm)?$""")
            val PRED_OBNOVOU =
                Regex(
                    """^pokladna-(?:playground|produkce)\.db\.pred-obnovou-""" +
                        """\d{1,12}(?:-\d{1,4})?(?:-journal|-wal|-shm)?$""",
                )
            val SNIMEK_ZALOHY =
                Regex("""^pokladna-(?:playground|produkce)\.db\.zaloha\.tmp(?:-journal|-wal|-shm)?$""")
            val SNIMEK_TMP =
                Regex("""^pokladna-(?:playground|produkce)\.db\.pred-migraci-v\d{1,19}(?:-\d{1,4})?\.tmp$""")
        }
    }

    private companion object {
        val TVAR = Regex("""^pokladna-(?:playground|produkce)\.[A-Za-z0-9.\-]+$""")
    }
}
