# Sor sınavı (sürüyor)

Doğru sayfası bilinen sorular uygulamanın gerçek arama koduna (`SorAramasi`) ve gerçek modellere sorulur. Kitaplar, sorular ve modeller depoda yoktur; `MEHAZ_SINAV` klasörü verilmezse `SorSinavi` atlanır, CI'da çalışmaz.

## Çalıştırma
- Klasörde: `kutuphane.json`, `sorular.json`, `anlam.txt` (gömme sunucusunun adresi), `eleyici.sh`.
- `kur` dosyası varken `SorSinavi.kur` kütüphaneyi kurar; yokken `SorSinavi.olc` soruları sorar, `sonuc0.json` yazar.

## İlk sonuç (26.12.2026, sunucu; telefonda ölçülmedi)
Günlük dille 36 soru, 68.847 sayfa. Çoklu soru: Dil modelinin yazdığı ek söylenişler (`e2` istemi).

| | Şimdi | Yalnız aday bulur | Eleyici de okur (sınır 0,45) |
|---|---|---|---|
| Doğru sayfa ilk 3'te | 9 | 10 | 17 |
| Doğru sayfa gösterildi | 18 | 18 | 25 |
| Yanlışlıkla "bulunamadı" | 7 | 7 | 0 |

Konu dışı 12 sorunun 10'u üçünde de "bulunamadı".

- Son sütun puanlardan hesaplandı (`Eleyici de okur` uygulama kodunda yok). Sınır aynı sorularla seçildi; soru sayısı azdır.
- Doğru sayfa listesi eksik olabilir: başka kitapta da doğru yer bulunabilir.
- 126 düz soruyla gerileme kontrolü sürüyor. Çoklu soru uygulamada açık değildir; karar bu kontrole ve kullanıcı onayına bağlıdır.
- Bulunan kusur: bir iki anlamlı kelimelik soruda (ör. "Futbolda ofsayt nedir?") Eleyici sınırı uygulanmıyor, ilgisiz yerler gösteriliyor. Düzeltilmedi.
