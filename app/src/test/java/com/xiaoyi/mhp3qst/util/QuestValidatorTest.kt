package com.xiaoyi.mhp3qst.util

import com.xiaoyi.mhp3qst.Constants
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Unit tests for [QuestValidator] — the core quest-structure validation logic.
 *
 * These run on the JVM (no device needed) and pin the behavior that drives
 * the "非法的配信文件" (invalid quest file) user-facing message.
 */
class QuestValidatorTest {

    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun `valid folder with all 5 required files returns Valid`() {
        val questFolder = tmp.newFolder(Constants.QUEST_FOLDER_NAME)
        Constants.QUEST_REQUIRED_FILES.forEach { fname ->
            File(questFolder, fname).writeText("dummy content for $fname")
        }
        val result = QuestValidator.validateFolder(questFolder)
        assertTrue("Expected Valid but got $result", result is QuestValidator.Result.Valid)
    }

    @Test
    fun `folder missing one required file returns Invalid`() {
        val questFolder = tmp.newFolder(Constants.QUEST_FOLDER_NAME)
        // Add only 4 of 5 required files (omit Thumbs.db)
        Constants.QUEST_REQUIRED_FILES.dropLast(1).forEach { fname ->
            File(questFolder, fname).writeText("content")
        }
        val result = QuestValidator.validateFolder(questFolder)
        assertTrue("Expected Invalid but got $result", result is QuestValidator.Result.Invalid)
        val reason = (result as QuestValidator.Result.Invalid).reason
        assertTrue("reason should mention missing_files, got: $reason", reason.startsWith("missing_files"))
    }

    @Test
    fun `valid zip with ULJM05800QST folder and 5 files returns Valid`() {
        val zipFile = tmp.newFile("quest.zip")
        ZipOutputStream(zipFile.outputStream()).use { zos ->
            Constants.QUEST_REQUIRED_FILES.forEach { fname ->
                zos.putNextEntry(ZipEntry("${Constants.QUEST_FOLDER_NAME}/$fname"))
                zos.write("content".toByteArray())
                zos.closeEntry()
            }
        }
        val result = QuestValidator.validateZip(zipFile)
        assertTrue("Expected Valid but got $result", result is QuestValidator.Result.Valid)
    }

    @Test
    fun `zip missing required files returns Invalid`() {
        val zipFile = tmp.newFile("incomplete.zip")
        ZipOutputStream(zipFile.outputStream()).use { zos ->
            // Only 3 of 5 required files
            Constants.QUEST_REQUIRED_FILES.take(3).forEach { fname ->
                zos.putNextEntry(ZipEntry("${Constants.QUEST_FOLDER_NAME}/$fname"))
                zos.write("content".toByteArray())
                zos.closeEntry()
            }
        }
        val result = QuestValidator.validateZip(zipFile)
        assertTrue("Expected Invalid but got $result", result is QuestValidator.Result.Invalid)
    }

    @Test
    fun `zip without ULJM05800QST folder returns Invalid`() {
        val zipFile = tmp.newFile("wrong.zip")
        ZipOutputStream(zipFile.outputStream()).use { zos ->
            zos.putNextEntry(ZipEntry("SomeOtherFolder/ICON0.PNG"))
            zos.write("content".toByteArray())
            zos.closeEntry()
        }
        val result = QuestValidator.validateZip(zipFile)
        assertTrue(result is QuestValidator.Result.Invalid)
        assertFalse((result as QuestValidator.Result.Invalid).reason.isEmpty())
    }

    @Test
    fun `non-existent folder returns Invalid`() {
        val result = QuestValidator.validateFolder(File(tmp.root, "does_not_exist"))
        assertTrue(result is QuestValidator.Result.Invalid)
    }
}
