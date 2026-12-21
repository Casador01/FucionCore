package com.fusioncore.app.tv.settings

import android.content.Context
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceScreen
import com.fusioncore.R
import com.fusioncore.lib.bios.Bios
import com.fusioncore.lib.bios.BiosManager

class BiosPreferences(private val biosManager: BiosManager) {
    fun addBiosPreferences(preferenceScreen: PreferenceScreen) {
        val context = preferenceScreen.context
        val biosInfo = biosManager.getBiosInfo()

        val detectedBios = createCategory(context, context.getString(R.string.settings_bios_category_detected))
        preferenceScreen.addPreference(detectedBios)
        detectedBios.isVisible = biosInfo.detected.isNotEmpty()

        val invalidBios = createCategory(context, context.getString(R.string.settings_bios_category_invalid))
        preferenceScreen.addPreference(invalidBios)
        invalidBios.isVisible = biosInfo.invalid.isNotEmpty()

        val notDetectedBios = createCategory(context, context.getString(R.string.settings_bios_category_not_detected))
        preferenceScreen.addPreference(notDetectedBios)
        notDetectedBios.isVisible = biosInfo.notDetected.isNotEmpty()

        biosInfo.detected.forEach {
            val preference = createBiosPreference(preferenceScreen.context, it)
            preference.isEnabled = true
            detectedBios.addPreference(preference)
        }

        biosInfo.invalid.forEach {
            val preference = createBiosPreference(preferenceScreen.context, it)
            preference.isEnabled = false
            preference.summary = context.getString(R.string.settings_bios_invalid_hint)
            invalidBios.addPreference(preference)
        }

        biosInfo.notDetected.forEach {
            val preference = createBiosPreference(preferenceScreen.context, it)
            preference.isEnabled = false
            notDetectedBios.addPreference(preference)
        }
    }

    private fun createBiosPreference(
        context: Context,
        bios: Bios,
    ): Preference {
        val preference = Preference(context)
        preference.title = bios.description
        preference.summary = bios.displayName()
        preference.isIconSpaceReserved = false
        return preference
    }

    private fun createCategory(
        context: Context,
        title: String,
    ): PreferenceCategory {
        val category = PreferenceCategory(context)
        category.title = title
        category.isIconSpaceReserved = false
        return category
    }
}
