// Me'haz yerel dil modeli: ince JNI katmanı (Görev 6.1, K19).
// Uyarlama kaynağı: llama.cpp examples/llama.android/lib/src/main/cpp/ai_chat.cpp (MIT).
// Değişenler: her soruda bellek temizlenir; çok turlu sohbette önceki turlar her soruda yeniden işlenir (sığmayan en eski turlar atılır), sohbet şablonu jinja ile ve düşünme kipi kapalı,
// kullanıcı metnindeki özel belirteçler ayrıştırılmaz, iptal (soru işlenirken de), bağlam dolunca durma (kaydırma yok),
// metin UTF-8 bayt olarak döner (değiştirilmiş UTF-8 sorunu olmasın).
// Bütün çağrılar tek bir iş parçacığından yapılır (Kotlin tarafı garanti eder); yalnız iptal() başka iş parçacığından gelir.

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
#include "llama.h"
#include "sampling.h"

#define ETIKET "MehazLlm"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, ETIKET, __VA_ARGS__)
#define LOGW(...) __android_log_print(ANDROID_LOG_WARN, ETIKET, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, ETIKET, __VA_ARGS__)

namespace {

constexpr int BATCH = 512;
constexpr int BAGLAM_PAYI = 4;

llama_model *g_model = nullptr;
llama_context *g_ctx = nullptr;
common_sampler *g_sampler = nullptr;
// Varsayılan tohum: ölçümler ve sıradan cevaplar tekrarlanabilir olsun. "Yeniden yaz" başka tohumla kurar,
// sonraki istek yine bununla kurulur (denetim 1.14.2).
const uint32_t VARSAYILAN_TOHUM = 1234;
uint32_t g_tohum = VARSAYILAN_TOHUM;
common_chat_templates_ptr g_sablon;
common_batch g_batch;
int g_baglam = 0;

std::atomic<bool> g_iptal{false};
llama_pos g_konum = 0;
llama_pos g_son = 0;
std::string g_yarim;  // henüz tamamlanmamış UTF-8 baytları
// Modelin belleğinde (KV) şu an duran belirteçler, konum 0'dan sırayla (1.14.2). Sohbette yeni soru bu dizinin
// ortak başını yeniden işlemez; yalnız farklılaştığı yerden sonrası işlenir.
std::vector<llama_token> g_bellekte;

bool iptal_mi(void *) { return g_iptal.load(std::memory_order_relaxed); }

void gunluk(enum ggml_log_level seviye, const char *metin, void *) {
    // Yalnız uyarı ve hatalar; soru/cevap metni günlüğe yazılmaz.
    if (seviye == GGML_LOG_LEVEL_ERROR) {
        __android_log_write(ANDROID_LOG_ERROR, ETIKET, metin);
    } else if (seviye == GGML_LOG_LEVEL_WARN) {
        __android_log_write(ANDROID_LOG_WARN, ETIKET, metin);
    }
}

std::string jdize(JNIEnv *env, jstring s) {
    if (s == nullptr) return {};
    const char *c = env->GetStringUTFChars(s, nullptr);
    std::string r(c ? c : "");
    if (c) env->ReleaseStringUTFChars(s, c);
    return r;
}

// Kotlin metni gerçek UTF-8 bayt olarak gönderir (GetStringUTFChars "değiştirilmiş UTF-8" verir; emoji bozulur).
std::string jbaytdize(JNIEnv *env, jbyteArray a) {
    if (a == nullptr) return {};
    const jsize n = env->GetArrayLength(a);
    std::string r((size_t) n, '\0');
    if (n > 0) env->GetByteArrayRegion(a, 0, n, reinterpret_cast<jbyte *>(&r[0]));
    return r;
}

// Son üretimin neden bittiği: 0 sürüyor/yok · 1 son belirteç · 2 sınır · 3 iptal · 4 işleme hatası
int g_bitis = 0;

jbyteArray jbayt(JNIEnv *env, const std::string &s) {
    jbyteArray a = env->NewByteArray((jsize) s.size());
    if (a && !s.empty()) env->SetByteArrayRegion(a, 0, (jsize) s.size(), reinterpret_cast<const jbyte *>(s.data()));
    return a;
}

std::string meta(const char *anahtar) {
    char buf[256];
    const int n = llama_model_meta_val_str(g_model, anahtar, buf, sizeof(buf));
    return n < 0 ? std::string() : std::string(buf);
}

// Baştaki tam UTF-8 karakterlerin bayt uzunluğu; sondaki yarım karakter bir sonraki belirteci bekler.
size_t tam_utf8(const std::string &s) {
    size_t i = 0;
    while (i < s.size()) {
        const auto c = (unsigned char) s[i];
        size_t n;
        if (c < 0x80) n = 1;
        else if ((c & 0xE0) == 0xC0) n = 2;
        else if ((c & 0xF0) == 0xE0) n = 3;
        else if ((c & 0xF8) == 0xF0) n = 4;
        else { i += 1; continue; }  // bozuk bayt: atla
        if (i + n > s.size()) break;
        i += n;
    }
    return i;
}

void serbest_birak() {
    if (g_sampler) { common_sampler_free(g_sampler); g_sampler = nullptr; }
    g_sablon.reset();
    g_batch = common_batch();
    if (g_ctx) { llama_free(g_ctx); g_ctx = nullptr; }
    if (g_model) { llama_model_free(g_model); g_model = nullptr; }
    g_konum = 0;
    g_son = 0;
    g_yarim.clear();
    g_bellekte.clear();
}

// Bellek tümüyle boşaltılır (hata, iptal ya da tek soruluk ölçüm).
void bellegi_temizle() {
    if (g_ctx) llama_memory_clear(llama_get_memory(g_ctx), false);
    g_bellekte.clear();
    g_konum = 0;
}

int coz(const std::vector<llama_token> &belirtecler, bool son_logit) {
    for (size_t i = 0; i < belirtecler.size(); i += BATCH) {
        if (g_iptal.load()) return -3;
        const size_t n = std::min(belirtecler.size() - i, (size_t) BATCH);
        g_batch.clear();
        for (size_t j = 0; j < n; j++) {
            const bool cikti = son_logit && (i + j == belirtecler.size() - 1);
            g_batch.add(belirtecler[i + j], g_konum + (llama_pos) j, 0, cikti);
        }
        const int r = llama_process(g_ctx, LLAMA_PROCESS_TYPE_DECODE, g_batch.get());
        if (r != 0) {
            // Yarım kalan işlemden sonra bellekte ne kaldığı belirsiz: bir dahaki soru baştan işlenir.
            const bool iptal = g_iptal.load();
            bellegi_temizle();
            return iptal ? -3 : -2;
        }
        g_bellekte.insert(g_bellekte.end(), belirtecler.begin() + (long) i, belirtecler.begin() + (long) (i + n));
        g_konum += (llama_pos) n;
    }
    return 0;
}

// ───────────── Anlam (gömme) modeli: sohbet modelinden ayrı (1.13.0, K52) ─────────────
// Her açılan model ayrı bir tutamaçtır (Kotlin'de long) ve kendi kilidiyle korunur; sohbet modelinin değişkenlerine
// dokunmaz. Ağırlıklar bellek eşlemeyle (mmap) açılır. Belirteç dizisi ONNX yoluyla aynı kurulur:
// [bos] + metin (özel belirteç ayrıştırılmaz) + [eos].
constexpr int GOMME_BATCH = 1024;  // bir çalıştırmadaki en çok belirteç (bir parça buna sığar)
// Bir çalıştırmada tek parça (1.13.1): paketlemede dikkat bütün partiye (1024²) hesaplanıyordu; tek tek daha hızlı
// (masaüstü ölçümü ~%5–10) ve telefonda 1.13.0'ın test hızı ONNX'in yarısıydı.
constexpr int GOMME_SIRA = 1;

struct Gomme {
    std::mutex kilit;
    llama_model *model = nullptr;
    llama_context *ctx = nullptr;
    common_batch batch;
    int boyut = 0;
    // 1.25.0 (K68): Qwen3-Embedding — tek yönlü (causal) model; son belirtecin vektörü alınır (LAST havuzlama),
    // başta bos yok, sonda <|endoftext|> (model kartındaki düzen). EmbeddingGemma yolu değişmez.
    bool qwen = false;
    llama_token qwen_son = LLAMA_TOKEN_NULL;

    ~Gomme() {
        batch = common_batch();
        if (ctx) llama_free(ctx);
        if (model) llama_model_free(model);
    }

    std::vector<llama_token> belirtecler(const std::string &metin, int en_cok) const {
        const llama_vocab *vocab = llama_model_get_vocab(model);
        std::vector<llama_token> govde = common_tokenize(vocab, metin, /* add_special */ false, /* parse_special */ false);
        const llama_token bas = qwen ? LLAMA_TOKEN_NULL : llama_vocab_bos(vocab);
        const llama_token son = qwen ? qwen_son : llama_vocab_eos(vocab);
        const int ozel = (bas != LLAMA_TOKEN_NULL ? 1 : 0) + (son != LLAMA_TOKEN_NULL ? 1 : 0);
        const int n = std::max(0, std::min((int) govde.size(), en_cok - ozel));
        std::vector<llama_token> r;
        r.reserve(n + ozel);
        if (bas != LLAMA_TOKEN_NULL) r.push_back(bas);
        r.insert(r.end(), govde.begin(), govde.begin() + n);
        if (son != LLAMA_TOKEN_NULL) r.push_back(son);
        return r;
    }

    // Toplanan partiyi çalıştırır; her sıranın vektörünü [cikti]'ya (sıra numarasına göre) yazar. 0: tamam
    int calistir(int sira_sayisi, float *cikti) {
        if (batch.size() == 0) return 0;
        llama_memory_clear(llama_get_memory(ctx), true);  // belleği olan model için (EmbeddingGemma'da yok)
        if (llama_process(ctx, LLAMA_PROCESS_TYPE_DECODE, batch.get()) != 0) return -2;
        for (int s = 0; s < sira_sayisi; s++) {
            const float *e = llama_get_embeddings_seq(ctx, s);
            if (!e) return -2;
            std::memcpy(cikti + (size_t) s * boyut, e, sizeof(float) * boyut);
        }
        return 0;
    }
};

int g_atilan = 0;  // son sohbet sorusunda bağlama sığmadığı için atılan eski mesaj sayısı
int g_yeniden = 0;  // son soruda bellekten yeniden kullanılan (işlenmeyen) belirteç sayısı

// Mesajları şablonla biçimler ve belirteçlere çevirir. Şablon parçaları özel belirteç olarak ayrıştırılır;
// kullanıcı (ve önceki cevap) metni ayrıştırılmaz (metindeki "<|...|>" komut olmaz). Hata: boş vektör.
std::vector<llama_token> istem_belirtecleri(const std::string &sistem, const std::vector<common_chat_msg> &mesajlar, size_t bas) {
    common_chat_templates_inputs girdi;
    if (!sistem.empty()) {
        common_chat_msg m;
        m.role = "system";
        m.content = sistem;
        girdi.messages.push_back(m);
    }
    for (size_t i = bas; i < mesajlar.size(); i++) girdi.messages.push_back(mesajlar[i]);
    girdi.add_generation_prompt = true;
    girdi.use_jinja = true;
    girdi.enable_thinking = false;  // düşünme kipi varsayılan kapalı (MODELLER.md)
    const common_chat_prompt istem = common_chat_templates_apply(g_sablon.get(), girdi).prompt;
    const llama_vocab *vocab = llama_model_get_vocab(g_model);
    std::vector<llama_token> belirtecler;
    bool ilk = true;
    for (const auto &parca : istem.parts) {
        if (parca.text.empty()) continue;
        auto t = common_tokenize(vocab, parca.text, /* add_special */ ilk, /* parse_special */ !parca.is_input());
        belirtecler.insert(belirtecler.end(), t.begin(), t.end());
        ilk = false;
    }
    return belirtecler;
}


// Ortak soru hazırlığı. kirp: sığmazsa eski turları at (cevaba bağlamın en az dörtte biri kalsın).
// onek: modelin cevabının baştan verilen kısmı ("Devam et": yarım kalan cevap); şablondan sonra olduğu gibi eklenir.
// yeniden_kullan: bellekteki önceki işlemle ortak baş yeniden işlenmez (sohbet). false: bellek boşaltılır (ölçüm).
int soru_hazirla(const std::string &sistem, const std::vector<common_chat_msg> &mesajlar, int en_cok, bool kirp,
                 const std::string &onek = "", bool yeniden_kullan = false) {
    if (!g_ctx || !g_sampler) return -5;
    // İptal bayrağı burada sıfırlanmaz: soru başlamadan basılan Durdur kaybolmasın (Kotlin sıfırlar).
    g_bitis = 0;
    g_atilan = 0;
    g_yarim.clear();
    if (!yeniden_kullan) bellegi_temizle();
    common_sampler_reset(g_sampler);
    std::vector<llama_token> onek_b;
    if (!onek.empty()) onek_b = common_tokenize(llama_model_get_vocab(g_model), onek, /* add_special */ false, /* parse_special */ false);

    std::vector<llama_token> belirtecler;
    const int pay = std::min(std::max(1, en_cok), g_baglam / 4);
    size_t bas = 0;
    try {
        while (true) {
            if (g_iptal.load()) return -3;  // uzun geçmişte kırpma sürerken de Durdur tutsun
            belirtecler = istem_belirtecleri(sistem, mesajlar, bas);
            if (belirtecler.empty()) return -4;
            belirtecler.insert(belirtecler.end(), onek_b.begin(), onek_b.end());
            if (!kirp || (int) belirtecler.size() + pay + BAGLAM_PAYI < g_baglam) break;
            // Bir sonraki kullanıcı mesajına kadar at (en eski kullanıcı + model çifti); son soru kalır.
            size_t yeni = bas + 1;
            while (yeni < mesajlar.size() && mesajlar[yeni].role != "user") yeni++;
            if (yeni >= mesajlar.size()) break;
            bas = yeni;
            g_atilan = (int) bas;
        }
    } catch (const std::exception &e) {
        LOGE("şablon hatası: %s", e.what());
        return -4;
    } catch (...) {
        return -4;
    }
    if ((int) belirtecler.size() + BAGLAM_PAYI >= g_baglam) return -1;

    // Ortak baş: bellekte duran belirteçlerle aynı olan ilk kısım yeniden işlenmez (KV önbelleği, 1.14.2).
    size_t ortak = 0;
    if (yeniden_kullan) {
        while (ortak < g_bellekte.size() && ortak < belirtecler.size() && g_bellekte[ortak] == belirtecler[ortak]) ortak++;
        if (ortak >= belirtecler.size()) ortak = belirtecler.size() - 1;  // son belirteç işlenmeli (ilk kelime için)
        llama_memory_t mem = llama_get_memory(g_ctx);
        if (ortak > 0 && !llama_memory_seq_rm(mem, 0, (llama_pos) ortak, -1)) ortak = 0;
        if (ortak > 0) {
            // Kayan pencereli (SWA) modelde pencerenin gerisi bellekten düşmüş olabilir: o zaman baştan işlenir
            // (llama-server ile aynı denetim).
            const int n_swa = llama_model_n_swa(g_model);
            const llama_pos en_az = llama_memory_seq_pos_min(mem, 0);
            if (en_az < 0 || (n_swa > 0 && en_az > std::max<llama_pos>(0, (llama_pos) ortak - n_swa))) ortak = 0;
        }
        if (ortak == 0) {
            bellegi_temizle();
        } else {
            g_bellekte.resize(ortak);
            g_konum = (llama_pos) ortak;
        }
    }
    g_yeniden = (int) ortak;
    const std::vector<llama_token> kalan(belirtecler.begin() + (long) ortak, belirtecler.end());
    const int r = coz(kalan, true);
    if (r != 0) return r;
    g_son = std::min<llama_pos>(g_konum + std::max(1, en_cok), g_baglam - BAGLAM_PAYI);
    return (int) belirtecler.size();
}

Gomme *gomme(jlong t) { return reinterpret_cast<Gomme *>(t); }

}  // namespace

extern "C" {

JNIEXPORT void JNICALL
Java_tr_mehaz_app_llm_YerelMotor_baslat(JNIEnv *env, jobject, jstring jdizin) {
    llama_log_set(gunluk, nullptr);
    const std::string dizin = jdize(env, jdizin);
    // arm64'te işlemciye uygun CPU kütüphanesi bu klasörden seçilir (GGML_BACKEND_DL).
    ggml_backend_load_all_from_path(dizin.c_str());
    llama_backend_init();
    LOGI("arka uç hazır");
}

JNIEXPORT jstring JNICALL
Java_tr_mehaz_app_llm_YerelMotor_sistemBilgisi(JNIEnv *env, jobject) {
    return env->NewStringUTF(llama_print_system_info());
}

// 0: tamam · 1: model açılamadı · 2: bağlam kurulamadı · 3: sohbet şablonu okunamadı · 4: beklenmeyen hata
JNIEXPORT jint JNICALL
Java_tr_mehaz_app_llm_YerelMotor_yukle(JNIEnv *env, jobject, jstring jyol, jint baglam, jint is_parcacigi) {
    serbest_birak();
    g_iptal.store(false);
    const std::string yol = jdize(env, jyol);

    llama_model_params mp = llama_model_default_params();
    try {
        g_model = llama_model_load_from_file(yol.c_str(), mp);
    } catch (...) {
        g_model = nullptr;
    }
    if (!g_model) {
        LOGE("model açılamadı");
        return 1;
    }

    llama_context_params cp = llama_context_default_params();
    const int egitim = llama_model_n_ctx_train(g_model);
    g_baglam = egitim > 0 ? std::min((int) baglam, egitim) : (int) baglam;
    cp.n_ctx = (uint32_t) g_baglam;
    cp.n_batch = BATCH;
    cp.n_ubatch = BATCH;
    cp.n_threads = is_parcacigi;
    cp.n_threads_batch = is_parcacigi;
    cp.abort_callback = iptal_mi;
    cp.abort_callback_data = nullptr;
    try {
        g_ctx = llama_init_from_model(g_model, cp);
    } catch (...) {
        g_ctx = nullptr;
    }
    if (!g_ctx) {
        LOGE("bağlam kurulamadı");
        serbest_birak();
        return 2;
    }
    // Şablon çözümleme ve örnekleyici kurulumu hata fırlatabilir: uygulama çökmesin, açıklamalı dönsün.
    try {
        g_batch = common_batch(g_ctx);
        g_sablon = common_chat_templates_init(g_model, "");
        common_params_sampling sp;
        sp.temp = 0.3f;       // resmî bağlamadaki değer
        sp.seed = VARSAYILAN_TOHUM;  // ölçümler tekrarlanabilir olsun
        g_sampler = common_sampler_init(g_model, sp);
        g_tohum = VARSAYILAN_TOHUM;
    } catch (const std::exception &e) {
        LOGE("şablon/örnekleyici kurulamadı: %s", e.what());
        serbest_birak();
        return 3;
    } catch (...) {
        serbest_birak();
        return 3;
    }
    if (!g_sampler) {
        serbest_birak();
        return 2;
    }
    return 0;
}

// Örnekleyici istenen tohumla kurulu değilse yeniden kurulur. Kurulamazsa eskisi kalır.
static void tohumu_kur(uint32_t tohum) {
    if (!g_model || (g_sampler && g_tohum == tohum)) return;
    try {
        common_params_sampling sp;
        sp.temp = 0.3f;
        sp.seed = tohum;
        common_sampler *yeni = common_sampler_init(g_model, sp);
        if (yeni) {
            if (g_sampler) common_sampler_free(g_sampler);
            g_sampler = yeni;
            g_tohum = tohum;
        }
    } catch (...) {
    }
}

// UTF-8, sekmeyle ayrılmış: açıklama, mimari, ad, bayt, parametre, eğitim bağlamı, kullanılan bağlam, şablon var mı (1/0)
JNIEXPORT jbyteArray JNICALL
Java_tr_mehaz_app_llm_YerelMotor_modelOzeti(JNIEnv *env, jobject) {
    if (!g_model) return jbayt(env, "");
    char aciklama[256];
    llama_model_desc(g_model, aciklama, sizeof(aciklama));
    std::string s;
    s += aciklama; s += '\t';
    s += meta("general.architecture"); s += '\t';
    s += meta("general.name"); s += '\t';
    s += std::to_string(llama_model_size(g_model)); s += '\t';
    s += std::to_string(llama_model_n_params(g_model)); s += '\t';
    s += std::to_string(llama_model_n_ctx_train(g_model)); s += '\t';
    s += std::to_string(g_baglam); s += '\t';
    s += llama_model_chat_template(g_model, nullptr) != nullptr ? "1" : "0";
    for (auto &c : s) if (c == '\n' || c == '\r') c = ' ';
    return jbayt(env, s);
}

// Bir soru: bellek temizlenir, sistem + kullanıcı metni modelin şablonuyla biçimlenir ve işlenir.
// Dönüş: >= 0 sorudaki belirteç sayısı · -1 bağlama sığmadı · -2 işleme hatası · -3 iptal · -4 şablon hatası · -5 model yok
JNIEXPORT jint JNICALL
Java_tr_mehaz_app_llm_YerelMotor_hazirla(JNIEnv *env, jobject, jbyteArray jsistem, jbyteArray jkullanici, jint en_cok) {
    std::vector<common_chat_msg> mesajlar(1);
    mesajlar[0].role = "user";
    mesajlar[0].content = jbaytdize(env, jkullanici);
    tohumu_kur(VARSAYILAN_TOHUM);
    return soru_hazirla(jbaytdize(env, jsistem), mesajlar, en_cok, false);
}

// Çok turlu sohbet (Görev 6.5): roller[i] 0 kullanıcı · 1 model; son mesaj kullanıcınındır. Önceki turlar şablonla
// birlikte modele verilir. Bağlama sığmazsa en eski tur çiftleri (kullanıcı + model) atılır; son soru hiç atılmaz.
// Kaç mesaj atıldığı atilanMesaj() ile okunur. Dönüş kodları hazirla() ile aynı.
JNIEXPORT jint JNICALL
Java_tr_mehaz_app_llm_YerelMotor_hazirlaSohbet(JNIEnv *env, jobject, jbyteArray jsistem, jintArray jroller, jobjectArray jmetinler, jint en_cok,
                                               jbyteArray jonek, jint tohum) {
    if (jroller == nullptr || jmetinler == nullptr) return -4;
    const jsize n = env->GetArrayLength(jroller);
    if (n <= 0 || n != env->GetArrayLength(jmetinler)) return -4;
    std::vector<jint> roller((size_t) n);
    env->GetIntArrayRegion(jroller, 0, n, roller.data());
    std::vector<common_chat_msg> mesajlar((size_t) n);
    for (jsize i = 0; i < n; i++) {
        auto a = (jbyteArray) env->GetObjectArrayElement(jmetinler, i);
        mesajlar[(size_t) i].role = roller[(size_t) i] == 1 ? "assistant" : "user";
        mesajlar[(size_t) i].content = jbaytdize(env, a);
        if (a) env->DeleteLocalRef(a);
    }
    if (mesajlar.back().role != "user") return -4;
    // tohum >= 0: örnekleyici bu tohumla kurulur ("Yeniden yaz" başka bir cevap versin); < 0 ise varsayılan tohum.
    tohumu_kur(tohum >= 0 ? (uint32_t) tohum : VARSAYILAN_TOHUM);
    const std::string onek = jonek ? jbaytdize(env, jonek) : std::string();
    return soru_hazirla(jbaytdize(env, jsistem), mesajlar, en_cok, true, onek, true);
}

JNIEXPORT jint JNICALL
Java_tr_mehaz_app_llm_YerelMotor_yenidenKullanilan(JNIEnv *, jobject) {
    return g_yeniden;
}

JNIEXPORT jint JNICALL
Java_tr_mehaz_app_llm_YerelMotor_atilanMesaj(JNIEnv *, jobject) {
    return g_atilan;
}

// Sonraki parça: UTF-8 bayt (boş olabilir: karakter yarım) · null: bitti (son belirteç, sınır, bağlam, iptal ya da hata)
JNIEXPORT jbyteArray JNICALL
Java_tr_mehaz_app_llm_YerelMotor_sonraki(JNIEnv *env, jobject) {
    if (!g_ctx || !g_sampler) { g_bitis = 4; return nullptr; }
    if (g_iptal.load()) { g_bitis = 3; return nullptr; }
    if (g_konum >= g_son) { g_bitis = 2; return nullptr; }
    try {
        const llama_token t = common_sampler_sample(g_sampler, g_ctx, -1);
        common_sampler_accept(g_sampler, t, true);
        if (llama_vocab_is_eog(llama_model_get_vocab(g_model), t)) { g_bitis = 1; return nullptr; }

        g_batch.clear();
        g_batch.add(t, g_konum, 0, true);
        if (llama_process(g_ctx, LLAMA_PROCESS_TYPE_DECODE, g_batch.get()) != 0) {
            g_bitis = g_iptal.load() ? 3 : 4;
            bellegi_temizle();
            return nullptr;
        }
        g_bellekte.push_back(t);
        g_konum++;

        g_yarim += common_token_to_piece(g_ctx, t, /* special */ false);
        const size_t n = tam_utf8(g_yarim);
        const std::string hazir = g_yarim.substr(0, n);
        g_yarim.erase(0, n);
        return jbayt(env, hazir);
    } catch (...) {
        g_bitis = 4;
        return nullptr;
    }
}

// Son üretimin bitiş nedeni (yukarıdaki g_bitis kodları).
JNIEXPORT jint JNICALL
Java_tr_mehaz_app_llm_YerelMotor_bitisNedeni(JNIEnv *, jobject) {
    return g_bitis;
}

// Kotlin, yeni soruya başlamadan iptal bayrağını sıfırlar.
JNIEXPORT void JNICALL
Java_tr_mehaz_app_llm_YerelMotor_iptaliSifirla(JNIEnv *, jobject) {
    g_iptal.store(false);
}

// Başka iş parçacığından: soru işlenirken ve üretimde durdurur.
JNIEXPORT void JNICALL
Java_tr_mehaz_app_llm_YerelMotor_iptal(JNIEnv *, jobject) {
    g_iptal.store(true);
}

JNIEXPORT void JNICALL
Java_tr_mehaz_app_llm_YerelMotor_bosalt(JNIEnv *, jobject) {
    serbest_birak();
}


// ───────────── Anlam modeli JNI ─────────────

// Dönüş: tutamaç (0 değilse) · 0: hata, kodu hata[0]'da: 1 model açılamadı · 2 bağlam kurulamadı ·
// 3 gömme modeli değil (havuzlama yok) · 4 beklenmeyen hata.
// Not: arm64 Android'de yığın işaretçilerinin üst baytı etiketlidir (0xB4…): tutamaç long olarak negatif olabilir;
// bu yüzden hata kodu tutamaçla aynı kanaldan dönmez.
JNIEXPORT jlong JNICALL
Java_tr_mehaz_app_llm_YerelMotor_gommeAc(JNIEnv *env, jobject, jstring jyol, jint is_parcacigi, jintArray jhata) {
    auto hata = [&](jint kod) -> jlong {
        if (jhata && env->GetArrayLength(jhata) > 0) env->SetIntArrayRegion(jhata, 0, 1, &kod);
        return 0;
    };
    const std::string yol = jdize(env, jyol);
    auto *g = new (std::nothrow) Gomme();
    if (!g) return hata(4);
    try {
        llama_model_params mp = llama_model_default_params();
        g->model = llama_model_load_from_file(yol.c_str(), mp);
        if (!g->model) { LOGE("anlam modeli açılamadı"); delete g; return hata(1); }
        char mimari[64] = {0};
        if (llama_model_meta_val_str(g->model, "general.architecture", mimari, sizeof(mimari)) > 0) {
            g->qwen = std::strcmp(mimari, "qwen3") == 0;
        }
        if (g->qwen) {
            const llama_vocab *vocab = llama_model_get_vocab(g->model);
            const auto s = common_tokenize(vocab, "<|endoftext|>", false, /* parse_special */ true);
            g->qwen_son = s.size() == 1 ? s[0] : llama_vocab_eos(vocab);
        }
        llama_context_params cp = llama_context_default_params();
        cp.n_ctx = GOMME_BATCH;
        cp.n_batch = GOMME_BATCH;
        cp.n_ubatch = GOMME_BATCH;  // çift yönlü dikkat: bir parça tek çalıştırmada bütün görülmeli
        cp.n_seq_max = GOMME_SIRA;
        cp.kv_unified = true;
        cp.embeddings = true;
        // Modelin kendi havuzlaması (EmbeddingGemma: ortalama); Qwen3-Embedding: son belirteç.
        cp.pooling_type = g->qwen ? LLAMA_POOLING_TYPE_LAST : LLAMA_POOLING_TYPE_UNSPECIFIED;
        cp.n_threads = is_parcacigi;
        cp.n_threads_batch = is_parcacigi;
        g->ctx = llama_init_from_model(g->model, cp);
        if (!g->ctx) { LOGE("anlam bağlamı kurulamadı"); delete g; return hata(2); }
        const auto havuz = llama_pooling_type(g->ctx);
        g->boyut = llama_model_n_embd_out(g->model);
        if (havuz == LLAMA_POOLING_TYPE_NONE || havuz == LLAMA_POOLING_TYPE_RANK || g->boyut <= 0 || g->boyut > 8192) {
            delete g;
            return hata(3);
        }
        g->batch = common_batch(g->ctx);
    } catch (const std::exception &e) {
        LOGE("anlam modeli: %s", e.what());
        delete g;
        return hata(4);
    } catch (...) {
        delete g;
        return hata(4);
    }
    return reinterpret_cast<jlong>(g);
}

JNIEXPORT jint JNICALL
Java_tr_mehaz_app_llm_YerelMotor_gommeBoyutu(JNIEnv *, jobject, jlong t) {
    return gomme(t)->boyut;
}

// Metnin belirteç sayısı (özel belirteçler hariç) · -1 hata
JNIEXPORT jint JNICALL
Java_tr_mehaz_app_llm_YerelMotor_gommeSay(JNIEnv *env, jobject, jlong t, jbyteArray jmetin) {
    Gomme *g = gomme(t);
    try {
        const std::string metin = jbaytdize(env, jmetin);
        return (jint) common_tokenize(llama_model_get_vocab(g->model), metin, false, false).size();
    } catch (...) {
        return -1;
    }
}

// Metinlerin vektörleri art arda (n × boyut, normalize edilmemiş) · null: hata
JNIEXPORT jfloatArray JNICALL
Java_tr_mehaz_app_llm_YerelMotor_gommeHesapla(JNIEnv *env, jobject, jlong t, jobjectArray jmetinler, jint en_cok) {
    Gomme *g = gomme(t);
    std::lock_guard<std::mutex> k(g->kilit);
    const jsize n = env->GetArrayLength(jmetinler);
    const int sinir = std::max(4, std::min((int) en_cok, GOMME_BATCH));
    const int d = g->boyut;
    try {
        std::vector<float> sonuc((size_t) n * d);
        std::vector<float> parti((size_t) GOMME_SIRA * d);
        g->batch.clear();
        int sira = 0;
        jsize ilk = 0;  // partideki ilk metnin sırası
        for (jsize i = 0; i < n; i++) {
            auto *ja = (jbyteArray) env->GetObjectArrayElement(jmetinler, i);
            const std::string metin = jbaytdize(env, ja);
            env->DeleteLocalRef(ja);
            const auto b = g->belirtecler(metin, sinir);
            if (sira >= GOMME_SIRA || g->batch.size() + (int) b.size() > GOMME_BATCH) {
                if (g->calistir(sira, parti.data()) != 0) { g->batch.clear(); return nullptr; }
                std::memcpy(sonuc.data() + (size_t) ilk * d, parti.data(), sizeof(float) * sira * d);
                g->batch.clear();
                sira = 0;
                ilk = i;
            }
            for (size_t j = 0; j < b.size(); j++) g->batch.add(b[j], (llama_pos) j, sira, true);
            sira++;
        }
        if (sira > 0) {
            if (g->calistir(sira, parti.data()) != 0) { g->batch.clear(); return nullptr; }
            std::memcpy(sonuc.data() + (size_t) ilk * d, parti.data(), sizeof(float) * sira * d);
        }
        g->batch.clear();
        jfloatArray r = env->NewFloatArray((jsize) sonuc.size());
        if (r) env->SetFloatArrayRegion(r, 0, (jsize) sonuc.size(), sonuc.data());
        return r;
    } catch (const std::exception &e) {
        LOGE("anlam hesabı: %s", e.what());
        g->batch.clear();
        return nullptr;
    } catch (...) {
        g->batch.clear();
        return nullptr;
    }
}

// Tutamaç bundan sonra kullanılmaz (Kotlin garanti eder).
JNIEXPORT void JNICALL
Java_tr_mehaz_app_llm_YerelMotor_gommeKapat(JNIEnv *, jobject, jlong t) {
    Gomme *g = gomme(t);
    { std::lock_guard<std::mutex> k(g->kilit); }  // süren hesap bitsin
    delete g;
}

JNIEXPORT void JNICALL
Java_tr_mehaz_app_llm_YerelMotor_kapat(JNIEnv *, jobject) {
    serbest_birak();
    llama_backend_free();
}

}  // extern "C"
