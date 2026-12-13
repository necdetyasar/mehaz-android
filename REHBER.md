# Me'haz Rehberi
Uygulamanın bütün özellikleri, ekran ekran, sade dille. Bu belge senin okuman içindir; kodlama için kaynak `PLAN.md` ve `docs/`'tur.

## Kısaca Me'haz
Telefonunda çalışan, internete hiç bağlanmayan bir İslami ilimler kütüphanesi. Üç parçadan oluşur:
- **Kütüphane ve okuyucu:** Kitaplarını eklersin, eski HTML okuyucunun birebir aynısıyla okursun.
- **Müzakere:** asistanlar. **Mim** kitaplarında araştırma yapar, cevabını sayfa ve kaynağıyla verir (Tahkik · Mütalaa · Sohbet); **Vird** ezber takibi ve sesli eşlik (v2.5); **Ayn** dinî olmayan genel bilgi yardımcısı (kütüphane kaynağı değil).

Alt çubukta dört sekme vardır: **Araştır · Müzakere · Kütüphane · Menü** (1.15.1, K55).

## Sürümler (neyin ne zaman geleceği)
| Sürüm | Gelenler |
|---|---|
| v1.0 | Kitaplar, okuyucu, Lafız araması, Defterim, yedek |
| v1.5 | Hıfz sekmesi (plan, tekrar, ezber, hatırlatma) |
| v2.0 | Yapay zekâ: Hibrit ve Nakil arama, MİM |
| v2.5 | Vird: sesli sohbet, hafıza |
| v3.0 | PDF/TXT ekleme, taranmış kitaplar (OCR) |
| v3.5 | Ezber kontrolü (okumanı dinleyip hata gösterme) |

Henüz gelmemiş özellik ekranda görünmez; çalışmayan düğme olmaz.

---
## 1. Araştır
Uygulama bu ekranla açılır. Kitaplarda arama ve MİM'e soru aynı kutudandır; ne yapacağını **+** ile seçersin. Her açılışta Lafız seçili gelir. Ortada logo ve büyük "Me'haz" yazısı, altında sohbet kutusu gibi bir arama kutusu: solda **+** (arama türü, eşleşme, ilim dalı), yanında seçimini gösteren hap (ör. "Lafız · Tam ifade"), sağda **↑** (Ara).

**Arama türleri**
- **Lafız:** Yazdığını kitaplarda harfiyen arar. Türkçe ve Arapça; harekeden, ş/s gibi farklardan etkilenmez. Altında iki seçenek: *Tam ifade* (kelimeler yan yana) · *Tüm kelimeler* (aynı sayfada, sırası önemsiz). (v1.0)
- **Hibrit:** Lafız + anlam araması. "Sabır" yazınca "tahammül" geçen sayfayı da bulabilir. (v2.0)
- **Nakil:** Yorum yok; yalnız kontrolden geçen özgün pasajlar, eser başına en çok 3; "Künyeyle kopyala" ve "Kitapta aç". Otomatik kontrol, sahihlik veya fetva garantisi değildir. (1.11.0)

- **Kapsam:** İlim dalı listesi (ana dal ve alt dallar, tik ile). Hiçbiri seçili değilse bütün kitaplarda aranır. Okuyucunun üstündeki büyüteç (*Kitapta ara*) Araştır'ı yalnız o kitapla açar; bu sınır Kapsam'da "Kaldır" ile kalkar.
- **Geçmiş:** Son aramalar kutunun altında görünür; tek tek veya hepsi silinebilir, + panelinden kapatılabilir. Yalnız telefonda tutulur.

**Sonuçlar:** Alt çubuk gizlenir. Sonuçlar ilim dalına göre dizilir: ana dal başlığı (ör. Fıkıh), altında her alt dal ayrı kart (ör. Hanefî, Şâfiî); kartın içinde eser eser: eserin adı, kaç sayfada geçtiği ve en fazla üç pasaj (eşleşen kelime boyalı, sayfa numarası yanında); eserin altında "Devamı (N)" 20'şer pasaj daha getirir. Dalı belirlenmemiş kitaplar en sonda. Arama dizini henüz hazır değilse "kısmî sonuç" uyarısı çıkar. Pasaja dokununca kitap tam o sayfada, kelime boyalı açılır (altta "1 / 3" ve oklar). Okuyucuda geri: başka sayfaya geçtiysen önce bulunan sayfaya, oradan sonuçlara döner; sonuçlar ve kaydırma yerinde durur.

## 2. MİM (Araştır içinde, v2.0)
**+** panelinden MİM modunu seçince kitaplarına soru sorarsın. Kutunun altındaki hap hangi kipte olduğunu hep gösterir (ör. "MİM · Tahkik"); MİM cevabı kitap sonuç listesinden farklı görünür. Üç mod:
- **Tahkik:** Bütün kütüphanende arar, cevabı kaynaklarıyla verir. Her alıntının altında eser, müellif, cilt, sayfa ve özgün metin bulunur; dokununca kitap o sayfada açılır.
- **Mütalaa:** Tek kitapla ya da seçtiğin birkaç kitapla sohbet. "Bu bölümde ne anlatılıyor?" gibi.
- **Sohbet:** Genel konuşma. Cevaplar "Kütüphane kaynağı değil" etiketiyle gelir.

Güvenceler:
- MİM'in yazdığı alıntı, uygulama tarafından kitaptaki metinle tek tek karşılaştırılır. Tutmazsa cevap gösterilmez, yerine özgün pasaj gelir.
- Kaynak bulamazsa "yeterli destek bulunamadı" der; uydurmaz.
- Hadis hükmü veya fetva kesin hüküm diye sunulmaz.
- Cevap yazılırken "taslak" görünür, kontrol bitince kesinleşir. İstediğin an durdurabilirsin.
- Sohbetleri kaydedebilir, Defterim'e ekleyebilir, silebilirsin.

## 3. Hıfz
Hafızlık bölümü. Yapay zekâ olmadan da tam çalışır. Üstte dört bölüm: **Bugün · Ezber · Gelişim · Hafızam.**

**Kurulum (ilk açılış):** Ne kadar ezberin var, günde kaç dakika ayırabilirsin, hocanın düzeni ne (günlük yeni ders miktarı, eski tekrar dönüşü). Kur'an metnini (Tanzil) ve istediğin kârinin tilavet seslerini telefondan seçersin.

**Bugün:** Günün planı. Tek büyük düğme: "2 dakikayla başla". Altında bugünkü görevler:
- **Yeni Ders** — bugün ezberleyeceğin yer.
- **Yakın Tekrar** — son iki haftada ezberlediklerin.
- **Eski Tekrar** — eski ezberin sırayla tekrarı.
Kaçırdığın günler için üst üste bildirim gelmez; plan sakince yeniden düzenlenir.

**Ezber:** Ayetler büyük ve okunaklı (Amiri Quran). Ayetleri gizleyip ilk kelime ipucuyla ezberden okuyabilirsin. Tilavet oynatıcı:
- Her ayeti 1, 3, 5, 7 veya 10 kez tekrar,
- İki ayet arasını döngüye alma (A–B),
- Ayetler arası duraklama, hız.
Ekran kapansa da ses devam eder. Bölüm bitince kendini değerlendirirsin: **Tekrar · Zor · İyi · Kolay** (bitiremediysen *Yarım kaldı*). Uygulama buna göre o bölümü ne zaman tekrar önüne getireceğini hesaplar (FSRS). Yanlış bastıysan geri alırsın.

**Gelişim:** Son 7 ve 30 gün, ezber haritası (cüz ve sure), zorlandığın yerler. Veri azsa "Henüz yeterli veri yok" der; uydurma grafik yok.

**Hatırlatmalar:** Sen açarsan gelir. Sessiz saatlerde (varsayılan 22:00–07:00) gelmez, günde en çok 3 kez, aralarında en az yarım saat. Ertele (10/30 dk), bugün durdur veya tamamen kapat. Kilit ekranında kişisel bilgi görünmez.

**Hafızam:** Vird'in senin hakkında hatırladıkları. Her birinin ne zaman ve nereden geldiğini görür, düzeltir ya da silersin. (v2.5)

## 4. Vird
Hıfz yolculuğunda yanındaki ses. (v2.5) Hıfz ekranının sağ üstündeki düğmeyle veya telefonda uygulama simgesine uzun basarak açılır.
- **Sesli konuşma:** Düğmeye basıp konuşursun, Vird yazıya çevirir (düzeltebilirsin), cevaplar ve istersen sesli okur. Konuşurken araya girebilirsin. Her şey telefonda olur; birkaç saniye sürebilir.
- **Motivasyon:** "Planladığımız vakit geldi, iki dakikayla başlayalım mı?" gibi kısa, suçlamayan sözler. Seni ve hedeflerini hatırlar.
- **Tekrar yardımı:** Hangi bölümün zayıf olduğunu, bugün neye öncelik vermen gerektiğini söyler.
- **Sohbet:** Canın sıkıldığında konuşabilirsin. Bir dostun ya da hocanın yerini tutmaz; bunu bilir ve gerektiğinde söyler.
- **Dinî soru:** Vird cevap uydurmaz. Soruyu MİM'in Tahkik moduna gönderir, kaynaklı cevabı gösterir ve sesli okur.
- **Ayetler:** Ayetler yapay sesle okunmaz; senin eklediğin kârinin sesiyle çalınır.
- **Haftalık muhasebe:** Haftada bir, istediğin zaman, son haftanı özetler ve tek küçük öneri yapar (ör. "Akşam oturumların daha verimli, saati değiştirelim mi?"). Kabul etmezsen bir şey değişmez.
- **Hafıza:** Varsayılan kapalıdır. Açarsan Vird tercihlerini ve verdiğin sözleri hatırlar ("yarın Mülk'ü bitireceğim"). Konuşmadan bir şey öğrenmek isterse önce "Hatırlayayım mı?" diye sorar. Sağlık, ibadet veya duygu hakkında kendiliğinden bir şey kaydetmez.
- Mikrofon yalnız sen bastığında açılır; açıkken ekranda görünür.

## 5. Kütüphane
Kitapların raflarda.
- En üstte **"Kaldığın yerden devam et"**: son kitap, sayfası ve yüzde çubuğu.
- Her ilim dalı (Kur'an-ı Kerim, Tefsir, Hadis, Fıkıh… 12 ana dal, her birinin alt dalları) ayrı bir raf; yanında "Tümünü gör".
- **Kapaklar:** Bütün kitaplar aynı boy ve tasarımda (2:3). Rengi ilim dalından gelir; üzerinde eser adı, müellif, varsa cilt numarası yazar. Sen yalnız bilgileri girersin ya da önerilenleri onaylarsın; kapak kendiliğinden oluşur. Bilgiyi değiştirirsen kapak da değişir.
- Kapağa dokun: kitap kaldığın yerden açılır. Uzun bas: kitap bilgileri, düzenle, arşivle.
- Ara, filtrele, sırala.

## 6. Okuyucu
Eski `Kütüphane.html` okuyucunun birebir aynısı; aynı kod kullanılıyor.
- Üstte ve altta yüzen buzlu cam çubuklar; boş yere dokununca gizlenir.
- Üst: geri, kitap ve bölüm adı, kitapta ara, içindekiler, yer imi, **aA** (okuma ayarları).
- Alt: önceki/sonraki, sayfa kaydırıcısı, "sayfa / son" (dokununca sayfaya git).
- Kaydırarak sayfa çevirme; Arapça kitapta sağdan sola.
- **Okuma ayarları:** 5 tema (Otomatik, Kâğıt, Sepya, Gece, Siyah), Türkçe ve Arapça için ayrı yazı boyutu, satır aralığı, yazı kalınlığı, kenar boşluğu, hizalama, kaydırma yönü, kopyalarken kaynak ekleme, ekran açık kalsın.
- **Metin seçince:** sarı/yeşil/pembe vurgu, not, kaynaklı kopyala ("— Kitap adı, s. 45"); v2.0'dan sonra "MİM'e sor".
- İçindekiler, dipnotlar, ilgili yazılar, kitapta arama ("3 / 17" ile eşleşmeler arası gezinme).
- Kapatıp açınca aynı sayfadan devam.

## 7. Menü
- **Defterim:** Menünün en üstünde büyük bir kart. Notlar, Vurgular, Yer İmleri, Pasajlar ve (v2.0) MİM araştırmaların tek yerde; kitaba göre gruplu. Ara, sırala; dokununca tam yerine gider (vurguya kayar, geri tuşu Defterim'e döner). Pasajları Araştır sonuçlarındaki kaydet simgesiyle eklersin. Metin veya Markdown dosyası olarak dışa aktarabilirsin. Kitap silinse bile notların kalır; kitabın metni değiştiyse kayıtta "konum belirsiz" yazar.
- **Görünüm:** Uygulama teması (açık, koyu, sepya, sistem), yazı büyüklüğü, cam efektini kapatma, hareketleri azaltma.
- **Yönetim:**
  - *Kitap Ekle* — v1.0'da Kütüphane.html; v3.0'da PDF ve TXT. Her kitap eklenince yeşil tik, eklenemezse kırmızı çarpı ve sebebi. Kitap silmek için Kütüphane'de kapağa uzun bas › "Kitabı sil"; o kitaptaki notları da silmek istersen onayda işaretlersin, yoksa saklanır.
  - *Model Merkezi* (Müzakere › menü › ⚙ Ayarlar › model sayfaları) — yapay zekâ modellerini eklersin, test edersin, etkinleştirirsin, önceki modele dönersin, silersin. Telefonun belleğini, pilini, ısısını gösterir; sığmayan modeli yüklemez, sebebini rakamlarla söyler. Dil modeli bölümü 1.8.0'dan beri çalışır; diğer modeller v2.0–v2.5.
  - *İşlem Merkezi* — kitap işleme adımları ve ilerlemesi; duraklat, sürdür, iptal. (v3.0)
  - *Kaynak Kalitesi* — taranmış kitaplarda şüpheli sayfalar. (v3.0)
  - *Yedek* — Kişisel (notlar, işaretler, ayarlar; küçük) veya Tam (bütün kitaplar dahil) yedek al; yedekten geri yükle. *Depolama* — kitapların, arama dizininin, notların ve kopyaların ne kadar yer kapladığı; telefondaki boş yer. Geri yüklemeden önce ne olacağını gösterir, mevcut veriyi önce yedekler.
- **Sistem:** Uygulamanın sağlık durumu (v1.0: Sağlık, Cihaz, Veritabanı denetimi, Temizlik, Kayıtlar; menüde gerçek sorun varsa "N sorun" yazar). Gerçek bir sorun varsa sebebini ve güvenli çözümünü gösterir (ör. "Arama dizini bozuk, yeniden kurayım mı?"); onaylamadan hiçbir şey yapmaz. Gereksiz geçici dosyaları temizler, kişisel verine dokunmaz.
- **Hakkında:** Sürüm, kullanılan bütün açık kaynak bileşenlerin ve modellerin lisansları, Tanzil bildirimi, gizlilik.

## Yapay zekâ modelleri (v2.0 ve sonrası)
Uygulamanın içinde model gelmez; dosyalarını sen telefona indirip Model Merkezi'nden eklersin. Plandaki adaylar (telefonda denenip en iyisi seçilecek):
| İş | Model |
|---|---|
| MİM ve Vird'in beyni | Gemma 4 E4B veya Qwen3.5 4B |
| Anlam araması ve Vird'in hafızası | EmbeddingGemma |
| Türkçe dinleme | seda-v0.2-tiny veya Türkçe Whisper |
| Türkçe konuşma | Zerre, Okur veya seda-tts (sen dinleyip seçersin) |
| Ezber kontrolü | FastConformer-Quran veya Tilawi |
Telefonun RAM'i büyüdükçe daha büyük model kullanılabilir; kod değişmez.

## Gizlilik
İnternet izni yoktur. Kitapların, notların, sohbetlerin, Vird'in hafızası ve modeller yalnız telefonunda durur; buluta gitmez. Yedeği nereye alacağını sen seçersin.

## Senden beklenenler
| Ne zaman | Ne |
|---|---|
| Görev 0.2 | İmza anahtarını GitHub'a ekleme (adım adım anlatılacak) ve iki yere yedekleme |
| Görev 1.3 | Ekran tasarımını beğenip onaylama |
| Görev 2.2 | Kütüphane.html dosyasını telefonda seçme |
| Görev 5.1–5.3 | Tanzil Kur'an metni, tilavet sesleri, hocanın düzeni |
| Görev 5.6 | Motivasyon metinlerini okuyup onaylama |
| Görev 6.1 | İki model dosyasını indirip verme |
| Görev 7.5 | Ses adaylarını dinleyip seçme |
| Görev 10.2 | Ezber kontrolünü hocanla deneme |
