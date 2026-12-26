# PLAN

Aşama sırası ve kapsamın **tek yetkili belgesi** budur. Kullanım: Claude Code'da `/gorev X.Y`. Bütün iş `main` dalında yapılır (K77).

**Zorluk:** `Standart` = varsayılan model ve seviye. `Zor` = seviyeyi bir kademe artır; bitirince `denetci` alt ajanı çalışır.
**Tek seferde** görev bölünmez. **Parçalı** görevde parçalar sırayla yapılır; her parça derlenir ve testten geçer.

## Durum
| Bölüm | Durum |
|---|---|
| Kitaplar, okuyucu, kelime araması, Defterim, yedek, kitap ekleme ve OCR | Bitti (3.0.3) |
| Sor, model altyapısı, Eleyici, Şamile listesi, iki kitap birlikte | Bitti (3.1.0–3.8.0) |
| **Üç kip: Bul · Sor · Tercüme** (4.0.1, K96–K100) | Kodlandı, telefon denemesi bekliyor |

Biten aşamaların kartları git geçmişindedir (`3ef4ef9` ve `f9d5568`, `PLAN.md`). Koddaki "Görev 2.4", "Görev 8.4" gibi atıflar o kartlaradır.

## Her görevin bitiş şartı
Derleniyor · testler geçiyor (geçmeyenler açıkça yazılı) · ağ kodu yalnız `Ag.kt`'de · kullanıcı verisi korunuyor · STATUS.md güncel · kullanıcıya telefonda kontrol listesi verildi.

---
## 12.1 Üç kip (4.0.0) · Tek seferde · Zor
Oku: `docs/08_KARARLAR.md` K96–K100, `docs/05_ARAMA_SOR/ARAMA.md`, `docs/05_ARAMA_SOR/TERCUME.md`
- a) **Temizlik:** Mim, hafıza, ezber, ders, dinleme ve ses; kodu, tabloları, izinleri ve kitaplıklarıyla kalkar.
- b) **Büyük kütüphane:** milyonlarca sayfa çökmeden; Şamile'den doğrudan indirme, Kaldır / Geri yükle, klasörden ekleme, ciltler tek kapakta, temiz ve açılır İçindekiler.
- c) **Sor:** cevap, kitapların kendi başlıklarından seçilen bölümlerde aranır; anlam ve Eleyici sırası birleşir.
- d) **Tercüme:** okuyucuda sayfa sayfa Türkçe (Akıcı · Kırık mana), kullanıcının kendi anahtarıyla.
- e) **İnternet:** yalnız kitap indirme ve tercüme; tek APK (K100).

Telefonda: Şamile'den kitap indirme, Kaldır ve Geri yükle, çok ciltli kitap, Sor'da günlük dille sorular ve süresi, bir sayfanın tercümesi.

## Yapılmayacaklar
Mim ve parçaları · bulut hesabı · sosyal akış · puan ve rozet · Sor'un cevap yazması · sözlük.

---
## Görünürlük özeti
Henüz çalışmayan bölüm yalnız "Önizleme · vX" etiketiyle, örnek veri yalnız "Örnek" etiketiyle görünür ve kaydedilmez (K42). Ayrıntı: `docs/01_URUN/URUN.md` (Görünürlük).
