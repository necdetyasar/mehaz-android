// Telefondaki çeviri modelinin köprüsü (4.1.2, K103); çekirdek ceviri.h'dedir. Nuqta ile aynı llama.cpp'yi kullanır.
#include <android/log.h>
#include <jni.h>

#include "ceviri.h"

namespace {

std::string dize(JNIEnv * env, jbyteArray a) {
    std::string r((size_t) env->GetArrayLength(a), '\0');
    if (!r.empty()) env->GetByteArrayRegion(a, 0, (jsize) r.size(), reinterpret_cast<jbyte *>(&r[0]));
    return r;
}

jbyteArray bayt(JNIEnv * env, const std::string & s) {
    jbyteArray a = env->NewByteArray((jsize) s.size());
    if (a && !s.empty()) env->SetByteArrayRegion(a, 0, (jsize) s.size(), reinterpret_cast<const jbyte *>(s.data()));
    return a;
}

// Yalnız hatalar yazılır; kitap metni günlüğe düşmez.
void gunluk() {
    llama_log_set([](enum ggml_log_level s, const char * m, void *) {
        if (s == GGML_LOG_LEVEL_ERROR) __android_log_write(ANDROID_LOG_ERROR, "MehazCeviri", m);
    }, nullptr);
}

}  // namespace

extern "C" {

JNIEXPORT jboolean JNICALL
Java_tr_mehaz_app_nuqta_CeviriYerel_tanir(JNIEnv * env, jobject, jbyteArray mimari, jbyteArray sablon) {
    return ceviri::tanir(dize(env, mimari), dize(env, sablon)) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_tr_mehaz_app_nuqta_CeviriYerel_denetle(JNIEnv * env, jobject, jbyteArray yol, jbyteArray arka_uc) {
    gunluk();
    return ceviri::denetle(dize(env, yol), dize(env, arka_uc)) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_tr_mehaz_app_nuqta_CeviriYerel_ac(JNIEnv * env, jobject, jbyteArray yol, jint baglam, jint is_sayisi, jboolean hizli, jbyteArray arka_uc) {
    gunluk();
    return ceviri::ac(dize(env, yol), baglam, is_sayisi, hizli == JNI_TRUE, dize(env, arka_uc)) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jbyteArray JNICALL
Java_tr_mehaz_app_nuqta_CeviriYerel_uret(JNIEnv * env, jobject, jbyteArray istem, jint en_cok) {
    std::string s;
    return ceviri::uret(dize(env, istem), en_cok, s) ? bayt(env, s) : nullptr;
}

JNIEXPORT void JNICALL Java_tr_mehaz_app_nuqta_CeviriYerel_dur(JNIEnv *, jobject, jboolean d) { ceviri::g_dur.store(d == JNI_TRUE); }

JNIEXPORT void JNICALL Java_tr_mehaz_app_nuqta_CeviriYerel_kapat(JNIEnv *, jobject) { ceviri::kapat(); }

JNIEXPORT jbyteArray JNICALL Java_tr_mehaz_app_nuqta_CeviriYerel_sonHata(JNIEnv * env, jobject) { return bayt(env, ceviri::g_hata); }

}  // extern "C"
