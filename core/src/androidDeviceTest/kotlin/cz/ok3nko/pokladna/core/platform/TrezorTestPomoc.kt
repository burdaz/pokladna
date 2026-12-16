package cz.ok3nko.pokladna.core.platform

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.test.platform.app.InstrumentationRegistry
import cz.ok3nko.eet.crypto.KlicoveUloziste
import java.io.File
import java.security.KeyStore
import java.util.UUID
import javax.crypto.KeyGenerator

/** Pomůcky testů trezoru na zařízení (docs/32 kap. 11.1); testovací balíček `cz.ok3nko.pokladna.core.test`. */
internal object TrezorTestPomoc {
    val context: Context get() = InstrumentationRegistry.getInstrumentation().targetContext

    fun keyStore(): KeyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    fun novyAdresar(): File = File(context.noBackupFilesDir, "trezor-test-" + UUID.randomUUID())

    fun novyTrezor(adresar: File, ted: () -> Long = { 1_800_000_000L }): AndroidZarizeniTrezor =
        AndroidZarizeniTrezor(adresar, KlicoveUloziste(), ::keyStore, ted)

    /** Smaže všechny značky instalace (`eet-instalace-*`) testovacího balíčku; aliasy certifikátů nechá. */
    fun smazZnacky() {
        val ks = keyStore()
        ks.aliases().toList().filter { it.startsWith("eet-instalace-") }.forEach { ks.deleteEntry(it) }
    }

    fun smazAlias(alias: String) {
        val ks = keyStore()
        if (ks.containsAlias(alias)) ks.deleteEntry(alias)
    }

    /** Založí AES klíč pod libovolným [alias] (napodobí značku nebo cizí alias). */
    fun zalozAes(alias: String) {
        val g = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        g.init(
            KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT)
                .setKeySize(256)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build(),
        )
        g.generateKey()
    }
}
