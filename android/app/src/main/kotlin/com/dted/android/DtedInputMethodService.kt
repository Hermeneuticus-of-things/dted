package com.dted.android

import android.Manifest
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.inputmethodservice.InputMethodService
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat

/**
 * Tastatură completă Android (InputMethodService) cu motor D&TED 100% LOCAL (Whisper ONNX).
 *
 * - ZERO Google (fără SpeechRecognizer, fără Google Play Services, fără servere).
 * - Aspect curat (inspirat din OpenBoard / Simple Keyboard / SwiftKey) pe paleta caldă Hallmark.
 * - Rând dedicat diacritice românești (ă â î ș ț „ ”).
 * - Bară D&TED: dictare locală (Direct sau Revizuire), Copiază, Lipește, Șterge fraza, schimbare tastatură.
 * - Blochează automat dictarea vocală în câmpuri de parolă / PIN.
 */
class DtedInputMethodService : InputMethodService() {

    private val state = KeyboardState()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var engine: LocalWhisperEngine? = null

    private var rootView: View? = null
    private var keyDtedMic: TextView? = null
    private var keyReviewMode: TextView? = null
    private var reviewBar: View? = null
    private var txtReviewStatus: TextView? = null
    private var btnReviewInsert: TextView? = null
    private var btnReviewClear: TextView? = null
    private var keyMode: TextView? = null
    private var keyEnter: TextView? = null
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
        val prefs = getSharedPreferences("dted_prefs", Context.MODE_PRIVATE)
        state.reviewBeforeInsert = prefs.getBoolean("ime_review_mode", false)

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
                val terms = prefs.getString("terms", "").orEmpty()
                val cleaned = RomanianTextProcessor.processDictatedChunk(raw, terms)
                if (cleaned.isNotEmpty()) {
                    if (state.reviewBeforeInsert) {
                        pendingReviewText = if (pendingReviewText.isEmpty()) cleaned else "$pendingReviewText $cleaned"
                        showStatusBar(pendingReviewText, showInsertActions = true)
                    } else {
                        commitDictatedText(cleaned)
                        hideStatusBar()
                    }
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
                updateMicVisual(active)
            },
        )
    }

    override fun onCreateInputView(): View {
        val view = layoutInflater.inflate(R.layout.view_dted_keyboard, null)
        rootView = view

        keyDtedMic = view.findViewById(R.id.keyDtedMic)
        keyReviewMode = view.findViewById(R.id.keyReviewMode)
        reviewBar = view.findViewById(R.id.reviewBar)
        txtReviewStatus = view.findViewById(R.id.txtReviewStatus)
        btnReviewInsert = view.findViewById(R.id.btnReviewInsert)
        btnReviewClear = view.findViewById(R.id.btnReviewClear)
        keyMode = view.findViewById(R.id.keyMode)
        keyEnter = view.findViewById(R.id.keyEnter)
        rowDiacritics = view.findViewById(R.id.rowDiacritics)
        row1 = view.findViewById(R.id.row1)
        row2 = view.findViewById(R.id.row2)
        row3 = view.findViewById(R.id.row3)

        keyDtedMic?.setOnClickListener { onDtedMicTapped() }

        keyReviewMode?.setOnClickListener {
            state.reviewBeforeInsert = !state.reviewBeforeInsert
            getSharedPreferences("dted_prefs", Context.MODE_PRIVATE)
                .edit()
                .putBoolean("ime_review_mode", state.reviewBeforeInsert)
                .apply()
            updateReviewModeLabel()
        }

        view.findViewById<TextView>(R.id.keyCopy).setOnClickListener { copyActiveOrLastText() }
        view.findViewById<TextView>(R.id.keyPaste).setOnClickListener { pasteClipboard() }
        view.findViewById<TextView>(R.id.keyUndoPhrase).setOnClickListener { undoLastPhrase() }
        view.findViewById<TextView>(R.id.keySwitchIme).setOnClickListener {
            val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
            imm.showInputMethodPicker()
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

        view.findViewById<TextView>(R.id.keyComma).setOnClickListener { commitChar(",") }
        view.findViewById<TextView>(R.id.keyPeriod).setOnClickListener { commitChar(".") }
        view.findViewById<TextView>(R.id.keySpace).setOnClickListener { commitChar(" ") }
        keyEnter?.setOnClickListener { handleEnter() }

        updateReviewModeLabel()
        updateMicVisual(engine?.isListening == true)
        rebuildKeys()
        return view
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        isPasswordField = KeyboardState.isPasswordInputType(info?.inputType ?: 0)
        if (isPasswordField && engine?.isListening == true) {
            engine?.stop()
        }
        updateEnterLabel(info)
        updateAutoShift()
        rebuildKeys()
        updateMicVisual(engine?.isListening == true)
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        mainHandler.removeCallbacks(backspaceRepeater)
        if (engine?.isListening == true) {
            engine?.stop()
        }
        super.onFinishInputView(finishingInput)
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
            showStatusBar("Deschide aplicația D&TED și acordă permisiunea de microfon.", showInsertActions = false)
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
        val ic = currentInputConnection ?: return
        val before = ic.getTextBeforeCursor(2, 0)?.toString().orEmpty()
        val needsSpace = before.isNotEmpty() && !before.last().isWhitespace() &&
            !chunk.startsWith("\n") && chunk.first() !in ".,;:!?)"
        val toCommit = (if (needsSpace) " " else "") + chunk
        ic.commitText(toCommit, 1)
        lastCommittedPhrase = toCommit
        updateAutoShift()
        rebuildKeys()
    }

    private fun commitChar(ch: String) {
        val ic = currentInputConnection ?: return
        ic.commitText(ch, 1)
        if (ch == " " || ch == ".") {
            updateAutoShift()
        } else {
            state.consumeCharacterTyped()
        }
        rebuildKeys()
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
        cm.setPrimaryClip(ClipData.newPlainText("D&TED", textToCopy))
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

    private fun updateEnterLabel(info: EditorInfo?) {
        val action = (info?.imeOptions ?: 0) and EditorInfo.IME_MASK_ACTION
        val label = when (action) {
            EditorInfo.IME_ACTION_SEND -> "Trimite"
            EditorInfo.IME_ACTION_SEARCH -> "Caută"
            EditorInfo.IME_ACTION_GO -> "Mergi"
            EditorInfo.IME_ACTION_NEXT -> "Urm."
            else -> "↵"
        }
        keyEnter?.text = label
        keyEnter?.setTextSize(TypedValue.COMPLEX_UNIT_SP, if (label.length > 1) 12f else 18f)
    }

    private fun updateReviewModeLabel() {
        keyReviewMode?.text = if (state.reviewBeforeInsert) "Revizuire" else "Direct"
    }

    private fun updateMicVisual(listening: Boolean) {
        val btn = keyDtedMic ?: return
        if (listening) {
            btn.text = "■ Oprește"
            btn.setBackgroundResource(R.drawable.bg_key_danger)
            btn.setTextColor(ContextCompat.getColor(this, R.color.dted_on_danger))
        } else {
            btn.text = if (isPasswordField) "🔒 D&TED" else "● D&TED"
            btn.setBackgroundResource(if (isPasswordField) R.drawable.bg_key_action else R.drawable.bg_key_accent)
            btn.setTextColor(
                ContextCompat.getColor(this, if (isPasswordField) R.color.dted_text else R.color.dted_on_accent),
            )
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

    @SuppressLint("ClickableViewAccessibility")
    private fun rebuildKeys() {
        val diacRow = rowDiacritics ?: return
        val r1 = row1 ?: return
        val r2 = row2 ?: return
        val r3 = row3 ?: return

        diacRow.removeAllViews()
        r1.removeAllViews()
        r2.removeAllViews()
        r3.removeAllViews()

        keyMode?.text = if (state.mode == KeyboardState.Mode.LETTERS) "123" else "ABC"

        for (ch in state.diacriticsRow()) {
            diacRow.addView(makeKeyView(ch, weight = 1f, isAction = true, textSp = 15f) { commitChar(ch) })
        }

        val rows = state.rows()
        for (ch in rows[0]) {
            r1.addView(makeKeyView(ch, weight = 1f, isAction = false) { commitChar(ch) })
        }
        for (ch in rows[1]) {
            r2.addView(makeKeyView(ch, weight = 1f, isAction = false) { commitChar(ch) })
        }

        // Row 3: Shift + taste + Backspace cu repetare la apăsare lungă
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
            r3.addView(makeKeyView(ch, weight = 1f, isAction = false) { commitChar(ch) })
        }

        val backspaceView = makeKeyView("⌫", weight = 1.45f, isAction = true, textSp = 17f) {}
        backspaceView.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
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
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                onClick()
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
