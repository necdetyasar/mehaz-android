# Şemalar
| Dosya | Ne | Ne zaman |
|---|---|---|
| `v1-reader.sql` | library.db v1: kitap, sayfa, içindekiler, arama dizini, konum, işaretler | Görev 2.2 |
| `v2-kitap-bilgisi.sql`, `v3-arama-dizini.sql`, `v4-pasaj.sql`, `v5-arsiv.sql` | library.db geçiş 2–5: ilim dalı ve cilt; arama dizini durumu; Defterim pasajları; kitap arşivi | Görev 2.3, 3.1, 4.1, 4.5 |
| `v6-anlam-dizini.sql`, `v7-sohbet.sql` | library.db geçiş 6–7: anlam dizini (yedeğe girmez); Mim sohbet geçmişi (yedeğe girer) | Görev 6.3, 6.5 |
| `v8-sohbet-ayn.sql` | library.db geçiş 8: sohbet kiplerine `ayn` (tablolar yeniden kurulur, veri korunur) | T.2 (K54) |
| `v9-kunye-serh.sql` … `v12-kullanici-basligi.sql` | library.db geçiş 9–12: baskı ve şerh; belge kaynağı; OCR; kullanıcı başlıkları (yedeğe girer) | 1.24.0, 2.4.0, 2.6.0, 3.0.0 |
| `v13-sayfa-duzeltmesi.sql` | library.db geçiş 13: düzeltilen ve kontrol edilen sayfalar (`page_edit`; iki kapsamda da yedeğe girer) | 3.0.3 |
| `v14-anlam-dili.sql` | library.db geçiş 14: anlam parçasının dili (`sem_chunk.lang`); eski modellerin anlam dizini silinir, yeniden taranır (yedeğe girmez) | 3.1.0 |
| `v15-hafiza.sql` | library.db geçiş 15: Mim'in hafızası (`memory`); kişisel veridir, yedeğe kullanıcı seçerse girer | 3.3.0 |
| `v16-ezber.sql` | library.db geçiş 16: ezber defteri (`hifz`, `hifz_log`; iki yedeğe de girer) ve Mim'in denediği yollar (`approach`; yalnız Hafızam seçilirse) | 3.3.2 |
| `v17-hatirlama-ders.sql` | library.db geçiş 17: eski sözlerin anlam dizini ve Arapça dersinin yeri, yanlışları | 3.4.0 |
| `v18-etiket.sql` | library.db geçiş 18: Defterim etiketleri (`tag`; iki yedeğe de girer, kayıt silinince silinir) | 3.6.0 |
| `v19-buyuk-kutuphane.sql` | library.db geçiş 19: vektör izleri (`sem_sketch`), kelime kökü dizini (`page_word`, `word_todo`) | 3.7.0 |
| `v20-uc-kip.sql` | library.db geçiş 20: Mim'in tabloları kalkar (v7, v8, v15–v17); metin kopyasız `page_fts`, `book_stat`, başlık vektörleri (`sem_head`), tercümeler (`page_tr`; iki yedeğe de girer) | 4.0.0 |
| `v21-hazirlik.sql` | library.db geçiş 21: Sor hazırlığı (`page_ask`, `ask_page`, `ask_one`); anlam dizini tabloları kalkar | 4.1.0 |
| `v22-eski-sorular.sql` | library.db geçiş 22: eski sorular (`asked`; iki yedeğe de girer) ve aynı eserin öteki dili (`book.same_work`) | 4.2.0 |
| `v23-kurtce-bekleyenler.sql` | library.db geçiş 23: Kürtçe işareti, kitabın depodaki yolu, kitap bilgisinin ve vurgunun son değişme anı (yedekte yenisi kalır); telefonda olmayan kitapların bekleyen bilgisi (`book_wait`, `toc_wait`; iki yedeğe de girer) | 4.3.0 |

SQL dosyaları bu pakette SQLite 3.53 (FTS5 trigram açık) ile çalıştırılıp denendi. Çapraz alan kuralları (ör. aralık başı ≤ sonu, özet doğrulaması, işlenen ≤ toplam) uygulama katmanında da kontrol edilir.

`v1`–`v23` dosyaları testlerle koddaki şemaya bağlıdır; silinmez ve değiştirilmez.
