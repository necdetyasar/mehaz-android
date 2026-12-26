-- v21: Sor soruyu yapay zekâya sorar, cevabı kitaplardan alır (4.1.0, K101). Telefondaki modeller kalktığı için anlam dizini de kalkar.
DROP TRIGGER page_word_del;
DROP TABLE sem_head;
DROP TABLE sem_sketch;
DROP TABLE sem_index;
DROP TABLE sem_chunk;
DROP TABLE sem_gen;
-- Akıcı tercüme kalktı; yalnız kırık mana saklanır.
DELETE FROM page_tr WHERE view='akici';
-- page_ask: sayfanın cevapladığı sorular (hazırlık). Yapay zekâ yazar, yalnız aramada kullanılır, kaynak olarak gösterilmez. body: her
-- satırda bir soru; boşsa sayfa hazırlanmış ama sorusu yoktur. source: sayfa metninin SHA-256'sı; metin değişince satır silinir ve
-- sayfa yeniden hazırlanır. Kitap silinse de kalır (yabancı anahtar yok).
CREATE TABLE page_ask(book_id TEXT NOT NULL,page_no INTEGER NOT NULL,source TEXT NOT NULL CHECK(length(source)=64),body TEXT NOT NULL,created_at INTEGER NOT NULL,PRIMARY KEY(book_id,page_no)) WITHOUT ROWID;
-- Bu soruların kökleri, page_word gibi türetilmiş. ask_page: sayfanın bütün soruları (rowid = page.id). ask_one: tek tek
-- (rowid = page.id * 32 + sıra). İkisini de word_todo sırası yazar.
CREATE VIRTUAL TABLE ask_page USING fts5(text,content='',contentless_delete=1,tokenize='unicode61');
CREATE VIRTUAL TABLE ask_one USING fts5(text,content='',contentless_delete=1,tokenize='unicode61');
CREATE TRIGGER page_ask_ins AFTER INSERT ON page_ask BEGIN INSERT OR IGNORE INTO word_todo SELECT id FROM page WHERE book_id=new.book_id AND no=new.page_no; END;
CREATE TRIGGER page_word_del AFTER DELETE ON page BEGIN DELETE FROM page_word WHERE rowid=old.id; DELETE FROM ask_page WHERE rowid=old.id; DELETE FROM ask_one WHERE rowid BETWEEN old.id*32 AND old.id*32+31; DELETE FROM word_todo WHERE page_id=old.id; END;
