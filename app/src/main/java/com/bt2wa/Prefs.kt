package com.bt2wa

import android.content.Context
import android.os.Environment
import java.io.File

object Prefs {
    private fun sp(c: Context) = c.getSharedPreferences("bt2wa", Context.MODE_PRIVATE)

    fun number(c: Context): String = sp(c).getString("number", "") ?: ""

    fun setNumber(c: Context, v: String) {
        sp(c).edit().putString("number", v).apply()
    }

    fun enabled(c: Context): Boolean = sp(c).getBoolean("enabled", false)

    fun setEnabled(c: Context, v: Boolean) {
        sp(c).edit().putBoolean("enabled", v).apply()
    }

    /** Folders where Android saves files received over Bluetooth. */
    fun bluetoothDirs(): List<File> {
        val root = Environment.getExternalStorageDirectory()
        return listOf(
            File(root, "Download"),
            File(root, "Download/Bluetooth"),
            File(root, "Bluetooth"),
            File(root, "Downloads/Bluetooth"),
            File(root, "Documents/Bluetooth")
        )
    }
}
