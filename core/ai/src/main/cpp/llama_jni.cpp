#include <jni.h>
#include <android/log.h>
#include "llama.h"

#include <atomic>
#include <cstring>
#include <mutex>
#include <string>
#include <vector>

#define LOG_TAG "DroidForgeLlamaJNI"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace {

struct LlamaSession {
    llama_model * model = nullptr;
    llama_context * ctx = nullptr;
    int32_t n_ctx = 2048;
    int32_t n_threads = 4;
};

std::mutex g_engine_mutex;
std::atomic<bool> g_backend_initialized{false};
std::atomic<bool> g_stop_requested{false};

void ensure_backend_init() {
    bool expected = false;
    if (g_backend_initialized.compare_exchange_strong(expected, true)) {
        llama_backend_init();
        LOGI("llama_backend_init complete");
    }
}

bool is_valid_utf8_trailing(const std::string & buf) {
    if (buf.empty()) return true;
    size_t i = 0;
    while (i < buf.size()) {
        unsigned char c = static_cast<unsigned char>(buf[i]);
        size_t len = 0;
        if ((c & 0x80) == 0) len = 1;
        else if ((c & 0xE0) == 0xC0) len = 2;
        else if ((c & 0xF0) == 0xE0) len = 3;
        else if ((c & 0xF8) == 0xF0) len = 4;
        else return true;
        if (i + len > buf.size()) return false;
        i += len;
    }
    return true;
}

} // namespace

extern "C" {

JNIEXPORT jlong JNICALL
Java_com_droidforge_ai_core_ai_LlamaNativeBridge_nativeLoadModel(
        JNIEnv * env,
        jobject,
        jstring modelPath,
        jint contextLength,
        jint threads,
        jint batchSize) {
    std::lock_guard<std::mutex> lock(g_engine_mutex);
    ensure_backend_init();

    const char * path_cstr = env->GetStringUTFChars(modelPath, nullptr);
    if (!path_cstr) return 0L;
    std::string path(path_cstr);
    env->ReleaseStringUTFChars(modelPath, path_cstr);

    llama_model_params mparams = llama_model_default_params();
    mparams.n_gpu_layers = 0;
    mparams.use_mmap = true;
    mparams.use_mlock = false;

    llama_model * model = llama_load_model_from_file(path.c_str(), mparams);
    if (!model) {
        LOGE("Failed to load GGUF model at %s", path.c_str());
        return 0L;
    }

    llama_context_params cparams = llama_context_default_params();
    cparams.n_ctx = static_cast<uint32_t>(contextLength > 256 ? contextLength : 2048);
    cparams.n_batch = static_cast<uint32_t>(batchSize > 32 ? batchSize : 256);
    cparams.n_threads = static_cast<int32_t>(threads > 0 ? threads : 4);
    cparams.n_threads_batch = cparams.n_threads;

    llama_context * ctx = llama_new_context_with_model(model, cparams);
    if (!ctx) {
        llama_free_model(model);
        return 0L;
    }

    auto * session = new LlamaSession();
    session->model = model;
    session->ctx = ctx;
    session->n_ctx = static_cast<int32_t>(cparams.n_ctx);
    session->n_threads = cparams.n_threads;
    return reinterpret_cast<jlong>(session);
}

JNIEXPORT void JNICALL
Java_com_droidforge_ai_core_ai_LlamaNativeBridge_nativeUnloadModel(
        JNIEnv *,
        jobject,
        jlong handle) {
    g_stop_requested.store(true);
    std::lock_guard<std::mutex> lock(g_engine_mutex);
    if (handle == 0L) return;

    auto * session = reinterpret_cast<LlamaSession *>(handle);
    if (session->ctx) {
        llama_free(session->ctx);
        session->ctx = nullptr;
    }
    if (session->model) {
        llama_free_model(session->model);
        session->model = nullptr;
    }
    delete session;
}

JNIEXPORT void JNICALL
Java_com_droidforge_ai_core_ai_LlamaNativeBridge_nativeStopGeneration(JNIEnv *, jobject) {
    g_stop_requested.store(true);
}

JNIEXPORT jstring JNICALL
Java_com_droidforge_ai_core_ai_LlamaNativeBridge_nativeGetModelDescription(
        JNIEnv * env,
        jobject,
        jlong handle) {
    std::lock_guard<std::mutex> lock(g_engine_mutex);
    if (handle == 0L) return env->NewStringUTF("Unloaded");
    auto * session = reinterpret_cast<LlamaSession *>(handle);
    char desc[256] = {0};
    llama_model_desc(session->model, desc, sizeof(desc));
    return env->NewStringUTF(desc);
}

JNIEXPORT jint JNICALL
Java_com_droidforge_ai_core_ai_LlamaNativeBridge_nativeGenerateStream(
        JNIEnv * env,
        jobject,
        jlong handle,
        jstring prompt,
        jint maxTokens,
        jfloat temperature,
        jfloat topP,
        jint topK,
        jfloat repeatPenalty,
        jobject callback) {
    if (handle == 0L || !prompt || !callback) return -1;

    g_stop_requested.store(false);
    std::lock_guard<std::mutex> lock(g_engine_mutex);

    auto * session = reinterpret_cast<LlamaSession *>(handle);
    if (!session->model || !session->ctx) return -2;

    jclass cbClass = env->GetObjectClass(callback);
    jmethodID onTokenMethod = env->GetMethodID(cbClass, "onToken", "(Ljava/lang/String;)V");
    if (!onTokenMethod) return -3;

    const char * prompt_cstr = env->GetStringUTFChars(prompt, nullptr);
    if (!prompt_cstr) return -4;
    std::string promptStr(prompt_cstr);
    env->ReleaseStringUTFChars(prompt, prompt_cstr);

    llama_kv_cache_clear(session->ctx);

    int32_t max_prompt_tokens = session->n_ctx - 16;
    if (max_prompt_tokens <= 0) return -5;

    std::vector<llama_token> tokens(max_prompt_tokens);
    int32_t n_prompt = llama_tokenize(
            session->model,
            promptStr.c_str(),
            static_cast<int32_t>(promptStr.size()),
            tokens.data(),
            max_prompt_tokens,
            true,
            true);

    if (n_prompt < 0) {
        int32_t needed = -n_prompt;
        std::vector<llama_token> full(needed);
        int32_t actual = llama_tokenize(
                session->model,
                promptStr.c_str(),
                static_cast<int32_t>(promptStr.size()),
                full.data(),
                needed,
                true,
                true);
        if (actual <= 0) return -6;
        int32_t keep = max_prompt_tokens;
        tokens.assign(full.end() - keep, full.end());
        n_prompt = keep;
    } else {
        tokens.resize(n_prompt);
    }

    if (n_prompt == 0) return -7;

    const int32_t n_batch = static_cast<int32_t>(llama_n_batch(session->ctx));
    for (int32_t offset = 0; offset < n_prompt; offset += n_batch) {
        if (g_stop_requested.load()) return 0;
        int32_t chunk = std::min(n_batch, n_prompt - offset);
        llama_batch batch = llama_batch_get_one(tokens.data() + offset, chunk);
        if (llama_decode(session->ctx, batch) != 0) {
            return -8;
        }
    }

    llama_sampler_chain_params sparams = llama_sampler_chain_default_params();
    llama_sampler * smpl = llama_sampler_chain_init(sparams);
    llama_sampler_chain_add(smpl, llama_sampler_init_penalties(
            llama_n_vocab(session->model),
            llama_token_eos(session->model),
            llama_token_nl(session->model),
            64,
            repeatPenalty,
            0.0f,
            0.0f,
            false,
            false));
    llama_sampler_chain_add(smpl, llama_sampler_init_top_k(topK > 0 ? topK : 40));
    llama_sampler_chain_add(smpl, llama_sampler_init_top_p(topP > 0.0f ? topP : 0.9f, 1));
    llama_sampler_chain_add(smpl, llama_sampler_init_temp(temperature >= 0.0f ? temperature : 0.25f));
    llama_sampler_chain_add(smpl, llama_sampler_init_dist(LLAMA_DEFAULT_SEED));

    std::string pendingUtf8;
    int32_t generated = 0;
    int32_t remainingCtx = session->n_ctx - n_prompt - 1;
    int32_t limit = std::min(static_cast<int32_t>(maxTokens), remainingCtx);

    while (generated < limit && !g_stop_requested.load()) {
        const llama_token next_tok = llama_sampler_sample(smpl, session->ctx, -1);
        llama_sampler_accept(smpl, next_tok);

        if (llama_token_is_eog(session->model, next_tok)) {
            break;
        }

        char pieceBuf[256];
        int32_t pieceLen = llama_token_to_piece(
                session->model,
                next_tok,
                pieceBuf,
                sizeof(pieceBuf),
                0,
                false);

        if (pieceLen > 0) {
            pendingUtf8.append(pieceBuf, pieceLen);
            if (is_valid_utf8_trailing(pendingUtf8)) {
                jstring jPiece = env->NewStringUTF(pendingUtf8.c_str());
                if (jPiece) {
                    env->CallVoidMethod(callback, onTokenMethod, jPiece);
                    env->DeleteLocalRef(jPiece);
                }
                pendingUtf8.clear();
            }
        }

        llama_token tokCopy = next_tok;
        llama_batch nextBatch = llama_batch_get_one(&tokCopy, 1);
        if (llama_decode(session->ctx, nextBatch) != 0) {
            break;
        }
        generated++;
    }

    if (!pendingUtf8.empty()) {
        jstring jPiece = env->NewStringUTF(pendingUtf8.c_str());
        if (jPiece) {
            env->CallVoidMethod(callback, onTokenMethod, jPiece);
            env->DeleteLocalRef(jPiece);
        }
    }

    llama_sampler_free(smpl);
    env->DeleteLocalRef(cbClass);
    return generated;
}

} // extern "C"
