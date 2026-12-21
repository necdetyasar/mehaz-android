// Me'haz PDF köprüsü (Paket A2, K74).
// pdfium (bblanchon/pdfium-binaries, sabit sürüm) çalışma anında dlopen ile açılır; başlık dosyası ve bağlama
// gerekmez, yalnız kullanılan işlevler adlarıyla bulunur. Bu katman karar vermez: her glifin Unicode değerini,
// kutusunu, çıkış noktasını, yazı tipi boyutu/adını ve pdfium'un eşleme-hatası bayrağını olduğu gibi Kotlin'e verir.
// pdfium iş parçacığı güvenli değildir; çağıran taraf (PdfBelgesi) tek kilitle sıralar.

#include <jni.h>
#include <dlfcn.h>
#include <stdlib.h>
#include <string.h>
#include <stdint.h>
#include <math.h>

typedef void* DOC;
typedef void* PAGE;
typedef void* TPAGE;
typedef void* BOOKMARK;
typedef void* DEST;
typedef void* ACTION;
typedef void* BITMAP;

static struct {
    int hazir;
    void (*InitLibrary)(void);
    DOC (*LoadDocument)(const char*, const char*);
    void (*CloseDocument)(DOC);
    unsigned long (*GetLastError)(void);
    int (*GetPageCount)(DOC);
    PAGE (*LoadPage)(DOC, int);
    void (*ClosePage)(PAGE);
    float (*GetPageWidthF)(PAGE);
    float (*GetPageHeightF)(PAGE);
    TPAGE (*TextLoadPage)(PAGE);
    void (*TextClosePage)(TPAGE);
    int (*CountChars)(TPAGE);
    unsigned int (*GetUnicode)(TPAGE, int);
    int (*GetCharBox)(TPAGE, int, double*, double*, double*, double*);
    int (*GetCharOrigin)(TPAGE, int, double*, double*);
    double (*GetFontSize)(TPAGE, int);
    float (*GetCharAngle)(TPAGE, int);
    int (*GetFontWeight)(TPAGE, int);
    unsigned long (*GetFontInfo)(TPAGE, int, void*, unsigned long, int*);
    int (*IsGenerated)(TPAGE, int);
    int (*HasUnicodeMapError)(TPAGE, int);
    int (*GetLooseCharBox)(TPAGE, int, float*);
    int (*GetMatrix)(TPAGE, int, float*);
    BOOKMARK (*BmFirstChild)(DOC, BOOKMARK);
    BOOKMARK (*BmNextSibling)(DOC, BOOKMARK);
    unsigned long (*BmGetTitle)(BOOKMARK, void*, unsigned long);
    DEST (*BmGetDest)(DOC, BOOKMARK);
    ACTION (*BmGetAction)(BOOKMARK);
    DEST (*ActionGetDest)(DOC, ACTION);
    int (*DestGetPageIndex)(DOC, DEST);
    unsigned long (*GetPageLabel)(DOC, int, void*, unsigned long);
    BITMAP (*BitmapCreate)(int, int, int);
    int (*BitmapFillRect)(BITMAP, int, int, int, int, unsigned long);
    void* (*BitmapGetBuffer)(BITMAP);
    int (*BitmapGetStride)(BITMAP);
    void (*BitmapDestroy)(BITMAP);
    void (*RenderPageBitmap)(BITMAP, PAGE, int, int, int, int, int, int);
    int (*PageToDevice)(PAGE, int, int, int, int, int, double, double, int*, int*);
} P;

#define BUL(alan, ad) do { *(void**)(&P.alan) = dlsym(h, ad); if (!P.alan) return ad; } while (0)

static const char* yukle(const char* yol) {
    void* h = dlopen(yol, RTLD_NOW | RTLD_LOCAL);
    if (!h) return "dlopen";
    BUL(InitLibrary, "FPDF_InitLibrary");
    BUL(LoadDocument, "FPDF_LoadDocument");
    BUL(CloseDocument, "FPDF_CloseDocument");
    BUL(GetLastError, "FPDF_GetLastError");
    BUL(GetPageCount, "FPDF_GetPageCount");
    BUL(LoadPage, "FPDF_LoadPage");
    BUL(ClosePage, "FPDF_ClosePage");
    BUL(GetPageWidthF, "FPDF_GetPageWidthF");
    BUL(GetPageHeightF, "FPDF_GetPageHeightF");
    BUL(TextLoadPage, "FPDFText_LoadPage");
    BUL(TextClosePage, "FPDFText_ClosePage");
    BUL(CountChars, "FPDFText_CountChars");
    BUL(GetUnicode, "FPDFText_GetUnicode");
    BUL(GetCharBox, "FPDFText_GetCharBox");
    BUL(GetCharOrigin, "FPDFText_GetCharOrigin");
    BUL(GetFontSize, "FPDFText_GetFontSize");
    BUL(GetCharAngle, "FPDFText_GetCharAngle");
    BUL(GetFontWeight, "FPDFText_GetFontWeight");
    BUL(GetFontInfo, "FPDFText_GetFontInfo");
    BUL(IsGenerated, "FPDFText_IsGenerated");
    BUL(HasUnicodeMapError, "FPDFText_HasUnicodeMapError");
    BUL(GetLooseCharBox, "FPDFText_GetLooseCharBox");
    BUL(GetMatrix, "FPDFText_GetMatrix");
    BUL(BmFirstChild, "FPDFBookmark_GetFirstChild");
    BUL(BmNextSibling, "FPDFBookmark_GetNextSibling");
    BUL(BmGetTitle, "FPDFBookmark_GetTitle");
    BUL(BmGetDest, "FPDFBookmark_GetDest");
    BUL(BmGetAction, "FPDFBookmark_GetAction");
    BUL(ActionGetDest, "FPDFAction_GetDest");
    BUL(DestGetPageIndex, "FPDFDest_GetDestPageIndex");
    BUL(GetPageLabel, "FPDF_GetPageLabel");
    BUL(BitmapCreate, "FPDFBitmap_Create");
    BUL(BitmapFillRect, "FPDFBitmap_FillRect");
    BUL(BitmapGetBuffer, "FPDFBitmap_GetBuffer");
    BUL(BitmapGetStride, "FPDFBitmap_GetStride");
    BUL(BitmapDestroy, "FPDFBitmap_Destroy");
    BUL(RenderPageBitmap, "FPDF_RenderPageBitmap");
    BUL(PageToDevice, "FPDF_PageToDevice");
    P.InitLibrary();
    P.hazir = 1;
    return NULL;
}

// Döner: null (başarılı) ya da bulunamayan işlevin adı.
JNIEXPORT jstring JNICALL
Java_tr_mehaz_app_core_pdf_PdfYerel_yukle(JNIEnv* env, jclass c, jstring jyol) {
    if (P.hazir) return NULL;
    const char* yol = (*env)->GetStringUTFChars(env, jyol, NULL);
    const char* hata = yukle(yol);
    (*env)->ReleaseStringUTFChars(env, jyol, yol);
    return hata ? (*env)->NewStringUTF(env, hata) : NULL;
}

// Döner: belge tutamacı; 0 ise hata kodu [hata] dizisinin ilk ögesine yazılır (pdfium FPDF_ERR_*).
JNIEXPORT jlong JNICALL
Java_tr_mehaz_app_core_pdf_PdfYerel_ac(JNIEnv* env, jclass c, jstring jyol, jstring jparola, jintArray hata) {
    const char* yol = (*env)->GetStringUTFChars(env, jyol, NULL);
    const char* parola = jparola ? (*env)->GetStringUTFChars(env, jparola, NULL) : NULL;
    DOC d = P.LoadDocument(yol, parola);
    (*env)->ReleaseStringUTFChars(env, jyol, yol);
    if (parola) (*env)->ReleaseStringUTFChars(env, jparola, parola);
    if (!d) {
        jint kod = (jint)P.GetLastError();
        (*env)->SetIntArrayRegion(env, hata, 0, 1, &kod);
    }
    return (jlong)(intptr_t)d;
}

JNIEXPORT void JNICALL
Java_tr_mehaz_app_core_pdf_PdfYerel_kapat(JNIEnv* env, jclass c, jlong d) {
    if (d) P.CloseDocument((DOC)(intptr_t)d);
}

JNIEXPORT jint JNICALL
Java_tr_mehaz_app_core_pdf_PdfYerel_sayfaSayisi(JNIEnv* env, jclass c, jlong d) {
    return P.GetPageCount((DOC)(intptr_t)d);
}

#define ALAN 15

// Sayfa uzayından görünen sayfaya (nokta, y yukarı, sol alt 0) dönüşüm: pdfium'un çizimde kullandığı dönüşüm
// (FPDF_PageToDevice) üç noktada ölçülür. X = M0*x + M2*y + M4, Y = M1*x + M3*y + M5. Ölçülemezse birim dönüşüm.
static void gorunurDonusum(PAGE sayfa, float gen, float yuk, double* M) {
    const double K = 1000.0, U = 1000.0;
    int g = (int)lround(gen * K), y = (int)lround(yuk * K);
    int x0, y0, x1, y1, x2, y2;
    if (g > 0 && y > 0
        && P.PageToDevice(sayfa, 0, 0, g, y, 0, 0.0, 0.0, &x0, &y0)
        && P.PageToDevice(sayfa, 0, 0, g, y, 0, U, 0.0, &x1, &y1)
        && P.PageToDevice(sayfa, 0, 0, g, y, 0, 0.0, U, &x2, &y2)) {
        // Aygıtta y aşağı; görünen sayfada y yukarı: Y = yuk - py.
        M[0] = (x1 - x0) / (U * K); M[1] = -(y1 - y0) / (U * K);
        M[2] = (x2 - x0) / (U * K); M[3] = -(y2 - y0) / (U * K);
        M[4] = x0 / K;              M[5] = yuk - y0 / K;
    } else {
        M[0] = 1; M[1] = 0; M[2] = 0; M[3] = 1; M[4] = 0; M[5] = 0;
    }
}

// Kutunun (sol, alt, sağ, üst) dört köşesini çevirir; çıktı: sol, sağ, alt, üst (glif alanlarının sırası).
static void cevirKutu(const double* M, double l, double b, double r, double t, float* o) {
    double xs[4] = { l, r, l, r }, ys[4] = { b, b, t, t };
    double x0 = 1e30, x1 = -1e30, y0 = 1e30, y1 = -1e30;
    for (int k = 0; k < 4; k++) {
        double X = M[0] * xs[k] + M[2] * ys[k] + M[4], Y = M[1] * xs[k] + M[3] * ys[k] + M[5];
        if (X < x0) x0 = X;
        if (X > x1) x1 = X;
        if (Y < y0) y0 = Y;
        if (Y > y1) y1 = Y;
    }
    o[0] = (float)x0; o[1] = (float)x1; o[2] = (float)y0; o[3] = (float)y1;
}

// Bir sayfanın glifleri. Döner: Object[3] = { float[] veri (glif başına ALAN değer), String[] yazı tipleri,
// float[2] sayfa genişliği/yüksekliği }. Glif alanları PdfBelgesi.Glif ile aynı sıradadır.
JNIEXPORT jobjectArray JNICALL
Java_tr_mehaz_app_core_pdf_PdfYerel_glifler(JNIEnv* env, jclass c, jlong d, jint no) {
    PAGE sayfa = P.LoadPage((DOC)(intptr_t)d, no);
    if (!sayfa) return NULL;
    TPAGE tp = P.TextLoadPage(sayfa);
    float boyut[2] = { P.GetPageWidthF(sayfa), P.GetPageHeightF(sayfa) };
    // 3.0.0 (11.6): glif koordinatları sayfanın görünen yönüne çevrilir (nokta, y yukarı, sol alt köşe 0).
    // Sayfa döndürülmüşse (/Rotate) ya da kırpma kutusu kaydırılmışsa satır kurucu ve OCR kırpması da doğru çalışır.
    double M[6];
    gorunurDonusum(sayfa, boyut[0], boyut[1], M);
    int n = tp ? P.CountChars(tp) : 0;
    if (n < 0) n = 0;
    float* v = (float*)malloc(sizeof(float) * ALAN * (n > 0 ? n : 1));
    if (!v) { if (tp) P.TextClosePage(tp); P.ClosePage(sayfa); return NULL; }
    // Yazı tipi adları sayfa içinde tekilleştirilir (en çok 64; fazlası "?" sayılır).
    char adlar[64][96];
    int adSayisi = 0;
    for (int i = 0; i < n; i++) {
        double l = 0, r = 0, b = 0, t = 0, ox = 0, oy = 0;
        P.GetCharBox(tp, i, &l, &r, &b, &t);
        P.GetCharOrigin(tp, i, &ox, &oy);
        char ad[96];
        int bayrak = 0;
        unsigned long uz = P.GetFontInfo(tp, i, ad, sizeof(ad), &bayrak);
        int adNo = -1;
        if (uz > 0 && uz <= sizeof(ad)) {
            ad[sizeof(ad) - 1] = 0;
            for (int k = 0; k < adSayisi; k++) if (strcmp(adlar[k], ad) == 0) { adNo = k; break; }
            if (adNo < 0 && adSayisi < 64) { strcpy(adlar[adSayisi], ad); adNo = adSayisi++; }
        }
        float* g = v + (size_t)i * ALAN;
        g[0] = (float)P.GetUnicode(tp, i);
        cevirKutu(M, l, b, r, t, g + 1);
        g[5] = (float)(M[0] * ox + M[2] * oy + M[4]); g[6] = (float)(M[1] * ox + M[3] * oy + M[5]);
        // Etkin yazı boyu: Tf boyu × metin matrisinin ölçeği ("/F 1 Tf 11 0 0 11 Tm" biçiminde Tf boyu 1'dir).
        float m[6] = { 1, 0, 0, 1, 0, 0 };
        double olcek = 1.0;
        if (P.GetMatrix(tp, i, m)) {
            double det = (double)m[0] * m[3] - (double)m[1] * m[2];
            if (det < 0) det = -det;
            if (det > 1e-12) olcek = sqrt(det);
        }
        g[7] = (float)(P.GetFontSize(tp, i) * olcek);
        g[8] = P.GetCharAngle(tp, i) + (float)atan2(M[1], M[0]);
        g[9] = (float)P.GetFontWeight(tp, i);
        g[10] = (float)((P.IsGenerated(tp, i) == 1 ? 1 : 0) | (P.HasUnicodeMapError(tp, i) == 1 ? 2 : 0));
        g[11] = (float)adNo;
        g[12] = (float)bayrak;
        // Geniş kutu (FS_RECTF: sol, üst, sağ, alt): yatayda çıkış noktasından ilerleme genişliğine kadar.
        float gk[4] = { (float)l, (float)t, (float)r, (float)b };
        P.GetLooseCharBox(tp, i, gk);
        float gc[4];
        cevirKutu(M, gk[0], gk[3], gk[2], gk[1], gc);
        g[13] = gc[0]; g[14] = gc[1];
    }
    jfloatArray jv = (*env)->NewFloatArray(env, ALAN * n);
    if (!jv) { free(v); if (tp) P.TextClosePage(tp); P.ClosePage(sayfa); return NULL; } // OutOfMemoryError bekliyor
    if (n > 0) (*env)->SetFloatArrayRegion(env, jv, 0, ALAN * n, v);
    free(v);
    jclass strSinif = (*env)->FindClass(env, "java/lang/String");
    jobjectArray jadlar = (*env)->NewObjectArray(env, adSayisi, strSinif, NULL);
    for (int k = 0; k < adSayisi; k++) {
        jstring s = (*env)->NewStringUTF(env, adlar[k]);
        (*env)->SetObjectArrayElement(env, jadlar, k, s);
        (*env)->DeleteLocalRef(env, s);
    }
    jfloatArray jb = (*env)->NewFloatArray(env, 2);
    (*env)->SetFloatArrayRegion(env, jb, 0, 2, boyut);
    if (tp) P.TextClosePage(tp);
    P.ClosePage(sayfa);
    jclass objSinif = (*env)->FindClass(env, "java/lang/Object");
    jobjectArray sonuc = (*env)->NewObjectArray(env, 3, objSinif, NULL);
    (*env)->SetObjectArrayElement(env, sonuc, 0, jv);
    (*env)->SetObjectArrayElement(env, sonuc, 1, jadlar);
    (*env)->SetObjectArrayElement(env, sonuc, 2, jb);
    return sonuc;
}

// UTF-16LE tampondan Java dizesi (sondaki NUL atılır).
static jstring utf16(JNIEnv* env, const unsigned char* buf, unsigned long bayt) {
    if (bayt < 2) return NULL;
    jsize n = (jsize)(bayt / 2);
    jchar* k = (jchar*)malloc(sizeof(jchar) * n);
    if (!k) return NULL;
    for (jsize i = 0; i < n; i++) k[i] = (jchar)(buf[2 * i] | (buf[2 * i + 1] << 8));
    while (n > 0 && k[n - 1] == 0) n--;
    jstring s = (*env)->NewString(env, k, n);
    free(k);
    return s;
}

JNIEXPORT jstring JNICALL
Java_tr_mehaz_app_core_pdf_PdfYerel_sayfaEtiketi(JNIEnv* env, jclass c, jlong d, jint no) {
    unsigned long n = P.GetPageLabel((DOC)(intptr_t)d, no, NULL, 0);
    if (n <= 2 || n > 1024) return NULL;
    unsigned char* buf = (unsigned char*)malloc(n);
    if (!buf) return NULL;
    P.GetPageLabel((DOC)(intptr_t)d, no, buf, n);
    jstring s = utf16(env, buf, n);
    free(buf);
    return s;
}

// Yer imleri derinlik öncelikli düz liste: Object[2] = { String[] başlıklar, int[] (düzey, sayfa) çiftleri }.
#define EN_COK_YER_IMI 5000
typedef struct { jstring baslik; int duzey; int sayfa; } YerImi;

static void gez(JNIEnv* env, DOC d, BOOKMARK ust, int duzey, YerImi* liste, int* adet, int derinlik) {
    if (derinlik > 16) return;
    BOOKMARK b = P.BmFirstChild(d, ust);
    int koruma = 0;
    while (b && *adet < EN_COK_YER_IMI && koruma++ < EN_COK_YER_IMI) {
        unsigned long n = P.BmGetTitle(b, NULL, 0);
        jstring baslik = NULL;
        if (n > 2 && n < 4096) {
            unsigned char* buf = (unsigned char*)malloc(n);
            if (buf) {
                P.BmGetTitle(b, buf, n);
                baslik = utf16(env, buf, n);
                free(buf);
            }
        }
        DEST hedef = P.BmGetDest(d, b);
        if (!hedef) { ACTION a = P.BmGetAction(b); if (a) hedef = P.ActionGetDest(d, a); }
        int sayfa = hedef ? P.DestGetPageIndex(d, hedef) : -1;
        liste[*adet].baslik = baslik;
        liste[*adet].duzey = duzey;
        liste[*adet].sayfa = sayfa;
        (*adet)++;
        gez(env, d, b, duzey + 1, liste, adet, derinlik + 1);
        b = P.BmNextSibling(d, b);
    }
}

JNIEXPORT jobjectArray JNICALL
Java_tr_mehaz_app_core_pdf_PdfYerel_yerImleri(JNIEnv* env, jclass c, jlong d) {
    YerImi* liste = (YerImi*)calloc(EN_COK_YER_IMI, sizeof(YerImi));
    if (!liste) return NULL;
    int adet = 0;
    // Yerel referans sınırı aşılmasın diye başlıklar sınırlı sayıda tutulur; yer ayrılamazsa yer imi verilmez.
    if ((*env)->EnsureLocalCapacity(env, EN_COK_YER_IMI + 16) != 0) { free(liste); return NULL; }
    gez(env, (DOC)(intptr_t)d, NULL, 1, liste, &adet, 0);
    jclass strSinif = (*env)->FindClass(env, "java/lang/String");
    jobjectArray basliklar = (*env)->NewObjectArray(env, adet, strSinif, NULL);
    jint* sayilar = (jint*)malloc(sizeof(jint) * 2 * (adet > 0 ? adet : 1));
    if (!basliklar || !sayilar) {
        for (int i = 0; i < adet; i++) if (liste[i].baslik) (*env)->DeleteLocalRef(env, liste[i].baslik);
        free(sayilar); free(liste);
        return NULL;
    }
    for (int i = 0; i < adet; i++) {
        if (liste[i].baslik) {
            (*env)->SetObjectArrayElement(env, basliklar, i, liste[i].baslik);
            (*env)->DeleteLocalRef(env, liste[i].baslik);
        }
        sayilar[2 * i] = liste[i].duzey;
        sayilar[2 * i + 1] = liste[i].sayfa;
    }
    jintArray js = (*env)->NewIntArray(env, 2 * adet);
    if (adet > 0) (*env)->SetIntArrayRegion(env, js, 0, 2 * adet, sayilar);
    free(sayilar);
    free(liste);
    jclass objSinif = (*env)->FindClass(env, "java/lang/Object");
    jobjectArray sonuc = (*env)->NewObjectArray(env, 2, objSinif, NULL);
    (*env)->SetObjectArrayElement(env, sonuc, 0, basliklar);
    (*env)->SetObjectArrayElement(env, sonuc, 1, js);
    return sonuc;
}

// Sayfa görüntüsü (Paket B, OCR ve özgün sayfa görünümü): sayfa [olcek] piksel/nokta ile çizilir; yalnız
// (sol, ust, gen, yuk) piksel dikdörtgeni döner (kırpma). Döner: gri tonlu bayt dizisi (satır satır, gen×yuk) ya da
// null. Beyaz zemin; açıklamalar (annotation) da çizilir.
JNIEXPORT jbyteArray JNICALL
Java_tr_mehaz_app_core_pdf_PdfYerel_goruntu(JNIEnv* env, jclass c, jlong d, jint no, jfloat olcek, jint sol, jint ust, jint gen, jint yuk) {
    if (gen <= 0 || yuk <= 0 || (long)gen * (long)yuk > 25L * 1000 * 1000) return NULL; // 2.6.0: ~100 MB BGRx sınırı
    PAGE sayfa = P.LoadPage((DOC)(intptr_t)d, no);
    if (!sayfa) return NULL;
    int tamG = (int)lroundf(P.GetPageWidthF(sayfa) * olcek);
    int tamY = (int)lroundf(P.GetPageHeightF(sayfa) * olcek);
    BITMAP bmp = P.BitmapCreate(gen, yuk, 0);
    if (!bmp) { P.ClosePage(sayfa); return NULL; }
    P.BitmapFillRect(bmp, 0, 0, gen, yuk, 0xFFFFFFFFUL);
    P.RenderPageBitmap(bmp, sayfa, -sol, -ust, tamG, tamY, 0, 0x01);
    jbyteArray sonuc = NULL;
    unsigned char* gri = (unsigned char*)malloc((size_t)gen * (size_t)yuk);
    const unsigned char* tampon = (const unsigned char*)P.BitmapGetBuffer(bmp);
    int adim = P.BitmapGetStride(bmp);
    if (gri && tampon) {
        for (int y = 0; y < yuk; y++) {
            const unsigned char* r = tampon + (size_t)y * adim;
            unsigned char* h = gri + (size_t)y * gen;
            for (int x = 0; x < gen; x++) {
                // BGRx
                int b = r[4 * x], g = r[4 * x + 1], k = r[4 * x + 2];
                h[x] = (unsigned char)((k * 299 + g * 587 + b * 114) / 1000);
            }
        }
        sonuc = (*env)->NewByteArray(env, gen * yuk);
        if (sonuc) (*env)->SetByteArrayRegion(env, sonuc, 0, gen * yuk, (const jbyte*)gri);
    }
    free(gri);
    P.BitmapDestroy(bmp);
    P.ClosePage(sayfa);
    return sonuc;
}

// Sayfanın nokta cinsinden genişliği ve yüksekliği.
JNIEXPORT jfloatArray JNICALL
Java_tr_mehaz_app_core_pdf_PdfYerel_sayfaBoyutu(JNIEnv* env, jclass c, jlong d, jint no) {
    PAGE sayfa = P.LoadPage((DOC)(intptr_t)d, no);
    if (!sayfa) return NULL;
    jfloat v[2] = { P.GetPageWidthF(sayfa), P.GetPageHeightF(sayfa) };
    P.ClosePage(sayfa);
    jfloatArray a = (*env)->NewFloatArray(env, 2);
    if (a) (*env)->SetFloatArrayRegion(env, a, 0, 2, v);
    return a;
}

