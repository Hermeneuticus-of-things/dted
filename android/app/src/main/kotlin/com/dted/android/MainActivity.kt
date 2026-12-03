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
    private lateinit var onboardingBannerText: TextView
    private lateinit var btnOpenSetup: Button
    private lateinit var btnDictate: Button
    private lateinit var btnBubble: Button
    private lateinit var engine: LocalWhisperEngine
    private var startDictateAfterMicGrant: Boolean = true

    private val micPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            refreshModelBanner()
            if (granted) {
                if (startDictateAfterMicGrant) {
                    engine.start()
                } else {
                    Toast.makeText(this, "Permisiunea de microfon a fost acordată.", Toast.LENGTH_SHORT).show()
                }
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
        onboardingBannerText = findViewById(R.id.onboardingBannerText)
        btnOpenSetup = findViewById(R.id.btnOpenSetup)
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

        val mainVoicePulse = findViewById<VoicePulseView>(R.id.mainVoicePulse)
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
            onStatus = { status ->
                statusText.text = status
                when {
                    status.contains("Scriu", ignoreCase = true) || status.contains("Procesez", ignoreCase = true) ->
                        mainVoicePulse.setMode(VoicePulseView.Mode.PROCESSING)
                    engine.isListening && status.contains("Vorbește", ignoreCase = true) ->
                        mainVoicePulse.setMode(VoicePulseView.Mode.LISTENING)
                    !engine.isListening && status.isBlank() ->
                        mainVoicePulse.setMode(VoicePulseView.Mode.IDLE)
                }
            },
            onStateChanged = { active ->
                btnDictate.text = getString(if (active) R.string.btn_stop else R.string.btn_dictate)
                mainVoicePulse.setMode(if (active) VoicePulseView.Mode.LISTENING else VoicePulseView.Mode.IDLE)
            },
            onElapsedSeconds = { sec ->
                if (engine.isListening) {
                    val m = sec / 60
                    val s = sec % 60
                    btnDictate.text = "■ Oprește  %d:%02d".format(m, s)
                }
            },
            onAudioLevel = { level ->
                if (engine.isListening) {
                    mainVoicePulse.updateAudioLevel(level)
                }
            },
        )
        LocalWhisperEngine.SharedRecognizer.preloadAsync(this)

        btnDictate.setOnClickListener {
            if (engine.isListening) {
                engine.stop()
            } else {
                ensureMicAndStart()
            }
        }

        findViewById<Button>(R.id.btnSettings).setOnClickListener { openSettings() }
        btnOpenSetup.setOnClickListener { handleNextSetupStep() }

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

        // Prima pornire: dacă tastatura D&Ted nu este încă configurată ca implicită, deschide Wizard-ul simplu în 3 pași
        val dismissed = DtedPrefs.prefs(this).getBoolean("wizard_dismissed", false)
        val st = ImeSetupHelper.inspectStatus(this)
        if (!dismissed && (!st.imeEnabled || !st.imeDefault)) {
            startActivity(Intent(this, SetupWizardActivity::class.java))
        }
    }

    private val modelProvisionListener: (AutoModelProvisioner.Snapshot) -> Unit = { snap ->
        refreshModelBanner()
        if (snap.state == AutoModelProvisioner.State.DOWNLOADING) {
            statusText.text = snap.message
        } else if (snap.state == AutoModelProvisioner.State.READY && !engine.isListening) {
            statusText.text = getString(R.string.status_ready)
        }
    }

    override fun onResume() {
        super.onResume()
        AutoModelProvisioner.addListener(modelProvisionListener)
        AutoModelProvisioner.ensureDefaultModelAsync(this)
        refreshModelBanner()
        refreshBubbleButton()
    }

    override fun onPause() {
        AutoModelProvisioner.removeListener(modelProvisionListener)
        super.onPause()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            refreshModelBanner()
        }
    }

    private fun openSettings() {
        startActivity(Intent(this, SettingsActivity::class.java))
    }

    private fun handleNextSetupStep() {
        val st = ImeSetupHelper.inspectStatus(this)
        when (st.nextStep) {
            ImeSetupHelper.SetupStep.ENABLE_IME -> ImeSetupHelper.openInputMethodSettings(this)
            ImeSetupHelper.SetupStep.PICK_DEFAULT_IME -> ImeSetupHelper.openDefaultKeyboardPicker(this)
            ImeSetupHelper.SetupStep.GRANT_MIC -> {
                startDictateAfterMicGrant = false
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
            ImeSetupHelper.SetupStep.DOWNLOAD_MODEL -> {
                AutoModelProvisioner.ensureDefaultModelAsync(this, forceRetry = true)
            }
            ImeSetupHelper.SetupStep.READY -> openSettings()
        }
    }

    private fun refreshModelBanner() {
        val active = OfflineModelManager.findAnyInstalled(filesDir, DtedPrefs.getActiveModelId(this))
        val st = ImeSetupHelper.inspectStatus(this)
        val snap = AutoModelProvisioner.currentSnapshot(this)

        val imePart = when {
            st.imeDefault -> "Tastatură implicită"
            st.imeEnabled -> "Tastatură activată"
            else -> "Tastatură neactivată"
        }
        val modelPart = when {
            HtpWhisperBridge.isModelInstalled(this) -> "Whisper Turbo FP16 · NPU HTP V79"
            active != null -> active.spec.shortName
            snap.state == AutoModelProvisioner.State.DOWNLOADING -> "Descărcare automată ${snap.percent}%"
            else -> "Se pregătește modelul"
        }
        activeModelBadge.text = "$imePart · $modelPart · 100% local"

        when (st.nextStep) {
            ImeSetupHelper.SetupStep.ENABLE_IME -> {
                onboardingBanner.visibility = View.VISIBLE
                onboardingBannerText.text = "Pas 1/2: Activează Tastatura D&Ted în Android pentru a o folosi în orice aplicație."
                btnOpenSetup.text = "1. Activează →"
            }
            ImeSetupHelper.SetupStep.PICK_DEFAULT_IME -> {
                onboardingBanner.visibility = View.VISIBLE
                onboardingBannerText.text = "Pas 2/2: Setează Tastatura D&Ted ca tastatură implicită (default)."
                btnOpenSetup.text = "2. Setează default"
            }
            ImeSetupHelper.SetupStep.GRANT_MIC -> {
                onboardingBanner.visibility = View.VISIBLE
                onboardingBannerText.text = "Acordă permisiunea de microfon pentru dictarea vocală 100% locală."
                btnOpenSetup.text = "Permite mic"
            }
            ImeSetupHelper.SetupStep.DOWNLOAD_MODEL -> {
                onboardingBanner.visibility = View.VISIBLE
                if (snap.state == AutoModelProvisioner.State.DOWNLOADING) {
                    onboardingBannerText.text = snap.message.ifBlank { "Se descarcă automat modelul vocal de pe GitHub…" }
                    btnOpenSetup.text = "${snap.percent}%"
                } else {
                    onboardingBannerText.text = "Modelul vocal se descarcă automat de pe GitHub (474 MB, offline)."
                    btnOpenSetup.text = "Reîncearcă"
                }
            }
            ImeSetupHelper.SetupStep.READY -> {
                onboardingBanner.visibility = View.GONE
            }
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
            startDictateAfterMicGrant = true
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
