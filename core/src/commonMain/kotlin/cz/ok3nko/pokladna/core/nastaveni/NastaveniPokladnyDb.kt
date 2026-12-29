package cz.ok3nko.pokladna.core.nastaveni

import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.db.BranaDb
import cz.ok3nko.pokladna.core.db.DbZavrenaException
import cz.ok3nko.pokladna.core.db.KonfiguraceQueries
import cz.ok3nko.pokladna.core.db.PokladnaDb
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.db.ZapisDb
import cz.ok3nko.pokladna.core.konfigurace.Iban
import cz.ok3nko.pokladna.core.konfigurace.VarovaniUctu
import cz.ok3nko.pokladna.core.konfigurace.VysledekUctu
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.prodej.ChybaVstupu
import cz.ok3nko.pokladna.core.prodej.NazvyDoplnku
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.prodej.ValidaceTextu
import cz.ok3nko.pokladna.core.qr.NastaveniQr
import cz.ok3nko.pokladna.core.qr.Spayd
import cz.ok3nko.pokladna.core.rada.ValidacePokladny
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException

/**
 * [NastaveniPokladny] nad DB. Zápisy v zápisové transakci ([ZapisDb]), čtení přes dispečer zápisů a bránu jako u
 * předvoleb, takže zavřená nebo poškozená instance vrací typovanou chybu, nikdy prázdný výsledek.
 */
internal class NastaveniPokladnyDb(
    private val zapis: ZapisDb,
    db: PokladnaDb,
    private val brana: BranaDb,
    private val rezim: RezimDb,
    private val ted: () -> Long,
    private val log: Logger? = null,
) : NastaveniPokladny {
    private val q: KonfiguraceQueries = db.konfiguraceQueries

    override suspend fun prodejce(): ProdejVysledek<UdajeProdejce?> = try {
        val u = withContext(zapis.dispatcher) {
            brana.operace {
                brana.hlidej {
                    q.udajeProdejce().executeAsOneOrNull()?.let {
                        UdajeProdejce(
                            it.jmeno,
                            it.ico,
                            it.adresa,
                            it.provozovna,
                            it.text_paticka,
                            // uložené starší verzí nebo ze zálohy: formulář prázdný, prodej použije obecný název
                            it.vychozi_popis?.takeUnless(NazvyDoplnku::jeDoplnek),
                            it.iban,
                            it.qr_zprava,
                        )
                    }
                }
            }
        }
        ProdejVysledek.Ok(u)
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("SwallowedException") e: DbZavrenaException) {
        ProdejVysledek.DbNedostupna(brana.zdravi.value)
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        log?.w { "Čtení prodejce selhalo: ${e::class.simpleName}" }
        if (brana.zdravi.value != ZdraviDb.OK) {
            ProdejVysledek.DbNedostupna(brana.zdravi.value)
        } else {
            ProdejVysledek.Chyba(e::class.simpleName ?: "?")
        }
    }

    @Suppress("ReturnCount") // JEN_OVERENI a neplatné údaje před zápisem
    override suspend fun ulozProdejce(udaje: UdajeProdejce, ponechatPaticku: Boolean): VysledekProdejce {
        if (rezim == RezimDb.JEN_OVERENI) return VysledekProdejce.JenOvereni
        val v = ValidaceProdejce.over(udaje)
        val u = v.udaje ?: return VysledekProdejce.NeplatneUdaje(v.chyby)
        return try {
            val cas = ted()
            val ulozene = zapis.zapis {
                // patička se čte v téže transakci jako zápis: souběžné `ulozTexty` ji nesmí formulář vrátit
                val paticka = if (ponechatPaticku) {
                    konfiguraceQueries.udajeProdejce().executeAsOneOrNull()?.text_paticka
                } else {
                    u.textPaticka
                }
                konfiguraceQueries.ulozitProdejce(
                    u.jmeno, u.ico, u.adresa, u.provozovna, paticka, u.vychoziPopis, u.iban, u.qrZprava, cas,
                )
                paticka
            }
            VysledekProdejce.Ulozeno(if (ponechatPaticku) u.copy(textPaticka = ulozene) else u, v.varovani)
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("SwallowedException") e: DbZavrenaException) {
            VysledekProdejce.DbNedostupna(brana.zdravi.value)
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            log?.w { "Uložení prodejce selhalo: ${e::class.simpleName}" }
            if (brana.zdravi.value != ZdraviDb.OK) {
                VysledekProdejce.DbNedostupna(brana.zdravi.value)
            } else {
                VysledekProdejce.Chyba(e::class.simpleName ?: "?")
            }
        }
    }

    override suspend fun qrOkamzita(): Boolean = try {
        val h = withContext(zapis.dispatcher) {
            brana.operace { brana.hlidej { q.nastaveni(NastaveniQr.KLIC_OKAMZITA).executeAsOneOrNull() } }
        }
        NastaveniQr.okamzita(h)
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
        log?.w { "Čtení qr.okamzita selhalo: ${e::class.simpleName}" }
        true
    }

    override suspend fun nastavQrOkamzita(zapnuto: Boolean): ProdejVysledek<Unit> {
        if (rezim == RezimDb.JEN_OVERENI) return ProdejVysledek.JenOvereni
        return try {
            zapis.zapis { konfiguraceQueries.ulozitNastaveni(NastaveniQr.KLIC_OKAMZITA, NastaveniQr.hodnota(zapnuto)) }
            ProdejVysledek.Ok(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("SwallowedException") e: DbZavrenaException) {
            ProdejVysledek.DbNedostupna(brana.zdravi.value)
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            log?.w { "Zápis qr.okamzita selhal: ${e::class.simpleName}" }
            if (brana.zdravi.value != ZdraviDb.OK) {
                ProdejVysledek.DbNedostupna(brana.zdravi.value)
            } else {
                ProdejVysledek.Chyba(e::class.simpleName ?: "?")
            }
        }
    }

    override suspend fun nezhasinatDisplej(): Boolean = try {
        val h = withContext(zapis.dispatcher) {
            brana.operace { brana.hlidej { q.nastaveni(NastaveniDispleje.KLIC).executeAsOneOrNull() } }
        }
        NastaveniDispleje.zapnuto(h)
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
        log?.w { "Čtení displej.nezhasinat selhalo: ${e::class.simpleName}" }
        false
    }

    override suspend fun nastavNezhasinatDisplej(zapnuto: Boolean): ProdejVysledek<Unit> {
        if (rezim == RezimDb.JEN_OVERENI) return ProdejVysledek.JenOvereni
        return try {
            zapis.zapis {
                konfiguraceQueries.ulozitNastaveni(NastaveniDispleje.KLIC, NastaveniDispleje.hodnota(zapnuto))
            }
            ProdejVysledek.Ok(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("SwallowedException") e: DbZavrenaException) {
            ProdejVysledek.DbNedostupna(brana.zdravi.value)
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            log?.w { "Zápis displej.nezhasinat selhal: ${e::class.simpleName}" }
            if (brana.zdravi.value != ZdraviDb.OK) {
                ProdejVysledek.DbNedostupna(brana.zdravi.value)
            } else {
                ProdejVysledek.Chyba(e::class.simpleName ?: "?")
            }
        }
    }

    override suspend fun limitVratkyBezDokladu(): Halere = try {
        val h = withContext(zapis.dispatcher) {
            brana.operace { brana.hlidej { q.nastaveni(NastaveniVratky.KLIC_LIMIT).executeAsOneOrNull() } }
        }
        NastaveniVratky.limit(h)
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
        log?.w { "Čtení vratka.limit_bez_dokladu selhalo: ${e::class.simpleName}" }
        NastaveniVratky.VYCHOZI
    }

    @Suppress("ReturnCount") // JEN_OVERENI a neplatný vstup před zápisem
    override suspend fun nastavLimitVratkyBezDokladu(limit: Halere): ProdejVysledek<Unit> {
        if (rezim == RezimDb.JEN_OVERENI) return ProdejVysledek.JenOvereni
        if (!NastaveniVratky.platny(limit)) return ProdejVysledek.NeplatnyVstup(ChybaVstupu.CastkaMimoRozsah)
        return try {
            zapis.zapis {
                konfiguraceQueries.ulozitNastaveni(NastaveniVratky.KLIC_LIMIT, NastaveniVratky.hodnota(limit))
            }
            ProdejVysledek.Ok(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("SwallowedException") e: DbZavrenaException) {
            ProdejVysledek.DbNedostupna(brana.zdravi.value)
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            log?.w { "Zápis vratka.limit_bez_dokladu selhal: ${e::class.simpleName}" }
            if (brana.zdravi.value != ZdraviDb.OK) {
                ProdejVysledek.DbNedostupna(brana.zdravi.value)
            } else {
                ProdejVysledek.Chyba(e::class.simpleName ?: "?")
            }
        }
    }
}

/** Ověření a normalizace údajů prodejce (docs/34 kap. 3.2); odpovídá CHECKům tabulky `prodejce`. */
internal object ValidaceProdejce {
    const val MAX_JMENO = 100
    const val MAX_ADRESA = 200
    const val MAX_PROVOZOVNA = 100
    const val MAX_PATICKA = 200
    const val MAX_POPIS = 100
    private const val ICO_DELKA = 8

    class Vysledek(
        val udaje: UdajeProdejce?,
        val varovani: Set<VarovaniUctu>,
        val chyby: Map<PoleProdejce, ChybaPoleProdejce>,
    )

    fun over(v: UdajeProdejce): Vysledek {
        val chyby = LinkedHashMap<PoleProdejce, ChybaPoleProdejce>()

        fun text(
            pole: PoleProdejce,
            vstup: String?,
            max: Int,
            povinne: Boolean,
            delka: (String) -> Int = ::pocetZnaku,
        ): String? {
            val t = vstup?.trim().orEmpty()
            when {
                t.isEmpty() -> if (povinne) chyby[pole] = ChybaPoleProdejce.Povinne
                ValidaceTextu.obsahujeZakazany(t) -> chyby[pole] = ChybaPoleProdejce.ZakazaneZnaky
                delka(t) > max -> chyby[pole] = ChybaPoleProdejce.Delka(max)
            }
            return t.ifEmpty { null }
        }

        val jmeno = text(PoleProdejce.JMENO, v.jmeno, MAX_JMENO, true)
        val adresa = text(PoleProdejce.ADRESA, v.adresa, MAX_ADRESA, true)
        val provozovna = text(PoleProdejce.PROVOZOVNA, v.provozovna, MAX_PROVOZOVNA, false)
        val paticka = text(PoleProdejce.TEXT_PATICKA, v.textPaticka, MAX_PATICKA, false)
        // výchozí popis je návrh popisu sortimentu účtenky → stejné pravidlo jako ValidaceProdeje.ocistiPopis
        // (délka v jednotkách UTF-16), jinak by uložený popis při vydání vrátil NeplatnyPopis (oponent S1)
        val popis = text(PoleProdejce.VYCHOZI_POPIS, v.vychoziPopis, MAX_POPIS, false, delka = String::length)
        if (PoleProdejce.VYCHOZI_POPIS !in chyby && popis?.let(NazvyDoplnku::jeDoplnek) == true) {
            chyby[PoleProdejce.VYCHOZI_POPIS] = ChybaPoleProdejce.VyhrazenyNazev
        }

        val ico = v.ico?.filter { !it.isWhitespace() }?.ifEmpty { null }
        ico?.let(::chybaIca)?.let { chyby[PoleProdejce.ICO] = it }

        var iban: String? = null
        var varovani = emptySet<VarovaniUctu>()
        val ibanVstup = v.iban?.trim().orEmpty()
        if (ibanVstup.isNotEmpty()) {
            when (val u = Iban.parsuj(ibanVstup)) {
                is VysledekUctu.Chyba -> chyby[PoleProdejce.IBAN] = ChybaPoleProdejce.Ucet(u.chyba)

                is VysledekUctu.Ok -> {
                    iban = u.iban.hodnota
                    varovani = u.varovani
                }
            }
        }

        val zprava = Spayd.normalizujZpravu(v.qrZprava)
        if (chyby.isNotEmpty()) return Vysledek(null, varovani, chyby)
        val udaje = UdajeProdejce(
            checkNotNull(jmeno),
            ico,
            checkNotNull(adresa),
            provozovna,
            paticka,
            popis,
            iban,
            zprava,
        )
        return Vysledek(udaje, varovani, chyby)
    }

    private fun chybaIca(ico: String): ChybaPoleProdejce? = when {
        ico.length != ICO_DELKA || !ico.all { it in '0'..'9' } -> ChybaPoleProdejce.Format
        !ValidacePokladny.icoOk(ico) -> ChybaPoleProdejce.KontrolniCislice
        else -> null
    }

    /** Počet kódových bodů (jako SQLite `length()`); platný pár náhradních znaků = 1. */
    fun pocetZnaku(t: String): Int =
        t.indices.count { !(t[it].isLowSurrogate() && it > 0 && t[it - 1].isHighSurrogate()) }
}
