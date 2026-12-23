# Vird'in hafızası
> **K87 (3.3.2):** açık söz ve hedef sormadan yazılır ("Geri al" ile silinir), öbür türler sorulur. `approach` tablosu Mim'in denediği yolun tutup tutmadığını sayar; sonucu yalnız kullanıcının işareti belirler.
> **K84 (3.3.0):** Mim'de (eski adı Konuş) kurulan bölüm: `memory` tablosu (şema v15), türler hedef · söz · sevdiği · zorlandığı · kendisi. Öneriyi model değil kural çıkarır (`KonusKurallari.oneri`), kayıt kullanıcının kendi cümlesidir, kartla onaylanır. Hafıza küçükken puanlı geri çağırma yapılmaz: son hedef, söz ve bilgiler (en çok 14) konuşmanın başında verilir. Olay kaydı, haftalık muhasebe, usul katmanı ve Hıfz bağı yapılmadı (3.3.1 ve sonrası).
Ana referans **OpenAmika** (github.com/zeekk0/OpenAmika, kod MIT). Oradan alınan: kanıta dayalı uzun süreli hafıza (BM25 + anlam vektörü), üç katmanlı düşünme, arka plan muhasebesi, hafıza çıkarımı. Alınmayan: Python/Windows çalışma ortamı, Live2D avatar, ses ve görsel varlıklar (ayrı ve kısıtlı lisanslı), kamera, akıllı ev, sunucular.

**Görev 7.2a:** OpenAmika'yı belirli bir commit'te sabitle; LICENSE ve `brain/` altındaki hafıza, çıkarım ve muhasebe kodunu ve testlerini oku; dosya adlarını doğrulamadan varsayma. Kotlin karşılığını davranış eşitliği testleriyle yaz (birebir port zorunlu değil). Kopyalanan veya uyarlanan her parça için lisans bildirimi. Not: OpenAmika büyük modeller (27B+) önerir; 12 GB telefonda hafıza çıkarımı zayıf kalabilir, bu yüzden çıkarım varsayılan kapalı ve kullanıcı onaylıdır. Büyük RAM'li cihazda kalite artar.

Ek fikir (ashira-memory): hafıza yalnız bilgileri değil ilişkiyi de tutar — verilen sözler ("yarın Mülk suresini bitireceğim"), ortak konular, tekrarlayan zorluklar.

## Katmanlar
| Katman | İçerik | Ömür |
|---|---|---|
| Çalışma | Son birkaç konuşma turu, etkin görev | Oturum |
| Olay | Çalışma başladı/bitti, ertele, tercih bildirdi, geri bildirim | Süreli (düşük değerli olanlar) |
| Anlam | Onaylı tercih ve hedefler ("sabah çalışmayı seviyorum") | Kalıcı, kullanıcı silene kadar |
| Usul | İşe yarayan stratejiler | Kalıcı, istatistiğe bağlı |
| İlişki | Verilen sözler, ortak konular | Süreli / tamamlanınca kapanır |
| Hıfz | Ezber durumu (Hıfz tablolarından okunur, kopyalanmaz) | — |

Dinî kaynaklar kişisel hafıza değildir.

## Kayıt
`id, tür, anahtar, değer, köken, kanıtlar, izin kapsamı, durum, güven, oluşturma, güncelleme, son kullanım, bitiş, yerine geçtiği`.
Köken: `KULLANICI_ONAYLI` > `KULLANICI_SÖYLEDİ` > `GÖZLEM` > `ÇIKARIM`. Onaylı bilgi gözlemden üstündür; çıkarım olasılık ve örneklem sayısıyla tutulur.

## Yazma
1. Olay UUID ve şema ile kaydedilir; aynı UUID ikinci kez yazılmaz.
2. Sayısal olayları deterministik çıkarıcı işler. Model yalnız JSON **öneri** üretir; ham sohbetten bilgi çıkarma ayrı izinle açılır ve her öneri "Hatırlayayım mı?" kartıyla onaylanır. Kanıtı olmayan öneri reddedilir.
3. Anahtar normalize; tekrar ve çelişki kontrolü. Kullanıcı düzeltmesi eski çıkarımı geçersiz kılar (eski kayıt "yerine geçildi").
4. İşlem içinde: hafıza + kanıt bağı + giden kutusu. Kalıcı tercih kendiliğinden silinmez.
5. Hassas konular (sağlık, ibadet durumu, duygu durumu) kullanıcı açıkça söyleyip onaylamadıkça yazılmaz; tanı ve yorum hiç yazılmaz.

## Geri çağırma
```
filtre: amaç/izin kapsamı, durum ETKİN, süresi dolmamış
ilgi = BM25 (+ EmbeddingGemma kosinüs, model varsa) → [0,1]
güncellik = exp(−gün/90)
puan = 0.45·ilgi + 0.25·güven + 0.15·güncellik + 0.15·öncelik
eşik 0.45, en çok 5 kayıt, ~1.200 belirteç
hedefler ve izinler her zaman tam anahtarla okunur
```
Eşikler başlangıç değeridir, doğruluk ölçümü değil. Kullanıcıya "bunu neden hatırladım" gösterilebilir.

## Muhasebe (haftalık)
Kullanıcının seçtiği zamanda son 7/30 gün deterministik özetlenir; **tek küçük öneri** (oturum süresi, zaman, yöntem) gerekçe ve kanıtlarla. Günlük süre değişikliği en çok %20; oturum 2–30 dk aralığında; hedef artırımı yalnız onayla. Önceki önerinin etkisi değerlendirilir; örneklem küçükse kesinlik iddia edilmez. Model yalnız metni güzelleştirir.

## Hafızam ekranı ve silme
Her kayıt: ne, ne zaman, nereden (kanıt), güven; düzelt / sil. Silme: kayıt + kanıt bağları + türetilmiş özet/vektör/önbellek; içeriksiz iz (tombstone) aynı olaydan yeniden üretimi engeller. "Hepsini unut" iki adımlı onayla. SQLite'ın fiziksel kopyaları için güvenli silme ve VACUUM politikası. Hafıza Android yedeğine girmez; Me'haz yedeğine kullanıcı seçerse girer.

## Testler
Aynı olay iki kez, çelişki, eski kayıt, izin kapalı, hassas öneri, silinmiş kanıt, eşik, model yok, geçiş. (`docs/07_KALITE/TEST.md` T13–T16)
