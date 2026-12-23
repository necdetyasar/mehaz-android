-- v16: ezber defteri ve Mim'in denediği yollar (3.3.2, K87). Kişisel veridir. Kur'an metni yoktur; yalnız yer adı ve sayılar.
-- hifz: ezberlenen bir bölüm. title: ekrandaki adı ("Yâsîn 1–40", "30. cüz" ya da kullanıcının yazdığı); sura, first, last: sure seçildiyse;
-- memorized_day: yeni dersin ezbere geçtiği gün (NULL = yeni ders); stability, difficulty: FSRS-6 kart durumu (NULL = hiç değerlendirilmedi);
-- rating: son değerlendirme (weak, good, strong); stuck: takıldığı yer. Günler yerel takvim günüdür (1970-01-01'den bu yana gün sayısı).
-- hifz_log: bir bölümün bir günkü tek kaydı; half = yarım kaldı (değerlendirme sayılmaz); prev: o günkü kayıttan önceki durum (JSON), düzeltmek için.
-- approach: Mim'in bir konuşmada denediği yol. outcome: NULL = sonuç bilinmiyor (sayılmaz), worked, failed.
CREATE TABLE hifz(id TEXT PRIMARY KEY,title TEXT NOT NULL CHECK(length(title) BETWEEN 1 AND 120),sura INTEGER CHECK(sura IS NULL OR sura BETWEEN 1 AND 114),first INTEGER CHECK(first IS NULL OR first>=1),last INTEGER CHECK(last IS NULL OR last>=first),created_at INTEGER NOT NULL,memorized_day INTEGER,stability REAL,difficulty REAL,last_day INTEGER,due_day INTEGER NOT NULL,rating TEXT CHECK(rating IS NULL OR rating IN ('weak','good','strong')),stuck TEXT NOT NULL DEFAULT '' CHECK(length(stuck)<=500));
CREATE TABLE hifz_log(hifz_id TEXT NOT NULL REFERENCES hifz(id) ON DELETE CASCADE,day INTEGER NOT NULL,rating TEXT NOT NULL CHECK(rating IN ('weak','good','strong','half')),at INTEGER NOT NULL,prev TEXT NOT NULL,PRIMARY KEY(hifz_id,day));
CREATE TABLE approach(thread_id TEXT PRIMARY KEY,kind TEXT NOT NULL CHECK(kind IN ('small_step','when_where','obstacle','goal')),outcome TEXT CHECK(outcome IS NULL OR outcome IN ('worked','failed')),created_at INTEGER NOT NULL);
