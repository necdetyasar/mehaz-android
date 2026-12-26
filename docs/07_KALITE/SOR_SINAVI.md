# Sor sınavı

Doğru sayfası bilinen sorular uygulamanın gerçek arama koduna (`SorAramasi`) ve gerçek modellere sorulur. Kitaplar, sorular ve modeller depoda yoktur; `MEHAZ_SINAV` klasörü verilmezse `SorSinavi` atlanır, CI'da çalışmaz.

## Çalıştırma
- Klasörde: `kutuphane.json`, `sorular.json` (`s`, `ar`, `konu`, `dogru`), `basliklar.json`, `anlam.txt` (gömme sunucusunun adresi), `eleyici.sh`.
- `kur` dosyası varken `SorSinavi.kur` kütüphaneyi kurar.
- `SorSinavi.olc` iki kez koşulur: `dil.txt` (Dil modelinin sunucu adresi) varken bölümleri seçer (`secim.json`), yokken okur ve `sonuc0.json` yazar. İki model aynı anda belleğe sığmayabilir.

## Sonuç (26.12.2026, sunucu; telefonda ölçülmedi)
68.847 sayfa, 7.747 başlık. Doğru sayfanın listedeki yeri:

| | 3.8.0 | Bölüm seçimi yok | **4.0.0** |
|---|---|---|---|
| Günlük dille 36 soru: ilk sırada | — | 11 | **14** |
| ilk 3'te | 9 | 20 | **23** |
| ilk 10'da | — | 24 | **29** |
| yanlışlıkla "bulunamadı" | 7 | 7 | **2** |
| Düz sorulmuş 42 soru: ilk sırada · ilk 3 · ilk 10 | — | 10 · 21 · 26 | **14 · 23 · 31** |
| yanlışlıkla "bulunamadı" | — | 4 | **1** |
| Konu dışı 12 soruda "bulunamadı" | 10 | 12 | **11** |

"—": aynı ölçüyle ölçülmedi. "Bölüm seçimi yok" sütunu Dil modeli yalnız çeviri yaptığında ne olacağını gösterir.

- Sınırlar ve yöntem aynı sorulara bakılarak seçildi; başka sorularda sonuç daha düşük olabilir. Soru sayısı azdır.
- Başlıkların çoğu Şamile kitaplarından alınmış ayrı bir listedir; o kitapların sayfaları sınavda yoktur.
- Doğru sayfa listesi eksik olabilir: başka kitapta da doğru yer bulunabilir.
- Konu dışı geçen soru: "Köpek eğitimi nasıl yapılır?" (av köpeği bahisleri).
- Soru başına Eleyici yaklaşık 110 kez okur, Dil modeli üç kısa yazı yazar; telefondaki süresi bilinmiyor.
- Denenip bırakılan: çeviri ile konuyu tek istekte yazdırmak (çeviri bozuldu); yalnız Eleyici puanına göre sıralamak.
