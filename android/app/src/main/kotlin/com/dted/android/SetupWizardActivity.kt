package com.dted.android

import android.Manifest
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

/**
 * Wizard simplu în 3 pași (stil Gboard / SwiftKey) care ghidează orice utilizator
 * la prima instalare: (1) Activare tastatură -> (2) Alegere implicită -> (3) Microfon & model offline.
 */
class SetupWizardActivity : AppCompatActivity() {

    private lateinit var stepBadge: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var iconView: TextView
    private lateinit var titleView: TextView
    private lateinit var descView: TextView
    private lateinit var oemHintView: TextView
    private lateinit var modelProgress: ProgressBar
    private lateinit var modelStatus: TextView
    private lateinit var testInput: EditText
    private lateinit var btnPrimary: Button
    private lateinit var btnSecondary: Button
    private lateinit var check1: TextView
    private lateinit var check2: TextView
    private lateinit var check3: TextView

    private val micLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                Toast.makeText(this, "Microfon activat pentru dictare locală!", Toast.LENGTH_SHORT).show()
            }
            refreshWizardState()
        }

    private val modelListener: (AutoModelProvisioner.Snapshot) -> Unit = { snap ->
        refreshWizardState(snap)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        DtedPrefs.applyTheme(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_setup_wizard)
        DtedPrefs.applySystemBarsAppearance(this)

        val scroll = findViewById<View>(R.id.wizardScroll)
        ViewCompat.setOnApplyWindowInsetsListener(scroll) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        stepBadge = findViewById(R.id.wizardStepBadge)
        progressBar = findViewById(R.id.wizardProgressBar)
        iconView = findViewById(R.id.wizardIcon)
        titleView = findViewById(R.id.wizardTitle)
        descView = findViewById(R.id.wizardDescription)
        oemHintView = findViewById(R.id.wizardOemHint)
        modelProgress = findViewById(R.id.wizardModelProgress)
        modelStatus = findViewById(R.id.wizardModelStatus)
        testInput = findViewById(R.id.wizardTestInput)
        btnPrimary = findViewById(R.id.btnWizardPrimary)
        btnSecondary = findViewById(R.id.btnWizardSecondary)
        check1 = findViewById(R.id.wizardCheck1)
        check2 = findViewById(R.id.wizardCheck2)
        check3 = findViewById(R.id.wizardCheck3)

        findViewById<Button>(R.id.btnWizardSkip).setOnClickListener {
            DtedPrefs.prefs(this).edit().putBoolean("wizard_dismissed", true).apply()
            finish()
        }

        AutoModelProvisioner.ensureDefaultModelAsync(this)
        refreshWizardState()
    }

    override fun onResume() {
        super.onResume()
        AutoModelProvisioner.addListener(modelListener)
        AutoModelProvisioner.ensureDefaultModelAsync(this)
        refreshWizardState()
    }

    override fun onPause() {
        AutoModelProvisioner.removeListener(modelListener)
        super.onPause()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) refreshWizardState()
    }

    private fun refreshWizardState(snapshot: AutoModelProvisioner.Snapshot? = null) {
        val st = ImeSetupHelper.inspectStatus(this)
        val oem = ImeSetupHelper.currentOemProfile()
        val snap = snapshot ?: AutoModelProvisioner.currentSnapshot(this)

        check1.text = if (st.imeEnabled) "✓ 1. Tastatură activată în Android" else "○ 1. Activare tastatură în Android"
        check2.text = if (st.imeDefault) "✓ 2. D&Ted este tastatura implicită" else "○ 2. Alegere D&Ted ca tastatură implicită"
        check3.text = when {
            st.micGranted && st.modelReady -> "✓ 3. Microfon și motor vocal offline gata"
            st.micGranted -> "◐ 3. Microfon acordat · model vocal în descărcare (${snap.percent}%)"
            st.modelReady -> "◐ 3. Model vocal gata · lipsește permisiunea microfon"
            else -> "○ 3. Microfon și motor vocal offline"
        }

        when {
            !st.imeEnabled -> {
                stepBadge.text = "Pasul 1 din 3"
                progressBar.progress = 33
                iconView.text = "⌨️"
                titleView.text = "Activează Tastatura D&Ted"
                descView.text = "Deschide setările Android și pornește comutatorul din dreptul «Tastatură D&Ted». Te întorci automat la pasul următor."
                oemHintView.visibility = View.VISIBLE
                oemHintView.text = "${oem.vendorName}: ${oem.keyboardSettingsPath}"
                modelProgress.visibility = View.GONE
                modelStatus.visibility = View.GONE
                testInput.visibility = View.GONE
                btnSecondary.visibility = View.GONE
                btnPrimary.text = "1. Deschide setările și activează"
                btnPrimary.setOnClickListener { ImeSetupHelper.openInputMethodSettings(this) }
            }
            !st.imeDefault -> {
                stepBadge.text = "Pasul 2 din 3"
                progressBar.progress = 66
                iconView.text = "✅"
                titleView.text = "Alege D&Ted ca tastatură implicită"
                descView.text = "Selectează «Tastatură D&Ted» din lista Android ca să fie tastatura ta principală în mesaje, email și notițe."
                oemHintView.visibility = View.GONE
                modelProgress.visibility = View.GONE
                modelStatus.visibility = View.GONE
                testInput.visibility = View.GONE
                btnSecondary.visibility = View.GONE
                btnPrimary.text = "2. Alege D&Ted implicită"
                btnPrimary.setOnClickListener { ImeSetupHelper.openDefaultKeyboardPicker(this) }
            }
            else -> {
                stepBadge.text = "Pasul 3 din 3"
                progressBar.progress = 100
                iconView.text = if (st.micGranted && st.modelReady) "🎉" else "🎤"
                titleView.text = if (st.micGranted && st.modelReady) {
                    "Totul este pregătit!"
                } else {
                    "Pregătim dictarea vocală offline"
                }
                descView.text = if (st.micGranted && st.modelReady) {
                    "Tastatura D&Ted este implicită, iar dictarea în limba română funcționează 100% local, fără internet."
                } else {
                    "Permite accesul la microfon pentru dictare. Motorul vocal românesc se descarcă automat de pe GitHub."
                }
                oemHintView.visibility = View.GONE
                testInput.visibility = View.VISIBLE

                if (!st.modelReady) {
                    modelProgress.visibility = View.VISIBLE
                    modelProgress.progress = snap.percent
                    modelStatus.visibility = View.VISIBLE
                    modelStatus.text = snap.message.ifBlank { "Se descarcă automat modelul vocal…" }
                } else {
                    modelProgress.visibility = View.GONE
                    modelStatus.visibility = View.VISIBLE
                    modelStatus.text = "✓ Motor vocal română gata (100% offline)."
                }

                if (!st.micGranted) {
                    btnPrimary.text = "Permite microfonul"
                    btnPrimary.setOnClickListener { micLauncher.launch(Manifest.permission.RECORD_AUDIO) }
                    btnSecondary.visibility = View.VISIBLE
                    btnSecondary.text = "Continuă fără microfon"
                    btnSecondary.setOnClickListener {
                        DtedPrefs.prefs(this).edit().putBoolean("wizard_dismissed", true).apply()
                        finish()
                    }
                } else {
                    btnSecondary.visibility = View.GONE
                    btnPrimary.text = "Gata — începe să folosești D&Ted"
                    btnPrimary.setOnClickListener {
                        DtedPrefs.prefs(this).edit().putBoolean("wizard_dismissed", true).apply()
                        finish()
                    }
                }
            }
        }
    }
}
