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
import android.widget.SeekBar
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
    private lateinit var btnModelEekRo: Button
    private lateinit var btnModelSpedRo: Button
    private lateinit var btnModelParakeet: Button
    private lateinit var btnModelTurbo: Button
    private lateinit var btnModelBase: Button
    private lateinit var btnImportUsb: Button
    private lateinit var btnThemeSystem: Button
    private lateinit var btnThemeLight: Button
    private lateinit var btnThemeDark: Button
    private lateinit var btnProvider: Button
    private lateinit var txtHardwareDiagnostic: TextView

    private val ioExecutor = Executors.newSingleThreadExecutor()
    @Volatile
    private var isBusy: Boolean = false

    private val importModelFilesLauncher =
        registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
            if (uris.isNullOrEmpty()) return@registerForActivityResult
            importLocalModelUris(uris)
        }

    private val importManuscriptLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) return@registerForActivityResult
            ioExecutor.execute {
                try {
                    val text = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                    val count = LocalDictionary.importVocabularyFromText(this, text)
                    runOnUiThread {
                        Toast.makeText(this, "Importate $count cuvinte în dicționarul local.", Toast.LENGTH_LONG).show()
                    }
                } catch (e: Exception) {
                    runOnUiThread {
                        Toast.makeText(this, "Eroare import manuscris: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        DtedPrefs.applyTheme(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        DtedPrefs.applySystemBarsAppearance(this)

        // Aplicăm insets pe ScrollView-ul exterior (clipToPadding=true) ca textul derulat să NU intre sub ceasul de sus!
        val scroll = findViewById<View>(R.id.settingsScroll)
        ViewCompat.setOnApplyWindowInsetsListener(scroll) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        findViewById<Button>(R.id.btnBack).setOnClickListener { finish() }

        modelStatusText = findViewById(R.id.settingsModelStatus)
        modelProgress = findViewById(R.id.settingsModelProgress)
        btnModelEekRo = findViewById(R.id.btnModelEekRo)
        btnModelSpedRo = findViewById(R.id.btnModelSpedRo)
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

        btnModelEekRo.setOnClickListener { onModelAction(OfflineModelManager.EEK_WHISPER_TURBO_RO_Q5) }
        btnModelSpedRo.setOnClickListener { onModelAction(OfflineModelManager.SPED_PARAKEET_RO) }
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

        val btnHaptic = findViewById<Button>(R.id.btnCycleHaptic)
        val btnVisual = findViewById<Button>(R.id.btnCycleVisualStyle)
        val chkSound = findViewById<CheckBox>(R.id.chkSoundFeedback)
        val txtSoundVol = findViewById<TextView>(R.id.txtSoundVolumeLabel)
        val seekSoundVol = findViewById<SeekBar>(R.id.seekSoundVolume)
        val txtLongPress = findViewById<TextView>(R.id.txtLongPressLabel)
        val seekLongPress = findViewById<SeekBar>(R.id.seekLongPress)
        val chkHighContrast = findViewById<CheckBox>(R.id.chkHighContrast)
        val chkNumbers = findViewById<CheckBox>(R.id.chkNumberRow)
        val chkDiacritics = findViewById<CheckBox>(R.id.chkDiacriticsRow)
        val chkSuggestions = findViewById<CheckBox>(R.id.chkShowSuggestions)
        val chkToolbar = findViewById<CheckBox>(R.id.chkShowToolbar)
        val chkTbEmoji = findViewById<CheckBox>(R.id.chkTbEmoji)
        val chkTbClipboard = findViewById<CheckBox>(R.id.chkTbClipboard)
        val chkTbNumpad = findViewById<CheckBox>(R.id.chkTbNumpad)
        val chkTbCursor = findViewById<CheckBox>(R.id.chkTbCursor)
        val chkTbUndo = findViewById<CheckBox>(R.id.chkTbUndo)
        val txtScale = findViewById<TextView>(R.id.txtScaleLabel)
        val seekScale = findViewById<SeekBar>(R.id.seekScale)
        val btnViewMode = findViewById<Button>(R.id.btnCycleViewMode)

        fun updateToolbarSubControlsState(enabled: Boolean) {
            for (cb in listOf(chkTbEmoji, chkTbClipboard, chkTbNumpad, chkTbCursor, chkTbUndo)) {
                cb.isEnabled = enabled
                cb.alpha = if (enabled) 1.0f else 0.42f
            }
        }

        var syncingControls = false
        fun syncErgonomicControls() {
            syncingControls = true
            btnHaptic.text = "Vibrație: ${DtedPrefs.getHapticLevel(this).label}"
            val vs = DtedPrefs.getVisualStyle(this)
            btnVisual.text = "Efect: ${vs.label.substringBefore(" (")}"
            val soundOn = DtedPrefs.isSoundEnabled(this)
            chkSound.isChecked = soundOn
            val vol = DtedPrefs.getSoundVolumePercent(this)
            seekSoundVol.progress = vol
            seekSoundVol.isEnabled = soundOn
            seekSoundVol.alpha = if (soundOn) 1f else 0.42f
            txtSoundVol.text = "Volum sunet taste: $vol%"
            val lpMs = DtedPrefs.getLongPressDelayMs(this).toInt()
            seekLongPress.progress = (lpMs - 180).coerceIn(0, 320)
            txtLongPress.text = "Durată apăsare prelungită (diacritice): $lpMs ms"
            chkHighContrast.isChecked = DtedPrefs.isHighContrastEnabled(this)
            chkNumbers.isChecked = DtedPrefs.isNumberRowEnabled(this)
            chkDiacritics.isChecked = DtedPrefs.isDiacriticsRowEnabled(this)
            chkSuggestions.isChecked = DtedPrefs.isSuggestionsBarEnabled(this)
            val tbOn = DtedPrefs.isToolbarEnabled(this)
            chkToolbar.isChecked = tbOn
            updateToolbarSubControlsState(tbOn)
            chkTbEmoji.isChecked = DtedPrefs.isToolbarEmojiEnabled(this)
            chkTbClipboard.isChecked = DtedPrefs.isToolbarClipboardEnabled(this)
            chkTbNumpad.isChecked = DtedPrefs.isToolbarNumpadEnabled(this)
            chkTbCursor.isChecked = DtedPrefs.isToolbarCursorEnabled(this)
            chkTbUndo.isChecked = DtedPrefs.isToolbarUndoEnabled(this)
            val pct = DtedPrefs.getScalePercent(this)
            seekScale.progress = (pct - 80).coerceIn(0, 55)
            txtScale.text = "Mărime tastatură (Vector Resizable): $pct%"
            btnViewMode.text = "Mod: ${DtedPrefs.getViewMode(this).label}"
            syncingControls = false
        }
        syncErgonomicControls()

        btnHaptic.setOnClickListener {
            val all = FeedbackManager.HapticLevel.entries
            val next = all[(all.indexOf(DtedPrefs.getHapticLevel(this)) + 1) % all.size]
            DtedPrefs.setHapticLevel(this, next)
            syncErgonomicControls()
            FeedbackManager.performHaptic(this, it, FeedbackManager.HapticEvent.KEY_TAP)
        }
        btnVisual.setOnClickListener {
            val all = FeedbackManager.VisualStyle.entries
            val next = all[(all.indexOf(DtedPrefs.getVisualStyle(this)) + 1) % all.size]
            DtedPrefs.setVisualStyle(this, next)
            syncErgonomicControls()
            Toast.makeText(this, "Efect vizual: ${next.label}", Toast.LENGTH_SHORT).show()
        }
        chkSound.setOnCheckedChangeListener { _, checked ->
            if (!syncingControls) {
                DtedPrefs.setSoundEnabled(this, checked)
                syncErgonomicControls()
                if (checked) FeedbackManager.performSound(this, FeedbackManager.HapticEvent.KEY_TAP)
            }
        }
        seekSoundVol.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                if (syncingControls) return
                txtSoundVol.text = "Volum sunet taste: $progress%"
                DtedPrefs.setSoundVolumePercent(this@SettingsActivity, progress)
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })
        seekLongPress.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                if (syncingControls) return
                val ms = 180L + progress
                txtLongPress.text = "Durată apăsare prelungită (diacritice): $ms ms"
                DtedPrefs.setLongPressDelayMs(this@SettingsActivity, ms)
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })
        chkHighContrast.setOnCheckedChangeListener { _, checked ->
            if (!syncingControls) DtedPrefs.setHighContrastEnabled(this, checked)
        }
        chkNumbers.setOnCheckedChangeListener { _, checked ->
            if (!syncingControls) {
                DtedPrefs.setNumberRowEnabled(this, checked)
                DtedPrefs.setErgonomicPresetLabel(this, KeyboardState.ErgonomicPreset.CUSTOM)
            }
        }
        chkDiacritics.setOnCheckedChangeListener { _, checked ->
            if (!syncingControls) {
                DtedPrefs.setDiacriticsRowEnabled(this, checked)
                DtedPrefs.setErgonomicPresetLabel(this, KeyboardState.ErgonomicPreset.CUSTOM)
            }
        }
        chkSuggestions.setOnCheckedChangeListener { _, checked ->
            if (!syncingControls) {
                DtedPrefs.setSuggestionsBarEnabled(this, checked)
                DtedPrefs.setErgonomicPresetLabel(this, KeyboardState.ErgonomicPreset.CUSTOM)
            }
        }
        chkToolbar.setOnCheckedChangeListener { _, checked ->
            if (!syncingControls) {
                DtedPrefs.setToolbarEnabled(this, checked)
                DtedPrefs.setErgonomicPresetLabel(this, KeyboardState.ErgonomicPreset.CUSTOM)
                updateToolbarSubControlsState(checked)
            }
        }
        chkTbEmoji.setOnCheckedChangeListener { _, checked ->
            if (!syncingControls) DtedPrefs.setToolbarEmojiEnabled(this, checked)
        }
        chkTbClipboard.setOnCheckedChangeListener { _, checked ->
            if (!syncingControls) DtedPrefs.setToolbarClipboardEnabled(this, checked)
        }
        chkTbNumpad.setOnCheckedChangeListener { _, checked ->
            if (!syncingControls) DtedPrefs.setToolbarNumpadEnabled(this, checked)
        }
        chkTbCursor.setOnCheckedChangeListener { _, checked ->
            if (!syncingControls) DtedPrefs.setToolbarCursorEnabled(this, checked)
        }
        chkTbUndo.setOnCheckedChangeListener { _, checked ->
            if (!syncingControls) DtedPrefs.setToolbarUndoEnabled(this, checked)
        }

        fun applyPresetUi(preset: KeyboardState.ErgonomicPreset) {
            DtedPrefs.applyErgonomicPreset(this, preset)
            syncErgonomicControls()
            Toast.makeText(this, "Profil aplicat instant: ${preset.label}", Toast.LENGTH_SHORT).show()
        }
        findViewById<Button>(R.id.btnPresetSimple).setOnClickListener { applyPresetUi(KeyboardState.ErgonomicPreset.SIMPLE) }
        findViewById<Button>(R.id.btnPresetFull).setOnClickListener { applyPresetUi(KeyboardState.ErgonomicPreset.FULL) }
        findViewById<Button>(R.id.btnPresetOneHanded).setOnClickListener { applyPresetUi(KeyboardState.ErgonomicPreset.ONE_HANDED) }
        findViewById<Button>(R.id.btnPresetCompact).setOnClickListener { applyPresetUi(KeyboardState.ErgonomicPreset.COMPACT) }

        val chkGlide = findViewById<CheckBox>(R.id.chkGlideTyping)
        chkGlide.isChecked = DtedPrefs.isGlideEnabled(this)
        chkGlide.setOnCheckedChangeListener { _, checked ->
            DtedPrefs.setGlideEnabled(this, checked)
        }

        val chkAuto = findViewById<CheckBox>(R.id.chkAutoCorrect)
        chkAuto.isChecked = DtedPrefs.isAutoCorrectEnabled(this)
        chkAuto.setOnCheckedChangeListener { _, checked ->
            DtedPrefs.setAutoCorrectEnabled(this, checked)
        }

        val chkAutoCap = findViewById<CheckBox>(R.id.chkAutoCap)
        chkAutoCap.isChecked = DtedPrefs.isAutoCapEnabled(this)
        chkAutoCap.setOnCheckedChangeListener { _, checked ->
            DtedPrefs.setAutoCapEnabled(this, checked)
        }

        val chkDoubleSpace = findViewById<CheckBox>(R.id.chkDoubleSpace)
        chkDoubleSpace.isChecked = DtedPrefs.isDoubleSpacePeriodEnabled(this)
        chkDoubleSpace.setOnCheckedChangeListener { _, checked ->
            DtedPrefs.setDoubleSpacePeriodEnabled(this, checked)
        }

        val chkBattery = findViewById<CheckBox>(R.id.chkBatterySaver)
        chkBattery.isChecked = DtedPrefs.isBatterySaverEnabled(this)
        chkBattery.setOnCheckedChangeListener { _, checked ->
            DtedPrefs.setBatterySaverEnabled(this, checked)
        }

        val btnSpaceSwipe = findViewById<Button>(R.id.btnCycleSpaceSwipe)
        fun refreshSpaceSwipeBtn() {
            val label = when (DtedPrefs.getSpaceSwipeMode(this)) {
                "LANGUAGE" -> "Schimbă limba (RO/FR/EN)"
                "OFF" -> "Dezactivat"
                else -> "Control cursor"
            }
            btnSpaceSwipe.text = "Glisare pe Spațiu: $label"
        }
        refreshSpaceSwipeBtn()
        btnSpaceSwipe.setOnClickListener {
            val modes = listOf("CURSOR", "LANGUAGE", "OFF")
            val next = modes[(modes.indexOf(DtedPrefs.getSpaceSwipeMode(this)) + 1) % modes.size]
            DtedPrefs.setSpaceSwipeMode(this, next)
            refreshSpaceSwipeBtn()
        }

        val chkIncog = findViewById<CheckBox>(R.id.chkIncognito)
        chkIncog.isChecked = DtedPrefs.isIncognito(this)
        chkIncog.setOnCheckedChangeListener { _, checked ->
            DtedPrefs.setIncognito(this, checked)
        }

        seekScale.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                if (syncingControls) return
                val pct = 80 + progress
                txtScale.text = "Mărime tastatură (Vector Resizable): $pct%"
                DtedPrefs.setScalePercent(this@SettingsActivity, pct)
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })

        val btnLayout = findViewById<Button>(R.id.btnCycleLayout)
        fun refreshLayoutBtn() { btnLayout.text = "Layout: ${DtedPrefs.getLayoutType(this).label}" }
        refreshLayoutBtn()
        btnLayout.setOnClickListener {
            val all = KeyboardState.LayoutType.entries
            val cur = DtedPrefs.getLayoutType(this)
            DtedPrefs.setLayoutType(this, all[(all.indexOf(cur) + 1) % all.size])
            refreshLayoutBtn()
        }

        fun refreshViewModeBtn() { btnViewMode.text = "Mod: ${DtedPrefs.getViewMode(this).label}" }
        refreshViewModeBtn()
        btnViewMode.setOnClickListener {
            val all = KeyboardState.ViewMode.entries
            val cur = DtedPrefs.getViewMode(this)
            DtedPrefs.setViewMode(this, all[(all.indexOf(cur) + 1) % all.size])
            refreshViewModeBtn()
        }

        btnProvider = findViewById(R.id.btnToggleProvider)
        txtHardwareDiagnostic = findViewById(R.id.txtHardwareDiagnostic)
        refreshHardwareDiagnosticUi()
        btnProvider.setOnClickListener {
            val next = if (DtedPrefs.getInferenceProvider(this) == "cpu") "nnapi" else "cpu"
            DtedPrefs.setInferenceProvider(this, next)
            LocalWhisperEngine.SharedRecognizer.release()
            refreshHardwareDiagnosticUi()
        }

        val editTerms = findViewById<EditText>(R.id.editSettingsTerms)
        editTerms.setText(DtedPrefs.getTerms(this))
        findViewById<Button>(R.id.btnSaveTerms).setOnClickListener {
            DtedPrefs.setTerms(this, editTerms.text.toString())
            Toast.makeText(this, "Termenii au fost salvați.", Toast.LENGTH_SHORT).show()
        }
        findViewById<Button>(R.id.btnImportManuscript).setOnClickListener {
            importManuscriptLauncher.launch(arrayOf("text/*", "*/*"))
        }

        val editScKey = findViewById<EditText>(R.id.editShortcutKey)
        val editScVal = findViewById<EditText>(R.id.editShortcutVal)
        findViewById<Button>(R.id.btnAddShortcut).setOnClickListener {
            val k = editScKey.text.toString().trim()
            val v = editScVal.text.toString().trim()
            if (k.isNotEmpty() && v.isNotEmpty()) {
                ClipboardStore.setShortcut(this, k, v)
                editScKey.setText("")
                editScVal.setText("")
                Toast.makeText(this, "Șablon salvat: $k → $v", Toast.LENGTH_SHORT).show()
            }
        }

        findViewById<Button>(R.id.btnResetPersonalization).setOnClickListener {
            DtedPrefs.resetPersonalization(this)
            syncErgonomicControls()
            refreshThemeButtons()
            Toast.makeText(this, "Personalizarea a fost resetată la valorile implicite.", Toast.LENGTH_LONG).show()
        }

        findViewById<Button>(R.id.btnClearPersonalData).setOnClickListener {
            DtedPrefs.clearPersonalData(this)
            editTerms.setText("")
            Toast.makeText(this, "Toate datele personale au fost șterse.", Toast.LENGTH_LONG).show()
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

    override fun onResume() {
        super.onResume()
        refreshModelsUi()
        refreshHardwareDiagnosticUi()
    }

    private fun refreshHardwareDiagnosticUi() {
        val tel = LocalWhisperEngine.SharedRecognizer.currentTelemetry(this)
        val fb = if (tel.didFallbackToCpu) " · fallback CPU" else ""
        val ms = if (tel.lastDecodeMs > 0) " · ${tel.lastDecodeMs} ms" else ""
        btnProvider.text = if (tel.requestedProvider == "nnapi") {
            "Accelerare: NNAPI solicitat · Execuție: ${tel.confirmedExecution}$fb$ms"
        } else {
            "Accelerare: CPU (${tel.threads} fire · confirmat)$ms"
        }
        txtHardwareDiagnostic.text = LocalWhisperEngine.SharedRecognizer.buildHardwareDiagnosticReport(this)
    }

    private fun refreshModelsUi() {
        val requestedId = DtedPrefs.getActiveModelId(this)
        val active = OfflineModelManager.findAnyInstalled(filesDir, requestedId)
        modelStatusText.text = when {
            active != null && active.spec.id != requestedId ->
                "⚠ Activ prin fallback: ${active.spec.label} (solicitat: $requestedId nu este instalat)"
            active != null ->
                "✓ Activ acum: ${active.spec.label}"
            else ->
                "Niciun model descărcat încă. Recomandăm Whisper Turbo RO (563 MB)."
        }

        updateModelButton(btnModelEekRo, OfflineModelManager.EEK_WHISPER_TURBO_RO_Q5, active?.spec?.id)
        updateModelButton(btnModelSpedRo, OfflineModelManager.SPED_PARAKEET_RO, active?.spec?.id)
        updateModelButton(btnModelParakeet, OfflineModelManager.PARAKEET_TDT_V3, active?.spec?.id)
        updateModelButton(btnModelTurbo, OfflineModelManager.WHISPER_TURBO, active?.spec?.id)
        updateModelButton(btnModelBase, OfflineModelManager.WHISPER_BASE, active?.spec?.id)
        if (::txtHardwareDiagnostic.isInitialized) {
            refreshHardwareDiagnosticUi()
        }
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
                    names.any { it.endsWith(".bin", ignoreCase = true) } ->
                        OfflineModelManager.EEK_WHISPER_TURBO_RO_Q5
                    names.any { it.endsWith(".onnx.data", ignoreCase = true) || it.equals("model.onnx", ignoreCase = true) } ->
                        OfflineModelManager.SPED_PARAKEET_RO
                    names.any { it.contains("joiner", ignoreCase = true) } -> OfflineModelManager.PARAKEET_TDT_V3
                    names.any { it.contains("turbo", ignoreCase = true) } -> OfflineModelManager.WHISPER_TURBO
                    else -> OfflineModelManager.WHISPER_BASE
                }
                val targetDir = OfflineModelManager.modelDirectory(filesDir, spec)
                targetDir.mkdirs()
                for (uri in uris) {
                    val name = queryFileName(uri) ?: continue
                    if (name.endsWith(".bin") || name.endsWith(".onnx") || name.endsWith(".onnx.data") || name.endsWith("tokens.txt") || name.endsWith("vocab.txt")) {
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
        btnModelEekRo.isEnabled = enabled
        btnModelSpedRo.isEnabled = enabled
        btnModelParakeet.isEnabled = enabled
        btnModelTurbo.isEnabled = enabled
        btnModelBase.isEnabled = enabled
        btnImportUsb.isEnabled = enabled
    }
}
