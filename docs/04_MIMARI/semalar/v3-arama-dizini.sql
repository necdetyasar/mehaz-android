-- v3: arama dizini durumu (Görev 3.1). page_fts türetilmiş veridir; bu tablo her kitabın hangi metin sürümü ve
-- normalizasyon sürümüyle nereye kadar dizinlendiğini tutar. Dizinleme kesilirse next_idx'ten sürer.
-- total_pages: aramaya giren sayfa sayısı; indexed_pages: dizine yazılmış olanlar; done=1 yalnız gerçekten bitince.
CREATE TABLE search_index(book_id TEXT PRIMARY KEY REFERENCES book(id) ON DELETE CASCADE,text_revision INTEGER NOT NULL,norm_version INTEGER NOT NULL,next_idx INTEGER NOT NULL DEFAULT 0,indexed_pages INTEGER NOT NULL DEFAULT 0,total_pages INTEGER NOT NULL,done INTEGER NOT NULL DEFAULT 0 CHECK(done IN (0,1)),updated_at INTEGER NOT NULL);
