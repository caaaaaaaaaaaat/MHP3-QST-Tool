package com.xiaoyi.mhp3qst.ui.dialog

import android.app.Dialog
import android.os.Bundle
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.DialogFragment
import com.xiaoyi.mhp3qst.R

/**
 * Bottom-sheet-style chooser for the import source: zip or folder.
 *
 * Reports the selection via [onSelected] as one of [ImportSource].
 */
class ImportSourceDialogFragment(
    private val onSelected: (ImportSource) -> Unit
) : DialogFragment() {

    enum class ImportSource { ZIP, FOLDER }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val items = arrayOf(
            getString(R.string.import_from_zip),
            getString(R.string.import_from_folder)
        )
        return AlertDialog.Builder(requireContext())
            .setTitle(R.string.fab_import)
            .setItems(items) { _, which ->
                onSelected(ImportSource.entries[which])
            }
            .setNegativeButton(R.string.cancel) { d, _ -> d.cancel() }
            .create()
    }
}
