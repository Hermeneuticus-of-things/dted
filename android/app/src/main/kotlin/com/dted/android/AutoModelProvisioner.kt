package com.dted.android

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import java.util.concurrent.CopyOnWriteArraySet
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Provisionare 100% automată pentru modelul vocal implicit D&Ted de pe GitHub
 * (`Hermeneuticus-of-things/dted` → `models-ro-ggml-v2/ggml-whisper-turbo-ro-q5_0.bin`).
 *
 * - Pornește automat la deschiderea aplicației / setărilor / tastaturii dacă modelul lipsește.
 * - Nu cere apăsări repetate pe „Descarcă”; raportează progresul live tuturor ecranelor active.
 * - După descărcare, curăță modelele vechi, activează automat modelul și îl preîncarcă în RAM.
 */
object AutoModelProvisioner {

    private const val TAG = "DtedAutoModel"

    enum class State {
        IDLE,
        DOWNLOADING,
        READY,
        ERROR,
    }

    data class Snapshot(
        val state: State,
        val percent: Int = 0,
        val message: String = "",
    )

    private val mainHandler = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor { r ->
        Thread(r, "dted-auto-model").apply { isDaemon = true }
    }
    private val inFlight = AtomicBoolean(false)
    private val listeners = CopyOnWriteArraySet<(Snapshot) -> Unit>()

    @Volatile
    private var lastSnapshot: Snapshot = Snapshot(State.IDLE)

    fun currentSnapshot(context: Context): Snapshot {
        if (OfflineModelManager.isModelReady(context.filesDir, OfflineModelManager.WHISPER_TURBO_CPP_Q5)) {
            val ready = Snapshot(
                state = State.READY,
                percent = 100,
                message = "✓ Activ acum: ${OfflineModelManager.WHISPER_TURBO_CPP_Q5.label}",
            )
            lastSnapshot = ready
            return ready
        }
        return lastSnapshot
    }

    fun addListener(listener: (Snapshot) -> Unit) {
        listeners.add(listener)
        mainHandler.post { listener(lastSnapshot) }
    }

    fun removeListener(listener: (Snapshot) -> Unit) {
        listeners.remove(listener)
    }

    /**
     * Verifică dacă modelul implicit există; dacă lipsește, pornește automat descărcarea de pe GitHub.
     * Sigur la apeluri multiple din MainActivity, SettingsActivity sau DtedInputMethodService.
     */
    fun ensureDefaultModelAsync(context: Context, forceRetry: Boolean = false) {
        val appCtx = context.applicationContext
        val spec = OfflineModelManager.WHISPER_TURBO_CPP_Q5

        if (OfflineModelManager.isModelReady(appCtx.filesDir, spec)) {
            if (DtedPrefs.getActiveModelId(appCtx) != spec.id) {
                DtedPrefs.setActiveModelId(appCtx, spec.id)
            }
            publish(Snapshot(State.READY, 100, "✓ Activ acum: ${spec.label}"))
            return
        }

        if (!forceRetry && lastSnapshot.state == State.ERROR) {
            // Reîncearcă doar la cerere explicită sau la o nouă deschidere dacă nu suntem deja în eroare recentă
        }

        if (!inFlight.compareAndSet(false, true)) {
            // Descărcare deja în desfășurare — trimitem starea curentă ascultătorilor
            publish(lastSnapshot)
            return
        }

        publish(Snapshot(State.DOWNLOADING, 0, "Pregătesc descărcarea automată ${spec.shortName} de pe GitHub…"))
        worker.execute {
            try {
                Log.i(TAG, "Starting automatic download of ${spec.id} from GitHub")
                ModelDownloader.downloadAndExtract(appCtx.filesDir, spec) { pct, msg ->
                    publish(Snapshot(State.DOWNLOADING, pct, msg))
                }
                DtedPrefs.setActiveModelId(appCtx, spec.id)
                LocalWhisperEngine.SharedRecognizer.release()
                publish(Snapshot(State.READY, 100, "✓ Activ acum: ${spec.label}"))
                Log.i(TAG, "Automatic download complete: ${spec.id}")
            } catch (e: Exception) {
                val errMsg = e.message?.takeIf { it.isNotBlank() } ?: "verifică conexiunea la internet"
                Log.w(TAG, "Automatic download failed: $errMsg")
                publish(Snapshot(State.ERROR, 0, "Descărcare automată oprită: $errMsg"))
            } finally {
                inFlight.set(false)
            }
        }
    }

    private fun publish(snapshot: Snapshot) {
        lastSnapshot = snapshot
        mainHandler.post {
            for (listener in listeners) {
                try {
                    listener(snapshot)
                } catch (_: Exception) {
                }
            }
        }
    }
}
