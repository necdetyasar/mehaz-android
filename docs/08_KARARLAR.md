# Karar kaydı
Yeni karar eklenirken: kimlik, karar, gerekçe, tarih, durum. Görev sırasında verilen kararlar (ör. model seçimi) buraya yazılır. Önceki paketlerdeki (MEHAZ v2, HifzNida) karar kayıtları bu belgeyle **geçersizdir**.

| ID | Karar | Gerekçe | Durum |
|---|---|---|---|
| K01 | **Tek uygulama**: Me'haz; içinde Hıfz bölümü ve Nida eşlikçisi | Ortak model, RAM, kaynak motoru; tek kurulum ve yedek | onaylı (10.12.2026) |
| K02 | MİM ve Nida: tek altyapı, ayrı görev/ekran/kişilik | Kullanımları farklı; altyapı tekrarlanmaz | onaylı |
| K03 | Sekmeler: Araştır · Hıfz · Kütüphane · Menü; Hıfz v1.5'te görünür (K27 ile güncellendi; önce Ara · Araştır ayrıydı) | Günlük alışkanlık tek dokunuşla; çalışmayan sekme gösterilmez | onaylı |
| K04 | Sıra: tasarım → okuyucu+kitaplar → arama → v1.0 → Hıfz → model+MİM → Nida → PDF/TXT → OCR → ezber kontrolü | Model katmanı MİM ve Nida'yı birlikte açar; PDF/OCR yalnız yeni kitap getirir | onaylı |
| K05 | Yalnız Android, Kotlin + Compose; okuyucu WebView (birebirlik) | Referans okuyucunun aynısı | onaylı |
| K06 | minSdk 35; asgari 12 GB RAM; sabit bellek bütçesi yok | İleride 32–64 GB cihazlar; model kod değişmeden büyür | onaylı |
| K07 | Paketli SQLite (FTS5; v2.0'da sqlite-vec), Room yok; iki veritabanı: library.db, hifz.db | FTS5 trigram ve vektör araması aynı derlemede; Hıfz verisi ayrı | onaylı |
| K08 | INTERNET izni yok; kişisel kullanım, mağaza yok | Mahremiyet | onaylı |
| K09 | Kütüphane.html telefonda içe aktarılır; tek kitap biçimi; kitap uygulama alanına kopyalanır | Tek okuyucu; dış dosyaya bağımlılık yok | onaylı |
| K10 | Arama adları: Lafız · Hibrit · Nakil + Filtre; MİM: Tahkik · Mütalaa · Sohbet | Kısa, ilmî terimler | onaylı |
| K11 | Eser başına üç pasaj, devamı yüklenir | Referans okuyucuya uyum | onaylı |
| K12 | Kanıt kapısı: alıntı ve kaynak kimliği koddan; desteksiz iddia yayınlanmaz; kontrol edilmemiş OCR etiketli | İlmî güvenilirlik | onaylı |
| K13 | Standart 2:3 kapak, ilim dalı rengi, tek şablon; resim indirme yok | Düzenli raf görünümü | onaylı |
| K14 | Hıfz düzeni: Yeni Ders / Yakın Tekrar / Eski Tekrar + FSRS-6 (resmî FSRS-Kotlin) | Hoca düzenine uyum + bilimsel zamanlama | onaylı |
| K15 | Namaz vakti hesabı yok | Sadelik; Nida saatle hatırlatır | onaylı |
| K16 | Kur'an metni Tanzil; tilavet yalnız insan sesi, kullanıcı ekler; ayet TTS ile okunmaz | Metin güvenilirliği ve lisans | onaylı |
| K17 | Nida hafızası OpenAmika yaklaşımının Kotlin uyarlaması; varsayılan kapalı; modelle çıkarım ayrı onaylı | Kullanıcı denetimi | onaylı |
| K18 | Model adayları: Gemma 4 E4B / Qwen3.5 4B; EmbeddingGemma (arama + hafıza); sherpa-onnx (seda, Whisper-TR, Zerre, Okur); FastConformer-Quran / Tilawi | Aralık 2026 araştırması; nihai seçim telefonda ölçümle | aday — Görev 6.1, 7.4, 7.5, 10.1'de kesinleşir |
| K19 | llama.cpp resmî Android bağlamasından uyarlama | Sıfırdan JNI yazmaktan daha az risk | onaylı |
| K20 | Cam: Haze; opak yedek aynı yerleşim | Gerçek arka plan bulanıklığı | onaylı (sürüm Görev 1.2'de) |
| K21 | Geliştirme: telefondan Claude Code; APK GitHub Actions'tan | Kullanıcının çalışma biçimi | onaylı |
| K22 | Tek sabit imza anahtarı, ilk günden (10.12.2026'da oluşturuldu; parmak izi `imza/sertifika-sha256.txt`) | Güncellemelerin üzerine kurulması | onaylı |
| K22a | Cam için Haze **1.7.1** (2.x değil) | 2.2.0 Kotlin 2.4 + Compose 1.12 istiyor; 1.7.1 mevcut Kotlin 2.2.21 ile uyumlu kararlı sürüm. Yükseltme, Kotlin/Compose yükseltmesiyle birlikte ayrı görevde | onaylı (11.12.2026, Görev 1.2) |
| K23 | Sürekli mikrofon dinleme yok; bas-konuş | Pil, Android kısıtları, mahremiyet | onaylı |
| K24 | İlim dalları sadeleşti: 14 → **12 ana dal**, 190 → 59 alt dal, kısa adlar (Kur'an-ı Kerim, Akaid, Tasavvuf, Tarih, Arapça, Sözlük, Biyografi, Diğer). Hadis Usulü ve Fıkıh Usulü kendi dallarının alt dalı. Filtre açılır listedir (ana dal + alt dal) | Kalabalığı azaltmak; alt dallar büyüyünce de düzenli filtre | onaylı (11.12.2026, Görev 1.3 görünüm onayı) |
| K25 | Ara: sohbet kutusu biçimli arama (+ seçenekler, seçim hapı, ↑ Ara); sonuçlar ana dal → alt dal, alt dal başına 3 + "Devamı"; sonuç ekranında alt çubuk gizli | Kullanıcının tasarım isteği; konuya göre düzenli sonuç | onaylı (11.12.2026, Görev 1.3 görünüm onayı) |
| K27 | Ara ve Araştır tek sekme: **Araştır**. Aynı kutu; + panelinde arama türleri (Lafız · Hibrit · Nakil) ve MİM modları (Tahkik · Mütalaa · Sohbet). Açılışta her zaman Lafız; hap kipi hep gösterir; MİM sonucu kitap sonuçlarından açıkça farklı görünür; MİM düğmeleri yalnız MİM kipinde. v1.0'da 3 sekme, Hıfz ile 4 | v1.0'da boş sekme kalkar; alt çubuk rahatlar; tek soru tek kapı. Model metni kaynak sayılmadığı için kip ayrımı ekranda korunur | onaylı (11.12.2026, Görev 1.3) |
| K28 | Okuyucuda **kitap kapağı** (kitabın ana sayfası): kapak, ad, müellif, "Kaldığın yerden devam et", "Baştan oku", İçindekiler. Android geri tuşu: açık panel kapanır → İçindekiler'den atlandıysa veya ilk sayfadaysa kapağa → diğer sayfalarda önceki sayfaya → kapakta 2 sn içinde **ikinci** geri okuyucudan çıkar ("Çıkmak için tekrar geri"). Üstteki ← hemen çıkar. Kayıtlı yeri olmayan kitap kapakla açılır | Okurken yanlışlıkla geri basınca okuyucudan atılmamak; dikkat bölünmesin | onaylı (11.12.2026, Görev 2.1 telefon denemesi) |
| K29 | Alttan açılan **her** panel dört yolla kapanır: geri tuşu, panel dışına dokunma, tutamaçtan/başlıktan aşağı kaydırma, sol üstte ✕ (başlık ortada). Compose panelleri (`MehazGlassPanel`) ve okuyucu panelleri aynı | Kullanıcının örnek ekranı; her yerde aynı alışkanlık | onaylı (11.12.2026, Görev 2.1 telefon denemesi) |
| K30 | Okuma ayarlarında "Okuma ayarlarını varsayılanlara döndür": yalnız yazı/tema/boşluk ayarları döner; yer imi, vurgu ve not silinmez (onlar için ayrı "sıfırla" ve onay) | Ayarla oynayan kullanıcı kolayca başa dönebilsin | onaylı (11.12.2026, Görev 2.1 telefon denemesi) |
| K31 | Araştır sonuçları: ana dal → alt dal kartı (K25) **ve** kartın içinde eser eser; her eserin eşleşen sayfa sayısı, en çok 3 pasaj, "Devamı (N)" 20'şer. Araştır sonucundan açılan okuyucuda geri: başka sayfaya geçildiyse önce bulunan sayfaya (boyalı), o sayfada geri sonuçlara döner (kapak atlanır) | PLAN 3.2 "eser başına üç pasaj" ile K25 "alt dal başına 3" çelişiyordu; kitapların çoğu aynı alt dalda. Sonuca hızlı dönüş | onaylı (11.12.2026, Görev 3.2 öncesi kullanıcı seçimi) |
| K32 | Araştır + panelinde ayrı kitap seçimi (kapsam düğmeleri) yok; **Kapsam** = ilim dalı listesi (tik yoksa tüm kitaplar). Tek kitap kapsamı yalnız okuyucudaki "Kitapta ara" ile gelir, Kapsam'da "Kaldır" ile kalkar; dal seçilince o da kalkar. Kütüphane filtresinde başlık "İlim dalı" kalır | Aynı işi iki yerde yapmamak (kullanıcı) | onaylı (11.12.2026, Görev 3.2 telefon denemesi) |
| K33 | Alt çubukta yalnız simgeler; sekme adı görünmez, ekran okuyucuya söylenir (simge 28dp) | Daha sade görünüm (kullanıcı, telefonda denedi) | onaylı (11.12.2026, 0.11.2 denemesi) |
| K34 | Defterim › Pasajlar v1.0'da Araştır sonucundan kaydedilir: her pasajın yanında kaydet düğmesi (dolu simge = kayıtlı, dokununca kaldırılır); gösterilen kesit ve boyalı yerleri ile arama terimleri saklanır (`saved_passage`, geçiş 4). Defterim'den açılışta vurguya kaydırılır, geri o sayfada Defterim'e döner. Dışa aktarma: "Bu bölüm" (görünen kayıtlar) veya "Tüm Defterim"; Metin veya Markdown, dosya sistem kaydetme penceresiyle | Belgelerde v1.0 için pasaj kaydetme yeri yoktu (MİM'in kaydetmesi v2.0) | onaylı (11.12.2026, Görev 4.1 öncesi kullanıcı seçimi) |
| K35 | Yedek iki kapsamlı tek .zip (manifest.json + veri/library.db + veri/ayarlar.json): **Kişisel veri ve katalog** (sayfalar ve dizin girmez, küçük; varsayılan) veya **Tam kütüphane**. Geri yükleme kapsamı yedeğe göre: Tam → kütüphane tümüyle yedektekiyle değişir (yedekte olmayan kitap ve kayıt silinir; deneme gösteriminde ve onay penceresinde kırmızı yazılır). Kişisel → birleştirme: yedekteki kayıtlar eklenir, aynı kayıtta yedekteki geçerli olur, hiçbir şey silinmez; kütüphanede olmayan kitabın bilgisi/son sayfası atlanır. Görünüm ayarları ve arama geçmişi her iki kapsamda yedektekiyle değişir (deneme gösteriminde yazılır). Deneme gösteriminden sonra veri değişmişse uygulanmaz, yeni deneme gösterimi onaya sunulur. Uygulamadan önce şimdiki veritabanının kopyası `files/yedek/geri-yukleme-oncesi-<tarih>.db` olarak saklanır | Kişisel yedek günlük kullanım için hafif olsun; Tam yedek telefon değişiminde her şeyi taşısın; birleştirme veri kaybettirmez | Görev 4.2 (telefonda onay bekliyor) |
| K36 | Menü › Yönetim sade düzen (kullanıcı, 0.14.1 denemesi): Kitap Ekle kartı tek satır özet + düğme, ilerleme düğmenin içinde, sonuç her kitap için tik/çarpı, ekrandan çıkınca başarılılar kaybolur; Yedek ayrı kart (Kişisel/Tam seçimi, Yedek al, Geri yükle; deneme gösterimi alttan panel; başarı 4 sn tik, hata kalır); "Eklenen kitaplar" listesi ve Depolama yer tutucusu kalkar; arama dizini yalnız hazırlanırken/sorunda. **Kitap silme** Kütüphane'de uzun bas › "Kitabı sil": kitap, sayfalar, içindekiler, son sayfa, arama dizini tek işlemde silinir, ardından VACUUM (yer yetmezse atlanır); not/vurgu/yer imi/pasaj onay penceresindeki kutu işaretlenirse silinir, yoksa saklanır ve kitap yeniden eklenince geri gelir | Ekran çok kalabalıktı; kitap silme planda yoktu (kullanıcı istedi) | onaylı (11.12.2026, kullanıcı seçimi; Görev 4.2c) |
| K26 | Menü: Defterim üstte büyük kart (4 bölüm kısayolu, sayılar); diğerleri ayrı kutulu gruplar. Defterim: tek sıra bölüm seçici, esere göre gruplu kartlar; "Kayıtlı Pasajlar" → "Pasajlar" | Defterim başlı başına bir alan; ayar listesi görünümünden ayrılır | onaylı (11.12.2026, Görev 1.3 görünüm onayı) |

## Görevlerde verilecek kararlar
- Görev 0.1: Claude Code ortamında derleme çalışıyor mu.
- Görev 1.2: Haze sürümü.
- Görev 2.2: SQLite sürümü ve derleme ayarları.
- Görev 6.1: dil modeli seçimi ve varsayılan profil.
- Görev 7.4 / 7.5: dinleme ve konuşma modeli.
- Görev 8.1: PDF metin çıkarma yöntemi.
- Görev 10.1: tilavet tanıma modeli.
