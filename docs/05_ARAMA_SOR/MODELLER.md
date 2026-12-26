# Yerel modeller (3.1.0, K81)

## İlke
- Model ağırlıkları APK'da ve depoda yoktur. Kullanıcı indirir, **Ayarlar › Mim › Model ekle** ile seçer. Uygulama ağa çıkmaz.
- **Kodda model adı geçmez.** Modele özgü her şey tarif dosyasındadır; yeni model kod değişmeden eklenir.
- Her uzantısı GGUF olan modelin çalışacağı söylenmez: model eklenirken gerçekten açılıp küçük bir işle denenir, olmazsa sebebi yazılır. llama.cpp'nin tanımadığı mimari uygulama güncellemesi ister.
- Modelin ürettiği metin kaynak sayılmaz.

## Yerler
| Yer | İş | Motor | Durum |
|---|---|---|---|
| **Anlam** | Soruya anlamca yakın yerleri bulur | llama.cpp (GGUF) | 3.1.0 |
| **Dil** | Soruyu Arapçaya çevirir, Mana yazar (3.2.0); sonra Konuş | llama.cpp (GGUF) | 3.1.0 |
| **Dinleme** | Türkçe konuşmayı yazıya çevirir | sherpa-onnx (dört dosya) | 3.4.0 |
| **Ders dinleme** (3.4.x'te adı Arapça dinleme) | Arapça ve İngilizce derste konuşarak cevap; isteğe bağlı | sherpa-onnx (arşiv) | 3.4.0 |
| **Ezber dinleme** | Ezberden okunanı yazıya çevirir (yalnız harf); isteğe bağlı | sherpa-onnx (iki dosya) | 3.5.0 |
| **Ses** | Yazıyı okur (ayet hariç) | sherpa-onnx (arşiv) | 3.4.0 |

Başlangıç önerisi: Anlam için EmbeddingGemma 300M Q8_0 (334 MB), Dil için Gemma 4 E4B Q4_0 (4,6 GB).

## Kod
- `native/nuqta` › `mehaz_model.cpp` ve `tr.mehaz.app.motor.Model`: tutamaçla çalışan genel motor (`AnlamModeli.vektorler`, `DilModeli.yaz`). Havuzlama GGUF künyesinden ya da tariften; sohbet şablonu GGUF içinden, düşünme kapalı, sıcaklık 0. Kısa parçalar dörder dörder birlikte hesaplanır.
- `app/mim`: `Modeller` (ekle, seç, kaldır; `files/modeller/<SHA-256>/model.gguf` + `tarif.json`), `Motorlar` (en çok iki Anlam ve bir Dil açık; 3 dakika, Pil tasarrufu'nda 45 saniye boşta kalınca ya da bellek azalınca kapanır; Nuqta açılırken kapanır), `AnlamDizinleyici` (tarama), `SorServisi`, `Karsilastirma`, `SonucIsaretleri`.
- Belleğin %60'ından büyük dosya baştan reddedilir.

- `native/ses` › `SesMotoru` (`DinlemeModeli`, `SesModeli`): sherpa-onnx. Eksik ya da karışık dosya motoru çökerttiği için `SesDenetimi` dosyaları önceden denetler. `app/mim/SesKurulumu` seçilen dosyaları ya da `.tar.bz2` arşivini kurar (K90).

## Tarif dosyası
Hazır tarifler `app/src/main/assets/mim/tarifler.json`; `ara` kelimelerinin hepsi dosya adında ya da GGUF künyesinde geçen ilk tarif kullanılır, yoksa genel ayar. Kullanıcı modelin menüsünden **Model ayar dosyası yükle** ile kendi JSON'unu verebilir:

| Alan | Anlamı | Yazılmazsa |
|---|---|---|
| `soru` | Sorunun modele verilişi, `{metin}` içerir | `{metin}` |
| `belge` | Kitap parçasının verilişi, `{baslik}` ve `{metin}` | `{baslik}: {metin}` |
| `basliksiz` | Başlık yoksa yerine yazılan | başlık atılır |
| `havuz` | `oto` · `ortalama` · `cls` · `son` | `oto` |
| `enCok` | Bir parçadaki en çok belirteç (64–4096) | 512 |
| `baglam` | Dil modelinin penceresi (512–32768) | 2048 |
| `ceviri` | Arapçaya çeviri için sistem metni | uygulamadaki metin |

Tarif değişince o modelin taraması baştan yapılır.

## Ölçümler (22.12.2026, sunucu işlemcisi; telefonda ölçülmedi)
72 kısa soru, 613 parça, 12 ana dal; sorular bu oturumda yazıldı, uzman etiketi değildir. Doğru yerin ilk 5'te olması:

| Arama | Sonuç |
|---|---|
| EmbeddingGemma, yalnız Türkçe soru | 54 / 72 |
| EmbeddingGemma, Türkçe + Arapça (Gemma 4 E4B çevirisi) | 67 / 72 |

Aynı sonuç uygulamanın kendi motoru ve dizin koduyla da alındı. Asıl ölçüt kullanıcının telefonda kendi sorularıyla yaptığı denemedir.
