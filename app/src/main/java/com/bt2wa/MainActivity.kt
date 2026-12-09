package com.bt2wa

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import android.text.InputType
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var numberBox: EditText
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (16 * resources.displayMetrics.density).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }

        root.addView(text("بلوتوث إلى واتساب", 24f, true))
        root.addView(text("كل ملف يصلك بالبلوتوث يُفتح مباشرة في واتساب جاهزًا للإرسال إلى الرقم الذي تحدده.", 15f, false))

        root.addView(text("\nرقم واتساب المستلم (مع رمز الدولة، مثال: 9647701234567):", 15f, false))
        numberBox = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_PHONE
            hint = "9647XXXXXXXXX"
            setText(Prefs.number(this@MainActivity))
        }
        root.addView(numberBox)

        root.addView(button("حفظ الرقم وبدء التشغيل") { saveAndStart() })
        root.addView(button("1) السماح بالوصول إلى الملفات") { askFiles() })
        root.addView(button("2) السماح بالإشعارات") { askNotifications() })
        root.addView(button("3) فتح واتساب تلقائيًا (اختياري)") { askOverlay() })
        root.addView(button("إيقاف الخدمة") { stopForward() })

        status = text("", 15f, false)
        root.addView(status)

        setContentView(ScrollView(this).apply { addView(root) })
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun saveAndStart() {
        val digits = numberBox.text.toString().filter { it.isDigit() }
        if (digits.length < 8) {
            Toast.makeText(this, "اكتب الرقم كاملًا مع رمز الدولة", Toast.LENGTH_LONG).show()
            return
        }
        Prefs.setNumber(this, digits)
        Prefs.setEnabled(this, true)
        startForegroundService(Intent(this, ForwardService::class.java))
        refresh()
    }

    private fun stopForward() {
        Prefs.setEnabled(this, false)
        stopService(Intent(this, ForwardService::class.java))
        refresh()
    }

    private fun hasAllFiles(): Boolean =
        if (Build.VERSION.SDK_INT >= 30) Environment.isExternalStorageManager()
        else checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED

    private fun askFiles() {
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                )
            } catch (_: Exception) {
                startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            }
        } else {
            requestPermissions(arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE), 1)
        }
    }

    private fun askNotifications() {
        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 2)
        } else {
            Toast.makeText(this, "الإشعارات مسموحة تلقائيًا", Toast.LENGTH_SHORT).show()
        }
    }

    private fun askOverlay() {
        startActivity(
            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
        )
    }

    private fun refresh() {
        val nm = getSystemService(NotificationManager::class.java)
        val notif = if (Build.VERSION.SDK_INT >= 33)
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        else nm.areNotificationsEnabled()
        val folder = Prefs.bluetoothDirs().firstOrNull { it.exists() }
        val sb = StringBuilder("\nالحالة:\n")
        sb.append("• الخدمة: ").append(if (Prefs.enabled(this)) "تعمل ✅" else "متوقفة ⛔").append('\n')
        sb.append("• الرقم: ").append(Prefs.number(this).ifEmpty { "لم يُحفظ" }).append('\n')
        sb.append("• الوصول للملفات: ").append(if (hasAllFiles()) "مسموح ✅" else "غير مسموح ❌").append('\n')
        sb.append("• الإشعارات: ").append(if (notif) "مسموحة ✅" else "غير مسموحة ❌").append('\n')
        sb.append("• الفتح التلقائي: ").append(if (Settings.canDrawOverlays(this)) "مفعّل ✅" else "غير مفعّل (ستضغط الإشعار)").append('\n')
        sb.append("• مجلد البلوتوث: ").append(folder?.absolutePath ?: "لم يُنشأ بعد (يُنشأ عند وصول أول ملف)")
        status.text = sb.toString()
    }

    private fun text(s: String, size: Float, bold: Boolean) = TextView(this).apply {
        text = s
        textSize = size
        if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
    }

    private fun button(label: String, onClick: () -> Unit) = Button(this).apply {
        text = label
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        setOnClickListener { onClick() }
    }
}
