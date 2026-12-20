-- v12: kullanıcının İçindekiler'e eklediği ve gizlediği başlıklar (3.0.0, K76). Kişisel veridir: yedeğe girer, kitap yenilenince korunur.
-- hidden=0: kullanıcının eklediği başlık (okuyucuda "Başlık olarak ekle"); hidden=1: aynı sayfa ve başlıktaki otomatik başlık gizlenir.
CREATE TABLE toc_user(id TEXT PRIMARY KEY,book_id TEXT NOT NULL REFERENCES book(id) ON DELETE CASCADE,page_no INTEGER NOT NULL CHECK(page_no>=1),title TEXT NOT NULL CHECK(length(title) BETWEEN 1 AND 200),level INTEGER NOT NULL DEFAULT 1 CHECK(level BETWEEN 1 AND 3),hidden INTEGER NOT NULL DEFAULT 0 CHECK(hidden IN (0,1)),created_at INTEGER NOT NULL);
CREATE INDEX toc_user_book ON toc_user(book_id,page_no);
