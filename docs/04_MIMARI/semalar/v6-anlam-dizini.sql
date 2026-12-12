-- v6: anlam dizini (Görev 6.3). Türetilmiş veridir: kitap metninden ve anlam modelinden her an yeniden üretilir; yedeğe girmez.
-- sem_gen: bir kuşak = bir model (model_sha256) + vektör boyutu + normalizasyon ve parçalama sürümü. state: 'building' kuruluyor,
-- 'active' hazır. Yeni model gelince ayrı kuşak kurulur; bitince tek işlemde etkin olur, eskisi silinir.
-- sem_chunk: sayfanın bir parçası. start/end: sayfa metninde (SayfaMetni) karakter aralığı, end hariç; text_sha256: parça metninin özeti;
-- embedding: float32 küçük uçlu vektör (sqlite-vec). Sayfa silinince parçası da silinir.
-- sem_index: kuşak ve kitap başına ilerleme (arama dizinindeki search_index gibi); kesilirse next_idx'ten sürer.
CREATE TABLE sem_gen(id INTEGER PRIMARY KEY,model_sha256 TEXT NOT NULL CHECK(length(model_sha256)=64),dim INTEGER NOT NULL CHECK(dim BETWEEN 1 AND 4096),norm_version INTEGER NOT NULL,chunk_version INTEGER NOT NULL,state TEXT NOT NULL CHECK(state IN ('building','active')),created_at INTEGER NOT NULL);
CREATE TABLE sem_chunk(id INTEGER PRIMARY KEY,gen INTEGER NOT NULL REFERENCES sem_gen(id) ON DELETE CASCADE,page_id INTEGER NOT NULL REFERENCES page(id) ON DELETE CASCADE,ord INTEGER NOT NULL,start INTEGER NOT NULL CHECK(start>=0),end INTEGER NOT NULL CHECK(end>start),text_sha256 TEXT NOT NULL,embedding BLOB NOT NULL,UNIQUE(gen,page_id,ord));
CREATE INDEX sem_chunk_page ON sem_chunk(page_id);
CREATE TABLE sem_index(gen INTEGER NOT NULL REFERENCES sem_gen(id) ON DELETE CASCADE,book_id TEXT NOT NULL REFERENCES book(id) ON DELETE CASCADE,text_revision INTEGER NOT NULL,next_idx INTEGER NOT NULL DEFAULT 0,indexed_pages INTEGER NOT NULL DEFAULT 0,total_pages INTEGER NOT NULL,done INTEGER NOT NULL DEFAULT 0 CHECK(done IN (0,1)),updated_at INTEGER NOT NULL,PRIMARY KEY(gen,book_id));
