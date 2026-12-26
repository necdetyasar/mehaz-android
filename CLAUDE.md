# Me'haz — çalışma kuralları (Claude Code)

Bu depo **Me'haz** Android uygulamasıdır: İslami ilimler kaynak ve araştırma kütüphanesi. Dört sekme: **Araştır** (kipleri **Bul · Sor**) · **Kütüphane** · **Defterim** · **Ayarlar**.
4.0.0 ile Mim (sohbet, hafıza, ezber, ders, ses) bütünüyle kalktı (K96); geri eklenmez. İnternet yalnız kitap indirme ve yapay zekâ içindir (K100, K101).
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
- **İnternet yalnız iki iş içindir (K100, K101, kullanıcı kararı):** Şamile arşivinden kitap indirme ve kullanıcının girdiği yapay zekâ adresi. Yapay zekâya kitap sayfası ve Sor'a yazılan soru gider; **not, vurgu ve Defterim kaydı asla gitmez** (`YzGizlilikTest`). Ağ kodu yalnız `app/.../ag/Ag.kt`'dedir; başka yerde görünürse test, listede olmayan izin görünürse CI başarısız olur. Reklam, telemetri, hesap, bulut yok; okuyucuda ağ kapalıdır. API anahtarı koda, kayda ve depoya yazılmaz.
- Kitap dosyaları (`Kütüphane.html` dahil), model ağırlıkları, imza ve API anahtarları, şifreler **depoya girmez**. Testte yalnız uydurma veri.
- Kullanıcı verisini kaybetme. Şema değişikliği = geçiş (migration) + test + öncesinde yedek.
- **Modelin ürettiği metin hiçbir zaman kaynak sayılmaz.** Alıntı, ayet, hadis ve sayfa numarasını kod veritabanından getirir; model uyduramaz. Sor'un cevabında her cümlenin alıntısı kitapta aynen bulunmalıdır; bulunamayan cümle gösterilmez (K101).
- Kontrol edilmemiş OCR metni "OCR – kontrol edilmedi" etiketini taşır, doğrulanmış sayılmaz.
- Henüz çalışmayan ekran ve düğme yalnız "Önizleme · vX" etiketiyle, örnek veri yalnız "Örnek" etiketiyle görünür; örnek veri kaydedilmez, uydurma kaynak hiç gösterilmez (K42, `docs/01_URUN/URUN.md` "Görünürlük").
- Bağımlılık sürümleri sabittir; her bağımlılığın lisansı `docs/09_KAYNAKLAR.md` ve uygulama içi lisans ekranına yazılır.
- Model, kod/SQL/dosya/izin/ağ yetkisi taşımaz; yalnız arama ifadesi, verilen sayfalardan numara, alıntılı cümle ve kırık mana yazar (K101).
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
| `docs/05_ARAMA_SOR` | Bul, Sor, Tercüme, belge işleme |
| `docs/arastirma` | Eski araştırma notları (OCR, anlam araması); uygulama sözlük kullanmaz |
| `docs/07_KALITE` | Derleme, test, performans, riskler |
| `docs/08_KARARLAR.md` | Karar kaydı |
| `docs/09_KAYNAKLAR.md` | Dış projeler, modeller, lisanslar |
| `docs/VIZYON.md` | Uzak hedefler — bir görev açıkça istemedikçe okuma |
| `referans/okuyucu` | Çalışan okuyucu kodu (birebir kaynak) |
