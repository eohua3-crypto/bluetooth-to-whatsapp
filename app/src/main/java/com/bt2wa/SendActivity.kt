package com.bt2wa

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File

/** Invisible activity: opens WhatsApp on the saved number with the file attached. */
class SendActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            send()
        } catch (e: Exception) {
            Toast.makeText(this, "تعذّر فتح واتساب: " + e.message, Toast.LENGTH_LONG).show()
        }
        finish()
    }

    private fun send() {
        val path = intent.getStringExtra("path")
        val digits = Prefs.number(this).filter { it.isDigit() }
        if (path == null || digits.isEmpty()) return
        val f = File(path)
        if (!f.exists()) {
            Toast.makeText(this, "الملف لم يعد موجودًا", Toast.LENGTH_SHORT).show()
            return
        }
        val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", f)
        val ext = f.extension.lowercase()
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"

        val pkg = listOf("com.whatsapp", "com.whatsapp.w4b").firstOrNull { installed(it) }
        if (pkg == null) {
            Toast.makeText(this, "واتساب غير مثبّت على هذا الجهاز", Toast.LENGTH_LONG).show()
            return
        }

        val i = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra("jid", "$digits@s.whatsapp.net")
            setPackage(pkg)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(i)
    }

    private fun installed(pkg: String): Boolean =
        try {
            packageManager.getPackageInfo(pkg, 0)
            true
        } catch (_: Exception) {
            false
        }
}
