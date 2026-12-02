package com.dted.android

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private lateinit var editor: EditText
    private lateinit var partialText: TextView
    private lateinit var statusText: TextView
    private lateinit var modelStatusText: TextView
    private lateinit var modelProgress: ProgressBar
    private lateinit var btnDictate: Button
    private lateinit var btnBubble: Button
    private lateinit var btnDownloadBase: Button
    private lateinit var btnDownloadTurbo: Button
    private lateinit var btnImportUsb: Button
    private lateinit var engine: LocalWhisperEngine

    private val ioExecutor = Executors.newSingleThreadExecutor()
    @Volatile
    private var isDownloadingModel: Boolean = false

    private val micPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                engine.start()
            } else {
                statusText.text = "Permisiunea de microfon este necesară pentru dictare."
            }
        }

    /**
     * Permite importul fișierelor modelului Whisper ONNX direct de pe telefon / USB
     * (fără internet): selectezi fișierele encoder*.onnx, decoder*.onnx, *tokens.txt.
     */
    private val importModelFilesLauncher =
        registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
            if (uris.isNullOrEmpty()) return@registerForActivityResult
            importLocalModelUris(uris)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val root = findViewById<View>(R.id.mainRoot)
        val basePad = (12 * resources.displayMetrics.density).toInt()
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

        editor = findViewById(R.id.editorText)
        partialText = findViewById(R.id.partialText)
        statusText = findViewById(R.id.statusText)
        modelStatusText = findViewById(R.id.modelStatusText)
        modelProgress = findViewById(R.id.modelProgress)
        btnDictate = findViewById(R.id.btnDictate)
        btnBubble = findViewById(R.id.btnBubble)
        btnDownloadBase = findViewById(R.id.btnDownloadBase)
        btnDownloadTurbo = findViewById(R.id.btnDownloadTurbo)
        btnImportUsb = findViewById(R.id.btnImportUsb)

        val prefs = getSharedPreferences("dted_prefs", Context.MODE_PRIVATE)
        editor.setText(prefs.getString("draft_text", "").orEmpty())
        editor.setSelection(editor.text.length)
        editor.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                prefs.edit().putString("draft_text", s?.toString().orEmpty()).apply()
            }
        })

        engine = LocalWhisperEngine(
            context = this,
            onPartial = { partial ->
                if (partial.isEmpty()) {
                    partialText.visibility = View.GONE
                    partialText.text = ""
                } else {
                    partialText.visibility = View.VISIBLE
                    partialText.text = partial
                }
            },
            onFinal = { raw ->
                if (RomanianTextProcessor.isUndoCommand(raw)) {
                    undoLastSentence()
                    statusText.text = "Ultima propoziție a fost ștearsă."
                    return@LocalWhisperEngine
                }
                val terms = prefs.getString("terms", "").orEmpty()
                val cleaned = RomanianTextProcessor.processDictatedChunk(raw, terms)
                if (cleaned.isNotEmpty()) {
                    appendToEditor(cleaned)
                }
            },
            onStatus = { status -> statusText.text = status },
            onStateChanged = { active ->
                btnDictate.text = getString(if (active) R.string.btn_stop else R.string.btn_dictate)
            },
        )

        btnDictate.setOnClickListener {
            if (engine.isListening) {
                engine.stop()
            } else {
                ensureMicAndStart()
            }
        }

        btnDownloadBase.setOnClickListener { startModelDownload(OfflineModelManager.WHISPER_BASE) }
        btnDownloadTurbo.setOnClickListener { startModelDownload(OfflineModelManager.WHISPER_TURBO) }
        btnImportUsb.setOnClickListener {
            Toast.makeText(
                this,
                "Selectează cele 3 fișiere: encoder*.onnx, decoder*.onnx și *tokens.txt",
                Toast.LENGTH_LONG,
            ).show()
            importModelFilesLauncher.launch(arrayOf("*/*"))
        }

        findViewById<Button>(R.id.btnEnableIme).setOnClickListener {
            startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        }
        findViewById<Button>(R.id.btnPickIme).setOnClickListener {
            val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
            imm.showInputMethodPicker()
        }

        findViewById<Button>(R.id.btnCopy).setOnClickListener {
            val text = editor.text.toString()
            if (text.isNotBlank()) {
                val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("D&TED", text))
                Toast.makeText(this, "Text copiat.", Toast.LENGTH_SHORT).show()
            }
        }

        findViewById<Button>(R.id.btnShare).setOnClickListener {
            val text = editor.text.toString()
            if (text.isNotBlank()) {
                val share = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "D&TED — Dictare")
                    putExtra(Intent.EXTRA_TEXT, text)
                }
                startActivity(Intent.createChooser(share, "Trimite sau salvează textul"))
            }
        }

        findViewById<Button>(R.id.btnUndoSentence).setOnClickListener { undoLastSentence() }
        findViewById<Button>(R.id.btnTerms).setOnClickListener { openTermsDialog(prefs) }
        btnBubble.setOnClickListener { toggleFloatingBubble() }

        refreshModelStatus()
        refreshBubbleButton()
    }

    private fun refreshModelStatus() {
        val installed = OfflineModelManager.findAnyInstalled(filesDir)
        if (installed != null) {
            modelStatusText.text = "✓ Motor local activ: ${installed.spec.label} (100% offline, 0% Google)"
        } else {
            modelStatusText.text = "Model local Whisper nedescărcat — alege Base (207 MB), Turbo (563 MB) sau Importă USB."
        }
    }

    private fun startModelDownload(spec: OfflineModelManager.ModelSpec) {
        if (isDownloadingModel) return
        isDownloadingModel = true
        setDownloadButtonsEnabled(false)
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
                LocalWhisperEngine.SharedRecognizer.release()
                runOnUiThread {
                    modelProgress.visibility = View.GONE
                    refreshModelStatus()
                    statusText.text = "Model instalat. Poți dicta 100% offline din aplicație sau tastatură!"
                }
            } catch (e: Exception) {
                runOnUiThread {
                    modelProgress.visibility = View.GONE
                    modelStatusText.text = "Eroare descărcare: ${e.message ?: "verifică conexiunea"}"
                }
            } finally {
                isDownloadingModel = false
                runOnUiThread { setDownloadButtonsEnabled(true) }
            }
        }
    }

    private fun importLocalModelUris(uris: List<Uri>) {
        if (isDownloadingModel) return
        isDownloadingModel = true
        setDownloadButtonsEnabled(false)
        modelStatusText.text = "Copiez fișierele modelului local…"

        ioExecutor.execute {
            try {
                val names = uris.mapNotNull { queryFileName(it) }
                val isTurbo = names.any { it.contains("turbo", ignoreCase = true) }
                val spec = if (isTurbo) OfflineModelManager.WHISPER_TURBO else OfflineModelManager.WHISPER_BASE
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
                LocalWhisperEngine.SharedRecognizer.release()
                val ok = OfflineModelManager.findAnyInstalled(filesDir) != null
                runOnUiThread {
                    refreshModelStatus()
                    Toast.makeText(
                        this,
                        if (ok) "Model local importat cu succes!" else "Lipsesc fișiere (trebuie encoder*.onnx, decoder*.onnx și *tokens.txt).",
                        Toast.LENGTH_LONG,
                    ).show()
                }
            } catch (e: Exception) {
                runOnUiThread {
                    modelStatusText.text = "Eroare import: ${e.message ?: "necunoscută"}"
                }
            } finally {
                isDownloadingModel = false
                runOnUiThread { setDownloadButtonsEnabled(true) }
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

    private fun setDownloadButtonsEnabled(enabled: Boolean) {
        btnDownloadBase.isEnabled = enabled
        btnDownloadTurbo.isEnabled = enabled
        btnImportUsb.isEnabled = enabled
    }

    private fun ensureMicAndStart() {
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            engine.start()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun appendToEditor(chunk: String) {
        val current = editor.text.toString()
        val needsSpace = current.isNotEmpty() && !current.last().isWhitespace() && !chunk.startsWith("\n") &&
            chunk.first() !in ".,;:!?)"
        val updated = current + (if (needsSpace) " " else "") + chunk
        editor.setText(updated)
        editor.setSelection(updated.length)
    }

    private fun undoLastSentence() {
        val updated = RomanianTextProcessor.removeLastSentence(editor.text.toString())
        editor.setText(updated)
        editor.setSelection(updated.length)
    }

    private fun openTermsDialog(prefs: android.content.SharedPreferences) {
        val input = EditText(this).apply {
            hint = "ex.: Ion Popescu, Cluj-Napoca, ANAF"
            setText(prefs.getString("terms", "").orEmpty())
        }
        AlertDialog.Builder(this)
            .setTitle("Nume și termeni")
            .setMessage("Termeni despărțiți prin virgulă — corectați automat după dictare:")
            .setView(input)
            .setPositiveButton("Salvează") { _, _ ->
                prefs.edit().putString("terms", input.text.toString().trim()).apply()
                Toast.makeText(this, "Termenii au fost salvați.", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Anulează", null)
            .show()
    }

    private fun toggleFloatingBubble() {
        if (FloatingBubbleService.isRunning) {
            stopService(Intent(this, FloatingBubbleService::class.java))
            refreshBubbleButton()
            return
        }
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Permite afișarea peste alte aplicații pentru D&TED.", Toast.LENGTH_LONG).show()
            startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")),
            )
            return
        }
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        ContextCompat.startForegroundService(this, Intent(this, FloatingBubbleService::class.java))
        refreshBubbleButton()
    }

    private fun refreshBubbleButton() {
        btnBubble.text = getString(
            if (FloatingBubbleService.isRunning) R.string.btn_bubble_off else R.string.btn_bubble_on,
        )
    }

    override fun onDestroy() {
        engine.stop()
        super.onDestroy()
    }
}
