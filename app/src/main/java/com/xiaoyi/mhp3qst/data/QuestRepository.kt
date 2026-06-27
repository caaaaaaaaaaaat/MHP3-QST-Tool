package com.xiaoyi.mhp3qst.data

import android.content.Context
import android.content.SharedPreferences
import com.xiaoyi.mhp3qst.Constants
import com.xiaoyi.mhp3qst.util.FileUtils
import com.xiaoyi.mhp3qst.util.StorageHelper
import java.io.File

/**
 * Repository for managed distribution quests.
 *
 * Each managed quest lives under [StorageHelper.managedQuestsRoot] in its own
 * subfolder named by a sanitized, unique [dirName]. The subfolder contains a
 * copy of the original ULJM05800QST folder (so the user can re-activate it
 * later, export it, or delete it independently of the workspace).
 *
 * The "currently active" quest is tracked in SharedPreferences by name. The
 * active quest's files are mirrored into the PPSSPP workspace
 * (PPSSPP/PSP/SAVEDATA/ULJM05800QST) by [activateQuest].
 */
class QuestRepository private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(Constants.PREFS_NAME, Context.MODE_PRIVATE)

    /** List all managed quests, marking the active one. */
    fun listQuests(): List<Quest> {
        val activeName = prefs.getString(Constants.PREF_ACTIVE_QUEST_NAME, null)
        val root = StorageHelper.managedQuestsRoot(appContext)
        val dirs = root.listFiles()?.filter { it.isDirectory } ?: emptyList()
        return dirs.map { dir ->
            val name = readNameFor(dir) ?: dir.name
            val iconPath = runCatching { File(dir, Constants.QUEST_FOLDER_NAME).resolve("ICON0.PNG") }
                .getOrNull()?.takeIf { it.exists() }?.absolutePath
            Quest(
                name = name,
                dirName = dir.name,
                iconPath = iconPath,
                isActive = name == activeName
            )
        }.sortedWith(compareByDescending<Quest> { it.isActive }.thenBy { it.name })
    }

    /** True if a quest with this display name already exists. */
    fun nameExists(name: String): Boolean =
        listQuests().any { it.name.equals(name, ignoreCase = true) }

    /**
     * Persist a new managed quest from an already-extracted ULJM05800QST
     * folder. The folder is COPIED (not moved) so the source remains intact.
     *
     * @param questFolder an extracted ULJM05800QST folder (legal structure).
     * @param displayName the user-given display name; must be unique.
     * @return the created Quest.
     */
    fun addQuestFromFolder(questFolder: File, displayName: String): Quest {
        require(questFolder.name == Constants.QUEST_FOLDER_NAME) {
            "questFolder must be named ${Constants.QUEST_FOLDER_NAME}"
        }
        val existing = listQuests().map { it.dirName }.toHashSet()
        val dirName = FileUtils.sanitizeDirName(displayName, existing)
        val dest = StorageHelper.managedQuestDir(appContext, dirName).apply { mkdirs() }
        val destQuestFolder = File(dest, Constants.QUEST_FOLDER_NAME)
        FileUtils.copyDirectory(questFolder, destQuestFolder)
        writeNameFor(dest, displayName)
        return Quest(name = displayName, dirName = dirName, isActive = false)
    }

    /** Delete a managed quest by [dirName]. Does NOT touch the workspace. */
    fun deleteQuest(dirName: String) {
        val quest = listQuests().firstOrNull { it.dirName == dirName } ?: return
        val dir = StorageHelper.managedQuestDir(appContext, dirName)
        FileUtils.deleteRecursivelySafe(dir)
        if (quest.isActive) {
            prefs.edit().putString(Constants.PREF_ACTIVE_QUEST_NAME, null).apply()
        }
    }

    /** The display name of the currently-active managed quest, or null. */
    fun activeQuestName(): String? = prefs.getString(Constants.PREF_ACTIVE_QUEST_NAME, null)

    /**
     * Mark the quest with [dirName] as the active one. Does NOT copy files to
     * the workspace; the caller (MainActivity) is responsible for that side
     * effect because it may need to surface errors to the user.
     */
    fun setActive(dirName: String) {
        val quest = listQuests().firstOrNull { it.dirName == dirName } ?: return
        prefs.edit().putString(Constants.PREF_ACTIVE_QUEST_NAME, quest.name).apply()
    }

    /** Whether the workspace quest was placed there by this app. */
    fun isWorkspaceManaged(): Boolean = prefs.getBoolean(Constants.PREF_WORKSPACE_QUEST_MANAGED, false)

    /** Record that the workspace currently holds this app's active quest. */
    fun markWorkspaceManaged(managed: Boolean) {
        prefs.edit().putBoolean(Constants.PREF_WORKSPACE_QUEST_MANAGED, managed).apply()
    }

    /** The managed quest directory for [dirName]. */
    fun managedDir(dirName: String): File = StorageHelper.managedQuestDir(appContext, dirName)

    // ---- private helpers ----

    private fun nameMetaFile(dir: File): File = File(dir, ".quest_name")

    private fun writeNameFor(dir: File, name: String) {
        nameMetaFile(dir).writeText(name, Charsets.UTF_8)
    }

    private fun readNameFor(dir: File): String? {
        val f = nameMetaFile(dir)
        return if (f.exists()) f.readText(Charsets.UTF_8).trim().ifBlank { null } else null
    }

    companion object {
        @Volatile private var instance: QuestRepository? = null
        fun get(context: Context): QuestRepository =
            instance ?: synchronized(this) {
                instance ?: QuestRepository(context).also { instance = it }
            }
    }
}
