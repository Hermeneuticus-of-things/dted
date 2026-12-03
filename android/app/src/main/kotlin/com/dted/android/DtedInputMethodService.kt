package com.dted.android

import android.Manifest
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Typeface
import android.inputmethodservice.InputMethodService
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.view.inputmethod.InputMethodSubtype
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Tastatură completă Android (InputMethodService) D&Ted — Nivelul 1, 2 și 3:
 * - Dictare 100% locală, 0% Google (Whisper Turbo RO strict / Parakeet TDT v3 / Whisper Base).
 * - Multilingv RO / FR / EN + layout-uri QWERTY / AZERTY / QWERTZ / Colemak / Dvorak.
 * - Predicții locale (top 3), autocorectare cu Undo, Glide Typing 100% local cu traseu vectorial.
 * - Clipboard local cu istoric & fixare (pin) + Text Shortcuts (șabloane).
 * - Panouri Emoji, NumPad separat, Cursor/Editare, One-Handed, Split, Vector Resizable, Incognito.
 */
class DtedInputMethodService : InputMethodService() {

    private enum class AuxPanelType { NONE, EMOJI, CLIPBOARD, CURSOR, NUMPAD }

    private val state = KeyboardState()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var engine: LocalWhisperEngine? = null

    private var rootView: View? = null
    private var fullKeyboardContainer: LinearLayout? = null
    private var compactVoiceBar: View? = null
    private var btnCompactMic: TextView? = null
    private var btnCompactSend: TextView? = null

    private var suggestionsBar: View? = null
    private var sugViews: List<TextView> = emptyList()
    private var auxPanel: LinearLayout? = null
    private var lettersFrame: View? = null
    private var glideOverlay: GlideOverlayView? = null

    private var toolbarRow: View? = null
    private var keyDtedMic: TextView? = null
    private var keyRow4Mic: TextView? = null
    private var keyEmojiBtn: TextView? = null
    private var keyClipboardBtn: TextView? = null
    private var keyCursorBtn: TextView? = null
    private var keyNumpadBtn: TextView? = null
    private var keyUndoBtn: TextView? = null
    private var keyLang: TextView? = null
    private var keySpace: TextView? = null
    private var reviewBar: View? = null
    private var txtReviewStatus: TextView? = null
    private var voicePulseView: VoicePulseView? = null
    private var btnQuickCollapse: TextView? = null
    private var keyMode: TextView? = null
    private var keyComma: TextView? = null
    private var keyEnter: TextView? = null
    private var rowNumbers: LinearLayout? = null
    private var rowDiacritics: LinearLayout? = null
    private var row1: LinearLayout? = null
    private var row2: LinearLayout? = null
    private var row3: LinearLayout? = null
    private var row4: LinearLayout? = null

    private var activeAuxPanel: AuxPanelType = AuxPanelType.NONE
    private var emojiCategoryIndex: Int = 0
    private var isPasswordField: Boolean = false
    private var isNoLearningField: Boolean = false
    private var activeFieldContext: KeyboardState.Companion.FieldContext = KeyboardState.Companion.FieldContext.TEXT
    private var lastCommittedPhrase: String = ""
    private var lastAutoCorrection: Pair<String, String>? = null
    private var hasLiveComposing: Boolean = false
    private var composingNeedsSpace: Boolean = false
    private var appliedKeyboardStyle: String = KeyboardThemeStyler.STYLE_STANDARD
    private var suppressNextScalePrefRebuild: Boolean = false

    // Referințe in-place pentru actualizare rapidă de Shift FĂRĂ removeAllViews()!
    private val letterKeyBindings = mutableListOf<Triple<TextView, String, TextView?>>() // Main TV, base char, corner hint TV
    private val diacriticKeyBindings = mutableListOf<Pair<TextView, String>>()
    private var shiftKeyView: TextView? = null

    // Popup contextual pentru diacritice prin apăsare prelungită + glisare (A -> ă, â; I -> î; S -> ș; T -> ț)
    private var diacriticPopup: PopupWindow? = null
    private var popupVariants: List<String> = emptyList()
    private var popupOptionViews: List<TextView> = emptyList()
    private var popupSelectedIndex: Int = 0
    private var popupAnchorRawX: Float = 0f
    private var pendingLongPressRunnable: Runnable? = null

    // Ascultător live pe SharedPreferences: orice schimbare din Setări se aplică IMEDIAT, fără repornire!
    private val livePrefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        mainHandler.post {
            if (key == "ime_scale_pct" && suppressNextScalePrefRebuild) {
                suppressNextScalePrefRebuild = false
                return@post
            }
            if (rootView != null) {
                syncPreferencesToState()
                applyToolbarAndRowConfig()
                updateLanguageUi()
                updateCompactModeVisibility()
                updateSuggestions()
                rebuildKeys()
            }
        }
    }

    // Glide Typing state
    private val glidePoints = mutableListOf<GlideTypingEngine.Point>()
    private val keyCenterMap = mutableMapOf<Char, GlideTypingEngine.Point>()
    private var isGliding: Boolean = false

    private val backspaceRepeater = object : Runnable {
        override fun run() {
            deleteOneChar()
            mainHandler.postDelayed(this, 55L)
        }
    }

    override fun onCreate() {
        super.onCreate()
        LocalDictionary.preloadAsync(this)
        AutoModelProvisioner.ensureDefaultModelAsync(this)
        LocalWhisperEngine.SharedRecognizer.preloadAsync(this)
        DtedPrefs.prefs(this).registerOnSharedPreferenceChangeListener(livePrefsListener)
        engine = LocalWhisperEngine(
            context = this,
            onPartial = { raw ->
                applyLivePartial(raw)
            },
            onFinal = { raw ->
                if (RomanianTextProcessor.isUndoCommand(raw)) {
                    clearLiveComposing()
                    undoLastPhrase()
                    showStatusBar("Ultima frază a fost ștearsă.")
                    scheduleHideStatusIfIdle()
                    return@LocalWhisperEngine
                }
                val cleaned = RomanianTextProcessor.processDictatedChunk(raw, DtedPrefs.getTerms(this))
                if (cleaned.isNotEmpty()) {
                    commitDictatedText(cleaned)
                } else {
                    clearLiveComposing()
                }
            },
            onStatus = { status ->
                if (status.isBlank()) {
                    hideStatusBar()
                } else {
                    showStatusBar(status)
                    when {
                        status.contains("Scriu", ignoreCase = true) || status.contains("Procesez", ignoreCase = true) ->
                            voicePulseView?.setMode(VoicePulseView.Mode.PROCESSING)
                        engine?.isListening == true && status.contains("Vorbește", ignoreCase = true) ->
                            voicePulseView?.setMode(VoicePulseView.Mode.LISTENING)
                    }
                }
            },
            onStateChanged = { active ->
                if (active && DtedPrefs.isCompactOnDictate(this)) {
                    state.compactVoiceMode = true
                }
                if (active) {
                    voicePulseView?.setMode(VoicePulseView.Mode.LISTENING)
                    btnQuickCollapse?.visibility = if (state.compactVoiceMode) View.GONE else View.VISIBLE
                } else {
                    voicePulseView?.setMode(VoicePulseView.Mode.IDLE)
                    btnQuickCollapse?.visibility = View.GONE
                }
                updateCompactModeVisibility()
                updateMicVisual(active, 0)
            },
            onElapsedSeconds = { sec ->
                if (engine?.isListening == true) {
                    updateMicVisual(true, sec)
                }
            },
            onAudioLevel = { level ->
                if (engine?.isListening == true) {
                    voicePulseView?.updateAudioLevel(level)
                }
            },
        )
    }

    override fun onEvaluateFullscreenMode(): Boolean = false

    override fun onCurrentInputMethodSubtypeChanged(newSubtype: InputMethodSubtype?) {
        super.onCurrentInputMethodSubtypeChanged(newSubtype)
        val tag = newSubtype?.languageTag?.takeIf { it.isNotBlank() } ?: newSubtype?.locale
        if (!tag.isNullOrBlank()) {
            val langCode = ImeSetupHelper.subtypeLocaleToLangCode(tag)
            if (DtedPrefs.getKeyboardLanguage(this) != langCode) {
                DtedPrefs.setKeyboardLanguage(this, langCode)
                LocalWhisperEngine.SharedRecognizer.release()
            }
            if (rootView != null) {
                syncPreferencesToState()
                updateLanguageUi()
                scheduleRebuildKeys()
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreateInputView(): View {
        val view = layoutInflater.inflate(R.layout.view_dted_keyboard, null)
        rootView = view

        // Compatibilitate Android 15/16/17 Edge-to-Edge: respectă bara de navigare / gesturi și decupajele laterale
        val baseLeft = view.paddingLeft
        val baseTop = view.paddingTop
        val baseRight = view.paddingRight
        val baseBottom = view.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(view) { v, insets ->
            val nav = insets.getInsets(
                WindowInsetsCompat.Type.navigationBars() or WindowInsetsCompat.Type.displayCutout(),
            )
            v.setPadding(
                baseLeft + nav.left,
                baseTop,
                baseRight + nav.right,
                baseBottom + nav.bottom,
            )
            insets
        }

        fullKeyboardContainer = view.findViewById(R.id.fullKeyboardContainer)
        compactVoiceBar = view.findViewById(R.id.compactVoiceBar)
        btnCompactMic = view.findViewById(R.id.btnCompactMic)
        btnCompactSend = view.findViewById(R.id.btnCompactSend)
        voicePulseView = view.findViewById(R.id.voicePulseView)
        btnQuickCollapse = view.findViewById(R.id.btnQuickCollapse)
        setupResizeDragHandle(view)
        btnQuickCollapse?.setOnClickListener {
            haptic(it)
            state.compactVoiceMode = true
            btnQuickCollapse?.visibility = View.GONE
            updateCompactModeVisibility()
        }

        suggestionsBar = view.findViewById(R.id.suggestionsBar)
        sugViews = listOf(
            view.findViewById(R.id.sug1),
            view.findViewById(R.id.sug2),
            view.findViewById(R.id.sug3),
        )
        for (sv in sugViews) {
            sv.setOnClickListener {
                val word = sv.text.toString()
                if (word.isNotBlank()) applySuggestion(word)
            }
            // Apăsare lungă pe sugestie -> elimină definitiv cuvântul învățat greșit din dicționarul local
            sv.setOnLongClickListener {
                val word = sv.text.toString().removePrefix("↩ ").trim()
                if (word.isNotBlank() && LocalDictionary.forgetWord(this, word)) {
                    feedback(it, FeedbackManager.HapticEvent.DELETE)
                    showStatusBar("Eliminat din dicționar: $word")
                    scheduleHideStatusIfIdle()
                    updateSuggestions()
                    true
                } else {
                    false
                }
            }
        }

        auxPanel = view.findViewById(R.id.auxPanel)
        lettersFrame = view.findViewById(R.id.lettersFrame)
        glideOverlay = view.findViewById(R.id.glideOverlay)

        toolbarRow = view.findViewById(R.id.toolbarRow)
        keyDtedMic = view.findViewById(R.id.keyDtedMic)
        keyRow4Mic = view.findViewById(R.id.keyRow4Mic)
        keyEmojiBtn = view.findViewById(R.id.keyEmojiPanel)
        keyClipboardBtn = view.findViewById(R.id.keyClipboardPanel)
        keyCursorBtn = view.findViewById(R.id.keyCursorPanel)
        keyNumpadBtn = view.findViewById(R.id.keyNumpadToggle)
        keyUndoBtn = view.findViewById(R.id.keyUndoPhrase)
        keyLang = view.findViewById(R.id.keyLang)
        keySpace = view.findViewById(R.id.keySpace)
        reviewBar = view.findViewById(R.id.reviewBar)
        txtReviewStatus = view.findViewById(R.id.txtReviewStatus)
        keyMode = view.findViewById(R.id.keyMode)
        keyComma = view.findViewById(R.id.keyComma)
        keyEnter = view.findViewById(R.id.keyEnter)

        // Etichete accesibilitate TalkBack pentru comenzile principale
        keyDtedMic?.contentDescription = "Dictare vocală locală D&Ted"
        keyRow4Mic?.contentDescription = "Dictare vocală locală D&Ted"
        keyLang?.contentDescription = "Schimbă limba tastaturii"
        keyEmojiBtn?.contentDescription = "Panou Emoji"
        keyClipboardBtn?.contentDescription = "Panou Clipboard"
        keyCursorBtn?.contentDescription = "Panou Cursor și Redimensionare"
        keyNumpadBtn?.contentDescription = "Tastatură numerică"
        keyUndoBtn?.contentDescription = "Anulează ultima frază"
        keySpace?.contentDescription = "Spațiu, glisează pentru cursor"
        keyEnter?.contentDescription = "Enter"
        keyMode?.contentDescription = "Simboluri și cifre"
        keyComma?.contentDescription = "Virgulă, apăsare lungă pentru Setări"
        view.findViewById<TextView>(R.id.keyPeriod)?.contentDescription = "Punct, apăsare lungă pentru punctuație rapidă"
        view.findViewById<TextView>(R.id.keySettings)?.contentDescription = "Setări tastatură D&Ted"
        view.findViewById<TextView>(R.id.keySwitchIme)?.contentDescription = "Schimbă tastatura"
        rowNumbers = view.findViewById(R.id.rowNumbers)
        rowDiacritics = view.findViewById(R.id.rowDiacritics)
        row1 = view.findViewById(R.id.row1)
        row2 = view.findViewById(R.id.row2)
        row3 = view.findViewById(R.id.row3)
        row4 = view.findViewById(R.id.row4)

        // Bara compactă
        btnCompactMic?.setOnClickListener { onDtedMicTapped() }
        view.findViewById<TextView>(R.id.btnCompactExpand).setOnClickListener {
            state.compactVoiceMode = false
            updateCompactModeVisibility()
        }
        view.findViewById<TextView>(R.id.btnCompactUndo).setOnClickListener { undoLastPhrase() }
        btnCompactSend?.setOnClickListener { handleEnter() }
        view.findViewById<TextView>(R.id.btnCompactSwitchIme).setOnClickListener { showImePicker() }

        // Bara minimalistă stil SwiftKey + buton permanent 🎤 pe rândul 4 când bara e ascunsă
        keyDtedMic?.setOnClickListener { onDtedMicTapped() }
        keyRow4Mic?.setOnClickListener { onDtedMicTapped() }
        view.findViewById<TextView>(R.id.keySettings).setOnClickListener { openSettingsFromIme() }
        keyUndoBtn?.setOnClickListener { undoLastPhrase() }
        view.findViewById<TextView>(R.id.keySwitchIme).setOnClickListener { showImePicker() }

        keyLang?.setOnClickListener {
            val lang = state.cycleLanguage()
            DtedPrefs.setKeyboardLanguage(this, lang.code)
            LocalWhisperEngine.SharedRecognizer.release()
            updateLanguageUi()
            scheduleRebuildKeys()
        }
        keyEmojiBtn?.setOnClickListener {
            toggleAuxPanel(AuxPanelType.EMOJI)
        }
        keyClipboardBtn?.setOnClickListener {
            syncSystemClipboardToStore()
            toggleAuxPanel(AuxPanelType.CLIPBOARD)
        }
        keyCursorBtn?.setOnClickListener {
            toggleAuxPanel(AuxPanelType.CURSOR)
        }
        keyNumpadBtn?.setOnClickListener {
            toggleAuxPanel(AuxPanelType.NUMPAD)
        }

        keyMode?.setOnClickListener {
            activeAuxPanel = AuxPanelType.NONE
            state.toggleMode()
            updateAuxPanelVisibility()
            scheduleRebuildKeys()
        }

        keyComma?.apply {
            setOnClickListener {
                feedback(it, FeedbackManager.HapticEvent.KEY_TAP)
                commitChar(text.toString().ifEmpty { "," })
            }
            // Apăsare lungă pe ',' deschide Setări (util mai ales în profilul Simplă, fără bară superioară!)
            setOnLongClickListener {
                feedback(it, FeedbackManager.HapticEvent.LONG_PRESS)
                openSettingsFromIme()
                true
            }
        }
        // Tasta '.' cu popup contextual de punctuație rapidă la apăsare lungă + glisare (RO/FR/EN)
        val periodKey = view.findViewById<TextView>(R.id.keyPeriod)
        var periodPopupOpened = false
        var periodDownX = 0f
        periodKey.setOnTouchListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    periodDownX = event.rawX
                    periodPopupOpened = false
                    cancelPendingLongPress()
                    val trigger = Runnable {
                        periodPopupOpened = true
                        feedback(v, FeedbackManager.HapticEvent.LONG_PRESS)
                        showDiacriticPopup(v, state.punctuationPopupVariants(), periodDownX)
                    }
                    pendingLongPressRunnable = trigger
                    mainHandler.postDelayed(trigger, DtedPrefs.getLongPressDelayMs(this))
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (periodPopupOpened) {
                        updateDiacriticPopupSelection(v, event.rawX)
                    } else if (abs(event.rawX - periodDownX) > dp(34)) {
                        cancelPendingLongPress()
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    cancelPendingLongPress()
                    if (periodPopupOpened) {
                        val chosen = popupVariants.getOrNull(popupSelectedIndex)
                        dismissDiacriticPopup()
                        periodPopupOpened = false
                        if (!chosen.isNullOrEmpty()) {
                            feedback(v, FeedbackManager.HapticEvent.DIACRITIC_SELECT)
                            commitChar(chosen)
                        }
                    } else {
                        feedback(v, FeedbackManager.HapticEvent.KEY_TAP)
                        commitChar(".")
                    }
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    cancelPendingLongPress()
                    dismissDiacriticPopup()
                    periodPopupOpened = false
                    true
                }
                else -> false
            }
        }

        // Tasta Space cu mod configurabil: CURSOR (glisare cursor) / LANGUAGE (schimbă limba) / OFF
        val spaceKey = view.findViewById<TextView>(R.id.keySpace)
        var spaceStartX = 0f
        var spaceMoved = false
        val stepPx = dp(18).coerceAtLeast(24).toFloat()
        spaceKey.setOnTouchListener { v, event ->
            val swipeMode = DtedPrefs.getSpaceSwipeMode(this)
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    spaceStartX = event.x
                    spaceMoved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.x - spaceStartX
                    if (swipeMode == "CURSOR" && abs(dx) >= stepPx) {
                        sendDownUpKeyEvents(if (dx > 0) KeyEvent.KEYCODE_DPAD_RIGHT else KeyEvent.KEYCODE_DPAD_LEFT)
                        spaceStartX = event.x
                        spaceMoved = true
                    } else if (swipeMode == "LANGUAGE" && !spaceMoved && abs(dx) >= dp(42)) {
                        val lang = state.cycleLanguage()
                        DtedPrefs.setKeyboardLanguage(this, lang.code)
                        LocalWhisperEngine.SharedRecognizer.release()
                        feedback(v, FeedbackManager.HapticEvent.DIACRITIC_SELECT)
                        updateLanguageUi()
                        scheduleRebuildKeys()
                        spaceMoved = true
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!spaceMoved) {
                        feedback(v, FeedbackManager.HapticEvent.KEY_TAP)
                        handleSpaceTap()
                    }
                    true
                }
                else -> false
            }
        }

        keyEnter?.setOnClickListener {
            haptic(it)
            handleEnter()
        }
        keyEnter?.setOnLongClickListener {
            feedback(it, FeedbackManager.HapticEvent.LONG_PRESS)
            toggleAuxPanel(AuxPanelType.EMOJI)
            true
        }
        btnCompactSend?.setOnLongClickListener {
            feedback(it, FeedbackManager.HapticEvent.LONG_PRESS)
            state.compactVoiceMode = false
            updateCompactModeVisibility()
            activeAuxPanel = AuxPanelType.EMOJI
            updateAuxPanelVisibility()
            true
        }

        syncPreferencesToState()
        applyToolbarAndRowConfig()
        updateLanguageUi()
        updateCompactModeVisibility()
        updateMicVisual(engine?.isListening == true, 0)
        rebuildKeys()
        return view
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        syncPreferencesToState()
        applyToolbarAndRowConfig()
        val inputType = info?.inputType ?: 0
        val imeOpts = info?.imeOptions ?: 0
        isPasswordField = KeyboardState.isPasswordInputType(inputType)
        isNoLearningField = (imeOpts and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) != 0
        activeFieldContext = KeyboardState.detectFieldContext(inputType)
        activeAuxPanel = if (activeFieldContext == KeyboardState.Companion.FieldContext.NUMBER_OR_PHONE) {
            AuxPanelType.NUMPAD
        } else {
            AuxPanelType.NONE
        }
        keyComma?.text = when (activeFieldContext) {
            KeyboardState.Companion.FieldContext.EMAIL -> "@"
            KeyboardState.Companion.FieldContext.URI -> "/"
            else -> ","
        }
        if (isPasswordField) {
            state.compactVoiceMode = false
            activeAuxPanel = AuxPanelType.NONE
            if (engine?.isListening == true) engine?.stop()
        }
        updateLanguageUi()
        updateCompactModeVisibility()
        updateAuxPanelVisibility()
        updateEnterLabel()
        updateAutoShift()
        scheduleRebuildKeys()
        updateMicVisual(engine?.isListening == true, 0)
        updateSuggestions()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        mainHandler.removeCallbacks(backspaceRepeater)
        cancelPendingLongPress()
        dismissDiacriticPopup()
        hasLiveComposing = false
        composingNeedsSpace = false
        if (engine?.isListening == true) {
            engine?.stop()
        }
        super.onFinishInputView(finishingInput)
    }

    private fun applyToolbarAndRowConfig() {
        val showToolbar = DtedPrefs.isToolbarEnabled(this)
        toolbarRow?.visibility = if (showToolbar) View.VISIBLE else View.GONE
        // INVARIANT: Dictarea D&Ted rămâne PERMANENT accesibilă chiar dacă bara superioară este ascunsă!
        keyRow4Mic?.visibility = if (showToolbar) View.GONE else View.VISIBLE

        keyEmojiBtn?.visibility = if (DtedPrefs.isToolbarEmojiEnabled(this)) View.VISIBLE else View.GONE
        keyClipboardBtn?.visibility = if (DtedPrefs.isToolbarClipboardEnabled(this)) View.VISIBLE else View.GONE
        keyCursorBtn?.visibility = if (DtedPrefs.isToolbarCursorEnabled(this)) View.VISIBLE else View.GONE
        keyNumpadBtn?.visibility = if (DtedPrefs.isToolbarNumpadEnabled(this)) View.VISIBLE else View.GONE
        keyUndoBtn?.visibility = if (DtedPrefs.isToolbarUndoEnabled(this)) View.VISIBLE else View.GONE
    }

    private fun syncPreferencesToState() {
        state.language = when (DtedPrefs.getKeyboardLanguage(this)) {
            "fr" -> KeyboardState.Language.FR
            "en" -> KeyboardState.Language.EN
            else -> KeyboardState.Language.RO
        }
        state.layoutType = DtedPrefs.getLayoutType(this)
        state.viewMode = DtedPrefs.getViewMode(this)
        applyViewModeAndScale()
    }

    private fun applyViewModeAndScale() {
        val container = fullKeyboardContainer ?: return
        val lp = (container.layoutParams as? LinearLayout.LayoutParams) ?: return
        val screenW = resources.displayMetrics.widthPixels
        when (state.viewMode) {
            KeyboardState.ViewMode.ONE_HANDED_LEFT -> {
                lp.width = (screenW * 0.82f).toInt()
                lp.gravity = Gravity.START
            }
            KeyboardState.ViewMode.ONE_HANDED_RIGHT -> {
                lp.width = (screenW * 0.82f).toInt()
                lp.gravity = Gravity.END
            }
            else -> {
                lp.width = LinearLayout.LayoutParams.MATCH_PARENT
                lp.gravity = Gravity.CENTER_HORIZONTAL
            }
        }
        container.layoutParams = lp

        applyRowHeightsForScale(DtedPrefs.getScalePercent(this))
    }

    private fun applyRowHeightsForScale(scalePct: Int, updateFontsInPlace: Boolean = false) {
        val isLandscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val orientFactor = if (isLandscape) 0.74f else 1.0f
        val scale = (scalePct.coerceIn(80, 135) / 100f) * orientFactor
        val mainRowH = dp((44 * scale).toInt().coerceIn(30, 64))
        val subRowH = dp((34 * scale).toInt().coerceIn(24, 50))
        var changed = false
        listOf(row1, row2, row3, row4).forEach { r ->
            val lp = r?.layoutParams
            if (lp != null && lp.height != mainRowH) {
                lp.height = mainRowH
                r.layoutParams = lp
                changed = true
            }
        }
        listOf(rowNumbers, rowDiacritics).forEach { r ->
            val lp = r?.layoutParams
            if (lp != null && lp.height != subRowH) {
                lp.height = subRowH
                r.layoutParams = lp
                changed = true
            }
        }
        if (updateFontsInPlace && changed) {
            val keySp = (17f * (scalePct.coerceIn(80, 135) / 100f)).coerceIn(13f, 22f)
            for ((tv, _, _) in letterKeyBindings) {
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, keySp)
            }
            val diacSp = (15f * (scalePct.coerceIn(80, 135) / 100f)).coerceIn(12f, 19f)
            for ((tv, _) in diacriticKeyBindings) {
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, diacSp)
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupResizeDragHandle(root: View) {
        val handle = root.findViewById<View>(R.id.keyboardResizeHandle) ?: return
        val pill = root.findViewById<View>(R.id.resizePill)
        val density = resources.displayMetrics.density
        var startRawY = 0f
        var startPct = 100
        var currentPct = 100
        var dragged = false
        var lastTapTime = 0L
        var lastFrameMs = 0L

        handle.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.parent?.requestDisallowInterceptTouchEvent(true)
                    startRawY = event.rawY
                    startPct = DtedPrefs.getScalePercent(this)
                    currentPct = startPct
                    dragged = false
                    lastFrameMs = 0L
                    pill?.animate()?.cancel()
                    pill?.animate()?.alpha(0.95f)?.scaleX(1.35f)?.scaleY(1.25f)?.setDuration(70L)?.start()
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val deltaPx = startRawY - event.rawY // sus = mărește, jos = micșorează (1:1 cu degetul)
                    if (!dragged && abs(deltaPx) > 4f * density) {
                        dragged = true
                        FeedbackManager.performHaptic(this, v, FeedbackManager.HapticEvent.KEY_TAP)
                    }
                    if (dragged) {
                        val now = android.os.SystemClock.uptimeMillis()
                        if (now - lastFrameMs >= 16L) {
                            lastFrameMs = now
                            // ~1.65 dp per 1% => cursa completă 80%..135% e fluidă și naturală (~90dp)
                            val deltaPct = (deltaPx / (1.65f * density)).toInt()
                            val newPct = (startPct + deltaPct).coerceIn(80, 135)
                            if (newPct != currentPct) {
                                currentPct = newPct
                                applyRowHeightsForScale(newPct, updateFontsInPlace = true)
                            }
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.parent?.requestDisallowInterceptTouchEvent(false)
                    pill?.animate()?.cancel()
                    pill?.animate()?.alpha(0.45f)?.scaleX(1f)?.scaleY(1f)?.setDuration(120L)?.start()
                    if (dragged) {
                        suppressNextScalePrefRebuild = true
                        DtedPrefs.setScalePercent(this, currentPct)
                        FeedbackManager.performHaptic(this, v, FeedbackManager.HapticEvent.SUGGESTION_CONFIRM)
                        lettersFrame?.post { captureKeyCenters() }
                    } else if (event.actionMasked == MotionEvent.ACTION_UP) {
                        val now = System.currentTimeMillis()
                        if (now - lastTapTime in 40L..320L) {
                            // Dublu-tap pe mânerul de sus -> resetare silențioasă la 100%
                            lastTapTime = 0L
                            suppressNextScalePrefRebuild = true
                            DtedPrefs.setScalePercent(this, 100)
                            applyRowHeightsForScale(100, updateFontsInPlace = true)
                            FeedbackManager.performHaptic(this, v, FeedbackManager.HapticEvent.SUGGESTION_CONFIRM)
                            lettersFrame?.post { captureKeyCenters() }
                        } else {
                            lastTapTime = now
                        }
                    }
                    true
                }
                else -> false
            }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (rootView != null) {
            applyViewModeAndScale()
            scheduleRebuildKeys()
        }
    }

    private fun toggleAuxPanel(type: AuxPanelType) {
        if (isPasswordField && type == AuxPanelType.CLIPBOARD) return
        activeAuxPanel = if (activeAuxPanel == type) AuxPanelType.NONE else type
        updateAuxPanelVisibility()
    }

    private var cachedLettersHeight: Int = 0

    private fun updateAuxPanelVisibility() {
        val panel = auxPanel ?: return
        if (activeAuxPanel == AuxPanelType.NONE) {
            panel.visibility = View.GONE
            lettersFrame?.visibility = View.VISIBLE
            updateSuggestions()
            return
        }
        val lh = lettersFrame?.height ?: 0
        if (lh > 0) cachedLettersHeight = lh
        lettersFrame?.visibility = View.GONE
        panel.visibility = View.VISIBLE
        if (cachedLettersHeight > 0) {
            panel.minimumHeight = cachedLettersHeight
        }
        panel.removeAllViews()
        when (activeAuxPanel) {
            AuxPanelType.EMOJI -> buildEmojiPanel(panel)
            AuxPanelType.CLIPBOARD -> buildClipboardPanel(panel)
            AuxPanelType.CURSOR -> buildCursorAndResizePanel(panel)
            AuxPanelType.NUMPAD -> buildNumpadPanel(panel)
            AuxPanelType.NONE -> {}
        }
        applyKeyboardGlassStyle()
        updateSuggestions()
    }

    private fun buildEmojiPanel(panel: LinearLayout) {
        val cats = state.emojiCategories()
        val catRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        cats.forEachIndexed { idx, (icon, _) ->
            catRow.addView(
                makeKeyView(icon, 1f, isAction = true, highlighted = idx == emojiCategoryIndex, textSp = 15f) {
                    emojiCategoryIndex = idx
                    updateAuxPanelVisibility()
                },
            )
        }
        catRow.addView(
            makeKeyView("⌫", 1.1f, isAction = true, textSp = 15f) {
                deleteOneChar()
            },
        )
        catRow.addView(
            makeKeyView("ABC", 1.25f, isAction = true, textSp = 12f) {
                activeAuxPanel = AuxPanelType.NONE
                updateAuxPanelVisibility()
            },
        )
        panel.addView(catRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(38)))

        val scroll = ScrollView(this)
        val grid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val emojis = cats[emojiCategoryIndex.coerceIn(0, cats.lastIndex)].second
        for (chunk in emojis.chunked(8)) {
            val r = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            for (e in chunk) {
                r.addView(makeKeyView(e, 1f, isAction = false, textSp = 20f) { commitChar(e) })
            }
            grid.addView(r, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(42)))
        }
        scroll.addView(grid)
        val gridH = (cachedLettersHeight - dp(40)).coerceAtLeast(dp(140))
        panel.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, gridH))
    }

    private fun buildClipboardPanel(panel: LinearLayout) {
        val topRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        topRow.addView(
            makeKeyView("Lipește curent", 2f, isAction = true, highlighted = true, textSp = 12f) {
                pasteClipboard()
            },
        )
        topRow.addView(
            makeKeyView("Curăță istoric", 1.5f, isAction = true, textSp = 11f) {
                ClipboardStore.clearUnpinned(this)
                updateAuxPanelVisibility()
            },
        )
        topRow.addView(
            makeKeyView("ABC", 1f, isAction = true, textSp = 12f) {
                activeAuxPanel = AuxPanelType.NONE
                updateAuxPanelVisibility()
            },
        )
        panel.addView(topRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(36)))

        val scroll = ScrollView(this)
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val items = ClipboardStore.getItems(this)
        if (items.isEmpty()) {
            list.addView(
                TextView(this).apply {
                    text = "Istoricul clipboard este gol (100% local)."
                    setTextColor(ContextCompat.getColor(context, R.color.dted_muted))
                    setPadding(dp(8), dp(12), dp(8), dp(12))
                },
            )
        } else {
            for (item in items.take(12)) {
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }
                val label = (if (item.pinned) "📌 " else "") + item.text.replace('\n', ' ').take(60)
                row.addView(
                    makeKeyView(label, 5f, isAction = false, textSp = 12f) {
                        currentInputConnection?.commitText(item.text, 1)
                        activeAuxPanel = AuxPanelType.NONE
                        updateAuxPanelVisibility()
                    },
                )
                row.addView(
                    makeKeyView(if (item.pinned) "★" else "☆", 0.9f, isAction = true, textSp = 14f) {
                        ClipboardStore.togglePin(this, item.text)
                        updateAuxPanelVisibility()
                    },
                )
                row.addView(
                    makeKeyView("✕", 0.8f, isAction = true, textSp = 12f) {
                        ClipboardStore.deleteItem(this, item.text)
                        updateAuxPanelVisibility()
                    },
                )
                list.addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(40)))
            }
        }
        scroll.addView(list)
        panel.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(145)))
    }

    private fun buildCursorAndResizePanel(panel: LinearLayout) {
        val r1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        r1.addView(makeKeyView("←", 1f, true) { sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_LEFT) })
        r1.addView(makeKeyView("↑", 1f, true) { sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_UP) })
        r1.addView(makeKeyView("↓", 1f, true) { sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_DOWN) })
        r1.addView(makeKeyView("→", 1f, true) { sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_RIGHT) })
        r1.addView(makeKeyView("ABC", 1.1f, true, highlighted = true, textSp = 12f) {
            activeAuxPanel = AuxPanelType.NONE
            updateAuxPanelVisibility()
        })
        panel.addView(r1, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(42)))

        val r2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        r2.addView(makeKeyView("Select. tot", 1.3f, false, textSp = 11f) {
            currentInputConnection?.performContextMenuAction(android.R.id.selectAll)
        })
        r2.addView(makeKeyView("Copiază", 1.1f, false, textSp = 11f) { copyActiveOrLastText() })
        r2.addView(makeKeyView("Taie", 0.9f, false, textSp = 11f) {
            currentInputConnection?.performContextMenuAction(android.R.id.cut)
        })
        r2.addView(makeKeyView("Lipește", 1.1f, false, textSp = 11f) { pasteClipboard() })
        r2.addView(makeKeyView("Editor", 1f, true, textSp = 11f) { openEditorFromIme() })
        panel.addView(r2, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(42)))

        // Rând Vector Resize (mărește / micșorează tastatura + mod O mână / Split / Complet + Incognito)
        val pct = DtedPrefs.getScalePercent(this)
        val r3 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        r3.addView(makeKeyView("A−", 1f, true, textSp = 13f) {
            DtedPrefs.setScalePercent(this, pct - 5)
            applyViewModeAndScale()
            scheduleRebuildKeys()
            updateAuxPanelVisibility()
        })
        r3.addView(makeKeyView("$pct%", 1f, false, textSp = 12f) {
            DtedPrefs.setScalePercent(this, 100)
            applyViewModeAndScale()
            scheduleRebuildKeys()
            updateAuxPanelVisibility()
        })
        r3.addView(makeKeyView("A+", 1f, true, textSp = 13f) {
            DtedPrefs.setScalePercent(this, pct + 5)
            applyViewModeAndScale()
            scheduleRebuildKeys()
            updateAuxPanelVisibility()
        })
        r3.addView(makeKeyView(state.viewMode.label.take(10), 1.6f, true, textSp = 11f) {
            val all = KeyboardState.ViewMode.entries
            val next = all[(all.indexOf(state.viewMode) + 1) % all.size]
            state.viewMode = next
            DtedPrefs.setViewMode(this, next)
            applyViewModeAndScale()
            scheduleRebuildKeys()
            updateAuxPanelVisibility()
        })
        val incog = DtedPrefs.isIncognito(this)
        r3.addView(makeKeyView(if (incog) "🕵 ON" else "🕵", 1f, true, highlighted = incog, textSp = 12f) {
            DtedPrefs.setIncognito(this, !incog)
            updateAuxPanelVisibility()
            updateSuggestions()
        })
        panel.addView(r3, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(42)))
    }

    private fun buildNumpadPanel(panel: LinearLayout) {
        for (row in state.numpadRows()) {
            val lr = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            for (ch in row) {
                lr.addView(makeKeyView(ch, 1f, isAction = ch in "+-*/.,", textSp = 18f) { commitChar(ch) })
            }
            panel.addView(lr, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(44)))
        }
        val bottom = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        bottom.addView(makeKeyView("ABC", 1.5f, true, highlighted = true, textSp = 13f) {
            activeAuxPanel = AuxPanelType.NONE
            updateAuxPanelVisibility()
        })
        bottom.addView(makeKeyView("=", 1f, true, textSp = 16f) { commitChar("=") })
        bottom.addView(makeKeyView("⌫", 1.5f, true, textSp = 17f) { deleteOneChar() })
        panel.addView(bottom, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(40)))
    }

    private fun isPrivateContext(): Boolean =
        isPasswordField || isNoLearningField || DtedPrefs.isIncognito(this)

    private fun handleSpaceTap() {
        val ic = currentInputConnection ?: return
        val before = ic.getTextBeforeCursor(40, 0)?.toString().orEmpty()
        val lastWord = extractCurrentWord(before)

        if (lastWord.isNotEmpty()) {
            // 1. Extindere șablon / Text Shortcut (ex. "adr" -> "Str. ...")
            val shortcut = ClipboardStore.expandShortcut(ClipboardStore.getShortcuts(this), lastWord)
            if (shortcut != null) {
                ic.deleteSurroundingText(lastWord.length, 0)
                ic.commitText("$shortcut ", 1)
                updateAutoShift()
                updateSuggestions()
                return
            }

            // 2. Autocorectare locală (oprită la parole, e-mail și adrese URL!)
            val allowAutoCorrect = !isPasswordField &&
                activeFieldContext != KeyboardState.Companion.FieldContext.EMAIL &&
                activeFieldContext != KeyboardState.Companion.FieldContext.URI &&
                DtedPrefs.isAutoCorrectEnabled(this)
            if (allowAutoCorrect) {
                val learned = if (isPrivateContext()) emptyList() else LocalDictionary.getLearnedWords(this)
                val correction = LocalDictionary.bestAutoCorrection(lastWord, state.language, learned)
                if (correction != null && correction != lastWord) {
                    ic.deleteSurroundingText(lastWord.length, 0)
                    ic.commitText("$correction ", 1)
                    lastAutoCorrection = lastWord to "$correction "
                    updateAutoShift()
                    updateSuggestions()
                    showUndoAutocorrectPill(lastWord)
                    return
                }
            }

            // 3. Învățare locală (respectă Incognito, parole și IME_FLAG_NO_PERSONALIZED_LEARNING)
            if (!isPrivateContext()) {
                LocalDictionary.learnWord(this, lastWord)
            }
        }

        lastAutoCorrection = null
        if (DtedPrefs.isDoubleSpacePeriodEnabled(this) && state.registerSpaceTap(before)) {
            ic.deleteSurroundingText(1, 0)
            ic.commitText(". ", 1)
            updateAutoShift()
            updateKeyLabelsInPlace()
        } else {
            commitChar(" ")
        }
        updateSuggestions()
    }

    private fun extractCurrentWord(textBefore: String): String {
        if (textBefore.isEmpty()) return ""
        val idx = textBefore.indexOfLast { !it.isLetter() && it != '\'' && it != '-' }
        return if (idx < 0) textBefore else textBefore.substring(idx + 1)
    }

    private fun updateSuggestions() {
        val bar = suggestionsBar ?: return
        // Respectă preferința independentă a utilizatorului; ascunde bara de sugestii cât timp reviewBar e vizibilă (zero rând gol!)
        if (state.compactVoiceMode || reviewBar?.visibility == View.VISIBLE || !DtedPrefs.isSuggestionsBarEnabled(this)) {
            bar.visibility = View.GONE
            return
        }
        bar.visibility = View.VISIBLE
        if (activeAuxPanel != AuxPanelType.NONE || isPasswordField || DtedPrefs.isIncognito(this)) {
            for (sv in sugViews) {
                sv.text = ""
                sv.visibility = View.INVISIBLE
            }
            return
        }
        val before = currentInputConnection?.getTextBeforeCursor(32, 0)?.toString().orEmpty()
        val word = extractCurrentWord(before)
        val suggestions = if (word.isEmpty()) {
            // Predicție locală pentru cuvântul următor după spațiu (ex. "Bună " -> ziua / seara / dimineața)
            if (before.endsWith(" ")) {
                val prevWord = extractCurrentWord(before.trimEnd())
                LocalDictionary.predictNextWord(prevWord, state.language, limit = 3)
            } else {
                emptyList()
            }
        } else {
            LocalDictionary.suggest(
                prefix = word,
                lang = state.language,
                learned = if (isPrivateContext()) emptyList() else LocalDictionary.getLearnedWords(this),
                customTermsCsv = DtedPrefs.getTerms(this),
                limit = 3,
            )
        }
        for (i in sugViews.indices) {
            val text = suggestions.getOrNull(i).orEmpty()
            sugViews[i].text = text
            sugViews[i].visibility = if (text.isNotEmpty()) View.VISIBLE else View.INVISIBLE
        }
    }

    private fun showUndoAutocorrectPill(originalWord: String) {
        if (!DtedPrefs.isSuggestionsBarEnabled(this) || sugViews.isEmpty()) return
        sugViews[0].text = "↩ $originalWord"
        sugViews[0].visibility = View.VISIBLE
    }

    private fun applySuggestion(word: String) {
        val ic = currentInputConnection ?: return
        feedback(suggestionsBar, FeedbackManager.HapticEvent.SUGGESTION_CONFIRM)
        // Anulare rapidă a ultimei autocorecturi ("↩ original")
        val auto = lastAutoCorrection
        if (word.startsWith("↩ ") && auto != null) {
            val (orig, replacedWithSpace) = auto
            val before = ic.getTextBeforeCursor(replacedWithSpace.length, 0)?.toString().orEmpty()
            if (before == replacedWithSpace) {
                ic.deleteSurroundingText(replacedWithSpace.length, 0)
                ic.commitText("$orig ", 1)
                lastAutoCorrection = null
                updateAutoShift()
                updateKeyLabelsInPlace()
                updateSuggestions()
                return
            }
        }
        val before = ic.getTextBeforeCursor(32, 0)?.toString().orEmpty()
        val current = extractCurrentWord(before)
        if (current.isNotEmpty()) {
            ic.deleteSurroundingText(current.length, 0)
        }
        ic.commitText("$word ", 1)
        if (!isPrivateContext()) LocalDictionary.learnWord(this, word)
        updateAutoShift()
        updateKeyLabelsInPlace()
        updateSuggestions()
    }

    private fun showImePicker() {
        val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
        imm.showInputMethodPicker()
    }

    private fun openSettingsFromIme() {
        startActivity(Intent(this, SettingsActivity::class.java).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) })
    }

    private fun openEditorFromIme() {
        startActivity(Intent(this, MainActivity::class.java).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) })
    }

    private fun onDtedMicTapped() {
        if (isPasswordField) {
            showStatusBar("Câmp de parolă — dictarea vocală este dezactivată.")
            scheduleHideStatusIfIdle()
            return
        }
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            showStatusBar("Deschid solicitarea permisiunii de microfon…")
            startActivity(
                Intent(this, SettingsActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    putExtra(SettingsActivity.EXTRA_REQUEST_MIC, true)
                },
            )
            return
        }
        val e = engine ?: return
        if (e.isListening) e.stop() else e.start()
    }

    private fun applyLivePartial(raw: String) {
        val ic = currentInputConnection
        if (raw.isBlank()) {
            clearLiveComposing()
            return
        }
        val cleaned = RomanianTextProcessor.processDictatedChunk(raw, DtedPrefs.getTerms(this))
        if (cleaned.isEmpty()) return
        if (ic != null) {
            if (!hasLiveComposing) {
                val before = ic.getTextBeforeCursor(2, 0)?.toString().orEmpty()
                composingNeedsSpace = before.isNotEmpty() && !before.last().isWhitespace() &&
                    !cleaned.startsWith("\n") && cleaned.first() !in ".,;:!?)"
            }
            val preview = (if (composingNeedsSpace) " " else "") + cleaned
            ic.setComposingText(preview, 1)
            hasLiveComposing = true
        }
        showStatusBar("✎ $cleaned")
    }

    private fun clearLiveComposing() {
        if (hasLiveComposing) {
            currentInputConnection?.setComposingText("", 1)
            hasLiveComposing = false
            composingNeedsSpace = false
        }
    }

    private fun commitDictatedText(chunk: String) {
        val ic = currentInputConnection
        if (ic == null) {
            hasLiveComposing = false
            composingNeedsSpace = false
            Log.w("DtedIME", "commitDictatedText: currentInputConnection is NULL, trying Accessibility fallback")
            val typed = DtedAccessibilityService.instance?.commitText(chunk) == true
            if (!typed) {
                val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("D&Ted", chunk))
                showStatusBar("Copiat (câmp inactiv): $chunk")
                scheduleHideStatusIfIdle()
            }
            return
        }
        val beforeContext = if (hasLiveComposing) {
            lastCommittedPhrase
        } else {
            ic.getTextBeforeCursor(80, 0)?.toString().orEmpty()
        }
        val merged = RomanianTextProcessor.mergeWithPreviousSegment(beforeContext, chunk)
        if (merged.isEmpty()) {
            clearLiveComposing()
            return
        }
        val needsSpace = if (hasLiveComposing) {
            composingNeedsSpace
        } else {
            val before = ic.getTextBeforeCursor(2, 0)?.toString().orEmpty()
            before.isNotEmpty() && !before.last().isWhitespace() &&
                !merged.startsWith("\n") && merged.first() !in ".,;:!?)"
        }
        val toCommit = (if (needsSpace) " " else "") + merged
        val ok = ic.commitText(toCommit, 1)
        hasLiveComposing = false
        composingNeedsSpace = false
        Log.i("DtedIME", "commitDictatedText ok=$ok len=${toCommit.length}")
        lastCommittedPhrase = toCommit
        updateAutoShift()
        updateKeyLabelsInPlace()
    }

    private fun scheduleRebuildKeys() {
        rootView?.post { rebuildKeys() }
    }

    /** Actualizează literele, indiciile de diacritice și Shift IN-PLACE, FĂRĂ removeAllViews(). */
    private fun updateKeyLabelsInPlace() {
        if (state.mode != KeyboardState.Mode.LETTERS) return
        val upper = state.isUppercase()
        for ((tv, base, hintTv) in letterKeyBindings) {
            val shown = if (upper) base.uppercase() else base
            tv.text = shown
            hintTv?.text = state.keyCornerHint(shown).orEmpty()
        }
        for ((tv, base) in diacriticKeyBindings) {
            tv.text = if (upper && base != "„" && base != "”") base.uppercase() else base
        }
        shiftKeyView?.let { sv ->
            sv.text = when (state.shift) {
                KeyboardState.ShiftState.OFF -> "⇧"
                KeyboardState.ShiftState.ONCE -> "⬆"
                KeyboardState.ShiftState.CAPS_LOCK -> "⇪"
            }
            val highlighted = state.shift != KeyboardState.ShiftState.OFF
            val glassStyle = DtedPrefs.getKeyboardStyle(this)
            if (glassStyle != KeyboardThemeStyler.STYLE_STANDARD) {
                KeyboardThemeStyler.applySingleButton(sv, glassStyle, isAccent = highlighted, isAction = !highlighted)
                sv.setTypeface(null, if (highlighted) Typeface.BOLD else Typeface.NORMAL)
            } else if (highlighted) {
                sv.setBackgroundResource(R.drawable.bg_key_accent)
                sv.setTextColor(ContextCompat.getColor(this, R.color.dted_on_accent))
                sv.setTypeface(null, Typeface.BOLD)
            } else {
                sv.setBackgroundResource(R.drawable.bg_key_action)
                sv.setTextColor(ContextCompat.getColor(this, R.color.dted_text))
                sv.setTypeface(null, Typeface.NORMAL)
            }
        }
    }

    private fun commitChar(ch: String) {
        val ic = currentInputConnection ?: return
        if (hasLiveComposing) {
            ic.finishComposingText()
            hasLiveComposing = false
            composingNeedsSpace = false
        }
        lastAutoCorrection = null
        ic.commitText(ch, 1)
        if (ch == " " || ch == ".") {
            updateAutoShift()
        } else {
            state.consumeCharacterTyped()
        }
        updateKeyLabelsInPlace()
        updateSuggestions()
    }

    private fun deleteOneChar() {
        val ic = currentInputConnection ?: return
        if (hasLiveComposing) {
            ic.finishComposingText()
            hasLiveComposing = false
            composingNeedsSpace = false
        }
        lastAutoCorrection = null
        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) {
            ic.commitText("", 1)
        } else {
            val before = ic.getTextBeforeCursor(16, 0)
            val utf16Len = if (!before.isNullOrEmpty()) {
                val bi = java.text.BreakIterator.getCharacterInstance()
                val s = before.toString()
                bi.setText(s)
                val end = bi.last()
                val prev = bi.previous()
                if (prev != java.text.BreakIterator.DONE && end > prev) (end - prev) else 1
            } else {
                1
            }
            ic.deleteSurroundingText(utf16Len, 0)
        }
        updateAutoShift()
        updateSuggestions()
    }

    private fun handleEnter() {
        val ic = currentInputConnection ?: return
        if (hasLiveComposing) {
            ic.finishComposingText()
            hasLiveComposing = false
            composingNeedsSpace = false
        }
        val info = currentInputEditorInfo
        val action = (info?.imeOptions ?: 0) and EditorInfo.IME_MASK_ACTION
        val multiLine = ((info?.inputType ?: 0) and EditorInfo.TYPE_TEXT_FLAG_MULTI_LINE) != 0
        if (!multiLine && action in setOf(
                EditorInfo.IME_ACTION_SEND,
                EditorInfo.IME_ACTION_SEARCH,
                EditorInfo.IME_ACTION_GO,
                EditorInfo.IME_ACTION_DONE,
                EditorInfo.IME_ACTION_NEXT,
            )
        ) {
            ic.performEditorAction(action)
        } else {
            ic.commitText("\n", 1)
            updateAutoShift()
            updateKeyLabelsInPlace()
        }
        updateSuggestions()
    }

    private fun syncSystemClipboardToStore() {
        val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        val clip = cm.primaryClip ?: return
        if (clip.itemCount > 0) {
            val txt = clip.getItemAt(0).coerceToText(this)?.toString().orEmpty()
            if (txt.isNotBlank()) ClipboardStore.recordClip(this, txt)
        }
    }

    private fun copyActiveOrLastText() {
        val ic = currentInputConnection
        val selected = ic?.getSelectedText(0)?.toString().orEmpty()
        val textToCopy = when {
            selected.isNotBlank() -> selected
            lastCommittedPhrase.isNotBlank() -> lastCommittedPhrase.trim()
            else -> {
                val before = ic?.getTextBeforeCursor(1000, 0)?.toString().orEmpty()
                val after = ic?.getTextAfterCursor(1000, 0)?.toString().orEmpty()
                (before + after).trim()
            }
        }
        if (textToCopy.isBlank()) {
            showStatusBar("Nimic de copiat.")
            scheduleHideStatusIfIdle()
            return
        }
        val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("D&Ted", textToCopy))
        ClipboardStore.recordClip(this, textToCopy)
        showStatusBar("Copiat (${textToCopy.length} caractere).")
        scheduleHideStatusIfIdle()
    }

    private fun pasteClipboard() {
        val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        val clip = cm.primaryClip
        if (clip == null || clip.itemCount == 0) {
            showStatusBar("Clipboard-ul este gol.")
            scheduleHideStatusIfIdle()
            return
        }
        val text = clip.getItemAt(0).coerceToText(this)?.toString().orEmpty()
        if (text.isNotEmpty()) {
            currentInputConnection?.commitText(text, 1)
            lastCommittedPhrase = text
        }
    }

    private fun undoLastPhrase() {
        val ic = currentInputConnection ?: return
        if (lastCommittedPhrase.isNotEmpty()) {
            val before = ic.getTextBeforeCursor(lastCommittedPhrase.length, 0)?.toString().orEmpty()
            if (before == lastCommittedPhrase) {
                ic.deleteSurroundingText(lastCommittedPhrase.length, 0)
                lastCommittedPhrase = ""
                return
            }
        }
        val before = ic.getTextBeforeCursor(400, 0)?.toString().orEmpty()
        if (before.isEmpty()) return
        val updated = RomanianTextProcessor.removeLastSentence(before)
        val delta = before.length - updated.length
        if (delta > 0) {
            ic.deleteSurroundingText(delta, 0)
        }
    }

    private fun updateAutoShift() {
        if (!DtedPrefs.isAutoCapEnabled(this)) {
            if (state.shift == KeyboardState.ShiftState.ONCE) state.consumeCharacterTyped()
            return
        }
        val before = currentInputConnection?.getTextBeforeCursor(4, 0)
        state.setAutoShiftForEmptyOrSentenceEnd(before)
    }

    private fun updateCompactModeVisibility() {
        val compact = state.compactVoiceMode && !isPasswordField
        compactVoiceBar?.visibility = if (compact) View.VISIBLE else View.GONE
        fullKeyboardContainer?.visibility = if (compact) View.GONE else View.VISIBLE
        if (compact) suggestionsBar?.visibility = View.GONE
    }

    private fun updateEnterLabel() {
        val info = currentInputEditorInfo
        val action = (info?.imeOptions ?: 0) and EditorInfo.IME_MASK_ACTION
        val multiLine = ((info?.inputType ?: 0) and EditorInfo.TYPE_TEXT_FLAG_MULTI_LINE) != 0
        val label = if (!multiLine) {
            when (action) {
                EditorInfo.IME_ACTION_SEARCH -> "🔍"
                EditorInfo.IME_ACTION_SEND -> "➤"
                EditorInfo.IME_ACTION_GO -> "→"
                EditorInfo.IME_ACTION_NEXT -> "⇥"
                EditorInfo.IME_ACTION_DONE -> "✓"
                else -> "↵"
            }
        } else {
            "↵"
        }
        keyEnter?.text = label
        keyEnter?.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
        btnCompactSend?.text = label
    }

    private fun updateLanguageUi() {
        keyLang?.text = state.language.code.uppercase()
        keySpace?.text = state.language.spaceLabel
    }

    private fun updateMicVisual(listening: Boolean, elapsedSec: Int) {
        val timeText = "%d:%02d".format(elapsedSec / 60, elapsedSec % 60)
        val glassStyle = DtedPrefs.getKeyboardStyle(this)
        for (btn in listOfNotNull(keyDtedMic, keyRow4Mic)) {
            if (listening) {
                btn.text = "■ $timeText"
                btn.setBackgroundResource(R.drawable.bg_key_danger)
                btn.setTextColor(ContextCompat.getColor(this, R.color.dted_on_danger))
            } else {
                btn.text = if (isPasswordField) "🔒" else "🎤"
                if (glassStyle != KeyboardThemeStyler.STYLE_STANDARD) {
                    KeyboardThemeStyler.applySingleButton(btn, glassStyle, isAccent = !isPasswordField, isAction = isPasswordField)
                } else {
                    btn.setBackgroundResource(if (isPasswordField) R.drawable.bg_key_action else R.drawable.bg_key_accent)
                    btn.setTextColor(
                        ContextCompat.getColor(this, if (isPasswordField) R.color.dted_text else R.color.dted_on_accent),
                    )
                }
            }
        }
        btnCompactMic?.let { cbtn ->
            if (listening) {
                cbtn.text = "■ Oprește  $timeText"
                cbtn.setBackgroundResource(R.drawable.bg_key_danger)
                cbtn.setTextColor(ContextCompat.getColor(this, R.color.dted_on_danger))
            } else {
                cbtn.text = "🎤 Dictează local"
                if (glassStyle != KeyboardThemeStyler.STYLE_STANDARD) {
                    KeyboardThemeStyler.applySingleButton(cbtn, glassStyle, isAccent = true, isAction = false)
                } else {
                    cbtn.setBackgroundResource(R.drawable.bg_key_accent)
                    cbtn.setTextColor(ContextCompat.getColor(this, R.color.dted_on_accent))
                }
            }
        }
    }

    private fun applyKeyboardGlassStyle() {
        val root = rootView ?: return
        val style = DtedPrefs.getKeyboardStyle(this)
        if (style == KeyboardThemeStyler.STYLE_STANDARD) {
            if (appliedKeyboardStyle != KeyboardThemeStyler.STYLE_STANDARD) {
                appliedKeyboardStyle = style
                setInputView(onCreateInputView())
            }
            return
        }
        appliedKeyboardStyle = style
        val accentIds = setOf(R.id.keyEnter, R.id.keyDtedMic, R.id.keyRow4Mic, R.id.btnCompactSend)
        val actionIds = setOf(
            R.id.keyLang, R.id.keyEmojiPanel, R.id.keyClipboardPanel, R.id.keyCursorPanel,
            R.id.keyNumpadToggle, R.id.keyUndoPhrase, R.id.keySettings, R.id.keySwitchIme,
            R.id.keyMode, R.id.keyComma, R.id.keyPeriod, R.id.btnQuickCollapse,
            R.id.btnCompactExpand, R.id.btnCompactUndo, R.id.btnCompactSwitchIme,
            R.id.sug1, R.id.sug2, R.id.sug3,
        )
        KeyboardThemeStyler.applyToKeyboardRoot(root, style, accentIds, actionIds, R.id.reviewBar)
        if (engine?.isListening == true) {
            updateMicVisual(true, 0)
        }
        if (state.shift != KeyboardState.ShiftState.OFF) {
            shiftKeyView?.let { KeyboardThemeStyler.applySingleButton(it, style, isAccent = true, isAction = false) }
        }
    }

    private fun showStatusBar(text: String) {
        suggestionsBar?.visibility = View.GONE
        reviewBar?.visibility = View.VISIBLE
        txtReviewStatus?.text = text
    }

    private fun hideStatusBar() {
        voicePulseView?.setMode(VoicePulseView.Mode.IDLE)
        btnQuickCollapse?.visibility = View.GONE
        reviewBar?.visibility = View.GONE
        updateSuggestions()
    }

    private fun scheduleHideStatusIfIdle() {
        mainHandler.postDelayed({
            if (engine?.isListening != true) hideStatusBar()
        }, 2000L)
    }

    private fun feedback(view: View?, event: FeedbackManager.HapticEvent) {
        FeedbackManager.performHaptic(this, view, event)
        FeedbackManager.performSound(this, event)
        if (view != null && event != FeedbackManager.HapticEvent.KEY_TAP) {
            FeedbackManager.animateLiquidGlassTapBounce(this, view)
        }
    }

    private fun haptic(view: View) {
        feedback(view, FeedbackManager.HapticEvent.KEY_TAP)
        FeedbackManager.animateLiquidGlassTapBounce(this, view)
    }

    private fun deletePreviousWord() {
        val ic = currentInputConnection ?: return
        if (hasLiveComposing) {
            ic.finishComposingText()
            hasLiveComposing = false
            composingNeedsSpace = false
        }
        val before = ic.getTextBeforeCursor(64, 0)?.toString().orEmpty()
        if (before.isEmpty()) return
        var i = before.length
        while (i > 0 && before[i - 1].isWhitespace()) i--
        while (i > 0 && !before[i - 1].isWhitespace()) i--
        val toDelete = before.length - i
        if (toDelete > 0) {
            ic.deleteSurroundingText(toDelete, 0)
            updateAutoShift()
            updateKeyLabelsInPlace()
            updateSuggestions()
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun rebuildKeys() {
        val numRow = rowNumbers ?: return
        val diacRow = rowDiacritics ?: return
        val r1 = row1 ?: return
        val r2 = row2 ?: return
        val r3 = row3 ?: return

        numRow.removeAllViews()
        diacRow.removeAllViews()
        r1.removeAllViews()
        r2.removeAllViews()
        r3.removeAllViews()
        keyCenterMap.clear()
        letterKeyBindings.clear()
        diacriticKeyBindings.clear()
        shiftKeyView = null

        val scale = DtedPrefs.getScalePercent(this) / 100f
        val keySp = (17f * scale).coerceIn(13f, 22f)
        val isSplit = state.viewMode == KeyboardState.ViewMode.SPLIT

        keyMode?.text = if (state.mode == KeyboardState.Mode.LETTERS) "123" else "ABC"

        val showNums = DtedPrefs.isNumberRowEnabled(this) && state.mode == KeyboardState.Mode.LETTERS
        numRow.visibility = if (showNums) View.VISIBLE else View.GONE
        if (showNums) {
            val nums = state.numberRow()
            val midNum = nums.size / 2
            nums.forEachIndexed { idx, d ->
                if (isSplit && idx == midNum) {
                    numRow.addView(View(this), LinearLayout.LayoutParams(dp(36), LinearLayout.LayoutParams.MATCH_PARENT))
                }
                numRow.addView(makeKeyView(d, 1f, isAction = true, textSp = (14f * scale).coerceIn(11f, 18f)) { commitChar(d) })
            }
        }

        val showDiac = state.shouldShowDiacriticsRow(DtedPrefs.isDiacriticsRowEnabled(this))
        diacRow.visibility = if (showDiac) View.VISIBLE else View.GONE
        if (showDiac) {
            for (ch in state.diacriticsRow()) {
                val base = ch.lowercase()
                var tvRef: TextView? = null
                val tv = makeKeyView(ch, 1f, isAction = true, textSp = (15f * scale).coerceIn(12f, 19f)) {
                    commitChar(tvRef?.text?.toString() ?: ch)
                }
                tvRef = tv
                diacriticKeyBindings.add(tv to base)
                diacRow.addView(tv)
            }
        }

        val rows = state.rows()
        addKeyRow(r1, rows[0], keySp, isSplit)
        addKeyRow(r2, rows[1], keySp, isSplit)

        if (state.mode == KeyboardState.Mode.LETTERS) {
            val shiftLabel = when (state.shift) {
                KeyboardState.ShiftState.OFF -> "⇧"
                KeyboardState.ShiftState.ONCE -> "⬆"
                KeyboardState.ShiftState.CAPS_LOCK -> "⇪"
            }
            val sv = makeKeyView(
                label = shiftLabel,
                weight = 1.45f,
                isAction = true,
                highlighted = state.shift != KeyboardState.ShiftState.OFF,
                textSp = keySp,
            ) {
                state.onShiftTap()
                updateKeyLabelsInPlace()
            }
            shiftKeyView = sv
            r3.addView(sv)
        }

        addKeyRow(r3, rows[2], keySp, isSplit)

        val backspaceView = makeKeyView("⌫", weight = 1.45f, isAction = true, textSp = keySp) {}
        backspaceView.contentDescription = "Șterge (glisează spre stânga pentru un cuvânt întreg)"
        var bsDownX = 0f
        var bsSwipedWord = false
        backspaceView.setOnTouchListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    bsDownX = event.rawX
                    bsSwipedWord = false
                    feedback(v, FeedbackManager.HapticEvent.DELETE)
                    deleteOneChar()
                    mainHandler.removeCallbacks(backspaceRepeater)
                    mainHandler.postDelayed(backspaceRepeater, 350L)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (!bsSwipedWord && (bsDownX - event.rawX) >= dp(36)) {
                        bsSwipedWord = true
                        mainHandler.removeCallbacks(backspaceRepeater)
                        feedback(v, FeedbackManager.HapticEvent.DELETE)
                        deletePreviousWord()
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    mainHandler.removeCallbacks(backspaceRepeater)
                    updateKeyLabelsInPlace()
                    true
                }
                else -> false
            }
        }
        r3.addView(backspaceView)

        // Aplică tema Liquid Glass (dacă este activată) + colectează centrele tastelor pentru Glide Typing
        applyKeyboardGlassStyle()
        lettersFrame?.post { captureKeyCenters() }
    }

    private fun addKeyRow(rowLayout: LinearLayout, keys: List<String>, textSp: Float, isSplit: Boolean) {
        val mid = keys.size / 2
        keys.forEachIndexed { idx, ch ->
            if (isSplit && idx == mid) {
                val spacer = View(this)
                rowLayout.addView(spacer, LinearLayout.LayoutParams(dp(36), LinearLayout.LayoutParams.MATCH_PARENT))
            }
            val keyView = makeLetterKeyView(ch, textSp)
            rowLayout.addView(keyView)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun makeLetterKeyView(label: String, textSp: Float): View {
        val marginPx = dp(2)
        val isLetterMode = state.mode == KeyboardState.Mode.LETTERS && label.length == 1 && label[0].isLetter()
        val cornerHint = if (isLetterMode) state.keyCornerHint(label) else null

        val mainTv = TextView(this).apply {
            text = label
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, textSp)
            setTextColor(ContextCompat.getColor(context, R.color.dted_text))
        }

        val container: View
        var hintTv: TextView? = null
        if (cornerHint != null) {
            val frame = FrameLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                    setMargins(marginPx, marginPx, marginPx, marginPx)
                }
                setBackgroundResource(R.drawable.bg_key_normal)
            }
            frame.addView(
                mainTv,
                FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT),
            )
            hintTv = TextView(this).apply {
                text = cornerHint
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f)
                setTextColor(ContextCompat.getColor(context, R.color.dted_muted))
                setPadding(0, dp(2), dp(4), 0)
            }
            frame.addView(
                hintTv,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP or Gravity.END,
                ),
            )
            container = frame
        } else {
            mainTv.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                setMargins(marginPx, marginPx, marginPx, marginPx)
            }
            mainTv.setBackgroundResource(R.drawable.bg_key_normal)
            container = mainTv
        }
        FeedbackManager.onKeyReleaseVisual(this, container)

        if (isLetterMode) {
            val base = label.lowercase()
            letterKeyBindings.add(Triple(mainTv, base, hintTv))
            container.tag = base[0]
        }

        var downRawX = 0f
        var downRawY = 0f
        var popupOpened = false

        container.setOnTouchListener { v, event ->
            val frame = lettersFrame
            val glideEnabled = isLetterMode && DtedPrefs.isGlideEnabled(this) && !isPasswordField && frame != null
            var fx = 0f
            var fy = 0f
            if (glideEnabled && frame != null) {
                val locKey = IntArray(2)
                val locFrame = IntArray(2)
                v.getLocationOnScreen(locKey)
                frame.getLocationOnScreen(locFrame)
                fx = (locKey[0] - locFrame[0]) + event.x
                fy = (locKey[1] - locFrame[1]) + event.y
            }

            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    popupOpened = false
                    isGliding = false
                    val currentLabel = mainTv.text.toString()
                    FeedbackManager.onKeyPressVisual(this, v, rootView, currentLabel)
                    if (glideEnabled) {
                        glidePoints.clear()
                        glidePoints.add(GlideTypingEngine.Point(fx, fy))
                    }
                    cancelPendingLongPress()
                    val variants = state.longPressVariants(currentLabel)
                    if (variants.isNotEmpty()) {
                        val trigger = Runnable {
                            if (!isGliding) {
                                popupOpened = true
                                FeedbackManager.dismissKeyPreviewPopup()
                                feedback(v, FeedbackManager.HapticEvent.LONG_PRESS)
                                showDiacriticPopup(v, variants, downRawX)
                            }
                        }
                        pendingLongPressRunnable = trigger
                        mainHandler.postDelayed(trigger, DtedPrefs.getLongPressDelayMs(this))
                    }
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (popupOpened) {
                        updateDiacriticPopupSelection(v, event.rawX)
                        return@setOnTouchListener true
                    }
                    val moveDist = hypot((event.rawX - downRawX).toDouble(), (event.rawY - downRawY).toDouble())
                    if (glideEnabled && moveDist > dp(48)) {
                        cancelPendingLongPress()
                        FeedbackManager.dismissKeyPreviewPopup()
                        isGliding = true
                    } else if (moveDist > dp(34)) {
                        cancelPendingLongPress()
                    }
                    if (isGliding) {
                        glidePoints.add(GlideTypingEngine.Point(fx, fy))
                        glideOverlay?.updateTrail(glidePoints)
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    FeedbackManager.onKeyReleaseVisual(this, v)
                    cancelPendingLongPress()
                    if (popupOpened) {
                        val chosen = popupVariants.getOrNull(popupSelectedIndex)
                        dismissDiacriticPopup()
                        popupOpened = false
                        if (!chosen.isNullOrEmpty()) {
                            feedback(v, FeedbackManager.HapticEvent.DIACRITIC_SELECT)
                            commitChar(chosen)
                        }
                    } else if (isGliding) {
                        glideOverlay?.clearTrail()
                        val matches = GlideTypingEngine.recognize(
                            rawPath = glidePoints.toList(),
                            keyCenters = keyCenterMap,
                            lang = state.language,
                            learned = LocalDictionary.getLearnedWords(this),
                            limit = 3,
                        )
                        glidePoints.clear()
                        isGliding = false
                        if (matches.isNotEmpty()) {
                            val top = if (state.isUppercase()) {
                                matches.first().replaceFirstChar { it.uppercase() }
                            } else {
                                matches.first()
                            }
                            commitDictatedText(top)
                            currentInputConnection?.commitText(" ", 1)
                            showGlideAlternatives(matches)
                        }
                    } else {
                        glidePoints.clear()
                        feedback(v, FeedbackManager.HapticEvent.KEY_TAP)
                        commitChar(mainTv.text.toString())
                    }
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    FeedbackManager.onKeyReleaseVisual(this, v)
                    cancelPendingLongPress()
                    dismissDiacriticPopup()
                    popupOpened = false
                    if (isGliding) {
                        glideOverlay?.clearTrail()
                        glidePoints.clear()
                        isGliding = false
                    }
                    true
                }
                else -> false
            }
        }
        return container
    }

    private fun cancelPendingLongPress() {
        pendingLongPressRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingLongPressRunnable = null
    }

    private fun showDiacriticPopup(anchor: View, variants: List<String>, startRawX: Float) {
        dismissDiacriticPopup()
        popupVariants = variants
        popupSelectedIndex = 0
        popupAnchorRawX = startRawX

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundResource(R.drawable.bg_editor_paper)
            setPadding(dp(4), dp(4), dp(4), dp(4))
            elevation = dp(8).toFloat()
        }
        val pills = mutableListOf<TextView>()
        val pillW = dp(44)
        val pillH = dp(44)
        for ((idx, ch) in variants.withIndex()) {
            val tv = TextView(this).apply {
                layoutParams = LinearLayout.LayoutParams(pillW, pillH).apply {
                    setMargins(dp(2), 0, dp(2), 0)
                }
                text = ch
                gravity = Gravity.CENTER
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
                setTypeface(null, Typeface.BOLD)
            }
            applyPopupPillStyle(tv, selected = idx == 0)
            pills.add(tv)
            row.addView(tv)
        }
        popupOptionViews = pills

        val popup = PopupWindow(
            row,
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
            false,
        ).apply {
            isTouchable = false
            isClippingEnabled = true
        }
        row.measure(
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
        )
        val popupW = row.measuredWidth
        val popupH = row.measuredHeight
        val loc = IntArray(2)
        anchor.getLocationInWindow(loc)
        val screenW = resources.displayMetrics.widthPixels
        val targetX = (loc[0] + (anchor.width - popupW) / 2).coerceIn(dp(6), (screenW - popupW - dp(6)).coerceAtLeast(dp(6)))
        val targetY = (loc[1] - popupH - dp(8)).coerceAtLeast(dp(6))
        try {
            popup.showAtLocation(rootView ?: anchor, Gravity.NO_GRAVITY, targetX, targetY)
            diacriticPopup = popup
        } catch (e: Exception) {
            Log.w("DtedIME", "Popup show skipped: ${e.message}")
        }
    }

    private fun updateDiacriticPopupSelection(v: View, currentRawX: Float) {
        if (popupVariants.size <= 1) return
        val stepPx = dp(38).toFloat().coerceAtLeast(36f)
        val deltaSteps = ((currentRawX - popupAnchorRawX) / stepPx).toInt()
        val newIdx = deltaSteps.coerceIn(0, popupVariants.lastIndex)
        if (newIdx != popupSelectedIndex) {
            popupSelectedIndex = newIdx
            feedback(v, FeedbackManager.HapticEvent.DIACRITIC_SELECT)
            popupOptionViews.forEachIndexed { idx, tv ->
                applyPopupPillStyle(tv, selected = idx == popupSelectedIndex)
            }
        }
    }

    private fun applyPopupPillStyle(tv: TextView, selected: Boolean) {
        if (selected) {
            tv.setBackgroundResource(R.drawable.bg_key_accent)
            tv.setTextColor(ContextCompat.getColor(this, R.color.dted_on_accent))
        } else {
            tv.setBackgroundResource(R.drawable.bg_key_normal)
            tv.setTextColor(ContextCompat.getColor(this, R.color.dted_text))
        }
    }

    private fun dismissDiacriticPopup() {
        try {
            diacriticPopup?.dismiss()
        } catch (_: Exception) {
        }
        diacriticPopup = null
        popupVariants = emptyList()
        popupOptionViews = emptyList()
        popupSelectedIndex = 0
    }

    private fun showGlideAlternatives(matches: List<String>) {
        val bar = suggestionsBar ?: return
        if (matches.size <= 1 || reviewBar?.visibility == View.VISIBLE) return
        bar.visibility = View.VISIBLE
        for (i in sugViews.indices) {
            val w = matches.getOrNull(i).orEmpty()
            sugViews[i].text = w
            sugViews[i].visibility = if (w.isNotEmpty()) View.VISIBLE else View.INVISIBLE
        }
    }

    private fun captureKeyCenters() {
        val frame = lettersFrame ?: return
        val area = rootView?.findViewById<View>(R.id.lettersArea)
        val overlay = glideOverlay
        if (area != null && overlay != null && area.height > 0 && overlay.layoutParams.height != area.height) {
            overlay.layoutParams = overlay.layoutParams.apply { height = area.height }
        }
        val locFrame = IntArray(2)
        frame.getLocationOnScreen(locFrame)
        keyCenterMap.clear()
        for (row in listOfNotNull(row1, row2, row3)) {
            for (i in 0 until row.childCount) {
                val child = row.getChildAt(i)
                val ch = child.tag as? Char ?: continue
                val loc = IntArray(2)
                child.getLocationOnScreen(loc)
                val cx = (loc[0] - locFrame[0]) + child.width / 2f
                val cy = (loc[1] - locFrame[1]) + child.height / 2f
                keyCenterMap[ch] = GlideTypingEngine.Point(cx, cy)
            }
        }
    }

    private fun makeKeyView(
        label: String,
        weight: Float,
        isAction: Boolean,
        highlighted: Boolean = false,
        textSp: Float = 17f,
        longPressAlt: String? = null,
        onClick: () -> Unit,
    ): TextView {
        val marginPx = dp(2)
        val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, weight).apply {
            setMargins(marginPx, marginPx, marginPx, marginPx)
        }
        return TextView(this).apply {
            layoutParams = lp
            text = label
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, textSp)
            if (highlighted) {
                setBackgroundResource(R.drawable.bg_key_accent)
                setTextColor(ContextCompat.getColor(context, R.color.dted_on_accent))
                setTypeface(null, Typeface.BOLD)
            } else {
                setBackgroundResource(if (isAction) R.drawable.bg_key_action else R.drawable.bg_key_normal)
                setTextColor(ContextCompat.getColor(context, R.color.dted_text))
            }
            setOnClickListener {
                haptic(it)
                onClick()
            }
            if (longPressAlt != null) {
                setOnLongClickListener {
                    haptic(it)
                    commitChar(longPressAlt)
                    true
                }
            }
        }
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).toInt()

    override fun onDestroy() {
        DtedPrefs.prefs(this).unregisterOnSharedPreferenceChangeListener(livePrefsListener)
        mainHandler.removeCallbacks(backspaceRepeater)
        cancelPendingLongPress()
        dismissDiacriticPopup()
        engine?.stop()
        super.onDestroy()
    }
}
