-- v22: eski sorular ve aynı eserin öbür dildeki kitabı (4.2.0, K104).
-- asked: Sor'a yazılan soru ve cevabı. key: sorunun normalize yazısı; scope: aranan kitapların özeti ('' = hepsi). body: JSON, cevabın
-- dayandığı yerler (kitap, sayfa, gösterilen parça, cümleler); boşsa cevap alınamamıştır. Yer gösterilirken sayfada aynen aranır,
-- bulunamazsa gösterilmez. Yapay zekâya gönderilmez, aramada kullanılmaz.
CREATE TABLE asked(key TEXT NOT NULL CHECK(length(key) BETWEEN 1 AND 2000),scope TEXT NOT NULL,question TEXT NOT NULL,body TEXT NOT NULL,created_at INTEGER NOT NULL,PRIMARY KEY(key,scope)) WITHOUT ROWID;
-- same_work: aynı eserin öbür dildeki kitabı. NULL: uygulama adlardan bulur; '' : kullanıcı "Yok" dedi; değilse kitabın kimliği.
-- Bağlı kitap silinse de kayıt kalır (yabancı anahtar yok).
ALTER TABLE book ADD COLUMN same_work TEXT CHECK(same_work IS NULL OR length(same_work)<=64);
