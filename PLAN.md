# PLAN

Aşama sırası ve kapsamın **tek yetkili belgesi** budur. Kullanım: Claude Code'da `/gorev X.Y`. Bütün iş `main` dalında yapılır (K77).

**Zorluk:** `Standart` = varsayılan model ve seviye. `Zor` = seviyeyi bir kademe artır; bitirince `denetci` alt ajanı çalışır.
**Tek seferde** görev bölünmez. **Parçalı** görevde parçalar (a, b, c…) sırayla yapılır; her parça derlenir ve testten geçer.

## Durum
| Bölüm | Durum |
|---|---|
| Kitaplar, okuyucu, Lafız araması (Türkçe, Arapça), Defterim, yedek, sistem, Ayarlar | Bitti (3.0.0) |
| Kitap ekleme: PDF, taranmış PDF ve fotoğraf (OCR), EPUB, DOCX, TXT, MD, OpenITI | Bitti (3.0.0) |
| Orijinal dosyalar, kontrol takibi, birden çok kitap ve paylaşarak ekleme, Hatalar ve kayıtlar, yedek hatırlatması, metin olarak kaydetme (K80) | Bitti (3.0.3); telefonda denendi |
| **Mim** (K81): esnek model altyapısı, **Sor**, deneme ekranı | Bitti (3.1.0); telefonda denendi |
| Mim: **Mana** ve Sor'da ilgisizleri ayırma (K82) | Kodlandı (3.2.0); telefonda onay bekliyor |
| Mim: **Konuş** ve hafıza (3.3.0) | Kodlandı (K84), telefon denemesi bekliyor |
| **Yeni düzen** (3.3.1, K86): tek yer kuralı, Aktif/Pasif modeller, pil ısısı, kısa yazılar | Kodlandı, telefonda "neredeyse hepsi çalışıyor" |
| **Mim'in tek karakteri, ezber defteri, hatırlatma, ısı kuralı** (3.3.2, K87) | Kodlandı, telefon denemesi bekliyor |
| **Dinleme ve Ses, eski sözleri hatırlama, Arapça dersi** (3.4.0, K90) | Kodlandı, telefon denemesi bekliyor |
| **Günlük kullanım, İngilizce dersi, Tekrar, ezber dinleme** (3.5.0, K92) | Kodlandı, telefon denemesi bekliyor |
| **Kitabı dinleme, etiket, ana ekran aracı** (3.6.0, K93) | Kodlandı, telefonda denendi (24.12) |
| **Büyük kütüphane, Eleyici, grafik çipi** (3.7.0, K94) | Kodlandı, telefon denemesi bekliyor |
| **Şamile, iki kitap, Mim'in işleri, hızlı yazma, benzeyen ayetler** (3.8.0, K95) | Kodlandı, telefon denemesi bekliyor |

Biten aşamaların (0–5, T, 8, 9, 11) eski kartları git geçmişindedir (`3ef4ef9`, `PLAN.md`). Koddaki "Görev 2.4", "Görev 8.4" gibi atıflar o kartlaradır.

## Her görevin bitiş şartı
Derleniyor · testler geçiyor (geçmeyenler açıkça yazılı) · INTERNET izni yok · eski kullanıcı verisi korunuyor · STATUS.md güncel · kullanıcıya telefonda kontrol listesi verildi.

---
## Aşama 6 — Mim: Sor ve Mana (K81)
> Tek modül **Mim**; kipler + panelinde: **Bul** (kelime araması, modelsiz) · **Sor** · **Mim** (sohbet; 3.3.1'e kadar adı Konuş'tu, K86). "Vird" adı kalktı. 1.6.0–1.25.0'daki ilk Mim'in kartları git geçmişindedir (`git show fe54f3f:PLAN.md`), kodu `4606fbb`'dedir; bugünkü uygulamayı anlatmaz.

Bu aşamanın her görevinde oku: `docs/05_ARAMA_SOR/MODELLER.md`, `docs/05_ARAMA_SOR/MIM.md`.

Bütün parçalarda geçerli: motor modelden bağımsızdır (koda model adı girmez) · sözlük kullanılmaz · modelin çalıştığı her adımda sıkı sistem metni vardır · modelin yazdığı kaynak sayılmaz.

### 6.1 Esnek model altyapısı ve Sor (3.1.0) · Tek seferde · Zor
- a) Dört model yeri: **Anlam · Dil · Dinleme · Ses**. Anlam ve Dil 3.1.0'da çalışır (GGUF); Dinleme ve Ses önizleme. Modele özgü ayar tarif dosyasındadır. Yeni Anlam modeli kitapları yeniden tarar, aynı rolde tek model aktiftir (3.3.1: eskisine kendiliğinden düşülmez, K86).
- b) + paneli: Bul · Sor · Konuş (önizleme).
- c) **Sor:** Türkçe soru + (Dil modeli varsa) Arapça çevirisi; iki vektörün toplamıyla anlam araması; Türkçe ve Arapça ayrı sıralanır, ikisinden de sonuç gelir. Cevap yazmaz; yer, metin ve sayfa veritabanından. Kapsam, süzgeç ve sonuç düzeni Bul ile aynı.
- d) **Deneme ekranı:** aynı soru iki modele; sonuçlar yan yana; ilgili / ilgisiz işareti.

Telefonda: birkaç kitapla tarama hızı, Sor'un isabeti, çeviri süresi, ısınma.

### 6.2 Mana (3.2.0) · Parçalı · Zor
- a) **Mana kartı:** okuyucuda Arapça seçilince çubukta Mana; kartta kırık mana, altında toplu mana. Model ibarelere ayırır ve mana yazar; ekrandaki Arapça kitabınkidir (harf harf hizalanır), atlanan kelime görünür. Kullanıcının kitaplarındaki yakın yerler kartın altında.
- b) **Sor'da ilgisizler:** soruyla ilgisi olmayan yerler listelenmez; sınır, konu dışı örnek sorularla kullanıcının kendi dizininde ölçülür. İstenirse yine gösterilir.

Telefonda: mananın doğruluğu ve süresi, uzun seçim, "deneme" gibi ilgisiz kelimeler.

### 6.3 Düzeltmeler (3.2.1, K83)
- Sor'da kelime kapısı ("bulunamadı"), kopyaların birleşmesi; Mana'da kısım kısım ilerleme ve "Tamamlandı"; bildirim ve Kütüphane sayfasında iki ayrı iş; Etkin / Etkin değil; okuyucuda panel düğmeleri, üst boşluk, tek boya.

Telefonda: olmayan kelime, var olan kısa kelime, uzun Mana, bildirimin kapanması.

## Aşama 7 — Mim: Konuş ve Ses (K81)
Bu aşamanın her görevinde oku: `docs/06_HIFZ_VIRD/VIRD.md`.

### 7.1 Konuş ve hafıza (3.3.0) · Parçalı · Zor
Oku: `docs/06_HIFZ_VIRD/HAFIZA.md`
- Kullanıcıyı konuştukça tanıyan arkadaş; ton yumuşak · dengeli · sert (hakaret yok); canı sıkılınca somut öneri. Dinî soru Sor'a gider. Kriz sözlerinde önceden yazılmış sabit metin.
- Hafıza telefonda bir defterdir: "Hatırlayayım mı?" ile yazılır, **Hafızam** sayfasında görülür, düzeltilir, silinir (OpenAmika yöntemi; sözler olduğu gibi saklanır).
- Konuşmalar telefonda saklanır; tek tek ya da toplu silinir (K83).

### 7.1a Yeni düzen (3.3.1, K86) · Parçalı · Zor
Oku: `docs/01_URUN/URUN.md`, `docs/02_TASARIM/TASARIM.md` bölüm 9
- Her işin tek yeri: Ayarlar dört grup; kitap ekleme Kütüphane'de +; Konuş'un adı Mim; Bul ve Sor aynı ekran; modellerde Aktif/Pasif; ağır işte pil ısısı; bütün uygulamada kısa yazılar.

Telefonda: Ayarlar'ın dört grubu, + ile ekleme, modeli pasif yapma, Mim düğmesi, ısı işareti.

### 7.1b Mim'in karakteri, ezber defteri ve hatırlatma (3.3.2, K87) · Parçalı · Zor
Oku: `docs/06_HIFZ_VIRD/HATIRLATMA.md`
- Ezber defteri (yeni ders, yakın tekrar, eski tekrar), tekrar günleri, bildirim (günde en çok 3, 22:00–07:00 sessiz); Mim defteri ve verilen sözleri bilir. Tek karakter, kendi odası, "Bana iyi gelen". Tarama ve OCR ısınınca yavaşlar, 40 derecede bekler.

Telefonda: ders ekle ve değerlendir, hatırlatma gelsin, Mim'e söz ver ve geri al, taramada 40 derecede "Soğuyor".

### 7.2 Dinleme ve Ses, hatırlama, Arapça dersi (3.4.0, K90) · Parçalı · Zor
- Dinleme: mikrofon söyleneni kutuya yazar (Mim, Araştır), gönderen kullanıcıdır; sesli konuşma ekranı. Ses: "Dinle" düğmesi, Erkek 1. Kur'an ayeti sentetik sesle okunmaz.
- Hatırlama: Mim eski konuşmaları anlamla ve kelimeyle bulur. Söz bildirimi, "Deftere işle", Konuşmalar'da arama, Kopyala, yedeğe hoca günleri ve saatler.
- Arapça dersi: on hazır ders ya da kullanıcının sarf ve nahiv kitabı. Kural ve doğru cevap ders metninden ya da sayfadan gelir, model uydurmaz; yanlışlar sonraki derste yeniden sorulur.

Telefonda: modelleri ekle, mikrofonla yaz, Dinle, sesli konuş, bir ders yap, telefon çalınca susma.

### 7.3 Günlük kullanım, İngilizce dersi, ezber dinleme (3.5.0, K92) · Parçalı · Zor
Oku: `docs/06_HIFZ_VIRD/HIFZ.md` bölüm 7, `docs/08_KARARLAR.md` K92
- Pil tasarrufu, yalnız şarjda tarama, haftalık yedek, Mim kilidi, mesaj düzeltme, Defterim'de tek arama, İngilizce dersi, Tekrar, ezber dinleme.

Telefonda: Mim kilidi, haftalık yedek klasörü, bir İngilizce ders, kısa bir sureyi dinletme.

### 7.4 Kitabı dinleme, etiket, ana ekran aracı (3.6.0, K93) · Parçalı · Zor
Oku: `docs/08_KARARLAR.md` K93, `docs/03_OKUYUCU/ANDROID_UYARLAMA.md`
- Kitabı dinleme, Defterim etiketleri, Araştır'da toplu kaydetme, konuşmaya ad, ana ekran aracı, sade Bakım.

Telefonda: kitaptan iki sayfa dinleme, bir nota etiket, ana ekran aracı.

### 7.5 Şamile, iki kitap, Mim'in işleri (3.8.0, K95) · Parçalı · Zor
Oku: `docs/08_KARARLAR.md` K95, `docs/03_OKUYUCU/ANDROID_UYARLAMA.md`
- Şamile listesi (arama, süzme, sıralama, ekleme); metin ile şerhi birlikte; Mim'den hatırlatma ve kitap açma; hızlı yazma ve hız testi; benzeyen ayetler.

Telefonda: Şamile'den bir kitap indirip ekleme, iki kitabı açma, sabaha uyandırma, hız testi, bir bölümün benzeyen ayetleri.

---
## Görünürlük özeti
Henüz çalışmayan bölüm yalnız "Önizleme · vX" etiketiyle, örnek veri yalnız "Örnek" etiketiyle görünür ve kaydedilmez (K42). Ayrıntı: `docs/01_URUN/URUN.md` (Görünürlük).
