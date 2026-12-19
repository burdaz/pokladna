package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.crypto.Sha256
import kotlin.test.assertTrue

/**
 * Invariant „nic se nesmaže“ (docs/22 kap. 11, bz pož. 1): multimnožina SHA-256 souborů adresáře.
 * Vynechané: příznak a `.tmp` (žurnál, smí zmizet) a `-shm` (odvozený index WAL, SQLite ho přepisuje
 * při každém otevření – nenese data).
 */
internal fun otiskyAdresare(adresar: String): List<String> = platforma.vypis(adresar)
    .filterNot { it.endsWith(".poskozena") || it.endsWith(".tmp") || it.endsWith("-shm") }
    .filter { platforma.jeSoubor(cesta(adresar, it)) }
    .map {
        Sha256.digest(platforma.cti(cesta(adresar, it))).joinToString("") { b ->
            (b.toInt() and 0xFF).toString(16).padStart(2, '0')
        }
    }
    .sorted()

/** Před ⊆ po (multimnožina). */
internal fun overNicSeNesmazalo(pred: List<String>, po: List<String>) {
    val zbyva = po.groupingBy { it }.eachCount().toMutableMap()
    val chybi = pred.filter { h ->
        (zbyva[h] ?: 0).let {
            if (it > 0) {
                zbyva[h] = it - 1
                false
            } else {
                true
            }
        }
    }
    assertTrue(chybi.isEmpty(), "ztracený obsah souborů: ${chybi.size}")
}

/** Porucha souborových operací (bz pož. 1): zapisující operace číslo [k] (od 1) hodí chybu I/O; [k] = 0 nikdy. */
internal class PoruchoveUpravy(private val d: UpravySouboruDb, var k: Int = 0) : UpravySouboruDb by d {
    var operaci = 0
    private fun krok() {
        operaci++
        if (operaci == k) throw ChybaSouboruException(ChybaSouboruException.EIO, ChybaSouboruException.POSIX, false)
    }
    override fun zapisNovy(n: NazevSouboru.Smazatelny, obsah: ByteArray) {
        krok()
        d.zapisNovy(n, obsah)
    }
    override fun nahradPriznak(tmp: NazevSouboru.Smazatelny.PriznakTmp, cil: NazevSouboru.Smazatelny.Priznak) {
        krok()
        d.nahradPriznak(tmp, cil)
    }
    override fun smaz(n: NazevSouboru.Smazatelny) {
        krok()
        d.smaz(n)
    }
    override fun presun(z: NazevSouboru, na: NazevSouboru): Boolean {
        krok()
        return d.presun(z, na)
    }
    override fun fsyncSouboru(n: NazevSouboru) {
        krok()
        d.fsyncSouboru(n)
    }
    override fun fsyncAdresare() {
        krok()
        d.fsyncAdresare()
    }
}

/**
 * Porucha na **každé** operaci úprav souborů včetně čtení (stav adresáře, výpis, `existuje`, čtení
 * příznaku, volné místo, cesta pro `VACUUM INTO`): operace číslo [k] (od 1) hodí chybu I/O; [k] = 0
 * nikdy. [operace] = názvy provedených operací v pořadí (diagnostika).
 */
internal class PoruchoveUpravyVse(private val d: UpravySouboruDb, var k: Int = 0) : UpravySouboruDb {
    val operace = mutableListOf<String>()
    val nastala: Boolean get() = k in 1..operace.size

    private fun <T> krok(nazev: String, blok: () -> T): T {
        operace += nazev
        if (operace.size == k) {
            throw ChybaSouboruException(ChybaSouboruException.EIO, ChybaSouboruException.POSIX, false)
        }
        return blok()
    }

    override fun stavAdresare() = krok("stavAdresare") { d.stavAdresare() }
    override fun zalozAdresar() = krok("zalozAdresar") { d.zalozAdresar() }
    override fun vypis() = krok("vypis") { d.vypis() }
    override fun existuje(n: NazevSouboru) = krok("existuje ${n.nazev}") { d.existuje(n) }
    override fun ctiSmazatelny(n: NazevSouboru.Smazatelny.Cteny) =
        krok("ctiSmazatelny ${n.nazev}") { d.ctiSmazatelny(n) }
    override fun zapisNovy(n: NazevSouboru.Smazatelny, obsah: ByteArray) =
        krok("zapisNovy ${n.nazev}") { d.zapisNovy(n, obsah) }
    override fun nahradPriznak(tmp: NazevSouboru.Smazatelny.PriznakTmp, cil: NazevSouboru.Smazatelny.Priznak) =
        krok("nahradPriznak") { d.nahradPriznak(tmp, cil) }
    override fun <T> zapisProudove(n: NazevSouboru.Smazatelny.ObnovaTmp, blok: (ProudovyZapis) -> T): T =
        krok("zapisProudove ${n.nazev}") { d.zapisProudove(n, blok) }
    override fun smaz(n: NazevSouboru.Smazatelny) = krok("smaz ${n.nazev}") { d.smaz(n) }
    override fun presun(z: NazevSouboru, na: NazevSouboru) = krok("presun ${z.nazev}") { d.presun(z, na) }
    override fun fsyncSouboru(n: NazevSouboru) = krok("fsyncSouboru ${n.nazev}") { d.fsyncSouboru(n) }
    override fun fsyncAdresare() = krok("fsyncAdresare") { d.fsyncAdresare() }
    override fun volneMisto() = krok("volneMisto") { d.volneMisto() }
    override fun ochranSnimek(n: NazevSouboru.Smazatelny.CilVacuum) = krok("ochranSnimek") { d.ochranSnimek(n) }
    override fun cestaProSqlite(n: NazevSouboru.Smazatelny.CilVacuum) = krok("cestaProSqlite") { d.cestaProSqlite(n) }
    override fun velikostRegularniho(n: NazevSouboru) = krok("velikostRegularniho") { d.velikostRegularniho(n) }
}

/** SHA-256 jako hex (bajtová shoda bez porovnávání celých polí ve výpisu chyby). */
internal fun sha(b: ByteArray): String =
    cz.ok3nko.eet.crypto.Sha256.digest(b).joinToString("") { (it.toInt() and 0xFF).toString(16).padStart(2, '0') }
