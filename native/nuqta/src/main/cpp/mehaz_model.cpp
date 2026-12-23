// Me'haz model motoru (3.1.0, K81): modelden bağımsız JNI katmanı. Aynı llama.cpp'yi (Nuqta ile ortak) kullanır.
//
// İki iş: metinden vektör (Anlam) ve sohbet şablonuyla metin üretimi (Dil). Modele özgü hiçbir şey burada yazılmaz:
// istem kalıpları tarif dosyasından (Kotlin) gelir; havuzlama, özel belirteçler ve sohbet şablonu GGUF'un kendi bilgisidir.
// Her açılan model ayrı bir tutamaçtır; Kotlin tarafı bir tutamacı aynı anda tek iş parçacığından kullanır ve
// kapandıktan sonra kullanmaz. Yalnız durdur() başka iş parçacığından gelir. Ağ yok.
//
// Uyarlama kaynağı: llama.cpp examples/llama.android ai_chat.cpp (MIT) ve Me'haz 1.25.0 mehaz_llm.cpp.

#include <android/log.h>
#include <jni.h>

#include <algorithm>
#include <atomic>
#include <cstring>
#include <mutex>
#include <string>
#include <vector>

#include "chat.h"
#include "common.h"
#include "ggml-backend.h"
#include "llama.h"
#include "sampling.h"

#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, "MehazModel", __VA_ARGS__)

namespace {

constexpr int DIL_PARTI = 512;
constexpr int BAGLAM_PAYI = 4;
constexpr int ANLAM_SIRA = 4;  // birlikte hesaplanan en çok parça

struct Model {
    llama_model * model = nullptr;
    llama_context * ctx = nullptr;
    std::atomic<bool> dur{false};
    // Anlam
    int boyut = 0;
    int en_cok = 0;
    // Dil
    common_chat_templates_ptr sablon;
    int baglam = 0;
    std::vector<llama_token> bellekte;  // KV'de duran belirteçler, konum 0'dan (ortak baş yeniden işlenmez)
    std::atomic<int> okunan{-1};        // istemin işlenen yüzdesi; -1: istem okunmuyor

    ~Model() {
        sablon.reset();
        if (ctx) llama_free(ctx);
        if (model) llama_model_free(model);
    }
};

Model * tut(jlong t) { return reinterpret_cast<Model *>(t); }

// Açılırken çağrılır (açan iş parçacığında); false dönerse llama.cpp yüklemeyi bırakır.
struct Acilis { JNIEnv * env; jobject nesne; jmethodID yontem; bool birakildi; };

bool acilis_adimi(float oran, void * v) {
    auto * a = static_cast<Acilis *>(v);
    if (a->birakildi) return false;
    const bool devam = a->env->CallBooleanMethod(a->nesne, a->yontem, (jfloat) oran) == JNI_TRUE;
    if (a->env->ExceptionCheck()) { a->env->ExceptionClear(); a->birakildi = true; return false; }
    a->birakildi = !devam;
    return devam;
}

bool durdu(void * m) { return static_cast<Model *>(m)->dur.load(std::memory_order_relaxed); }

void gunluk(enum ggml_log_level seviye, const char * metin, void *) {
    // Yalnız hatalar; soru, cevap ve kitap metni günlüğe yazılmaz.
    if (seviye == GGML_LOG_LEVEL_ERROR) __android_log_write(ANDROID_LOG_ERROR, "MehazModel", metin);
}

std::string dize(JNIEnv * env, jbyteArray a) {
    if (!a) return {};
    const jsize n = env->GetArrayLength(a);
    std::string r((size_t) n, '\0');
    if (n > 0) env->GetByteArrayRegion(a, 0, n, reinterpret_cast<jbyte *>(&r[0]));
    return r;
}

jbyteArray bayt(JNIEnv * env, const std::string & s) {
    jbyteArray a = env->NewByteArray((jsize) s.size());
    if (a && !s.empty()) env->SetByteArrayRegion(a, 0, (jsize) s.size(), reinterpret_cast<const jbyte *>(s.data()));
    return a;
}

std::string meta(const llama_model * m, const std::string & anahtar) {
    char buf[256];
    const int n = llama_model_meta_val_str(m, anahtar.c_str(), buf, sizeof(buf));
    return n < 0 ? std::string() : std::string(buf);
}

void hata_yaz(JNIEnv * env, jintArray jhata, jint kod) {
    if (jhata && env->GetArrayLength(jhata) > 0) env->SetIntArrayRegion(jhata, 0, 1, &kod);
}

// Modelin kendi havuzlaması; GGUF'ta yazmıyorsa çift yönlü modelde ortalama, tek yönlüde son belirteç.
enum llama_pooling_type havuz_sec(const llama_model * m, int istenen) {
    if (istenen > 0) return (enum llama_pooling_type) istenen;
    const std::string mimari = meta(m, "general.architecture");
    const std::string p = meta(m, mimari + ".pooling_type");
    if (!p.empty() && p != "0") return LLAMA_POOLING_TYPE_UNSPECIFIED;
    return meta(m, mimari + ".attention.causal") == "false" ? LLAMA_POOLING_TYPE_MEAN : LLAMA_POOLING_TYPE_LAST;
}

// Sığmayan metin sondan kısalır; modelin eklediği bitiş belirteci (varsa) yerinde kalır.
std::vector<llama_token> belirtecler(const Model * m, const std::string & metin) {
    const llama_vocab * vocab = llama_model_get_vocab(m->model);
    std::vector<llama_token> b = common_tokenize(vocab, metin, /* add_special */ true, /* parse_special */ false);
    if ((int) b.size() > m->en_cok) {
        const std::vector<llama_token> govde = common_tokenize(vocab, metin, false, false);
        const bool sonda = !govde.empty() && b.back() != govde.back();
        const llama_token son = b.back();
        b.resize((size_t) m->en_cok);
        if (sonda) b.back() = son;
    }
    if (b.empty()) b.push_back(llama_vocab_eos(vocab) != LLAMA_TOKEN_NULL ? llama_vocab_eos(vocab) : 0);
    return b;
}

size_t tam_utf8(const std::string & s) {
    size_t i = 0;
    while (i < s.size()) {
        const auto c = (unsigned char) s[i];
        const size_t n = c < 0x80 ? 1 : (c & 0xE0) == 0xC0 ? 2 : (c & 0xF0) == 0xE0 ? 3 : (c & 0xF8) == 0xF0 ? 4 : 1;
        if (i + n > s.size()) break;
        i += n;
    }
    return i;
}

void bellegi_bosalt(Model * m) {
    llama_memory_clear(llama_get_memory(m->ctx), false);
    m->bellekte.clear();
}

// Belirteçleri bellektekinin sonuna işler. 0 tamam · -3 durduruldu · -2 hata
int isle(Model * m, const llama_token * b, size_t n) {
    for (size_t i = 0; i < n; i += DIL_PARTI) {
        if (n > 1) m->okunan.store((int) (i * 100 / n));
        if (m->dur.load()) return -3;
        const auto k = (int32_t) std::min(n - i, (size_t) DIL_PARTI);
        std::vector<llama_token> p(b + i, b + i + k);
        if (llama_decode(m->ctx, llama_batch_get_one(p.data(), k)) != 0) {
            bellegi_bosalt(m);  // yarım kalan işlemden sonra bellek belirsiz
            return m->dur.load() ? -3 : -2;
        }
        m->bellekte.insert(m->bellekte.end(), p.begin(), p.end());
    }
    return 0;
}

}  // namespace

extern "C" {

// Nuqta ile ortak arka uç: yalnız bir kez yüklenir (Kotlin sırayla çağırır).
JNIEXPORT void JNICALL
Java_tr_mehaz_app_motor_ModelYerel_baslat(JNIEnv * env, jobject, jbyteArray jklasor) {
    llama_log_set(gunluk, nullptr);
    if (ggml_backend_reg_count() == 0) ggml_backend_load_all_from_path(dize(env, jklasor).c_str());
    llama_backend_init();
}

// Dönüş: tutamaç, 0 ise hata[0]: 1 dosya açılamadı (bozuk ya da mimari desteklenmiyor) · 2 bellek/bağlam ·
// 3 sohbet şablonu yok (Dil) ya da vektör vermiyor (Anlam) · 4 beklenmeyen ·
// 5 açılırken bırakıldı (acilis false döndü; acilis null olabilir).
// anlam: havuz -1 otomatik, 1 ortalama, 2 cls, 3 son; baglam: bir parçadaki en çok belirteç. Dil: baglam = konuşma penceresi.
// Not: arm64'te etiketli işaretçi negatif long olabilir; hata bu yüzden ayrı kanaldan döner.
JNIEXPORT jlong JNICALL
Java_tr_mehaz_app_motor_ModelYerel_ac(JNIEnv * env, jobject, jbyteArray jyol, jboolean anlam, jint baglam, jint havuz,
                                      jint is_sayisi, jobject jacilis, jintArray jhata) {
    std::unique_ptr<Model> m;
    try {
        m = std::make_unique<Model>();
        llama_model_params mp = llama_model_default_params();
        mp.n_gpu_layers = 0;
        Acilis acilis{env, jacilis, nullptr, false};
        if (jacilis) {
            jclass sinif = env->GetObjectClass(jacilis);
            acilis.yontem = env->GetMethodID(sinif, "ilerledi", "(F)Z");
            env->DeleteLocalRef(sinif);
            if (!acilis.yontem) return 0;  // Java hatası yukarı gider
            mp.progress_callback = acilis_adimi;
            mp.progress_callback_user_data = &acilis;
        }
        m->model = llama_model_load_from_file(dize(env, jyol).c_str(), mp);
        if (!m->model) { hata_yaz(env, jhata, acilis.birakildi ? 5 : 1); return 0; }

        llama_context_params cp = llama_context_default_params();
        cp.n_threads = is_sayisi;
        cp.n_threads_batch = is_sayisi;
        cp.no_perf = true;
        cp.abort_callback = durdu;
        cp.abort_callback_data = m.get();
        const int egitim = llama_model_n_ctx_train(m->model);
        const int pencere = egitim > 0 ? std::min((int) baglam, egitim) : (int) baglam;
        cp.n_ctx = (uint32_t) pencere;
        if (anlam) {
            cp.n_batch = cp.n_ubatch = (uint32_t) pencere;  // parça tek seferde, bütün görülür
            cp.n_seq_max = ANLAM_SIRA;
            cp.kv_unified = true;
            cp.embeddings = true;
            cp.pooling_type = havuz_sec(m->model, havuz);
        } else {
            m->sablon = common_chat_templates_init(m->model, "");
            if (!llama_model_chat_template(m->model, nullptr)) { hata_yaz(env, jhata, 3); return 0; }
            cp.n_batch = cp.n_ubatch = (uint32_t) std::min(DIL_PARTI, pencere);
        }
        m->ctx = llama_init_from_model(m->model, cp);
        if (!m->ctx) { hata_yaz(env, jhata, 2); return 0; }
        if (anlam) {
            const auto p = llama_pooling_type(m->ctx);
            m->boyut = llama_model_n_embd_out(m->model);
            m->en_cok = pencere;
            if (p == LLAMA_POOLING_TYPE_NONE || p == LLAMA_POOLING_TYPE_RANK || m->boyut <= 0 || m->boyut > 4096) {
                hata_yaz(env, jhata, 3);
                return 0;
            }
        } else {
            m->baglam = pencere;
        }
        return reinterpret_cast<jlong>(m.release());
    } catch (const std::exception & e) {
        LOGE("model açılamadı: %s", e.what());
    } catch (...) {
    }
    hata_yaz(env, jhata, 4);
    return 0;
}

JNIEXPORT void JNICALL
Java_tr_mehaz_app_motor_ModelYerel_kapat(JNIEnv *, jobject, jlong t) { delete tut(t); }

JNIEXPORT void JNICALL
Java_tr_mehaz_app_motor_ModelYerel_durdur(JNIEnv *, jobject, jlong t, jboolean dur) { tut(t)->dur.store(dur == JNI_TRUE); }

// İstemin okunan yüzdesi; -1: okunmuyor (başka iş parçacığından sorulabilir).
JNIEXPORT jint JNICALL
Java_tr_mehaz_app_motor_ModelYerel_okunan(JNIEnv *, jobject, jlong t) { return tut(t)->okunan.load(); }

JNIEXPORT jint JNICALL
Java_tr_mehaz_app_motor_ModelYerel_boyut(JNIEnv *, jobject, jlong t) { return tut(t)->boyut; }

// UTF-8, sekmeyle ayrılmış: mimari, ad, açıklama (ör. "gemma3 300M Q8_0")
JNIEXPORT jbyteArray JNICALL
Java_tr_mehaz_app_motor_ModelYerel_kunye(JNIEnv * env, jobject, jlong t) {
    const llama_model * m = tut(t)->model;
    char aciklama[256] = {0};
    llama_model_desc(m, aciklama, sizeof(aciklama));
    std::string alanlar[] = {meta(m, "general.architecture"), meta(m, "general.name"), aciklama};
    std::string s;
    for (auto & a : alanlar) {
        for (auto & c : a) if (c == '\t' || c == '\n' || c == '\r') c = ' ';
        if (&a != alanlar) s += '\t';
        s += a;
    }
    return bayt(env, s);
}

// Metinlerin vektörleri art arda (n × boyut, normalize edilmemiş) · null: hata ya da durduruldu
JNIEXPORT jfloatArray JNICALL
Java_tr_mehaz_app_motor_ModelYerel_vektor(JNIEnv * env, jobject, jlong t, jobjectArray jmetinler) {
    Model * m = tut(t);
    try {
        const jsize n = env->GetArrayLength(jmetinler);
        std::vector<float> sonuc((size_t) n * m->boyut);
        common_batch parti(m->ctx);
        int sira = 0;    // partideki metin sayısı
        jsize ilk = 0;   // partideki ilk metin
        auto calistir = [&]() -> bool {
            if (sira == 0) return true;
            llama_memory_clear(llama_get_memory(m->ctx), true);
            if (llama_process(m->ctx, LLAMA_PROCESS_TYPE_DECODE, parti.get()) != 0) return false;
            for (int s = 0; s < sira; s++) {
                const float * e = llama_get_embeddings_seq(m->ctx, s);
                if (!e) return false;
                std::memcpy(sonuc.data() + (size_t) (ilk + s) * m->boyut, e, sizeof(float) * m->boyut);
            }
            ilk += sira;
            sira = 0;
            parti.clear();
            return true;
        };
        for (jsize i = 0; i < n; i++) {
            auto ja = (jbyteArray) env->GetObjectArrayElement(jmetinler, i);
            const std::vector<llama_token> b = belirtecler(m, dize(env, ja));
            env->DeleteLocalRef(ja);
            // Kısa parçalar tek çalıştırmada birlikte hesaplanır (birbirlerini görmezler).
            if (sira >= ANLAM_SIRA || parti.size() + (int) b.size() > m->en_cok) {
                if (!calistir()) return nullptr;
            }
            for (size_t j = 0; j < b.size(); j++) parti.add(b[j], (llama_pos) j, sira, true);
            sira++;
        }
        if (!calistir()) return nullptr;
        jfloatArray r = env->NewFloatArray((jsize) sonuc.size());
        if (r) env->SetFloatArrayRegion(r, 0, (jsize) sonuc.size(), sonuc.data());
        return r;
    } catch (const std::exception & e) {
        LOGE("vektör: %s", e.what());
    } catch (...) {
    }
    return nullptr;
}

// Sohbet: roller 0 sistem · 1 kullanıcı · 2 model; son mesaj kullanıcınındır. Düşünme kipi kapalı.
// sicaklik 0 ise hep en olası kelime (aynı soruya aynı cevap). Kullanıcı metnindeki özel işaretler komut sayılmaz.
// akis (null olabilir): her tam UTF-8 parçada çağrılır, false dönerse yazma durur (3).
// Dönüş: UTF-8 metin · null: hata, kodu hata[0]'da: 1 sığmadı · 2 işleme · 3 durduruldu · 4 şablon
JNIEXPORT jbyteArray JNICALL
Java_tr_mehaz_app_motor_ModelYerel_yaz(JNIEnv * env, jobject, jlong t, jintArray jroller, jobjectArray jmetinler, jint en_cok,
                                       jfloat sicaklik, jint tohum, jobject akis, jintArray jhata) {
    Model * m = tut(t);
    auto hata = [&](jint kod) -> jbyteArray { hata_yaz(env, jhata, kod); return nullptr; };
    try {
        const jsize n = env->GetArrayLength(jroller);
        std::vector<jint> roller((size_t) n);
        env->GetIntArrayRegion(jroller, 0, n, roller.data());
        common_chat_templates_inputs girdi;
        for (jsize i = 0; i < n; i++) {
            auto a = (jbyteArray) env->GetObjectArrayElement(jmetinler, i);
            common_chat_msg msg;
            msg.role = roller[(size_t) i] == 0 ? "system" : roller[(size_t) i] == 2 ? "assistant" : "user";
            msg.content = dize(env, a);
            env->DeleteLocalRef(a);
            girdi.messages.push_back(msg);
        }
        girdi.add_generation_prompt = true;
        girdi.use_jinja = true;
        girdi.enable_thinking = false;
        const llama_vocab * vocab = llama_model_get_vocab(m->model);
        std::vector<llama_token> b;
        try {
            const common_chat_prompt istem = common_chat_templates_apply(m->sablon.get(), girdi).prompt;
            for (const auto & p : istem.parts) {
                if (p.text.empty()) continue;
                const auto x = common_tokenize(vocab, p.text, /* add_special */ b.empty(), /* parse_special */ !p.is_input);
                b.insert(b.end(), x.begin(), x.end());
            }
        } catch (const std::exception & e) {
            LOGE("şablon: %s", e.what());
            return hata(4);
        }
        if (b.empty()) return hata(4);
        if ((int) b.size() + BAGLAM_PAYI >= m->baglam) return hata(1);

        // Sabit sistem istemi gibi ortak baş yeniden işlenmez.
        size_t ortak = 0;
        while (ortak < m->bellekte.size() && ortak + 1 < b.size() && m->bellekte[ortak] == b[ortak]) ortak++;
        llama_memory_t mem = llama_get_memory(m->ctx);
        if (ortak > 0) {
            const int swa = llama_model_n_swa(m->model);
            const llama_pos en_az = llama_memory_seq_pos_min(mem, 0);
            const bool kayip = en_az < 0 || (swa > 0 && en_az > std::max<llama_pos>(0, (llama_pos) ortak - swa));
            if (kayip || !llama_memory_seq_rm(mem, 0, (llama_pos) ortak, -1)) ortak = 0;
        }
        if (ortak == 0) bellegi_bosalt(m); else m->bellekte.resize(ortak);
        int r = isle(m, b.data() + ortak, b.size() - ortak);
        m->okunan.store(-1);
        if (r != 0) return hata(r == -3 ? 3 : 2);

        common_params_sampling sp;
        sp.temp = sicaklik;
        sp.seed = tohum >= 0 ? (uint32_t) tohum : LLAMA_DEFAULT_SEED;
        common_sampler_ptr ornek(common_sampler_init(m->model, sp));
        if (!ornek) return hata(2);
        jmethodID parca = nullptr;
        if (akis) {
            jclass sinif = env->GetObjectClass(akis);
            parca = env->GetMethodID(sinif, "parca", "([B)Z");
            env->DeleteLocalRef(sinif);
            if (!parca) return nullptr;  // Java hatası yukarı gider
        }
        std::string metin;
        size_t giden = 0;
        for (int i = 0; i < en_cok && (int) m->bellekte.size() + BAGLAM_PAYI < m->baglam; i++) {
            if (m->dur.load()) return hata(3);
            const llama_token x = common_sampler_sample(ornek.get(), m->ctx, -1);
            common_sampler_accept(ornek.get(), x, true);
            if (llama_vocab_is_eog(vocab, x)) break;
            metin += common_token_to_piece(m->ctx, x, /* special */ false);
            const size_t tam = parca ? tam_utf8(metin) : 0;
            if (tam > giden) {
                jbyteArray a = bayt(env, metin.substr(giden, tam - giden));
                if (!a) return nullptr;
                const bool surdur = env->CallBooleanMethod(akis, parca, a) == JNI_TRUE;
                env->DeleteLocalRef(a);
                if (env->ExceptionCheck()) return nullptr;
                giden = tam;
                if (!surdur) return hata(3);
            }
            r = isle(m, &x, 1);
            if (r != 0) return hata(r == -3 ? 3 : 2);
        }
        metin.resize(tam_utf8(metin));
        return bayt(env, metin);
    } catch (const std::exception & e) {
        LOGE("yazma: %s", e.what());
    } catch (...) {
    }
    return hata(2);
}

}  // extern "C"
