package cz.ok3nko.pokladna.nastaveni.uctenka.logo

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import cz.ok3nko.pokladna.core.uctenka.PrevodLoga
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer

/**
 * Android dekodér loga přes `ImageDecoder` (API 28+, minSdk 31; docs/51 kap. 7.2). Rozměry z hlavičky se ověří dřív,
 * než se alokuje první bod; dekóduje se softwarově, s nízkou pamětí a zmenšením na nejvýš ~2048 bodů delší strany;
 * pak se zmenší do rámečku loga a převede na jas (průhlednost na bílé). EXIF orientaci použije `ImageDecoder` sám
 * (výsledné rozměry jsou už po otočení). Vstup je jen ověřený PNG nebo JPEG z [BezpecnyDekoder].
 */
class DekoderObrazkuAndroid : PlatformniDekoder {
    override val podporovano: Boolean = true

    override suspend fun dekoduj(bajty: ByteArray, format: FormatObrazku): VysledekDekodovani =
        withContext(Dispatchers.IO) { dekodujBlokujici(bajty) }

    private fun dekodujBlokujici(bajty: ByteArray): VysledekDekodovani {
        val zdroj = ImageDecoder.createSource(ByteBuffer.wrap(bajty))
        val nacteny = ImageDecoder.decodeBitmap(zdroj) { dekoder, info, _ ->
            val sirka = info.size.width
            val vyska = info.size.height
            if (!MezeRozmeru.vyhovuje(sirka, vyska)) throw PrilisVelkeRozmeryVyjimka()
            dekoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            dekoder.memorySizePolicy = ImageDecoder.MEMORY_POLICY_LOW_RAM
            dekoder.setTargetSampleSize(vzorek(maxOf(sirka, vyska)))
        }
        var zmenseny: Bitmap? = null
        try {
            val (cilSirka, cilVyska) = PrevodLoga.cilovaVelikost(nacteny.width, nacteny.height)
            zmenseny = zmensiPoKrocich(nacteny, cilSirka, cilVyska)
            return VysledekDekodovani.Ok(cilSirka, cilVyska, jasZBitmapy(zmenseny))
        } finally {
            if (zmenseny != null && zmenseny !== nacteny) zmenseny.recycle()
            nacteny.recycle()
        }
    }

    /**
     * Zmenšení po krocích nejvýš 2× (bilineární filtr jinak z větších poměrů vynechává body a drobná kresba mizí);
     * mezikroky se hned uvolňují, [zdroj] ne (patří volajícímu). Poslední krok dá přesně cílovou velikost.
     */
    private fun zmensiPoKrocich(zdroj: Bitmap, cilSirka: Int, cilVyska: Int): Bitmap {
        var aktualni = zdroj
        while (aktualni.width > 2 * cilSirka || aktualni.height > 2 * cilVyska) {
            val dalsi = Bitmap.createScaledBitmap(
                aktualni,
                maxOf(cilSirka, aktualni.width / 2),
                maxOf(cilVyska, aktualni.height / 2),
                true,
            )
            if (aktualni !== zdroj) aktualni.recycle()
            aktualni = dalsi
        }
        val vysledek = Bitmap.createScaledBitmap(aktualni, cilSirka, cilVyska, true)
        if (aktualni !== zdroj && aktualni !== vysledek) aktualni.recycle()
        return vysledek
    }

    internal companion object {
        const val MAX_PRVNI_KROK = 2048

        /** Nejmenší mocnina dvou, po jejímž vydělení je delší strana nejvýš [MAX_PRVNI_KROK]. */
        fun vzorek(delsiStrana: Int): Int {
            var v = 1
            while (delsiStrana / v > MAX_PRVNI_KROK) v *= 2
            return v
        }

        private const val BAJT = 0xFF
        private const val ZDROJ_R = 2126
        private const val ZDROJ_G = 7152
        private const val ZDROJ_B = 722
        private const val DELITEL = 10_000

        /** Jas Rec. 709 (0–255) nad bílým pozadím; [Bitmap.getPixels] vrací neassociované sRGB. */
        fun jasZBitmapy(bitmapa: Bitmap): ByteArray {
            val sirka = bitmapa.width
            val vyska = bitmapa.height
            val pixely = IntArray(sirka * vyska)
            bitmapa.getPixels(pixely, 0, sirka, 0, 0, sirka, vyska)
            return ByteArray(pixely.size) { jasBodu(pixely[it]).toByte() }
        }

        fun jasBodu(argb: Int): Int {
            val a = (argb ushr 24) and BAJT
            val r = naBilou((argb shr 16) and BAJT, a)
            val g = naBilou((argb shr 8) and BAJT, a)
            val b = naBilou(argb and BAJT, a)
            return (ZDROJ_R * r + ZDROJ_G * g + ZDROJ_B * b + DELITEL / 2) / DELITEL
        }

        private fun naBilou(slozka: Int, alfa: Int): Int = (slozka * alfa + BAJT * (BAJT - alfa) + BAJT / 2) / BAJT
    }
}
