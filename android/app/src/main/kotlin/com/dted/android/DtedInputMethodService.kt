package com.dted.android

import android.Manifest
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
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
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import kotlin.math.abs

/**
 * Tastatură completă Android (InputMethodService) cu motor D&Ted 100% LOCAL (Parakeet TDT v3 / Whisper ONNX).
 *
 * - ZERO Google (fără SpeechRecognizer, fără Google Play Services, fără servere).
 * - Mod Dual inteligent: Tastatură completă (QWERTY + diacritice + swipe cursor pe Space + long-press)
 *   SAU Bară Compactă de Dictare (~52 dp) care lasă 90% din WhatsApp / Telegram / Note vizibil!
 * - Scrie DIRECT în câmpul de mesaj al oricărei aplicații prin InputConnection nativ.
 * - Blochează automat dictarea vocală în câmpuri de parolă / PIN.
 */
class DtedInputMethodService : InputMethodService() {

    private val state = KeyboardState()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var engine: LocalWhisperEngine? = null

    private var rootView: View? = null
    private var fullKeyboardContainer: View? = null
    private var compactVoiceBar: View? = null
    private var btnCompactMic: TextView? = null
    private var btnCompactSend: TextView? = null

    private var keyDtedMic: TextView? = null
    private var keyLang: TextView? = null
    private var keySpace: TextView? = null
    private var reviewBar: View? = null
    private var txtReviewStatus: TextView? = null
    private var btnReviewInsert: TextView? = null
    private var btnReviewClear: TextView? = null
    private var keyMode: TextView? = null
    private var keyEnter: TextView? = null
    private var rowNumbers: LinearLayout? = null
    private var rowDiacritics: LinearLayout? = null
    private var row1: LinearLayout? = null
    private var row2: LinearLayout? = null
    private var row3: LinearLayout? = null

    private var isPasswordField: Boolean = false
    private var pendingReviewText: String = ""
    private var lastCommittedPhrase: String = ""

    private val backspaceRepeater = object : Runnable {
        override fun run() {
            deleteOneChar()
            mainHandler.postDelayed(this, 55L)
        }
    }

    override fun onCreate() {
        super.onCreate()
        state.reviewBeforeInsert = DtedPrefs.isReviewMode(this)

        engine = LocalWhisperEngine(
            context = this,
            onPartial = { partial ->
                if (partial.isNotEmpty()) {
                    showStatusBar(partial, showInsertActions = false)
                }
            },
            onFinal = { raw ->
                if (RomanianTextProcessor.isUndoCommand(raw)) {
                    undoLastPhrase()
                    showStatusBar("Ultima frază a fost ștearsă.", showInsertActions = false)
                    scheduleHideStatusIfIdle()
                    return@LocalWhisperEngine
                }
                val cleaned = RomanianTextProcessor.processDictatedChunk(raw, DtedPrefs.getTerms(this))
                if (cleaned.isNotEmpty()) {
                    // Scrie ÎNTOTDEAUNA direct în câmpul aplicației active (SMS, WhatsApp, Telegram, Note etc.)
                    commitDictatedText(cleaned)
                }
            },
            onStatus = { status ->
                if (pendingReviewText.isEmpty()) {
                    val listening = engine?.isListening == true
                    if (listening || status.startsWith("Transcriu") || status.startsWith("Descarcă") || status.startsWith("Eroare") || status.startsWith("Microfonul")) {
                        showStatusBar(status, showInsertActions = false)
                    } else {
                        hideStatusBar()
                    }
                }
            },
            onStateChanged = { active ->
                if (active && DtedPrefs.isCompactOnDictate(this)) {
                    state.compactVoiceMode = true
                }
                updateCompactModeVisibility()
                updateMicVisual(active, 0)
            },
            onElapsedSeconds = { sec ->
                if (engine?.isListening == true) {
                    updateMicVisual(true, sec)
                }
            },
        )
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreateInputView(): View {
        val view = layoutInflater.inflate(R.layout.view_dted_keyboard, null)
        rootView = view

        fullKeyboardContainer = view.findViewById(R.id.fullKeyboardContainer)
        compactVoiceBar = view.findViewById(R.id.compactVoiceBar)
        btnCompactMic = view.findViewById(R.id.btnCompactMic)
        btnCompactSend = view.findViewById(R.id.btnCompactSend)

        keyDtedMic = view.findViewById(R.id.keyDtedMic)
        keyLang = view.findViewById(R.id.keyLang)
        keySpace = view.findViewById(R.id.keySpace)
        reviewBar = view.findViewById(R.id.reviewBar)
        txtReviewStatus = view.findViewById(R.id.txtReviewStatus)
        btnReviewInsert = view.findViewById(R.id.btnReviewInsert)
        btnReviewClear = view.findViewById(R.id.btnReviewClear)
        keyMode = view.findViewById(R.id.keyMode)
        keyEnter = view.findViewById(R.id.keyEnter)
        rowNumbers = view.findViewById(R.id.rowNumbers)
        rowDiacritics = view.findViewById(R.id.rowDiacritics)
        row1 = view.findViewById(R.id.row1)
        row2 = view.findViewById(R.id.row2)
        row3 = view.findViewById(R.id.row3)

        // Bara compactă de dictare (lasă 90% din Telegram/WhatsApp vizibil)
        btnCompactMic?.setOnClickListener { onDtedMicTapped() }
        view.findViewById<TextView>(R.id.btnCompactExpand).setOnClickListener {
            state.compactVoiceMode = false
            updateCompactModeVisibility()
        }
        view.findViewById<TextView>(R.id.btnCompactUndo).setOnClickListener { undoLastPhrase() }
        btnCompactSend?.setOnClickListener { handleEnter() }
        view.findViewById<TextView>(R.id.btnCompactSwitchIme).setOnClickListener { showImePicker() }

        // Bara tastaturii complete (stil SwiftKey: minimalistă, cu ⚙ Setări și 🎤 mic)
        keyDtedMic?.setOnClickListener { onDtedMicTapped() }
        view.findViewById<TextView>(R.id.keySettings).setOnClickListener { openSettingsFromIme() }
        view.findViewById<TextView>(R.id.keyCollapseCompact).setOnClickListener {
            state.compactVoiceMode = true
            updateCompactModeVisibility()
        }

        keyLang?.setOnClickListener {
            val lang = state.toggleLanguage()
            DtedPrefs.setKeyboardLanguage(this, lang.code)
            LocalWhisperEngine.SharedRecognizer.release()
            updateLanguageUi()
            rebuildKeys()
        }

        view.findViewById<TextView>(R.id.keyCopy).setOnClickListener { copyActiveOrLastText() }
        view.findViewById<TextView>(R.id.keyPaste).setOnClickListener { pasteClipboard() }
        view.findViewById<TextView>(R.id.keyUndoPhrase).setOnClickListener { undoLastPhrase() }
        val switchImeView = view.findViewById<TextView>(R.id.keySwitchIme)
        switchImeView.setOnClickListener { showImePicker() }
        switchImeView.setOnLongClickListener {
            openSettingsFromIme()
            true
        }

        btnReviewInsert?.setOnClickListener {
            if (pendingReviewText.isNotEmpty()) {
                commitDictatedText(pendingReviewText)
                pendingReviewText = ""
                hideStatusBar()
            }
        }
        btnReviewClear?.setOnClickListener {
            pendingReviewText = ""
            hideStatusBar()
        }

        keyMode?.setOnClickListener {
            state.toggleMode()
            rebuildKeys()
        }

        view.findViewById<TextView>(R.id.keyComma).setOnClickListener {
            haptic(it)
            commitChar(",")
        }
        view.findViewById<TextView>(R.id.keyPeriod).setOnClickListener {
            haptic(it)
            commitChar(".")
        }

        // Tasta Space cu swipe stânga/dreapta pentru mutarea cursorului + dublu-spațiu -> ". "
        val spaceKey = view.findViewById<TextView>(R.id.keySpace)
        var spaceStartX = 0f
        var spaceMovedCursor = false
        val stepPx = dp(18).coerceAtLeast(24).toFloat()
        spaceKey.setOnTouchListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    spaceStartX = event.x
                    spaceMovedCursor = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.x - spaceStartX
                    if (abs(dx) >= stepPx) {
                        val keyCode = if (dx > 0) KeyEvent.KEYCODE_DPAD_RIGHT else KeyEvent.KEYCODE_DPAD_LEFT
                        sendDownUpKeyEvents(keyCode)
                        spaceStartX = event.x
                        spaceMovedCursor = true
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!spaceMovedCursor) {
                        haptic(v)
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

        state.language = if (DtedPrefs.getKeyboardLanguage(this) == "en") {
            KeyboardState.Language.EN
        } else {
            KeyboardState.Language.RO
        }
        updateLanguageUi()
        updateCompactModeVisibility()
        updateMicVisual(engine?.isListening == true, 0)
        rebuildKeys()
        return view
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        state.reviewBeforeInsert = DtedPrefs.isReviewMode(this)
        state.language = if (DtedPrefs.getKeyboardLanguage(this) == "en") {
            KeyboardState.Language.EN
        } else {
            KeyboardState.Language.RO
        }
        isPasswordField = KeyboardState.isPasswordInputType(info?.inputType ?: 0)
        if (isPasswordField) {
            state.compactVoiceMode = false
            if (engine?.isListening == true) engine?.stop()
        }
        updateLanguageUi()
        updateCompactModeVisibility()
        updateEnterLabel(info)
        updateAutoShift()
        rebuildKeys()
        updateMicVisual(engine?.isListening == true, 0)
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        mainHandler.removeCallbacks(backspaceRepeater)
        if (engine?.isListening == true) {
            engine?.stop()
        }
        super.onFinishInputView(finishingInput)
    }

    private fun handleSpaceTap() {
        val ic = currentInputConnection ?: return
        val before = ic.getTextBeforeCursor(4, 0)
        if (state.registerSpaceTap(before)) {
            ic.deleteSurroundingText(1, 0)
            ic.commitText(". ", 1)
            updateAutoShift()
            rebuildKeys()
        } else {
            commitChar(" ")
        }
    }

    private fun showImePicker() {
        val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
        imm.showInputMethodPicker()
    }

    private fun openSettingsFromIme() {
        val intent = Intent(this, SettingsActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startActivity(intent)
    }

    private fun onDtedMicTapped() {
        if (isPasswordField) {
            showStatusBar("Câmp de parolă — dictarea vocală este dezactivată.", showInsertActions = false)
            scheduleHideStatusIfIdle()
            return
        }
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            showStatusBar("Deschide D&Ted și acordă permisiunea de microfon.", showInsertActions = false)
            return
        }
        val e = engine ?: return
        if (e.isListening) {
            e.stop()
        } else {
            e.start()
        }
    }

    private fun commitDictatedText(chunk: String) {
        val ic = currentInputConnection
        if (ic == null) {
            Log.w("DtedIME", "commitDictatedText: currentInputConnection is NULL, trying Accessibility fallback")
            val typed = DtedAccessibilityService.instance?.commitText(chunk) == true
            if (!typed) {
                val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("D&Ted", chunk))
                showStatusBar("Copiat (câmp inactiv): $chunk", showInsertActions = false)
                scheduleHideStatusIfIdle()
            }
            return
        }
        val before = ic.getTextBeforeCursor(2, 0)?.toString().orEmpty()
        val needsSpace = before.isNotEmpty() && !before.last().isWhitespace() &&
            !chunk.startsWith("\n") && chunk.first() !in ".,;:!?)"
        val toCommit = (if (needsSpace) " " else "") + chunk
        val ok = ic.commitText(toCommit, 1)
        Log.i("DtedIME", "commitDictatedText ok=$ok len=${toCommit.length}")
        lastCommittedPhrase = toCommit
        updateAutoShift()
        scheduleRebuildKeys()
    }

    private fun scheduleRebuildKeys() {
        rootView?.post { rebuildKeys() }
    }

    private fun commitChar(ch: String) {
        val ic = currentInputConnection ?: return
        ic.commitText(ch, 1)
        if (ch == " " || ch == ".") {
            updateAutoShift()
        } else {
            state.consumeCharacterTyped()
        }
        scheduleRebuildKeys()
    }

    private fun deleteOneChar() {
        val ic = currentInputConnection ?: return
        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) {
            ic.commitText("", 1)
        } else {
            ic.deleteSurroundingText(1, 0)
        }
        updateAutoShift()
    }

    private fun handleEnter() {
        val ic = currentInputConnection ?: return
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
            rebuildKeys()
        }
    }

    private fun copyActiveOrLastText() {
        val ic = currentInputConnection
        val selected = ic?.getSelectedText(0)?.toString().orEmpty()
        val textToCopy = when {
            selected.isNotBlank() -> selected
            pendingReviewText.isNotBlank() -> pendingReviewText
            lastCommittedPhrase.isNotBlank() -> lastCommittedPhrase.trim()
            else -> {
                val before = ic?.getTextBeforeCursor(1000, 0)?.toString().orEmpty()
                val after = ic?.getTextAfterCursor(1000, 0)?.toString().orEmpty()
                (before + after).trim()
            }
        }
        if (textToCopy.isBlank()) {
            showStatusBar("Nimic de copiat.", showInsertActions = false)
            scheduleHideStatusIfIdle()
            return
        }
        val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("D&Ted", textToCopy))
        showStatusBar("Copiat în clipboard (${textToCopy.length} caractere).", showInsertActions = false)
        scheduleHideStatusIfIdle()
    }

    private fun pasteClipboard() {
        val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        val clip = cm.primaryClip
        if (clip == null || clip.itemCount == 0) {
            showStatusBar("Clipboard-ul este gol.", showInsertActions = false)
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
        if (pendingReviewText.isNotEmpty()) {
            pendingReviewText = ""
            hideStatusBar()
            return
        }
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
        val before = currentInputConnection?.getTextBeforeCursor(4, 0)
        state.setAutoShiftForEmptyOrSentenceEnd(before)
    }

    private fun updateCompactModeVisibility() {
        val compact = state.compactVoiceMode && !isPasswordField
        compactVoiceBar?.visibility = if (compact) View.VISIBLE else View.GONE
        fullKeyboardContainer?.visibility = if (compact) View.GONE else View.VISIBLE
    }

    private fun updateEnterLabel(@Suppress("UNUSED_PARAMETER") info: EditorInfo?) {
        // Enter rămâne mereu ↵ normal ca la orice tastatură obișnuită (fără buton „Trimite” special)
        keyEnter?.text = "↵"
        keyEnter?.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
        btnCompactSend?.text = "↵"
    }

    private fun updateLanguageUi() {
        keyLang?.text = state.language.code.uppercase()
        keySpace?.text = state.language.spaceLabel
    }

    private fun updateMicVisual(listening: Boolean, elapsedSec: Int) {
        val timeText = "%d:%02d".format(elapsedSec / 60, elapsedSec % 60)
        keyDtedMic?.let { btn ->
            if (listening) {
                btn.text = "■ $timeText"
                btn.setBackgroundResource(R.drawable.bg_key_danger)
                btn.setTextColor(ContextCompat.getColor(this, R.color.dted_on_danger))
            } else {
                btn.text = if (isPasswordField) "🔒" else "🎤"
                btn.setBackgroundResource(if (isPasswordField) R.drawable.bg_key_action else R.drawable.bg_key_accent)
                btn.setTextColor(
                    ContextCompat.getColor(this, if (isPasswordField) R.color.dted_text else R.color.dted_on_accent),
                )
            }
        }
        btnCompactMic?.let { cbtn ->
            if (listening) {
                cbtn.text = "■ Oprește  $timeText"
                cbtn.setBackgroundResource(R.drawable.bg_key_danger)
                cbtn.setTextColor(ContextCompat.getColor(this, R.color.dted_on_danger))
            } else {
                cbtn.text = "🎤 Dictează local"
                cbtn.setBackgroundResource(R.drawable.bg_key_accent)
                cbtn.setTextColor(ContextCompat.getColor(this, R.color.dted_on_accent))
            }
        }
    }

    private fun showStatusBar(text: String, showInsertActions: Boolean) {
        reviewBar?.visibility = View.VISIBLE
        txtReviewStatus?.text = text
        val vis = if (showInsertActions) View.VISIBLE else View.GONE
        btnReviewInsert?.visibility = vis
        btnReviewClear?.visibility = vis
    }

    private fun hideStatusBar() {
        reviewBar?.visibility = View.GONE
        btnReviewInsert?.visibility = View.GONE
        btnReviewClear?.visibility = View.GONE
    }

    private fun scheduleHideStatusIfIdle() {
        mainHandler.postDelayed({
            if (pendingReviewText.isEmpty() && engine?.isListening != true) {
                hideStatusBar()
            }
        }, 2000L)
    }

    private fun haptic(view: View) {
        if (DtedPrefs.isHapticEnabled(this)) {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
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

        keyMode?.text = if (state.mode == KeyboardState.Mode.LETTERS) "123" else "ABC"

        val showNums = DtedPrefs.isNumberRowEnabled(this) && state.mode == KeyboardState.Mode.LETTERS
        numRow.visibility = if (showNums) View.VISIBLE else View.GONE
        if (showNums) {
            for (d in state.numberRow()) {
                numRow.addView(makeKeyView(d, weight = 1f, isAction = true, textSp = 14f) { commitChar(d) })
            }
        }

        val showDiac = state.shouldShowDiacriticsRow()
        diacRow.visibility = if (showDiac) View.VISIBLE else View.GONE
        if (showDiac) {
            for (ch in state.diacriticsRow()) {
                diacRow.addView(makeKeyView(ch, weight = 1f, isAction = true, textSp = 15f) { commitChar(ch) })
            }
        }

        val rows = state.rows()
        for (ch in rows[0]) {
            r1.addView(makeKeyView(ch, weight = 1f, isAction = false, longPressAlt = state.longPressAlternate(ch)) { commitChar(ch) })
        }
        for (ch in rows[1]) {
            r2.addView(makeKeyView(ch, weight = 1f, isAction = false, longPressAlt = state.longPressAlternate(ch)) { commitChar(ch) })
        }

        if (state.mode == KeyboardState.Mode.LETTERS) {
            val shiftLabel = when (state.shift) {
                KeyboardState.ShiftState.OFF -> "⇧"
                KeyboardState.ShiftState.ONCE -> "⬆"
                KeyboardState.ShiftState.CAPS_LOCK -> "⇪"
            }
            val shiftView = makeKeyView(
                label = shiftLabel,
                weight = 1.45f,
                isAction = true,
                highlighted = state.shift != KeyboardState.ShiftState.OFF,
            ) {
                state.onShiftTap()
                rebuildKeys()
            }
            r3.addView(shiftView)
        }

        for (ch in rows[2]) {
            r3.addView(makeKeyView(ch, weight = 1f, isAction = false, longPressAlt = state.longPressAlternate(ch)) { commitChar(ch) })
        }

        val backspaceView = makeKeyView("⌫", weight = 1.45f, isAction = true, textSp = 17f) {}
        backspaceView.setOnTouchListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    haptic(v)
                    deleteOneChar()
                    mainHandler.removeCallbacks(backspaceRepeater)
                    mainHandler.postDelayed(backspaceRepeater, 380L)
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    mainHandler.removeCallbacks(backspaceRepeater)
                    rebuildKeys()
                    true
                }
                else -> false
            }
        }
        r3.addView(backspaceView)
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
        mainHandler.removeCallbacks(backspaceRepeater)
        engine?.stop()
        super.onDestroy()
    }
}
