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
| Kaynaklı cevap (4.1.0, K101), kopmayan bağlantı ve yedek çeviri (4.1.2, K103) | Kodlandı, telefon denemesi bekliyor |
| **Sonraki sürüm** (12.3) | Planda; başlamak için kullanıcı onayı gerekir |

Biten aşamaların kartları git geçmişindedir (`3ef4ef9` ve `f9d5568`, `PLAN.md`). Koddaki "Görev 2.4", "Görev 8.4" gibi atıflar o kartlaradır.

## Her görevin bitiş şartı
Derleniyor · testler geçiyor (geçmeyenler açıkça yazılı) · ağ kodu yalnız `Ag.kt`'de · kullanıcı verisi korunuyor · STATUS.md güncel · kullanıcıya telefonda kontrol listesi verildi.

---
## 12.2 Kaynaklı cevap (4.1.0) · Tek seferde · Zor
Oku: `docs/08_KARARLAR.md` K101, `docs/05_ARAMA_SOR/ARAMA.md`, `docs/05_ARAMA_SOR/TERCUME.md`
- a) **Sor:** yalnız kitaplıktaki kaynaklardan, her cümlesi alıntıyla ispatlı kısa cevap; kaynağa dokununca sayfa açılır.
- b) **Hazırlık:** kitap eklendiği anda aranır; arka plandaki hazırlık isabeti artırır.
- c) **Sonuçlar:** ilim dalı → kitap kartı → üç yer → Devamı; Kur'an-ı Kerim en üstte.
- d) **Tercüme:** okuyucuda satır altı kırık mana; Araştır'daki kip kalkar.
- e) **Temizlik:** telefondaki Dil, Anlam ve Eleyici modelleri kalkar.
- f) Arama bildirimi Ayarlar › Arama'yı açar.

Telefonda: Sor'a dolaylı sorular ve süresi, kaynağa dokunma, sonuç kartları, bir sayfanın tercümesi, bildirim.

## 12.3 Sonraki sürüm · Başlamadı
Kullanıcı 26.12.2026'da plana aldı; kodlama 4.1.2'nin telefon denemesinden sonra, onayla başlar.
- a) **Aynı eserin Arapçası ve Türkçesi peş peşe iki kart:** önce Arapçası, hemen altında Türkçesi; kartlar birleşmez. Aynı eser olduğunu uygulama önerir, yanlışsa kitabın bilgilerinden düzeltilir.

## Yapılmayacaklar
Mim ve parçaları · bulut hesabı · sosyal akış · puan ve rozet · sözlük · telefonda sohbet modeli (yalnız yedek çeviri modeli vardır, K103).

---
## Görünürlük özeti
Henüz çalışmayan bölüm yalnız "Önizleme · vX" etiketiyle, örnek veri yalnız "Örnek" etiketiyle görünür ve kaydedilmez (K42). Ayrıntı: `docs/01_URUN/URUN.md` (Görünürlük).
