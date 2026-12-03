#include <jni.h>
#include <android/log.h>
#include <algorithm>
#include <string>
#include <vector>
#include "whisper.h"
#include "ggml-backend.h"

namespace {

constexpr const char* kTag = "DtedWhisperJni";
std::string g_activeBackend = "CPU ARM64 NEON";

std::string jstringToStd(JNIEnv* env, jstring jstr) {
    if (!jstr) return "";
    const char* chars = env->GetStringUTFChars(jstr, nullptr);
    if (!chars) return "";
    std::string out(chars);
    env->ReleaseStringUTFChars(jstr, chars);
    return out;
}

std::string detectGgmlBackends(bool gpuEnabled) {
    std::string npu;
    std::string cpu;
    const size_t n = ggml_backend_dev_count();
    for (size_t i = 0; i < n; ++i) {
        ggml_backend_dev_t dev = ggml_backend_dev_get(i);
        if (!dev) continue;
        const char* name = ggml_backend_dev_name(dev);
        const char* desc = ggml_backend_dev_description(dev);
        const auto type = ggml_backend_dev_type(dev);
        std::string label = name ? name : "unknown";
        if (desc && desc[0] != '\0') {
            label += " (";
            label += desc;
            label += ")";
        }
        if (gpuEnabled && (type == GGML_BACKEND_DEVICE_TYPE_GPU ||
                           type == GGML_BACKEND_DEVICE_TYPE_IGPU ||
                           type == GGML_BACKEND_DEVICE_TYPE_ACCEL)) {
            if (!npu.empty()) npu += ", ";
            npu += label;
        } else if (type == GGML_BACKEND_DEVICE_TYPE_CPU) {
            if (!cpu.empty()) cpu += ", ";
            cpu += label;
        }
    }
    if (!npu.empty()) {
        return "NPU " + npu + " + fallback " + (cpu.empty() ? "CPU ARM64 NEON" : cpu);
    }
    return cpu.empty() ? "CPU ARM64 NEON" : cpu;
}

}  // namespace

extern "C" {

JNIEXPORT jlong JNICALL
Java_com_dted_android_WhisperCppBridge_nativeInit(
    JNIEnv* env,
    jobject /* thiz */,
    jstring jModelPath
) {
    const std::string path = jstringToStd(env, jModelPath);
    if (path.empty()) return 0L;

    struct whisper_context_params cparams = whisper_context_default_params();
    // În whisper.cpp v1.9.6 cu GGML_HEXAGON=ON, use_gpu=true activează backend-ul nativ
    // ggml-hexagon (Qualcomm Hexagon HTP NPU) și face fallback automat pe CPU ARM64 NEON
    // dacă dispozitivul nu are Hexagon HTP sau FastRPC.
    cparams.use_gpu = true;
    cparams.flash_attn = false;

    struct whisper_context* ctx = whisper_init_from_file_with_params(path.c_str(), cparams);
    if (ctx) {
        g_activeBackend = detectGgmlBackends(true);
        __android_log_print(ANDROID_LOG_INFO, kTag, "whisper.cpp v1.9.6 initialized: %s", g_activeBackend.c_str());
        return reinterpret_cast<jlong>(ctx);
    }

    // Fallback explicit pe CPU ARM64 NEON dacă inițializarea NPU/GPU eșuează
    __android_log_print(ANDROID_LOG_WARN, kTag, "Accelerator init failed; falling back to CPU ARM64 NEON");
    cparams.use_gpu = false;
    cparams.flash_attn = false;
    ctx = whisper_init_from_file_with_params(path.c_str(), cparams);
    if (ctx) {
        g_activeBackend = detectGgmlBackends(false);
        __android_log_print(ANDROID_LOG_INFO, kTag, "whisper.cpp v1.9.6 CPU fallback initialized: %s", g_activeBackend.c_str());
    }
    return reinterpret_cast<jlong>(ctx);
}

JNIEXPORT jstring JNICALL
Java_com_dted_android_WhisperCppBridge_nativeGetBackendInfo(
    JNIEnv* env,
    jobject /* thiz */
) {
    return env->NewStringUTF(g_activeBackend.c_str());
}

JNIEXPORT jstring JNICALL
Java_com_dted_android_WhisperCppBridge_nativeTranscribe(
    JNIEnv* env,
    jobject /* thiz */,
    jlong ctxPtr,
    jfloatArray jSamples,
    jstring jLanguage,
    jstring jInitialPrompt,
    jint nThreads,
    jint beamSize
) {
    auto* ctx = reinterpret_cast<struct whisper_context*>(ctxPtr);
    if (!ctx || !jSamples) {
        return env->NewStringUTF("");
    }

    const jsize nSamples = env->GetArrayLength(jSamples);
    if (nSamples <= 0) {
        return env->NewStringUTF("");
    }

    std::vector<float> samples(static_cast<size_t>(nSamples));
    env->GetFloatArrayRegion(jSamples, 0, nSamples, samples.data());

    const std::string lang = jstringToStd(env, jLanguage);
    const std::string prompt = jstringToStd(env, jInitialPrompt);

    const enum whisper_sampling_strategy strategy =
        (beamSize > 1) ? WHISPER_SAMPLING_BEAM_SEARCH : WHISPER_SAMPLING_GREEDY;
    struct whisper_full_params wparams = whisper_full_default_params(strategy);

    wparams.n_threads = (nThreads > 0) ? nThreads : 6;
    wparams.translate = false;
    wparams.no_timestamps = true;
    wparams.single_segment = false;
    wparams.print_special = false;
    wparams.print_progress = false;
    wparams.print_realtime = false;
    wparams.print_timestamps = false;
    wparams.suppress_blank = true;
    wparams.suppress_nst = true;
    wparams.temperature = 0.0f;
    // Fallback controlat la T+0.2 DOAR când entropy_thold/logprob_thold detectează buclă de repetiție
    wparams.temperature_inc = 0.2f;
    wparams.entropy_thold = 2.4f;
    wparams.logprob_thold = -1.0f;
    wparams.no_speech_thold = 0.6f;

    // Context audio dinamic: encoderul procesează doar durata reală + 2s marjă (NU 30s fix!)
    // 50 cadre/sec; rotunjit la multiplu de 64, minim 256, maxim 1500 (30s).
    const float durationSec = static_cast<float>(nSamples) / 16000.0f;
    int targetCtx = static_cast<int>((durationSec + 2.0f) * 50.0f);
    targetCtx = ((targetCtx + 63) / 64) * 64;
    targetCtx = std::clamp(targetCtx, 256, 1500);
    wparams.audio_ctx = (targetCtx < 1400) ? targetCtx : 0;
    // Limită realistă de tokeni per segment: blochează fizic buclele infinite de halucinație
    wparams.max_tokens = std::clamp(static_cast<int>(durationSec * 12.0f) + 24, 32, 224);

    if (beamSize > 1) {
        wparams.beam_search.beam_size = beamSize;
        wparams.beam_search.patience = -1.0f;
    } else {
        wparams.greedy.best_of = 1;
    }

    if (!lang.empty() && lang != "auto") {
        wparams.language = lang.c_str();
        wparams.detect_language = false;
    } else {
        wparams.language = "ro";
        wparams.detect_language = false;
    }

    // condition_on_previous_text = false (previne scurgerea de context și buclele între segmente)
    wparams.no_context = true;
    if (!prompt.empty()) {
        wparams.initial_prompt = prompt.c_str();
    }

    const int rc = whisper_full(ctx, wparams, samples.data(), static_cast<int>(samples.size()));
    if (rc != 0) {
        return env->NewStringUTF("");
    }

    std::string result;
    const int nSegments = whisper_full_n_segments(ctx);
    for (int i = 0; i < nSegments; ++i) {
        // Filtrare explicită pe probabilitatea de non-vorbire calculată de Whisper
        if (whisper_full_get_segment_no_speech_prob(ctx, i) >= 0.65f) {
            continue;
        }
        const char* seg = whisper_full_get_segment_text(ctx, i);
        if (seg) {
            result += seg;
        }
    }
    return env->NewStringUTF(result.c_str());
}

JNIEXPORT void JNICALL
Java_com_dted_android_WhisperCppBridge_nativeFree(
    JNIEnv* /* env */,
    jobject /* thiz */,
    jlong ctxPtr
) {
    auto* ctx = reinterpret_cast<struct whisper_context*>(ctxPtr);
    if (ctx) {
        whisper_free(ctx);
    }
}

}  // extern "C"
