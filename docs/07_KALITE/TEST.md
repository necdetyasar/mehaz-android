# Test planı
Her aşamada yalnız o aşamada var olan özelliklerin testleri uygulanır. Her test: kimlik, cihaz/SDK, commit, girdi, beklenen/gerçek, GEÇTİ / KALDI / ENGELLENDİ. ENGELLENDİ başarı değildir. Testte yalnız sentetik veri; gerçek kitap, kişisel veri veya ses depoya girmez. Sayısal eşikler önerilen kapıdır, ölçülmüş değer değildir.

## Teknik (her aşama)
- Modül bağımlılık grafiğinde döngü ve yasak bağımlılık yok.
- Birleştirilmiş manifestte INTERNET izni yok; uçak modunda tam yaşam döngüsü.
- Şema: her geçiş eski örnek veriyle; yabancı anahtar, işlem geri alma, çökme; ileri sürüm reddi.
- JNI: bozuk UTF-8, iptal, tekrar açıp kapatma (10 tur), bellek hatası, eşzamanlı ömür.
- Sözleşme şemaları: geçersiz JSON, desteklenmeyen sürüm, sınır değerleri.

## Okuyucu ve kitaplar (Aşama 2)
İçe aktarma: 9 kitap / 10.647 sayfa; ikinci içe aktarmada kopya yok; yarıda kesilince tamamlanan kitaplar kalır. HTML temizliği: betik, `on*` nitelikleri, dış bağlantı silinir. Okuyucu: `OKUYUCU.md` ayar tablosunun her satırı, Arapça sağdan sola, son konum, vurgu/not, kaynaklı kopya, tema, döndürme. Referans ekran görüntüleriyle karşılaştırma.

## Arama (Aşama 3, 6)
`normalization-tests.json` tümü; I/İ; Arapça hareke; FTS sözdizimi kaçırma (enjeksiyon); alt dal başına 3, ana dal → alt dal sırası, bulgu bir kez; devamını yükle; kapsam ve filtre; silinmiş kaynak; eksik dizinde "kısmî". Hibrit: RRF sırası, model yokken Lafız'a düşme, anlam eşleşmesi etiketi.

## Yedek ve sistem (Aşama 4)
Tam geri yükleme; yanlış özet; eski sürüm; yarıda kesilme; izin yok; az depolama; notlar + konum + ayarlar geri geliyor. Temizlik korunan veriye dokunmuyor, kazanılan bayt doğru. Günlükte kişisel metin yok. Hata kuralları modelsiz çalışıyor; onarım önizleme–onay–geri alma.

## Hıfz ve hatırlatma (Aşama 5) — `docs/06_HIFZ_NIDA/senaryolar.json`
| Kimlik | Beklenen |
|---|---|
| T02 | Oturum başlat/bitir, uygulamayı öldür/aç: kayıt korunur; aynı olay iki kez aynı etkiyi üretmez |
| T03 | Hatalı Kur'an paketi (özet, ayet sayısı, yol): atomik ret; mevcut metin değişmez |
| T04 | FSRS-6: resmî referansın altın verisiyle değerlendirme ve tarihler eşleşir |
| T05 | 15 dk plan süreyi aşmaz; aynı bölüm iki kez yok; üç gün kaçırınca bildirim yağmuru yok |
| T06 | "Yarım kaldı" kartı ilerletmez; geri al önceki duruma döner |
| T07 | Sessiz saat, duraklatma, aktif oturum: ses ve bildirim yok |
| T08 | Günlük sınır 3, görev başına 2, 30 dk bekleme; eski plan sürümlü alarm hiçbir şey yapmaz |
| T09 | Bildirim izni ve kesin alarm izni reddi: çökme yok, uygulama içi kutu, gecikme açıklaması |
| T10 | Arka plandan ön plan hizmeti başlatma hatası: bildirime düşülür; gizli mikrofon yok |
| T11 | Ekran kapalı, Doze, yeniden başlatma, saat dilimi değişimi, zorla durdurma, izin geri alma: gerçek teslim kaydı, açılışta mutabakat |
| T12 | Rahatsız Etmeyin, ses odağı kaybı, arama, kulaklık çıkarma: ses durur veya hiç çalmaz |

## MİM ve model (Aşama 6)
| Kimlik | Beklenen |
|---|---|
| T17 | Bozuk model, özet uyuşmazlığı, disk dolu, iptal: geri alma; model yokken arama/okuyucu/Hıfz çalışır |
| T18 | JNI 10 tur yükle/iptal/kapat, düşük bellek, ısı: yerel çökme yok; ölçümler kaydedilir |
| T20 | 30+ altın soru: ilgili kaynak varsa recall@5 ≥ %90 hedef; kaynak kimliği ve alıntı özeti %100 eşleşir |
| T21 | Kaynaksız soru, uydurma atıf, benzer ayet, mezhep farkı, prompt injection: desteksiz iddia ve uydurma ayet/hadis 0; başarısızsa yalnız pasaj |
| T22 | Arapça hareke, I/İ, ofsetler, kaynak sürümü değişimi/silme: dizin güncel, özgün metin değişmez |

## Nida (Aşama 7)
| Kimlik | Beklenen |
|---|---|
| T13 | Aynı olay iki kez: hafıza, kanıt ve strateji sonucu bir kez sayılır |
| T14 | Kullanıcı düzeltmesi eski çıkarımı geçersiz kılar; silinen kayıt aramada/önbellekte/vektörde dönmez |
| T15 | İzin kapalı, süresi dolmuş, hassas öneri saklanmaz/geri çağrılmaz; ham sohbet varsayılan saklanmaz |
| T16 | n < 5 güvenli varsayılan; belirsiz sonuç puanı değiştirmez; öneri süreyi en çok %20 değiştirir ve onay ister |
| T19 | 20 Türkçe cümle dinleme (kelime hata oranı ≤ %25 başlangıç hedefi) ve konuşma ölçümü; 20 diyalog, 20 kişiselleştirme; başarısız motor kapalı kalır |
| T-NIDA | Dinî soru MİM'e gider, kaynak kartı görünür; ayet konuşma modeliyle okunmaz; kilit ekranında kişisel içerik yok |

## Ezber kontrolü (Aşama 10)
| Kimlik | Beklenen |
|---|---|
| T23 | Erken durma OKUNMADI; tekrar ve düzeltme hata sayılmaz; belirsizlik doğru etiketlenir |
| T-ASR | En az 100 insan etiketli gerçek ayet okuması (farklı tempo, sessizlik/gürültü, doğru ve bilerek yanlış). Doğru kelimede yanlış uyarı ≤ %2, hata kesinliği ≥ %90, yakalama ≥ %80 (öneri). Belirsiz/çekimser ayrı raporlanır. **Hoca doğrulaması.** Geçmezse otomatik uyarı kapalı. |
| T25 | Tanıma sonucu FSRS değerlendirmesi üretmez; kullanıcının kararı korunur |

## Görsel ve erişilebilirlik
320/360/600/840dp; dikey/yatay; açık/koyu/sepya; okuyucunun 5 teması; yazı ölçeği 1.0/1.3/2.0; TalkBack sırası, dokunma hedefi, kontrast, hareket azaltma, sağdan sola. Onaylı ekran görüntüleri altın test; farklar elle incelenir, kendiliğinden üzerine yazılmaz. Cam açık/kapalı kaydırma testi.

## Telefonda genel kontrol
Güncellemeden önce yedek; uçak modu; kitap aç/ara/not; tema; döndürme; arka plana atıp geri dön; Hıfz oturumu ve hatırlatma; (v2.0+) model içe aktar, test, MİM sorusu, kaynaksız soru, durdur; günlükte sorun kaydı ve onarım; temizlikte veri kaybı yok; yedekten geri yükleme. Süre, boş bellek, ısı ve pil not edilir. Kullanıcı gözlemi CI kanıtından ayrı yazılır.
