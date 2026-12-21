package com.maksimowiczm.foodyou.common.system

import kotlinx.coroutines.flow.Flow

interface SystemDetails {
    /**
     * This value is derived from the system configuration and represents the ISO 3166-1 alpha-2
     * country code.
     */
    val languageTag: Flow<String>

    /** Empty when following system locales, otherwise the explicitly selected tags. */
    val applicationLanguageTags: String

    fun setLanguage(tag: String)

    fun setSystemLanguage()
}
