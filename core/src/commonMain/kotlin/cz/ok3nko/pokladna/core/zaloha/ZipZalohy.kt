package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.pokladna.core.db.NazevSouboru

// Platformní primitiva ZIP kontejneru zálohy (docs/53 kap. 4.2): komprese, CRC-32, SHA-256 a čtení souboru DB.
// Kontejner ([BaleniZipKontejner]) je čistý Kotlin ve `commonMain`; iOS dodá zlib a CommonCrypto, testy na JVM
// `java.util.zip` a `MessageDigest`.

/** Raw DEFLATE (bez hlavičky zlib, `windowBits` −15) a CRC-32 podle ZIP. */
internal interface KompreseZip {
    /** Kompresní proud s úrovní [uroven] (0–9). */
    fun deflator(uroven: Int): ProudKomprese

    /** Dekompresní proud. */
    fun inflator(): ProudKomprese

    /** CRC-32 ([crc] = dosavadní hodnota, začíná 0) bajtů `b[od, od + delka)`; výsledek 0..2^32 − 1. */
    fun crc32(crc: Long, b: ByteArray, od: Int, delka: Int): Long
}

/**
 * Jeden proud komprese nebo dekomprese. Stav (iOS: `z_stream` v `nativeHeap`) vlastní proud; [close] ho uvolní a je
 * idempotentní, [zpracuj] po [close] = [IllegalStateException]. Poškozená data = [ZalohaZipException] (`poskozeny`).
 */
internal interface ProudKomprese : AutoCloseable {
    /**
     * Jedno volání knihovny: vstup `vstup[od, od + delka)`, výstup od `vystup[0]` nejvýš `vystup.size` bajtů.
     * [dokoncit] = za tímto vstupem už nic není (deflate: dokončit proud; inflate jen informace pro adaptér).
     * Ukazatele do polí platí jen po dobu volání (iOS: `usePinned` a po návratu vynulované).
     */
    fun zpracuj(vstup: ByteArray, od: Int, delka: Int, vystup: ByteArray, dokoncit: Boolean): Krok
}

/** Výsledek [ProudKomprese.zpracuj]: spotřebované a vyrobené bajty, [konec] = konec proudu DEFLATE. */
internal class Krok(val spotrebovano: Int, val vyrobeno: Int, val konec: Boolean)

/** Proudový SHA-256; [hex] (malá písmena) proud uzavře, další [update] = [IllegalStateException]. */
internal interface ProudovySha256 : AutoCloseable {
    fun update(b: ByteArray, od: Int, delka: Int)

    fun hex(): String
}

/** Proudové čtení souboru v adresáři DB: jen regulární soubor, bez následování odkazu. */
internal interface CteniDbSouboru {
    /**
     * Otevře [n] a předá [blok] funkci, která naplní pole od začátku a vrátí počet bajtů (> 0), na konci souboru −1.
     * Soubor se zavře po návratu z [blok]. Chyby = [cz.ok3nko.pokladna.core.db.ChybaSouboruException].
     */
    fun <T> proudove(n: NazevSouboru, blok: (ctiBlok: (ByteArray) -> Int) -> T): T
}
