-- v5: kitap arşivi (Görev 4.5). archived_at: arşive kaldırıldığı an (epoch ms); NULL = rafta.
-- Arşivdeki kitap raflarda ve aramada görünmez; sayfaları, arama dizini ve kişisel kayıtları silinmez. Geri alınınca aynen döner.
ALTER TABLE book ADD COLUMN archived_at INTEGER CHECK(archived_at IS NULL OR archived_at>0);
