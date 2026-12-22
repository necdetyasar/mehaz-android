-- v14: anlam dizini parçasının dili (3.1.0, K81). Türetilmiş veridir, yedeğe girmez. Türkçe ve Arapça parçalar ayrı sıralanır;
-- karma kitapta dil parçanın kendi harflerinden bulunur. Eski anlam verisi (1.x, kullanılmıyor) silinir; kitaplara dokunulmaz.
DELETE FROM sem_gen;
ALTER TABLE sem_chunk ADD COLUMN lang TEXT NOT NULL DEFAULT 'tr' CHECK(lang IN ('tr','ar'));
