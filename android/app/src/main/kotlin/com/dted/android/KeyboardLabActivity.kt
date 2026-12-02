package com.dted.android

import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

/**
 * D&Ted Keyboard Lab — activitate dedicată testării automate (QA) cu toate cele 10 tipuri
 * de câmpuri Android (Text simplu, Multilinie, E-mail, URL, Telefon, Cifre, Parolă, Căutare,
 * Formular Next/Done și Mesaj Send).
 */
class KeyboardLabActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        DtedPrefs.applyTheme(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_keyboard_lab)
        DtedPrefs.applySystemBarsAppearance(this)

        val scroll = findViewById<View>(R.id.labScroll)
        ViewCompat.setOnApplyWindowInsetsListener(scroll) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        val actionLog = findViewById<TextView>(R.id.labActionLog)
        val fields = listOf<EditText>(
            findViewById(R.id.labSimpleText),
            findViewById(R.id.labMultilineText),
            findViewById(R.id.labEmail),
            findViewById(R.id.labUrl),
            findViewById(R.id.labPhone),
            findViewById(R.id.labNumber),
            findViewById(R.id.labPassword),
            findViewById(R.id.labSearch),
            findViewById(R.id.labFormNext),
            findViewById(R.id.labFormDone),
            findViewById(R.id.labMessage),
        )

        for (et in fields) {
            et.setOnEditorActionListener { _, actionId, _ ->
                val name = when (actionId) {
                    EditorInfo.IME_ACTION_SEARCH -> "SEARCH"
                    EditorInfo.IME_ACTION_GO -> "GO"
                    EditorInfo.IME_ACTION_SEND -> "SEND"
                    EditorInfo.IME_ACTION_NEXT -> "NEXT"
                    EditorInfo.IME_ACTION_DONE -> "DONE"
                    else -> "ACTION_$actionId"
                }
                actionLog.text = "Acțiune editor: $name"
                false
            }
        }

        findViewById<Button>(R.id.labClearAll).setOnClickListener {
            for (et in fields) et.setText("")
            actionLog.text = "Acțiune editor: -"
        }
    }
}
