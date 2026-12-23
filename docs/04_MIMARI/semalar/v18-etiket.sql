-- Me'haz kütüphane veritabanı, sürüm 18 (3.6.0, K93): Defterim etiketleri.
-- kind + ref kaydı gösterir (bookmark, highlight, saved_passage); not vurgunun parçasıdır, etiketi de vurgununkidir.
-- name yazıldığı gibi, key küçük harfli hâli: aynı etiket bir kayda iki kez girmez. Kayıt silinince etiketi de silinir.
CREATE TABLE tag(kind TEXT NOT NULL CHECK(kind IN ('bookmark','highlight','passage')),ref TEXT NOT NULL,key TEXT NOT NULL,name TEXT NOT NULL,created_at INTEGER NOT NULL,PRIMARY KEY(kind,ref,key));
CREATE TRIGGER tag_bookmark_del AFTER DELETE ON bookmark BEGIN DELETE FROM tag WHERE kind='bookmark' AND ref=old.id; END;
CREATE TRIGGER tag_highlight_del AFTER DELETE ON highlight BEGIN DELETE FROM tag WHERE kind='highlight' AND ref=old.id; END;
CREATE TRIGGER tag_passage_del AFTER DELETE ON saved_passage BEGIN DELETE FROM tag WHERE kind='passage' AND ref=old.id; END;
