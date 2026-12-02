package com.dted.android

import android.os.Build
import android.os.Bundle
import android.os.Debug
import android.os.PowerManager
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.Executors

/**
 * D&Ted Keyboard Lab — activitate dedicată testării automate (QA) cu toate cele 10 tipuri
 * de câmpuri Android (Text simplu, Multilinie, E-mail, URL, Telefon, Cifre, Parolă, Căutare,
 * Formular Next/Done și Mesaj Send) + benchmark reproductibil ASR pe fișiere WAV 16 kHz.
 */
class KeyboardLabActivity : AppCompatActivity() {

    private val benchExecutor = Executors.newSingleThreadExecutor()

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

        if (intent?.getBooleanExtra("run_asr_benchmark", false) == true) {
            runOnDeviceAsrBenchmark(actionLog)
        }
    }

    private fun runOnDeviceAsrBenchmark(statusView: TextView) {
        val modelsFilter = intent?.getStringExtra("models")?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }
        val providersFilter = intent?.getStringExtra("providers")?.split(",")?.map { it.trim().lowercase() }?.filter { it.isNotEmpty() }
            ?: listOf("cpu", "nnapi")

        statusView.text = "BENCHMARK_RUNNING..."
        benchExecutor.execute {
            val benchDir = getExternalFilesDir("bench") ?: File(filesDir, "bench")
            benchDir.mkdirs()
            val outFile = File(benchDir, "asr_benchmark_results.json")
            val wavFiles = benchDir.listFiles { f -> f.isFile && f.name.endsWith(".wav", ignoreCase = true) }
                ?.sortedBy { it.name }
                .orEmpty()

            val root = JSONObject().apply {
                put("device_model", Build.MODEL)
                put("device_manufacturer", Build.MANUFACTURER)
                put("soc_model", if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Build.SOC_MODEL else Build.HARDWARE)
                put("android_sdk", Build.VERSION.SDK_INT)
                put("runtime", LocalWhisperEngine.SharedRecognizer.RUNTIME_VERSION)
                put("wav_count", wavFiles.size)
            }

            val runsArr = JSONArray()
            val installedModels = OfflineModelManager.ALL_MODELS.filter { spec ->
                OfflineModelManager.isModelReady(filesDir, spec) &&
                    (modelsFilter.isNullOrEmpty() || spec.id in modelsFilter)
            }

            for (spec in installedModels) {
                for (provider in providersFilter) {
                    LocalWhisperEngine.SharedRecognizer.release()
                    System.gc()
                    val memBefore = currentPssMb()
                    val clipResults = JSONArray()
                    var loadMsFirst = 0L
                    var providerInit = provider
                    var didFallback = false
                    var errorMsg: String? = null

                    try {
                        for ((idx, wav) in wavFiles.withIndex()) {
                            val samples = readWavPcm16MonoToFloat(wav)
                            val durSec = samples.size / 16000.0
                            val res = LocalWhisperEngine.SharedRecognizer.decodeFloatSamplesForBenchmark(
                                context = this,
                                samples = samples,
                                modelId = spec.id,
                                provider = provider,
                                language = "ro",
                            )
                            if (idx == 0) {
                                loadMsFirst = res.loadMs
                                providerInit = res.providerInitialized
                                didFallback = res.didFallbackToCpu
                            }
                            val processed = RomanianTextProcessor.processDictatedChunk(res.text)
                            clipResults.put(
                                JSONObject().apply {
                                    put("file", wav.name)
                                    put("duration_sec", durSec)
                                    put("decode_ms", res.decodeMs)
                                    put("rtf", if (durSec > 0.0) (res.decodeMs / 1000.0) / durSec else 0.0)
                                    put("raw_text", res.text)
                                    put("post_text", processed)
                                },
                            )
                        }
                    } catch (e: Exception) {
                        errorMsg = e.message ?: e.javaClass.simpleName
                    }

                    val memAfter = currentPssMb()
                    runsArr.put(
                        JSONObject().apply {
                            put("model_id", spec.id)
                            put("model_kind", spec.kind.name)
                            put("provider_requested", provider)
                            put("provider_initialized", providerInit)
                            put("did_fallback_to_cpu", didFallback)
                            put("load_ms", loadMsFirst)
                            put("pss_mb_before", memBefore)
                            put("pss_mb_after", memAfter)
                            put("thermal_status", currentThermalStatusCode())
                            if (errorMsg != null) put("error", errorMsg)
                            put("clips", clipResults)
                        },
                    )
                }
            }
            LocalWhisperEngine.SharedRecognizer.release()
            root.put("runs", runsArr)
            outFile.writeText(root.toString(2), Charsets.UTF_8)
            runOnUiThread {
                statusView.text = "BENCHMARK_DONE: ${outFile.absolutePath}"
            }
        }
    }

    private fun currentPssMb(): Int {
        val mi = Debug.MemoryInfo()
        Debug.getMemoryInfo(mi)
        return mi.totalPss / 1024
    }

    private fun currentThermalStatusCode(): Int {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return -1
        val pm = getSystemService(POWER_SERVICE) as? PowerManager ?: return -1
        return pm.currentThermalStatus
    }

    private fun readWavPcm16MonoToFloat(file: File): FloatArray {
        val bytes = file.readBytes()
        if (bytes.size <= 44) return FloatArray(0)
        // Căutăm chunk-ul "data" în header-ul RIFF/WAVE
        var offset = 12
        var dataStart = 44
        var dataLen = bytes.size - 44
        while (offset + 8 <= bytes.size) {
            val id = String(bytes, offset, 4, Charsets.US_ASCII)
            val size = ByteBuffer.wrap(bytes, offset + 4, 4).order(ByteOrder.LITTLE_ENDIAN).int
            if (id == "data") {
                dataStart = offset + 8
                dataLen = size.coerceAtMost(bytes.size - dataStart).coerceAtLeast(0)
                break
            }
            offset += 8 + size + (size and 1)
        }
        val count = dataLen / 2
        val bb = ByteBuffer.wrap(bytes, dataStart, count * 2).order(ByteOrder.LITTLE_ENDIAN)
        return FloatArray(count) { bb.short / 32768.0f }
    }
}
