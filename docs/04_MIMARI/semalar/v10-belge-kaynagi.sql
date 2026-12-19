-- v10: eklenen belgenin kaynağı ve otomatik ilim dalı (2.4.0, K73). Kütüphane.html'den gelen kitaplarda source_kind ve source_name boş, category_auto 0 kalır.
-- source_kind: kitabın üretildiği dosya türü ('txt', 'md', 'pdf'); NULL = Kütüphane.html.
-- source_name: seçilen dosyanın adı (yalnız gösterim için; dosyanın kendisi saklanmaz); NULL = yok.
-- category_auto: 1 = ilim dalı içe aktarmada başlık ve müellif ipuçlarından kendiliğinden seçildi, kullanıcı henüz onaylamadı;
-- 0 = dalı kullanıcı seçti ya da dal yok. Kullanıcı kitap bilgisini kaydedince 0 olur.
ALTER TABLE book ADD COLUMN source_kind TEXT CHECK(source_kind IS NULL OR source_kind IN ('txt','md','pdf'));
ALTER TABLE book ADD COLUMN source_name TEXT CHECK(source_name IS NULL OR length(source_name) BETWEEN 1 AND 255);
ALTER TABLE book ADD COLUMN category_auto INTEGER NOT NULL DEFAULT 0 CHECK(category_auto IN (0,1));
