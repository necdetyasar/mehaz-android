# Durum

- Tarih: 21 Aralık 2026
- Sürüm: **3.0.1 (101)** (K78, metinli PDF okuma düzeltmesi). APK: `44d1dc5`, CI 50921203427 başarılı (derleme, bütün testler, lint, imza), SHA-256 `8f28ff3d48ab56f0ea40548ae2141467d7af61a5432b5f72c44f33b86c6a822c`. Telefonda kurulu olan: 3.0.0 (100), `d75e8d5`.
- Dal: yalnız `main` (K77).
- **Sıradaki: Mim, sonra Vird** (`PLAN.md` Aşama 6–7). Önce 3.0.0'ın düzenine göre plan hazırlanıp kullanıcıya onaylatılacak.
- Cihaz: Xiaomi 14, Android 16, 12 GB RAM

## Açık kalanlar
- Telefonda metinli PDF'ler 3.0.1 kurulduktan sonra yeniden eklenmeli (yerinde yenilenir).
- Metinli PDF'te kalan küçük kusurlar: kaydırılmış harekelerin bir kısmı komşu harfte ("لُبْسُ"), satır sonunda bölünen asıl tireli kelime birleşiyor ("farz-ı" → "farzı"), "]" ile bitişik dizilmiş kelime arasında boşluk yok, noktalı dolgu satırı metne ekleniyor.
- 3.0.0'ın telefon denemesi madde madde kaydedilmedi; OCR hızı, Waraqa/Nuqta isabeti ve bellek telefonda ölçülmedi.
- Araştır ve Defterim'deki bölüm adı, kullanıcının eklediği başlıkları henüz kullanmıyor.

## Kullanıcıdan beklenenler (Mim ve Vird'e gelince)
- Dil modeli, anlam modeli, Türkçe dinleme ve ses dosyaları (telefonda ölçülerek seçilir).
- Ezber defterinin başlangıç bilgisi: mevcut ezber ve günlük düzen (Görev 7.1).

## Görev günlüğü
(Her görev sonunda: tarih · görev · yapılan · test sonucu · açık kalan · telefonda onay durumu. 3.0.0'dan önceki günlük git geçmişindedir: `git show 3ef4ef9:STATUS.md`.)

### 21.12.2026 · 3.0.1 (K78) · Metinli PDF okuma düzeltmesi
- Kullanıcı: "Evet, PDF okuma hatasını düzelt, yeni APK hazırla".
- Yapılan: `SatirKurucu` (kelime arası, harf sırası, hareke bağlama, ayraç yönü, yanlış kopya silme), `PdfCozucu` (satır sonu tiresi U+0002), `BelgeMetni` (ara söz tiresi; PDF metin sürümü 5).
- Ölçüm (kullanıcının kitaplarından 10'ar sayfa, bilgisayarda gerçek pdfium; öğrenme ve OCR kapalı), birebir aynı kelime: Türkçe %98,22 → %99,92; Arapça harekeli %54,75 → %98,04, harekesiz %93,92 → %99,2, yalnız harfler %99,29 → %100. İki kitabın tamamı (Arapça 2.433 sayfa): "الحمتاج" 3.256 → 0. Ölçüm karşılaştırması bu oturumda yazılan ayrı bir çıkarıcıyladır, elle okuma değildir.
- Test (yerel JVM): core:pdf 47 test (Waraqa ONNX testi hariç) ve BelgeMetniTest 18 test geçti; yeni 6 PDF testi eski kodda düşüyor. Yeni örnek `karma_bosluk.pdf` uydurma metin. Tam derleme ve bütün testler CI 50921203427'de geçti.
- **Telefonda denenmedi.** Yazı tipi öğrenme ile birlikte davranış yalnız telefonda görülür.

### 21.12.2026 · Temizlik (K77)
- 3.0.0 `main`'e alındı. Uygulamada kullanılmayan kod, simge, şema taslağı ve belgeler silindi; Mim/Vird ekran ve ad kayıtları `docs/05_ARAMA_MIM/EKRANLAR_MIM_VIRD.md`'de toplandı. Uygulamanın davranışı, şeması ve sürüm numarası değişmedi.
- Test: GitHub Actions (bu ortamda Android SDK yok).

### 21.12.2026 · 3.0.0 (K76) · Son sürüm: Arapça OCR, yazı tipi öğrenme, Arapça arama, İçindekiler, yeni biçimler
- Kullanıcı: 2.6.0'da Arapça bozuk (metinli PDF'te yanlış harf ve lafzatullah, taranmışta tamamen), İçindekiler yok; Arapça arama ve kalan her şey tek APK'da. Araştırma 05 sonrası "Nuqta'yı kabul ediyorum … dosyayı biz indirip ekleriz"; "Onaylıyorum, 3.0.0'a başla". PLAN Aşama 11.
- 11.1 Arapça arama: Arapça kitaplar aramaya döndü, Araştır › Dil (Hepsi · Türkçe · Arapça), ﷲ = الله, hadis ve lafzatullah testi.
- 11.2 İçindekiler: Arapça başlık kalıpları ve düzeyleri, basılı fihrist, kullanıcı başlığı (şema v12 `toc_user`, yedeğe girer); okuyucuda "Başlık olarak ekle", İçindekiler › Düzenle (M19).
- 11.3 OCR motorları: Waraqa (Apache-2.0; ONNX Runtime 1.28.0, 1.29+ INTERNET ve telemetri getirdiği için değil) Kotlin'e uyarlandı, Arapça varsayılan; karma sayfada Latin satırları Tesseract; Nuqta 0.8B (llama.cpp alt modülü + JNI, ağ sembolü yok) isteğe bağlı hassas okuma, model dosyasını kullanıcı ekler; Ayarlar › Kütüphane › OCR ekranı (motorlar, dosya ekle, örnek sayfa dene); Duraklat / Sürdür (okunan sayfalar saklanır). Yerel kütüphaneler strip (release 88 → 64 MB); release sınırı 75 MB.
- 11.4 Yazı tipi öğrenme: Arapça yazı tipli PDF'te en çok 9 örnek sayfa Waraqa ile okunur, glif → harf/bağ/hareke tablosu öğrenilir, ayrılmış sayfalarda sınanır; tutmazsa o yazı tipinin satırları OCR'a gider (bozuk metin sessizce yazılmaz). Uydurma uçtan uca deneme (gerçek pdfium + Waraqa, bilgisayarda): düzgün PDF %0 hata (dokunulmadı), PUA'ya kaydırılmış PDF %92 → %2,3, harfleri karıştırılmış PDF %87 → %9,8 (kalan okunamayan parçalar OCR'a gider). PDF metin sürümü 4.
- 11.5 Yeni biçimler: EPUB, DOCX, OpenITI mARkdown, fotoğraf/galeri, kamera (sistem uygulaması, CAMERA izni yok), parolalı PDF (parola saklanmaz). Yeni türler şema değişmeden `md`/`pdf` olarak yazılır.
- 11.6 Küçük eksikler: (1) okuyucudan kopyalanan metin ve Defterim kayıtları (liste ve dışa aktarma) kontrol edilmemiş OCR sayfasında "OCR – kontrol edilmedi" taşır (M20; sayfa kontrol edilince kalkar). (2) Döndürülmüş (/Rotate) ve kırpma kutusu kaydırılmış sayfa: glif koordinatları pdfium'un çizim dönüşümüyle görünen sayfaya çevrilir; satırlar ve OCR kırpması doğru (yeni deneme PDF'leri `donuk`, `kaydirilmis`; eski kodla %91'de kaldı, yenisiyle geçti). (3) Satırda tek okunamayan parça varsa OCR yalnız onu okur, satırın okunabilen kısmı korunur (birden çok parçada eskisi gibi satırın tamamı). (4) Yedekten dönen PDF kitabı: aynı PDF seçilince yeniden okunmaz, yalnız özgün dosya bağlanır; o zamana dek OCR şeridinde "Özgün dosya yok · PDF yeniden eklenince bağlanır". (5) Bilgileri düzenle › Dil: Türkçe · Arapça · Karma (Karma: soldan sağa okunur, Araştır'da iki süzgeçte de çıkar); şema v12'ye `book.lang_mixed` eklendi (v12 henüz yayımlanmadığı için aynı geçişte), v12'den eski yedek elle seçilen dili geri almaz.
- Test (bu oturumda, yerel derleme): assembleDebug, lint ve birim testler — app 78, core:database 223, core:designsystem 11, core:pdf 51; hepsi geçti (son tam çalışma aşağıda). Birleştirilmiş manifestte INTERNET ve CAMERA yok. Release APK 66,8 MB (Bölüm 5 sonrası ölçüm).
- Denetçi (bağımsız, 3.0.0'ın tamamı): yüksek bulgu yok. Düzeltilenler: kullanıcı İçindekiler başlıkları geri yüklemenin deneme gösteriminde sayılmıyordu (tek fark başlıksa geri yükleme açılmıyordu) → sayılıyor, test; öğrenilmiş yazı tipi tablosuyla çözülen sayfa etiketsiz yazılıyordu → artık "OCR – kontrol edilmedi" (güven = tablonun sınamadaki doğruluğu); Nuqta'nın okuduğu sayfada Waraqa'nın güveni gösteriliyordu → güven gösterilmez; PLAN'daki "model dosyaları APK'ya girmez" cümlesi Waraqa'nın gömüldüğünü yazacak biçimde düzeltildi; EPUB'da yazı tipi gizlemesiyle gerçek şifreleme birlikteyse DRM sezilmiyordu ve EPUB 3 içindekiler gezinmesi metne karışıyordu → düzeldi, test; Sürdür'de satırlar değişmişse eski satır OCR'ı yanlış satıra düşebiliyordu → satır imzası; dil ve bilgi tek UPDATE; başlık 200 kod noktasında kesilir; URUN adlandırma tablosu. Açık bırakılan (düşük): Araştır ve Defterim'deki bölüm adı kullanıcı başlıklarını henüz kullanmıyor.
- Not: Waraqa modelleri (~19 MB) APK'da; plan "50 MB'ı aşmazsa APK'ya girer" diyordu. Release APK 67 MB (yerel kütüphaneler: ONNX Runtime, llama.cpp, pdfium, Tesseract), CI sınırı 75 MB. Kullanıcı onayı gerekir.
- CI 50724377024 (d75e8d5) başarılı: derleme, bütün birim testler, lint, 16 KiB, INTERNET kontrolü, imzalı release APK (indirme paketi ≈ 52 MB). **Telefonda denenmedi.** OCR hızı, Waraqa/Nuqta isabeti ve bellek telefonda ölçülmedi. **Telefonda denenmedi.**
