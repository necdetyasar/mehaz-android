-- v2: kitap bilgisi (Görev 2.3). Kullanıcının seçtiği ilim dalı ve cilt bilgisi.
-- category: birincil ilim dalı kimliği (taxonomy.json; ana dal "cat-04" veya alt dal "cat-04-02"); NULL = dalı belirlenmemiş.
-- volume: kapakta yazan cilt bilgisi (serbest kısa metin, ör. "3. cilt"); NULL = yok.
ALTER TABLE book ADD COLUMN category TEXT CHECK(category IS NULL OR category GLOB 'cat-[0-9][0-9]' OR category GLOB 'cat-[0-9][0-9]-[0-9][0-9]');
ALTER TABLE book ADD COLUMN volume TEXT CHECK(volume IS NULL OR length(volume) BETWEEN 1 AND 40);
