package com.xiaoyi.mhp3qst.ui.settings

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import com.xiaoyi.mhp3qst.R
import com.xiaoyi.mhp3qst.util.LocaleHelper
import com.xiaoyi.mhp3qst.util.StorageHelper

class SettingsActivity : AppCompatActivity() {

    private val folderPickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            val path = resolveSafTreePath(uri)
            if (path != null) {
                StorageHelper.setPspRootPath(this, path)
                Toast.makeText(this, R.string.workspace_set_success, Toast.LENGTH_SHORT).show()
                // Refresh the fragment so it shows the new path.
                supportFragmentManager.beginTransaction()
                    .replace(R.id.settings_container, SettingsFragment())
                    .commit()
            } else {
                Toast.makeText(this, R.string.workspace_set_failed, Toast.LENGTH_LONG).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        setSupportActionBar(findViewById(R.id.toolbar))
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(R.id.settings_container, SettingsFragment())
                .commit()
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    /**
     * Resolve a SAF tree URI to a real filesystem path.
     */
    private fun resolveSafTreePath(uri: Uri): String? {
        val parts = uri.pathSegments
        val treeIdx = parts.indexOf("tree")
        if (treeIdx < 0 || treeIdx + 1 >= parts.size) return null
        val encoded = parts[treeIdx + 1]
        val decoded = Uri.decode(encoded)
        val storageSlot = if (decoded.startsWith("primary:")) {
            decoded.removePrefix("primary:")
        } else {
            "/$decoded"
        }
        return if (storageSlot.isNotEmpty()) {
            "${android.os.Environment.getExternalStorageDirectory().absolutePath}/$storageSlot"
        } else null
    }

    class SettingsFragment : PreferenceFragmentCompat() {
        override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
            setPreferencesFromResource(R.xml.preferences, rootKey)

            // Workspace path — show current path and open folder picker on tap.
            findPreference<Preference>("workspace_path")?.apply {
                val currentPath = StorageHelper.getPspRootPath(requireContext())
                summary = if (currentPath != null) {
                    "${getString(R.string.workspace_current_path)}: $currentPath"
                } else {
                    getString(R.string.workspace_prompt_message)
                }
                setOnPreferenceClickListener {
                    // Launch folder picker via the host Activity.
                    (activity as? SettingsActivity)?.folderPickerLauncher?.launch(null)
                    true
                }
            }

            findPreference<ListPreference>("app_language")?.apply {
                value = LocaleHelper.currentTag()
                setOnPreferenceChangeListener { _, newValue ->
                    LocaleHelper.applyLanguage(newValue as String)
                    true
                }
            }
        }
    }
}
