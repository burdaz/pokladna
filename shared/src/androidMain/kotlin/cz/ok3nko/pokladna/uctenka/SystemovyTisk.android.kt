package cz.ok3nko.pokladna.uctenka

import android.content.Context
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import cz.ok3nko.pokladna.cas.najdiActivity
import java.io.FileOutputStream
import java.io.IOException

@Composable
internal actual fun rememberSystemovyTisk(): SystemovyTisk? {
    val kontext = LocalContext.current
    return remember(kontext) { SystemovyTisk { predejSystemu(kontext, it) } }
}

/**
 * `PrintManager.print` z Activity (z jiného kontextu systém tisk odmítne). Bez FileProvideru a bez oprávnění: systém
 * dostane jen bajty PDF přes deskriptor v [AdapterPdfUctenky]. Výjimka systému = `false` (do logu nic, název úlohy
 * nese číslo dokladu).
 */
private fun predejSystemu(kontext: Context, pdf: PdfKTisku): Boolean {
    val activity = kontext.najdiActivity() ?: return false
    val spravce = activity.getSystemService(PrintManager::class.java) ?: return false
    return try {
        spravce.print(pdf.nazev, AdapterPdfUctenky(pdf.data, pdf.nazev + NazvyPdf.PRIPONA), null)
        true
    } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") _: RuntimeException) {
        // IllegalStateException (Activity končí), IllegalArgumentException a chyby služby tisku
        false
    }
}

/**
 * Hotové jednostránkové PDF účtenky pro tiskovou službu (docs/47 kap. 5.4). Rozvržení dělá PDF samo, změna atributů
 * (papír, orientace) obsah nemění. Volá se na hlavním vlákně; zápis pár desítek kB do deskriptoru je krátký.
 */
internal class AdapterPdfUctenky(private val data: ByteArray, private val nazevSouboru: String) :
    PrintDocumentAdapter() {
    override fun onLayout(
        oldAttributes: PrintAttributes?,
        newAttributes: PrintAttributes,
        cancellationSignal: CancellationSignal?,
        callback: LayoutResultCallback,
        extras: Bundle?,
    ) {
        if (cancellationSignal?.isCanceled == true) {
            callback.onLayoutCancelled()
            return
        }
        val info = PrintDocumentInfo.Builder(nazevSouboru)
            .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
            .setPageCount(1)
            .build()
        // obsah na atributech nezávisí: přepsat ho stačí jen při prvním rozvržení
        callback.onLayoutFinished(info, oldAttributes == null)
    }

    override fun onWrite(
        pages: Array<out PageRange>?,
        destination: ParcelFileDescriptor,
        cancellationSignal: CancellationSignal?,
        callback: WriteResultCallback,
    ) {
        if (cancellationSignal?.isCanceled == true) {
            callback.onWriteCancelled()
            return
        }
        try {
            // deskriptor patří systému: proud z `FileDescriptor` ho nezavře (není jeho vlastník), zavře ho systém
            val vystup = FileOutputStream(destination.fileDescriptor)
            vystup.write(data)
            vystup.flush()
            callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
        } catch (@Suppress("SwallowedException") _: IOException) {
            callback.onWriteFailed(null)
        }
    }
}
