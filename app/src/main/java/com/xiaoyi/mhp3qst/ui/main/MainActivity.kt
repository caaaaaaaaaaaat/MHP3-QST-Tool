package com.xiaoyi.mhp3qst.ui.main

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment

import android.provider.Settings
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.xiaoyi.mhp3qst.Constants
import com.xiaoyi.mhp3qst.R
import com.xiaoyi.mhp3qst.data.Quest
import com.xiaoyi.mhp3qst.data.QuestRepository
import com.xiaoyi.mhp3qst.databinding.ActivityMainBinding
import com.xiaoyi.mhp3qst.ui.about.AboutActivity
import com.xiaoyi.mhp3qst.ui.dialog.ImportSourceDialogFragment
import com.xiaoyi.mhp3qst.ui.dialog.NameDialogFragment
import com.xiaoyi.mhp3qst.ui.settings.SettingsActivity
import com.xiaoyi.mhp3qst.util.FileUtils
import com.xiaoyi.mhp3qst.util.LocaleHelper
import com.xiaoyi.mhp3qst.util.QuestValidator
import com.xiaoyi.mhp3qst.util.StorageHelper
import com.xiaoyi.mhp3qst.util.ZipUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Main launcher activity — quest list, import, activate, export, delete.
 *
 * IMPORT ARCHITECTURE (no race):
 * 1. IO coroutine copies/validates the source, returning (questFolder, tempRoot).
 * 2. The tempRoot is kept alive — the name dialog owns its cleanup.
 * 3. `askNameThenImport(questFolder, tempRoot)` shows the dialog.
 * 4. On confirm: `addQuestFromFolder(questFolder, ...)` → cleanup(tempRoot).
 *    On cancel/back: cleanup(tempRoot).
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val repo: QuestRepository by lazy { QuestRepository.get(this) }

    /** Key for one-shot "workspace quest exists" toast (persisted across rotations). */
    private val PREF_WORKSPACE_QUEST_NOTIFIED = "workspace_quest_notified"

    /** Whether we have already shown the workspace-quest-exists toast this launch. */
    private var workspaceQuestNotified: Boolean
        get() = getSharedPreferences(Constants.PREFS_NAME, MODE_PRIVATE)
            .getBoolean(PREF_WORKSPACE_QUEST_NOTIFIED, false)
        set(value) = getSharedPreferences(Constants.PREFS_NAME, MODE_PRIVATE)
            .edit().putBoolean(PREF_WORKSPACE_QUEST_NOTIFIED, value).apply()

    private val adapter: QuestsAdapter by lazy {
        QuestsAdapter(object : QuestsAdapter.Callbacks {
            override fun onActivate(quest: Quest) = activateQuest(quest)
            override fun onExport(quest: Quest) = exportQuest(quest)
            override fun onDelete(quest: Quest) = deleteQuest(quest)
        })
    }

    // ---- SAF / permission launchers ----

    private val openZipLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) onZipPicked(uri)
    }

    private val openFolderLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) onFolderPicked(uri)
    }

    private val manageStorageLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        refreshList()
    }

    private val workspaceFolderLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            // Resolve the picked tree URI to a filesystem path and save it.
            val doc = androidx.documentfile.provider.DocumentFile.fromTreeUri(this, uri)
            if (doc != null && doc.isDirectory) {
                val path = resolveSafTreePath(uri)
                if (path != null) {
                    StorageHelper.setPspRootPath(this, path)
                    Toast.makeText(this, R.string.workspace_set_success, Toast.LENGTH_SHORT).show()
                    refreshList()
                } else {
                    Toast.makeText(this, R.string.workspace_set_failed, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    /**
     * Resolve a SAF tree URI to a real filesystem path.
     * SAF URIs look like content://com.android.externalstorage.documents/tree/primary%3APSP%2FSAVEDATA
     */
    private fun resolveSafTreePath(uri: Uri): String? {
        val docId = try {
            androidx.documentfile.provider.DocumentFile.fromTreeUri(this, uri)?.uri?.toString()
        } catch (_: Exception) { null } ?: return null
        // Extract filesystem path from the URI
        val parts = uri.pathSegments
        val treeIdx = parts.indexOf("tree")
        if (treeIdx < 0 || treeIdx + 1 >= parts.size) return null
        val encoded = parts[treeIdx + 1]
        // Decode: "primary:PSP/SAVEDATA" → "/storage/emulated/0/PSP/SAVEDATA"
        val decoded = Uri.decode(encoded)
        val storageSlot = if (decoded.startsWith("primary:")) {
            decoded.removePrefix("primary:")
        } else {
            // External SD card: the path format is different
            "/$decoded"
        }
        return if (storageSlot.isNotEmpty()) {
            "${Environment.getExternalStorageDirectory().absolutePath}/$storageSlot"
        } else null
    }

    // ---- lifecycle ----

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LocaleHelper.ensureInitialLocale(this)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)

        binding.rvQuests.layoutManager = LinearLayoutManager(this)
        binding.rvQuests.adapter = adapter

        binding.fabImport.setOnClickListener {
            showImportSourceChooser()
        }

        // Request storage permission at startup.
        if (!StorageHelper.hasStoragePermission(this)) {
            requestStoragePermission()
        }

        // First launch: try to auto-detect PSP root directory.
        if (StorageHelper.getPspRootPath(this) == null) {
            val detected = StorageHelper.autoDetectPspRoot()
            if (detected != null) {
                StorageHelper.setPspRootPath(this, detected)
                Toast.makeText(this, R.string.workspace_auto_detected, Toast.LENGTH_LONG).show()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshList()
        // No PSP root path set → prompt user to select the PSP folder.
        if (StorageHelper.getPspRootPath(this) == null) {
            promptSelectPspRoot()
        }
    }

    /**
     * Show a dialog asking the user to pick the PSP root directory.
     * This is called when no PSP path is configured.
     */
    private fun promptSelectPspRoot() {
        val dialog = AlertDialog.Builder(this)
            .setTitle(R.string.workspace_prompt_title)
            .setMessage(R.string.workspace_prompt_message)
            .setPositiveButton(R.string.workspace_prompt_select) { _, _ ->
                workspaceFolderLauncher.launch(null)
            }
            .setNegativeButton(R.string.cancel) { d, _ -> d.dismiss() }
            .setCancelable(false)
            .show()
    }

    override fun onCreateOptionsMenu(menu: android.view.Menu): Boolean {
        menuInflater.inflate(R.menu.menu_main, menu)
        return true
    }

    override fun onOptionsItemSelected(item: android.view.MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_import -> {
                showImportSourceChooser()
                true
            }
            R.id.action_settings -> {
                startActivity(Intent(this, SettingsActivity::class.java))
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    // ---- list refresh ----

    private fun refreshList() {
        val quests = repo.listQuests()
        adapter.submitList(quests)
        binding.emptyView.visibility = if (quests.isEmpty()) View.VISIBLE else View.GONE
        binding.rvQuests.visibility = if (quests.isEmpty()) View.GONE else View.VISIBLE

        // One-shot prompt: if the workspace holds a quest the app didn't place,
        // inform the user once that a quest exists (without naming it).
        val wsDir = StorageHelper.workspaceQuestDir(this)
        if (!workspaceQuestNotified
            && wsDir != null && wsDir.exists()
            && !repo.isWorkspaceManaged()
        ) {
            Toast.makeText(this, R.string.workspace_quest_exists, Toast.LENGTH_SHORT).show()
            workspaceQuestNotified = true
        }
    }

    // ---- import source chooser ----

    private fun showImportSourceChooser() {
        if (!ensureStoragePermission()) return
        ImportSourceDialogFragment { source ->
            when (source) {
                ImportSourceDialogFragment.ImportSource.ZIP ->
                    openZipLauncher.launch(arrayOf("application/zip", "application/octet-stream"))
                ImportSourceDialogFragment.ImportSource.FOLDER ->
                    openFolderLauncher.launch(null)
            }
        }.show(supportFragmentManager, "importSource")
    }

    // ---- zip import ----

    private fun onZipPicked(uri: Uri) {
        showLoading(true)
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                val tmpZip = File.createTempFile("import_quest", ".zip", cacheDir)
                try {
                    contentResolver.openInputStream(uri)?.use { input ->
                        tmpZip.outputStream().use { input.copyTo(it) }
                    } ?: return@withContext null

                    val result = QuestValidator.validateZip(tmpZip)
                    if (result is QuestValidator.Result.Invalid) return@withContext null

                    val tmpExtract = File(cacheDir, "extract_${System.currentTimeMillis()}")
                        .apply { mkdirs() }
                    val questFolder = try {
                        ZipUtils.extractQuestZip(tmpZip, tmpExtract)
                    } catch (_: Exception) {
                        FileUtils.deleteRecursivelySafe(tmpExtract)
                        return@withContext null
                    }

                    val folderResult = QuestValidator.validateQuestFolder(questFolder)
                    if (folderResult is QuestValidator.Result.Invalid) {
                        FileUtils.deleteRecursivelySafe(tmpExtract)
                        return@withContext null
                    }

                    // Return (questFolder, tmpExtract). tempRoot = tmpExtract, stays alive.
                    Pair(questFolder, tmpExtract)
                } catch (e: Exception) {
                    null
                } finally {
                    runCatching { tmpZip.delete() }
                }
            }
            showLoading(false)
            if (result != null) {
                askNameThenImport(result.first, result.second)
            } else {
                Toast.makeText(this@MainActivity, R.string.invalid_quest_file, Toast.LENGTH_SHORT).show()
            }
        }
    }

    // ---- folder import ----

    private fun onFolderPicked(uri: Uri) {
        showLoading(true)
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                val tmpRoot = File(cacheDir, "import_folder_${System.currentTimeMillis()}")
                    .apply { mkdirs() }
                try {
                    val tree = DocumentFile.fromTreeUri(this@MainActivity, uri)
                        ?: return@withContext null

                    // If the picked folder IS ULJM05800QST, copy its children into
                    // a ULJM05800QST subfolder so validation finds the expected structure.
                    if (tree.name?.equals(Constants.QUEST_FOLDER_NAME, ignoreCase = true) == true) {
                        val sub = File(tmpRoot, Constants.QUEST_FOLDER_NAME).apply { mkdirs() }
                        copyDocumentTree(tree, sub)
                    } else {
                        copyDocumentTree(tree, tmpRoot)
                    }

                    val vr = QuestValidator.validateFolder(tmpRoot)
                    if (vr is QuestValidator.Result.Invalid) {
                        FileUtils.deleteRecursivelySafe(tmpRoot)
                        return@withContext null
                    }
                    val questFolder = (vr as QuestValidator.Result.Valid).questFolder
                    Pair(questFolder, tmpRoot)
                } catch (e: Exception) {
                    e.printStackTrace()
                    FileUtils.deleteRecursivelySafe(tmpRoot)
                    null
                }
            }
            showLoading(false)
            if (result != null) {
                askNameThenImport(result.first, result.second)
            } else {
                Toast.makeText(this@MainActivity, R.string.invalid_quest_file, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun copyDocumentTree(docFile: DocumentFile, dest: File) {
        if (docFile.isDirectory) {
            dest.mkdirs()
            docFile.listFiles().forEach { child ->
                copyDocumentTree(child, File(dest, child.name ?: "unnamed"))
            }
        } else {
            dest.parentFile?.mkdirs()
            contentResolver.openInputStream(docFile.uri)?.use { input ->
                dest.outputStream().use { input.copyTo(it) }
            }
        }
    }

    // ---- name dialog + import persistence ----

    /**
     * Show the name-input dialog. On confirm → persist the quest and clean up
     * [tempRoot]. On cancel/back → clean up [tempRoot].
     */
    private fun askNameThenImport(questFolder: File, tempRoot: File) {
        val existing = repo.listQuests().map { it.name }.toSet()
        NameDialogFragment(
            title = getString(R.string.enter_quest_name),
            hint = getString(R.string.quest_name_hint),
            existingNames = existing,
            onNameEntered = { rawName ->
                val name = rawName.trim()
                if (name.isBlank()) {
                    Toast.makeText(this, R.string.quest_name_hint, Toast.LENGTH_SHORT).show()
                    return@NameDialogFragment
                }
                if (repo.nameExists(name)) {
                    Toast.makeText(this, R.string.name_already_exists, Toast.LENGTH_SHORT).show()
                    return@NameDialogFragment
                }
                showLoading(true)
                lifecycleScope.launch {
                    val ok = withContext(Dispatchers.IO) {
                        runCatching {
                            repo.addQuestFromFolder(questFolder, name)
                            true
                        }.getOrDefault(false)
                    }.also {
                        // Clean up the temp folder regardless of OK/FAIL.
                        withContext(Dispatchers.IO) { FileUtils.deleteRecursivelySafe(tempRoot) }
                    }
                    showLoading(false)
                    if (ok) {
                        Toast.makeText(this@MainActivity, R.string.import_success, Toast.LENGTH_SHORT).show()
                        refreshList()
                    } else {
                        Toast.makeText(this@MainActivity, R.string.error_generic, Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onCancelled = {
                // User cancelled — clean up the temp folder.
                lifecycleScope.launch(Dispatchers.IO) {
                    FileUtils.deleteRecursivelySafe(tempRoot)
                }
            }
        ).show(supportFragmentManager, "nameDialog")
    }

    // ---- activate (switch) ----

    private fun activateQuest(quest: Quest) {
        if (!ensureStoragePermission()) return
        showLoading(true)
        lifecycleScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val ws = StorageHelper.workspaceQuestDir(this@MainActivity)
                        ?: return@runCatching false
                    if (StorageHelper.isGameSavePath(this@MainActivity, ws)) return@runCatching false
                    if (ws.exists()) FileUtils.deleteRecursivelySafe(ws)
                    ws.mkdirs()
                    val src = File(repo.managedDir(quest.dirName), Constants.QUEST_FOLDER_NAME)
                    FileUtils.copyDirectory(src, ws)
                    repo.setActive(quest.dirName)
                    repo.markWorkspaceManaged(true)
                    workspaceQuestNotified = true
                    true
                }.getOrDefault(false)
            }
            showLoading(false)
            if (ok) {
                Toast.makeText(this@MainActivity, R.string.activate_success, Toast.LENGTH_SHORT).show()
                refreshList()
            } else {
                Toast.makeText(this@MainActivity, R.string.activate_failed, Toast.LENGTH_SHORT).show()
            }
        }
    }

    // ---- export ----

    private fun exportQuest(quest: Quest) {
        showLoading(true)
        lifecycleScope.launch {
            val shareIntent = withContext(Dispatchers.IO) {
                runCatching {
                    val src = File(repo.managedDir(quest.dirName), Constants.QUEST_FOLDER_NAME)
                    val safeZipName = FileUtils.sanitizeFileName(quest.name) + ".zip"
                    val outFile = File(StorageHelper.exportsDir(this@MainActivity), safeZipName)
                    ZipUtils.zipQuestFolder(src, outFile)
                    val uri = androidx.core.content.FileProvider.getUriForFile(
                        this@MainActivity,
                        "${packageName}.fileprovider",
                        outFile
                    )
                    Intent(Intent.ACTION_SEND).apply {
                        type = "application/zip"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                }.getOrNull()
            }
            showLoading(false)
            if (shareIntent != null) {
                startActivity(Intent.createChooser(shareIntent, getString(R.string.action_export)))
            } else {
                Toast.makeText(this@MainActivity, R.string.export_failed, Toast.LENGTH_SHORT).show()
            }
        }
    }

    // ---- delete ----

    private fun deleteQuest(quest: Quest) {
        val msgRes = if (quest.isActive) R.string.confirm_delete_active else R.string.confirm_delete
        AlertDialog.Builder(this)
            .setMessage(msgRes)
            .setPositiveButton(R.string.confirm) { _, _ ->
                showLoading(true)
                lifecycleScope.launch {
                    val ok = withContext(Dispatchers.IO) {
                        runCatching {
                            if (quest.isActive) {
                                val ws = StorageHelper.workspaceQuestDir(this@MainActivity)
                                if (ws != null && ws.exists() && !StorageHelper.isGameSavePath(this@MainActivity, ws)) {
                                    FileUtils.deleteRecursivelySafe(ws)
                                }
                                repo.markWorkspaceManaged(false)
                                workspaceQuestNotified = false
                            }
                            repo.deleteQuest(quest.dirName)
                            true
                        }.getOrDefault(false)
                    }
                    showLoading(false)
                    if (ok) {
                        Toast.makeText(this@MainActivity, R.string.delete_success, Toast.LENGTH_SHORT).show()
                        refreshList()
                    } else {
                        Toast.makeText(this@MainActivity, R.string.error_generic, Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .setNegativeButton(R.string.cancel) { d, _ -> d.cancel() }
            .show()
    }

    // ---- permissions ----

    private fun ensureStoragePermission(): Boolean {
        return if (StorageHelper.hasStoragePermission(this)) {
            true
        } else {
            requestStoragePermission()
            false
        }
    }

    private fun requestStoragePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            AlertDialog.Builder(this)
                .setMessage(R.string.grant_all_files_access)
                .setPositiveButton(R.string.go_to_settings) { _, _ ->
                    val intent = Intent(
                        Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                    manageStorageLauncher.launch(intent)
                }
                .setNegativeButton(R.string.cancel) { d, _ ->
                    d.dismiss()
                    Toast.makeText(this, R.string.permission_required, Toast.LENGTH_LONG).show()
                }
                .show()
        } else {
            requestPermissions(
                arrayOf(
                    android.Manifest.permission.READ_EXTERNAL_STORAGE,
                    android.Manifest.permission.WRITE_EXTERNAL_STORAGE
                ), 1001
            )
        }
    }

    // ---- loading UI ----

    private fun showLoading(show: Boolean) {
        binding.loadingView.visibility = if (show) View.VISIBLE else View.GONE
    }
}
