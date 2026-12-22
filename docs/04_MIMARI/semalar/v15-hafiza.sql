-- v15: Mim'in hafızası (3.3.0, K84). Kişisel veridir: yalnız kullanıcının onayladığı sözler yazılır; yedeğe kullanıcı seçerse girer.
-- kind: goal (hedef), promise (söz), like (sevdiği), difficulty (zorlandığı), about (kendisi); text: kaydın şimdiki hâli (kullanıcı düzeltebilir);
-- quote: kullanıcının kendi cümlesi, değişmez; thread_id: söylendiği konuşma (yabancı anahtar yok: konuşma silinse de kayıt kalır);
-- state: active, done (söz tutuldu), failed (tutulmadı); due_at: sözün sorulacağı an, yoksa NULL.
CREATE TABLE memory(id TEXT PRIMARY KEY,kind TEXT NOT NULL CHECK(kind IN ('goal','promise','like','difficulty','about')),text TEXT NOT NULL CHECK(length(text) BETWEEN 1 AND 500),quote TEXT NOT NULL,thread_id TEXT,state TEXT NOT NULL DEFAULT 'active' CHECK(state IN ('active','done','failed')),due_at INTEGER,created_at INTEGER NOT NULL,updated_at INTEGER NOT NULL);
