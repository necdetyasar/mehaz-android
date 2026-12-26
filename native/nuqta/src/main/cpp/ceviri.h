// Telefondaki çeviri modelinin çekirdeği (4.1.2, K103): GGUF'u açar, tek istem için açgözlü metin üretir. Modele özgü bir şey
// yazılmaz; sohbet biçimi GGUF'un kendi şablonudur, istem kalıbı tarif dosyasından (assets/model/telefon.json) gelir. Ağ yok.
// JNI'siz tutulur ki sunucuda da derlenip denenebilsin.
#pragma once

#include <algorithm>
#include <atomic>
#include <mutex>
#include <string>
#include <vector>

#include "ggml-backend.h"
#include "llama.h"

namespace ceviri {

inline llama_model * g_model = nullptr;
inline llama_context * g_ctx = nullptr;
inline std::mutex g_mu;
inline std::atomic<bool> g_dur{false};
inline std::string g_hata;

inline void bosalt() {
    if (g_ctx) { llama_free(g_ctx); g_ctx = nullptr; }
    if (g_model) { llama_model_free(g_model); g_model = nullptr; }
}

inline void kapat() {
    std::lock_guard<std::mutex> lk(g_mu);
    bosalt();
}

// hizli: ağırlıklar işlemciye uygun dizilişte belleğe kopyalanır (daha hızlı, model boyu kadar bellek ister). Değilse dosya
// yerinden okunur; telefon sıkışınca o sayfaları bırakabilir.
inline bool ac(const std::string & yol, int baglam, int is_sayisi, bool hizli, const std::string & arka_uc) {
    std::lock_guard<std::mutex> lk(g_mu);
    if (ggml_backend_reg_count() == 0) {
        if (!arka_uc.empty()) ggml_backend_load_all_from_path(arka_uc.c_str());
        else ggml_backend_load_all();
    }
    llama_backend_init();
    bosalt();
    llama_model_params mp = llama_model_default_params();
    mp.n_gpu_layers = 0;
    mp.use_extra_bufts = hizli;
    g_model = llama_model_load_from_file(yol.c_str(), mp);
    if (!g_model) { g_hata = "Model dosyası açılamadı."; return false; }
    llama_context_params cp = llama_context_default_params();
    cp.n_ctx = (uint32_t) baglam;
    cp.n_batch = cp.n_ubatch = 512;
    cp.n_threads = cp.n_threads_batch = is_sayisi;
    cp.no_perf = true;
    cp.abort_callback = [](void *) -> bool { return g_dur.load(); };
    cp.abort_callback_data = nullptr;
    g_ctx = llama_init_from_model(g_model, cp);
    if (!g_ctx) { g_hata = "Bellek yetmedi."; bosalt(); return false; }
    return true;
}

// Kuyruk aynı parçanın tekrarıysa model döngüye girmiştir.
inline bool dongu(const std::string & s) {
    for (size_t n = 6; n <= 200 && n * 5 <= s.size(); n++) {
        bool ayni = true;
        for (size_t r = 2; r <= 5 && ayni; r++) ayni = s.compare(s.size() - r * n, n, s, s.size() - n, n) == 0;
        if (ayni) return true;
    }
    return false;
}

// false: durduruldu ya da olmadı. Yarım kalan ya da döngüye giren metin sonuç sayılmaz.
inline bool uret(const std::string & istem, int en_cok, std::string & cikti) {
    std::lock_guard<std::mutex> lk(g_mu);
    if (!g_ctx) { g_hata = "Model açık değil."; return false; }
    const llama_vocab * vocab = llama_model_get_vocab(g_model);
    const char * sablon = llama_model_chat_template(g_model, nullptr);
    if (!sablon) { g_hata = "Modelin sohbet şablonu yok."; return false; }
    const llama_chat_message ileti{"user", istem.c_str()};
    std::vector<char> t(istem.size() + 1024);
    const int n = llama_chat_apply_template(sablon, &ileti, 1, true, t.data(), (int) t.size());
    if (n <= 0 || n > (int) t.size()) { g_hata = "Modelin sohbet şablonu tanınmadı."; return false; }
    std::vector<llama_token> b((size_t) n + 16);
    // Şablon başlangıç belirtecini kendisi yazıyorsa ikinci kez eklenmez.
    int k = llama_tokenize(vocab, t.data(), n, b.data(), (int) b.size(), true, true);
    if (k <= 0) { g_hata = "Metin işlenemedi."; return false; }
    if (k > 1 && b[0] == llama_vocab_bos(vocab) && b[1] == b[0]) { b.erase(b.begin()); k--; }
    b.resize((size_t) k);
    const int pencere = (int) llama_n_ctx(g_ctx);
    if (k + 16 > pencere) { g_hata = "Metin çok uzun."; return false; }
    llama_memory_clear(llama_get_memory(g_ctx), true);
    for (int i = 0; i < k; i += 512) {
        if (llama_decode(g_ctx, llama_batch_get_one(b.data() + i, std::min(512, k - i))) != 0) { g_hata = "Durdu."; return false; }
    }
    llama_sampler * s = llama_sampler_chain_init(llama_sampler_chain_default_params());
    llama_sampler_chain_add(s, llama_sampler_init_top_k(20));
    llama_sampler_chain_add(s, llama_sampler_init_penalties(llama_vocab_n_tokens(vocab), 64, 1.05f, 0.0f, 0.0f));
    llama_sampler_chain_add(s, llama_sampler_init_greedy());
    bool tamam = false;
    cikti.clear();
    for (int i = 0; i < en_cok && k + i < pencere; i++) {
        llama_token tok = llama_sampler_sample(s, g_ctx, -1);
        if (llama_vocab_is_eog(vocab, tok)) { tamam = true; break; }
        char parca[256];
        const int m = llama_token_to_piece(vocab, tok, parca, sizeof(parca), 0, false);
        if (m > 0) cikti.append(parca, (size_t) m);
        if (dongu(cikti)) break;
        if (llama_decode(g_ctx, llama_batch_get_one(&tok, 1)) != 0) break;
    }
    llama_sampler_free(s);
    if (!tamam) g_hata = "Durdu.";
    return tamam;
}

}  // namespace ceviri
