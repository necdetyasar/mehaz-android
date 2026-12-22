-- v13: kullanıcının düzelttiği ya da özgün sayfayla kontrol ettiği sayfalar (3.0.3, K80). Kişisel veridir: Kişisel yedeğe girer, kitap
-- silinse de kalır (yabancı anahtar yok) ve kitap aynı dosyadan yeniden eklenince ya da geri yüklenince sayfaya uygulanır.
-- blocks: sayfanın kullanıcıdaki son hâli (JSON); ocr: 1 kontrol edilmedi, 2 kontrol edildi; edited_at: metin düzeltildiyse anı, yoksa NULL;
-- updated_at: son kayıt (aynı sayfanın iki kaydından yenisi geçerlidir).
CREATE TABLE page_edit(book_id TEXT NOT NULL,page_no INTEGER NOT NULL,blocks TEXT NOT NULL,ocr INTEGER NOT NULL CHECK(ocr IN (1,2)),ocr_conf INTEGER CHECK(ocr_conf IS NULL OR ocr_conf BETWEEN 0 AND 100),edited_at INTEGER CHECK(edited_at IS NULL OR edited_at>0),updated_at INTEGER NOT NULL,PRIMARY KEY(book_id,page_no));
INSERT INTO page_edit(book_id,page_no,blocks,ocr,ocr_conf,edited_at,updated_at) SELECT book_id,no,blocks,ocr,ocr_conf,edited_at,coalesce(edited_at,1) FROM page WHERE ocr>0 AND (edited_at IS NOT NULL OR ocr=2);
