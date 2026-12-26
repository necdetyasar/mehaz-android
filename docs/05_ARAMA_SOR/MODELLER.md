# Yerel modeller (3.1.0, K81)

## İlke
- Model ağırlıkları APK'da ve depoda yoktur. Kullanıcı indirir, **Ayarlar › Modeller › Ekle** ile seçer. Uygulama ağa çıkmaz. İnternetteki tercüme modelleri ayrıdır: `TERCUME.md`.
- **Kodda model adı geçmez.** Modele özgü her şey tarif dosyasındadır; yeni model kod değişmeden eklenir.
- Her uzantısı GGUF olan modelin çalışacağı söylenmez: model eklenirken gerçekten açılıp küçük bir işle denenir, olmazsa sebebi yazılır. llama.cpp'nin tanımadığı mimari uygulama güncellemesi ister.
- Modelin ürettiği metin kaynak sayılmaz.

## Yerler
| Yer | İş | Motor | Durum |
|---|---|---|---|
| **Anlam** | Soruya anlamca yakın yerleri bulur | llama.cpp (GGUF) | 3.1.0 |
| **Eleyici** | Bulunan yerleri soruyla birlikte okur, puan verir | llama.cpp (GGUF) | 3.7.0 |
| **Dil** | Soruyu Arapçaya çevirir, cevabın aranacağı başlıkları seçer | LiteRT-LM (`.litertlm`, grafik çipi) ya da llama.cpp (GGUF) | 3.1.0 |

Başlangıç önerisi: Anlam EmbeddingGemma 300M Q8_0 (334 MB), Eleyici Multilingual Reranker small v1.2 Q8_0 (157 MB), Dil Gemma 4 E4B `.litertlm` (3,2 GB).

## Kod
- `native/nuqta` › `mehaz_model.cpp` ve `tr.mehaz.app.motor.Model`: tutamaçla çalışan genel motor (`AnlamModeli.vektorler`, `DilModeli.yaz`). Havuzlama GGUF künyesinden ya da tariften; sohbet şablonu GGUF içinden, düşünme kapalı, sıcaklık 0. Kısa parçalar dörder dörder birlikte hesaplanır.
- `app/model`: `Modeller` (ekle, seç, kaldır; `files/modeller/<SHA-256>/model.gguf` + `tarif.json`), `Motorlar` (en çok iki Anlam ve bir Dil açık; 3 dakika, Pil tasarrufu'nda 45 saniye boşta kalınca ya da bellek azalınca kapanır; Nuqta açılırken kapanır), `AnlamDizinleyici` (tarama), `SorServisi`.

## Tarif dosyası
Hazır tarifler `app/src/main/assets/model/tarifler.json`; `ara` kelimelerinin hepsi dosya adında ya da GGUF künyesinde geçen ilk tarif kullanılır, yoksa genel ayar. Kullanıcı modelin menüsünden **Ayar dosyası** ile kendi JSON'unu verebilir:

| Alan | Anlamı | Yazılmazsa |
|---|---|---|
| `soru` | Sorunun modele verilişi, `{metin}` içerir | `{metin}` |
| `belge` | Kitap parçasının verilişi, `{baslik}` ve `{metin}` | `{baslik}: {metin}` |
| `basliksiz` | Başlık yoksa yerine yazılan | başlık atılır |
| `havuz` | `oto` · `ortalama` · `cls` · `son` | `oto` |
| `enCok` | Bir parçadaki en çok belirteç (64–4096) | 512 |
| `baglam` | Dil modelinin penceresi (512–32768) | 2048 |
| `ceviri` | Arapçaya çeviri için sistem metni | uygulamadaki metin |
| `esik`, `altEsik` | Eleyici: "bulunamadı" sınırı ve gösterme alt sınırı (0–1) | 0,5 · 0,1 |

Tarif değişince o modelin taraması baştan yapılır.

## Ölçümler (22.12.2026, sunucu işlemcisi; telefonda ölçülmedi)
72 kısa soru, 613 parça, 12 ana dal; sorular bu oturumda yazıldı, uzman etiketi değildir. Doğru yerin ilk 5'te olması:

| Arama | Sonuç |
|---|---|
| EmbeddingGemma, yalnız Türkçe soru | 54 / 72 |
| EmbeddingGemma, Türkçe + Arapça (Gemma 4 E4B çevirisi) | 67 / 72 |

Aynı sonuç uygulamanın kendi motoru ve dizin koduyla da alındı. Asıl ölçüt kullanıcının telefonda kendi sorularıyla yaptığı denemedir.
