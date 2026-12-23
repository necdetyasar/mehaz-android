# Vird — sesli ve hafızalı eşlikçi
> **K87 (3.3.2):** üç ton kalktı; Mim tek karakterdir ve sertliğini duruma göre ayarlar.
> **K81 (22.12.2026):** "Vird" adı kalktı; bu iş Mim'in **Konuş** kipi olarak 3.3.0'da yapılır (`PLAN.md` 7.1). Ton yumuşak · dengeli · sert (hakaret yok). Aşağıdaki kurallar Konuş için geçerlidir; ekran yerleşimi o zaman kararlaştırılır.

Vird, Hıfz'ın eşlikçisidir. MİM ile aynı model yükleyiciyi ve kaynak motorunu kullanır; görevi, ekranı ve kişiliği ayrıdır (`docs/01_URUN/URUN.md`).

## Ne yapar
- Günün planını anlatır, "2 dakikayla başlayalım" der, ertelemeyi suçlamadan karşılar.
- Tekrarda yardım eder: hangi bölüm zayıf, bugün neye öncelik vermeli (Hıfz verisinden, deterministik).
- Motivasyon: hazır metinler (`motivasyon.json`) ve kullanıcıyı tanıyan kısa sözler. Ayet/hadis yalnız onaylı kaynaktan, kaynak kartıyla.
- Sohbet: canı sıkıldığında konuşabileceği sıcak bir muhatap. Bir dost, hoca veya uzmanın yerini tutmaz; ağır sıkıntı belirtisinde bunu nazikçe söyler ve yakınlarına/uzmana yönlendirir.
- Dinî soru: MİM **Tahkik**'e iletir, kaynaklı cevabı gösterir ve isterse sesli okur (`docs/05_ARAMA_MIM/MIM.md`).

## Kişilik ve dil
Kısa, saygılı, kararlı ama suçlamayan. Örnek: "Planladığımız vakit geldi. İstersen yalnızca iki dakika çalışalım." · "Daha sonra hatırlatayım mı?" · "Bugünlük ara verelim."
Yasak: imanı ölçmek, korkutmak, utandırmak, ceza puanı, seri baskısı, kaynaksız "ayet/hadis" sunmak, ibadet veya sağlık hakkında tanı koymak.

## Akış
```
girdi: metin veya bas-konuş
  bas-konuş → mikrofon (görünür gösterge) → ses algılama, en çok 120 sn (K90) → dinleme modeli → düzenlenebilir metin
niyet:
  hıfz durumu / plan  → Hıfz verisinden deterministik özet (+ model ile doğal cümle, varsa)
  dinî soru           → MİM Tahkik → kaynak kartı
  sohbet / motivasyon → model + ilgili hafıza (en çok 5 kayıt) + kişilik talimatı
  eylem önerisi       → izin listesindeki öneri (görev, plan değişikliği, hatırlatma, hafıza) → kullanıcı onayı
çıktı: metin; ses açıksa konuşma modeli ile okunur (cümle cümle, kesilebilir)
```
- Mikrofon ve hoparlör aynı anda açık tutulmaz. Kullanıcı konuşmaya başlamak için önce oynatmayı keser (düğme).
- Model yoksa: Vird hazır metinlerle ve Hıfz verisiyle çalışır; sohbet "Model gerekli" der.
- Konuşmalar telefonda saklanır, tek tek ya da toplu silinir (K83, K84). Ses kaydı geçicidir.

## Üç katmanlı düşünme (OpenAmika yaklaşımı)
1. **Hızlı cevap:** kısa, hazır veya küçük bağlamlı; anında.
2. **Derin cevap:** ilgili hafıza + Hıfz verisi + gerekirse MİM; model ile.
3. **Arka plan muhasebesi:** kullanıcının seçtiği zamanda (ör. hafta sonu), son 7/30 günün deterministik özeti ve tek küçük öneri (`HAFIZA.md`). Uygulama açılışında veya WorkManager ile; alarm anında değil.

## Davranış motoru
- Olaylar: vade, başlangıç, tamamlanma, ertele, atla, hatırlatma gösterildi, "faydalı oldu / olmadı" işareti. Uygulama dışındaki ibadet ve ezber gözlenemez; kullanıcı söylemedikçe "bilinmiyor".
- Strateji (2 dakika, dinleyerek başla, eski tekrarla başla, kısa oturum…) başına başarı/başarısızlık: hatırlatmadan sonra 30 dk içinde kayıtlı çalışma veya açık "faydalı" işareti. Belirsiz sonuç sayılmaz.
- Puan `p = (başarı + 2) / (başarı + başarısızlık + 4)` (Beta(2,2)). n < 5 ise güvenli varsayılan; n ≥ 5 ise uygun stratejiler içinde p'si yüksek olan. Kullanıcı tercihi her zaman önce gelir.
- Günde en çok bir deneme stratejisi; olumsuz geri bildirimde durur. Aynı olay bir kez sayılır. Manipülatif optimizasyon yok.

## Ses
- Dinleme: sherpa-onnx; seda-v0.2-tiny (akışlı) ve Türkçe Whisper base adayları (Görev 7.4). Dinî terimler ayrıca ölçülür.
- Konuşma: Zerre, Okur, seda-tts adayları (Görev 7.5); kullanıcı dinleyip seçer. Soru/ünlem tonlaması ve yabancı isimler zayıf olabilir; hız ve ses düzeyi ayarlı.
- Hatırlatma sesleri önceden üretilip saklanır (Görev 7.6).
- Kur'an ayeti asla konuşma modeliyle okunmaz.
