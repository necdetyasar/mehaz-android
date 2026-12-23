-- v17: Mim'in eski sözleri bulması ve Arapça dersi (3.4.0, K90). Kişisel veridir.
-- recall: kullanıcının Mim'e yazdığı mesajın ya da hafıza kaydının anlam vektörü (türetilmiş; yedeğe girmez, yeniden kurulur).
-- kind: message (chat_message.id), memory (memory.id); model: vektörü üreten Anlam modeli. Kaynağı silinen ya da değişen vektör de silinir.
-- lesson: bir dersin yeri. key: "hazir:<no>" ya da "kitap:<kitap kimliği>"; pos: adım ya da sayfa numarası; done: bitti.
-- lesson_miss: yanlış yapılan soru; right: üst üste doğru sayısı, 2 olunca silinir; day: yeniden sorulacağı ilk gün.
CREATE TABLE recall(kind TEXT NOT NULL CHECK(kind IN ('message','memory')),ref TEXT NOT NULL,model TEXT NOT NULL,vec BLOB NOT NULL,PRIMARY KEY(kind,ref));
CREATE TRIGGER recall_message_del AFTER DELETE ON chat_message BEGIN DELETE FROM recall WHERE kind='message' AND ref=old.id; END;
CREATE TRIGGER recall_memory_del AFTER DELETE ON memory BEGIN DELETE FROM recall WHERE kind='memory' AND ref=old.id; END;
CREATE TRIGGER recall_memory_upd AFTER UPDATE OF text ON memory BEGIN DELETE FROM recall WHERE kind='memory' AND ref=old.id; END;
CREATE TABLE lesson(key TEXT PRIMARY KEY,pos INTEGER NOT NULL DEFAULT 0,done INTEGER NOT NULL DEFAULT 0 CHECK(done IN (0,1)),updated_at INTEGER NOT NULL);
CREATE TABLE lesson_miss(id TEXT PRIMARY KEY,right INTEGER NOT NULL DEFAULT 0,day INTEGER NOT NULL,updated_at INTEGER NOT NULL);
