package com.xiaoyi.mhp3qst.ui.dialog

import android.app.Dialog
import android.content.DialogInterface
import android.os.Bundle
import android.text.InputType
import android.widget.EditText
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.DialogFragment
import com.xiaoyi.mhp3qst.R

/**
 * A simple text-input dialog for the user to name an imported quest.
 *
 * Pass [existingNames] so the dialog can reject duplicates. The result is
 * delivered via [onNameEntered]. If the user hits back or taps outside the
 * dialog, [onCancelled] is invoked so the caller can clean up resources.
 */
class NameDialogFragment(
    private val title: String,
    private val hint: String,
    private val existingNames: Set<String>,
    private val onNameEntered: (String) -> Unit,
    private val onCancelled: () -> Unit = {}
) : DialogFragment() {

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val context = requireContext()
        val input = EditText(context).apply {
            inputType = InputType.TYPE_CLASS_TEXT
            hint = hint
            setSingleLine(true)
            setPadding(48, 24, 48, 24)
        }
        val builder = AlertDialog.Builder(context)
            .setTitle(title)
            .setView(input)
            .setPositiveButton(R.string.confirm) { _, _ ->
                val name = input.text.toString().trim()
                onNameEntered(name)
            }
            .setNegativeButton(R.string.cancel) { d, _ ->
                onCancelled()
                d.dismiss()
            }
        return builder.create()
    }

    override fun onCancel(dialog: DialogInterface) {
        super.onCancel(dialog)
        onCancelled()
    }
}
