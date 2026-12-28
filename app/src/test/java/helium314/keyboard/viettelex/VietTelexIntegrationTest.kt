// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.viettelex

import android.text.InputType
import android.view.KeyEvent
import android.view.inputmethod.EditorInfo
import helium314.keyboard.event.Event
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.InputAttributes
import helium314.keyboard.latin.SuggestedWords.SuggestedWordInfo
import helium314.keyboard.latin.WordComposer
import helium314.keyboard.latin.common.Constants.Separators
import helium314.keyboard.latin.dictionary.Dictionary
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.settings.SettingsSubtype
import helium314.keyboard.latin.settings.SettingsValues
import helium314.keyboard.latin.utils.ScriptUtils
import helium314.keyboard.latin.utils.SubtypeSettings
import helium314.keyboard.latin.utils.getDictionaryLocales
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.settings.screens.getUserAndInternalDictionaries
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File
import java.util.Locale
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class VietTelexIntegrationTest {

    @BeforeTest
    fun clearGlobalSettings() {
        val field = Settings::class.java.getDeclaredField("mSettingsValues").apply { isAccessible = true }
        field.set(Settings.getInstance(), null)
        VietTelexSettings.current = null
    }

    private fun VietTelexCombiner.type(text: String) {
        for (ch in text) processEvent(arrayListOf(), Event.createSoftwareKeypressEvent(ch.code, 0, 0, 0, false))
    }

    private fun composeVietnamese(keys: String) = WordComposer().apply {
        restartCombining(VietTelexHooks.COMBINING_SPEC)
        for (ch in keys) applyProcessedEvent(processEvent(Event.createSoftwareKeypressEvent(ch.code, 0, 0, 0, false)))
    }

    private fun resumed(word: String) = VietTelexCombiner().apply { reset(); resumeWord(word) }

    @Test
    fun gboardDefaultsMatchModernToneAndSimpleTelex() {
        val defaults = VietTelexSettings.Values()
        assertTrue(defaults.modernTone, "modernTone should default ON to match Gboard")
        assertTrue(defaults.simpleTelex, "simpleTelex should default ON to match Gboard")

        val modern = VietTelexCombiner().apply { type("hoaf") }
        assertEquals("hoà", modern.combiningStateFeedback.toString())
        assertEquals("khoẻ", VietTelexCombiner().apply { type("khoer") }.combiningStateFeedback.toString())
        assertEquals("thuỷ", VietTelexCombiner().apply { type("thuyr") }.combiningStateFeedback.toString())
        assertEquals("w", VietTelexCombiner().apply { type("w") }.combiningStateFeedback.toString())
        assertEquals("ư", VietTelexCombiner().apply { type("uw") }.combiningStateFeedback.toString())
        assertEquals("đường", VietTelexCombiner().apply { type("dduwowfng") }.combiningStateFeedback.toString())

        // Traditional tone & UniKey standalone w options
        VietTelexSettings.current = VietTelexSettings.Values(modernTone = false, simpleTelex = false)
        assertEquals("hòa", VietTelexCombiner().apply { type("hoaf") }.combiningStateFeedback.toString())
        assertEquals("khỏe", VietTelexCombiner().apply { type("khoer") }.combiningStateFeedback.toString())
        assertEquals("thủy", VietTelexCombiner().apply { type("thuyr") }.combiningStateFeedback.toString())
        assertEquals("ư", VietTelexCombiner().apply { type("w") }.combiningStateFeedback.toString())
    }

    @Test
    fun toneStyleHelperPreservesClosedAndQuSyllables() {
        assertEquals("hoà", VietToneStyle.apply("hòa", modernTone = true))
        assertEquals("hòa", VietToneStyle.apply("hoà", modernTone = false))
        assertEquals("Hoà", VietToneStyle.apply("Hòa", modernTone = true))
        assertEquals("HOÀ", VietToneStyle.apply("HÒA", modernTone = true))
        assertEquals("khoẻ", VietToneStyle.apply("khỏe", modernTone = true))
        assertEquals("thuý", VietToneStyle.apply("thúy", modernTone = true))
        assertEquals("quý", VietToneStyle.apply("quý", modernTone = true))
        assertEquals("quỷ", VietToneStyle.apply("quỷ", modernTone = false))
        assertEquals("toán", VietToneStyle.apply("toán", modernTone = true))
        assertEquals("hoàn", VietToneStyle.apply("hoàn", modernTone = false))
    }

    @Test
    fun backspaceDeletesWholeComposedCharacter() {
        val c = VietTelexCombiner()
        c.type("has")
        assertEquals("há", c.combiningStateFeedback.toString())
        val deleteEvent = Event.createSoftwareKeypressEvent(Event.NOT_A_CODE_POINT, KeyCode.DELETE, 0, 0, 0, false)
        assertTrue(c.processEvent(arrayListOf(), deleteEvent).isConsumed)
        assertEquals("h", c.combiningStateFeedback.toString())
        assertTrue(c.processEvent(arrayListOf(), deleteEvent).isConsumed)
        assertEquals("", c.combiningStateFeedback.toString())
        assertFalse(c.processEvent(arrayListOf(), deleteEvent).isConsumed)

        // Also verify through WordComposer
        val wc = composeVietnamese("BANJ")
        assertEquals("BẠN", wc.typedWord)
        assertTrue(wc.isAllUpperCase)
        wc.applyProcessedEvent(wc.processEvent(deleteEvent))
        assertEquals("BẠ", wc.typedWord)
        assertTrue(wc.isAllUpperCase)
    }

    @Test
    fun hardwareShiftLettersCombineWhileCtrlShortcutsPassThrough() {
        val c = VietTelexCombiner()
        val shiftMeta = KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_LEFT_ON
        val evD = Event.createHardwareKeypressEvent('D'.code, KeyEvent.KEYCODE_D, shiftMeta, null, false)
        val evd = Event.createHardwareKeypressEvent('d'.code, KeyEvent.KEYCODE_D, 0, null, false)
        assertTrue(c.processEvent(arrayListOf(), evD).isConsumed)
        assertTrue(c.processEvent(arrayListOf(), evd).isConsumed)
        assertEquals("Đ", c.combiningStateFeedback.toString())

        val ctrlC = Event.createHardwareKeypressEvent('c'.code, KeyEvent.KEYCODE_C, KeyEvent.META_CTRL_ON, null, false)
        assertFalse(c.processEvent(arrayListOf(), ctrlC).isConsumed)
    }

    @Test
    fun testReEditWordsFeature() {
        val combiner = VietTelexCombiner()
        assertTrue(combiner.canSeedAndTransform("viêt", 'j'))
        assertTrue(combiner.seedForTransform("viêt"))
        val ev = combiner.processEvent(arrayListOf(), Event.createSoftwareKeypressEvent('j'.code, 0, 0, 0, false))
        assertTrue(ev.isConsumed)
        assertEquals("việt", combiner.combiningStateFeedback.toString())

        combiner.resetContext()
        combiner.type("anh")
        assertEquals("anh", combiner.commitBoundary())
        combiner.resumeWord("anh")
        combiner.type("s")
        assertEquals("ánh", combiner.combiningStateFeedback.toString())
    }

    @Test
    fun reEditResumedAndAutoRestoredWords() {
        VietTelexSettings.current = VietTelexSettings.Values()
        assertEquals("tiếng", resumed("tiê").apply { type("ngs") }.combiningStateFeedback.toString())
        assertEquals("googles", resumed("google").apply { type("s") }.combiningStateFeedback.toString())

        val c = VietTelexCombiner()
        c.type("vieet")
        assertEquals("vieet", c.commitBoundary())
        c.reset()
        c.resumeWord("vieet")
        c.type("j")
        assertEquals("việt", c.combiningStateFeedback.toString())

        VietTelexSettings.current = VietTelexSettings.Values(reEditWords = false)
        assertEquals("tiêngs", resumed("tiê").apply { type("ngs") }.combiningStateFeedback.toString())
        assertEquals("vieetj", resumed("vieet").apply { type("j") }.combiningStateFeedback.toString())
    }

    @Test
    fun sensitiveFieldsBypassTelex() {
        val field = Settings::class.java.getDeclaredField("mSettingsValues").apply { isAccessible = true }
        val app = RuntimeEnvironment.getApplication()
        val prefs = app.prefs()
        val baseTypes = listOf(
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI,
        )
        for (inputType in baseTypes) {
            val editorInfo = EditorInfo().apply { this.inputType = inputType }
            val sv = SettingsValues(app, prefs, app.resources, InputAttributes(editorInfo, false, "test"))
            field.set(Settings.getInstance(), sv)
            val c = VietTelexCombiner()
            val ev = Event.createSoftwareKeypressEvent('a'.code, 0, 0, 0, false)
            assertFalse(c.processEvent(arrayListOf(), ev).isConsumed, "inputType=$inputType should bypass Telex")
        }
    }

    @Test
    fun englishWordsAutoRestoreAndRetroCorrect() {
        VietTelexSettings.current = VietTelexSettings.Values()
        val c = VietTelexCombiner()
        for (word in listOf("coffee", "facebook", "google", "text")) {
            c.type(word)
            assertEquals(word, c.commitBoundary(), "should restore English word '$word'")
            c.noteBoundaryCharacter(' ')
        }
        // Contextual English phrase triggers retroactive correction for ambiguous earlier words
        c.resetContext()
        val committed = StringBuilder()
        for (word in listOf("his", "car", "is", "very", "fast")) {
            c.type(word)
            committed.append(c.commitBoundary()).append(' ')
            c.noteBoundaryCharacter(' ')
            val retro = c.engine.pendingRetroCorrection
            if (retro != null && !retro.flipBack) {
                val cur = committed.toString()
                if (cur.endsWith(retro.expected)) {
                    c.engine.takeRetroCorrection()
                    committed.setLength(cur.length - retro.expected.length)
                    committed.append(retro.insert)
                }
            }
        }
        assertEquals("his car is very fast ", committed.toString())
    }

    @Test
    fun scriptUtilsRecognizesVietnameseExtendedAdditional() {
        assertTrue(ScriptUtils.isLetterPartOfScript('ệ'.code, ScriptUtils.SCRIPT_LATIN))
        assertTrue(ScriptUtils.isLetterPartOfScript('ư'.code, ScriptUtils.SCRIPT_LATIN))
        assertTrue(ScriptUtils.isLetterPartOfScript('ơ'.code, ScriptUtils.SCRIPT_LATIN))
        assertTrue(ScriptUtils.isLetterPartOfScript('đ'.code, ScriptUtils.SCRIPT_LATIN))
        assertTrue(ScriptUtils.isLetterPartOfScript('Đ'.code, ScriptUtils.SCRIPT_LATIN))
        assertTrue(ScriptUtils.isLetterPartOfScript('Ạ'.code, ScriptUtils.SCRIPT_LATIN))
        assertTrue(ScriptUtils.isLetterPartOfScript('ỹ'.code, ScriptUtils.SCRIPT_LATIN))
    }

    @Test
    fun testWordComposerAndCapitalizationTracking() {
        VietTelexSettings.current = VietTelexSettings.Values()
        composeVietnamese("tieengs").let {
            assertEquals("tiếng", it.typedWord)
            assertEquals("tieengs", it.vietTelexRawKeystrokes)
        }
        composeVietnamese("Vieej").let {
            assertEquals("Việ", it.typedWord)
            assertTrue(it.isOrWillBeOnlyFirstCharCapitalized)
            assertFalse(it.isAllUpperCase)
        }
        composeVietnamese("BANJ").let {
            assertEquals("BẠN", it.typedWord)
            assertTrue(it.isAllUpperCase)
            assertTrue(it.isMostlyCaps)
            assertFalse(it.isOrWillBeOnlyFirstCharCapitalized)
        }
        composeVietnamese("vieejt").let {
            assertEquals("việt", it.typedWord)
            assertFalse(it.isOrWillBeOnlyFirstCharCapitalized)
            assertFalse(it.isAllUpperCase)
            assertFalse(it.isMostlyCaps)
        }
    }

    @Test
    fun suggestionsAlignWithToneStyleAndTypedCase() {
        VietTelexSettings.current = VietTelexSettings.Values(modernTone = true)
        val vi = Locale.forLanguageTag("vi")
        for ((keys, expected) in listOf("khoon" to "không", "Khoon" to "Không", "KHOON" to "KHÔNG")) {
            val wc = composeVietnamese(keys)
            val container = ArrayList<SuggestedWordInfo>()
            VietTelexHooks.addSuggestions(wc, wc.typedWord, container, vi)
            assertEquals(expected, container.first().mWord, "typed $keys")
        }

        // Dictionary entry in Traditional style is aligned to Modern style when modernTone = true
        val wcHoa = composeVietnamese("ho")
        val dictEntry = SuggestedWordInfo("hòa", "", 100, SuggestedWordInfo.KIND_CORRECTION,
            Dictionary.DICTIONARY_USER_TYPED, SuggestedWordInfo.NOT_AN_INDEX, SuggestedWordInfo.NOT_A_CONFIDENCE)
        val container = arrayListOf(dictEntry)
        VietTelexHooks.addSuggestions(wcHoa, wcHoa.typedWord, container, vi)
        assertTrue(container.any { it.mWord == "hoà" }, "expected modern 'hoà' in $container")
        assertFalse(container.any { it.mWord == "hòa" }, "should not duplicate traditional 'hòa' in $container")
    }

    @Test
    fun testVietnameseAssetsPresent() {
        val dict = listOf("src/main/assets/dicts/main_vi.dict", "app/src/main/assets/dicts/main_vi.dict")
            .map { File(it) }.firstOrNull { it.isFile } ?: File("src/main/assets/dicts/main_vi.dict")
        assertTrue(dict.exists() && dict.length() > 100_000, "main_vi.dict should be bundled")

        val lex = listOf("src/main/assets/vnlexicon.bin", "app/src/main/assets/vnlexicon.bin")
            .map { File(it) }.firstOrNull { it.isFile } ?: File("src/main/assets/vnlexicon.bin")
        assertTrue(lex.exists() && lex.length() > 100_000, "vnlexicon.bin should be bundled")
    }

    @Test
    fun switchingFromVietnameseToEnglishNeverBleedsTelex() {
        val en = Locale.forLanguageTag("en-US")
        val vi = Locale.forLanguageTag("vi")

        // Target locale drives combining spec, never stale SettingsValues.
        assertNull(VietTelexHooks.combiningSpecForLocale(null, en))
        assertEquals("", VietTelexHooks.combiningSpecForLocale("", en))
        assertEquals(VietTelexHooks.COMBINING_SPEC, VietTelexHooks.combiningSpecForLocale(null, vi))
        assertEquals(VietTelexHooks.COMBINING_SPEC, VietTelexHooks.combiningSpecForLocale("", vi))
        assertEquals("hangul", VietTelexHooks.combiningSpecForLocale("hangul", Locale.forLanguageTag("ko")))

        // Simulate switching from vi -> en_US with non-vi SettingsValues active:
        // VietTelexCombiner and VietTelexHooks must completely bypass.
        val app = RuntimeEnvironment.getApplication()
        val prefs = app.prefs()
        val editorInfo = EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT }
        val enSettings = SettingsValues(app, prefs, app.resources, InputAttributes(editorInfo, false, "test"))
        val field = Settings::class.java.getDeclaredField("mSettingsValues").apply { isAccessible = true }
        field.set(Settings.getInstance(), enSettings)
        // Ensure enSettings really is non-vi (Robolectric defaults to en_US)
        assertFalse(enSettings.mLocale.language == "vi")

        val c = VietTelexCombiner()
        for (ch in "how") {
            val ev = Event.createSoftwareKeypressEvent(ch.code, 0, 0, 0, false)
            assertFalse(c.processEvent(arrayListOf(), ev).isConsumed, "char '$ch' must not be consumed on en_US")
        }
        assertFalse(c.canSeedAndTransform("how", 's'))

        val wc = WordComposer().apply {
            restartCombining(VietTelexHooks.combiningSpecForLocale("", en))
        }
        assertFalse(wc.hasVietTelexCombiner())
        val container = ArrayList<SuggestedWordInfo>()
        VietTelexHooks.addSuggestions(wc, "ho", container, en)
        assertTrue(container.isEmpty())
    }

    @Test
    fun legacyVietnameseSubtypeCanBeDisabled() {
        val app = RuntimeEnvironment.getApplication()
        val prefs = app.prefs()
        val oldEnabled = prefs.getString(Settings.PREF_ENABLED_SUBTYPES, null)
        try {
            // Simulate a user who enabled Vietnamese before CombiningRules=viet_telex was added.
            val legacyViPref = SettingsSubtype(Locale.forLanguageTag("vi"), "").toPref()
            val enUsPref = SettingsSubtype(Locale.US, "").toPref()
            prefs.edit().putString(Settings.PREF_ENABLED_SUBTYPES, "$enUsPref${Separators.SETS}$legacyViPref").apply()
            SubtypeSettings.reloadEnabledSubtypes(app)

            val viSubtype = SubtypeSettings.getResourceSubtypesForLocale(Locale.forLanguageTag("vi")).first()
            assertTrue(viSubtype.extraValue.contains(VietTelexHooks.COMBINING_SPEC))
            assertTrue(viSubtype in SubtypeSettings.getEnabledSubtypes())
            assertTrue(SubtypeSettings.removeEnabledSubtype(app, viSubtype))
            assertFalse(viSubtype in SubtypeSettings.getEnabledSubtypes())
            assertFalse(prefs.getString(Settings.PREF_ENABLED_SUBTYPES, "").orEmpty().contains(legacyViPref))
        } finally {
            if (oldEnabled == null) prefs.edit().remove(Settings.PREF_ENABLED_SUBTYPES).apply()
            else prefs.edit().putString(Settings.PREF_ENABLED_SUBTYPES, oldEnabled).apply()
            SubtypeSettings.reloadEnabledSubtypes(app)
        }
    }

    @Test
    fun bundledVietnameseDictIsRecognizedAsInternal() {
        val app = RuntimeEnvironment.getApplication()
        val vi = Locale.forLanguageTag("vi")
        assertTrue(getDictionaryLocales(app).any { it.language == "vi" }, "getDictionaryLocales should include vi")
        val (_, hasInternal) = getUserAndInternalDictionaries(app, vi)
        assertTrue(hasInternal, "Vietnamese should report an internal main dictionary")
    }
}
