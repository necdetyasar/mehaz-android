-- v8: Asistan sekmesi (1.15.0, K54). Ayn'ın sohbetleri de kaydedilir: chat_thread ve chat_message kip kısıtına 'ayn' eklenir.
-- SQLite kısıtı yerinde değiştiremez; tablolar yeniden kurulur. Önce eskilerin adı değişir (yabancı anahtar yeni ada taşınır;
-- hiçbir satır silinmez), yeni tablolar kurulur, satırlar aynen kopyalanır, sonra eski tablolar kaldırılır. Öncesinde yedek alınır.
ALTER TABLE chat_message RENAME TO chat_message_v7;
ALTER TABLE chat_thread RENAME TO chat_thread_v7;
DROP INDEX chat_thread_order;
CREATE TABLE chat_thread(id TEXT PRIMARY KEY,title TEXT NOT NULL CHECK(length(title) BETWEEN 1 AND 200),kip TEXT NOT NULL CHECK(kip IN ('tahkik','mutalaa','sohbet','vird','ayn')),pinned INTEGER NOT NULL DEFAULT 0 CHECK(pinned IN (0,1)),created_at INTEGER NOT NULL,updated_at INTEGER NOT NULL);
CREATE INDEX chat_thread_order ON chat_thread(pinned,updated_at);
INSERT INTO chat_thread(id,title,kip,pinned,created_at,updated_at) SELECT id,title,kip,pinned,created_at,updated_at FROM chat_thread_v7;
CREATE TABLE chat_message(id TEXT PRIMARY KEY,thread_id TEXT NOT NULL REFERENCES chat_thread(id) ON DELETE CASCADE,ord INTEGER NOT NULL CHECK(ord>=0),role TEXT NOT NULL CHECK(role IN ('user','assistant')),kip TEXT NOT NULL CHECK(kip IN ('tahkik','mutalaa','sohbet','vird','ayn')),text TEXT NOT NULL CHECK(length(text)<=200000),state TEXT NOT NULL DEFAULT 'done' CHECK(state IN ('done','stopped','error')),label TEXT NOT NULL DEFAULT '',model TEXT NOT NULL DEFAULT '',sources TEXT NOT NULL DEFAULT '[]',created_at INTEGER NOT NULL,UNIQUE(thread_id,ord));
INSERT INTO chat_message(id,thread_id,ord,role,kip,text,state,label,model,sources,created_at) SELECT id,thread_id,ord,role,kip,text,state,label,model,sources,created_at FROM chat_message_v7;
DROP TABLE chat_message_v7;
DROP TABLE chat_thread_v7;
