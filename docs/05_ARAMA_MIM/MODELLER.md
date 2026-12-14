# Yerel modeller

## İlke
- Model ağırlıkları APK'da yoktur. Kullanıcı dosya seçiciyle ekler (önerilen klasör: `Mehaz/Modeller/<rol>`).
- Model listesi koda gömülmez: her model bir manifestle (`docs/04_MIMARI/semalar/model-manifest.schema.json`) kaydedilir. Daha iyi model çıkınca kod değişmeden eklenir.
- **Sabit bellek bütçesi yoktur.** Her yüklemede canlı boş bellek ölçülür; 12 GB taban, daha büyük cihazda daha büyük model ve bağlam.
- Aynı anda tek ağır model. Ses modelleri küçüktür ama dil modeliyle sırayla yüklenir; OCR ve dizinleme işçileri model çalışırken bekler.

## Roller ve adaylar
- **Yuva (K54):** dil modeli rolünde iki yuva var: Mim ve Vird ortak (`llm`), Ayn ayrı (`llm.ayn`). Dosya bir kez eklenir; `etkin.json` her yuvanın etkin ve önceki modelini tutar. Yeni asistan yeni yuva demektir.

Adaylar Aralık 2026 itibarıyladır; seçim telefonda ölçülerek yapılır (Görev 6.1, 7.4, 7.5, 10.1) ve `docs/08_KARARLAR.md`'ye yazılır.

| Rol | Motor | Adaylar | Not |
|---|---|---|---|
| Dil modeli (MİM, Vird) | llama.cpp, GGUF | **Gemma 4 E4B** (Apache-2.0), **Qwen3.5 4B** (Q4_K_M) | 12 GB için. 16–24 GB: Gemma 4 12B, Qwen3.5 9B. 32 GB+: Qwen3.5 27B sınıfı. |
| Tercüme (K59) | llama.cpp, GGUF | **TranslateGemma 4B** (Q4 ≈ 2,5 GB; Gemma Kullanım Şartları; topluluk GGUF'u ölçülerek seçilir) | Yuva `llm.tercume`; boşsa dil modeli çevirir. Kırık mana ve i'rab genel dil modelinden. NLLB-200 (CC-BY-NC) kullanılmaz. Görev 6.7a |
| Anlam (arama + hafıza) | ONNX Runtime | **EmbeddingGemma 308M** | Tek model iki işe; lisans (Gemma Terms) kayıt edilir |
| Türkçe dinleme | sherpa-onnx | **seda-v0.2-tiny** (akışlı, ~7 MB), Türkçe Whisper base (int8) | seda modeli CC BY-SA 4.0; kişisel kullanımda sorun yok |
| Türkçe konuşma | sherpa-onnx veya ONNX Runtime | **Zerre** (Apache-2.0, 8.5 MB), **Okur** (Apache-2.0), seda-tts | Piper Türkçe sesi ticari olmayan lisanslı, kullanılmaz |
| Ses algılama (VAD) | sherpa-onnx | Silero VAD | |
| Tilavet tanıma (v3.5) | ONNX Runtime | **FastConformer-Quran** (fp16 219 MB), Tilawi | FastConformer-Quran lisansı kâr amacına izin vermez; uygulama ücretli olursa çıkar |
| OCR (v3.0) | Tesseract | ara, tur (+ isteğe eng, fas) | Osmanlıca ayrı araştırma |
| Yeniden sıralayıcı | ONNX Runtime | (ölçümden sonra) | Zorunlu değil |

Gemma 4 E2B/E4B ses girişini destekler, ancak llama.cpp'de ses hattı henüz uçtan uca çalışmıyor; ayrı dinleme modeli kullanılır. Düzelirse yeniden değerlendirilir.

## llama.cpp entegrasyonu
- Temel: llama.cpp deposundaki resmî Android bağlaması (`examples/llama.android`): donanım algılama, dosya seçiciden GGUF meta verisi okuma. Kendi küçük JNI katmanımız: yükle, akışlı üret, iptal, kapat, gömme (gerekirse).
- llama.cpp commit'i sabitlenir; yeni model mimarisi gerekiyorsa bilinçli güncellenir. Yerel kütüphaneler 16 KiB hizalı.
- Sohbet şablonu GGUF içinden; düşünme (thinking) kipi varsayılan kapalı. Her model için şablon, iptal ve çıktı şeması test edilir. Uzantı GGUF diye her modelin çalışacağı söylenmez.

## Güvenli bellek planlaması
```
ağır kaynağı kilitle; donanımı taze oku (ActivityManager boş bellek, düşük bellek eşiği, işlem RSS, çekirdek, pil, ısı)
model özetini doğrula
gereken ≈ ağırlık + KV önbelleği(katman, KV başı, baş boyutu, tür, bağlam) + ara bellek + çalışma payı + güvenlik payı + diğer işler
güvenli_boş = canlı_boş − max(OS eşiği, test edilmiş pay) − rakip işler
profil adayları (bağlam 8192 → 4096 → 2048 → 1024 → 512 (8192 yalnız Otomatik ve Güçlü, 1.14.2); iş parçacığı 2–6) içinde sığan ilk profil
sohbette önceki sorudan bellekte kalan ortak baş yeniden işlenmez (KV önbelleği; kayan pencereli modelde pencere geride kaldıysa baştan işlenir)
sığmazsa: sebep + gereken/boş + öneri; yükleme yok
üret: iptal edilebilir, çıktı sınırlı; ölç: ilk belirteç süresi, belirteç/sn, RSS
bellek hatasında kaynakları bırak, bir kez daha düşük profille dene; sonsuz deneme yok
```
mmap sıfır RAM demek değildir. 64-bit aritmetik, taşma kontrollü. Kullanıcı profilleri: Otomatik / Hafif / Dengeli / Güçlü / Özel — hepsi güvenlik sınırının içinde.

## Model Merkezi
- İçe aktarma: başlık, mimari, boyut, özet; lisans bilinmiyorsa "bilinmiyor" (uydurma yok); akışlı kopya; atomik kayıt; desteklenmeyen model açıklamayla reddedilir.
- Rol başına etkin model; test düğmesi (kısa üretim + ölçüm); geri dönüş; silme (önce kullanımı durdur, türetilmiş dizinleri uyarıyla temizle; dış özgün dosyaya dokunma).
- Model yokken arama, okuyucu, Hıfz ve hatırlatmalar tam çalışır.

## Ölçüm protokolü (gerçek cihaz)
Uçak modu, cihaz ılık ve boşta; 3 soğuk + 5 ılık çalıştırma. Kaydet: cihaz, model özeti, motor commit'i, niceleme, bağlam, iş parçacığı, pil ve sıcaklık. Ölç: yükleme, ilk belirteç, belirteç/sn, toplam süre, tepe bellek, 10 dakikada pil/ısı, iptal süresi; konuşmada gerçek zaman oranı; dinlemede kelime hata oranı (20 Türkçe cümle). Kişisel içerik günlüğe yazılmaz. Hedefler başlangıç kapısıdır, ölçüm değildir.
