// D&TED Whisper-on-HTP via ONNX Runtime C API + Qualcomm QNN Execution Provider.
// Runs Whisper-Large-V3-Turbo (FP16) or Whisper-Small-Quantized (W8A16) EXCLUSIVELY
// on the Qualcomm Hexagon HTP V79 NPU (session.disable_cpu_ep_fallback = 1).
// Adapted from whisper-htp-android (MIT).

#include <android/log.h>
#include <dlfcn.h>
#include <jni.h>
#include <math.h>
#include <stdint.h>
#include <string.h>
#include <time.h>

#include <string>
#include <vector>

#include "onnxruntime_c_api.h"

#define TAG "DtedHtpWhisper"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, TAG, __VA_ARGS__)

namespace {

constexpr int WINDOW = 200;
constexpr int CACHE = 199;
constexpr int HEAD_DIM = 64;
constexpr int MAX_LAYERS = 12;
constexpr int EOT = 50257;
constexpr int LANG_FIRST = 50259;
constexpr int LANG_RO = 50284;
constexpr int LANG_EN = 50259;

struct ModelCfg {
    int layers;
    int kvHeads;
    int melBins;
    bool fp16;
    int vocab;
    int noSpeechId;
    int langCount;
};
constexpr ModelCfg CFG_SMALL = {12, 12, 80, false, 51865, 50362, 99};
constexpr ModelCfg CFG_TURBO = {4, 20, 128, true, 51866, 50363, 100};

constexpr float LOGITS_SCALE = 0.0012925398768857121f;
constexpr uint16_t MASK_ATTEND_U16 = 65535;
constexpr uint16_t MASK_OFF_U16 = 0;
constexpr uint8_t KV_ZP_U8 = 128;

struct Handle {
    void* ortLib = nullptr;
    const OrtApi* api = nullptr;
    OrtEnv* env = nullptr;
    OrtSession* enc = nullptr;
    OrtSession* dec = nullptr;
    OrtMemoryInfo* mem = nullptr;
    ModelCfg cfg = CFG_TURBO;
    OrtValue* cross[2 * MAX_LAYERS] = {};
    std::vector<uint8_t> selfKV[2 * MAX_LAYERS];
    int32_t inputId = 0;
    int32_t positionId = 0;
    uint16_t mask[WINDOW] = {};

    size_t kvElem() const { return cfg.fp16 ? 2 : 1; }
    size_t kvBytes() const { return (size_t)cfg.kvHeads * CACHE * HEAD_DIM * kvElem(); }
    ONNXTensorElementDataType kvType() const {
        return cfg.fp16 ? ONNX_TENSOR_ELEMENT_DATA_TYPE_FLOAT16 : ONNX_TENSOR_ELEMENT_DATA_TYPE_UINT8;
    }
    ONNXTensorElementDataType actType() const {
        return cfg.fp16 ? ONNX_TENSOR_ELEMENT_DATA_TYPE_FLOAT16 : ONNX_TENSOR_ELEMENT_DATA_TYPE_UINT16;
    }
};

uint16_t fp16Bits(float f) {
    __fp16 h = (__fp16)f;
    uint16_t b;
    memcpy(&b, &h, 2);
    return b;
}

float fromFp16(uint16_t b) {
    __fp16 h;
    memcpy(&h, &b, 2);
    return (float)h;
}

bool check(const OrtApi* api, OrtStatus* st, const char* what) {
    if (!st) return true;
    LOGE("%s failed: %s", what, api->GetErrorMessage(st));
    api->ReleaseStatus(st);
    return false;
}

OrtSession* createQnnSession(Handle* h, const char* modelPath, const std::string& libDir) {
    const OrtApi* api = h->api;
    OrtSessionOptions* opts = nullptr;
    if (!check(api, api->CreateSessionOptions(&opts), "CreateSessionOptions")) return nullptr;
    api->SetSessionGraphOptimizationLevel(opts, ORT_DISABLE_ALL);
    // Strict NPU-only execution: fail loudly if QNN HTP V79 cannot run the graph (no silent CPU fallback!)
    api->AddSessionConfigEntry(opts, "session.disable_cpu_ep_fallback", "1");
    std::string backend = libDir + "/libQnnHtp.so";
    const char* keys[] = {"backend_path", "htp_performance_mode"};
    const char* vals[] = {backend.c_str(), "high_performance"};
    if (!check(api, api->SessionOptionsAppendExecutionProvider(opts, "QNN", keys, vals, 2),
               "AppendExecutionProvider(QNN)")) {
        api->ReleaseSessionOptions(opts);
        return nullptr;
    }
    OrtSession* session = nullptr;
    bool ok = check(api, api->CreateSession(h->env, modelPath, opts, &session), modelPath);
    api->ReleaseSessionOptions(opts);
    return ok ? session : nullptr;
}

void resetSelfKV(Handle* h) {
    for (int i = 0; i < 2 * h->cfg.layers; i++) {
        h->selfKV[i].assign(h->kvBytes(), h->cfg.fp16 ? 0 : KV_ZP_U8);
    }
}

void destroy(Handle* h) {
    if (!h) return;
    if (h->api) {
        for (auto*& v : h->cross) {
            if (v) h->api->ReleaseValue(v);
        }
        if (h->mem) h->api->ReleaseMemoryInfo(h->mem);
        if (h->enc) h->api->ReleaseSession(h->enc);
        if (h->dec) h->api->ReleaseSession(h->dec);
        if (h->env) h->api->ReleaseEnv(h->env);
    }
    if (h->ortLib) dlclose(h->ortLib);
    delete h;
}

}  // namespace

extern "C" JNIEXPORT jlong JNICALL
Java_com_dted_android_HtpWhisperBridge_nativeInit(
    JNIEnv* env, jobject, jstring jLibDir, jstring jEncPath, jstring jDecPath, jint variant) {
    const char* c;
    c = env->GetStringUTFChars(jLibDir, nullptr);  std::string libDir = c;  env->ReleaseStringUTFChars(jLibDir, c);
    c = env->GetStringUTFChars(jEncPath, nullptr); std::string encPath = c; env->ReleaseStringUTFChars(jEncPath, c);
    c = env->GetStringUTFChars(jDecPath, nullptr); std::string decPath = c; env->ReleaseStringUTFChars(jDecPath, c);

    auto* h = new Handle();
    h->cfg = (variant == 1) ? CFG_TURBO : CFG_SMALL;
    std::string ortPath = libDir + "/libonnxruntime.so";
    h->ortLib = dlopen(ortPath.c_str(), RTLD_NOW | RTLD_LOCAL);
    if (!h->ortLib) {
        LOGE("dlopen(%s): %s", ortPath.c_str(), dlerror());
        destroy(h);
        return 0;
    }
    auto getApiBase = reinterpret_cast<const OrtApiBase* (*)()>(dlsym(h->ortLib, "OrtGetApiBase"));
    if (!getApiBase) {
        LOGE("dlsym OrtGetApiBase: %s", dlerror());
        destroy(h);
        return 0;
    }
    h->api = getApiBase()->GetApi(20);
    if (!h->api) {
        LOGE("GetApi(20) returned null");
        destroy(h);
        return 0;
    }
    const OrtApi* api = h->api;
    if (!check(api, api->CreateEnv(ORT_LOGGING_LEVEL_WARNING, "DtedHtpWhisper", &h->env), "CreateEnv") ||
        !check(api, api->CreateCpuMemoryInfo(OrtArenaAllocator, OrtMemTypeDefault, &h->mem),
               "CreateCpuMemoryInfo")) {
        destroy(h);
        return 0;
    }

    h->enc = createQnnSession(h, encPath.c_str(), libDir);
    if (!h->enc) { destroy(h); return 0; }
    h->dec = createQnnSession(h, decPath.c_str(), libDir);
    if (!h->dec) { destroy(h); return 0; }
    LOGI("HTP V79 NPU sessions created (variant=%d: %d layers, %d kv-heads, %d mel bins, %s)", variant,
         h->cfg.layers, h->cfg.kvHeads, h->cfg.melBins, h->cfg.fp16 ? "fp16" : "w8a16");

    resetSelfKV(h);
    return reinterpret_cast<jlong>(h);
}

extern "C" JNIEXPORT jintArray JNICALL
Java_com_dted_android_HtpWhisperBridge_nativeTranscribe(
    JNIEnv* env, jobject, jlong jh, jshortArray jMel, jintArray jPrompt, jfloatArray jMetrics) {
    auto* h = reinterpret_cast<Handle*>(jh);
    if (!h) return nullptr;
    const OrtApi* api = h->api;
    const ModelCfg& cfg = h->cfg;
    const int L = cfg.layers;
    const int VOCAB_ARGMAX = EOT;

    jsize melLen = env->GetArrayLength(jMel);
    if (melLen != cfg.melBins * 3000) {
        LOGE("mel length %d != %d", melLen, cfg.melBins * 3000);
        return nullptr;
    }
    std::vector<uint16_t> mel(melLen);
    env->GetShortArrayRegion(jMel, 0, melLen, reinterpret_cast<jshort*>(mel.data()));

    for (auto*& v : h->cross) {
        if (v) api->ReleaseValue(v);
        v = nullptr;
    }

    int64_t melShape[] = {1, cfg.melBins, 3000};
    OrtValue* melVal = nullptr;
    if (!check(api,
               api->CreateTensorWithDataAsOrtValue(h->mem, mel.data(), mel.size() * 2, melShape, 3,
                                                   h->actType(), &melVal),
               "create mel tensor")) {
        return nullptr;
    }

    std::vector<std::string> encOutStore;
    for (int i = 0; i < L; i++) encOutStore.push_back("k_cache_cross_" + std::to_string(i));
    for (int i = 0; i < L; i++) encOutStore.push_back("v_cache_cross_" + std::to_string(i));
    std::vector<const char*> encOut;
    for (auto& s : encOutStore) encOut.push_back(s.c_str());
    const char* encIn[] = {"input_features"};

    struct timespec ts0, ts1;
    clock_gettime(CLOCK_MONOTONIC, &ts0);
    OrtStatus* st = api->Run(h->enc, nullptr, encIn, (const OrtValue* const*)&melVal, 1,
                             encOut.data(), encOut.size(), h->cross);
    clock_gettime(CLOCK_MONOTONIC, &ts1);
    api->ReleaseValue(melVal);
    if (!check(api, st, "encoder Run")) return nullptr;
    double encMs = (ts1.tv_sec - ts0.tv_sec) * 1e3 + (ts1.tv_nsec - ts0.tv_nsec) / 1e6;

    jsize promptLen = env->GetArrayLength(jPrompt);
    std::vector<int32_t> prompt(promptLen);
    env->GetIntArrayRegion(jPrompt, 0, promptLen, prompt.data());

    resetSelfKV(h);
    const uint16_t maskOff = cfg.fp16 ? fp16Bits(-100.0f) : MASK_OFF_U16;
    const uint16_t maskAttend = cfg.fp16 ? fp16Bits(0.0f) : MASK_ATTEND_U16;
    for (auto& m : h->mask) m = maskOff;

    std::vector<std::string> inNameStore;
    inNameStore.push_back("input_ids");
    inNameStore.push_back("attention_mask");
    for (int i = 0; i < L; i++) {
        inNameStore.push_back("k_cache_self_" + std::to_string(i) + "_in");
        inNameStore.push_back("v_cache_self_" + std::to_string(i) + "_in");
    }
    for (int i = 0; i < L; i++) {
        inNameStore.push_back("k_cache_cross_" + std::to_string(i));
        inNameStore.push_back("v_cache_cross_" + std::to_string(i));
    }
    inNameStore.push_back("position_ids");
    std::vector<const char*> inNames;
    for (auto& s : inNameStore) inNames.push_back(s.c_str());

    int64_t idShape[] = {1, 1};
    int64_t maskShape[] = {1, 1, 1, WINDOW};
    int64_t kShape[] = {cfg.kvHeads, 1, HEAD_DIM, CACHE};
    int64_t vShape[] = {cfg.kvHeads, 1, CACHE, HEAD_DIM};
    int64_t posShape[] = {1};

    std::vector<OrtValue*> inVals;
    bool ok = true;
    OrtValue* val = nullptr;
    ok = ok && check(api, api->CreateTensorWithDataAsOrtValue(h->mem, &h->inputId, 4, idShape, 2,
                                                              ONNX_TENSOR_ELEMENT_DATA_TYPE_INT32, &val),
                     "input_ids tensor");
    inVals.push_back(val);
    ok = ok && check(api, api->CreateTensorWithDataAsOrtValue(h->mem, h->mask, WINDOW * 2, maskShape, 4,
                                                              h->actType(), &val),
                     "mask tensor");
    inVals.push_back(val);
    for (int i = 0; i < L && ok; i++) {
        ok = ok && check(api,
                         api->CreateTensorWithDataAsOrtValue(h->mem, h->selfKV[2 * i].data(),
                                                             h->kvBytes(), kShape, 4, h->kvType(), &val),
                         "self k tensor");
        inVals.push_back(val);
        ok = ok && check(api,
                         api->CreateTensorWithDataAsOrtValue(h->mem, h->selfKV[2 * i + 1].data(),
                                                             h->kvBytes(), vShape, 4, h->kvType(), &val),
                         "self v tensor");
        inVals.push_back(val);
    }
    if (ok) {
        for (int i = 0; i < L; i++) {
            inVals.push_back(h->cross[i]);
            inVals.push_back(h->cross[L + i]);
        }
        ok = check(api, api->CreateTensorWithDataAsOrtValue(h->mem, &h->positionId, 4, posShape, 1,
                                                            ONNX_TENSOR_ELEMENT_DATA_TYPE_INT32, &val),
                   "position_ids tensor");
        inVals.push_back(val);
    }

    std::vector<std::string> outNameStore;
    outNameStore.push_back("logits");
    for (int i = 0; i < L; i++) {
        outNameStore.push_back("k_cache_self_" + std::to_string(i) + "_out");
        outNameStore.push_back("v_cache_self_" + std::to_string(i) + "_out");
    }
    std::vector<const char*> outNamesC;
    for (auto& s : outNameStore) outNamesC.push_back(s.c_str());

    std::vector<int32_t> generated;
    double decTotalMs = 0;
    int steps = 0;
    double probSum = 0;
    int probCount = 0;
    float noSpeechProb = 0.0f;
    float roProb = 0.0f;

    if (ok) {
        clock_gettime(CLOCK_MONOTONIC, &ts0);
        for (int step = 0; step < WINDOW - 1; step++) {
            h->inputId = (step < promptLen) ? prompt[step] : generated.back();
            h->positionId = step;
            h->mask[WINDOW - 1 - step] = maskAttend;

            std::vector<OrtValue*> outs(1 + 2 * L, nullptr);
            st = api->Run(h->dec, nullptr, inNames.data(), (const OrtValue* const*)inVals.data(),
                          inVals.size(), outNamesC.data(), outNamesC.size(), outs.data());
            if (!check(api, st, "decoder Run")) { ok = false; break; }
            steps++;

            for (int i = 0; i < 2 * L; i++) {
                void* data = nullptr;
                api->GetTensorMutableData(outs[1 + i], &data);
                memcpy(h->selfKV[i].data(), data, h->kvBytes());
            }

            if (step == 0) {
                void* ldata = nullptr;
                api->GetTensorMutableData(outs[0], &ldata);
                auto* logits = static_cast<uint16_t*>(ldata);
                double denom = 0, lns = 0, langDenom = 0, langRo = 0;
                if (cfg.fp16) {
                    float mx = fromFp16(logits[0]);
                    for (int i = 1; i < cfg.vocab; i++) mx = fmaxf(mx, fromFp16(logits[i]));
                    for (int i = 0; i < cfg.vocab; i++) denom += exp((double)(fromFp16(logits[i]) - mx));
                    lns = exp((double)(fromFp16(logits[cfg.noSpeechId]) - mx));
                    for (int i = LANG_FIRST; i < LANG_FIRST + cfg.langCount; i++) {
                        langDenom += exp((double)(fromFp16(logits[i]) - mx));
                    }
                    langRo = exp((double)(fromFp16(logits[LANG_RO]) - mx));
                } else {
                    uint16_t mx = logits[0];
                    for (int i = 1; i < cfg.vocab; i++) mx = logits[i] > mx ? logits[i] : mx;
                    for (int i = 0; i < cfg.vocab; i++) denom += exp(((int)logits[i] - (int)mx) * LOGITS_SCALE);
                    lns = exp(((int)logits[cfg.noSpeechId] - (int)mx) * LOGITS_SCALE);
                    for (int i = LANG_FIRST; i < LANG_FIRST + cfg.langCount; i++) {
                        langDenom += exp(((int)logits[i] - (int)mx) * LOGITS_SCALE);
                    }
                    langRo = exp(((int)logits[LANG_RO] - (int)mx) * LOGITS_SCALE);
                }
                noSpeechProb = denom > 0 ? (float)(lns / denom) : 0.0f;
                roProb = langDenom > 0 ? (float)(langRo / langDenom) : 0.0f;
            }
            if (step >= promptLen - 1) {
                void* ldata = nullptr;
                api->GetTensorMutableData(outs[0], &ldata);
                int best = 0;
                if (cfg.fp16) {
                    auto* logits = static_cast<uint16_t*>(ldata);
                    float bestV = fromFp16(logits[0]);
                    for (int i = 1; i <= VOCAB_ARGMAX; i++) {
                        float v = fromFp16(logits[i]);
                        if (v > bestV) { bestV = v; best = i; }
                    }
                    double denom = 0;
                    for (int i = 0; i <= VOCAB_ARGMAX; i++) {
                        denom += exp((double)(fromFp16(logits[i]) - bestV));
                    }
                    probSum += 1.0 / denom;
                } else {
                    auto* logits = static_cast<uint16_t*>(ldata);
                    for (int i = 1; i <= VOCAB_ARGMAX; i++) {
                        if (logits[i] > logits[best]) best = i;
                    }
                    double denom = 0;
                    for (int i = 0; i <= VOCAB_ARGMAX; i++) {
                        denom += exp(((int)logits[i] - (int)logits[best]) * LOGITS_SCALE);
                    }
                    probSum += 1.0 / denom;
                }
                probCount++;
                for (auto* o : outs) api->ReleaseValue(o);
                if (best == EOT) break;
                generated.push_back(best);
            } else {
                for (auto* o : outs) api->ReleaseValue(o);
            }
        }
        clock_gettime(CLOCK_MONOTONIC, &ts1);
        decTotalMs = (ts1.tv_sec - ts0.tv_sec) * 1e3 + (ts1.tv_nsec - ts0.tv_nsec) / 1e6;
    }

    for (size_t i = 0; i < inVals.size(); i++) {
        bool isCross = i >= (size_t)(2 + 2 * L) && i < (size_t)(2 + 4 * L);
        if (!isCross && inVals[i]) api->ReleaseValue(inVals[i]);
    }
    if (!ok) return nullptr;

    float avgProb = probCount ? (float)(probSum / probCount) : 0.0f;
    float encMsF = (float)encMs;
    float decMsF = (float)decTotalMs;
    LOGI("NPU HTP V79: enc=%.1f ms | dec=%.1f ms (%d steps, %.1f ms/tok) | avg_p=%.3f no_speech=%.3f p_ro=%.3f",
         encMs, decTotalMs, steps, steps ? decTotalMs / steps : 0.0, avgProb, noSpeechProb, roProb);
    if (jMetrics) {
        jsize mlen = env->GetArrayLength(jMetrics);
        if (mlen >= 1) env->SetFloatArrayRegion(jMetrics, 0, 1, &avgProb);
        if (mlen >= 2) env->SetFloatArrayRegion(jMetrics, 1, 1, &noSpeechProb);
        if (mlen >= 3) env->SetFloatArrayRegion(jMetrics, 2, 1, &encMsF);
        if (mlen >= 4) env->SetFloatArrayRegion(jMetrics, 3, 1, &decMsF);
        if (mlen >= 5) env->SetFloatArrayRegion(jMetrics, 4, 1, &roProb);
    }

    jintArray result = env->NewIntArray(generated.size());
    env->SetIntArrayRegion(result, 0, generated.size(), generated.data());
    return result;
}

extern "C" JNIEXPORT void JNICALL
Java_com_dted_android_HtpWhisperBridge_nativeFree(JNIEnv*, jobject, jlong jh) {
    destroy(reinterpret_cast<Handle*>(jh));
}
