package cz.ok3nko.pokladna.export

import androidx.lifecycle.SavedStateHandle
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import io.github.vinceglb.filekit.PlatformFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.lang.ref.WeakReference
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/**
 * Bajty exportu se po zápisu skutečně uvolní (docs/40 kap. 4.2, R5): při zpětném čtení je už nesmí držet pole toku
 * ani běžící korutina. Slabý odkaz, proto jen na JVM; `drziBajty` hlídá jen pole instance.
 */
class TokUlozeniPametTest {
    private class SlabeSoubory : SouboryExportu {
        private var zapsane: WeakReference<ByteArray>? = null
        private var kopie = ByteArray(0)
        var uvolnenePredCtenim: Boolean? = null

        override suspend fun zapis(cil: PlatformFile, bajty: ByteArray): VysledekSouboru {
            zapsane = WeakReference(bajty)
            kopie = bajty.copyOf()
            return VysledekSouboru.Ok()
        }

        override suspend fun precti(zdroj: PlatformFile, limit: Int): CteniSouboru {
            uvolnenePredCtenim = uvolneno()
            return CteniSouboru.Ok(kopie)
        }

        suspend fun uvolneno(): Boolean {
            repeat(POKUSU) {
                System.gc()
                if (zapsane?.get() == null) return true
                delay(PAUZA_MS)
            }
            return false
        }

        override suspend fun kopieProSdileni(nazev: String, bajty: ByteArray) = VysledekSouboru.Ok()

        override suspend fun uklid() = Unit
    }

    /** Spustí uložení neúplného exportu až do `Hotovo`. */
    private suspend fun uloz(scope: CoroutineScope, soubory: SouboryExportu) {
        val tok = TokUlozeni(
            operace = OperaceExportuCore(FakeZdroj(FakeJadro())),
            soubory = soubory,
            vmScope = scope,
            aplikace = scope,
            handle = SavedStateHandle(),
            sdilet = {},
            // bez `Dispatchers.setMain` v tomto testu: stavy se mění na vláknech scope
            hlavni = Dispatchers.Default,
        )
        tok.zahaj(PrikazExportu.RocniNeuplny(2027), CilAkce.ULOZIT)
        tok.pokracuj()
        withTimeout(10.seconds) { tok.stav.first { it is StavToku.VybratUmisteni } }
        tok.umisteniVybrano(PlatformFile("x"))
        withTimeout(10.seconds) { tok.stav.first { it is StavToku.Hotovo } }
    }

    @Test
    fun bajtyPoDokonceniTokuNikdoNedrzi() = runBlocking {
        val scope = CoroutineScope(Dispatchers.Default + Job())
        try {
            val soubory = SlabeSoubory()
            uloz(scope, soubory)
            assertTrue(soubory.uvolneno())
        } finally {
            scope.cancel()
        }
    }

    /** Známá chyba produkčního kódu (po opravě odstranit @Ignore): pole drží lambda `aplikace.launch { … }`. */
    @Test
    fun bajtySePredZpetnymCtenimUvolni() = runBlocking {
        val scope = CoroutineScope(Dispatchers.Default + Job())
        try {
            val soubory = SlabeSoubory()
            uloz(scope, soubory)
            assertEquals(true, soubory.uvolnenePredCtenim, "zapsané bajty jsou při ověření stále v paměti")
        } finally {
            scope.cancel()
        }
    }

    private companion object {
        const val POKUSU = 20
        const val PAUZA_MS = 20L
    }
}
