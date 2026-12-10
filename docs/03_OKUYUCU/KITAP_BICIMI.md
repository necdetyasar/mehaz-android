# Kitap biçimi ve Kütüphane.html içe aktarma
Kullanıcının `Kütüphane.html` dosyası 9 kitap, toplam **10.647 sayfa** içerir. Dosya telefonda dosya seçiciyle içe aktarılır. **Depoya, sohbete veya test verisine konmaz**; geliştirme `referans/okuyucu/demo.html` içindeki uydurma veriyle yapılır (aynı biçim).

## Yapı
- `<script type="application/json" id="meta">`: kitap listesi.
- `<script type="text/plain" id="d-{id}-{parça}">`: Base64 → zlib (Java `Inflater`, varsayılan başlıklı) → UTF-8 JSON.
- Parça = `[[sayfaNo, bloklar], …]`; sayfa sırası `i` için parça `i / ch`.

meta alanları: `id, title, ar, author, lang(tr|ar), hue, ch(parça boyu), nums(sayfa numaraları, artan), toc[[düzey 1–5, başlık, sayfaNo]], ns(aramaya girmeyen sayfa numaraları)`; isteğe bağlı `unit` (“yazı”, “bölüm”), `at` (sayfa başlıkları). Sayfa numarası 1’den başlamak zorunda değildir (bir kitap 560’tan başlar).

## Blok türleri `[tür, içerik]`
| Tür | Anlam | Aramaya girer |
|---|---|---|
| p | paragraf (`\u0001…\u0002` arası kalın) | evet |
| q | soru | evet |
| h, h1, h2, h3 | başlık | evet |
| H | zengin HTML | evet (etiketler ve dipnot numaraları atılır) |
| M | yazı künyesi | hayır |
| F | dipnotlar (HTML) | hayır |
| R | ilgili yazılar (virgüllü sayfa no) | hayır |
| r | ayraç | hayır |
| x | “Arapça metin okunamıyor” yer tutucusu | hayır |

## Güvenlik temizliği (H ve F, içe aktarmada)
İzinli etiketler: `div p span i b em strong u s sub sup br blockquote aside h1 h2 h3 h4 h5 ul ol li a details summary table tbody tr td th mark img`.
İzinli nitelikler: `class id dir lang role tabindex aria-hidden aria-label data-n data-hz data-t data-mk width alt`; `style` yalnız `--lv:<sayı>`; `a[href]` yalnız `#`; `img[src]` yalnız `data:image/png|jpeg|gif|webp`. Diğer her şey (script, on* nitelikleri, dış bağlantı) silinir.

## İçe aktarma kuralları
- Akışla ve kitap kitap işlenir; her kitap tek veritabanı işlemidir. Yarıda kalırsa tamamlanan kitaplar kalır, yarım kitap geri alınır.
- Aynı dosya tekrar seçilirse (SHA-256) kopya kitap oluşmaz; kullanıcı notları korunur.
- Bloklar değiştirilmeden saklanır (vurgu konumları blok sırasına ve UTF-16 offsetine bağlıdır).
- Kabul: 9 kitap, 10.647 sayfa; rapor kitap başına sayfa sayısını gösterir.

PDF, TXT ve OCR ile eklenen kitaplar da sonradan bu biçime dönüştürülür; böylece tek okuyucu olur.
