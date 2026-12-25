@file:OptIn(ExperimentalForeignApi::class)

package cz.ok3nko.pokladna.core.platform

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.epochSecondsNow
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.sizeOf
import kotlinx.cinterop.value
import platform.Foundation.NSBundle
import platform.Foundation.NSProcessInfo
import platform.Security.kSecAttrAccessGroup
import platform.Security.kSecAttrAccessible
import platform.Security.kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
import platform.Security.kSecAttrSynchronizable
import platform.darwin.sysctlbyname
import platform.posix.size_tVar
import platform.posix.timeval
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Přežití trezoru přes ukončení procesu **a restart telefonu** (docs/54 kap. 3.1): běh 1 zapíše, autor telefon
 * restartuje a odemkne, běh 2 přečte totéž bajt po bajtu a uklidí. Spouští `tools/ios/kontrakt-zarizeni.sh` v aplikaci
 * [StrazKeychainu.ID_KONTRAKTU]; jinde (Gradle na simulátoru) se testy přeskočí s výpisem.
 */
private object BehKontraktu {
    val prod = EetEnvironment.PRODUKCE
    val pg = EetEnvironment.PLAYGROUND
    const val UUID_PROD = "0f1e2d3c-4b5a-6978-8796-a5b4c3d2e1f0"
    const val UUID_PG = "11111111-2222-3333-4444-555555555555"

    /** Účet záznamu o běhu 1 (čas zápisu, epocha s) ve službě [StrazKeychainu.SLUZBA_KONTRAKTU]. */
    const val ZAZNAM = "beh1"

    /** Zlaté vzorky = nezávislé bajty formátu v1: plná PRODUKCE (27 položek a čas) a PG jen s časem. */
    val stavProd = ZlateVzorkyTrezoru.VSE.first { it.nazev == "strop 27 položek, horní mez času" }
    val stavPg = ZlateVzorkyTrezoru.VSE.first { it.nazev == "jen čas, dolní mez" }

    fun jenVKontraktu(blok: () -> Unit) {
        if (NSBundle.mainBundle.bundleIdentifier == StrazKeychainu.ID_KONTRAKTU) {
            blok()
        } else {
            println("PŘESKOČENO: běží jen v aplikaci ${StrazKeychainu.ID_KONTRAKTU} (tools/ios/kontrakt-zarizeni.sh)")
        }
    }

    /** Čas startu systému (epocha s) z `kern.boottime`. */
    fun startSystemu(): Long = memScoped {
        val t = alloc<timeval>()
        val n = alloc<size_tVar>()
        n.value = sizeOf<timeval>().toULong()
        check(sysctlbyname("kern.boottime", t.ptr, n.ptr, null, 0u) == 0) { "kern.boottime nejde přečíst" }
        t.tv_sec
    }

    val simulator: Boolean get() = NSProcessInfo.processInfo.environment["SIMULATOR_UDID"] != null
}

/** Běh 1: vlastní položky uklidí a zapíše značku, stav řady a čas FS produkčním trezorem ([zarizeniTrezor]). */
internal class KontraktZarizeniBeh1Test {
    @Test
    fun zapisPredRestartem() = BehKontraktu.jenVKontraktu {
        TrezorKeychainTestPomoc.uklidVse()
        val t = zarizeniTrezor()
        with(BehKontraktu) {
            assertTrue(t.ulozZnackuInstalace(prod, UUID_PROD))
            assertTrue(t.ulozZnackuInstalace(pg, UUID_PG))
            for (p in stavProd.polozky) assertTrue(t.ulozStavRady(prod, StavRady(p.rok, p.z, p.posledni)))
            assertTrue(t.ulozCasFs(prod, checkNotNull(stavProd.casFs)))
            assertTrue(t.ulozCasFs(pg, checkNotNull(stavPg.casFs)))
            assertContentEquals(stavProd.bajty, TrezorKeychainTestPomoc.data(prod, "stav"), "PRODUKCE hned po zápisu")
            assertContentEquals(stavPg.bajty, TrezorKeychainTestPomoc.data(pg, "stav"), "PG hned po zápisu")
            // záznam až nakonec: bez něj běh 2 selže
            val zaznam = epochSecondsNow().toString().encodeToByteArray()
            assertEquals(0, StrazKeychainu.pridejPomocnou(ZAZNAM, StrazKeychainu.skupina(), zaznam))
        }
        println("OVĚŘENO: běh 1 zapsán, následuje restart telefonu")
    }
}

/** Běh 2 po restartu a odemčení. Uklízí se **jen po úspěchu**, aby šel po chybě (např. −25308) zopakovat. */
internal class KontraktZarizeniBeh2Test {
    @Test
    fun cteniPoRestartuAUklid() = BehKontraktu.jenVKontraktu {
        with(BehKontraktu) {
            val zaznam = TrezorKeychainTestPomoc.dataSluzby(StrazKeychainu.SLUZBA_KONTRAKTU, ZAZNAM)
            val zapsano = assertNotNull(zaznam, "chybí záznam běhu 1 – nejdřív spustit beh1").decodeToString().toLong()
            if (simulator) {
                println("SIMULÁTOR: restart se neověřuje (kern.boottime patří Macu)")
            } else {
                assertTrue(startSystemu() > zapsano, "telefon se od běhu 1 nerestartoval")
            }

            assertContentEquals(UUID_PROD.encodeToByteArray(), TrezorKeychainTestPomoc.data(prod, "znacka"))
            assertContentEquals(UUID_PG.encodeToByteArray(), TrezorKeychainTestPomoc.data(pg, "znacka"))
            assertContentEquals(stavProd.bajty, TrezorKeychainTestPomoc.data(prod, "stav"), "stav PRODUKCE")
            assertContentEquals(stavPg.bajty, TrezorKeychainTestPomoc.data(pg, "stav"), "stav PG")
            for (p in listOf(prod, pg)) for (u in listOf("znacka", "stav")) overAtributy(p, u)

            val t = zarizeniTrezor()
            assertEquals(Trezor.Nalezeno(UUID_PROD), t.znackaInstalace(prod))
            assertEquals(Trezor.Nalezeno(UUID_PG), t.znackaInstalace(pg))
            assertEquals(
                Trezor.Nalezeno(stavProd.polozky.map { StavRady(it.rok, it.z, it.posledni) }),
                t.stavyRady(prod),
            )
            assertEquals(Trezor.Nalezeno(checkNotNull(stavProd.casFs)), t.casFs(prod))
            assertEquals(Trezor.Nalezeno(emptyList()), t.stavyRady(pg))
            assertEquals(Trezor.Nalezeno(checkNotNull(stavPg.casFs)), t.casFs(pg))
            // značka a stav obou prostředí + záznam běhu 1, nic navíc (např. odložený stav)
            assertEquals(5, StrazKeychainu.viditelne().size, "počet položek po restartu")
        }
        TrezorKeychainTestPomoc.uklidVse()
        assertEquals(0, StrazKeychainu.viditelne().size, "po úklidu nic nezbylo")
        println("OVĚŘENO: trezor přežil restart, testovací položky uklizeny")
    }

    /** Přesné hodnoty atributů, ne jen „obsahuje“: dostupnost, bez synchronizace, vlastní skupina aplikace. */
    private fun overAtributy(p: EetEnvironment, ucet: String) {
        val a = TrezorKeychainTestPomoc.atributy(p, ucet).single()
        assertEquals(
            StrazKeychainu.klic(kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly),
            a[StrazKeychainu.klic(kSecAttrAccessible)],
            "$p $ucet: dostupnost",
        )
        val sync = a[StrazKeychainu.klic(kSecAttrSynchronizable)]
        assertTrue(sync == null || sync == false || (sync as? Number)?.toInt() == 0, "$p $ucet: synchronizace")
        assertTrue(StrazKeychainu.skupina() == a[StrazKeychainu.klic(kSecAttrAccessGroup)], "$p $ucet: skupina")
    }
}

/** Úklid po přerušeném běhu (`kontrakt-zarizeni.sh <UDID> uklid`). */
internal class KontraktZarizeniUklidTest {
    @Test
    fun uklid() = BehKontraktu.jenVKontraktu {
        TrezorKeychainTestPomoc.uklidVse()
        assertEquals(0, StrazKeychainu.viditelne().size, "po úklidu nic nezbylo")
        println("OVĚŘENO: testovací položky uklizeny")
    }
}
