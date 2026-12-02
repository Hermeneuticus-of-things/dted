package com.dted.android

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.provider.Settings
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.Executors

class SettingsActivity : AppCompatActivity() {

    private lateinit var modelStatusText: TextView
    private lateinit var modelProgress: ProgressBar
    private lateinit var btnModelParakeet: Button
    private lateinit var btnModelTurbo: Button
    private lateinit var btnModelBase: Button
    private lateinit var btnImportUsb: Button
    private lateinit var btnThemeSystem: Button
    private lateinit var btnThemeLight: Button
    private lateinit var btnThemeDark: Button

    private val ioExecutor = Executors.newSingleThreadExecutor()
    @Volatile
    private var isBusy: Boolean = false

    private val importModelFilesLauncher =
        registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
            if (uris.isNullOrEmpty()) return@registerForActivityResult
            importLocalModelUris(uris)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        DtedPrefs.applyTheme(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        val root = findViewById<View>(R.id.settingsRoot)
        val basePad = (14 * resources.displayMetrics.density).toInt()
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(
                basePad + bars.left,
                basePad + bars.top,
                basePad + bars.right,
                basePad + bars.bottom,
            )
            insets
        }

        findViewById<Button>(R.id.btnBack).setOnClickListener { finish() }

        modelStatusText = findViewById(R.id.settingsModelStatus)
        modelProgress = findViewById(R.id.settingsModelProgress)
        btnModelParakeet = findViewById(R.id.btnModelParakeet)
        btnModelTurbo = findViewById(R.id.btnModelTurbo)
        btnModelBase = findViewById(R.id.btnModelBase)
        btnImportUsb = findViewById(R.id.btnSettingsImportUsb)

        btnThemeSystem = findViewById(R.id.btnThemeSystem)
        btnThemeLight = findViewById(R.id.btnThemeLight)
        btnThemeDark = findViewById(R.id.btnThemeDark)

        btnThemeSystem.setOnClickListener {
            DtedPrefs.setTheme(this, DtedPrefs.THEME_SYSTEM)
            refreshThemeButtons()
        }
        btnThemeLight.setOnClickListener {
            DtedPrefs.setTheme(this, DtedPrefs.THEME_LIGHT)
            refreshThemeButtons()
        }
        btnThemeDark.setOnClickListener {
            DtedPrefs.setTheme(this, DtedPrefs.THEME_DARK)
            refreshThemeButtons()
        }

        btnModelParakeet.setOnClickListener { onModelAction(OfflineModelManager.PARAKEET_TDT_V3) }
        btnModelTurbo.setOnClickListener { onModelAction(OfflineModelManager.WHISPER_TURBO) }
        btnModelBase.setOnClickListener { onModelAction(OfflineModelManager.WHISPER_BASE) }

        btnImportUsb.setOnClickListener {
            Toast.makeText(
                this,
                "Selectează fișierele modelului: encoder*.onnx, decoder*.onnx, (joiner*.onnx), *tokens.txt",
                Toast.LENGTH_LONG,
            ).show()
            importModelFilesLauncher.launch(arrayOf("*/*"))
        }

        findViewById<Button>(R.id.btnSettingsEnableIme).setOnClickListener {
            startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        }
        findViewById<Button>(R.id.btnSettingsPickIme).setOnClickListener {
            val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
            imm.showInputMethodPicker()
        }
        findViewById<Button>(R.id.btnSettingsAccessibility).setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }

        val chkCompact = findViewById<CheckBox>(R.id.chkCompactOnDictate)
        chkCompact.isChecked = DtedPrefs.isCompactOnDictate(this)
        chkCompact.setOnCheckedChangeListener { _, checked ->
            DtedPrefs.setCompactOnDictate(this, checked)
        }

        val chkReview = findViewById<CheckBox>(R.id.chkReviewMode)
        chkReview.isChecked = DtedPrefs.isReviewMode(this)
        chkReview.setOnCheckedChangeListener { _, checked ->
            DtedPrefs.setReviewMode(this, checked)
        }

        val chkHaptic = findViewById<CheckBox>(R.id.chkHaptic)
        chkHaptic.isChecked = DtedPrefs.isHapticEnabled(this)
        chkHaptic.setOnCheckedChangeListener { _, checked ->
            DtedPrefs.setHapticEnabled(this, checked)
        }

        val chkNumbers = findViewById<CheckBox>(R.id.chkNumberRow)
        chkNumbers.isChecked = DtedPrefs.isNumberRowEnabled(this)
        chkNumbers.setOnCheckedChangeListener { _, checked ->
            DtedPrefs.setNumberRowEnabled(this, checked)
        }

        val editTerms = findViewById<EditText>(R.id.editSettingsTerms)
        editTerms.setText(DtedPrefs.getTerms(this))
        findViewById<Button>(R.id.btnSaveTerms).setOnClickListener {
            DtedPrefs.setTerms(this, editTerms.text.toString())
            Toast.makeText(this, "Termenii au fost salvați.", Toast.LENGTH_SHORT).show()
        }

        refreshThemeButtons()
        refreshModelsUi()
    }

    private fun refreshThemeButtons() {
        val current = DtedPrefs.getTheme(this)
        btnThemeSystem.text = if (current == DtedPrefs.THEME_SYSTEM) "✓ Sistem" else "Sistem"
        btnThemeLight.text = if (current == DtedPrefs.THEME_LIGHT) "✓ Luminos" else "Luminos"
        btnThemeDark.text = if (current == DtedPrefs.THEME_DARK) "✓ Întunecat" else "Întunecat"
    }

    private fun refreshModelsUi() {
        val active = OfflineModelManager.findAnyInstalled(filesDir, DtedPrefs.getActiveModelId(this))
        modelStatusText.text = if (active != null) {
            "✓ Activ acum: ${active.spec.label}"
        } else {
            "Niciun model descărcat încă. Recomandăm Parakeet TDT v3 RO (465 MB)."
        }

        updateModelButton(btnModelParakeet, OfflineModelManager.PARAKEET_TDT_V3, active?.spec?.id)
        updateModelButton(btnModelTurbo, OfflineModelManager.WHISPER_TURBO, active?.spec?.id)
        updateModelButton(btnModelBase, OfflineModelManager.WHISPER_BASE, active?.spec?.id)
    }

    private fun updateModelButton(btn: Button, spec: OfflineModelManager.ModelSpec, activeId: String?) {
        val installed = OfflineModelManager.isModelReady(filesDir, spec)
        btn.text = when {
            installed && spec.id == activeId -> "✓ Activ"
            installed -> "Folosește"
            else -> "Descarcă"
        }
    }

    private fun onModelAction(spec: OfflineModelManager.ModelSpec) {
        if (isBusy) return
        if (OfflineModelManager.isModelReady(filesDir, spec)) {
            DtedPrefs.setActiveModelId(this, spec.id)
            LocalWhisperEngine.SharedRecognizer.release()
            refreshModelsUi()
            Toast.makeText(this, "Motor activ: ${spec.shortName}", Toast.LENGTH_SHORT).show()
            return
        }
        startModelDownload(spec)
    }

    private fun startModelDownload(spec: OfflineModelManager.ModelSpec) {
        isBusy = true
        setButtonsEnabled(false)
        modelProgress.visibility = View.VISIBLE
        modelProgress.progress = 0

        ioExecutor.execute {
            try {
                ModelDownloader.downloadAndExtract(filesDir, spec) { pct, msg ->
                    runOnUiThread {
                        modelProgress.progress = pct
                        modelStatusText.text = msg
                    }
                }
                DtedPrefs.setActiveModelId(this, spec.id)
                LocalWhisperEngine.SharedRecognizer.release()
                runOnUiThread {
                    modelProgress.visibility = View.GONE
                    refreshModelsUi()
                    Toast.makeText(this, "${spec.shortName} este gata și activ!", Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                runOnUiThread {
                    modelProgress.visibility = View.GONE
                    modelStatusText.text = "Eroare descărcare: ${e.message ?: "verifică conexiunea"}"
                }
            } finally {
                isBusy = false
                runOnUiThread { setButtonsEnabled(true) }
            }
        }
    }

    private fun importLocalModelUris(uris: List<Uri>) {
        if (isBusy) return
        isBusy = true
        setButtonsEnabled(false)
        modelStatusText.text = "Copiez fișierele modelului local…"

        ioExecutor.execute {
            try {
                val names = uris.mapNotNull { queryFileName(it) }
                val spec = when {
                    names.any { it.contains("joiner", ignoreCase = true) } -> OfflineModelManager.PARAKEET_TDT_V3
                    names.any { it.contains("turbo", ignoreCase = true) } -> OfflineModelManager.WHISPER_TURBO
                    else -> OfflineModelManager.WHISPER_BASE
                }
                val targetDir = OfflineModelManager.modelDirectory(filesDir, spec)
                targetDir.mkdirs()
                for (uri in uris) {
                    val name = queryFileName(uri) ?: continue
                    if (name.endsWith(".onnx") || name.endsWith("tokens.txt")) {
                        contentResolver.openInputStream(uri)?.use { input ->
                            FileOutputStream(File(targetDir, name)).use { out ->
                                input.copyTo(out, bufferSize = 64 * 1024)
                            }
                        }
                    }
                }
                DtedPrefs.setActiveModelId(this, spec.id)
                LocalWhisperEngine.SharedRecognizer.release()
                val ok = OfflineModelManager.isModelReady(filesDir, spec)
                runOnUiThread {
                    refreshModelsUi()
                    Toast.makeText(
                        this,
                        if (ok) "Model ${spec.shortName} importat și activ!" else "Lipsesc fișiere necesare.",
                        Toast.LENGTH_LONG,
                    ).show()
                }
            } catch (e: Exception) {
                runOnUiThread {
                    modelStatusText.text = "Eroare import: ${e.message ?: "necunoscută"}"
                }
            } finally {
                isBusy = false
                runOnUiThread { setButtonsEnabled(true) }
            }
        }
    }

    private fun queryFileName(uri: Uri): String? {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) return c.getString(idx)
            }
        }
        return DocumentsContract.getDocumentId(uri)?.substringAfterLast('/')
    }

    private fun setButtonsEnabled(enabled: Boolean) {
        btnModelParakeet.isEnabled = enabled
        btnModelTurbo.isEnabled = enabled
        btnModelBase.isEnabled = enabled
        btnImportUsb.isEnabled = enabled
    }
}
