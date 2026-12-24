package cz.ok3nko.pokladna.core.platform

import cz.ok3nko.eet.api.EetEnvironment

/**
 * Zlaté vzorky formátu trezoru v1 (docs/52 Q2 B, docs/32 kap. 3.3): bajty, které zapisovala implementace Androidu
 * před přesunem logiky do `core/commonMain` (`SouborTrezoru.android.kt`, `serializuj`). Součty SHA-256 spočítané
 * nezávisle (`shasum -a 256`) a ověřené proti zmrazené kopii původní implementace (`ReferenceTrezoruV1`, jvmTest).
 * **Vzorky se nemění**: změna bajtů = změna formátu uloženého na zařízeních (nová verze formátu, ne úprava vzorku).
 */
internal object ZlateVzorkyTrezoru {
    /** (rok, Z, poslední, pořadí) v pořadí zápisu do souboru. */
    class Polozka(val rok: Int, val z: Int, val posledni: Long, val poradi: Long)

    class Vzorek(
        val nazev: String,
        val prostredi: EetEnvironment,
        val polozky: List<Polozka>,
        val casFs: Long?,
        val text: String,
    ) {
        val bajty: ByteArray get() = text.encodeToByteArray()
    }

    private const val H = "POKLADNA-TREZOR 1\n"

    private val plne27 = (2026..2028).flatMapIndexed { ri, r ->
        (1..9).map { z ->
            val i = ri * 9 + z
            Polozka(r, z, i * 1000L + z, i.toLong())
        }
    }

    val VSE: List<Vzorek> = listOf(
        Vzorek(
            "prázdný PRODUKCE",
            EetEnvironment.PRODUKCE,
            emptyList(),
            null,
            H + "prostredi=PRODUKCE\n" +
                "sha256=64202b899a3683a6dc7db5c5462f94e9beecbcaec8bdd7cbe51e6a52af773aad\n",
        ),
        Vzorek(
            "prázdný PLAYGROUND",
            EetEnvironment.PLAYGROUND,
            emptyList(),
            null,
            H + "prostredi=PLAYGROUND\n" +
                "sha256=6051c6c0c65062070cd27180ba4078fb1bd7ff970810524e2cecf49a391ffb2a\n",
        ),
        Vzorek(
            "položka a čas",
            EetEnvironment.PRODUKCE,
            listOf(Polozka(2027, 1, 5, 1)),
            1_800_000_000L,
            H + "prostredi=PRODUKCE\nr=2027;1;5;1\nc=1800000000\n" +
                "sha256=1f8f05db54a2f8a6cbad1c69b9a06d174cf534b55b192ae50833bd29f3686b66\n",
        ),
        Vzorek(
            "více položek bez času, pořadí s mezerami, maximum posledního",
            EetEnvironment.PRODUKCE,
            listOf(Polozka(2026, 9, 100, 3), Polozka(2099, 2, 1, 7), Polozka(2027, 3, 9_999_999, 12)),
            null,
            H + "prostredi=PRODUKCE\nr=2026;9;100;3\nr=2099;2;1;7\nr=2027;3;9999999;12\n" +
                "sha256=9c02be2fb059df5f3da7cbfd89d1a5f8457b1b3b7055a26a2d8c4be277ee035b\n",
        ),
        Vzorek(
            "jen čas, dolní mez",
            EetEnvironment.PLAYGROUND,
            emptyList(),
            1_767_222_000L,
            H + "prostredi=PLAYGROUND\nc=1767222000\n" +
                "sha256=cf56836d3ec69d42b94c5abd8892c06638e59a2cd210a4d0fb52f21b4bfc053c\n",
        ),
        Vzorek(
            "strop 27 položek, horní mez času",
            EetEnvironment.PRODUKCE,
            plne27,
            4_102_441_199L,
            H + "prostredi=PRODUKCE\n" +
                plne27.joinToString("") { "r=${it.rok};${it.z};${it.posledni};${it.poradi}\n" } +
                "c=4102441199\n" +
                "sha256=41b4d193de11c299afa5cb07d74fa3a4ea64ebccfc4e0910d6a9c81b50f522e2\n",
        ),
    )

    /**
     * Neplatné obsahy, které původní `rozloz` odmítla (`null`): každý mění jeden prvek platného vzorku. Součet se
     * přepočítá jen tam, kde to název říká (`(součet ok)`), jinak odmítne už součet.
     */
    val NEPLATNE_TELA: List<Pair<String, String>> = listOf(
        "jiná hlavička (součet ok)" to "POKLADNA-TREZOR 2\nprostredi=PRODUKCE\n",
        "jiné prostředí (součet ok)" to H + "prostredi=PLAYGROUND\n",
        "rok mimo rozsah (součet ok)" to H + "prostredi=PRODUKCE\nr=2025;1;5;1\n",
        "rok 2100 (součet ok)" to H + "prostredi=PRODUKCE\nr=2100;1;5;1\n",
        "Z 0 (součet ok)" to H + "prostredi=PRODUKCE\nr=2027;0;5;1\n",
        "Z 10 (součet ok)" to H + "prostredi=PRODUKCE\nr=2027;10;5;1\n",
        "poslední 0 (součet ok)" to H + "prostredi=PRODUKCE\nr=2027;1;0;1\n",
        "poslední 10^7 (součet ok)" to H + "prostredi=PRODUKCE\nr=2027;1;10000000;1\n",
        "pořadí 0 (součet ok)" to H + "prostredi=PRODUKCE\nr=2027;1;5;0\n",
        "úvodní nula (součet ok)" to H + "prostredi=PRODUKCE\nr=2027;01;5;1\n",
        "znaménko (součet ok)" to H + "prostredi=PRODUKCE\nr=2027;+1;5;1\n",
        "mezera (součet ok)" to H + "prostredi=PRODUKCE\nr=2027; 1;5;1\n",
        "pět polí (součet ok)" to H + "prostredi=PRODUKCE\nr=2027;1;5;1;1\n",
        "duplicitní (rok, Z) (součet ok)" to H + "prostredi=PRODUKCE\nr=2027;1;5;1\nr=2027;1;6;2\n",
        "položka za časem (součet ok)" to H + "prostredi=PRODUKCE\nc=1800000000\nr=2027;1;5;1\n",
        "dva časy (součet ok)" to H + "prostredi=PRODUKCE\nc=1800000000\nc=1800000001\n",
        "čas pod mezí (součet ok)" to H + "prostredi=PRODUKCE\nc=1767221999\n",
        "čas na horní mezi (součet ok)" to H + "prostredi=PRODUKCE\nc=4102441200\n",
        "19 číslic (součet ok)" to H + "prostredi=PRODUKCE\nc=1000000000000000000\n",
        "neznámý řádek (součet ok)" to H + "prostredi=PRODUKCE\nx=1\n",
        "prázdný řádek (součet ok)" to H + "prostredi=PRODUKCE\n\n",
        "28 položek (součet ok)" to H + "prostredi=PRODUKCE\n" +
            (1..28).joinToString("") { i -> "r=${2026 + (i - 1) / 9};${(i - 1) % 9 + 1};1;$i\n" },
    )
}
