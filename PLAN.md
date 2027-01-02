# PLAN

Aşama sırası ve kapsamın **tek yetkili belgesi** budur. Kullanım: Claude Code'da `/gorev X.Y`. Bütün iş `main` dalında yapılır (K77).

**Zorluk:** `Standart` = varsayılan model ve seviye. `Zor` = seviyeyi bir kademe artır; bitirince `denetci` alt ajanı çalışır.
**Tek seferde** görev bölünmez. **Parçalı** görevde parçalar sırayla yapılır; her parça derlenir ve testten geçer.

## Durum
| Bölüm | Durum |
|---|---|
| Kitaplar, okuyucu, kelime araması, Defterim, yedek, kitap ekleme ve OCR | Bitti (3.0.3) |
| Sor, model altyapısı, Eleyici, Şamile listesi, iki kitap birlikte | Bitti (3.1.0–3.8.0) |
| Üç kip, tek APK (4.0.1, K96–K100) | Bitti |
| Kaynaklı cevap, kopmayan bağlantı, yedek çeviri, eski sorular (4.1.0–4.2.1, K101–K105) | Bitti |
| Son sürüm (4.3.0, 4.3.1, 4.3.2; K106, K107, K108; 12.4, 12.5, 12.6) | Kodlandı, telefon denemesi bekliyor |

Biten aşamaların kartları git geçmişindedir (`3ef4ef9`, `f9d5568` ve `721ade6`, `PLAN.md`). Koddaki "Görev 2.4", "Görev 8.4" gibi atıflar o kartlaradır.

## Her görevin bitiş şartı
Derleniyor · testler geçiyor (geçmeyenler açıkça yazılı) · ağ kodu yalnız `Ag.kt`'de · kullanıcı verisi korunuyor · STATUS.md güncel · kullanıcıya telefonda kontrol listesi verildi.

---
## 12.4 Son sürüm (4.3.0) · Kodlandı, telefon denemesi bekliyor
Oku: `DEVIR.md`, `docs/08_KARARLAR.md` K106
1. Veri kaybı düzeltmeleri. 2. Hız ve sağlamlık. 3. Kitap deposu, Kürtçe. 4. Yapay zekâ sağlayıcıları. 5. Telefon modeli. 6. Cam tasarım. 7. Ekler. 8. Temizlik, belgeler, kalıcı sürüm.

## 12.5 4.3.0 denemesinden düzeltmeler (4.3.1) · Kodlandı, telefon denemesi bekliyor
Oku: `docs/08_KARARLAR.md` K107
1. Beş satırlık Ayarlar. 2. İnce yazı. 3. Sade Yapay zekâ sayfası. 4. Kısa Model bul. 5. Alt çubuk ve hap çerçevesi. 6. Hugging Face adı ve anahtar iletisi. 7. Dolu sayfa başlığı.

## 12.6 4.3.1 denemesinden düzeltmeler (4.3.2) · Kodlandı, telefon denemesi bekliyor
Oku: `docs/08_KARARLAR.md` K108
1. Vurgu silme. 2. Klavyenin bir anda kapanması. 3. Araştır'ın ilk ekranı. 4. Alt çubuk 60dp.

Yeni iş açılmadı; kullanıcı istemeden başlanmaz.

## Yapılmayacaklar
Mim ve parçaları · bulut hesabı · sosyal akış · puan ve rozet · sözlük · telefonda sohbet modeli (yalnız yedek çeviri modeli vardır, K103) · Mana'yı kaydetme · şifreli yedek (onaylanmadı, K104) · okunan kitaba öncelik · notların yapay zekâya gitmesi · taranmış sayfayı yapay zekâya okutma · internet sitesi (ertelendi).

---
## Görünürlük özeti
Henüz çalışmayan bölüm yalnız "Önizleme · vX" etiketiyle, örnek veri yalnız "Örnek" etiketiyle görünür ve kaydedilmez (K42). Ayrıntı: `docs/01_URUN/URUN.md` (Görünürlük).
