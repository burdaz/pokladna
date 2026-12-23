package cz.ok3nko.pokladna.core.uctenka

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.db.BranaDb
import cz.ok3nko.pokladna.core.db.EIC
import cz.ok3nko.pokladna.core.db.ID_POKL
import cz.ok3nko.pokladna.core.db.Odkladani
import cz.ok3nko.pokladna.core.db.PokladnaDb
import cz.ok3nko.pokladna.core.db.TestDb
import cz.ok3nko.pokladna.core.db.ZapisDb
import cz.ok3nko.pokladna.core.db.dataXml
import cz.ok3nko.pokladna.core.db.otevriDb
import cz.ok3nko.pokladna.core.db.parametry
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.TypTrzby
import cz.ok3nko.pokladna.core.vydani.EvidenceUctenekDb
import cz.ok3nko.pokladna.core.vydani.VzhledUctenkyDb

/**
 * Příprava kontraktu [EvidenceUctenekKontrakt] nad skutečnou DB (docs/35 kap. 10, P10): tržby, položky, prodejce
 * a nastavení se zapisují přes labely a SQL fixtury [TestDb] (zápisové labely evidence jsou jen v produkčním kódu
 * a kontrola SQL hlídá jen produkci). DB má jedno prostředí ([prostredi]), proto [podporujeVicProstredi] = `false`.
 */
internal class DbPripravaUctenek(
    val t: TestDb,
    val zapis: ZapisDb,
    val brana: BranaDb,
    val prostredi: EetEnvironment,
) : PripravaUctenek {
    /** Hák vložený do transakce [EvidenceUctenekDb] těsně před zápisem vydání (simulace souběžného zápisu). */
    var hak: (PokladnaDb.() -> Unit)? = null

    override val evidence = EvidenceUctenekDb(zapis, t.db, brana, hakPredZapisem = { hak?.invoke(this) })

    override val podporujeVicProstredi: Boolean get() = false

    // QR po restartu řady vyžaduje celý řetěz auditu RESTART_RADY; jeho čtení kryje samostatný test
    override val podporujeQrPoRestartu: Boolean get() = false

    init {
        t.pokladna()
        ulozProdejce(JMENO_PRODEJCE)
    }

    private fun ulozProdejce(jmeno: String, paticka: String? = null) =
        t.db.konfiguraceQueries.ulozitProdejce(jmeno, "12345678", "Medová 1", null, paticka, null, null, null, t.cas)

    override suspend fun nastavKonec(odstavce: List<OdstavecTextu>?) {
        if (odstavce == null) {
            t.db.konfiguraceQueries.smazatNastaveni(VzhledUctenkyDb.KLIC_KONEC)
        } else {
            t.db.konfiguraceQueries.ulozitNastaveni(VzhledUctenkyDb.KLIC_KONEC, KodekVzhledu.zakodujText(odstavce))
        }
    }

    override suspend fun nastavPaticku(text: String?) {
        ulozProdejce(JMENO_PRODEJCE, text)
    }

    override suspend fun poskodKonec() {
        t.db.konfiguraceQueries.ulozitNastaveni(VzhledUctenkyDb.KLIC_KONEC, "T2;S0C1:x")
    }

    private fun vlozPolozky(trzba: Long, polozky: List<PolozkaUctenky>) = polozky.forEachIndexed { i, p ->
        t.db.polozkaQueries.vlozit(
            trzba,
            i + 1L,
            p.nazev,
            p.mnozstviTisicin,
            p.cenaJednotkova.hodnota,
            p.cenaCelkem.hodnota,
            null,
        )
    }

    override suspend fun trzba(
        polozky: List<PolozkaUctenky>,
        celkem: Long,
        hotove: Long,
        @Suppress("UNUSED_PARAMETER") prostredi: EetEnvironment,
    ): TrzbaId {
        // parametr [prostredi] má smysl jen při podporujeVicProstredi; tržba vzniká v prostředí DB
        check(polozky.isEmpty() || polozky.sumOf { it.cenaCelkem.hodnota } == celkem) { "součet položek ≠ celkem" }
        val qr = celkem - hotove
        val porad = if (qr > 0) {
            t.rezervace(castkaQr = qr, celkem = celkem, polozek = 0).also {
                t.db.ciselnaRadaQueries.pouzitRezervaci(t.cas, it)
            }
        } else {
            t.cislo()
        }
        t.db.trzbaQueries.vlozit(
            this.prostredi, TypTrzby.PRODEJ, porad, EIC, 1, ID_POKL, t.cas, celkem, hotove, qr,
            dataXml(porad, celkem), null, null, null, t.cas,
        )
        val id = t.maxId("trzba")
        vlozPolozky(id, polozky)
        return TrzbaId(id)
    }

    override suspend fun trzbaStorno(polozky: List<PolozkaUctenky>, celkem: Long, puvodniPoradCis: String?): TrzbaId {
        check(celkem < 0 && (polozky.isEmpty() || polozky.sumOf { it.cenaCelkem.hodnota } == celkem))
        // původní tržba není v DB: storno bez vazby (O10), číslo původního dokladu jen jako údaj
        val id = t.stornoBezVazby(celkem, "PRODEJ_NEDOSTUPNY", puvodniPoradCis)
        vlozPolozky(id, polozky)
        return TrzbaId(id)
    }

    override suspend fun zmenKonfiguraciPokladny(eicPopl: String, idJednotky: Int, idPokl: String) {
        t.db.konfiguraceQueries.upravitPokladnu(eicPopl, idJednotky.toLong(), idPokl, 2000, t.cas)
    }

    override suspend fun pripravLimit(trzba: TrzbaId): Boolean {
        t.sql(
            "WITH RECURSIVE n(i) AS (SELECT 1 UNION ALL SELECT i + 1 FROM n WHERE i < 9999) " +
                "INSERT INTO vydana_uctenka (trzba_id, poradi, kanal, cas) " +
                "SELECT ${trzba.hodnota}, i, 'DISPLEJ', ${t.cas} FROM n",
        )
        return true
    }

    override suspend fun bezProdejce() = t.sql("DELETE FROM prodejce")

    override suspend fun zmenProdejce(jmeno: String) {
        ulozProdejce(jmeno)
    }

    override suspend fun opravPlatbu(trzba: TrzbaId, hotove: Long) {
        // služba opravy (fáze 4) nahradí vyměnitelný trigger trzba_platba_oprava; fixture ho jen vypne
        t.sql("DROP TRIGGER IF EXISTS trzba_platba_oprava")
        t.sql("UPDATE trzba SET castka_hotove = $hotove, castka_qr = celk_trzba - $hotove WHERE id = ${trzba.hodnota}")
    }

    override suspend fun potvrd(trzba: TrzbaId, pok: String): String = t.potvrd(trzba.hodnota)

    override suspend fun pripravSoubeh(trzba: TrzbaId): Boolean {
        hak = {
            // jiný zápis vydání téže tržby se stejným pořadím proběhl těsně před naším
            vydanaUctenkaQueries.vlozit(
                trzba.hodnota,
                vydanaUctenkaQueries.dalsiPoradi(trzba.hodnota).executeAsOne(),
                KanalUctenky.DISPLEJ,
                t.cas,
                null,
            )
            hak = null
        }
        return true
    }

    companion object {
        /** Čerstvá DB [prostredi] v novém adresáři; [uklid] dostane akci zavření DB a smazání adresáře. */
        fun otevri(prostredi: EetEnvironment, uklid: MutableList<() -> Unit>): DbPripravaUctenek {
            val adresar = platforma.novyAdresar()
            val d = otevriDb(platforma.tovarna(adresar), parametry(prostredi))
            uklid += {
                d.close()
                platforma.smaz(adresar)
            }
            val t = TestDb(d, prostredi)
            val brana = BranaDb(Odkladani(platforma.uloziste(adresar).upravy, parametry(prostredi).soubor, { 0 }))
            return DbPripravaUctenek(t, ZapisDb(d, t.db, { }, brana), brana, prostredi)
        }
    }
}
