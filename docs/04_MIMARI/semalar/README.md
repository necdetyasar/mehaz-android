# Şemalar
| Dosya | Ne | Ne zaman |
|---|---|---|
| `v1-reader.sql` | library.db v1: kitap, sayfa, içindekiler, arama dizini, konum, işaretler | Görev 2.2 |
| `v2-kitap-bilgisi.sql`, `v3-arama-dizini.sql`, `v4-pasaj.sql` | library.db geçiş 2–4: ilim dalı ve cilt; arama dizini durumu; Defterim pasajları | Görev 2.3, 3.1, 4.1 |
| `hifz.sql` | hifz.db v1: Kur'an metni, ezber, tekrar, plan, hatırlatma, olay, Nida hafızası | Görev 5.1 (hafıza tabloları 7.2'de kullanılır) |
| `core-draft.sql` | Uzun vadeli ortak kitap biçimi (eser, baskı, birim, metin sürümü, pasaj) | Aşama 8; taslak, üretim geçişi değildir |
| `*.schema.json` | JSON Schema 2020-12 sözleşme taslakları | İlk kullanıldıkları görevde örnek veri ve doğrulayıcı testle sabitlenir |

SQL dosyaları bu pakette SQLite 3.53 (FTS5 trigram açık) ile çalıştırılıp denendi. Çapraz alan kuralları (ör. aralık başı ≤ sonu, özet doğrulaması, işlenen ≤ toplam) uygulama katmanında da kontrol edilir.
