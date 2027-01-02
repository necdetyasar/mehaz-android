# Test planı
Her aşamada yalnız o aşamada var olan özelliklerin testleri uygulanır. Her test: kimlik, cihaz/SDK, commit, girdi, beklenen/gerçek, GEÇTİ / KALDI / ENGELLENDİ. ENGELLENDİ başarı değildir. Testte yalnız sentetik veri; gerçek kitap, kişisel veri veya ses depoya girmez. Sayısal eşikler önerilen kapıdır, ölçülmüş değer değildir.

## Teknik (her aşama)
- Modül bağımlılık grafiğinde döngü ve yasak bağımlılık yok.
- İzinler yalnız `araclar/izin_denetle.sh` listesinden; uçak modunda tam yaşam döngüsü.
- Şema: her geçiş eski örnek veriyle; yabancı anahtar, işlem geri alma, çökme; ileri sürüm reddi.
- JNI: bozuk UTF-8, iptal, tekrar açıp kapatma (10 tur), bellek hatası, eşzamanlı ömür.
- Bozuk dosya: `BozukDosyaTest` (kapanmayan etiket, rastgele bozulmuş EPUB, DOCX, MD, Şamile, HTML); çökme ve takılma yok.

## Okuyucu ve kitaplar (Aşama 2)
İçe aktarma: 9 kitap / 10.647 sayfa; ikinci içe aktarmada kopya yok; yarıda kesilince tamamlanan kitaplar kalır. HTML temizliği: betik, `on*` nitelikleri, dış bağlantı silinir. Okuyucu: `OKUYUCU.md` ayar tablosunun her satırı, Arapça sağdan sola, son konum, vurgu/not, kaynaklı kopya, tema, döndürme. Referans ekran görüntüleriyle karşılaştırma.

## Arama (Aşama 3, 6)
`normalization-tests.json` tümü; I/İ; Arapça hareke; FTS sözdizimi kaçırma (enjeksiyon); alt dal başına 3, ana dal → alt dal sırası, bulgu bir kez; devamını yükle; kapsam ve filtre; silinmiş kaynak; eksik dizinde "kısmî".

## Yedek ve sistem (Aşama 4)
Tam geri yükleme; yanlış özet; eski sürüm; yarıda kesilme; izin yok; az depolama; notlar + konum + ayarlar geri geliyor. Temizlik korunan veriye dokunmuyor, kazanılan bayt doğru. Günlükte kişisel metin yok. Hata kuralları modelsiz çalışıyor; onarım önizleme–onay–geri alma.

## Sor ve modeller
| Kimlik | Beklenen |
|---|---|
| T17 | Bozuk model, özet uyuşmazlığı, disk dolu, iptal: geri alma; model yokken Bul ve okuyucu çalışır |
| T18 | JNI 10 tur yükle/iptal/kapat, düşük bellek, ısı: yerel çökme yok |
| T20 | Sor sınavı (`SOR_SINAVI.md`): doğru yer ilk 10'da; konu dışı soruda "bulunamadı" |
| T22 | Arapça hareke, I/İ, ofsetler, kaynak sürümü değişimi/silme: dizin güncel, özgün metin değişmez |

## Tercüme ve indirme
| Kimlik | Beklenen |
|---|---|
| T30 | İnternetsizken, sunucu yoğunken: sebep yazılır, çökme yok |
| T31 | İzinli olmayan adres reddedilir; `Ag.kt` dışında ağ kodu yok |
| T32 | Yarım indirme kaldığı yerden sürer, dosya değiştiyse baştan; özeti tutmayan kütüphaneye girmez |
| T34 | Anahtar başka sunucuya yönlenen isteğe eklenmez; depo adı ve anahtar günlüğe, yedeğe yazılmaz |
| T35 | Telefon modeli: sığmayan ya da açılmayan inmez; bozuk parça yeniden iner; açılırken çökerse sonraki açılış dikkatli |
| T36 | Yalnız Wi-Fi açıkken mobil ağda kitap ve model inmez, süren durur |
| T33 | Kırık manada Arapça kitabınkiyle harf harf aynı; uydurma ibare gösterilmez; sayfa değişince eski tercüme düşer |

## Görsel ve erişilebilirlik
320/360/600/840dp; dikey/yatay; açık/koyu/sepya; okuyucunun 5 teması; yazı ölçeği 1.0/1.3/2.0; TalkBack sırası, dokunma hedefi, kontrast, hareket azaltma, sağdan sola. Onaylı ekran görüntüleri altın test; farklar elle incelenir, kendiliğinden üzerine yazılmaz. Cam açık/kapalı kaydırma testi.

## Telefonda genel kontrol
Güncellemeden önce yedek; uçak modu; kitap aç/ara/not; tema; döndürme; arka plana atıp geri dön; model içe aktar, Sor, konu dışı soru; tercüme; günlükte sorun kaydı ve onarım; temizlikte veri kaybı yok; yedekten geri yükleme. Süre, boş bellek, ısı ve pil not edilir. Kullanıcı gözlemi CI kanıtından ayrı yazılır.
