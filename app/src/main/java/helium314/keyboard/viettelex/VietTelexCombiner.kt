// SPDX-License-Identifier: GPL-3.0-only
// Adapted from tecix/HeliBoard-Telex (GPL-3.0), powered by VietTelex (MIT, Copyright (c) 2026 Phil Trinh).
package helium314.keyboard.viettelex

import android.view.KeyEvent
import com.viettelex.keyboard.Cp
import com.viettelex.keyboard.ReEdit
import com.viettelex.telexcore.TelexAction
import com.viettelex.telexcore.TelexEngine
import helium314.keyboard.event.Combiner
import helium314.keyboard.event.Event
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.RichInputConnection
import helium314.keyboard.latin.common.StringUtils
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.InputTypeUtils
import java.util.ArrayList

/**
 * Vietnamese Telex combiner powered by [TelexEngine] from VietTelex.
 */
class VietTelexCombiner : Combiner {
    val engine = TelexEngine()
    private val committedPrefix = StringBuilder()
    private var pendingSeedWord: String? = null
    private var boundaryCommittedWord: String? = null
    private var isResumedLocked = false
    var cursorAtWordEnd = true

    fun syncSettings(vs: VietTelexSettings.Values? = VietTelexSettings.current) {
        val v = vs ?: VietTelexSettings.Values()
        engine.modernTone = v.modernTone
        engine.simpleTelex = v.simpleTelex
        engine.freeMarking = v.freeMarking
        engine.contextualEnglish = v.contextualEnglish
        engine.retroactiveEnglish = v.contextualEnglish
        engine.liveSpellCheck = v.liveSpellCheck
        engine.eagerEnglishRestore = v.autoRestore
    }

    val isEmpty: Boolean
        get() = engine.isEmpty && committedPrefix.isEmpty() && pendingSeedWord == null && boundaryCommittedWord == null

    val rawKeystrokes: String?
        get() {
            if (!engine.isEmpty) {
                return if (committedPrefix.isEmpty()) engine.rawKeystrokes
                else committedPrefix.toString() + engine.rawKeystrokes
            }
            return pendingSeedWord
        }

    override fun processEvent(previousEvents: ArrayList<Event>?, event: Event): Event {
        val sv = Settings.getValues()
        val vs = VietTelexSettings.current
        syncSettings(vs)

        if (event.keyCode == KeyCode.DELETE) {
            if (!cursorAtWordEnd) return event
            boundaryCommittedWord = null
            pendingSeedWord?.let { w ->
                pendingSeedWord = null
                val dropped = Cp.dropLast(w, 1)
                if (dropped.isNotEmpty()) committedPrefix.append(dropped)
                return Event.createConsumedEvent(event)
            }
            if (!engine.isEmpty) {
                engine.backspace()
                return Event.createConsumedEvent(event)
            }
            if (committedPrefix.isNotEmpty()) {
                val dropped = Cp.dropLast(committedPrefix.toString(), 1)
                committedPrefix.setLength(0)
                committedPrefix.append(dropped)
                if (committedPrefix.isEmpty()) isResumedLocked = false
                return Event.createConsumedEvent(event)
            }
            return event
        }

        // Ignore Shift/CapsLock/NumLock so physical hardware keyboards combine shifted Vietnamese letters cleanly,
        // while still letting Ctrl/Alt/Meta shortcuts pass through untouched.
        val nonShiftMeta = event.metaState and (KeyEvent.META_SHIFT_MASK or KeyEvent.META_CAPS_LOCK_ON or KeyEvent.META_NUM_LOCK_ON).inv()
        val isFunctional = event.codePoint == Event.NOT_A_CODE_POINT || nonShiftMeta != 0
        if (isFunctional || event.isGesture || event.isSuggestionStripPress) {
            return event
        }

        val codePoint = event.codePoint
        if (codePoint < 0) return event

        if (sv != null) {
            if (sv.mLocale.language != "vi"
                || sv.mInputAttributes.mIsPasswordField
                || sv.mInputAttributes.isTypeNull()
                || InputTypeUtils.isUriOrEmailType(sv.mInputAttributes.mInputType)
            ) {
                return event
            }
            val isSeparator = Character.getType(codePoint) == Character.OTHER_SYMBOL.toInt()
                || (Character.getType(codePoint) == Character.UNASSIGNED.toInt() && StringUtils.mightBeEmoji(codePoint))
                || sv.isWordSeparator(codePoint)
            if (isSeparator) {
                return event
            }
            if (!cursorAtWordEnd) {
                return event
            }
            if (isEmpty && !sv.isWordCodePoint(codePoint)) {
                return event
            }
            if (isEmpty && sv.mSpacingAndPunctuations.isWordConnector(codePoint)) {
                if (codePoint <= 0xFFFF) engine.noteBoundaryCharacter(codePoint.toChar())
                return event
            }
        } else {
            if (Character.isWhitespace(codePoint)) return event
        }

        boundaryCommittedWord = null

        if (isResumedLocked) {
            committedPrefix.appendCodePoint(codePoint)
            return Event.createConsumedEvent(event)
        }

        pendingSeedWord?.let { w ->
            pendingSeedWord = null
            if (codePoint in 'a'.code..'z'.code || codePoint in 'A'.code..'Z'.code) {
                val ch = codePoint.toChar()
                if (engine.seed(w)) {
                    val action = engine.feed(ch)
                    if (isReEditKey(ch) && action is TelexAction.Replace && action.backspaces > 0 && engine.composed != w + ch) {
                        return Event.createConsumedEvent(event)
                    }
                    // A plain letter extends the word ("tiê" + n): keep it in the engine so later tone keys apply.
                    if (engine.composed == w + ch) return Event.createConsumedEvent(event)
                    engine.reset()
                } else if (isReEditKey(ch) && replayRawWord(engine, w, ch)) {
                    return Event.createConsumedEvent(event)
                }
            }
            committedPrefix.append(w)
            if (codePoint in 'a'.code..'z'.code || codePoint in 'A'.code..'Z'.code) {
                engine.feed(codePoint.toChar())
            } else {
                if (codePoint <= 0xFFFF) engine.noteBoundaryCharacter(codePoint.toChar())
                committedPrefix.appendCodePoint(codePoint)
            }
            return Event.createConsumedEvent(event)
        }

        if (codePoint in 'a'.code..'z'.code || codePoint in 'A'.code..'Z'.code) {
            engine.feed(codePoint.toChar())
            return Event.createConsumedEvent(event)
        }

        if (!engine.isEmpty) {
            committedPrefix.append(engine.commitText(vs?.autoRestore ?: VietTelexSettings.DEFAULT))
        }
        if (codePoint <= 0xFFFF) {
            engine.noteBoundaryCharacter(codePoint.toChar())
        }
        committedPrefix.appendCodePoint(codePoint)
        return Event.createConsumedEvent(event)
    }

    /**
     * Finalize the current composing word at a word boundary (space, punctuation, enter),
     * applying auto-restore and updating cross-word English context and reopen state.
     */
    fun commitBoundary(): String {
        val sv = Settings.getValues()
        if (sv != null && sv.mLocale.language != "vi") {
            val plain = pendingSeedWord ?: (committedPrefix.toString() + engine.composed)
            committedPrefix.setLength(0)
            pendingSeedWord = null
            boundaryCommittedWord = null
            isResumedLocked = false
            engine.reset()
            return plain
        }
        val vs = VietTelexSettings.current
        syncSettings(vs)
        boundaryCommittedWord?.let { return it }
        pendingSeedWord?.let { w ->
            pendingSeedWord = null
            boundaryCommittedWord = w
            return w
        }
        val autoRestore = vs?.autoRestore ?: VietTelexSettings.DEFAULT
        val tail = if (!engine.isEmpty) engine.commitText(autoRestore) else ""
        val result = if (committedPrefix.isEmpty()) tail else committedPrefix.toString() + tail
        committedPrefix.setLength(0)
        isResumedLocked = false
        boundaryCommittedWord = result
        return result
    }

    /**
     * Notify the engine of a boundary character committed after a word, and apply any
     * retroactive cross-word English correction when contextualEnglish + autoRestore are enabled.
     */
    fun noteBoundaryCharacter(ch: Char, connection: RichInputConnection? = null) {
        val sv = Settings.getValues()
        if (sv != null && sv.mLocale.language != "vi") return
        val vs = VietTelexSettings.current
        syncSettings(vs)
        engine.noteBoundaryCharacter(ch)
        val retro = engine.pendingRetroCorrection
        if (retro != null && !retro.flipBack
            && (vs?.contextualEnglish ?: VietTelexSettings.DEFAULT)
            && (vs?.autoRestore ?: VietTelexSettings.DEFAULT)
            && ch != '\n' && connection != null && !connection.hasSelection()
        ) {
            val before = connection.getTextBeforeCursor(retro.expected.length + 4, 0)?.toString()
            if (before != null && before.endsWith(retro.expected)) {
                engine.takeRetroCorrection()
                connection.deleteTextBeforeCursor(retro.expected.length)
                connection.commitText(retro.insert, 1)
            }
        }
    }

    /**
     * Resume composition on an already-typed [word] (e.g. when backspacing a boundary or touching a word).
     */
    fun resumeWord(word: String) {
        val sv = Settings.getValues()
        if (sv != null && sv.mLocale.language != "vi") return
        val vs = VietTelexSettings.current
        syncSettings(vs)
        committedPrefix.setLength(0)
        pendingSeedWord = null
        boundaryCommittedWord = null
        isResumedLocked = false
        cursorAtWordEnd = true
        if (word.isEmpty()) return

        val reEdit = vs?.reEditWords ?: VietTelexSettings.DEFAULT
        if (!reEdit) {
            if (!engine.isEmpty) engine.commitText(false)
            engine.forgetLastCommit()
            committedPrefix.append(word)
            isResumedLocked = true
            return
        }

        if (engine.canReopenLastCommit) {
            val reopened = engine.reopenLastCommit()
            if (reopened == word) {
                return
            }
            engine.reset()
        }
        pendingSeedWord = word
    }

    /**
     * Test whether [word] at the cursor can be seeded and transformed by [ch] when not currently composing.
     */
    fun canSeedAndTransform(word: String, ch: Char): Boolean {
        val sv = Settings.getValues()
        if (sv != null && sv.mLocale.language != "vi") return false
        val vs = VietTelexSettings.current
        if (!(vs?.reEditWords ?: VietTelexSettings.DEFAULT)) return false
        if (!ReEdit.isTransformKey(ch, false)) return false
        val trial = createTrialEngine(vs)
        if (!trial.seed(word)) return replayRawWord(trial, word, ch)
        val action = trial.feed(ch)
        return action is TelexAction.Replace && action.backspaces > 0 && trial.composed != word + ch
    }

    /**
     * Seed [word] into the engine so the immediately following [processEvent] transforms it.
     */
    fun seedForTransform(word: String): Boolean {
        syncSettings()
        committedPrefix.setLength(0)
        pendingSeedWord = null
        boundaryCommittedWord = null
        isResumedLocked = false
        cursorAtWordEnd = true
        if (engine.seed(word)) return true
        // Word left as raw keys by auto-restore ("vieet"): canSeedAndTransform already checked the next key.
        if (!isRawAsciiWord(word)) return false
        engine.reset()
        for (c in word) engine.feed(c)
        return true
    }

    override val combiningStateFeedback: CharSequence
        get() {
            boundaryCommittedWord?.let { return it }
            pendingSeedWord?.let { return it }
            return if (committedPrefix.isEmpty()) engine.composed
            else committedPrefix.toString() + engine.composed
        }

    override fun reset() {
        // Only clear the in-progress word; keep cross-word English context and reopen snapshot
        // when reset() is called at the end of committing a word.
        if (!engine.isEmpty) {
            engine.commitText(false)
            engine.forgetLastCommit()
        }
        committedPrefix.setLength(0)
        pendingSeedWord = null
        boundaryCommittedWord = null
        isResumedLocked = false
        cursorAtWordEnd = true
    }

    fun resetContext() {
        engine.reset()
        engine.resetContext()
        committedPrefix.setLength(0)
        pendingSeedWord = null
        boundaryCommittedWord = null
        isResumedLocked = false
        cursorAtWordEnd = true
    }

    companion object {
        /** Keys that may transform an already typed word: tone/horn keys and the doubling vowels / d. */
        private fun isReEditKey(ch: Char) = ReEdit.isTransformKey(ch, false) || ch.lowercaseChar() in "aeod"

        private fun isRawAsciiWord(word: String) =
            word.isNotEmpty() && word.length <= ReEdit.MAX_WORD && word.all { it in 'a'..'z' || it in 'A'..'Z' }

        private fun replayRawWord(e: TelexEngine, word: String, ch: Char): Boolean {
            if (!isRawAsciiWord(word)) return false
            e.reset()
            for (c in word) e.feed(c)
            e.feed(ch)
            val composed = e.composed
            if (composed != word + ch && e.peekCommitText(VietTelexSettings.current?.autoRestore ?: VietTelexSettings.DEFAULT) == composed) {
                return true
            }
            e.reset()
            return false
        }

        fun createTrialEngine(vs: VietTelexSettings.Values? = VietTelexSettings.current): TelexEngine =
            TelexEngine().apply {
                val v = vs ?: VietTelexSettings.Values()
                modernTone = v.modernTone
                simpleTelex = v.simpleTelex
                freeMarking = v.freeMarking
                liveSpellCheck = v.liveSpellCheck
                eagerEnglishRestore = v.autoRestore
                contextualEnglish = false
            }

        @JvmStatic
        fun composeTrial(raw: String): String {
            val t = createTrialEngine()
            for (ch in raw) t.feed(ch)
            return t.composed
        }
    }
}
