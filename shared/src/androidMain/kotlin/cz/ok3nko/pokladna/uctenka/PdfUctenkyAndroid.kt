package cz.ok3nko.pokladna.uctenka

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.uctenka.MeridloTextu
import cz.ok3nko.pokladna.core.uctenka.Rozvrzeni
import cz.ok3nko.pokladna.core.uctenka.StylRadku
import cz.ok3nko.pokladna.core.uctenka.TextyUctenky
import cz.ok3nko.pokladna.core.uctenka.Uctenka
import cz.ok3nko.pokladna.printing.LogoPixely
import cz.ok3nko.pokladna.printing.PrvekVystupu
import cz.ok3nko.pokladna.printing.StranaVystupu
import cz.ok3nko.pokladna.printing.tucny
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlin.coroutines.cancellation.CancellationException

/**
 * PDF účtenky na Androidu (`PdfDocument`, docs/34 kap. 8): proužek 80 mm = 227 b, výška změřená předem, jedna
 * stránka. Soubory v [adresar] (`cacheDir/uctenky`), který zpřístupňuje FileKitFileProvider
 * (`res/xml/filekit_file_paths.xml`). `PdfDocument` metadata dokumentu neumí: PLAYGROUND je poznat z názvu souboru
 * (`uctenka-test-…`) a z upozornění v obsahu.
 */
class PdfUctenkyAndroid(private val adresar: File, private val ted: () -> Long = ::aktualniCas) : PdfUctenky {
    companion object {
        /** Adresář `uctenky` v cache aplikace. */
        fun pro(kontext: Context): PdfUctenkyAndroid =
            PdfUctenkyAndroid(File(kontext.applicationContext.cacheDir, NazvyPdf.ADRESAR))

        private fun aktualniCas(): Long = System.currentTimeMillis() / MS_NA_S

        private const val MS_NA_S = 1000L

        /** Jeden zámek na proces: chrání i při více instancích (DI `factory`, přímé volání [pro]). */
        private val zapisMutex = Mutex()
    }

    private fun paint(styl: StylRadku) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        typeface = if (styl.tucny) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        textSize = RozmeryPdf.pismo(styl)
    }

    override suspend fun vytvor(
        u: Uctenka,
        poradCis: String,
        prostredi: EetEnvironment,
        jeKopie: Boolean,
        poradi: Int?,
        texty: TextyUctenky,
    ): VysledekPdf = withContext(Dispatchers.IO) {
        val nazev = NazvyPdf.nazev(poradCis, prostredi, jeKopie, poradi)
        if (nazev == null) {
            VysledekPdf.Chyba("NeplatnyNazev")
        } else {
            // dvě souběžná volání se stejným názvem by zapisovala do stejného `<název>.tmp` (název musí odpovídat
            // vzoru úklidu, proto bez náhodné přípony); zápisy serializuje zámek společný pro proces
            zapisMutex.withLock { zapis(u, nazev) }
        }
    }

    private fun zapis(u: Uctenka, nazev: String): VysledekPdf = try {
        uklid()
        val paints = StylRadku.entries.associateWith(::paint)
        val meridlo = MeridloTextu { t, s -> pismoPro(paints, s).measureText(t) }
        val radky = Rozvrzeni.rozvrhni(u, RozmeryPdf.SIRKA_OBSAHU.toFloat(), meridlo)
        val strana = RozmeryPdf.sestav(radky) { t, s -> pismoPro(paints, s).measureText(t) }
        if (strana.vyska > RozmeryPdf.MAX_VYSKA) {
            VysledekPdf.PrilisDlouha
        } else {
            adresar.mkdirs()
            VysledekPdf.Ok(zapisStranu(strana, paints, nazev).path)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: IOException) {
        VysledekPdf.Chyba(e::class.simpleName ?: "IOException")
    } catch (@Suppress("TooGenericExceptionCaught") e: RuntimeException) {
        // záměrně obecně: chyba kreslení nesmí shodit aplikaci, do výsledku jen typ (ne zpráva s údaji)
        VysledekPdf.Chyba(e::class.simpleName ?: "RuntimeException")
    }

    private fun pismoPro(paints: Map<StylRadku, Paint>, styl: StylRadku): Paint = checkNotNull(paints[styl])

    private fun zapisStranu(strana: StranaVystupu, paints: Map<StylRadku, Paint>, nazev: String): File {
        val dokument = PdfDocument()
        val tmp = File(adresar, "$nazev.tmp")
        val cil = File(adresar, nazev)
        try {
            val info = PdfDocument.PageInfo.Builder(RozmeryPdf.SIRKA, strana.vyska, 1).create()
            val stranka = dokument.startPage(info)
            try {
                kresli(stranka.canvas, strana, paints)
            } finally {
                dokument.finishPage(stranka)
            }
            FileOutputStream(tmp).use { dokument.writeTo(it) }
            Files.move(tmp.toPath(), cil.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } finally {
            zavri(dokument)
            tmp.delete()
        }
        return cil
    }

    private fun kresli(canvas: Canvas, strana: StranaVystupu, paints: Map<StylRadku, Paint>) {
        val cara = Paint().apply {
            color = Color.BLACK
            strokeWidth = RozmeryPdf.SIRKA_CARY
        }
        for (p in strana.prvky) {
            when (p) {
                is PrvekVystupu.Text -> {
                    val paint = pismoPro(paints, p.styl)
                    canvas.drawText(p.text, p.x, p.y - paint.fontMetrics.ascent, paint)
                }

                is PrvekVystupu.Cara -> {
                    val posun = if (p.dvojita) 1f else 0f
                    val od = RozmeryPdf.OKRAJ.toFloat()
                    val do1 = (RozmeryPdf.SIRKA - RozmeryPdf.OKRAJ).toFloat()
                    canvas.drawLine(od, p.y - posun, do1, p.y - posun, cara)
                    if (p.dvojita) canvas.drawLine(od, p.y + posun, do1, p.y + posun, cara)
                }

                is PrvekVystupu.Obrazek -> kresliLogo(canvas, p)
            }
        }
    }

    /** Logo jako bitmapa bez filtrace (ostré okraje bodů), na střed; velikost = body loga × 72/203 b. */
    private fun kresliLogo(canvas: Canvas, p: PrvekVystupu.Obrazek) {
        val logo = p.logo
        val bitmapa = Bitmap.createBitmap(LogoPixely.argb(logo), logo.sirka, logo.vyska, Bitmap.Config.ARGB_8888)
        try {
            val bezFiltrace = Paint().apply {
                isAntiAlias = false
                isFilterBitmap = false
                isDither = false
            }
            canvas.drawBitmap(bitmapa, null, RectF(p.x, p.y, p.x + p.sirka, p.y + p.vyska), bezFiltrace)
        } finally {
            bitmapa.recycle()
        }
    }

    /** Zavření dokumentu ve `finally` nesmí překrýt původní výjimku. */
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    private fun zavri(dokument: PdfDocument) {
        try {
            dokument.close()
        } catch (e: RuntimeException) {
            // best-effort: dokument je zahozený, původní výjimka (nebo úspěch) má přednost
        }
    }

    /** Smaže účtenky a rozepsané soubory starší 24 h (vzor exportu logu). Best-effort. */
    override fun uklid() {
        val soubory = adresar.listFiles() ?: return
        val hranice = (ted() - NazvyPdf.MAX_STARI_S) * MS_NA_S
        for (f in soubory) {
            val nase = f.isFile && (NazvyPdf.jeNazevUctenky(f.name) || NazvyPdf.jeRozepsany(f.name))
            if (nase && f.lastModified() < hranice) f.delete()
        }
    }
}
