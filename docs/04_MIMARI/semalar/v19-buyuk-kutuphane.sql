-- v19: binlerce kitapta arama (3.7.0, K94). Hepsi türetilmiş veridir; kitaplara ve kişisel veriye dokunmaz.
-- sem_sketch: anlam vektörlerinin kısa izi (her sayının işareti, 1 bit). Önce bütün izler hızla taranır, yalnız en yakın parçaların tam
-- vektörü okunur. Bir satır birkaç sayfanın aynı dildeki parçalarıdır: ids = sem_chunk.id (8'er bayt), bits = izler (küçük uçlu, art arda).
-- page_word: sayfanın kelime kökleri (rowid = page.id; title: başlıklar, text: metin). Metnin kendisi saklanmaz.
-- word_todo: kökleri yazılmayı bekleyen sayfalar; sayfa eklenince ya da değişince tetikleyiciler doldurur.
CREATE TABLE sem_sketch(id INTEGER PRIMARY KEY,gen INTEGER NOT NULL REFERENCES sem_gen(id) ON DELETE CASCADE,book_id TEXT NOT NULL REFERENCES book(id) ON DELETE CASCADE,lang TEXT NOT NULL CHECK(lang IN ('tr','ar')),ids BLOB NOT NULL,bits BLOB NOT NULL);
CREATE INDEX sem_sketch_book ON sem_sketch(book_id,gen);
CREATE VIRTUAL TABLE page_word USING fts5(title,text,content='',contentless_delete=1,tokenize='unicode61');
CREATE TABLE word_todo(page_id INTEGER PRIMARY KEY);
INSERT INTO word_todo SELECT id FROM page;
CREATE TRIGGER page_word_ins AFTER INSERT ON page BEGIN INSERT OR IGNORE INTO word_todo VALUES(new.id); END;
CREATE TRIGGER page_word_upd AFTER UPDATE OF blocks,title,searchable ON page BEGIN INSERT OR IGNORE INTO word_todo VALUES(new.id); END;
CREATE TRIGGER page_word_del AFTER DELETE ON page BEGIN DELETE FROM page_word WHERE rowid=old.id; DELETE FROM word_todo WHERE page_id=old.id; DELETE FROM sem_sketch WHERE book_id=old.book_id; END;
CREATE TRIGGER page_word_head_ins AFTER INSERT ON toc_user BEGIN INSERT OR IGNORE INTO word_todo SELECT id FROM page WHERE book_id=new.book_id AND no=new.page_no; END;
CREATE TRIGGER page_word_head_upd AFTER UPDATE OF title ON toc_user BEGIN INSERT OR IGNORE INTO word_todo SELECT id FROM page WHERE book_id=new.book_id AND no=new.page_no; END;
CREATE TRIGGER page_word_head_del AFTER DELETE ON toc_user BEGIN INSERT OR IGNORE INTO word_todo SELECT id FROM page WHERE book_id=old.book_id AND no=old.page_no; END;
DELETE FROM sem_gen;
