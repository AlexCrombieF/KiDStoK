package com.kidstok.core.model

/**
 * Parent-configurable rules (brief §6/§7).
 *
 * Not @Serializable: it's persisted field-by-field in DataStore (see
 * SettingsRepository) which avoids fragile IntRange/Set serialization and lets
 * us add fields without versioning a JSON blob. Age band is stored as
 * min/max ints; [ageBand] exposes the IntRange the brief specified.
 */
data class ParentSettings(
    val swipesPerTask: Int = 5,
    val attemptsPerTask: Int = 3,
    val activeSubjects: Set<Subject> = setOf(Subject.MATHS, Subject.LANGUAGE),
    val ageBandMin: Int = 6,
    val ageBandMax: Int = 8,
    val onFailure: FailurePolicy = FailurePolicy.REVEAL_AND_DISMISS,
    val cooldownSeconds: Int = 60,
    /** Nudge task difficulty up/down based on rolling accuracy (brief §9). */
    val adaptiveDifficulty: Boolean = true,
    val supportedApps: Set<String> = TIKTOK_PACKAGES
) {
    val ageBand: IntRange get() = ageBandMin..ageBandMax

    companion object {
        /** TikTok global + regional variant + TikTok Lite. */
        val TIKTOK_PACKAGES = setOf(
            "com.zhiliaoapp.musically",
            "com.ss.android.ugc.trill",
            "com.zhiliaoapp.musically.go"
        )
        const val INSTAGRAM_PACKAGE = "com.instagram.android"
    }
}
