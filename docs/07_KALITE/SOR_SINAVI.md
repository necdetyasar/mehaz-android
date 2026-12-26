# Sor sınavı

Doğru sayfası bilinen sorular uygulamanın gerçek arama, istek ve denetim koduna sorulur (`SorSinavi`). Kitaplar, sorular ve cevaplar depoda yoktur; `MEHAZ_SINAV` klasörü verilmezse sınav atlanır, CI'da çalışmaz.

## Yöntem
- Dört gerçek kitap, 1.224 sayfa: Kudûrî (Arapça), Minhâcü't-Tâlibîn (Türkçe), Riyâzü's-Sâlihîn ve Tahâvî akidesi (Arapça). Hepsi hazırlanmış.
- Sorular dolaylı ve günlük dille yazıldı; çoğunu bir yapay zekâ, sayfasından üretti. Bu yüzden gerçek kullanıcının sorusundan kolay olabilir.
- `istekler` `istek.json` yazar, dışarıdaki betik cevapları `yanit.json`'a alır, `denetle` sayar ve `sonuc.txt` yazar.

## Arama (26.12.2026): 260 soru, doğru sayfanın sırası
| | ilk 1 | ilk 3 | ilk 10 | ilk 30 | ilk 50 |
|---|---|---|---|---|---|
| Hazırlıkla | 85 | 154 | 212 | 251 | 255 |
| Hazırlıksız | 53 | 89 | 153 | 186 | 195 |

Soru başına yaklaşık 29 ms (sunucuda).

## Cevap (26.12.2026): `gemini-3.1-flash-lite`
| | İlk yönerge, 62 soru | **Son yönerge, 48 soru** |
|---|---|---|
| Yazılan cümle | 147 | 111 |
| Alıntısı bulunamayıp atılan | 18 | 15 |
| En az bir cümleli cevap | 59 | 46 |
| Beklenen sayfa seçilenler arasında | 46/54 | 32/40 |

- Son turda 14 soru, günlük ücretsiz hak bittiği için sorulamadı.
- Gösterilen her alıntı kitapta geçiyor. Konu dışı "Kolesterol nasıl düşer?" boş kaldı; "Köpek eğitimi" av köpeği bahsinden cevaplandı.
- Beklenen tek sayfadır; seçilen başka sayfa da çoğu kez cevabı taşıyordu.
- **Cümlelerin doğruluğu sayılmadı, okundu.** Çoğu alıntıya uyuyor; birkaçı uymuyor. Örnek: burun kanamasında "abdesti bozmaz" görüşü yazıldı, "bozar" diyen kitabın cümlesi alıntısı Latin harfiyle yazıldığı için düştü.
- Bu örnekten sonra yönergeye iki kısa kural eklendi ("Arapça harflerle", "sayfada geçmemesinden hüküm çıkarma"); **bu iki kuralla sınav yapılmadı.**
- Cevap süresi ortalama 6 saniye (ilk tur, sunucudan); arama ifadelerinin isteği buna eklenir. Telefonda ölçülmedi.

## Yapay zekâya ulaşılamayınca (26.12.2026, 4.1.2): telefondaki modelin çevirisi
260 sorudan 33'ü Hy-MT3 7B Q4_K_M ile Arapçaya çevrildi; doğru sayfanın sırası:
| | Hazırlıkla ilk 3 / 10 / 30 | Hazırlıksız ilk 3 / 10 / 30 |
|---|---|---|
| Yalnız soru | 13 / 18 / 26 | 7 / 10 / 11 |
| Soru ve çeviri tek aramada | 11 / 19 / 25 | 5 / 8 / 17 |
| **İki arama sırayla karışık (kullanılan)** | 15 / 19 / 26 | 8 / 12 / 17 |

Örnek küçüktür; hazırlıklı kitapta fark azdır, asıl fayda hazırlanmamış kitaptadır.
