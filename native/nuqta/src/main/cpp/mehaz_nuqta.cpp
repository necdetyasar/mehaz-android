// Me'haz Nuqta OCR köprüsü (3.0.0, K76).
//
// Uyarlama kaynağı: nuqta-ocr apps/core/nuqta_core.cpp (Copyright Salah AlHaismawi ve katkıcılar, Apache-2.0,
// https://github.com/SalahAlHaismawi/nuqta-ocr). Değişiklikler: JNI arayüzü, iptal bayrağı, döngü korumasında
// tekrarın kesilmesi, büyük/küçük çekirdek eşlemesinin kaldırılması. llama.cpp MIT lisanslıdır.
//
// Model yalnız görüntüdeki yazıyı okur (tek görüntü + sabit istem, açgözlü çözüm). Sonuç "OCR – kontrol edilmedi"
// sayılır. Ağ yok.

#include <jni.h>
#include <android/log.h>

#include <algorithm>
#include <atomic>
#include <cstring>
#include <mutex>
#include <string>
#include <vector>

#include "ggml-backend.h"
#include "llama.h"
#include "mtmd.h"
#include "mtmd-helper.h"

#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, "MehazNuqta", __VA_ARGS__)

namespace {

llama_model * g_model = nullptr;
mtmd_context * g_mtmd = nullptr;
int g_threads = 4;
std::mutex g_mu;
std::atomic<bool> g_dur{false};
std::string g_hata;
bool g_dongu = false;

constexpr int N_CTX = 8192;
constexpr int N_BATCH = 2048;

std::string take_valid_utf8(std::string & buf) {
    size_t i = 0, ok = 0;
    while (i < buf.size()) {
        unsigned char c = buf[i];
        size_t n = c < 0x80 ? 1 : (c >> 5) == 0x6 ? 2 : (c >> 4) == 0xE ? 3 : (c >> 3) == 0x1E ? 4 : 1;
        if (i + n > buf.size()) break;
        i += n; ok = i;
    }
    std::string out = buf.substr(0, ok);
    buf.erase(0, ok);
    return out;
}

// Kuyruk bir parçanın çok kez tekrarıysa (model döngüye girdi) tekrar boyunu döndürür; yoksa 0.
size_t looping(const std::string & s) {
    for (size_t len = 8; len <= 200 && len * 6 <= s.size(); len++) {
        const size_t reps = len < 20 ? 12 : 6;
        if (len * reps > s.size()) continue;
        const std::string unit = s.substr(s.size() - len);
        bool all = true;
        for (size_t r = 2; r <= reps && all; r++) all = s.compare(s.size() - r * len, len, unit) == 0;
        if (all) return len;
    }
    return 0;
}

std::vector<std::pair<int, int>> strip_cuts(const uint8_t * rgb, int w, int h, int first_px, int rest_px) {
    std::vector<int> ink(h, 0);
    for (int y = 0; y < h; y++) {
        const uint8_t * row = rgb + (size_t) y * w * 3;
        int n = 0;
        for (int x = 0; x < w; x += 2) n += (row[3 * x] + row[3 * x + 1] + row[3 * x + 2]) < 3 * 150;
        ink[y] = n;
    }
    std::vector<int> sorted(ink); std::sort(sorted.begin(), sorted.end());
    const int blank = std::max(1, sorted[h / 20] + w / 400);
    std::vector<std::pair<int, int>> cuts;
    int start = 0;
    while (start < h) {
        int want = cuts.size() == 0 ? first_px : cuts.size() == 1 ? (first_px * 3 + rest_px) / 4 : cuts.size() == 2 ? (first_px + rest_px) / 2 : rest_px;
        if (start + want + rest_px / 3 >= h) { cuts.push_back({start, h}); break; }
        int best = -1, bestd = 1 << 30;
        int lo = start + want * 6 / 10, hi = std::min(h - 1, start + want * 14 / 10);
        for (int y = lo; y <= hi; y++) {
            if (ink[y] > blank) continue;
            int y2 = y; while (y2 + 1 <= hi && ink[y2 + 1] <= blank) y2++;
            int c = (y + y2) / 2, d = std::abs(c - (start + want));
            if (y2 - y >= 2 && d < bestd) { bestd = d; best = c; }
            y = y2;
        }
        if (best < 0) {
            for (int y = hi + 1; y < h; y++) {
                if (ink[y] > blank) continue;
                int y2 = y; while (y2 + 1 < h && ink[y2 + 1] <= blank) y2++;
                if (y2 - y >= 2) { best = (y + y2) / 2; break; }
                y = y2;
            }
            if (best < 0 || h - best < rest_px / 3) best = h;
        }
        cuts.push_back({start, best});
        start = best;
    }
    return cuts;
}

void unload_locked() {
    if (g_mtmd) { mtmd_free(g_mtmd); g_mtmd = nullptr; }
    if (g_model) { llama_model_free(g_model); g_model = nullptr; }
}

bool load(const std::string & model_path, const std::string & mmproj_path, int n_threads, int image_max_tokens,
          const std::string & backend_dir) {
    std::lock_guard<std::mutex> lk(g_mu);
    // Durdurma bayrağı her açılışta sıfırlanır, okumada değil: okuma başlamadan gelen durdurma kaybolmaz (3.0.2).
    g_dur.store(false);
    static bool backends = false;
    if (!backends) {
        // Model motoru (mehaz_model) arka ucu daha önce yüklemişse ikinci kez yüklenmez.
        if (ggml_backend_reg_count() == 0) {
            if (!backend_dir.empty()) ggml_backend_load_all_from_path(backend_dir.c_str());
            else ggml_backend_load_all();
        }
        llama_backend_init();
        backends = true;
    }
    unload_locked();
    g_threads = n_threads;
    llama_model_params mp = llama_model_default_params();
    mp.n_gpu_layers = 0;
    g_model = llama_model_load_from_file(model_path.c_str(), mp);
    if (!g_model) { g_hata = "model dosyası açılamadı"; return false; }
    mtmd_context_params cp = mtmd_context_params_default();
    cp.use_gpu = false;
    cp.n_threads = n_threads;
    cp.print_timings = false;
    cp.warmup = true;
    cp.flash_attn_type = LLAMA_FLASH_ATTN_TYPE_ENABLED;
    if (image_max_tokens > 0) cp.image_max_tokens = image_max_tokens;
    g_mtmd = mtmd_init_from_file(mmproj_path.c_str(), g_model, cp);
    if (!g_mtmd) { g_hata = "görüntü dosyası (mmproj) açılamadı"; llama_model_free(g_model); g_model = nullptr; return false; }
    return true;
}

bool read(const uint8_t * rgb, int w, int h, const std::string & prompt, int max_new_tokens, bool strips, std::string & all) {
    std::lock_guard<std::mutex> lk(g_mu);
    g_dongu = false;
    if (!g_model || !g_mtmd) { g_hata = "model açık değil"; return false; }

    llama_context_params cp = llama_context_default_params();
    cp.n_batch = N_BATCH;
    cp.n_ubatch = 512;
    cp.n_threads = g_threads;
    cp.n_threads_batch = g_threads;
    cp.no_perf = true;
    // Süren hesap da kesilir (belirteçler arasını beklemeden).
    cp.abort_callback = [](void *) -> bool { return g_dur.load(); };
    cp.abort_callback_data = nullptr;
    cp.flash_attn_type = LLAMA_FLASH_ATTN_TYPE_ENABLED;
    const llama_vocab * vocab = llama_model_get_vocab(g_model);
    const std::string text = std::string("<|im_start|>user\n") + mtmd_default_marker() + prompt +
                             "<|im_end|>\n<|im_start|>assistant\n<think>\n\n</think>\n\n";

    std::vector<std::pair<int, int>> cuts;
    if (strips && h > w * 6 / 10) cuts = strip_cuts(rgb, w, h, std::max(140, h / 9), std::max(260, h / 4));
    else cuts.push_back({0, h});
    const size_t N = cuts.size();
    const int n_ctx = N > 1 ? 4096 : N_CTX;
    cp.n_ctx = n_ctx;
    llama_context * ctx = llama_init_from_model(g_model, cp);
    if (!ctx) { g_hata = "bağlam kurulamadı (bellek?)"; return false; }

    llama_sampler * smpl = llama_sampler_chain_init(llama_sampler_chain_default_params());
    llama_sampler_chain_add(smpl, llama_sampler_init_greedy());
    llama_batch batch = llama_batch_init(1, 0, 1);
    bool ok = true;

    auto strip_rgb = [&](size_t si, std::vector<uint8_t> & buf, int & ow) {
        const int y0 = cuts[si].first, sh = std::max(8, cuts[si].second - cuts[si].first);
        const int sh2 = std::min(sh, h - y0);
        int x0 = w, x1 = -1;
        for (int y = y0; y < y0 + sh2; y += 2) {
            const uint8_t * row = rgb + (size_t) y * w * 3;
            for (int x = 0; x < w; x++)
                if (row[3 * x] + row[3 * x + 1] + row[3 * x + 2] < 3 * 150) { x0 = std::min(x0, x); x1 = std::max(x1, x); }
        }
        // Mürekkepsiz şerit (boş satır aralığı) okunmaz: model boş yere metin uydurmasın. (Özgün kodda bu durumda
        // genişlik eksiye düşüyordu.)
        if (x1 < x0) { ow = 0; return 0; }
        const int pad = std::max(24, w / 20);
        x0 = std::max(0, x0 - pad); x1 = std::min(w - 1, x1 + pad);
        if ((x1 - x0 + 1) > w * 9 / 10) { x0 = 0; x1 = w - 1; }
        ow = x1 - x0 + 1;
        buf.assign((size_t) ow * sh * 3, 255);
        for (int y = 0; y < sh2; y++) memcpy(&buf[(size_t) y * ow * 3], rgb + ((size_t) (y0 + y) * w + x0) * 3, (size_t) ow * 3);
        return sh;
    };

    for (size_t si = 0; si < N && ok && !g_dur.load(); si++) {
        std::vector<uint8_t> buf; int ow = 0;
        const int sh = strip_rgb(si, buf, ow);
        if (ow <= 0 || sh <= 0) continue;
        mtmd::bitmap_ptr bmp(mtmd_bitmap_init((uint32_t) ow, (uint32_t) sh, buf.data()));
        mtmd_input_text in{text.c_str(), text.size(), true, true};
        mtmd::input_chunks_ptr chunks(mtmd_input_chunks_init());
        const mtmd_bitmap * bitmaps[] = {bmp.get()};
        if (mtmd_tokenize(g_mtmd, chunks.get(), &in, bitmaps, 1) != 0) { g_hata = "görüntü hazırlanamadı"; ok = false; break; }
        llama_memory_clear(llama_get_memory(ctx), true);
        llama_sampler_reset(smpl);
        llama_pos n_past = 0;
        if (mtmd_helper_eval_chunks(g_mtmd, ctx, chunks.get(), 0, 0, N_BATCH, true, &n_past) != 0) { g_hata = "görüntü okunamadı"; ok = false; break; }
        std::string pending, part;
        for (int i = 0; i < max_new_tokens && n_past < n_ctx - 1; i++) {
            if (g_dur.load()) break;
            llama_token tok = llama_sampler_sample(smpl, ctx, -1);
            if (llama_vocab_is_eog(vocab, tok)) break;
            char piece[256];
            int n = llama_token_to_piece(vocab, tok, piece, sizeof(piece), 0, false);
            if (n > 0) pending.append(piece, n);
            std::string rd = take_valid_utf8(pending);
            if (!rd.empty()) {
                part += rd;
                const size_t len = looping(part);
                if (len > 0) {
                    // Döngü: tekrarlanan parça bir kez kalır, gerisi atılır ve sayfa işaretlenir.
                    while (part.size() >= 2 * len && part.compare(part.size() - 2 * len, len, part, part.size() - len, len) == 0)
                        part.erase(part.size() - len);
                    g_dongu = true;
                    break;
                }
            }
            batch.n_tokens = 1;
            batch.token[0] = tok;
            batch.pos[0] = n_past++;
            batch.n_seq_id[0] = 1;
            batch.seq_id[0][0] = 0;
            batch.logits[0] = 1;
            if (llama_decode(ctx, batch) != 0) { g_hata = "çözüm başarısız"; ok = false; break; }
        }
        if (!all.empty() && !part.empty()) all += "\n";
        all += part;
        LOGI("şerit %zu/%zu: %zu bayt", si + 1, N, part.size());
    }
    llama_batch_free(batch);
    llama_sampler_free(smpl);
    llama_free(ctx);
    return ok;
}

std::string jstr(JNIEnv * env, jstring s) {
    if (!s) return {};
    const char * c = env->GetStringUTFChars(s, nullptr);
    std::string r(c);
    env->ReleaseStringUTFChars(s, c);
    return r;
}

// Geçersiz UTF-8'i (modified UTF-8 değil) Java dizesine güvenle çevirir: bayt dizisi olarak döner.
jbyteArray jbytes(JNIEnv * env, const std::string & s) {
    jbyteArray a = env->NewByteArray((jsize) s.size());
    env->SetByteArrayRegion(a, 0, (jsize) s.size(), reinterpret_cast<const jbyte *>(s.data()));
    return a;
}

}  // namespace

extern "C" {

JNIEXPORT jboolean JNICALL
Java_tr_mehaz_app_nuqta_NuqtaYerel_ac(JNIEnv * env, jobject, jstring model, jstring mmproj, jint threads,
                                      jint imageMaxTokens, jstring backendDir) {
    return load(jstr(env, model), jstr(env, mmproj), threads, imageMaxTokens, jstr(env, backendDir)) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jbyteArray JNICALL
Java_tr_mehaz_app_nuqta_NuqtaYerel_oku(JNIEnv * env, jobject, jbyteArray rgb, jint w, jint h, jstring prompt,
                                       jint maxNewTokens, jboolean strips) {
    const jsize n = env->GetArrayLength(rgb);
    if ((long) n < (long) w * h * 3) { g_hata = "görüntü boyu tutmadı"; return nullptr; }
    std::vector<uint8_t> veri((size_t) n);
    env->GetByteArrayRegion(rgb, 0, n, reinterpret_cast<jbyte *>(veri.data()));
    std::string out;
    if (!read(veri.data(), w, h, jstr(env, prompt), maxNewTokens, strips == JNI_TRUE, out)) return nullptr;
    return jbytes(env, out);
}

JNIEXPORT void JNICALL Java_tr_mehaz_app_nuqta_NuqtaYerel_durdur(JNIEnv *, jobject) { g_dur.store(true); }

JNIEXPORT void JNICALL Java_tr_mehaz_app_nuqta_NuqtaYerel_kapat(JNIEnv *, jobject) {
    std::lock_guard<std::mutex> lk(g_mu);
    unload_locked();
}

JNIEXPORT jboolean JNICALL Java_tr_mehaz_app_nuqta_NuqtaYerel_dongu(JNIEnv *, jobject) { return g_dongu ? JNI_TRUE : JNI_FALSE; }

JNIEXPORT jbyteArray JNICALL Java_tr_mehaz_app_nuqta_NuqtaYerel_sonHata(JNIEnv * env, jobject) { return jbytes(env, g_hata); }

}  // extern "C"
