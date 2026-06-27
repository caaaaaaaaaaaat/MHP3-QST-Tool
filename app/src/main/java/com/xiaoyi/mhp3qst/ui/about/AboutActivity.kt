package com.xiaoyi.mhp3qst.ui.about

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.xiaoyi.mhp3qst.BuildConfig
import com.xiaoyi.mhp3qst.R

class AboutActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_about)
        setSupportActionBar(findViewById(R.id.toolbar))
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        // Version label: "v0.1" using versionName from build.gradle.
        val versionText = "v${BuildConfig.VERSION_NAME}"
        findViewById<TextView>(R.id.tv_version).text = versionText

        // Tap QQ to copy to clipboard.
        findViewById<TextView>(R.id.tv_qq).setOnClickListener {
            val qq = getString(R.string.author_qq)
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("QQ", qq))
            Toast.makeText(this, R.string.copy_to_clipboard, Toast.LENGTH_SHORT).show()
        }

        // Tap GitHub to open the link.
        findViewById<TextView>(R.id.tv_github).setOnClickListener {
            val url = getString(R.string.author_github)
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            try {
                startActivity(intent)
            } catch (e: Exception) {
                Toast.makeText(this, R.string.github_open_failed, Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }
}
