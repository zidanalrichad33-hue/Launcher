
package com.levi.launcher

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray

class MainActivity : Activity() {

    private val prefs by lazy {
        getSharedPreferences("levi_launcher", MODE_PRIVATE)
    }

    private val profiles = mutableListOf<String>()

    private val minecraftPackage = "com.mojang.minecraftpe"

    private lateinit var container: LinearLayout

    private val blue = 0xFF1976D2.toInt()
    private val dark = 0xFF17202A.toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        loadProfiles()
        showHome()
    }

    private fun createLayout(): LinearLayout {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 24, 24, 24)
            setBackgroundColor(0xFFF3F6FA.toInt())
        }

        val scroll = ScrollView(this)
        scroll.addView(root)

        setContentView(scroll)
        return root
    }

    private fun addTitle(parent: LinearLayout, text: String) {
        val title = TextView(this).apply {
            this.text = text
            textSize = 26f
            setTextColor(dark)
            gravity = Gravity.CENTER
            setPadding(8, 20, 8, 20)
        }

        parent.addView(
            title,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
    }

    private fun addText(parent: LinearLayout, text: String) {
        val view = TextView(this).apply {
            this.text = text
            textSize = 15f
            setTextColor(dark)
            setPadding(8, 10, 8, 10)
        }

        parent.addView(view)
    }

    private fun addButton(
        parent: LinearLayout,
        text: String,
        action: () -> Unit
    ) {
        val button = Button(this).apply {
            this.text = text
            setOnClickListener { action() }
        }

        val params = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )

        params.setMargins(0, 7, 0, 7)
        parent.addView(button, params)
    }

    private fun showHome() {
        container = createLayout()

        addTitle(container, "LEVI LAUNCHER")

        addText(
            container,
            "Independent Minecraft Launcher\nVersion 1.0.0"
        )

        addButton(container, "PLAY MINECRAFT") {
            launchMinecraft()
        }

        addButton(container, "PROFILE MANAGER") {
            showProfiles()
        }

        addButton(container, "BACKUP PROFILES") {
            backupProfiles()
        }

        addButton(container, "RESTORE PROFILES") {
            restoreProfiles()
        }

        addButton(container, "SYSTEM CHECK") {
            showSystemCheck()
        }

        addButton(container, "APP INFORMATION") {
            showAppInfo()
        }
    }

    private fun launchMinecraft() {
        val launchIntent =
            packageManager.getLaunchIntentForPackage(minecraftPackage)

        if (launchIntent != null) {
            startActivity(launchIntent)
        } else {
            Toast.makeText(
                this,
                "Minecraft tidak ditemukan. Install Minecraft terlebih dahulu.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun loadProfiles() {
        profiles.clear()

        val saved = prefs.getStringSet("profiles", emptySet())
            ?: emptySet()

        profiles.addAll(saved)
    }

    private fun saveProfiles() {
        prefs.edit()
            .putStringSet("profiles", profiles.toSet())
            .apply()
    }

    private fun showProfiles() {
        container = createLayout()

        addTitle(container, "PROFILE MANAGER")

        addButton(container, "ADD NEW PROFILE") {
            addProfile()
        }

        if (profiles.isEmpty()) {
            addText(container, "Belum ada profile.")
        } else {
            profiles.forEach { profile ->
                addText(container, "• $profile")

                addButton(container, "DELETE $profile") {
                    confirmDelete(profile)
                }
            }
        }

        addButton(container, "BACK") {
            showHome()
        }
    }

    private fun addProfile() {
        val input = EditText(this).apply {
            hint = "Nama profile"
            setSingleLine(true)
        }

        AlertDialog.Builder(this)
            .setTitle("Create Profile")
            .setView(input)
            .setPositiveButton("SAVE") { _, _ ->
                val name = input.text.toString().trim()

                if (name.isBlank()) {
                    toast("Nama profile tidak boleh kosong")
                } else if (name.length > 32) {
                    toast("Nama maksimal 32 karakter")
                } else if (profiles.contains(name)) {
                    toast("Profile sudah ada")
                } else if (profiles.size >= 100) {
                    toast("Maksimal 100 profile")
                } else {
                    profiles.add(name)
                    saveProfiles()
                    showProfiles()
                    toast("Profile berhasil dibuat")
                }
            }
            .setNegativeButton("CANCEL", null)
            .show()
    }

    private fun confirmDelete(name: String) {
        AlertDialog.Builder(this)
            .setTitle("Delete Profile")
            .setMessage("Hapus profile \"$name\"?")
            .setPositiveButton("DELETE") { _, _ ->
                profiles.remove(name)
                saveProfiles()
                showProfiles()
                toast("Profile dihapus")
            }
            .setNegativeButton("CANCEL", null)
            .show()
    }

    private fun backupProfiles() {
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/json"
            putExtra(
                Intent.EXTRA_TITLE,
                "levi_profiles_backup.json"
            )
        }

        startActivityForResult(intent, 100)
    }

    private fun restoreProfiles() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/json"
        }

        startActivityForResult(intent, 101)
    }

    private fun handleBackup(uri: Uri) {
        try {
            val json = JSONArray()

            profiles.forEach { json.put(it) }

            contentResolver.openOutputStream(uri)?.use {
                it.write(json.toString(2).toByteArray(Charsets.UTF_8))
            } ?: throw Exception("Tidak dapat membuka file")

            toast("Backup berhasil disimpan")
        } catch (e: Exception) {
            toast("Backup gagal: ${e.message}")
        }
    }

    private fun handleRestore(uri: Uri) {
        try {
            val content = contentResolver.openInputStream(uri)?.use {
                val bytes = it.readBytes()

                if (bytes.size > 1024 * 1024) {
                    throw Exception("File terlalu besar")
                }

                String(bytes, Charsets.UTF_8)
            } ?: throw Exception("Tidak dapat membaca file")

            val json = JSONArray(content)

            if (json.length() > 100) {
                throw Exception("Maksimal 100 profile")
            }

            val restored = mutableListOf<String>()

            for (i in 0 until json.length()) {
                val name = json.optString(i).trim()

                if (name.isBlank() || name.length > 32) {
                    throw Exception("Nama profile tidak valid")
                }

                if (restored.contains(name)) {
                    throw Exception("Ada nama profile duplikat")
                }

                restored.add(name)
            }

            AlertDialog.Builder(this)
                .setTitle("Restore Profiles")
                .setMessage(
                    "Restore ${restored.size} profile? Profile lama akan diganti."
                )
                .setPositiveButton("RESTORE") { _, _ ->
                    profiles.clear()
                    profiles.addAll(restored)
                    saveProfiles()
                    showProfiles()
                    toast("Restore berhasil")
                }
                .setNegativeButton("CANCEL", null)
                .show()

        } catch (e: Exception) {
            toast("Restore gagal: ${e.message}")
        }
    }

    @Deprecated("Uses activity result API for compatibility")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        super.onActivityResult(requestCode, resultCode, data)

        if (resultCode != RESULT_OK) return

        val uri = data?.data ?: return

        when (requestCode) {
            100 -> handleBackup(uri)
            101 -> handleRestore(uri)
        }
    }

    private fun showSystemCheck() {
        container = createLayout()

        addTitle(container, "SYSTEM CHECK")

        addText(
            container,
            "Android: ${android.os.Build.VERSION.RELEASE}"
        )

        addText(
            container,
            "SDK: ${android.os.Build.VERSION.SDK_INT}"
        )

        addText(
            container,
            "Manufacturer: ${android.os.Build.MANUFACTURER}"
        )

        addText(
            container,
            "Model: ${android.os.Build.MODEL}"
        )

        addText(
            container,
            "Supported ABIs: ${
                android.os.Build.SUPPORTED_ABIS.joinToString()
            }"
        )

        val installed =
            try {
                packageManager.getApplicationInfo(
                    minecraftPackage,
                    0
                )
                true
            } catch (_: Exception) {
                false
            }

        addText(
            container,
            "Minecraft: ${if (installed) "Installed" else "Not installed"}"
        )

        addButton(container, "BACK") {
            showHome()
        }
    }

    private fun showAppInfo() {
        container = createLayout()

        addTitle(container, "APP INFORMATION")

        addText(container, "Application: LeviLauncher")
        addText(container, "Version: 1.0.0")
        addText(container, "Package: com.levi.launcher")
        addText(container, "Minimum Android: 6.0")
        addText(container, "Features: Profile Manager, Backup, Restore")
        addText(container, "X-Ray: Not included")

        addButton(container, "BACK") {
            showHome()
        }
    }

    private fun toast(message: String) {
        Toast.makeText(
            this,
            message,
            Toast.LENGTH_SHORT
        ).show()
    }
}
