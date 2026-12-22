# PLAN

Aşama sırası ve kapsamın **tek yetkili belgesi** budur. Kullanım: Claude Code'da `/gorev X.Y`. Bütün iş `main` dalında yapılır (K77).

**Zorluk:** `Standart` = varsayılan model ve seviye. `Zor` = seviyeyi bir kademe artır; bitirince `denetci` alt ajanı çalışır.
**Tek seferde** görev bölünmez. **Parçalı** görevde parçalar (a, b, c…) sırayla yapılır; her parça derlenir ve testten geçer.

## Durum
| Bölüm | Durum |
|---|---|
| Kitaplar, okuyucu, Lafız araması (Türkçe, Arapça), Defterim, yedek, sistem, Ayarlar | Bitti (3.0.0) |
| Kitap ekleme: PDF, taranmış PDF ve fotoğraf (OCR), EPUB, DOCX, TXT, MD, OpenITI | Bitti (3.0.0) |
| Orijinal dosyalar, kontrol takibi, birden çok kitap ve paylaşarak ekleme, Hatalar ve kayıtlar, yedek hatırlatması, metin olarak kaydetme (K80) | Kodlandı (3.0.3); telefonda onay bekliyor |
| **Mim** (Aşama 6) | Yapılacak. Uygulamada yok; 2.1.0'da koddan çıkarıldı (K70) |
| **Vird** (Aşama 7) | Yapılacak. Uygulamada yok |

Biten aşamaların (0–5, T, 8, 9, 11) eski kartları git geçmişindedir (`3ef4ef9`, `PLAN.md`). Koddaki "Görev 2.4", "Görev 8.4" gibi atıflar o kartlaradır.

## Her görevin bitiş şartı
Derleniyor · testler geçiyor (geçmeyenler açıkça yazılı) · INTERNET izni yok · eski kullanıcı verisi korunuyor · STATUS.md güncel · kullanıcıya telefonda kontrol listesi verildi.

---
## Aşama 6 — Mim
> **Başlamadan önce (K77):** Aşağıdaki kartlar 1.6.0–1.25.0 arasında yapılmış ilk Mim'in kayıtlarıdır; kodu 2.1.0'da silindi (`5fd38b7`), son hâli git geçmişinde `4606fbb`'dedir. Kurallar ve özellikler geçerlidir, "yapıldı" notları bugünkü uygulamayı anlatmaz. İlk iş: 3.0.0'ın düzenine (dört sekme, K69–K72) göre yeni kart ve sıra hazırlanıp kullanıcıya onaylatılır; eski kodun ne kadarının kullanılacağı o zaman kararlaştırılır.
>
> Ekranlar ve adlar: `docs/05_ARAMA_MIM/EKRANLAR_MIM_VIRD.md`.

Bu aşamanın her görevinde oku: `docs/05_ARAMA_MIM/MODELLER.md`.

### 6.1 Model denemesi · Tek seferde · Zor
- llama.cpp resmî Android bağlamasından (`examples/llama.android`) uyarlanan `:native:llm` modülü; commit sabit; 16 KiB hizalı.
- Gemma 4 E4B ve Qwen3.5 4B (Q4_K_M) kullanıcı tarafından dosya seçiciyle verilir; hız, ilk token, bellek, ısı ölçülür; 10 Türkçe + 10 Arapça soru.
- Sonuç ve seçim `docs/08_KARARLAR.md`'ye.

### 6.2 Model Merkezi · Parçalı · Zor
- a) İçe aktarma, özet doğrulama, manifest. b) Canlı bellek planlaması, rol başına etkin model. c) Silme, geri dönüş, test düğmesi.

### 6.3 Anlam dizini ve Hibrit · Parçalı · Zor
Oku: `docs/05_ARAMA_MIM/ARAMA.md` (6–7)
- a) EmbeddingGemma (ONNX Runtime) + sqlite-vec paketli SQLite'a. b) Arka planda dizinleme, kaldığı yerden. c) Hibrit (RRF) ve + panelinde Hibrit seçeneği.

### 6.4 Nakil modu · Tek seferde · Zor
Oku: `docs/05_ARAMA_MIM/MIM.md` (Kanıt kapısı)

### T.2 Asistan iskeleti (1.15.0) · Tek seferde · Zor
Oku: `docs/08_KARARLAR.md` (K54)
- Sekme adı Asistan; Mim · Vird · Ayn ortak arayüz, ayrı tanım; Ayn için ayrı model yuvası; Claude benzeri çekmece; kategorili Ayarlar; library.db geçiş 8 (kip `ayn`). Kullanıcı isteğiyle 6.5b'den önce yapıldı.

### 6.5 MİM sekmesi: Tahkik · Mütalaa · Sohbet · Parçalı · Zor
Oku: `docs/05_ARAMA_MIM/MIM.md`, `docs/01_URUN/EKRANLAR.md` (MİM)
- a) Sohbet altyapısı, geçmiş (ara, sabitle, yeniden adlandır, sil), durdur. b) Kip ve kapsam seçimi sohbetin altında (K42; Araştır yalnız kelime araması). c) Kaynak kartları; Araştır sonuçlarında "MİM'e sor". (a 1.14.0, b 1.16.0, c 1.17.0 — K57)

> **K59 (14.12.2026):** 6.5c ve 6.6a telefonda denendi; Mim kelime aramasına dayandığı için Arapça kaynağa ulaşamadı. Aşağıdaki T.3 ve 6.6–6.9 eski 6.6 (a–d) ve 6.7'nin (a–c) yerine geçer. 6.6a (1.18.0) yapıldı ama sıralaması 6.6'da kaldırılır.

### T.3 Yeni düzen: Araştır birleşimi, alt çubuk, Ayarlar, Mim çatısı · Parçalı · Zor
Oku: `docs/08_KARARLAR.md` K59, K60, `docs/01_URUN/URUN.md` (Gezinme, Adlandırma), `docs/01_URUN/EKRANLAR.md`. Her parçadan sonra APK ve telefonda kontrol.
- a) **Alt çubuk ve sekmeler:** Claude tarzı düz, yazısız çubuk; Araştır · Kütüphane · Defterim · Ayarlar. Araştır = bugünkü Müzakere ekranı, girişte Me'haz logosu ve "Me'haz"; eski Araştır sekmesi geçici olarak + menüsünden açılır (b'ye kadar). Defterim sekmeye çıkar. Uygulama Araştır ile açılır; kök ekranda geri hareketi uygulamadan çıkar (iki kez).
- b) **Ayarlar sekmesi ve geri dönüş:** bütün ayarlar tek yerde (K60 madde 2); Araştır çekmecesi ⚙ ve Kütüphane ⚙ kalkar; kısayollar (boş Kütüphane'de Kitap ekle, model uyarısında Modeller ›). Her ayar sayfasında sol üstte yuvarlak geri oku ve kenardan kaydırma aynı işi yapar (K60 madde 3); ortak bileşen, bütün alt sayfalarda.
- c) **Bul kipi:** eski Araştır araması aynı algoritmayla (+ menüsünde Me'haz › Bul; Kapsam, Süzgeç, Tam ifade · Tüm kelimeler, anlamca). Sonuç ekranda "N sonuç · K kitap" ve bugünkü sonuç listesi (dal grupları, Devamı, okuyucuda boyalı açılış, dönüşte yer korunur). Geçmiş tutmaz; sohbet açmaz. Okuyucu ve kitap panelindeki "Kitapta ara / bu kitapta ara" bağlantıları Bul'a kapsamıyla gelir. Eski arama geçmişi ve Geçmiş anahtarı kalkar.
- d) **Mim çatısı ve temizlik:** + menüsü Me'haz (Bul) · Mim (Sor · Sohbet · Vird); Ayn ve `llm.ayn` yuvası kalkar; Vird V logosu kalkar; çekmece sadeleşir. Tek seferlik onaylı silme: bütün sohbetler ve arama geçmişi (K60 madde 6; "Önce yedek al"; test: kitap, Defterim, ayar verisi korunur).
- e) **Sor'a geçiş:** Tahkik ve Mütalaa → Sor; tek Kapsam (Tüm kütüphane · dal · seçili kitaplar) ve Süzgeç Bul ile ortak; Katı mod Sor ayarı; Nakil adı ve "Mim'e sor" düğmesi kalkar. (Sor'un yeni iki dilli akışı 6.6'da.)
- f) **Belgeler ve son temizlik:** eski Araştır ve Menü ekranlarının artıkları, URUN (Gezinme, Adlandırma), EKRANLAR, REHBER, ilk açılış ekranının metinleri, lisans ekranı yeri, testler (sekme adları, kipler).
Telefonda: dört simgeli düz çubuk; Bul eskisi gibi arar; ayarlar tek yerde ve her sayfada geri oku ile kaydırma çalışır; sohbetler ve arama geçmişi onayla silindi, kitaplar ve Defterim yerinde.

### 6.6 Sor: iki dilli kaynaklı cevap · Parçalı · Zor
Oku: `docs/05_ARAMA_MIM/MIM.md` (Akış, Kanıt kapısı), K50, K59.
- a) **Soru çözümü:** dil modeli sorudan yalnız arama terimleri üretir (kısa JSON: Arapça ve Türkçe terim listeleri; izin listesi dışı çıktı atılır; kod doğrular: harf kümesi, uzunluk, sayı). Model yoksa ya da çıktı bozuksa Türkçe anahtar kelimelerle devam edilir ve bu ekranda söylenir. Terimler kaynak sayılmaz; istenirse "Aranan: …" satırında görünür.
- b) **Getirme:** iki dilde Lafız (Tüm kelimeler, yakınlık penceresi) + anlam (Arapça ve Türkçe sorgu) → kanıt kapısı → pasaj, bulunduğu paragraf ve bölüm başlığıyla (belirteç bütçesine göre kırpılır). Kapsam ve Süzgeç uygulanır; dizini bitmemiş kitap "kısmî" diye söylenir. 6.6a'nın kelime puanlı sıralaması kalkar.
- c) **Eleme ve cevap:** model adayları soruya göre eler (ilgili / ilgisiz); yalnız ilgililer numaralanır ve modele gider; cevap Türkçe, [n] atıflı; kartlar yalnız kullanılan pasajlar (ötekiler kapalı "Diğer bulunan pasajlar"). Katı modda model yazmaz, elenmiş pasajlar gösterilir. Aşamalar ekranda: "Soru çözülüyor · Kütüphanede aranıyor · Pasajlar okunuyor · Yazıyor"; Durdur her aşamada.
- d) **Kalite seti:** kullanıcının gerçek soruları (ör. mestler üzerine meshin süresi, teyemmümün yapılışı, abdestin farzları) beklenen kitap ve sayfalarıyla telefonda ölçülür: doğru pasaj ilk 5'te mi, Arapça kaynak geldi mi, süre. Sonuç STATUS'a; kapı gevşetilmez.
Telefonda: mesh süresi sorusunda "bir gün bir gece / üç gün üç gece" pasajı gelir; Arapça kitapta karşılığı varsa o da gelir; ilgisiz pasaj kart olmaz.
- **K67 (1.24.1, kullanıcı kararı):** d) Ayarlar › Arama ölçümü olarak yapıldı (üç yöntem kıyası). İsteğe bağlı Türkçe→Arapça arama sözlüğü (kaynak değil, "Aranan"da görünür, varsayılan kapalı) ve yeni sıralama (dil başına RRF, Arapça kotası); ölçüm kazanç gösterince açılır.
- **K68 (1.25.0, kullanıcı kararı):** araştırma 01'den yedi ek: ölçümde kanal izi, kayıp noktası, ölçütler, gruplar, dosya ve geçmiş; Sor'un yedi arama yöntemi; alıntı denetimi (kesik alıntı uyarısı); bozan/şart/hüküm sorularında cevap cümlesi; anlam dizininde bölüm yolu (yeniden dizinleme); Arapça yazım seçeneği; Qwen3-Embedding desteği.

### 6.7 Tercüme ve kırık mana · Parçalı · Zor
Oku: `docs/05_ARAMA_MIM/MODELLER.md`, `docs/03_OKUYUCU` (seçim çubuğu), K59. Ayet sentetik sesle okunmaz.
- a) **Tercüme modeli yuvası ve deneme:** Model Merkezi'nde "Tercüme modeli" (yuva `llm.tercume`); TranslateGemma 4B GGUF kullanıcı tarafından dosyadan eklenir (indirme yok). 10 Arapça pasajla Gemma 4 E4B ile karşılaştırma: hız, bellek, kullanıcı değerlendirmesi. Lisans `docs/09_KAYNAKLAR.md` ve lisans ekranına. Sonuç KARARLAR'a.
- b) **Kartta ve okuyucuda:** Arapça kaynak kartında ve okuyucuda Arapça seçimde: Tercüme (anlamca) · Kırık mana · Açıkla · İ'rab. Arapça asıl üstte, Türkçesi altta; "Mim tercümesi · kaynak değil" etiketli. Tercüme yuvası boşsa dil modeli kullanılır. Kırık mana kelime/kelime grubu sırasıyla, genel dil modelinden; uyarı notu.
- c) **Kök ve lügat:** önce kütüphanedeki lügatlerden (kaynaklı, Bul ile); meal kütüphanede varsa oradan.
- **K63 (1.22.0, kullanıcı kararı):** kartta yalnız **Kitapta aç · Künyeyle kopyala · Mana** kalır (Tercüme, Açıkla, İ'rab ve Tercüme modeli yuvası arayüzden kalktı; a–b'nin bu kısımları iptal). c) Lügat: Mana satırındaki kelimeye dokununca ilim dalı Sözlük olan kitaplarda aranır (model yok). Okuyucudaki Arapça seçim araçları ve meal sonraki iş. Aynı sürümde Sor sözlüksüz ve anlam ağırlıklı oldu, `.litertlm` modelleri GPU'da çalışır (K63).

### 6.8 Doğrulama, kaynak açma ve kayıt · Parçalı · Zor
Oku: `docs/05_ARAMA_MIM/MIM.md` (Doğrulama, Yayın), K57.
- a) **Alıntı eşleşmesi:** modelin cümleleri ve tırnaklı alıntıları atıf yaptığı pasajla karşılaştırılır; eşleşen "pasajda var", eşleşmeyen "pasajda yok" işareti alır (model metni yine kaynak sayılmaz). Etiket buna göre: "Mim'in özeti, doğrulanmadı" yalnız doğrulanamayan cümlelerde.
- b) **Okuyucuda tam yer:** "Kitapta aç" alıntının kendisini (sayfa içinde başı–sonu) işaretli açar ve oraya kaydırır.
- c) **Defterim'e kaydet:** kaynak kartı (künye + özgün alıntı, varsa tercümesi etiketiyle) Defterim › Pasajlar'a; model metni ayrı ve "Mim'in özeti" etiketli.
- d) **Künye ve şerh:** künye kopyala (eser, müellif, baskı, cilt, sayfa veritabanından); kitap bilgisine "şerh ettiği kitap" alanı (geçiş + test); Şerhiyle aç (telefonda üst üste).
- **K66 (1.24.0, kullanıcı kararı):** Sor model yazdırmadığı için a) kalkar. b) "Aç", c) "Defterim'e kaydet" ve d) (Baskı, Şerh ettiği kitap, şema v9; kartta Metni aç / Şerhini aç, otomatik karşılaştırma yok) 1.24.0'da yapıldı. 6.7: Tam mana kalktı; isteğe bağlı Mana modeli (yuva `llm.tercume`) ve okuyucuda Arapça seçimde Mana 1.24.0'da.

### 6.9 Sor içinde istek türleri · Tek seferde · Zor
6.6–6.8 bittikten sonra; ayrı menü yok, yazarak: tahric (ayet/hadis hangi kitaplarda; yalnız bulunan yerler, sayfasıyla) · görüş karşılaştırma (mezhep/müellif; her görüş kaynaklı, yoksa "bulunamadı") · konu taraması (kitap kitap kaynaklı özet) · ıstılah (önce tarif pasajları).
- **K66 (1.24.0):** modelsiz yapıldı (Sor model yazdırmaz): tahric tam ifadeyle; görüş karşılaştırma eser başına bir pasaj; konu taraması kitap kitap, eser başına iki; ıstılah tarif kalıbı taşıyan pasaj önce. "Özet" yazılmaz.

## Aşama 7 — Vird
> **Başlamadan önce (K77):** Vird Mim'in altyapısını kullanır; Mim'den sonra yapılır. Kartlardaki "MİM sekmesi" yerleşimi eski düzendendir, yeni yeri Mim planıyla birlikte kararlaştırılır.

Bu aşamanın her görevinde oku: `docs/06_HIFZ_VIRD/VIRD.md`.

### 7.1 Ezber defteri ve motivasyon · Tek seferde · Standart
- Arapça metin olmadan: sure/cüz/sayfa bazında ezber durumu (Yeni · Tekrarda · Ezberde), bugünün işleri, "Yaptım". Önce yedeğe girer (Kişisel ve Tam yedek).
- Motivasyon metinleri (`docs/06_HIFZ_VIRD/motivasyon.json`; ayet/hadis içermez). Modelsiz çalışır.

### 7.2 Hatırlatma motoru · Parçalı · Zor
Oku: `docs/06_HIFZ_VIRD/HATIRLATMA.md`, `docs/06_HIFZ_VIRD/politika.json`
- a) **Önce Xiaomi denemesi:** kesin alarm, ekran kapalı, pil tasarrufu, yeniden başlatma; sonuç STATUS'a.
- b) Politika motoru (sessiz saat, günlük sınır, bekleme süresi, sürüm kontrolü) + birim testleri (`senaryolar.json`).
- c) Bildirim, ertele, bugün durdur; izin reddinde uygulama içi kutu.

### 7.3 Vird yazılı sohbet · Tek seferde · Zor
- Vird kişiliği, ezber defteri bağlamı, dinî soruyu Mim › Sor'a yönlendirme (K59) ve kaynak kartıyla gösterme; öneriler onay kartıyla.
- Giriş noktaları: MİM ana sayfasındaki Vird kartı, sohbetteki Vird kipi, simgeye uzun basınca "Vird ile konuş".

### 7.4 Hafıza (OpenAmika uyarlaması) · Parçalı · Zor
Oku: `docs/06_HIFZ_VIRD/HAFIZA.md`
- a) OpenAmika'yı sabit commit'te incele, Kotlin karşılığını tasarla, lisans bildirimi.
- b) Hafıza kayıtları, kanıt bağları, geri çağırma. c) Hafızam ekranı: gör, düzelt, sil.

### 7.5 Davranış motoru ve haftalık değerlendirme · Tek seferde · Zor

### 7.6 Türkçe dinleme · Tek seferde · Zor
- sherpa-onnx; seda-v0.2-tiny ve Türkçe Whisper (base) karşılaştırması; bas-konuş, düzenlenebilir metin.

### 7.7 Türkçe konuşma · Tek seferde · Zor
- Zerre, Okur ve seda-tts telefonda denenir; kullanıcı dinleyip seçer. Vird cevaplarını sesli okur, kesilebilir. Kur'an ayeti sesle okunmaz.

### 7.8 Sesli hatırlatma · Tek seferde · Standart

---
## Görünürlük özeti
Henüz çalışmayan bölüm yalnız "Önizleme · vX" etiketiyle, örnek veri yalnız "Örnek" etiketiyle görünür ve kaydedilmez (K42). Ayrıntı: `docs/01_URUN/URUN.md` (Görünürlük).
