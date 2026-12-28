// SPDX-License-Identifier: GPL-3.0-only
// Adapted from tecix/HeliBoard-Telex (GPL-3.0), powered by VietTelex (MIT, Copyright (c) 2026 Phil Trinh).
package helium314.keyboard.viettelex

import android.content.Context
import com.viettelex.keyboard.AdjacentKeyFixer
import com.viettelex.keyboard.KeyboardData
import com.viettelex.keyboard.ReEdit
import com.viettelex.keyboard.VNSuggest
import helium314.keyboard.event.Event
import helium314.keyboard.latin.RichInputConnection
import helium314.keyboard.latin.SuggestedWords.SuggestedWordInfo
import helium314.keyboard.latin.WordComposer
import helium314.keyboard.latin.dictionary.Dictionary
import helium314.keyboard.latin.inputlogic.SpaceState
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.settings.SettingsValues
import helium314.keyboard.latin.utils.InputTypeUtils
import java.util.Locale

/**
 * Single integration surface between FrostKeys and Vietnamese Telex so upstream core files
 * only carry minimal, guarded one-line hook calls. All non-Vietnamese languages bypass cleanly.
 */
object VietTelexHooks {
    const val COMBINING_SPEC = "viet_telex"

    // ---- LatinIME ----

    /** Called from LatinIME.onCreate: lexicon asset access and preference snapshot. */
    @JvmStatic
    fun onCreate(context: Context) {
        val assets = context.applicationContext.assets
        KeyboardData.install { name -> runCatching { assets.open(name) }.getOrNull() }
        VietTelexSettings.install(context)
    }

    // ---- InputLogic ----

    /** Vietnamese subtypes without explicit combining rules default to Telex, keyed strictly off the target subtype locale. */
    @JvmStatic
    fun combiningSpecForLocale(combiningSpec: String?, locale: Locale?): String? =
        if (combiningSpec.isNullOrEmpty() && locale?.language == "vi") COMBINING_SPEC
        else combiningSpec

    /** @see combiningSpecForLocale */
    @JvmStatic
    fun combiningSpecFor(combiningSpec: String?, settingsValues: SettingsValues?): String? =
        combiningSpecForLocale(combiningSpec, settingsValues?.mLocale)

    private fun isBypassedField(settingsValues: SettingsValues?): Boolean {
        if (settingsValues != null && settingsValues.mLocale.language != "vi") return true
        val attrs = settingsValues?.mInputAttributes ?: return false
        return attrs.mIsPasswordField || attrs.isTypeNull() || InputTypeUtils.isUriOrEmailType(attrs.mInputType)
    }

    const val ACTION_NONE = 0
    const val ACTION_UNLEARN_AND_RESET = 1
    const val ACTION_COMMIT_TYPED = 2
    const val ACTION_RESET = 3

    /**
     * Runs at the start of InputLogic.onCodeInput (inside the batch edit).
     * Only active when [wordComposer] has a [VietTelexCombiner] and the field is not password/email/URI.
     */
    @JvmStatic
    fun beforeCodeInput(
        wordComposer: WordComposer, connection: RichInputConnection, spaceState: Int,
        settingsValues: SettingsValues, event: Event
    ): Int {
        if (!wordComposer.hasVietTelexCombiner() || isBypassedField(settingsValues)) return ACTION_NONE
        if (SpaceState.PHANTOM == spaceState && wordComposer.isComposingWord
            && !event.isFunctionalKeyEvent && event.codePoint >= 0
            && !settingsValues.isWordSeparator(event.codePoint)
        ) {
            return if (wordComposer.isCursorFrontOrMiddleOfComposingWord) ACTION_UNLEARN_AND_RESET
            else ACTION_COMMIT_TYPED
        }
        // A letter typed at the front or middle of the composing word (e.g., after the app
        // emptied the field via search box "X" or cursor tap): reset before the combiner sees it.
        if (wordComposer.isComposingWord && wordComposer.isCursorFrontOrMiddleOfComposingWord
            && !event.isFunctionalKeyEvent && event.codePoint > 0
            && !settingsValues.isWordSeparator(event.codePoint)
        ) {
            return if (wordComposer.isCursorInFrontOfComposingWord) ACTION_RESET else ACTION_UNLEARN_AND_RESET
        }
        if (!wordComposer.isComposingWord && (VietTelexSettings.current?.reEditWords ?: VietTelexSettings.DEFAULT)
            && !event.isFunctionalKeyEvent && event.codePoint > 0 && event.codePoint < 128
            && !connection.hasSelection()
        ) {
            val ch = event.codePoint.toChar()
            if (!ReEdit.isTransformKey(ch, false)) return ACTION_NONE
            val before = connection.getTextBeforeCursor(64, 0) ?: return ACTION_NONE
            val after = connection.getTextAfterCursor(2, 0)
            if (!ReEdit.atWordEnd(after?.toString() ?: "")) return ACTION_NONE
            val trailing = ReEdit.trailingWord(before.toString()) ?: return ACTION_NONE
            val vt = wordComposer.vietTelexCombiner ?: return ACTION_NONE
            if (vt.canSeedAndTransform(trailing, ch)) {
                connection.deleteTextBeforeCursor(trailing.length)
                wordComposer.reset()
                if (vt.seedForTransform(trailing)) wordComposer.syncVietTelexState(true, true)
            }
        }
        return ACTION_NONE
    }

    /**
     * After a backspace when suggestions are not looked up: re-open the word that was just
     * committed so tones can be adjusted.
     */
    @JvmStatic
    fun reopenAfterDelete(wordComposer: WordComposer, connection: RichInputConnection): String? {
        if (!wordComposer.hasVietTelexCombiner()
            || isBypassedField(Settings.getValues())
            || !(VietTelexSettings.current?.reEditWords ?: VietTelexSettings.DEFAULT)
            || connection.hasSelection()
        ) return null
        val before = connection.getTextBeforeCursor(64, 0) ?: return null
        val vt = wordComposer.vietTelexCombiner ?: return null
        if (!vt.engine.canReopenLastCommit) return null
        val reopened = vt.engine.reopenLastCommit()
        if (reopened == null || !before.toString().endsWith(reopened)) {
            vt.engine.reset()
            return null
        }
        wordComposer.syncVietTelexState(true, true)
        connection.deleteTextBeforeCursor(reopened.length)
        return reopened
    }

    /** Applies auto-restore etc. to the composing word right before it is committed at a boundary. */
    @JvmStatic
    fun finishBoundary(wordComposer: WordComposer) {
        val vt = wordComposer.vietTelexCombiner ?: return
        if (!wordComposer.isComposingWord || wordComposer.isBatchMode) return
        vt.commitBoundary()
        wordComposer.syncVietTelexState(true, false)
        wordComposer.setAutoCorrection(null)
    }

    /** A separator was committed; may apply a retroactive English correction to previous words. */
    @JvmStatic
    fun noteBoundaryCharacter(wordComposer: WordComposer, codePoint: Int, connection: RichInputConnection) {
        if (codePoint < 0 || codePoint > 0xFFFF || isBypassedField(Settings.getValues())) return
        wordComposer.vietTelexCombiner?.noteBoundaryCharacter(codePoint.toChar(), connection)
    }

    /** Input restarted or cursor moved: forget cross-word context. */
    @JvmStatic
    fun resetContext(wordComposer: WordComposer) {
        val vt = wordComposer.vietTelexCombiner ?: return
        vt.resetContext()
        wordComposer.syncVietTelexState(false, false)
    }

    // ---- Suggest ----

    /** Adds Vietnamese completions and slip corrections to [suggestionsContainer], aligned to tone style. */
    @JvmStatic
    fun addSuggestions(
        wordComposer: WordComposer, typedWordString: String,
        suggestionsContainer: ArrayList<SuggestedWordInfo>, currentLocale: Locale
    ) {
        if (!wordComposer.isComposingWord) return
        if (currentLocale.language != "vi" || !wordComposer.hasVietTelexCombiner()) return
        val raw = wordComposer.vietTelexRawKeystrokes ?: typedWordString
        if (raw.isEmpty() || typedWordString.isEmpty()) return

        val modernTone = VietTelexSettings.current?.modernTone ?: VietTelexSettings.DEFAULT
        // vnlexicon.bin stores open oa/oe/uy in Traditional style (hòa, thủy), so normalize query first.
        val queryForLexicon = VietToneStyle.toTraditional(typedWordString)
        val pool = VNSuggest.matches(queryForLexicon, poolLimit = 24, excluding = queryForLexicon.lowercase())
        val autoFixAdjacent = VietTelexSettings.current?.autoFixAdjacent ?: VietTelexSettings.DEFAULT
        val fix = if (autoFixAdjacent && pool.isEmpty() && raw.length >= 2) {
            AdjacentKeyFixer.lexiconCorrection(raw, { VietTelexCombiner.composeTrial(it) }, false)
        } else null
        val slip = if (autoFixAdjacent && fix == null && raw.length >= 2) {
            AdjacentKeyFixer.lexiconToneSlip(raw, { VietTelexCombiner.composeTrial(it) }, false)
        } else null

        // Align existing dictionary candidates (`main_vi.dict`) with the active tone style too.
        for (i in suggestionsContainer.indices) {
            val orig = suggestionsContainer[i]
            val styled = VietToneStyle.apply(orig.mWord, modernTone)
            if (styled != orig.mWord) {
                suggestionsContainer[i] = SuggestedWordInfo(
                    styled, orig.mPrevWordsContext, orig.mScore, orig.mKindAndFlags,
                    orig.mSourceDict, orig.mIndexOfTouchPointOfSecondWord, orig.mAutoCommitFirstWordConfidence
                )
            }
        }

        // Follow the case of what is being typed: "Viê" → "Việt", "VIÊ" → "VIỆT".
        val capitalizeFirst = typedWordString.firstOrNull()?.isUpperCase() == true
        val allCaps = typedWordString.codePointCount(0, typedWordString.length) > 1
            && typedWordString.any { it.isLetter() } && typedWordString.none { it.isLowerCase() }
        fun applyCase(word: String): String = when {
            word.isEmpty() -> word
            allCaps -> word.uppercase(currentLocale)
            capitalizeFirst -> word.replaceFirstChar { it.uppercase() }
            else -> word
        }
        fun info(word: String, score: Int) = SuggestedWordInfo(
            word, "", score, SuggestedWordInfo.KIND_CORRECTION, Dictionary.DICTIONARY_USER_TYPED,
            SuggestedWordInfo.NOT_AN_INDEX, SuggestedWordInfo.NOT_A_CONFIDENCE
        )

        val typedLower = typedWordString.lowercase()
        val placed = HashSet<String>()
        var insertPos = 0
        fun place(word: String, score: Int): Boolean {
            val formatted = applyCase(VietToneStyle.apply(word, modernTone))
            val lower = formatted.lowercase()
            if (lower == typedLower || !placed.add(lower)) return false
            suggestionsContainer.removeAll { it.mWord.lowercase() == lower }
            suggestionsContainer.add(insertPos++, info(formatted, score))
            return true
        }

        if (fix != null) place(fix, SuggestedWordInfo.MAX_SCORE - 1)

        var score = SuggestedWordInfo.MAX_SCORE - 10
        for (candidate in pool.take(5)) {
            if (place(candidate.word, score)) score--
        }

        if (slip != null) place(slip, score)
    }

    /** True when [word] contains Vietnamese-specific letters or non-ASCII diacritics. */
    @JvmStatic
    fun hasVietnameseDiacritics(word: String): Boolean = word.any { ch ->
        ch == 'đ' || ch == 'Đ' || ch.code > 0x7F
    }
}
