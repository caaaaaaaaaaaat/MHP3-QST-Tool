package com.xiaoyi.mhp3qst.util

import java.io.File
import java.io.IOException

/**
 * File & directory copy/move helpers.
 *
 * All operations here are pure File-API based. They are used to move data
 * between the app-private managed-quests area and the PPSSPP workspace.
 */
object FileUtils {

    /**
     * Copy a single file's bytes from [src] to [dest].
     */
    @Throws(IOException::class)
    fun copyFile(src: File, dest: File) {
        dest.parentFile?.mkdirs()
        src.inputStream().buffered().use { input ->
            dest.outputStream().buffered().use { output ->
                input.copyTo(output)
            }
        }
    }

    /**
     * Recursively copy a directory tree from [src] to [dest]. [dest] is
     * created if missing. File contents are copied byte-for-byte.
     */
    @Throws(IOException::class)
    fun copyDirectory(src: File, dest: File) {
        if (!src.exists()) return
        if (src.isDirectory) {
            dest.mkdirs()
            src.listFiles()?.forEach { child ->
                copyDirectory(child, File(dest, child.name))
            }
        } else {
            copyFile(src, dest)
        }
    }

    /**
     * Recursively delete a directory, ignoring missing files. Returns true
     * only if the path no longer exists afterwards.
     */
    fun deleteRecursivelySafe(target: File): Boolean {
        if (!target.exists()) return true
        return target.deleteRecursively()
    }

    /**
     * Sanitize a user-entered quest name into a filesystem-safe, unique
     * directory name. Non-alphanumeric characters are replaced with '_'.
     * A numeric suffix is appended on collision with [existingNames].
     */
    fun sanitizeDirName(name: String, existingNames: Set<String>): String {
        val base = name.trim()
            .map { if (it.isLetterOrDigit() || it == '_' || it == '-') it else '_' }
            .joinToString("")
            .ifBlank { "quest" }
        var candidate = base
        var i = 1
        while (candidate in existingNames) {
            candidate = "${base}_$i"
            i++
        }
        return candidate
    }

    /**
     * Sanitize a user-entered display name into a filesystem-safe file name
     * (no path separators or special chars). Used for export ZIP filenames.
     */
    fun sanitizeFileName(name: String): String {
        return name.trim()
            .map { if (it in ('a'..'z') || it in ('A'..'Z') || it in ('0'..'9') || it == '_' || it == '-' || it == '.') it else '_' }
            .joinToString("")
            .ifBlank { "quest" }
    }
}
