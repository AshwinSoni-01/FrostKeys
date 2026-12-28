// SPDX-License-Identifier: GPL-3.0-only
// Adapted from tecix/HeliBoard-Telex (GPL-3.0) with Modern/Traditional tone support for FrostKeys.
package helium314.keyboard.viettelex

import android.content.Context
import android.content.SharedPreferences
import helium314.keyboard.latin.utils.prefs

/**
 * Vietnamese Telex preferences, kept outside FrostKeys' core Settings/SettingsValues/Defaults
 * so unrelated languages and core preferences remain untouched.
 *
 * Defaults match Gboard's Vietnamese Telex behavior:
 * - [PREF_MODERN_TONE] = true (Modern / Kiểu mới: hoà, khoẻ, thuý)
 * - [PREF_SIMPLE_TELEX] = true (standalone 'w' stays 'w'; type 'uw' for 'ư')
 */
object VietTelexSettings {
    const val PREF_MODERN_TONE = "vn_modern_tone"
    const val PREF_SIMPLE_TELEX = "vn_simple_telex"
    const val PREF_FREE_MARKING = "vn_free_marking"
    const val PREF_CONTEXTUAL_ENGLISH = "vn_contextual_english"
    const val PREF_AUTO_RESTORE = "vn_auto_restore"
    const val PREF_LIVE_SPELL_CHECK = "vn_live_spell_check"
    const val PREF_RE_EDIT_WORDS = "vn_re_edit_words"
    const val PREF_AUTO_FIX_ADJACENT = "vn_auto_fix_adjacent"

    /** Display order in the Vietnamese language settings screen. */
    val ALL_KEYS = listOf(
        PREF_MODERN_TONE,
        PREF_SIMPLE_TELEX,
        PREF_FREE_MARKING,
        PREF_CONTEXTUAL_ENGLISH,
        PREF_AUTO_RESTORE,
        PREF_LIVE_SPELL_CHECK,
        PREF_RE_EDIT_WORDS,
        PREF_AUTO_FIX_ADJACENT,
    )

    const val DEFAULT = true

    class Values(
        val modernTone: Boolean = DEFAULT,
        val simpleTelex: Boolean = DEFAULT,
        val freeMarking: Boolean = DEFAULT,
        val contextualEnglish: Boolean = DEFAULT,
        val autoRestore: Boolean = DEFAULT,
        val liveSpellCheck: Boolean = DEFAULT,
        val reEditWords: Boolean = DEFAULT,
        val autoFixAdjacent: Boolean = DEFAULT,
    ) {
        constructor(prefs: SharedPreferences) : this(
            modernTone = prefs.getBoolean(PREF_MODERN_TONE, DEFAULT),
            simpleTelex = prefs.getBoolean(PREF_SIMPLE_TELEX, DEFAULT),
            freeMarking = prefs.getBoolean(PREF_FREE_MARKING, DEFAULT),
            contextualEnglish = prefs.getBoolean(PREF_CONTEXTUAL_ENGLISH, DEFAULT),
            autoRestore = prefs.getBoolean(PREF_AUTO_RESTORE, DEFAULT),
            liveSpellCheck = prefs.getBoolean(PREF_LIVE_SPELL_CHECK, DEFAULT),
            reEditWords = prefs.getBoolean(PREF_RE_EDIT_WORDS, DEFAULT),
            autoFixAdjacent = prefs.getBoolean(PREF_AUTO_FIX_ADJACENT, DEFAULT),
        )
    }

    @Volatile
    @JvmStatic
    var current: Values? = null
        internal set // tests reset it

    // SharedPreferences keeps listeners in a weak map, so hold a strong reference here.
    private var listener: SharedPreferences.OnSharedPreferenceChangeListener? = null

    @JvmStatic
    fun install(context: Context) {
        val prefs = context.prefs()
        current = Values(prefs)
        if (listener == null) {
            val l = SharedPreferences.OnSharedPreferenceChangeListener { sp, key ->
                if (key == null || key in ALL_KEYS) current = Values(sp)
            }
            listener = l
            prefs.registerOnSharedPreferenceChangeListener(l)
        }
    }
}
