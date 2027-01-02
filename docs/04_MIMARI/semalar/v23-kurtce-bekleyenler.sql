-- v23: Kürtçe kitaplar, kaydın son değiştiği an ve henüz telefonda olmayan kitapların bilgisi (4.3.0, K106).
-- kurdish: kitap Kürtçedir. lang yazının yönünü söylemeye devam eder: Latin harfli Kürtçe 'tr', Arap harfli Kürtçe 'ar'.
-- repo_path: kitabın, kullanıcının kendi kitap deposundaki yolu; NULL = oradan gelmedi.
-- edited_at: kullanıcının kitap bilgisini son değiştirdiği an; highlight.updated_at: vurgunun ya da notunun son değiştiği an (NULL: hiç
-- değişmedi). Kişisel yedek birleştirilirken yenisi kalır.
ALTER TABLE book ADD COLUMN kurdish INTEGER NOT NULL DEFAULT 0 CHECK(kurdish IN (0,1));
ALTER TABLE book ADD COLUMN repo_path TEXT CHECK(repo_path IS NULL OR length(repo_path) BETWEEN 1 AND 1024);
ALTER TABLE book ADD COLUMN edited_at INTEGER CHECK(edited_at IS NULL OR edited_at>0);
ALTER TABLE highlight ADD COLUMN updated_at INTEGER CHECK(updated_at IS NULL OR updated_at>0);
-- book_wait, toc_wait: kişisel yedekten dönen ama telefonda olmayan kitapların bilgisi, son sayfası (page_no, read_at) ve kullanıcının
-- İçindekiler başlıkları. Aynı kitap yeniden eklenince uygulanır ve buradan silinir. Kişisel veridir, yedeğe girer.
CREATE TABLE book_wait(id TEXT PRIMARY KEY,title TEXT NOT NULL,title_ar TEXT,author TEXT,lang TEXT NOT NULL,lang_mixed INTEGER NOT NULL,kurdish INTEGER NOT NULL,category TEXT,category_auto INTEGER NOT NULL,volume TEXT,edition TEXT,commentary_of TEXT,same_work TEXT,archived_at INTEGER,edited_at INTEGER,source_kind TEXT,source_name TEXT,repo_path TEXT,page_no INTEGER,read_at INTEGER) WITHOUT ROWID;
CREATE TABLE toc_wait(id TEXT PRIMARY KEY,book_id TEXT NOT NULL,page_no INTEGER NOT NULL,title TEXT NOT NULL,level INTEGER NOT NULL,hidden INTEGER NOT NULL,created_at INTEGER NOT NULL) WITHOUT ROWID;
