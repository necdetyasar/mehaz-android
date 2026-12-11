-- v4: Defterim pasajları (Görev 4.1). Araştır sonucundan kaydedilen pasaj (kesit) ve onu bulan arama.
-- quote: gösterilen kesit (kesikse başında/sonunda "… "); marks: kesitte boyalı yerler "bas-son,bas-son" (son hariç);
-- terms: normalize arama terimleri, satır satır (okuyucuda boyamak için); text_revision: kaydedildiği andaki kitap metni sürümü.
-- Kişisel veri kitap silinse de korunur; bu yüzden yabancı anahtar yok.
CREATE TABLE saved_passage(id TEXT PRIMARY KEY,book_id TEXT NOT NULL,page_no INTEGER NOT NULL,quote TEXT NOT NULL CHECK(length(quote) BETWEEN 1 AND 2000),marks TEXT NOT NULL DEFAULT '',terms TEXT NOT NULL,text_revision INTEGER NOT NULL,created_at INTEGER NOT NULL,UNIQUE(book_id,page_no,quote));
