# Hıfz — hafızlık algoritması
> **K87 (3.3.2):** kurulan bölüm Ezber defteri (`core/database/ezber`, şema v16): Kur'an metni yok, kullanıcı mushaftan çalışır. FSRS-6, yakın tekrar 14 gün (en çok 2 gün ara), eski tekrar en çok 30 gün ara ve günde 3. Mushaf, tilavet ve plan bölümleri yapılmadı.
> **K92 (3.5.0):** ezber dinleme kuruldu (bölüm 7) ve haftalık özet eklendi. Kur'an metni yalnız bunun için uygulamadadır: derlemede sabit özetle indirilir (`mushafIndir`), depoya girmez. Bölüm 1'deki Tanzil dosyası yolu yapılmadı.

Hıfz modelsiz çalışır. Vird (v2.5) bunun üstüne eklenen bir katmandır; Hıfz ona bağlı değildir.

## 1. Kur'an metni
- Kanonik metin **Tanzil** (Uthmani veya Simple; kullanıcı seçer). Kullanıcı dosyayı indirip dosya seçiciyle verir; depoda ve APK'da yoktur.
- İçe aktarmada: biçim, 114 sure, **6.236 ayet**, her ayetin özeti; paketin tamamının özeti kaydedilir. Hatalı paket atomik olarak reddedilir, mevcut metin değişmez.
- Tanzil lisans koşulları (CC BY 3.0, metnin değiştirilmemesi, kaynak bildirimi) Hakkında ekranında gösterilir.
- Ayet kimliği `sure:ayet` (ör. `2:255`). Metin ekranda Amiri Quran ile gösterilir; uygulama metni hiçbir zaman değiştirmez veya üretmez.
- Meal ve tefsir Hıfz'ın parçası değildir; kütüphanedeki kitaplardan MİM ile ulaşılır.

## 2. Tilavet sesleri
- Kullanıcı istediği kârinin seslerini ekler: ayet ayet dosyalar (ör. `001001.mp3`) veya sure dosyası + zaman tablosu. İlk sürümde sure veya cüz bazında.
- Yalnız insan tilaveti. Ayet sentetik sesle okunmaz.
- Oynatıcı (Media3): ayet tekrar sayısı (1/3/5/7/10), A–B aralık döngüsü, ayet arası duraklama, hız; arka planda ve kilit ekranında sürer; ses odağı kaybında durur.

## 3. Ezber birimi
- Birim: ayet aralığı (başlangıç–bitiş). Kısa blok, sayfa (baskı eşlemesi varsa) veya hocanın belirlediği bölüm.
- Bir aralık için tek etkin kart; çakışan alt aralıklar ana kartı iki kez ilerletmez. Kelime düzeyindeki hata işaretleri yalnız teşhis kaydıdır.

## 4. Tekrar düzeni
Geleneksel üçlü döngü varsayılandır; FSRS zamanlamayı ve zayıf bölge tespitini yapar.

| Tür | Karşılığı | Ne |
|---|---|---|
| **Yeni Ders** | Sabak | Bugün ezberlenen yeni bölüm |
| **Yakın Tekrar** | Sabki | Son 7–14 günde ezberlenenler |
| **Eski Tekrar** | Manzil | Daha eski ezberin dönüşümlü tekrarı |

- Hocanın düzeni her zaman önce gelir: günlük yeni miktar, yakın tekrar penceresi, eski tekrar dönüşü (ör. günde bir cüz) kurulumda girilir ve değiştirilebilir.
- **FSRS-6:** resmî FSRS-Kotlin (MIT). Commit ve lisans sabitlenir; resmî referans uygulamanın (py-fsrs / ts-fsrs) ürettiği altın test verisiyle karşılaştırılır. Formül elle icat edilmez. Kart durumu (kararlılık, zorluk, durum, son tekrar, sonraki tarih) ile `schedulerVersion`, parametre seti ve hedef hatırlama (başlangıç 0.90) saklanır. Kişisel parametre optimizasyonu yeterli gerçek veri olmadan yapılmaz.
- Değerlendirme (mushafa bakmadan): **Tekrar** (hatırlayamadı) · **Zor** (yardımla / çok zorlanarak) · **İyi** (küçük tereddütle) · **Kolay** (rahat). **Yarım kaldı** değerlendirme değildir, kart ilerlemez. Son karar kullanıcının (veya hocanın); otomatik tanıma değerlendirme atamaz.
- Her değerlendirme tek işlem: değişmez kayıt + yeni kart durumu + sonraki tarih; `reviewId` ile tekrarlansa da bir kez sayılır. Geri al: önceki duruma dönüş.

## 5. Günlük plan (deterministik)
Girdi: günlük süre B (varsayılan 15 dk), kartlar, vadesi gelenler, Yeni/Yakın/Eski etiketleri, son 7 gün, hoca kısıtları.
```
B ≤ 0 veya duraklatıldıysa: boş plan
tekrar_bütçesi = tavan(0.65 × B)
vadesi gelenler: gecikme kovası azalan, tahmini hatırlama artan, son tekrar eski olan, kimlik
  → tekrar bütçesine sığdıkça ekle; kalan "birikmiş"
vade yoksa ve Yakın Tekrar varsa: kısa yakın tekrar
birikmiş büyükse veya yakın tekrarlarda sorun varsa: yeni ders süresi tekrara kayar
süre kaldıysa ve hoca/kullanıcı izin veriyorsa: bir kısa Yeni Ders (hedef kendiliğinden artmaz)
kalan süre: Eski Tekrar ile karışık
aynı bölüm bir planda iki kez yer almaz
süre çok kısaysa: "2 dakika" başlangıcı veya kısmî görev; yarım iş "tekrar edildi" sayılmaz
```
- Tahmini süre: son 5 benzer oturumun ortancası; yoksa kurulumdaki varsayım; alt/üst sınırlı.
- Kaçırılan günler toplu bildirim üretmez; gecikme önceliği korunur, günlük süre aşılmaz.
- Plan sürümlüdür, sebebi görünür; aktif oturum sırasında plan kendiliğinden değişmez. Hedef değişikliği onayla.

## 6. Ezber ekranı modları
Dinle (A–B, tekrar sayısı) · bak/gizle · ilk kelime ipucu · ayet başından devam · Yakın/Eski karışık · müteşabih ayet çiftleri (sonraki sürüm; elle seçilmiş liste) · 2 dakikalık kurtarma · hocanın notu. Kanonik metin bozulmaz.

## 7. Ezber dinleme (3.5.0, K92)
- Kullanıcı **Ezberimi dinle** ile başlatır, bitince **Bitir**; 60 saniye sessizlikte ya da 90 dakikada kendiliğinden biter. Ses ve yazısı saklanmaz.
- Yol: `Dinleyici.ezber` → `DurakKesici` (okuyuşu duraklarından böler) → `EzberModeli` (quran-asr-small, harf yazar) → `EzberDenetimi` (bölümün metniyle hizalar) → `EzberDinleme.Sonuc`.
- Kelimenin hali: TUTTU, FARKLI, ATLANDI, OKUNMADI. Geri dönüp yeniden okumak, istiaze ve besmele hata sayılmaz. Elif ve hemze sayılmaz (mushaf yazısı ile bugünkü yazı ayrı).
- **Hareke, med ve tecvid denetlenmez;** ekranda "Hareke ve tecvid denetlenmez; son söz hocanındır." yazar. Sonuç yalnız "Takıldığım yer" kutusunu doldurur; değerlendirmeyi kullanıcı seçer, tekrar günü kendiliğinden değişmez.
- Sunucuda ölçüm (gerçek okuyuşlar, sonradan konmuş hatalar): atlanan kelimenin %94'ü (293/312), değişen kelimenin %93'ü (212/227), art arda üç atlanan kelimenin %89'u (277/312) bulundu. Temiz tek ayetlerde 2.130 kelimenin 6'sı işaretlendi; gürültülü amatör kayıtlarda 2.374 kelimenin 164'ü (bir kısmı gerçekten eksik). Telefonda ölçülmedi.
