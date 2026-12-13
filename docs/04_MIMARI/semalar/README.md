# Şemalar
| Dosya | Ne | Ne zaman |
|---|---|---|
| `v1-reader.sql` | library.db v1: kitap, sayfa, içindekiler, arama dizini, konum, işaretler | Görev 2.2 |
| `v2-kitap-bilgisi.sql`, `v3-arama-dizini.sql`, `v4-pasaj.sql`, `v5-arsiv.sql` | library.db geçiş 2–5: ilim dalı ve cilt; arama dizini durumu; Defterim pasajları; kitap arşivi | Görev 2.3, 3.1, 4.1, 4.5 |
| `v6-anlam-dizini.sql`, `v7-sohbet.sql` | library.db geçiş 6–7: anlam dizini (yedeğe girmez); Mim sohbet geçmişi (yedeğe girer) | Görev 6.3, 6.5 |
| `v8-sohbet-ayn.sql` | library.db geçiş 8: sohbet kiplerine `ayn` (tablolar yeniden kurulur, veri korunur) | T.2 (K54) |
| `hifz.sql` | hifz.db v1: Kur'an metni, ezber, tekrar, plan, hatırlatma, olay, Vird hafızası | Görev 5.1 (hafıza tabloları 7.2'de kullanılır) |
| `core-draft.sql` | Uzun vadeli ortak kitap biçimi (eser, baskı, birim, metin sürümü, pasaj) | Aşama 8; taslak, üretim geçişi değildir |
| `*.schema.json` | JSON Schema 2020-12 sözleşme taslakları | İlk kullanıldıkları görevde örnek veri ve doğrulayıcı testle sabitlenir |

SQL dosyaları bu pakette SQLite 3.53 (FTS5 trigram açık) ile çalıştırılıp denendi. Çapraz alan kuralları (ör. aralık başı ≤ sonu, özet doğrulaması, işlenen ≤ toplam) uygulama katmanında da kontrol edilir.
