package com.xiaoyi.mhp3qst.util

import com.xiaoyi.mhp3qst.Constants
import java.io.File
import java.util.zip.ZipException
import java.util.zip.ZipFile

/**
 * Validates that a given source (folder or zip) is a legal quest distribution:
 * it must contain a folder named [Constants.QUEST_FOLDER_NAME] which itself
 * contains all [Constants.QUEST_REQUIRED_FILES].
 *
 * Invalid sources are rejected so the app can surface the
 * "非法的配信文件" (invalid quest file) message.
 */
object QuestValidator {

    /**
     * The possible validation outcomes.
     */
    sealed class Result {
        /** Legal quest. [questFolder] points to the ULJM05800QST folder. */
        data class Valid(val questFolder: File) : Result()
        /** Not a legal quest for the given reason. */
        data class Invalid(val reason: String) : Result()
    }

    /**
     * Validate a local directory. It may either BE the ULJM05800QST folder, or
     * CONTAIN a ULJM05800QST subfolder.
     */
    fun validateFolder(root: File): Result {
        if (!root.exists() || !root.isDirectory) {
            return Result.Invalid("not_a_directory")
        }
        val questFolder = if (root.name == Constants.QUEST_FOLDER_NAME) {
            root
        } else {
            File(root, Constants.QUEST_FOLDER_NAME)
        }
        return validateQuestFolder(questFolder)
    }

    /**
     * Validate a zip archive. The zip must contain a ULJM05800QST folder entry
     * holding all 5 required files. Entry paths are matched case-insensitively
     * on their final path segment to be tolerant of nesting differences.
     */
    fun validateZip(zipFile: File): Result {
        if (!zipFile.exists() || !zipFile.isFile) {
            return Result.Invalid("not_a_file")
        }
        return try {
            ZipFile(zipFile).use { zf ->
                val entries = zf.entries().toList()
                val entryNames = entries.map { it.name }
                // Look for the ULJM05800QST folder segment anywhere in the tree.
                val questPrefix = entryNames.firstOrNull { name ->
                    name.split('/').any { it.equals(Constants.QUEST_FOLDER_NAME, ignoreCase = true) }
                }?.let { name ->
                    val idx = name.split('/').indexOfFirst { it.equals(Constants.QUEST_FOLDER_NAME, ignoreCase = true) }
                    name.split('/').subList(0, idx + 1).joinToString("/")
                }
                if (questPrefix == null) {
                    return Result.Invalid("missing_quest_folder")
                }
                val missing = mutableListOf<String>()
                for (req in Constants.QUEST_REQUIRED_FILES) {
                    val expected = if (questPrefix.isEmpty()) req else "$questPrefix/$req"
                    val found = entryNames.any { it.equals(expected, ignoreCase = true) }
                    if (!found) missing += req
                }
                if (missing.isEmpty()) Result.Valid(zipFile) else Result.Invalid("missing_files:${missing.joinToString(",")}")
            }
        } catch (e: ZipException) {
            Result.Invalid("corrupt_zip")
        } catch (e: Exception) {
            Result.Invalid("read_error")
        }
    }

    /**
     * Validate an already-extracted ULJM05800QST folder for the 5 required files.
     */
    fun validateQuestFolder(questFolder: File): Result {
        if (!questFolder.exists() || !questFolder.isDirectory) {
            return Result.Invalid("missing_quest_folder")
        }
        val missing = mutableListOf<String>()
        for (req in Constants.QUEST_REQUIRED_FILES) {
            if (!File(questFolder, req).exists()) missing += req
        }
        return if (missing.isEmpty()) Result.Valid(questFolder) else Result.Invalid("missing_files:${missing.joinToString(",")}")
    }
}
