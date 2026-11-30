package com.islamic.sangi.logic

/**
 * Constant tables of the HTML smart search (SX, js/09-quran.js lines 15295-15378).
 * Generated from the HTML by a script: never hand-edit, regenerate. Text is written as \u escapes.
 */
object SxData {
    /** NW: Bengali number words used by the query parser (source order kept). */
    val NW: Map<String, Int> = linkedMapOf(
        "\u098F\u0995" to 1,
        "\u09A6\u09C1\u0987" to 2,
        "\u09A4\u09BF\u09A8" to 3,
        "\u099A\u09BE\u09B0" to 4,
        "\u09AA\u09BE\u0981\u099A" to 5,
        "\u099B\u09AF\u09BC" to 6,
        "\u09B8\u09BE\u09A4" to 7,
        "\u0986\u099F" to 8,
        "\u09A8\u09AF\u09BC" to 9,
        "\u09A6\u09B6" to 10,
        "\u098F\u0997\u09BE\u09B0\u09CB" to 11,
        "\u09AC\u09BE\u09B0\u09CB" to 12,
        "\u09A4\u09C7\u09B0\u09CB" to 13,
        "\u099A\u09CC\u09A6\u09CD\u09A6" to 14,
        "\u09AA\u09A8\u09C7\u09B0\u09CB" to 15,
        "\u09B7\u09CB\u09B2" to 16,
        "\u09B8\u09A4\u09C7\u09B0\u09CB" to 17,
        "\u0986\u09A0\u09BE\u09B0\u09CB" to 18,
        "\u0989\u09A8\u09BF\u09B6" to 19,
        "\u09AC\u09BF\u09B6" to 20,
        "\u09A4\u09CD\u09B0\u09BF\u09B6" to 30,
        "\u09AA\u09CD\u09B0\u09A5\u09AE" to 1,
        "\u09A6\u09CD\u09AC\u09BF\u09A4\u09C0\u09AF\u09BC" to 2,
        "\u09A4\u09C3\u09A4\u09C0\u09AF\u09BC" to 3,
        "\u099A\u09A4\u09C1\u09B0\u09CD\u09A5" to 4,
        "\u09AA\u099E\u09CD\u099A\u09AE" to 5,
    )

    /** JN: the 30 Juz names (index 0 = Juz 1). */
    val JN: List<String> = listOf(
        "\u0986\u09B2\u09BF\u09AB \u09B2\u09BE\u09AE \u09AE\u09BF\u09AE",
        "\u09B8\u09BE\u0987\u09AF\u09BC\u09BE\u0995\u09C1\u09B2",
        "\u09A4\u09BF\u09B2\u0995\u09BE\u09B0 \u09B0\u09C1\u09B8\u09C1\u09B2",
        "\u09B2\u09BE\u09A8 \u09A4\u09BE\u09A8\u09BE\u09B2\u09C1",
        "\u0993\u09AF\u09BC\u09BE\u09B2 \u09AE\u09C1\u09B9\u09B8\u09BE\u09A8\u09BE\u09A4",
        "\u09B2\u09BE \u0987\u0989\u09B9\u09BF\u09AC\u09CD\u09AC\u09C1\u09B2\u09CD\u09B2\u09BE\u09B9",
        "\u0993\u09AF\u09BC\u09BE \u0987\u09AF\u09BE \u09B8\u09BE\u09AE\u09BF\u0989",
        "\u0993\u09AF\u09BC\u09BE \u09B2\u09BE\u0993 \u0986\u09A8\u09CD\u09A8\u09BE\u09A8\u09BE",
        "\u0995\u09BE\u09B2\u09BE\u09B2 \u09AE\u09BE\u09B2\u09BE\u0989",
        "\u0993\u09AF\u09BC\u09BE \u0986\u09B2\u09BE\u09AE\u09C1",
        "\u0987\u09AF\u09BC\u09BE\u09A4\u09BE\u09AF\u09BF\u09B0\u09C1\u09A8",
        "\u0993\u09AF\u09BC\u09BE \u09AE\u09BE \u09AE\u09BF\u09A8 \u09A6\u09BE\u09AC\u09CD\u09AC\u09BE\u09B9",
        "\u0993\u09AF\u09BC\u09BE \u09AE\u09BE \u0989\u09AC\u09BE\u09B0\u09B0\u09BF\u0989",
        "\u09B0\u09C1\u09AC\u09BE\u09AE\u09BE",
        "\u09B8\u09C1\u09AC\u09B9\u09BE\u09A8\u09BE\u09B2\u09CD\u09B2\u09BE\u09AF\u09BF",
        "\u0995\u09BE\u09B2\u09BE \u0986\u09B2\u09BE\u09AE",
        "\u0987\u0995\u09A4\u09BE\u09B0\u09BE\u09AC\u09BE",
        "\u0995\u09BE\u09A6 \u0986\u09AB\u09B2\u09BE\u09B9\u09BE",
        "\u0993\u09AF\u09BC\u09BE \u0995\u09BE\u09B2\u09BE\u09B2\u09CD\u09B2\u09BE\u09AF\u09BF\u09A8\u09BE",
        "\u0986\u09AE\u09BE\u09A8 \u0996\u09BE\u09B2\u09BE\u0995\u09BE",
        "\u0989\u09A4\u09B2\u09C1 \u09AE\u09BE \u0989\u09B9\u09BF\u09AF\u09BC\u09BE",
        "\u0993\u09AF\u09BC\u09BE \u09AE\u09BE\u09A8 \u0987\u09AF\u09BC\u09BE\u0995\u09A8\u09C1\u09A4",
        "\u0993\u09AF\u09BC\u09BE \u09AE\u09BE \u09B2\u09BF\u09AF\u09BC\u09BE",
        "\u09AB\u09BE \u09AE\u09BE\u09A8 \u0986\u09AF\u09B2\u09BE\u09AE\u09C1",
        "\u0987\u09B2\u09BE\u0987\u09B9\u09BF \u0987\u0989\u09B0\u09BE\u09A6\u09CD\u09A6\u09C1",
        "\u09B9\u09BE-\u09AE\u09C0\u09AE",
        "\u0995\u09BE\u09B2\u09BE \u09AB\u09BE\u09AE\u09BE \u0996\u09BE\u09A4\u09AC\u09C1\u0995\u09C1\u09AE",
        "\u0995\u09BE\u09A6 \u09B8\u09BE\u09AE\u09BF\u0986\u09B2\u09CD\u09B2\u09BE\u09B9\u09C1",
        "\u09A4\u09BE\u09AC\u09BE\u09B0\u09BE\u0995\u09BE\u09B2\u09CD\u09B2\u09BE\u09AF\u09BF",
        "\u0986\u09AE\u09CD\u09AE\u09BE",
    )

    /** SAJ: ayahs of sajdah (surah, ayah). */
    val SAJ: List<Pair<Int, Int>> = listOf(
        7 to 206,
        13 to 15,
        16 to 50,
        17 to 109,
        19 to 58,
        22 to 18,
        25 to 60,
        27 to 26,
        32 to 15,
        38 to 24,
        41 to 38,
        53 to 62,
        84 to 21,
        96 to 19,
    )

    /** FAM: famous ayahs (name, surah, from ayah, to ayah). */
    class Fam(val name: String, val s: Int, val a1: Int, val a2: Int)

    val FAM: List<Fam> = listOf(
        Fam("\u0986\u09AF\u09BC\u09BE\u09A4\u09C1\u09B2 \u0995\u09C1\u09B0\u09B8\u09BF", 2, 255, 255),
        Fam("\u0995\u09C1\u09B0\u09B8\u09BF", 2, 255, 255),
        Fam("\u0986\u09AE\u09BE\u09A8\u09BE\u09B0 \u09B0\u09BE\u09B8\u09C2\u09B2", 2, 285, 286),
        Fam("\u0986\u09AF\u09BC\u09BE\u09A4\u09C1\u09A8 \u09A8\u09C2\u09B0", 24, 35, 35),
        Fam("\u09A8\u09C2\u09B0\u09C7\u09B0 \u0986\u09AF\u09BC\u09BE\u09A4", 24, 35, 35),
        Fam("\u09AC\u09BF\u09B8\u09AE\u09BF\u09B2\u09CD\u09B2\u09BE\u09B9", 1, 1, 1),
    )

    /** AM: Arabic letter to sound key (skAr). */
    val AM: Map<Char, Char> = mapOf(
        '\u0628' to 'b',
        '\u062A' to 't',
        '\u0637' to 't',
        '\u062B' to 't',
        '\u062C' to 'j',
        '\u062D' to 'h',
        '\u0647' to 'h',
        '\u0629' to 'h',
        '\u062E' to 'k',
        '\u062F' to 'd',
        '\u0630' to 'd',
        '\u0636' to 'd',
        '\u0631' to 'r',
        '\u0632' to 'z',
        '\u0638' to 'z',
        '\u0633' to 's',
        '\u0634' to 's',
        '\u0635' to 's',
        '\u0641' to 'f',
        '\u0642' to 'k',
        '\u0643' to 'k',
        '\u0644' to 'l',
        '\u0645' to 'm',
        '\u0646' to 'n',
        '\u063A' to 'g',
    )

    /** BM: Bengali letter to sound key (skBn). */
    val BM: Map<Char, Char> = mapOf(
        '\u0995' to 'k',
        '\u0996' to 'k',
        '\u0997' to 'g',
        '\u0998' to 'g',
        '\u0999' to 'n',
        '\u099A' to 'j',
        '\u099B' to 's',
        '\u099C' to 'j',
        '\u099D' to 'j',
        '\u099E' to 'n',
        '\u099F' to 't',
        '\u09A0' to 't',
        '\u09A1' to 'd',
        '\u09A2' to 'd',
        '\u09A3' to 'n',
        '\u09A4' to 't',
        '\u09A5' to 't',
        '\u09A6' to 'd',
        '\u09A7' to 'd',
        '\u09A8' to 'n',
        '\u09AA' to 'b',
        '\u09AB' to 'f',
        '\u09AC' to 'b',
        '\u09AD' to 'b',
        '\u09AE' to 'm',
        '\u09B0' to 'r',
        '\u09B2' to 'l',
        '\u09B6' to 's',
        '\u09B7' to 's',
        '\u09B8' to 's',
        '\u09B9' to 'h',
        '\u09CE' to 't',
    )

    /** LM: Latin letter to sound key (skLat). */
    val LM: Map<Char, Char> = mapOf(
        'b' to 'b',
        'p' to 'b',
        't' to 't',
        's' to 's',
        'j' to 'j',
        'h' to 'h',
        'd' to 'd',
        'z' to 'z',
        'r' to 'r',
        'f' to 'f',
        'v' to 'f',
        'k' to 'k',
        'q' to 'k',
        'c' to 'k',
        'l' to 'l',
        'm' to 'm',
        'n' to 'n',
        'g' to 'g',
    )
}
