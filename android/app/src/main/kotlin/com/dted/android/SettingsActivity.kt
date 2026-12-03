package com.dted.android

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.Executors

class SettingsActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_REQUEST_MIC = "request_mic"
    }

    private lateinit var settingsScroll: ScrollView
    private lateinit var txtSettingsTitle: TextView
    private lateinit var settingsHomeList: View
    private lateinit var subCatWizard: TextView
    private lateinit var subCatVoice: TextView
    private lateinit var subCatSystem: TextView
    private lateinit var categorySections: List<View>
    private var activeSection: View? = null

    private lateinit var txtImeSetupStatus: TextView
    private lateinit var btnSettingsEnableIme: Button
    private lateinit var btnSettingsPickIme: Button
    private lateinit var btnSettingsMicPerm: Button
    private lateinit var txtAndroidCompatInfo: TextView
    private lateinit var btnSettingsBattery: Button
    private lateinit var modelStatusText: TextView
    private lateinit var modelProgress: ProgressBar
    private lateinit var btnModelEekRo: Button
    private lateinit var btnImportUsb: Button
    private lateinit var btnThemeSystem: Button
    private lateinit var btnThemeLight: Button
    private lateinit var btnThemeDark: Button
    private lateinit var btnGlassStandard: Button
    private lateinit var btnGlassHallmark: Button
    private lateinit var btnGlassDark: Button
    private lateinit var btnGlassLight: Button
    private lateinit var btnGlassSapphire: Button
    private lateinit var btnProvider: Button
    private lateinit var txtHardwareDiagnostic: TextView

    private val ioExecutor = Executors.newSingleThreadExecutor()
    @Volatile
    private var isBusy: Boolean = false

    private val micPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            refreshImeSetupUi()
            Toast.makeText(
                this,
                if (granted) "Permisiunea de microfon a fost acordată!" else "Microfonul este necesar pentru dictare vocală.",
                Toast.LENGTH_SHORT,
            ).show()
        }

    private val modelProvisionListener: (AutoModelProvisioner.Snapshot) -> Unit = { snap ->
        when (snap.state) {
            AutoModelProvisioner.State.DOWNLOADING -> {
                modelProgress.visibility = View.VISIBLE
                modelProgress.progress = snap.percent
                modelStatusText.text = snap.message
                btnModelEekRo.text = "${snap.percent}%"
                btnModelEekRo.isEnabled = false
            }
            AutoModelProvisioner.State.READY -> {
                modelProgress.visibility = View.GONE
                btnModelEekRo.isEnabled = true
                refreshModelsUi()
                refreshImeSetupUi()
            }
            AutoModelProvisioner.State.ERROR -> {
                modelProgress.visibility = View.GONE
                modelStatusText.text = snap.message
                btnModelEekRo.text = "Reîncearcă"
                btnModelEekRo.isEnabled = true
            }
            AutoModelProvisioner.State.IDLE -> {
                refreshModelsUi()
            }
        }
    }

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
        settingsScroll = findViewById(R.id.settingsScroll)
        ViewCompat.setOnApplyWindowInsetsListener(settingsScroll) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        txtSettingsTitle = findViewById(R.id.txtSettingsTitle)
        settingsHomeList = findViewById(R.id.settingsHomeList)
        subCatWizard = findViewById(R.id.subCatWizard)
        subCatVoice = findViewById(R.id.subCatVoice)
        subCatSystem = findViewById(R.id.subCatSystem)

        val secTyping = findViewById<View>(R.id.sectionTyping)
        val secAppearance = findViewById<View>(R.id.sectionAppearance)
        val secFeedback = findViewById<View>(R.id.sectionFeedback)
        val secVoice = findViewById<View>(R.id.sectionVoice)
        val secDictionary = findViewById<View>(R.id.sectionDictionary)
        val secSystem = findViewById<View>(R.id.sectionSystem)
        categorySections = listOf(secTyping, secAppearance, secFeedback, secVoice, secDictionary, secSystem)

        fun showCategory(section: View?, title: String) {
            activeSection = section
            txtSettingsTitle.text = title
            settingsHomeList.visibility = if (section == null) View.VISIBLE else View.GONE
            for (s in categorySections) {
                s.visibility = if (s === section) View.VISIBLE else View.GONE
            }
            settingsScroll.scrollTo(0, 0)
        }

        findViewById<View>(R.id.catWizard).setOnClickListener {
            startActivity(Intent(this, SetupWizardActivity::class.java))
        }
        findViewById<View>(R.id.catTyping).setOnClickListener { showCategory(secTyping, "Scriere și corectare") }
        findViewById<View>(R.id.catAppearance).setOnClickListener { showCategory(secAppearance, "Aspect și ergonomie") }
        findViewById<View>(R.id.catFeedback).setOnClickListener { showCategory(secFeedback, "Sunet și vibrație") }
        findViewById<View>(R.id.catVoice).setOnClickListener { showCategory(secVoice, "Dictare vocală") }
        findViewById<View>(R.id.catDictionary).setOnClickListener { showCategory(secDictionary, "Dicționar și date") }
        findViewById<View>(R.id.catSystem).setOnClickListener { showCategory(secSystem, "Sistem și actualizări") }

        val goBack: () -> Unit = {
            if (activeSection != null) {
                showCategory(null, "Setări D&Ted")
            } else {
                finish()
            }
        }
        findViewById<Button>(R.id.btnBack).setOnClickListener { goBack() }
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    goBack()
                }
            },
        )

        txtImeSetupStatus = findViewById(R.id.txtImeSetupStatus)
        btnSettingsEnableIme = findViewById(R.id.btnSettingsEnableIme)
        btnSettingsPickIme = findViewById(R.id.btnSettingsPickIme)
        btnSettingsMicPerm = findViewById(R.id.btnSettingsMicPerm)
        txtAndroidCompatInfo = findViewById(R.id.txtAndroidCompatInfo)
        btnSettingsBattery = findViewById(R.id.btnSettingsBattery)

        modelStatusText = findViewById(R.id.settingsModelStatus)
        modelProgress = findViewById(R.id.settingsModelProgress)
        btnModelEekRo = findViewById(R.id.btnModelEekRo)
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

        btnGlassStandard = findViewById(R.id.btnGlassStandard)
        btnGlassHallmark = findViewById(R.id.btnGlassHallmark)
        btnGlassDark = findViewById(R.id.btnGlassDark)
        btnGlassLight = findViewById(R.id.btnGlassLight)
        btnGlassSapphire = findViewById(R.id.btnGlassSapphire)

        btnGlassStandard.setOnClickListener {
            DtedPrefs.setKeyboardStyle(this, KeyboardThemeStyler.STYLE_STANDARD)
            refreshGlassStyleButtons()
        }
        btnGlassHallmark.setOnClickListener {
            DtedPrefs.setKeyboardStyle(this, KeyboardThemeStyler.STYLE_GLASS_HALLMARK)
            refreshGlassStyleButtons()
        }
        btnGlassDark.setOnClickListener {
            DtedPrefs.setKeyboardStyle(this, KeyboardThemeStyler.STYLE_GLASS_DARK)
            refreshGlassStyleButtons()
        }
        btnGlassLight.setOnClickListener {
            DtedPrefs.setKeyboardStyle(this, KeyboardThemeStyler.STYLE_GLASS_LIGHT)
            refreshGlassStyleButtons()
        }
        btnGlassSapphire.setOnClickListener {
            DtedPrefs.setKeyboardStyle(this, KeyboardThemeStyler.STYLE_GLASS_SAPPHIRE)
            refreshGlassStyleButtons()
        }

        btnModelEekRo.setOnClickListener { onModelAction(OfflineModelManager.WHISPER_TURBO_CPP_Q5) }

        btnImportUsb.setOnClickListener {
            Toast.makeText(
                this,
                "Selectează un fișier model GGML (.bin) salvat pe telefon sau USB.",
                Toast.LENGTH_LONG,
            ).show()
            importModelFilesLauncher.launch(arrayOf("*/*"))
        }

        btnSettingsEnableIme.setOnClickListener {
            ImeSetupHelper.openInputMethodSettings(this)
        }
        btnSettingsPickIme.setOnClickListener {
            ImeSetupHelper.openDefaultKeyboardPicker(this)
        }
        btnSettingsMicPerm.setOnClickListener {
            if (ImeSetupHelper.isMicPermissionGranted(this)) {
                Toast.makeText(this, "Permisiunea de microfon este deja acordată.", Toast.LENGTH_SHORT).show()
            } else {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
        btnSettingsBattery.setOnClickListener {
            ImeSetupHelper.openBatterySettings(this)
        }
        findViewById<Button>(R.id.btnSettingsSubtypes).setOnClickListener {
            ImeSetupHelper.openSubtypeSettings(this)
        }
        findViewById<Button>(R.id.btnSettingsAppInfo).setOnClickListener {
            ImeSetupHelper.openAppDetailsSettings(this)
        }
        val btnCheckUpdate = findViewById<Button>(R.id.btnCheckAppUpdate)
        if (!BuildConfig.ENABLE_SELF_UPDATER) {
            btnCheckUpdate.visibility = View.GONE
        } else {
            val curVer = AndroidAppUpdater.currentInstalledVersion(this)
            btnCheckUpdate.text = "Caută actualizări D&Ted (v$curVer)"
            btnCheckUpdate.setOnClickListener {
                checkAndInstallAppUpdate(btnCheckUpdate)
            }
        }
        findViewById<Button>(R.id.btnSettingsAccessibility).setOnClickListener {
            ImeSetupHelper.openAccessibilitySettings(this)
        }

        if (intent?.getBooleanExtra(EXTRA_REQUEST_MIC, false) == true && !ImeSetupHelper.isMicPermissionGranted(this)) {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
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
            refreshGlassStyleButtons()
            Toast.makeText(this, "Personalizarea a fost resetată la valorile implicite.", Toast.LENGTH_LONG).show()
        }

        findViewById<Button>(R.id.btnClearPersonalData).setOnClickListener {
            DtedPrefs.clearPersonalData(this)
            editTerms.setText("")
            Toast.makeText(this, "Toate datele personale au fost șterse.", Toast.LENGTH_LONG).show()
        }

        refreshThemeButtons()
        refreshGlassStyleButtons()
        refreshImeSetupUi()
        refreshModelsUi()
    }

    private fun refreshThemeButtons() {
        val current = DtedPrefs.getTheme(this)
        btnThemeSystem.text = if (current == DtedPrefs.THEME_SYSTEM) "✓ Sistem" else "Sistem"
        btnThemeLight.text = if (current == DtedPrefs.THEME_LIGHT) "✓ Luminos" else "Luminos"
        btnThemeDark.text = if (current == DtedPrefs.THEME_DARK) "✓ Întunecat" else "Întunecat"
    }

    private fun refreshGlassStyleButtons() {
        val current = DtedPrefs.getKeyboardStyle(this)
        btnGlassStandard.text = if (current == KeyboardThemeStyler.STYLE_STANDARD) "✓ Standard" else "Standard"
        btnGlassHallmark.text = if (current == KeyboardThemeStyler.STYLE_GLASS_HALLMARK) "✓ Glass Hallmark" else "Glass Hallmark"
        btnGlassDark.text = if (current == KeyboardThemeStyler.STYLE_GLASS_DARK) "✓ Glass Negru" else "Glass Negru"
        btnGlassLight.text = if (current == KeyboardThemeStyler.STYLE_GLASS_LIGHT) "✓ Glass Luminos" else "Glass Luminos"
        btnGlassSapphire.text = if (current == KeyboardThemeStyler.STYLE_GLASS_SAPPHIRE) "✓ Glass Safir" else "Glass Safir"
    }

    override fun onResume() {
        super.onResume()
        AutoModelProvisioner.addListener(modelProvisionListener)
        AutoModelProvisioner.ensureDefaultModelAsync(this)
        refreshImeSetupUi()
        refreshModelsUi()
        refreshHardwareDiagnosticUi()
    }

    override fun onPause() {
        AutoModelProvisioner.removeListener(modelProvisionListener)
        super.onPause()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            refreshImeSetupUi()
        }
    }

    private fun refreshImeSetupUi() {
        val st = ImeSetupHelper.inspectStatus(this)
        val oem = ImeSetupHelper.currentOemProfile()

        btnSettingsEnableIme.text = if (st.imeEnabled) "✓ 1. Activată" else "1. Activează tastatura"
        btnSettingsPickIme.text = if (st.imeDefault) "✓ 2. Implicită" else "2. Setează implicită"
        btnSettingsMicPerm.text = if (st.micGranted) {
            "✓ 3. Permisiune microfon acordată"
        } else {
            "3. Permite microfonul pentru dictare vocală"
        }

        txtImeSetupStatus.text = when (st.nextStep) {
            ImeSetupHelper.SetupStep.ENABLE_IME ->
                "Pas 1: Activează comutatorul «Tastatură D&Ted» în setările Android."
            ImeSetupHelper.SetupStep.PICK_DEFAULT_IME ->
                "Pas 2: Apasă «2. Setează implicită» și alege Tastatură D&Ted."
            ImeSetupHelper.SetupStep.GRANT_MIC ->
                "Pas 3: Acordă permisiunea de microfon pentru dictarea vocală locală."
            ImeSetupHelper.SetupStep.DOWNLOAD_MODEL ->
                "Tastatura este implicită. Motorul vocal se descarcă automat de pe GitHub…"
            ImeSetupHelper.SetupStep.READY ->
                "✓ Tastatură D&Ted implicită, microfon activ și model vocal gata 100% offline!"
        }

        btnSettingsBattery.text = if (st.batteryUnrestricted) {
            "✓ Baterie fundal: Nerestricționată"
        } else {
            "Baterie fundal: Elimină restricțiile (${oem.vendorName})"
        }
        txtAndroidCompatInfo.text = buildString {
            appendLine("Sistem: Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) · ${oem.vendorName} (${oem.romFamily})")
            appendLine("Traseu tastatură: ${oem.keyboardSettingsPath}")
            append(oem.backgroundTip)
        }
        subCatWizard.text = when {
            st.isFullyReady -> "✓ Tastatură activă, implicită și gata de lucru"
            !st.imeEnabled -> "Pasul 1/3: Activează tastatura în Android"
            !st.imeDefault -> "Pasul 2/3: Alege D&Ted ca tastatură implicită"
            !st.micGranted -> "Pasul 3/3: Permite microfonul pentru dictare"
            else -> "Pasul 3/3: Modelul vocal se descarcă automat…"
        }
        subCatVoice.text = if (st.modelReady) {
            "✓ Motor română offline activ · Microfon ${if (st.micGranted) "activ" else "neautorizat"}"
        } else {
            "Se descarcă automat modelul vocal de pe GitHub…"
        }
        val curVer = AndroidAppUpdater.currentInstalledVersion(this)
        subCatSystem.text = "v$curVer · Actualizări GitHub · Baterie · Diagnostic"
    }

    private fun refreshHardwareDiagnosticUi() {
        val tel = LocalWhisperEngine.SharedRecognizer.currentTelemetry(this)
        val ms = if (tel.lastDecodeMs > 0) " · ${tel.lastDecodeMs} ms" else ""
        btnProvider.text = "Execuție: ${tel.confirmedExecution}$ms"
        btnProvider.isEnabled = false
        txtHardwareDiagnostic.text = LocalWhisperEngine.SharedRecognizer.buildHardwareDiagnosticReport(this)
    }

    private fun refreshModelsUi() {
        val active = OfflineModelManager.findAnyInstalled(filesDir, DtedPrefs.getActiveModelId(this))
        val snap = AutoModelProvisioner.currentSnapshot(this)
        modelStatusText.text = when {
            HtpWhisperBridge.isModelInstalled(this) ->
                "✓ Activ acum: Whisper-Large-V3-Turbo FP16 (NPU Qualcomm Hexagon HTP V79 · 0% CPU)"
            active != null -> "✓ Activ acum: ${active.spec.label}"
            snap.state == AutoModelProvisioner.State.DOWNLOADING -> snap.message
            snap.state == AutoModelProvisioner.State.ERROR -> snap.message
            else -> "Se pregătește descărcarea automată Whisper Turbo RO Q4_0 (474 MB) de pe GitHub…"
        }

        updateModelButton(btnModelEekRo, OfflineModelManager.WHISPER_TURBO_CPP_Q5, active?.spec?.id)
        if (::txtHardwareDiagnostic.isInitialized) {
            refreshHardwareDiagnosticUi()
        }
    }

    private fun updateModelButton(btn: Button, spec: OfflineModelManager.ModelSpec, activeId: String?) {
        val installed = OfflineModelManager.isModelReady(filesDir, spec)
        val snap = AutoModelProvisioner.currentSnapshot(this)
        btn.text = when {
            installed && spec.id == activeId -> "✓ Activ"
            installed -> "Folosește"
            snap.state == AutoModelProvisioner.State.DOWNLOADING -> "${snap.percent}%"
            snap.state == AutoModelProvisioner.State.ERROR -> "Reîncearcă"
            else -> "Automat"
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
        AutoModelProvisioner.ensureDefaultModelAsync(this, forceRetry = true)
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
                val spec = OfflineModelManager.WHISPER_TURBO_CPP_Q5
                val targetDir = OfflineModelManager.modelDirectory(filesDir, spec)
                targetDir.mkdirs()
                for (uri in uris) {
                    val name = queryFileName(uri) ?: continue
                    if (name.endsWith(".bin", ignoreCase = true)) {
                        contentResolver.openInputStream(uri)?.use { input ->
                            FileOutputStream(File(targetDir, name)).use { out ->
                                input.copyTo(out, bufferSize = 64 * 1024)
                            }
                        }
                    }
                }
                OfflineModelManager.cleanupLegacyModels(filesDir)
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
        btnImportUsb.isEnabled = enabled
    }

    private fun checkAndInstallAppUpdate(btn: Button) {
        val currentVer = AndroidAppUpdater.currentInstalledVersion(this)
        btn.isEnabled = false
        btn.text = "Verific actualizări pe GitHub…"
        ioExecutor.execute {
            try {
                val latest = AndroidAppUpdater.fetchLatestAndroidRelease()
                if (latest == null || !AndroidAppUpdater.isNewerVersion(latest.version, currentVer)) {
                    runOnUiThread {
                        btn.isEnabled = true
                        btn.text = "✓ Ești la zi (v$currentVer)"
                        Toast.makeText(this, "D&Ted Android v$currentVer este ultima versiune.", Toast.LENGTH_SHORT).show()
                    }
                    return@execute
                }
                runOnUiThread { btn.text = "Descarc v${latest.version}: 0%…" }
                val apkFile = AndroidAppUpdater.downloadApk(this, latest) { pct ->
                    runOnUiThread { btn.text = "Descarc v${latest.version}: $pct%…" }
                }
                runOnUiThread {
                    btn.isEnabled = true
                    btn.text = "Instalează v${latest.version}"
                    val launched = AndroidAppUpdater.launchApkInstaller(this, apkFile)
                    if (!launched) {
                        Toast.makeText(
                            this,
                            "Permite instalarea din D&Ted, apoi apasă din nou pe «Instalează v${latest.version}».",
                            Toast.LENGTH_LONG,
                        ).show()
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    btn.isEnabled = true
                    btn.text = "Caută actualizări D&Ted (v$currentVer)"
                    Toast.makeText(this, "Eroare verificare actualizare: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }
}
