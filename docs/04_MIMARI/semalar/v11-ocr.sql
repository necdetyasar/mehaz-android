-- v11: OCR ile okunan sayfalar ve kullanıcı düzeltmesi (2.6.0, K75). Kitap metnine dokunulmaz; yalnız sütun eklenir, mevcut sayfalar 0 (dijital) kalır.
-- ocr: 0 = metin PDF'in kendi metin katmanından (dijital); 1 = sayfanın tamamı ya da bir kısmı OCR ile okundu, kontrol edilmedi
-- ("OCR – kontrol edilmedi"); 2 = kullanıcı özgün sayfayla karşılaştırıp kontrol etti. Metin düzeltilince onay kalkar (1).
-- ocr_conf: OCR motorunun sayfa için harf ağırlıklı ortalama güveni (0–100); NULL = OCR yok.
-- edited_at: kullanıcı sayfa metnini düzeltti (epoch ms); NULL = düzeltilmedi. Kitap yeniden okunup yenilenirken düzeltilmiş ya da
-- kontrol edilmiş sayfa olduğu gibi korunur (kullanıcı verisi).
ALTER TABLE page ADD COLUMN ocr INTEGER NOT NULL DEFAULT 0 CHECK(ocr IN (0,1,2));
ALTER TABLE page ADD COLUMN ocr_conf INTEGER CHECK(ocr_conf IS NULL OR ocr_conf BETWEEN 0 AND 100);
ALTER TABLE page ADD COLUMN edited_at INTEGER CHECK(edited_at IS NULL OR edited_at>0);
