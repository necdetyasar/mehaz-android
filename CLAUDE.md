# Me'haz — çalışma kuralları (Claude Code)

Bu depo **Me'haz** Android uygulamasıdır: çevrimdışı İslami ilimler kütüphanesi. Dört sekme: **Araştır** (Türkçe kitaplarda kelime araması) · **Kütüphane** · **Defterim** · **Ayarlar**.
3.0.3 ile kitap ekleme, OCR ve arama bitti. 3.1.0 ile **Mim** başladı (K81): esnek model altyapısı ve **Sor**. Mana (3.2.0), Mim'in sohbeti ve hafızası (3.3.0), ezber defteri ve hatırlatma (3.3.2) eklendi. 3.4.0 ile **Dinleme, Ses** ve **Arapça dersi** eklendi (K90). Sonraki işler kullandıkça çıkan sorunlardan gelir.
**Tek dal `main`:** yeni dal açma, işi `main`'e gönder (K77). Göndermeden önce `git pull --ff-only`.
Kullanıcı yazılımcı değildir, telefondan çalışır, Türkçe yazışır.

## Her görevde
1. `/gorev X.Y` komutuyla başlanır (veya "PLAN.md Görev X.Y'yi uygula").
2. Önce oku: bu dosya, `STATUS.md`, `PLAN.md` içinde **yalnız o görevin kartı** ve kartın `Oku:` satırındaki dosyalar. `docs/` klasörünün tamamını okuma.
3. Yalnız o görevi yap. Kartın dışına çıkma, sonraki görevin işini yapma.
4. Derle ve testleri çalıştır. Burada derleme çalışmıyorsa GitHub Actions sonucunu bekle ve kullan.
5. `STATUS.md` güncelle (ne yapıldı, ne denendi, ne açık kaldı, sıradaki görev).
6. Kullanıcıya **3–6 maddelik, Türkçe, telefonda kontrol listesi** ver. Teknik terim gerekiyorsa bir cümleyle açıkla.
7. Kartta `Zor` yazıyorsa bitirmeden önce `denetci` alt ajanına işi bağımsız kontrol ettir.
8. Kullanıcı onaylamadan sonraki göreve geçme.

## Değişmez kurallar
- Yalnız Android. Kotlin + Jetpack Compose. **Tek istisna:** okuyucu WebView'dedir (`docs/03_OKUYUCU`).
- `applicationId` ve namespace `tr.mehaz.app`; minSdk 35; yalnız arm64-v8a (test için x86_64).
- **INTERNET izni yok.** Birleştirilmiş manifestte görünürse CI başarısız olur. Uygulama hiçbir ağ çağrısı yapmaz.
- Kitap dosyaları (`Kütüphane.html` dahil), model ağırlıkları, ses/tilavet dosyaları, imza anahtarı ve şifreler **depoya girmez** (tek istisna: `res/raw/bildirim_*.ogg`, K89). Testte yalnız uydurma veri.
- Kullanıcı verisini kaybetme. Şema değişikliği = geçiş (migration) + test + öncesinde yedek.
- **Modelin ürettiği metin hiçbir zaman kaynak sayılmaz.** Alıntı, ayet, hadis ve sayfa numarasını kod veritabanından getirir; model uyduramaz.
- Kontrol edilmemiş OCR metni "OCR – kontrol edilmedi" etiketini taşır, doğrulanmış sayılmaz.
- Kur'an ayeti sentetik sesle (TTS) okunmaz.
- Henüz çalışmayan ekran ve düğme yalnız "Önizleme · vX" etiketiyle, örnek veri yalnız "Örnek" etiketiyle görünür; örnek veri kaydedilmez, uydurma kaynak hiç gösterilmez (K42, `docs/01_URUN/URUN.md` "Görünürlük").
- Bağımlılık sürümleri sabittir; her bağımlılığın lisansı `docs/09_KAYNAKLAR.md` ve uygulama içi lisans ekranına yazılır.
- Model, kod/SQL/dosya/izin/ağ yetkisi taşımaz; yalnız izin listesindeki öneri türlerini üretir.
- Çalıştırmadığın testi geçmiş gösterme. Telefonda denenmemiş şeyi "çalışıyor" deme.
- Arayüz metinleri `docs/01_URUN/URUN.md` "Adlandırma" tablosundaki adları kullanır.

## Çelişki olursa
Dur ve kullanıcıya sor. Öncelik sırası: `PLAN.md` > `docs/03_OKUYUCU` (okuyucu konusunda) > `docs/08_KARARLAR.md` > diğer belgeler.

## Dosya haritası
| Yol | İçerik |
|---|---|
| `PLAN.md` | Görev kartları; sıra ve kapsamın tek yetkili kaynağı |
| `STATUS.md` | Nerede kaldık |
| `REHBER.md` | Kullanıcı için ekran ekran özellik özeti (kod için kaynak değil) |
| `docs/01_URUN` | Ürün, gezinme, ekranlar, adlandırma |
| `docs/02_TASARIM` | Tasarım sistemi, tokenlar, logo |
| `docs/03_OKUYUCU` | Okuyucu şartnamesi, kitap biçimi, Android uyarlaması |
| `docs/04_MIMARI` | Modüller, veri, güvenlik, şemalar |
| `docs/05_ARAMA_MIM` | Arama, belge işleme; Mim (kurallar, modeller, `EKRANLAR_MIM_VIRD.md`) |
| `docs/06_HIFZ_VIRD` | Vird: ezber takibi, hatırlatma, hafıza |
| `docs/arastirma` | OCR araştırması; Mim için anlam araması notları ve Türkçe–Arapça sözlük |
| `docs/07_KALITE` | Derleme, test, performans, riskler |
| `docs/08_KARARLAR.md` | Karar kaydı |
| `docs/09_KAYNAKLAR.md` | Dış projeler, modeller, lisanslar |
| `docs/VIZYON.md` | Mim ve Vird için uzak hedefler — bir görev açıkça istemedikçe okuma |
| `referans/okuyucu` | Çalışan okuyucu kodu (birebir kaynak) |
