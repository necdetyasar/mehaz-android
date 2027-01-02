// Telefondaki çeviri modelinin çekirdeği (4.1.2, K103): GGUF'u açar, tek istem için açgözlü metin üretir. Modele özgü bir şey
// yazılmaz; sohbet biçimi GGUF'un kendi şablonudur (llama.cpp'nin jinja motoru işler), istem kalıbı tarif dosyasından
// (assets/model/telefon.json) gelir. Ağ yok.
// JNI'siz tutulur ki sunucuda da derlenip denenebilsin.
#pragma once

#include <algorithm>
#include <atomic>
#include <mutex>
#include <stdexcept>
#include <string>
#include <vector>

#include "ggml-backend.h"
#include "jinja/lexer.h"
#include "jinja/parser.h"
#include "jinja/runtime.h"
#include "llama-arch.h"
#include "llama.h"

namespace ceviri {

inline llama_model * g_model = nullptr;
inline llama_context * g_ctx = nullptr;
inline std::mutex g_mu;
inline std::atomic<bool> g_dur{false};
inline std::string g_hata;

// Şablona yerleşmiş istemin parçası; [girdi] kitabın metnidir, içinde özel belirteç aranmaz.
struct Parca { std::string metin; bool girdi; };

// [istem]'i modelin kendi şablonuna yerleştirir. Düşünme kapatılır. Yalnız bölümlü içerik alan şablonlar için ikinci biçim
// denenir. Şablon işlenemezse ya da istemi almadıysa boş döner.
inline std::vector<Parca> yerlestir(const std::string & sablon, const std::string & bos, const std::string & eos, const std::string & istem) {
    for (const bool bolumlu : {false, true}) {
        try {
            jinja::lexer lexer;
            auto belirtecler = lexer.tokenize(sablon);
            jinja::program program = jinja::parse_from_tokens(belirtecler);
            jinja::context baglam(belirtecler.source);
            auto yazi = [](const std::string & s) { return jinja::mk_val<jinja::value_string>(s); };
            auto metin = yazi(istem);
            metin->mark_input();
            auto ileti = jinja::mk_val<jinja::value_object>();
            ileti->insert("role", yazi("user"));
            if (bolumlu) {
                auto bolum = jinja::mk_val<jinja::value_object>();
                bolum->insert("type", yazi("text"));
                bolum->insert("text", metin);
                auto bolumler = jinja::mk_val<jinja::value_array>();
                bolumler->push_back(bolum);
                ileti->insert("content", bolumler);
            } else {
                ileti->insert("content", metin);
            }
            auto iletiler = jinja::mk_val<jinja::value_array>();
            iletiler->push_back(ileti);
            baglam.set_val("messages", iletiler);
            baglam.set_val("add_generation_prompt", jinja::mk_val<jinja::value_bool>(true));
            baglam.set_val("enable_thinking", jinja::mk_val<jinja::value_bool>(false));
            baglam.set_val("bos_token", yazi(bos));
            baglam.set_val("eos_token", yazi(eos));
            jinja::runtime calistir(baglam);
            const auto sonuc = jinja::runtime::gather_string_parts(calistir.execute(program));
            std::vector<Parca> l;
            bool var = false;
            for (auto & p : sonuc->val_str.parts) {
                var = var || (p.is_input && !p.val.empty());
                l.push_back({p.val, p.is_input});
            }
            if (var) return l;
        } catch (const std::exception &) {
            // Öteki biçim denenir.
        }
    }
    return {};
}

// Motorun tanıdığı mimari ve işleyebildiği şablon mu; model inmeden bilinir.
inline bool tanir(const std::string & mimari, const std::string & sablon) {
    return llm_arch_from_string(mimari) != LLM_ARCH_UNKNOWN && !yerlestir(sablon, "", "", "a").empty();
}

inline void hazirla(const std::string & arka_uc) {
    static std::mutex mu;
    std::lock_guard<std::mutex> lk(mu);
    if (ggml_backend_reg_count() == 0) {
        if (!arka_uc.empty()) ggml_backend_load_all_from_path(arka_uc.c_str());
        else ggml_backend_load_all();
    }
    llama_backend_init();
}

inline std::string belirtec(const llama_vocab * v, llama_token t) {
    const char * s = t == LLAMA_TOKEN_NULL ? nullptr : llama_vocab_get_text(v, t);
    return s ? s : "";
}

inline std::vector<Parca> yerlestir(const llama_model * m, const std::string & istem) {
    const llama_vocab * v = llama_model_get_vocab(m);
    const char * sablon = llama_model_chat_template(m, nullptr);
    if (!sablon) return {};
    return yerlestir(sablon, belirtec(v, llama_vocab_bos(v)), belirtec(v, llama_vocab_eos(v)), istem);
}

// Dosyanın başlığı, sözlüğü ve katmanları okunur, ağırlıkları okunmaz: yalnız başı inmiş (boyu tamamlanmış) dosyada da çalışır.
inline bool denetle(const std::string & yol, const std::string & arka_uc) {
    hazirla(arka_uc);
    llama_model_params mp = llama_model_default_params();
    mp.n_gpu_layers = 0;
    mp.no_alloc = true;
    mp.load_mode = LLAMA_LOAD_MODE_NONE;
    llama_model * m = llama_model_load_from_file(yol.c_str(), mp);
    if (!m) return false;
    // Havuzlama türü yazan model anlam dizini ya da sıralama modelidir, metin yazmaz.
    char mimari[64] = "", tur[16] = "";
    llama_model_meta_val_str(m, "general.architecture", mimari, sizeof(mimari));
    const bool dizin = llama_model_meta_val_str(m, (std::string(mimari) + ".pooling_type").c_str(), tur, sizeof(tur)) > 0 && std::string(tur) != "0";
    const bool uygun = !dizin && llama_model_has_decoder(m) && !llama_model_has_encoder(m) && !yerlestir(m, "a").empty();
    llama_model_free(m);
    return uygun;
}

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
    hazirla(arka_uc);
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
    const std::vector<Parca> parcalar = yerlestir(g_model, istem);
    if (parcalar.empty()) { g_hata = "Bu model çeviri için uygun değil."; return false; }
    std::vector<llama_token> b;
    for (const Parca & p : parcalar) {
        const size_t once = b.size();
        b.resize(once + p.metin.size() + 8);
        const int n = llama_tokenize(vocab, p.metin.data(), (int) p.metin.size(), b.data() + once, (int) (b.size() - once), once == 0, !p.girdi);
        if (n < 0) { g_hata = "Metin işlenemedi."; return false; }
        b.resize(once + (size_t) n);
    }
    // Şablon başlangıç belirtecini kendisi yazıyorsa ikinci kez eklenmez.
    if (b.size() > 1 && b[0] == llama_vocab_bos(vocab) && b[1] == b[0]) b.erase(b.begin());
    const int k = (int) b.size();
    if (k == 0) { g_hata = "Metin işlenemedi."; return false; }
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
    // Yine de düşünen modelin düşüncesi çeviri değildir.
    const size_t son = cikti.rfind("</think>");
    if (son != std::string::npos) cikti.erase(0, son + 8);
    else if (cikti.find("<think>") != std::string::npos) tamam = false;
    if (!tamam) g_hata = "Durdu.";
    return tamam;
}

}  // namespace ceviri
