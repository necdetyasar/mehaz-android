-- v20: Me'haz üç kiptir: Bul, Sor, Tercüme (4.0.0, K96). Mim'in sohbet, hafıza, ezber ve ders tabloları kalkar.
DROP TABLE recall;
DROP TABLE approach;
DROP TABLE hifz_log;
DROP TABLE hifz;
DROP TABLE memory;
DROP TABLE chat_message;
DROP TABLE chat_thread;
DROP TABLE lesson;
DROP TABLE lesson_miss;
-- Milyonlarca sayfa (K97): page_fts artık metnin kopyasını tutmaz; yalnız dizindir ve yeniden kurulur.
-- text = ' ' + normalize(sayfa metni) + ' ' (kelime sınırı da dizinde aranır).
DROP TABLE page_fts;
CREATE VIRTUAL TABLE page_fts USING fts5(text,content='',contentless_delete=1,tokenize='trigram');
DELETE FROM search_index;
-- book_stat: kitabın sayıları; her açılışta milyonlarca sayfa sayılmasın. Türetilmiştir: sayfa değişince satır silinir, yazan iş bitince
-- yeniden yazılır; satır yoksa sayılar sayfalardan okunur. searchable: aranan, ocr: OCR'lı, checked: kontrol edilmiş sayfa sayısı;
-- first_id–last_id: kitabın page.id aralığı (kitap tek seferde yazıldığı için aralıklar çakışmaz).
CREATE TABLE book_stat(book_id TEXT PRIMARY KEY REFERENCES book(id) ON DELETE CASCADE,pages INTEGER NOT NULL,first_no INTEGER NOT NULL,last_no INTEGER NOT NULL,searchable INTEGER NOT NULL,ocr INTEGER NOT NULL,checked INTEGER NOT NULL,first_id INTEGER NOT NULL,last_id INTEGER NOT NULL) WITHOUT ROWID;
CREATE TRIGGER book_stat_ins AFTER INSERT ON page BEGIN DELETE FROM book_stat WHERE book_id=new.book_id; END;
CREATE TRIGGER book_stat_upd AFTER UPDATE OF book_id,no,searchable,ocr ON page BEGIN DELETE FROM book_stat WHERE book_id=new.book_id; END;
CREATE TRIGGER book_stat_del AFTER DELETE ON page BEGIN DELETE FROM book_stat WHERE book_id=old.book_id; DELETE FROM page_fts WHERE rowid=old.id; END;
-- sem_head: İçindekiler başlıklarının vektörleri; Sor önce sorunun hangi bölümlerde aranacağını bulur (K98). sem_sketch.kind: 0 parça, 1 başlık.
DELETE FROM sem_gen;
CREATE TABLE sem_head(id INTEGER PRIMARY KEY,gen INTEGER NOT NULL REFERENCES sem_gen(id) ON DELETE CASCADE,book_id TEXT NOT NULL REFERENCES book(id) ON DELETE CASCADE,page_no INTEGER NOT NULL,title TEXT NOT NULL,embedding BLOB NOT NULL);
CREATE INDEX sem_head_book ON sem_head(book_id,gen);
ALTER TABLE sem_sketch ADD COLUMN kind INTEGER NOT NULL DEFAULT 0 CHECK(kind IN (0,1));
-- page_tr: Tercüme kipinde istenen sayfaların tercümesi (K99). Yapay zekâ metnidir, kaynak sayılmaz; özgün metin değişince (source: sayfa
-- metninin SHA-256'sı) gösterilmez. view: 'akici' ya da 'kirik'; body: JSON. Kitap silinse de kalır (yabancı anahtar yok).
CREATE TABLE page_tr(book_id TEXT NOT NULL,page_no INTEGER NOT NULL,view TEXT NOT NULL CHECK(view IN ('akici','kirik')),source TEXT NOT NULL CHECK(length(source)=64),model TEXT NOT NULL,body TEXT NOT NULL,created_at INTEGER NOT NULL,PRIMARY KEY(book_id,page_no,view)) WITHOUT ROWID;
