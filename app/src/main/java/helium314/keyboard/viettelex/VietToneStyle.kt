// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.viettelex

/**
 * Converts tone placement on open Vietnamese `oa`, `oe`, and `uy` syllables between:
 * - Modern / Kiểu mới (`hoà`, `khoẻ`, `thuý` — Gboard default, tone on 2nd vowel)
 * - Traditional / Kiểu cũ (`hòa`, `khỏe`, `thúy` — `vnlexicon.bin` storage format, tone on 1st vowel)
 *
 * Leaves closed syllables (`toán`, `hoàn`, `khuyết`), `qu` onsets (`quý`, `quỷ`),
 * and 3-vowel clusters (`oay`, `uay`) untouched.
 */
object VietToneStyle {
    private val vowelRows = arrayOf(
        "aáàảãạ", "AÁÀẢÃẠ",
        "eéèẻẽẹ", "EÉÈẺẼẸ",
        "oóòỏõọ", "OÓÒỎÕỌ",
        "uúùủũụ", "UÚÙỦŨỤ",
        "yýỳỷỹỵ", "YÝỲỶỸỴ",
    )

    private val allVietnameseVowels: Set<Char> = (
        "aeiouyAEIOUYàáảãạăằắẳẵặâầấẩẫậèéẻẽẹêềếểễệìíỉĩịòóỏõọôồốổỗộơờớởỡợùúủũụưừứửữựỳýỷỹỵ" +
        "ÀÁẢÃẠĂẰẮẲẴẶÂẦẤẨẪẬÈÉẺẼẸÊỀẾỂỄỆÌÍỈĨỊÒÓỎÕỌÔỒỐỔỖỘƠỜỚỞỠỢÙÚỦŨỤƯỪỨỬỮỰỲÝỶỸỴ"
    ).toSet()

    private data class VowelInfo(val baseLower: Char, val isUpper: Boolean, val tone: Int)

    private val charToInfo: Map<Char, VowelInfo> = buildMap {
        for (row in vowelRows) {
            val baseLower = row[0].lowercaseChar()
            val isUpper = row[0].isUpperCase()
            for (tone in 0..5) {
                put(row[tone], VowelInfo(baseLower, isUpper, tone))
            }
        }
    }

    private fun compose(baseLower: Char, isUpper: Boolean, tone: Int): Char {
        val targetBase = if (isUpper) baseLower.uppercaseChar() else baseLower
        for (row in vowelRows) {
            if (row[0] == targetBase) return row[tone]
        }
        return targetBase
    }

    /** Convert an open `oa`/`oe`/`uy` syllable to the requested tone style (`true` = Modern `hoà`). */
    fun apply(word: String, modernTone: Boolean): String {
        val len = word.length
        if (len < 2) return word
        val c1 = word[len - 2]
        val c2 = word[len - 1]
        val v1 = charToInfo[c1] ?: return word
        val v2 = charToInfo[c2] ?: return word

        val isPair = (v1.baseLower == 'o' && (v2.baseLower == 'a' || v2.baseLower == 'e')) ||
            (v1.baseLower == 'u' && v2.baseLower == 'y')
        if (!isPair) return word

        // Exclude `qu` onset (`quý`, `quỳ`, `quỷ`, `quỹ`, `quỵ`) and 3-vowel clusters (`uoa`, etc.)
        if (len >= 3) {
            val prev = word[len - 3]
            if (v1.baseLower == 'u' && (prev == 'q' || prev == 'Q')) return word
            if (prev in allVietnameseVowels) return word
        }

        val tone = when {
            v1.tone != 0 && v2.tone == 0 -> v1.tone
            v2.tone != 0 && v1.tone == 0 -> v2.tone
            else -> return word
        }

        val newC1 = compose(v1.baseLower, v1.isUpper, if (modernTone) 0 else tone)
        val newC2 = compose(v2.baseLower, v2.isUpper, if (modernTone) tone else 0)
        if (newC1 == c1 && newC2 == c2) return word
        return word.substring(0, len - 2) + newC1 + newC2
    }

    fun toTraditional(word: String): String = apply(word, modernTone = false)
}
