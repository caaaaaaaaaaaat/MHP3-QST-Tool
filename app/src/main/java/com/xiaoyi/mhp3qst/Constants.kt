package com.xiaoyi.mhp3qst

/**
 * Project-wide constants for quest management.
 *
 * Centralized so future quest formats or folder names can be added without
 * touching business logic.
 */
object Constants {

    /** The quest distribution folder name. This is what this app manages. */
    const val QUEST_FOLDER_NAME = "ULJM05800QST"

    /**
     * The user's Monster Hunter P3 game save folder. NEVER touch this — it is
     * the user's playthrough save data. Hard-guarded everywhere in code.
     */
    const val GAME_SAVE_FOLDER_NAME = "ULJM05800"

    /**
     * The 5 files a legal quest distribution MUST contain. All are required.
     */
    val QUEST_REQUIRED_FILES = listOf(
        "ICON0.PNG",
        "MHP3RD.BIN",
        "PARAM.SFO",
        "PIC1.PNG",
        "Thumbs.db"
    )

    /** SharedPreferences name for app preferences. */
    const val PREFS_NAME = "mhp3qst_prefs"

    /** Preference key for the last-known active quest name (may be null/empty). */
    const val PREF_ACTIVE_QUEST_NAME = "active_quest_name"

    /** Preference key for whether the workspace quest was set by this app. */
    const val PREF_WORKSPACE_QUEST_MANAGED = "workspace_quest_managed"
}
