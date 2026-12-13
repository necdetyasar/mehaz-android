-- v7: Mim sohbet geçmişi (Görev 6.5). Kişisel veridir: yedeğe girer, kullanıcı silebilir. Ağ yok; yalnız cihazda.
-- chat_thread: bir sohbet. kip: açıldığı kip (tahkik, mutalaa, sohbet, vird); pinned: Geçmiş'te üstte; updated_at: son mesaj anı.
-- chat_message: sohbetteki mesaj, ord sırasıyla. role: user (kullanıcı) ya da assistant (model). state: done (bitti),
-- stopped (Durdur'la kesildi), error (hata). label: cevabın etiketi (ör. "Kütüphane kaynağı değil"); model: cevabı yazan model dosyası;
-- sources: Tahkik kaynak kartları (JSON dizi; kitap, sayfa, alıntı kod tarafından veritabanından getirilir, model yazmaz).
CREATE TABLE chat_thread(id TEXT PRIMARY KEY,title TEXT NOT NULL CHECK(length(title) BETWEEN 1 AND 200),kip TEXT NOT NULL CHECK(kip IN ('tahkik','mutalaa','sohbet','vird')),pinned INTEGER NOT NULL DEFAULT 0 CHECK(pinned IN (0,1)),created_at INTEGER NOT NULL,updated_at INTEGER NOT NULL);
CREATE INDEX chat_thread_order ON chat_thread(pinned,updated_at);
CREATE TABLE chat_message(id TEXT PRIMARY KEY,thread_id TEXT NOT NULL REFERENCES chat_thread(id) ON DELETE CASCADE,ord INTEGER NOT NULL CHECK(ord>=0),role TEXT NOT NULL CHECK(role IN ('user','assistant')),kip TEXT NOT NULL CHECK(kip IN ('tahkik','mutalaa','sohbet','vird')),text TEXT NOT NULL CHECK(length(text)<=200000),state TEXT NOT NULL DEFAULT 'done' CHECK(state IN ('done','stopped','error')),label TEXT NOT NULL DEFAULT '',model TEXT NOT NULL DEFAULT '',sources TEXT NOT NULL DEFAULT '[]',created_at INTEGER NOT NULL,UNIQUE(thread_id,ord));
