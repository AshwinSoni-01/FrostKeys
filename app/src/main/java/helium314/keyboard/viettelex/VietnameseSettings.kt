// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.viettelex

import android.content.Context
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.edit
import helium314.keyboard.latin.R
import helium314.keyboard.latin.utils.Log
import helium314.keyboard.latin.utils.getActivity
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.settings.Setting
import helium314.keyboard.settings.SettingsActivity
import helium314.keyboard.settings.dialogs.ListPickerDialog
import helium314.keyboard.settings.preferences.Preference
import helium314.keyboard.settings.preferences.SwitchPreference
import java.util.Locale

/**
 * Registers Vietnamese Telex preferences in [SettingsActivity.settingsContainer] using
 * FrostKeys' standard [Preference], [SwitchPreference], and [ListPickerDialog] components.
 */
fun createVietnameseSettings(context: Context) = listOf(
    Setting(context, VietTelexSettings.PREF_MODERN_TONE,
        R.string.vn_tone_style_title, R.string.vn_tone_style_summary
    ) { setting ->
        val ctx = LocalContext.current
        val prefs = ctx.prefs()
        val b = (ctx.getActivity() as? SettingsActivity)?.prefChanged?.collectAsState()
        if ((b?.value ?: 0) < 0)
            Log.v("irrelevant", "trigger recomposition on preference change")
        val modernTone = prefs.getBoolean(setting.key, VietTelexSettings.DEFAULT)
        var showDialog by rememberSaveable { mutableStateOf(false) }
        val modernLabel = stringResource(R.string.vn_tone_style_modern)
        val traditionalLabel = stringResource(R.string.vn_tone_style_traditional)
        val modernDesc = stringResource(R.string.vn_tone_style_modern_desc)
        val traditionalDesc = stringResource(R.string.vn_tone_style_traditional_desc)
        val items = listOf(modernLabel to true, traditionalLabel to false)
        val selected = items.first { it.second == modernTone }
        Preference(
            name = setting.title,
            description = selected.first,
            onClick = { showDialog = true }
        )
        if (showDialog) {
            ListPickerDialog(
                onDismissRequest = { showDialog = false },
                items = items,
                selectedItem = selected,
                title = { Text(setting.title) },
                getItemName = { it.first },
                getItemDescription = { if (it.second) modernDesc else traditionalDesc },
                onItemSelected = { picked ->
                    if (picked.second != modernTone) {
                        prefs.edit { putBoolean(setting.key, picked.second) }
                    }
                }
            )
        }
    },
    Setting(context, VietTelexSettings.PREF_SIMPLE_TELEX,
        R.string.vn_simple_telex_title, R.string.vn_simple_telex_summary
    ) {
        SwitchPreference(it, VietTelexSettings.DEFAULT)
    },
    Setting(context, VietTelexSettings.PREF_FREE_MARKING,
        R.string.vn_free_marking_title, R.string.vn_free_marking_summary
    ) {
        SwitchPreference(it, VietTelexSettings.DEFAULT)
    },
    Setting(context, VietTelexSettings.PREF_CONTEXTUAL_ENGLISH,
        R.string.vn_contextual_english_title, R.string.vn_contextual_english_summary
    ) {
        SwitchPreference(it, VietTelexSettings.DEFAULT)
    },
    Setting(context, VietTelexSettings.PREF_AUTO_RESTORE,
        R.string.vn_auto_restore_title, R.string.vn_auto_restore_summary
    ) {
        SwitchPreference(it, VietTelexSettings.DEFAULT)
    },
    Setting(context, VietTelexSettings.PREF_LIVE_SPELL_CHECK,
        R.string.vn_live_spell_check_title, R.string.vn_live_spell_check_summary
    ) {
        SwitchPreference(it, VietTelexSettings.DEFAULT)
    },
    Setting(context, VietTelexSettings.PREF_RE_EDIT_WORDS,
        R.string.vn_re_edit_words_title, R.string.vn_re_edit_words_summary
    ) {
        SwitchPreference(it, VietTelexSettings.DEFAULT)
    },
    Setting(context, VietTelexSettings.PREF_AUTO_FIX_ADJACENT,
        R.string.vn_auto_fix_adjacent_title, R.string.vn_auto_fix_adjacent_summary
    ) {
        SwitchPreference(it, VietTelexSettings.DEFAULT)
    },
)

/** Vietnamese Telex options rendered inside SubtypeScreen only for Vietnamese subtypes. */
@Composable
fun VietnameseSubtypeSettings(locale: Locale) {
    if (locale.language != "vi") return
    HorizontalDivider()
    Text(
        stringResource(R.string.settings_category_vietnamese_telex),
        style = MaterialTheme.typography.titleMedium
    )
    VietTelexSettings.ALL_KEYS.forEach { key ->
        SettingsActivity.settingsContainer[key]?.Preference()
    }
}
