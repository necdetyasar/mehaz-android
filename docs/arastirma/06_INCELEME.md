# İnceleme: baştan sona Me'haz (23.12.2026, 3.4.1)

Yalnız öneridir; hiçbiri onaylanmadan kodlanmaz. Kod okunarak ve internet araştırmasıyla yazıldı. Telefonda ölçülmeyen şey ayrıca söylenir.

## 1. Ekranlar, kullanıcı gözüyle

| Ekran | İyi olan | Eksik | Olmasa da olur |
|---|---|---|---|
| Araştır | Tek kutu; Bul ve Sor aynı düzende; "bulunamadı" açık söylenir | İlk kez açan ne yazacağını bilmez: boşken üç örnek soru. Bulunan yerlerin hepsini Defterim'e topluca kaydetme | |
| Mim | Tek karakter, hafıza onayla, söz takibi | Son mesajı düzeltip yeniden sorma; cevabı beğenmeyince yeniden yazdırma; konuşmaya ad verme | |
| Sesli konuşma | Dokun, konuş, dinle | Okuma hızı (yavaş, normal, hızlı) | |
| Dersler | Kural ve doğru cevap kodda, model uyduramaz | Ders sayısı 10; yanlışların kendiliğinden tekrar sorulması; İngilizce | |
| Kütüphane | Raflar, kapaklar, süzgeç, arşiv | "Kaldığın yer": en son okunan kitaba tek dokunuş | |
| Okuyucu | Vurgu, not, Mana, içindekiler, özgün sayfa | Türkçe metni sesli dinleme (Arapça ibare ve ayet atlanır); iki kitabı ya da şerhle metni yan yana açma | |
| Kitap ekleme, Kontrol et | Sırayla ekleme, OCR etiketi, düzeltme | Güveni en düşük sayfadan başlama | |
| Defterim | Notlar, vurgular, pasajlar, dışa aktarma | Hepsinde birden arama; notlara etiket | |
| Ezber defteri | Bugün, Değerlendir, hoca günleri | Haftalık özet (kaç gün, kaç sayfa); ezberden okuyunca telefonun dinlemesi | |

## 2. Ayarlar

| Sayfa | Öneri |
|---|---|
| Görünüm | Yeterli. |
| Bildirimler | "Deneme" kalkabilir; hatırlatma vaktinde geliyorsa işi bitti. |
| Modeller | "Karşılaştır" yalnız aynı türden iki model varken görünsün. |
| Arama | Kitap taramasına "Yalnız şarjda". |
| Yedekleme | Kendiliğinden yedek (haftada bir, seçilen klasöre). Bugün yedek yalnız elle alınıyor; telefon kaybolursa son elle alınan yedekten sonrası gider. Bildirim sesi seçimi yedeğe girmiyor, girmeli. |
| Depolama | Yeterli. |
| Bakım | Kullanıcının işi az; sorun yoksa tek satır "Sorun yok" yeter, gerisi "Ayrıntı"da. |
| Hakkında | Yeterli. |
| Yeni: Kilit | Mim'le konuşmalar kişisel. Parmak izi kilidi yalnız Mim ve Hafızam için. |

## 3. Pil ve hız

Bugün nasıl çalışıyor:
- Model kullanılmazken bellekte tutulmaz: 3 dakika boş kalınca kapanır.
- Kitap taraması pil %30'un altında ve güç tasarrufunda durur, 38 derecede yavaşlar, 40 derecede bekler, 37'de sürer.
- Okuma, arama ve ezber defteri model çalıştırmaz; sürekli arka plan işi yoktur, hatırlatma telefonun alarmıyla gelir.
- Pili asıl yiyen üç iş: Mim'le uzun konuşma, ilk kitap taraması, taranmış kitabın okunması (OCR). Telefonda saat başına düşüş **ölçülmedi**.

Yapılabilecekler, etkisine göre:
1. **Pil tasarrufu ayarı** (Ayarlar › Modeller): Mim daha az çekirdekle ve kısa cevapla çalışır, tarama yalnız şarjda yapılır. Telefonun güç tasarrufu açılınca kendiliğinden devreye girer.
2. **OCR soğurken telefonu uyanık tutmasın.** Kitap taramasında bu var, OCR'da yok (`IceAktarmaHizmeti.kt`).
3. **Pil ölçümü:** Kayıtlar'a Mim, tarama ve OCR için kullanılan süre ve pil düşüşü yazılsın; tahmin yerine sayı olsun.
4. **Açılış ve boyut:** kod küçültme (R8) kapalı, açılış profili yok. İkisi açılışı hızlandırır. R8 yanlış yapılırsa uygulamayı bozabilir; ayrı denenmeli.
5. **Uzun listeler:** Konuşmalar, Hafızam ve raflar bütün satırları birden çiziyor. Yüzlerce kayıtta takılabilir; görünen kısım çizilmeli.
6. **Ekran kartı (GPU):** llama.cpp bu telefonun Adreno 750'sini destekliyor. Kazanç belirsiz: bir kaynak okumada bazen 1,7 kat hızlı, bazen 2 kat yavaş diyor. Ancak telefonda ölçülerek karar verilir.
7. **Yardımcı model (MTP), denendi, alınmadı:** internette 1,5–1,7 kat hız yazıyor (ekran kartında). Burada işlemcide Türkçe iki soruda ölçüldü: 8,35 ve 7,0 parça/sn yerine 6,8–7,7. Tahminlerin üçte biri tuttu.

## 4. Yazılımcı gözüyle

Sağlam: internet izni yok; model kaynak uyduramaz (metni kod veritabanından getirir); her sürüm derleme ve testten geçer; şema değişikliği geçişli ve yedekli; motor modelden bağımsız.

Zayıf:
- 3.3.3'ten beri sürümler telefonda madde madde denenmedi. En büyük risk budur; yeni özellikten önce gelir.
- Ekranların otomatik testi yok; testler kuralları ve veritabanını sınıyor.
- Sor'un isabeti 946 kısa metinle ölçüldü, gerçek kütüphaneyle değil.
- Sor'da bulunan yerleri yeniden sıralayan model yok; isabeti en çok artıracak iş bu olabilir. jina-reranker-v3 (397 MB) aday ama lisansı ticari olmayan kullanımla sınırlı ve asıl llama.cpp yerine kendi sürümünü istiyor; bge-reranker-v2-m3 öbür aday. Denenmeden girmez.

## 5. Yeni imkânlar

- **İngilizce dersi:** yeni model gerekmiyor. Ses modeli İngilizce cümleyi okudu, Arapça dinleme modeli aynı cümleyi kelimesi kelimesine yazdı (bir cümle, sunucuda). Dersin iskeleti hazır; ders metinleri yazılacak.
- **Ezberi dinleyip kontrol:** artık telefona sığan açık modeller var. `quran-asr-small` 36 MB, MIT lisanslı, bizim ses motorumuzla çalışıyor; kendi belgesinde kelime hatası genelde %4,5, telefon kaydında %10,5. Yalnız harfleri yazar: atlanan ve değişen kelimeyi bulur, hareke ve tecvid hatasını **bulamaz**. Hareke için 651 MB'lık ayrı model (`muaalem`, MIT) var. Doğru sayfa metni için güvenilir bir mushaf metni eklenmesi gerekir. Sonuç hocanın yerine geçmez; "şu kelimeye bak" der.
- **Dil modeli:** Türkçe ve Arapçada telefona sığan, bugünkünden açıkça iyi olduğu ölçülmüş yeni model bulunmadı. Yenisi çıkınca dosyayı eklemek yeter.
- **Ana ekran aracı (widget):** bugünkü tekrar ve kaldığın kitap.

## 6. Önerilen sıra

**A — 3.5.0, sağlamlık:** Pil tasarrufu ve "Yalnız şarjda"; OCR soğurken uyku; pil ölçümü; uzun listeler; kendiliğinden yedek (bildirim sesi dahil); Mim kilidi; "Deneme"nin kalkması, "Karşılaştır"ın gizlenmesi.
**B — 3.5.0, günlük kullanım:** kaldığın yer; örnek sorular; Mim'de mesajı düzeltme ve yeniden yazdırma; okuma hızı; Defterim'de tek arama; ezber haftalık özeti.
**C — 3.6.0, öğrenme:** İngilizce dersi; derslerde yanlışların tekrarı; ezberini dinleyip kontrol.
**D — ölçmeden karar verilmez:** GPU, sonuç sıralayıcı, R8.
**Yapılmasın:** bulut hesabı, sosyal akış, puan ve rozet, sürekli dinleyen mikrofon, Mim'in fetva vermesi.

## Kaynaklar
- MTP: https://dev.to/gde/do-drafters-work-on-small-models-gemma-4-e2b-and-e4b-on-two-small-gpus-1b4g
- GPU: https://github.com/ggml-org/llama.cpp/blob/master/docs/backend/OPENCL.md · https://github.com/Zrald1/Snap-llm-phone/blob/master/RESEARCH.md
- Ezber: https://huggingface.co/Abdou/quran-asr-small · https://huggingface.co/Synthesium/quran-recitation-v2-onnx
- Pil: https://developer.android.com/develop/background-work/background-tasks/optimize-battery
- Sıralayıcı: https://huggingface.co/jinaai/jina-reranker-v3-GGUF
- Hıfz uygulamaları: https://apps.apple.com/app/id1391009396
