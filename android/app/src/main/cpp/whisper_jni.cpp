#include <jni.h>
#include <string>
#include <vector>
#include "whisper.h"

namespace {

std::string jstringToStd(JNIEnv* env, jstring jstr) {
    if (!jstr) return "";
    const char* chars = env->GetStringUTFChars(jstr, nullptr);
    if (!chars) return "";
    std::string out(chars);
    env->ReleaseStringUTFChars(jstr, chars);
    return out;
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
    cparams.use_gpu = false;
    cparams.flash_attn = true;

    struct whisper_context* ctx = whisper_init_from_file_with_params(path.c_str(), cparams);
    return reinterpret_cast<jlong>(ctx);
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
    wparams.temperature_inc = 0.2f;
    wparams.entropy_thold = 2.4f;
    wparams.logprob_thold = -1.0f;

    if (beamSize > 1) {
        wparams.beam_search.beam_size = beamSize;
        wparams.beam_search.patience = -1.0f;
    }

    if (!lang.empty() && lang != "auto") {
        wparams.language = lang.c_str();
        wparams.detect_language = false;
    } else {
        wparams.language = "ro";
        wparams.detect_language = false;
    }

    if (!prompt.empty()) {
        wparams.initial_prompt = prompt.c_str();
        wparams.no_context = false;
    } else {
        wparams.no_context = true;
    }

    const int rc = whisper_full(ctx, wparams, samples.data(), static_cast<int>(samples.size()));
    if (rc != 0) {
        return env->NewStringUTF("");
    }

    std::string result;
    const int nSegments = whisper_full_n_segments(ctx);
    for (int i = 0; i < nSegments; ++i) {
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
