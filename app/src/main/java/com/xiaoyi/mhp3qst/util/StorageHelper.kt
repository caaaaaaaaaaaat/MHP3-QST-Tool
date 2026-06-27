package com.xiaoyi.mhp3qst.util

import android.content.Context
import android.os.Build
import android.os.Environment
import com.xiaoyi.mhp3qst.Constants
import java.io.File

/**
 * Storage layout & helpers.
 *
 * There are two distinct storage areas this app cares about:
 *
 * 1. The app's internal managed-quests directory (app-private, no permission
 *    needed). Each managed quest lives in its own subfolder named by a
 *    sanitized unique [dirName]. This is where imported quests are stored.
 *
 * 2. The PPSSPP SAVEDATA workspace — a user-chosen directory on shared storage
 *    (e.g. /storage/emulated/0/PSP/SAVEDATA). The path is persisted in
 *    SharedPreferences and can be changed in Settings. On first launch we try
 *    to auto-detect it by checking known candidate paths.
 */
object StorageHelper {

    private const val SAVEDATA_DIR = "SAVEDATA"

    // ---- app-private storage ----

    /** App-private directory holding all managed quest subfolders. */
    fun managedQuestsRoot(context: Context): File {
        return File(context.filesDir, "quests").apply { mkdirs() }
    }

    /** The directory for a single managed quest by [dirName]. */
    fun managedQuestDir(context: Context, dirName: String): File {
        return File(managedQuestsRoot(context), dirName)
    }

    /** The app-private directory for export staging. */
    fun exportsDir(context: Context): File {
        return File(context.cacheDir, "exports").apply { mkdirs() }
    }

    // ---- user-set PSP root path (persisted in prefs) ----

    /** Preference key for the PSP root directory path. */
    private const val PREF_PSP_ROOT_PATH = "psp_root_path"

    /** Get the saved PSP root directory path, or null if not set. */
    fun getPspRootPath(context: Context): String? {
        return context.getSharedPreferences(Constants.PREFS_NAME, Context.MODE_PRIVATE)
            .getString(PREF_PSP_ROOT_PATH, null)
    }

    /** Persist the chosen PSP root directory path. */
    fun setPspRootPath(context: Context, path: String) {
        context.getSharedPreferences(Constants.PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(PREF_PSP_ROOT_PATH, path).apply()
    }

    /** The SAVEDATA directory: <PSP>/SAVEDATA, or null if PSP root not set. */
    private fun savedataDir(context: Context): File? {
        val pspRoot = getPspRootPath(context) ?: return null
        return File(pspRoot, SAVEDATA_DIR)
    }

    /** The quest workspace folder: <PSP>/SAVEDATA/ULJM05800QST, or null if path not set. */
    fun workspaceQuestDir(context: Context): File? {
        return savedataDir(context)?.let { File(it, Constants.QUEST_FOLDER_NAME) }
    }

    /** The game save folder: <PSP>/SAVEDATA/ULJM05800. NEVER touch. */
    private fun gameSaveDir(context: Context): File? {
        return savedataDir(context)?.let { File(it, Constants.GAME_SAVE_FOLDER_NAME) }
    }

    /**
     * Safety guard: returns true if the given path touches the game-save folder.
     * Call before any destructive operation on the workspace.
     */
    fun isGameSavePath(context: Context, path: File): Boolean {
        val gameDir = gameSaveDir(context) ?: return false
        val abs = path.absolutePath
        val gameAbs = gameDir.absolutePath
        return abs == gameAbs || abs.startsWith("$gameAbs${File.separator}")
    }

    // ---- auto-detect known PSP root locations (first-launch only) ----

    /** Candidate PSP root paths to try during first-launch auto-detection. */
    private val CANDIDATE_PSP_RELATIVES = listOf(
        "PSP",
        "PPSSPP/PSP",
        "Android/data/org.ppsspp.ppsspp/files/PSP"
    )

    /**
     * Try to find an existing PSP root directory by checking known candidate
     * paths under external storage. Returns the first match, or null.
     */
    fun autoDetectPspRoot(): String? {
        val base = Environment.getExternalStorageDirectory()
        if (!base.exists()) return null
        for (relative in CANDIDATE_PSP_RELATIVES) {
            val dir = File(base, relative)
            if (dir.isDirectory) {
                return dir.absolutePath
            }
        }
        return null
    }

    // ---- storage permission ----

    /**
     * Whether the app currently holds the storage permission needed to read &
     * write the PPSSPP workspace.
     *
     * - Android 11+ (R): requires "all files access" (MANAGE_EXTERNAL_STORAGE).
     * - Android 10 (Q) and below: READ/WRITE_EXTERNAL_STORAGE runtime grants.
     */
    fun hasStoragePermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            val read = context.checkSelfPermission(android.Manifest.permission.READ_EXTERNAL_STORAGE) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
            val write = context.checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
            read && write
        }
    }
}
