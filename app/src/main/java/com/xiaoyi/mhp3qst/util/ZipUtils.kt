package com.xiaoyi.mhp3qst.util

import com.xiaoyi.mhp3qst.Constants
import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/**
 * Zip helpers for import/export of quest distributions.
 *
 * Quest zips are stored so that they contain a top-level [Constants.QUEST_FOLDER_NAME]
 * folder holding the 5 required files. This keeps imports/exports symmetric and
 * re-importable by this same app.
 */
object ZipUtils {

    /**
     * Compress the given [questFolder] (which must be named ULJM05800QST and
     * contain the 5 required files) into [destZip].
     *
     * The zip will contain entries prefixed with the quest folder name so the
     * archive is self-describing.
     */
    @Throws(IOException::class)
    fun zipQuestFolder(questFolder: File, destZip: File) {
        require(questFolder.name == Constants.QUEST_FOLDER_NAME) {
            "questFolder must be named ${Constants.QUEST_FOLDER_NAME}"
        }
        destZip.parentFile?.mkdirs()
        ZipOutputStream(destZip.outputStream().buffered()).use { zos ->
            questFolder.listFiles()?.forEach { f ->
                if (f.isFile) {
                    zos.putNextEntry(ZipEntry("${questFolder.name}/${f.name}"))
                    f.inputStream().use { it.copyTo(zos) }
                    zos.closeEntry()
                }
            }
        }
    }

    /**
     * Extract a quest zip into [destDir]. The zip is expected to contain a
     * ULJM05800QST folder; only files under that folder are extracted, and
     * path traversal (..) is rejected for safety.
     *
     * @return the extracted ULJM05800QST folder.
     */
    @Throws(IOException::class)
    fun extractQuestZip(zipFile: File, destDir: File): File {
        destDir.mkdirs()
        val questFolder = File(destDir, Constants.QUEST_FOLDER_NAME)
        if (questFolder.exists()) questFolder.deleteRecursively()
        questFolder.mkdirs()
        ZipFile(zipFile).use { zf ->
            // Collect entry names (Strings) up-front.
            val entryNames = mutableListOf<String>()
            val entries = mutableListOf<ZipEntry>()
            val it = zf.entries()
            while (it.hasMoreElements()) {
                val e = it.nextElement()
                entries.add(e)
                entryNames.add(e.name)
            }
            // Find the common ULJM05800QST path prefix (if any).
            val questPrefix = entryNames.firstOrNull { path ->
                path.split('/').any { segment ->
                    segment.equals(Constants.QUEST_FOLDER_NAME, ignoreCase = true)
                }
            }?.let { path ->
                val parts = path.split('/')
                val idx = parts.indexOfFirst { it.equals(Constants.QUEST_FOLDER_NAME, ignoreCase = true) }
                parts.subList(0, idx + 1).joinToString("/")
            }
            for (entry in entries) {
                if (entry.isDirectory) continue
                val entryPath = entry.name
                // Normalize relative to the quest folder.
                val relName = if (questPrefix != null && entryPath.startsWith(questPrefix, ignoreCase = true)) {
                    entryPath.substring(questPrefix.length).trimStart('/')
                } else {
                    continue // Files outside the quest folder are ignored.
                }
                // Security: reject path traversal.
                if (relName.contains("..")) continue
                val outFile = File(questFolder, relName)
                outFile.parentFile?.mkdirs()
                zf.getInputStream(entry).use { input ->
                    outFile.outputStream().buffered().use { input.copyTo(it) }
                }
            }
        }
        return questFolder
    }
}
