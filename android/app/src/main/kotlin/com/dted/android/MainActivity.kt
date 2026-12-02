package com.dted.android

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

class MainActivity : AppCompatActivity() {

    private lateinit var editor: EditText
    private lateinit var partialText: TextView
    private lateinit var statusText: TextView
    private lateinit var activeModelBadge: TextView
    private lateinit var onboardingBanner: View
    private lateinit var btnDictate: Button
    private lateinit var btnBubble: Button
    private lateinit var engine: LocalWhisperEngine

    private val micPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                engine.start()
            } else {
                statusText.text = "Permisiunea de microfon este necesară pentru dictare."
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        DtedPrefs.applyTheme(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        DtedPrefs.applySystemBarsAppearance(this)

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
        activeModelBadge = findViewById(R.id.activeModelBadge)
        onboardingBanner = findViewById(R.id.onboardingBanner)
        btnDictate = findViewById(R.id.btnDictate)
        btnBubble = findViewById(R.id.btnBubble)

        val prefs = DtedPrefs.prefs(this)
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
                val cleaned = RomanianTextProcessor.processDictatedChunk(raw, DtedPrefs.getTerms(this))
                if (cleaned.isNotEmpty()) {
                    appendToEditor(cleaned)
                }
            },
            onStatus = { status -> statusText.text = status },
            onStateChanged = { active ->
                btnDictate.text = getString(if (active) R.string.btn_stop else R.string.btn_dictate)
            },
            onElapsedSeconds = { sec ->
                if (engine.isListening) {
                    val m = sec / 60
                    val s = sec % 60
                    btnDictate.text = "■ Oprește  %d:%02d".format(m, s)
                }
            },
        )

        btnDictate.setOnClickListener {
            if (engine.isListening) {
                engine.stop()
            } else {
                ensureMicAndStart()
            }
        }

        findViewById<Button>(R.id.btnSettings).setOnClickListener { openSettings() }
        findViewById<Button>(R.id.btnOpenSetup).setOnClickListener { openSettings() }

        findViewById<Button>(R.id.btnCopy).setOnClickListener {
            val text = editor.text.toString()
            if (text.isNotBlank()) {
                val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("D&Ted", text))
                Toast.makeText(this, "Text copiat.", Toast.LENGTH_SHORT).show()
            }
        }

        findViewById<Button>(R.id.btnShare).setOnClickListener {
            val text = editor.text.toString()
            if (text.isNotBlank()) {
                val share = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "D&Ted — Dictare")
                    putExtra(Intent.EXTRA_TEXT, text)
                }
                startActivity(Intent.createChooser(share, "Trimite sau salvează textul"))
            }
        }

        findViewById<Button>(R.id.btnUndoSentence).setOnClickListener { undoLastSentence() }
        findViewById<Button>(R.id.btnClearEditor).setOnClickListener {
            editor.setText("")
            statusText.text = "Editor golit."
        }
        btnBubble.setOnClickListener { toggleFloatingBubble() }
    }

    override fun onResume() {
        super.onResume()
        refreshModelBanner()
        refreshBubbleButton()
    }

    private fun openSettings() {
        startActivity(Intent(this, SettingsActivity::class.java))
    }

    private fun refreshModelBanner() {
        val active = OfflineModelManager.findAnyInstalled(filesDir, DtedPrefs.getActiveModelId(this))
        if (active != null) {
            activeModelBadge.text = "${active.spec.shortName} · 100% local, 0% Google"
            onboardingBanner.visibility = View.GONE
        } else {
            activeModelBadge.text = "Niciun model local instalat"
            onboardingBanner.visibility = View.VISIBLE
        }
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

    private fun toggleFloatingBubble() {
        if (FloatingBubbleService.isRunning) {
            stopService(Intent(this, FloatingBubbleService::class.java))
            refreshBubbleButton()
            return
        }
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Permite afișarea peste alte aplicații pentru D&Ted.", Toast.LENGTH_LONG).show()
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

    override fun onStop() {
        if (engine.isListening) {
            engine.stop()
        }
        super.onStop()
    }

    override fun onDestroy() {
        engine.stop()
        super.onDestroy()
    }
}
