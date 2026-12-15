-- v9: künye ve şerh bağlantısı (1.24.0, K66). Kullanıcının elle girdiği kitap bilgisi; kitap metnine dokunulmaz.
-- edition: baskı bilgisi (serbest kısa metin, ör. "Dârü'l-Kütübi'l-İlmiyye, Beyrut 1994"); NULL = yok. Künyede cilt ile birlikte yazılır.
-- commentary_of: bu kitabın şerh ettiği (ya da haşiyesi olduğu) kitabın kimliği; NULL = yok. Otomatik eşleştirme yapılmaz.
-- Bağlı kitap silinse de kayıt kalır (yabancı anahtar yok); uygulama kütüphanede bulunmayan kimliği görmezden gelir.
ALTER TABLE book ADD COLUMN edition TEXT CHECK(edition IS NULL OR length(edition) BETWEEN 1 AND 120);
ALTER TABLE book ADD COLUMN commentary_of TEXT CHECK(commentary_of IS NULL OR length(commentary_of) BETWEEN 1 AND 64);
