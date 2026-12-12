/*
 * Me'haz SQLite için ince JNI katmanı (Görev 2.2a). Kotlin tarafı: YerelSqlite.kt.
 * Metinler UTF-16 olarak geçer (Java String ile aynı), böylece hiçbir karakter bozulmaz.
 * Hatalar tr.mehaz.app.core.database.SqliteHatasi olarak fırlatılır.
 */
#include <jni.h>
#include <stdint.h>
#include <string.h>
#include "mehaz_sqlite_ayar.h"
#include "sqlite/sqlite3.h"

/* sqlite-vec (Görev 6.3a), mehaz_sqlite_vec.c içinde statik derlenir (ayrı derleme birimi). */
int sqlite3_vec_init(sqlite3 *db, char **pzErrMsg, const sqlite3_api_routines *pApi);

#define DISA __attribute__((visibility("default")))
#define FN(ad) Java_tr_mehaz_app_core_database_YerelSqlite_##ad

static void hataFirlatS(JNIEnv *env, int kod, jstring s) {
    if (s == NULL || (*env)->ExceptionCheck(env)) return;
    jclass c = (*env)->FindClass(env, "tr/mehaz/app/core/database/SqliteHatasi");
    if (c == NULL) return;
    jmethodID m = (*env)->GetMethodID(env, c, "<init>", "(ILjava/lang/String;)V");
    if (m == NULL) return;
    jobject e = (*env)->NewObject(env, c, m, (jint)kod, s);
    if (e != NULL) (*env)->Throw(env, (jthrowable)e);
}

/* Yalnız ASCII sabit iletiler için (NewStringUTF değiştirilmiş UTF-8 bekler). */
static void hataFirlat(JNIEnv *env, int kod, const char *mesaj) {
    if ((*env)->ExceptionCheck(env)) return;
    hataFirlatS(env, kod, (*env)->NewStringUTF(env, mesaj ? mesaj : "unknown error"));
}

/* SQLite iletisi UTF-16 olarak alınır (4 baytlık UTF-8 karakterleri NewStringUTF'yi bozar). */
static void dbHatasi(JNIEnv *env, sqlite3 *db, int kod) {
    if ((*env)->ExceptionCheck(env)) return;
    if (db == NULL) { hataFirlat(env, kod, sqlite3_errstr(kod)); return; }
    const jchar *m = (const jchar *)sqlite3_errmsg16(db);
    jsize n = 0;
    if (m != NULL) while (m[n]) n++;
    hataFirlatS(env, sqlite3_extended_errcode(db), m ? (*env)->NewString(env, m, n) : (*env)->NewStringUTF(env, "?"));
}

static sqlite3 *DB(jlong h) { return (sqlite3 *)(intptr_t)h; }
static sqlite3_stmt *ST(jlong h) { return (sqlite3_stmt *)(intptr_t)h; }

DISA JNIEXPORT jstring JNICALL FN(surum)(JNIEnv *env, jclass c) {
    return (*env)->NewStringUTF(env, sqlite3_libversion());
}

DISA JNIEXPORT jboolean JNICALL FN(derlemeAyari)(JNIEnv *env, jclass c, jstring ad) {
    const char *s = (*env)->GetStringUTFChars(env, ad, NULL);
    if (s == NULL) return JNI_FALSE;
    int r = sqlite3_compileoption_used(s);
    (*env)->ReleaseStringUTFChars(env, ad, s);
    return r ? JNI_TRUE : JNI_FALSE;
}

/* yol: Kotlin'de gerçek UTF-8'e çevrilmiş, sonu 0 baytlı dizi. */
DISA JNIEXPORT jlong JNICALL FN(ac)(JNIEnv *env, jclass c, jbyteArray yol, jint bayraklar) {
    jbyte *s = (*env)->GetByteArrayElements(env, yol, NULL);
    if (s == NULL) return 0;
    sqlite3 *db = NULL;
    int r = sqlite3_open_v2((const char *)s, &db, (int)bayraklar, NULL);
    (*env)->ReleaseByteArrayElements(env, yol, s, JNI_ABORT);
    if (r != SQLITE_OK) {
        dbHatasi(env, db, r);
        sqlite3_close_v2(db);
        return 0;
    }
    sqlite3_extended_result_codes(db, 1);
    /* Vektör işlevleri (vec_distance_cosine vb.) her bağlantıda kayıtlı olur. */
    r = sqlite3_vec_init(db, NULL, NULL);
    if (r != SQLITE_OK) {
        dbHatasi(env, db, r);
        sqlite3_close_v2(db);
        return 0;
    }
    return (jlong)(intptr_t)db;
}

/* close_v2: açık ifade kalsa bile bağlantı kapanır (ifadeler bitirilince kaynak bırakılır). */
DISA JNIEXPORT void JNICALL FN(kapat)(JNIEnv *env, jclass c, jlong db) {
    sqlite3_close_v2(DB(db));
}

/* Birden çok komut, UTF-16 ile sırayla (her karakter doğru geçer). */
DISA JNIEXPORT void JNICALL FN(betik)(JNIEnv *env, jclass c, jlong db, jstring sql) {
    const jchar *s = (*env)->GetStringChars(env, sql, NULL);
    if (s == NULL) return;
    jsize n = (*env)->GetStringLength(env, sql);
    const jchar *p = s, *son = s + n;
    while (p < son) {
        sqlite3_stmt *st = NULL;
        const void *kalan = NULL;
        int r = sqlite3_prepare16_v2(DB(db), p, (int)((son - p) * 2), &st, &kalan);
        if (r != SQLITE_OK) { dbHatasi(env, DB(db), r); break; }
        if (st != NULL) {
            int a;
            do { a = sqlite3_step(st); } while (a == SQLITE_ROW);
            if (a != SQLITE_DONE) { dbHatasi(env, DB(db), a); sqlite3_finalize(st); break; }
            sqlite3_finalize(st);
        }
        if (kalan == NULL || (const jchar *)kalan <= p) break;
        p = (const jchar *)kalan;
    }
    (*env)->ReleaseStringChars(env, sql, s);
}

DISA JNIEXPORT jlong JNICALL FN(hazirla)(JNIEnv *env, jclass c, jlong db, jstring sql) {
    const jchar *s = (*env)->GetStringChars(env, sql, NULL);
    if (s == NULL) return 0;
    jsize n = (*env)->GetStringLength(env, sql);
    sqlite3_stmt *st = NULL;
    const void *kalan = NULL;
    int r = sqlite3_prepare16_v2(DB(db), s, (int)(n * 2), &st, &kalan);
    int fazla = 0;
    if (r == SQLITE_OK && kalan != NULL) {
        /* Tek ifade: sondaki boşluk ve ';' dışında bir şey kalmamalı. */
        const jchar *k = (const jchar *)kalan, *son = s + n;
        for (; k < son; k++) if (*k != ' ' && *k != '\n' && *k != '\t' && *k != '\r' && *k != ';') { fazla = 1; break; }
    }
    (*env)->ReleaseStringChars(env, sql, s);
    if (r != SQLITE_OK) { dbHatasi(env, DB(db), r); return 0; }
    if (st == NULL) { hataFirlat(env, SQLITE_MISUSE, "boş SQL"); return 0; }
    if (fazla) { sqlite3_finalize(st); hataFirlat(env, SQLITE_MISUSE, "tek ifadede birden çok SQL komutu"); return 0; }
    return (jlong)(intptr_t)st;
}

DISA JNIEXPORT void JNICALL FN(bitir)(JNIEnv *env, jclass c, jlong st) { sqlite3_finalize(ST(st)); }

DISA JNIEXPORT void JNICALL FN(sifirla)(JNIEnv *env, jclass c, jlong st) {
    sqlite3_reset(ST(st));
    sqlite3_clear_bindings(ST(st));
}

static void baglamaSonucu(JNIEnv *env, jlong st, int r) {
    if (r != SQLITE_OK) dbHatasi(env, sqlite3_db_handle(ST(st)), r);
}

DISA JNIEXPORT jint JNICALL FN(parametreSayisi)(JNIEnv *env, jclass c, jlong st) {
    return sqlite3_bind_parameter_count(ST(st));
}

DISA JNIEXPORT void JNICALL FN(baglaBos)(JNIEnv *env, jclass c, jlong st, jint i) {
    baglamaSonucu(env, st, sqlite3_bind_null(ST(st), i));
}

DISA JNIEXPORT void JNICALL FN(baglaTam)(JNIEnv *env, jclass c, jlong st, jint i, jlong v) {
    baglamaSonucu(env, st, sqlite3_bind_int64(ST(st), i, (sqlite3_int64)v));
}

DISA JNIEXPORT void JNICALL FN(baglaOndalik)(JNIEnv *env, jclass c, jlong st, jint i, jdouble v) {
    baglamaSonucu(env, st, sqlite3_bind_double(ST(st), i, v));
}

DISA JNIEXPORT void JNICALL FN(baglaMetin)(JNIEnv *env, jclass c, jlong st, jint i, jstring v) {
    const jchar *s = (*env)->GetStringChars(env, v, NULL);
    if (s == NULL) return;
    jsize n = (*env)->GetStringLength(env, v);
    int r = sqlite3_bind_text16(ST(st), i, s, (int)(n * 2), SQLITE_TRANSIENT);
    (*env)->ReleaseStringChars(env, v, s);
    baglamaSonucu(env, st, r);
}

DISA JNIEXPORT void JNICALL FN(baglaBlob)(JNIEnv *env, jclass c, jlong st, jint i, jbyteArray v) {
    jsize n = (*env)->GetArrayLength(env, v);
    jbyte *b = (*env)->GetByteArrayElements(env, v, NULL);
    if (b == NULL) return;
    int r = sqlite3_bind_blob(ST(st), i, b, (int)n, SQLITE_TRANSIENT);
    (*env)->ReleaseByteArrayElements(env, v, b, JNI_ABORT);
    baglamaSonucu(env, st, r);
}

/* 1: satır var, 0: bitti. Hata fırlatır. */
DISA JNIEXPORT jint JNICALL FN(adim)(JNIEnv *env, jclass c, jlong st) {
    int r = sqlite3_step(ST(st));
    if (r == SQLITE_ROW) return 1;
    if (r == SQLITE_DONE) return 0;
    dbHatasi(env, sqlite3_db_handle(ST(st)), r);
    return -1;
}

DISA JNIEXPORT jint JNICALL FN(sutunSayisi)(JNIEnv *env, jclass c, jlong st) { return sqlite3_column_count(ST(st)); }

DISA JNIEXPORT jstring JNICALL FN(sutunAdi)(JNIEnv *env, jclass c, jlong st, jint i) {
    const void *s = sqlite3_column_name16(ST(st), i);
    if (s == NULL) return NULL;
    const jchar *p = (const jchar *)s;
    jsize n = 0;
    while (p[n]) n++;
    return (*env)->NewString(env, p, n);
}

DISA JNIEXPORT jint JNICALL FN(sutunTuru)(JNIEnv *env, jclass c, jlong st, jint i) { return sqlite3_column_type(ST(st), i); }

DISA JNIEXPORT jlong JNICALL FN(sutunTam)(JNIEnv *env, jclass c, jlong st, jint i) { return (jlong)sqlite3_column_int64(ST(st), i); }

DISA JNIEXPORT jdouble JNICALL FN(sutunOndalik)(JNIEnv *env, jclass c, jlong st, jint i) { return sqlite3_column_double(ST(st), i); }

DISA JNIEXPORT jstring JNICALL FN(sutunMetin)(JNIEnv *env, jclass c, jlong st, jint i) {
    const void *s = sqlite3_column_text16(ST(st), i);
    if (s == NULL) {
        if (sqlite3_errcode(sqlite3_db_handle(ST(st))) == SQLITE_NOMEM) hataFirlat(env, SQLITE_NOMEM, "bellek yetersiz");
        return NULL;
    }
    int bayt = sqlite3_column_bytes16(ST(st), i);
    return (*env)->NewString(env, (const jchar *)s, bayt / 2);
}

DISA JNIEXPORT jbyteArray JNICALL FN(sutunBlob)(JNIEnv *env, jclass c, jlong st, jint i) {
    const void *b = sqlite3_column_blob(ST(st), i);
    int n = sqlite3_column_bytes(ST(st), i);
    if (b == NULL && sqlite3_column_type(ST(st), i) == SQLITE_NULL) return NULL;
    jbyteArray a = (*env)->NewByteArray(env, n);
    if (a != NULL && n > 0) (*env)->SetByteArrayRegion(env, a, 0, n, (const jbyte *)b);
    return a;
}

DISA JNIEXPORT jint JNICALL FN(degisen)(JNIEnv *env, jclass c, jlong db) { return sqlite3_changes(DB(db)); }

DISA JNIEXPORT jlong JNICALL FN(sonEklenen)(JNIEnv *env, jclass c, jlong db) { return (jlong)sqlite3_last_insert_rowid(DB(db)); }

DISA JNIEXPORT jboolean JNICALL FN(otomatikIslem)(JNIEnv *env, jclass c, jlong db) {
    return sqlite3_get_autocommit(DB(db)) ? JNI_TRUE : JNI_FALSE;
}

DISA JNIEXPORT void JNICALL FN(kes)(JNIEnv *env, jclass c, jlong db) { sqlite3_interrupt(DB(db)); }
