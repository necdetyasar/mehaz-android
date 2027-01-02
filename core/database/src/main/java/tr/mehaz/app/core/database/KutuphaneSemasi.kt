package tr.mehaz.app.core.database

import java.io.File

/**
 * `library.db` şeması; her sürüm docs/04_MIMARI/semalar/vN-*.sql dosyasıyla
 * birebir aynıdır; birim testi karşılaştırır. Yayımlanmış bir geçiş değiştirilmez; yenisi eklenir.
 */
object KutuphaneSemasi {

    const val DOSYA_ADI = "library.db"
    private const val TAM_KOPYA_SINIRI = 1L shl 30

    /** v1 okuyucu şeması — `semalar/v1-reader.sql` ile aynı. */
    const val V1 = """-- v1 şeması (okuyucu ve arama). Uzun vadeli model için core-draft.sql.
PRAGMA foreign_keys=ON;
CREATE TABLE book(id TEXT PRIMARY KEY,title TEXT NOT NULL,title_ar TEXT,author TEXT,lang TEXT NOT NULL CHECK(lang IN ('tr','ar')),unit TEXT,hue INTEGER,source_sha256 TEXT NOT NULL,text_revision INTEGER NOT NULL DEFAULT 1,added_at INTEGER NOT NULL);
-- blocks: kitap biçimindeki blok dizisi, olduğu gibi (JSON).
CREATE TABLE page(id INTEGER PRIMARY KEY,book_id TEXT NOT NULL REFERENCES book(id) ON DELETE CASCADE,idx INTEGER NOT NULL,no INTEGER NOT NULL,title TEXT,blocks TEXT NOT NULL,searchable INTEGER NOT NULL DEFAULT 1,UNIQUE(book_id,idx),UNIQUE(book_id,no));
CREATE TABLE toc(book_id TEXT NOT NULL REFERENCES book(id) ON DELETE CASCADE,ord INTEGER NOT NULL,level INTEGER NOT NULL,title TEXT NOT NULL,page_no INTEGER NOT NULL,PRIMARY KEY(book_id,ord));
-- rowid = page.id. text = normalize(sayfa metni). Üç harf ve üzeri MATCH, iki harf LIKE.
CREATE VIRTUAL TABLE page_fts USING fts5(text,tokenize='trigram');
CREATE TABLE position(book_id TEXT PRIMARY KEY REFERENCES book(id) ON DELETE CASCADE,page_no INTEGER NOT NULL,updated_at INTEGER NOT NULL);
-- Kişisel veri kitap silinse de korunur; bu yüzden yabancı anahtar yok.
CREATE TABLE bookmark(id TEXT PRIMARY KEY,book_id TEXT NOT NULL,page_no INTEGER NOT NULL,created_at INTEGER NOT NULL,UNIQUE(book_id,page_no));
CREATE TABLE highlight(id TEXT PRIMARY KEY,book_id TEXT NOT NULL,page_no INTEGER NOT NULL,block INTEGER NOT NULL,start INTEGER NOT NULL,end INTEGER NOT NULL CHECK(end>start),color INTEGER NOT NULL CHECK(color IN (1,2,3)),quote TEXT NOT NULL,note TEXT NOT NULL DEFAULT '',text_revision INTEGER NOT NULL,created_at INTEGER NOT NULL);
CREATE TABLE pref(key TEXT PRIMARY KEY,value TEXT NOT NULL);
"""

    /** v2 kitap bilgisi (ilim dalı, cilt) — `semalar/v2-kitap-bilgisi.sql` ile aynı (Görev 2.3). */
    const val V2 = """-- v2: kitap bilgisi (Görev 2.3). Kullanıcının seçtiği ilim dalı ve cilt bilgisi.
-- category: birincil ilim dalı kimliği (taxonomy.json; ana dal "cat-04" veya alt dal "cat-04-02"); NULL = dalı belirlenmemiş.
-- volume: kapakta yazan cilt bilgisi (serbest kısa metin, ör. "3. cilt"); NULL = yok.
ALTER TABLE book ADD COLUMN category TEXT CHECK(category IS NULL OR category GLOB 'cat-[0-9][0-9]' OR category GLOB 'cat-[0-9][0-9]-[0-9][0-9]');
ALTER TABLE book ADD COLUMN volume TEXT CHECK(volume IS NULL OR length(volume) BETWEEN 1 AND 40);
"""

    /** v3 arama dizini durumu — `semalar/v3-arama-dizini.sql` ile aynı (Görev 3.1). */
    const val V3 = """-- v3: arama dizini durumu (Görev 3.1). page_fts türetilmiş veridir; bu tablo her kitabın hangi metin sürümü ve
-- normalizasyon sürümüyle nereye kadar dizinlendiğini tutar. Dizinleme kesilirse next_idx'ten sürer.
-- total_pages: aramaya giren sayfa sayısı; indexed_pages: dizine yazılmış olanlar; done=1 yalnız gerçekten bitince.
CREATE TABLE search_index(book_id TEXT PRIMARY KEY REFERENCES book(id) ON DELETE CASCADE,text_revision INTEGER NOT NULL,norm_version INTEGER NOT NULL,next_idx INTEGER NOT NULL DEFAULT 0,indexed_pages INTEGER NOT NULL DEFAULT 0,total_pages INTEGER NOT NULL,done INTEGER NOT NULL DEFAULT 0 CHECK(done IN (0,1)),updated_at INTEGER NOT NULL);
"""

    /** v4 Defterim pasajları — `semalar/v4-pasaj.sql` ile aynı (Görev 4.1). */
    const val V4 = """-- v4: Defterim pasajları (Görev 4.1). Araştır sonucundan kaydedilen pasaj (kesit) ve onu bulan arama.
-- quote: gösterilen kesit (kesikse başında/sonunda "… "); marks: kesitte boyalı yerler "bas-son,bas-son" (son hariç);
-- terms: normalize arama terimleri, satır satır (okuyucuda boyamak için); text_revision: kaydedildiği andaki kitap metni sürümü.
-- Kişisel veri kitap silinse de korunur; bu yüzden yabancı anahtar yok.
CREATE TABLE saved_passage(id TEXT PRIMARY KEY,book_id TEXT NOT NULL,page_no INTEGER NOT NULL,quote TEXT NOT NULL CHECK(length(quote) BETWEEN 1 AND 2000),marks TEXT NOT NULL DEFAULT '',terms TEXT NOT NULL,text_revision INTEGER NOT NULL,created_at INTEGER NOT NULL,UNIQUE(book_id,page_no,quote));
"""

    /** v5 kitap arşivi — `semalar/v5-arsiv.sql` ile aynı (Görev 4.5). */
    const val V5 = """-- v5: kitap arşivi (Görev 4.5). archived_at: arşive kaldırıldığı an (epoch ms); NULL = rafta.
-- Arşivdeki kitap raflarda ve aramada görünmez; sayfaları, arama dizini ve kişisel kayıtları silinmez. Geri alınınca aynen döner.
ALTER TABLE book ADD COLUMN archived_at INTEGER CHECK(archived_at IS NULL OR archived_at>0);
"""

    /** v6 anlam dizini — `semalar/v6-anlam-dizini.sql` ile aynı (Görev 6.3). */
    const val V6 = """-- v6: anlam dizini (Görev 6.3). Türetilmiş veridir: kitap metninden ve anlam modelinden her an yeniden üretilir; yedeğe girmez.
-- sem_gen: bir kuşak = bir model (model_sha256) + vektör boyutu + normalizasyon ve parçalama sürümü. state: 'building' kuruluyor,
-- 'active' hazır. Yeni model gelince ayrı kuşak kurulur; bitince tek işlemde etkin olur, eskisi silinir.
-- sem_chunk: sayfanın bir parçası. start/end: sayfa metninde (SayfaMetni) karakter aralığı, end hariç; text_sha256: parça metninin özeti;
-- embedding: float32 küçük uçlu vektör (sqlite-vec). Sayfa silinince parçası da silinir.
-- sem_index: kuşak ve kitap başına ilerleme (arama dizinindeki search_index gibi); kesilirse next_idx'ten sürer.
CREATE TABLE sem_gen(id INTEGER PRIMARY KEY,model_sha256 TEXT NOT NULL CHECK(length(model_sha256)=64),dim INTEGER NOT NULL CHECK(dim BETWEEN 1 AND 4096),norm_version INTEGER NOT NULL,chunk_version INTEGER NOT NULL,state TEXT NOT NULL CHECK(state IN ('building','active')),created_at INTEGER NOT NULL);
CREATE TABLE sem_chunk(id INTEGER PRIMARY KEY,gen INTEGER NOT NULL REFERENCES sem_gen(id) ON DELETE CASCADE,page_id INTEGER NOT NULL REFERENCES page(id) ON DELETE CASCADE,ord INTEGER NOT NULL,start INTEGER NOT NULL CHECK(start>=0),end INTEGER NOT NULL CHECK(end>start),text_sha256 TEXT NOT NULL,embedding BLOB NOT NULL,UNIQUE(gen,page_id,ord));
CREATE INDEX sem_chunk_page ON sem_chunk(page_id);
CREATE TABLE sem_index(gen INTEGER NOT NULL REFERENCES sem_gen(id) ON DELETE CASCADE,book_id TEXT NOT NULL REFERENCES book(id) ON DELETE CASCADE,text_revision INTEGER NOT NULL,next_idx INTEGER NOT NULL DEFAULT 0,indexed_pages INTEGER NOT NULL DEFAULT 0,total_pages INTEGER NOT NULL,done INTEGER NOT NULL DEFAULT 0 CHECK(done IN (0,1)),updated_at INTEGER NOT NULL,PRIMARY KEY(gen,book_id));
"""

    /** v7 Mim sohbet geçmişi — `semalar/v7-sohbet.sql` ile aynı (Görev 6.5). */
    const val V7 = """-- v7: Mim sohbet geçmişi (Görev 6.5). Kişisel veridir: yedeğe girer, kullanıcı silebilir. Ağ yok; yalnız cihazda.
-- chat_thread: bir sohbet. kip: açıldığı kip (tahkik, mutalaa, sohbet, vird); pinned: Geçmiş'te üstte; updated_at: son mesaj anı.
-- chat_message: sohbetteki mesaj, ord sırasıyla. role: user (kullanıcı) ya da assistant (model). state: done (bitti),
-- stopped (Durdur'la kesildi), error (hata). label: cevabın etiketi (ör. "Kütüphane kaynağı değil"); model: cevabı yazan model dosyası;
-- sources: Tahkik kaynak kartları (JSON dizi; kitap, sayfa, alıntı kod tarafından veritabanından getirilir, model yazmaz).
CREATE TABLE chat_thread(id TEXT PRIMARY KEY,title TEXT NOT NULL CHECK(length(title) BETWEEN 1 AND 200),kip TEXT NOT NULL CHECK(kip IN ('tahkik','mutalaa','sohbet','vird')),pinned INTEGER NOT NULL DEFAULT 0 CHECK(pinned IN (0,1)),created_at INTEGER NOT NULL,updated_at INTEGER NOT NULL);
CREATE INDEX chat_thread_order ON chat_thread(pinned,updated_at);
CREATE TABLE chat_message(id TEXT PRIMARY KEY,thread_id TEXT NOT NULL REFERENCES chat_thread(id) ON DELETE CASCADE,ord INTEGER NOT NULL CHECK(ord>=0),role TEXT NOT NULL CHECK(role IN ('user','assistant')),kip TEXT NOT NULL CHECK(kip IN ('tahkik','mutalaa','sohbet','vird')),text TEXT NOT NULL CHECK(length(text)<=200000),state TEXT NOT NULL DEFAULT 'done' CHECK(state IN ('done','stopped','error')),label TEXT NOT NULL DEFAULT '',model TEXT NOT NULL DEFAULT '',sources TEXT NOT NULL DEFAULT '[]',created_at INTEGER NOT NULL,UNIQUE(thread_id,ord));
"""

    /** v8 Asistan sekmesi: sohbet kipine 'ayn' — `semalar/v8-sohbet-ayn.sql` ile aynı (1.15.0, K54). */
    const val V8 = """-- v8: Asistan sekmesi (1.15.0, K54). Ayn'ın sohbetleri de kaydedilir: chat_thread ve chat_message kip kısıtına 'ayn' eklenir.
-- SQLite kısıtı yerinde değiştiremez; tablolar yeniden kurulur. Önce eskilerin adı değişir (yabancı anahtar yeni ada taşınır;
-- hiçbir satır silinmez), yeni tablolar kurulur, satırlar aynen kopyalanır, sonra eski tablolar kaldırılır. Öncesinde yedek alınır.
ALTER TABLE chat_message RENAME TO chat_message_v7;
ALTER TABLE chat_thread RENAME TO chat_thread_v7;
DROP INDEX chat_thread_order;
CREATE TABLE chat_thread(id TEXT PRIMARY KEY,title TEXT NOT NULL CHECK(length(title) BETWEEN 1 AND 200),kip TEXT NOT NULL CHECK(kip IN ('tahkik','mutalaa','sohbet','vird','ayn')),pinned INTEGER NOT NULL DEFAULT 0 CHECK(pinned IN (0,1)),created_at INTEGER NOT NULL,updated_at INTEGER NOT NULL);
CREATE INDEX chat_thread_order ON chat_thread(pinned,updated_at);
INSERT INTO chat_thread(id,title,kip,pinned,created_at,updated_at) SELECT id,title,kip,pinned,created_at,updated_at FROM chat_thread_v7;
CREATE TABLE chat_message(id TEXT PRIMARY KEY,thread_id TEXT NOT NULL REFERENCES chat_thread(id) ON DELETE CASCADE,ord INTEGER NOT NULL CHECK(ord>=0),role TEXT NOT NULL CHECK(role IN ('user','assistant')),kip TEXT NOT NULL CHECK(kip IN ('tahkik','mutalaa','sohbet','vird','ayn')),text TEXT NOT NULL CHECK(length(text)<=200000),state TEXT NOT NULL DEFAULT 'done' CHECK(state IN ('done','stopped','error')),label TEXT NOT NULL DEFAULT '',model TEXT NOT NULL DEFAULT '',sources TEXT NOT NULL DEFAULT '[]',created_at INTEGER NOT NULL,UNIQUE(thread_id,ord));
INSERT INTO chat_message(id,thread_id,ord,role,kip,text,state,label,model,sources,created_at) SELECT id,thread_id,ord,role,kip,text,state,label,model,sources,created_at FROM chat_message_v7;
DROP TABLE chat_message_v7;
DROP TABLE chat_thread_v7;
"""

    /** v9 künye ve şerh bağlantısı — `semalar/v9-kunye-serh.sql` ile aynı (1.24.0, K66). */
    const val V9 = """-- v9: künye ve şerh bağlantısı (1.24.0, K66). Kullanıcının elle girdiği kitap bilgisi; kitap metnine dokunulmaz.
-- edition: baskı bilgisi (serbest kısa metin, ör. "Dârü'l-Kütübi'l-İlmiyye, Beyrut 1994"); NULL = yok. Künyede cilt ile birlikte yazılır.
-- commentary_of: bu kitabın şerh ettiği (ya da haşiyesi olduğu) kitabın kimliği; NULL = yok. Otomatik eşleştirme yapılmaz.
-- Bağlı kitap silinse de kayıt kalır (yabancı anahtar yok); uygulama kütüphanede bulunmayan kimliği görmezden gelir.
ALTER TABLE book ADD COLUMN edition TEXT CHECK(edition IS NULL OR length(edition) BETWEEN 1 AND 120);
ALTER TABLE book ADD COLUMN commentary_of TEXT CHECK(commentary_of IS NULL OR length(commentary_of) BETWEEN 1 AND 64);
"""

    /** v10 eklenen belgenin kaynağı ve otomatik ilim dalı — `semalar/v10-belge-kaynagi.sql` ile aynı (2.4.0, K73). */
    const val V10 = """-- v10: eklenen belgenin kaynağı ve otomatik ilim dalı (2.4.0, K73). Kütüphane.html'den gelen kitaplarda source_kind ve source_name boş, category_auto 0 kalır.
-- source_kind: kitabın üretildiği dosya türü ('txt', 'md', 'pdf'); NULL = Kütüphane.html.
-- source_name: seçilen dosyanın adı (yalnız gösterim için; dosyanın kendisi saklanmaz); NULL = yok.
-- category_auto: 1 = ilim dalı içe aktarmada başlık ve müellif ipuçlarından kendiliğinden seçildi, kullanıcı henüz onaylamadı;
-- 0 = dalı kullanıcı seçti ya da dal yok. Kullanıcı kitap bilgisini kaydedince 0 olur.
ALTER TABLE book ADD COLUMN source_kind TEXT CHECK(source_kind IS NULL OR source_kind IN ('txt','md','pdf'));
ALTER TABLE book ADD COLUMN source_name TEXT CHECK(source_name IS NULL OR length(source_name) BETWEEN 1 AND 255);
ALTER TABLE book ADD COLUMN category_auto INTEGER NOT NULL DEFAULT 0 CHECK(category_auto IN (0,1));
"""

    /** v11 OCR ile okunan sayfalar — `semalar/v11-ocr.sql` ile aynı (2.6.0, K75). */
    const val V11 = """-- v11: OCR ile okunan sayfalar ve kullanıcı düzeltmesi (2.6.0, K75). Kitap metnine dokunulmaz; yalnız sütun eklenir, mevcut sayfalar 0 (dijital) kalır.
-- ocr: 0 = metin PDF'in kendi metin katmanından (dijital); 1 = sayfanın tamamı ya da bir kısmı OCR ile okundu, kontrol edilmedi
-- ("OCR – kontrol edilmedi"); 2 = kullanıcı özgün sayfayla karşılaştırıp kontrol etti. Metin düzeltilince onay kalkar (1).
-- ocr_conf: OCR motorunun sayfa için harf ağırlıklı ortalama güveni (0–100); NULL = OCR yok.
-- edited_at: kullanıcı sayfa metnini düzeltti (epoch ms); NULL = düzeltilmedi. Kitap yeniden okunup yenilenirken düzeltilmiş ya da
-- kontrol edilmiş sayfa olduğu gibi korunur (kullanıcı verisi).
ALTER TABLE page ADD COLUMN ocr INTEGER NOT NULL DEFAULT 0 CHECK(ocr IN (0,1,2));
ALTER TABLE page ADD COLUMN ocr_conf INTEGER CHECK(ocr_conf IS NULL OR ocr_conf BETWEEN 0 AND 100);
ALTER TABLE page ADD COLUMN edited_at INTEGER CHECK(edited_at IS NULL OR edited_at>0);
"""

    /** v12 kullanıcı başlıkları — `semalar/v12-kullanici-basligi.sql` ile aynı (3.0.0, K76). */
    const val V12 = """-- v12: kullanıcının İçindekiler'e eklediği ve gizlediği başlıklar (3.0.0, K76). Kişisel veridir: yedeğe girer, kitap yenilenince korunur.
-- hidden=0: kullanıcının eklediği başlık (okuyucuda "Başlık olarak ekle"); hidden=1: aynı sayfa ve başlıktaki otomatik başlık gizlenir.
CREATE TABLE toc_user(id TEXT PRIMARY KEY,book_id TEXT NOT NULL REFERENCES book(id) ON DELETE CASCADE,page_no INTEGER NOT NULL CHECK(page_no>=1),title TEXT NOT NULL CHECK(length(title) BETWEEN 1 AND 200),level INTEGER NOT NULL DEFAULT 1 CHECK(level BETWEEN 1 AND 3),hidden INTEGER NOT NULL DEFAULT 0 CHECK(hidden IN (0,1)),created_at INTEGER NOT NULL);
CREATE INDEX toc_user_book ON toc_user(book_id,page_no);
-- lang_mixed (11.6): kullanıcı kitabın dilini elle "Karma" seçti (Türkçe metin içinde çok Arapça). lang 'tr' kalır (okuyucu soldan
-- sağa); Araştır'da Türkçe ve Arapça süzgecinin ikisinde de görünür. 0 = lang ne diyorsa.
ALTER TABLE book ADD COLUMN lang_mixed INTEGER NOT NULL DEFAULT 0 CHECK(lang_mixed IN (0,1));
"""

    /** v13 kullanıcının sayfa düzeltmeleri — `semalar/v13-sayfa-duzeltmesi.sql` ile aynı (3.0.3, K80). */
    const val V13 = """-- v13: kullanıcının düzelttiği ya da özgün sayfayla kontrol ettiği sayfalar (3.0.3, K80). Kişisel veridir: Kişisel yedeğe girer, kitap
-- silinse de kalır (yabancı anahtar yok) ve kitap aynı dosyadan yeniden eklenince ya da geri yüklenince sayfaya uygulanır.
-- blocks: sayfanın kullanıcıdaki son hâli (JSON); ocr: 1 kontrol edilmedi, 2 kontrol edildi; edited_at: metin düzeltildiyse anı, yoksa NULL;
-- updated_at: son kayıt (aynı sayfanın iki kaydından yenisi geçerlidir).
CREATE TABLE page_edit(book_id TEXT NOT NULL,page_no INTEGER NOT NULL,blocks TEXT NOT NULL,ocr INTEGER NOT NULL CHECK(ocr IN (1,2)),ocr_conf INTEGER CHECK(ocr_conf IS NULL OR ocr_conf BETWEEN 0 AND 100),edited_at INTEGER CHECK(edited_at IS NULL OR edited_at>0),updated_at INTEGER NOT NULL,PRIMARY KEY(book_id,page_no));
INSERT INTO page_edit(book_id,page_no,blocks,ocr,ocr_conf,edited_at,updated_at) SELECT book_id,no,blocks,ocr,ocr_conf,edited_at,coalesce(edited_at,1) FROM page WHERE ocr>0 AND (edited_at IS NOT NULL OR ocr=2);
"""

    /** v14 anlam dizininde parça dili — `semalar/v14-anlam-dili.sql` ile aynı (3.1.0, K81). */
    const val V14 = """-- v14: anlam dizini parçasının dili (3.1.0, K81). Türetilmiş veridir, yedeğe girmez. Türkçe ve Arapça parçalar ayrı sıralanır;
-- karma kitapta dil parçanın kendi harflerinden bulunur. Eski anlam verisi (1.x, kullanılmıyor) silinir; kitaplara dokunulmaz.
DELETE FROM sem_gen;
ALTER TABLE sem_chunk ADD COLUMN lang TEXT NOT NULL DEFAULT 'tr' CHECK(lang IN ('tr','ar'));
"""

    /** v15 Mim'in hafızası — `semalar/v15-hafiza.sql` ile aynı (3.3.0, K84). */
    const val V15 = """-- v15: Mim'in hafızası (3.3.0, K84). Kişisel veridir: yalnız kullanıcının onayladığı sözler yazılır; yedeğe kullanıcı seçerse girer.
-- kind: goal (hedef), promise (söz), like (sevdiği), difficulty (zorlandığı), about (kendisi); text: kaydın şimdiki hâli (kullanıcı düzeltebilir);
-- quote: kullanıcının kendi cümlesi, değişmez; thread_id: söylendiği konuşma (yabancı anahtar yok: konuşma silinse de kayıt kalır);
-- state: active, done (söz tutuldu), failed (tutulmadı); due_at: sözün sorulacağı an, yoksa NULL.
CREATE TABLE memory(id TEXT PRIMARY KEY,kind TEXT NOT NULL CHECK(kind IN ('goal','promise','like','difficulty','about')),text TEXT NOT NULL CHECK(length(text) BETWEEN 1 AND 500),quote TEXT NOT NULL,thread_id TEXT,state TEXT NOT NULL DEFAULT 'active' CHECK(state IN ('active','done','failed')),due_at INTEGER,created_at INTEGER NOT NULL,updated_at INTEGER NOT NULL);
"""

    /** v16 ezber defteri — `semalar/v16-ezber.sql` ile aynı (3.3.2, K87). */
    const val V16 = """-- v16: ezber defteri ve Mim'in denediği yollar (3.3.2, K87). Kişisel veridir. Kur'an metni yoktur; yalnız yer adı ve sayılar.
-- hifz: ezberlenen bir bölüm. title: ekrandaki adı ("Yâsîn 1–40", "30. cüz" ya da kullanıcının yazdığı); sura, first, last: sure seçildiyse;
-- memorized_day: yeni dersin ezbere geçtiği gün (NULL = yeni ders); stability, difficulty: FSRS-6 kart durumu (NULL = hiç değerlendirilmedi);
-- rating: son değerlendirme (weak, good, strong); stuck: takıldığı yer. Günler yerel takvim günüdür (1970-01-01'den bu yana gün sayısı).
-- hifz_log: bir bölümün bir günkü tek kaydı; half = yarım kaldı (değerlendirme sayılmaz); prev: o günkü kayıttan önceki durum (JSON), düzeltmek için.
-- approach: Mim'in bir konuşmada denediği yol. outcome: NULL = sonuç bilinmiyor (sayılmaz), worked, failed.
CREATE TABLE hifz(id TEXT PRIMARY KEY,title TEXT NOT NULL CHECK(length(title) BETWEEN 1 AND 120),sura INTEGER CHECK(sura IS NULL OR sura BETWEEN 1 AND 114),first INTEGER CHECK(first IS NULL OR first>=1),last INTEGER CHECK(last IS NULL OR last>=first),created_at INTEGER NOT NULL,memorized_day INTEGER,stability REAL,difficulty REAL,last_day INTEGER,due_day INTEGER NOT NULL,rating TEXT CHECK(rating IS NULL OR rating IN ('weak','good','strong')),stuck TEXT NOT NULL DEFAULT '' CHECK(length(stuck)<=500));
CREATE TABLE hifz_log(hifz_id TEXT NOT NULL REFERENCES hifz(id) ON DELETE CASCADE,day INTEGER NOT NULL,rating TEXT NOT NULL CHECK(rating IN ('weak','good','strong','half')),at INTEGER NOT NULL,prev TEXT NOT NULL,PRIMARY KEY(hifz_id,day));
CREATE TABLE approach(thread_id TEXT PRIMARY KEY,kind TEXT NOT NULL CHECK(kind IN ('small_step','when_where','obstacle','goal')),outcome TEXT CHECK(outcome IS NULL OR outcome IN ('worked','failed')),created_at INTEGER NOT NULL);
"""

    /** v17 hatırlama ve ders — `semalar/v17-hatirlama-ders.sql` ile aynı (3.4.0, K90). */
    const val V17 = """-- v17: Mim'in eski sözleri bulması ve Arapça dersi (3.4.0, K90). Kişisel veridir.
-- recall: kullanıcının Mim'e yazdığı mesajın ya da hafıza kaydının anlam vektörü (türetilmiş; yedeğe girmez, yeniden kurulur).
-- kind: message (chat_message.id), memory (memory.id); model: vektörü üreten Anlam modeli. Kaynağı silinen ya da değişen vektör de silinir.
-- lesson: bir dersin yeri. key: "hazir:<no>" ya da "kitap:<kitap kimliği>"; pos: adım ya da sayfa numarası; done: bitti.
-- lesson_miss: yanlış yapılan soru; right: üst üste doğru sayısı, 2 olunca silinir; day: yeniden sorulacağı ilk gün.
CREATE TABLE recall(kind TEXT NOT NULL CHECK(kind IN ('message','memory')),ref TEXT NOT NULL,model TEXT NOT NULL,vec BLOB NOT NULL,PRIMARY KEY(kind,ref));
CREATE TRIGGER recall_message_del AFTER DELETE ON chat_message BEGIN DELETE FROM recall WHERE kind='message' AND ref=old.id; END;
CREATE TRIGGER recall_memory_del AFTER DELETE ON memory BEGIN DELETE FROM recall WHERE kind='memory' AND ref=old.id; END;
CREATE TRIGGER recall_memory_upd AFTER UPDATE OF text ON memory BEGIN DELETE FROM recall WHERE kind='memory' AND ref=old.id; END;
CREATE TABLE lesson(key TEXT PRIMARY KEY,pos INTEGER NOT NULL DEFAULT 0,done INTEGER NOT NULL DEFAULT 0 CHECK(done IN (0,1)),updated_at INTEGER NOT NULL);
CREATE TABLE lesson_miss(id TEXT PRIMARY KEY,right INTEGER NOT NULL DEFAULT 0,day INTEGER NOT NULL,updated_at INTEGER NOT NULL);
"""

    /** v18 Defterim etiketleri — `semalar/v18-etiket.sql` ile aynı (3.6.0, K93). */
    const val V18 = """-- Me'haz kütüphane veritabanı, sürüm 18 (3.6.0, K93): Defterim etiketleri.
-- kind + ref kaydı gösterir (bookmark, highlight, saved_passage); not vurgunun parçasıdır, etiketi de vurgununkidir.
-- name yazıldığı gibi, key küçük harfli hâli: aynı etiket bir kayda iki kez girmez. Kayıt silinince etiketi de silinir.
CREATE TABLE tag(kind TEXT NOT NULL CHECK(kind IN ('bookmark','highlight','passage')),ref TEXT NOT NULL,key TEXT NOT NULL,name TEXT NOT NULL,created_at INTEGER NOT NULL,PRIMARY KEY(kind,ref,key));
CREATE TRIGGER tag_bookmark_del AFTER DELETE ON bookmark BEGIN DELETE FROM tag WHERE kind='bookmark' AND ref=old.id; END;
CREATE TRIGGER tag_highlight_del AFTER DELETE ON highlight BEGIN DELETE FROM tag WHERE kind='highlight' AND ref=old.id; END;
CREATE TRIGGER tag_passage_del AFTER DELETE ON saved_passage BEGIN DELETE FROM tag WHERE kind='passage' AND ref=old.id; END;
"""

    /** v19 binlerce kitapta arama — `semalar/v19-buyuk-kutuphane.sql` ile aynı (3.7.0, K94). */
    const val V19 = """-- v19: binlerce kitapta arama (3.7.0, K94). Hepsi türetilmiş veridir; kitaplara ve kişisel veriye dokunmaz.
-- sem_sketch: anlam vektörlerinin kısa izi (her sayının işareti, 1 bit). Önce bütün izler hızla taranır, yalnız en yakın parçaların tam
-- vektörü okunur. Bir satır birkaç sayfanın aynı dildeki parçalarıdır: ids = sem_chunk.id (8'er bayt), bits = izler (küçük uçlu, art arda).
-- page_word: sayfanın kelime kökleri (rowid = page.id; title: başlıklar, text: metin). Metnin kendisi saklanmaz.
-- word_todo: kökleri yazılmayı bekleyen sayfalar; sayfa eklenince ya da değişince tetikleyiciler doldurur.
CREATE TABLE sem_sketch(id INTEGER PRIMARY KEY,gen INTEGER NOT NULL REFERENCES sem_gen(id) ON DELETE CASCADE,book_id TEXT NOT NULL REFERENCES book(id) ON DELETE CASCADE,lang TEXT NOT NULL CHECK(lang IN ('tr','ar')),ids BLOB NOT NULL,bits BLOB NOT NULL);
CREATE INDEX sem_sketch_book ON sem_sketch(book_id,gen);
CREATE VIRTUAL TABLE page_word USING fts5(title,text,content='',contentless_delete=1,tokenize='unicode61');
CREATE TABLE word_todo(page_id INTEGER PRIMARY KEY);
INSERT INTO word_todo SELECT id FROM page;
CREATE TRIGGER page_word_ins AFTER INSERT ON page BEGIN INSERT OR IGNORE INTO word_todo VALUES(new.id); END;
CREATE TRIGGER page_word_upd AFTER UPDATE OF blocks,title,searchable ON page BEGIN INSERT OR IGNORE INTO word_todo VALUES(new.id); END;
CREATE TRIGGER page_word_del AFTER DELETE ON page BEGIN DELETE FROM page_word WHERE rowid=old.id; DELETE FROM word_todo WHERE page_id=old.id; DELETE FROM sem_sketch WHERE book_id=old.book_id; END;
CREATE TRIGGER page_word_head_ins AFTER INSERT ON toc_user BEGIN INSERT OR IGNORE INTO word_todo SELECT id FROM page WHERE book_id=new.book_id AND no=new.page_no; END;
CREATE TRIGGER page_word_head_upd AFTER UPDATE OF title ON toc_user BEGIN INSERT OR IGNORE INTO word_todo SELECT id FROM page WHERE book_id=new.book_id AND no=new.page_no; END;
CREATE TRIGGER page_word_head_del AFTER DELETE ON toc_user BEGIN INSERT OR IGNORE INTO word_todo SELECT id FROM page WHERE book_id=old.book_id AND no=old.page_no; END;
DELETE FROM sem_gen;
"""

    /** v20 üç kip — `semalar/v20-uc-kip.sql` ile aynı (4.0.0, K96). */
    const val V20 = """-- v20: Me'haz üç kiptir: Bul, Sor, Tercüme (4.0.0, K96). Mim'in sohbet, hafıza, ezber ve ders tabloları kalkar.
DROP TABLE recall;
DROP TABLE approach;
DROP TABLE hifz_log;
DROP TABLE hifz;
DROP TABLE memory;
DROP TABLE chat_message;
DROP TABLE chat_thread;
DROP TABLE lesson;
DROP TABLE lesson_miss;
-- Milyonlarca sayfa (K97): page_fts artık metnin kopyasını tutmaz; yalnız dizindir ve yeniden kurulur.
-- text = ' ' + normalize(sayfa metni) + ' ' (kelime sınırı da dizinde aranır).
DROP TABLE page_fts;
CREATE VIRTUAL TABLE page_fts USING fts5(text,content='',contentless_delete=1,tokenize='trigram');
DELETE FROM search_index;
-- book_stat: kitabın sayıları; her açılışta milyonlarca sayfa sayılmasın. Türetilmiştir: sayfa değişince satır silinir, yazan iş bitince
-- yeniden yazılır; satır yoksa sayılar sayfalardan okunur. searchable: aranan, ocr: OCR'lı, checked: kontrol edilmiş sayfa sayısı;
-- first_id–last_id: kitabın page.id aralığı (kitap tek seferde yazıldığı için aralıklar çakışmaz).
CREATE TABLE book_stat(book_id TEXT PRIMARY KEY REFERENCES book(id) ON DELETE CASCADE,pages INTEGER NOT NULL,first_no INTEGER NOT NULL,last_no INTEGER NOT NULL,searchable INTEGER NOT NULL,ocr INTEGER NOT NULL,checked INTEGER NOT NULL,first_id INTEGER NOT NULL,last_id INTEGER NOT NULL) WITHOUT ROWID;
CREATE TRIGGER book_stat_ins AFTER INSERT ON page BEGIN DELETE FROM book_stat WHERE book_id=new.book_id; END;
CREATE TRIGGER book_stat_upd AFTER UPDATE OF book_id,no,searchable,ocr ON page BEGIN DELETE FROM book_stat WHERE book_id=new.book_id; END;
CREATE TRIGGER book_stat_del AFTER DELETE ON page BEGIN DELETE FROM book_stat WHERE book_id=old.book_id; DELETE FROM page_fts WHERE rowid=old.id; END;
-- sem_head: İçindekiler başlıklarının vektörleri; Sor önce sorunun hangi bölümlerde aranacağını bulur (K98). sem_sketch.kind: 0 parça, 1 başlık.
DELETE FROM sem_gen;
CREATE TABLE sem_head(id INTEGER PRIMARY KEY,gen INTEGER NOT NULL REFERENCES sem_gen(id) ON DELETE CASCADE,book_id TEXT NOT NULL REFERENCES book(id) ON DELETE CASCADE,page_no INTEGER NOT NULL,title TEXT NOT NULL,embedding BLOB NOT NULL);
CREATE INDEX sem_head_book ON sem_head(book_id,gen);
ALTER TABLE sem_sketch ADD COLUMN kind INTEGER NOT NULL DEFAULT 0 CHECK(kind IN (0,1));
-- page_tr: Tercüme kipinde istenen sayfaların tercümesi (K99). Yapay zekâ metnidir, kaynak sayılmaz; özgün metin değişince (source: sayfa
-- metninin SHA-256'sı) gösterilmez. view: 'akici' ya da 'kirik'; body: JSON. Kitap silinse de kalır (yabancı anahtar yok).
CREATE TABLE page_tr(book_id TEXT NOT NULL,page_no INTEGER NOT NULL,view TEXT NOT NULL CHECK(view IN ('akici','kirik')),source TEXT NOT NULL CHECK(length(source)=64),model TEXT NOT NULL,body TEXT NOT NULL,created_at INTEGER NOT NULL,PRIMARY KEY(book_id,page_no,view)) WITHOUT ROWID;
"""

    /** v21 hazırlık — `semalar/v21-hazirlik.sql` ile aynı (4.1.0, K101). */
    const val V21 = """-- v21: Sor soruyu yapay zekâya sorar, cevabı kitaplardan alır (4.1.0, K101). Telefondaki modeller kalktığı için anlam dizini de kalkar.
DROP TRIGGER page_word_del;
DROP TABLE sem_head;
DROP TABLE sem_sketch;
DROP TABLE sem_index;
DROP TABLE sem_chunk;
DROP TABLE sem_gen;
-- Akıcı tercüme kalktı; yalnız kırık mana saklanır.
DELETE FROM page_tr WHERE view='akici';
-- page_ask: sayfanın cevapladığı sorular (hazırlık). Yapay zekâ yazar, yalnız aramada kullanılır, kaynak olarak gösterilmez. body: her
-- satırda bir soru; boşsa sayfa hazırlanmış ama sorusu yoktur. source: sayfa metninin SHA-256'sı; metin değişince satır silinir ve
-- sayfa yeniden hazırlanır. Kitap silinse de kalır (yabancı anahtar yok).
CREATE TABLE page_ask(book_id TEXT NOT NULL,page_no INTEGER NOT NULL,source TEXT NOT NULL CHECK(length(source)=64),body TEXT NOT NULL,created_at INTEGER NOT NULL,PRIMARY KEY(book_id,page_no)) WITHOUT ROWID;
-- Bu soruların kökleri, page_word gibi türetilmiş. ask_page: sayfanın bütün soruları (rowid = page.id). ask_one: tek tek
-- (rowid = page.id * 32 + sıra). İkisini de word_todo sırası yazar.
CREATE VIRTUAL TABLE ask_page USING fts5(text,content='',contentless_delete=1,tokenize='unicode61');
CREATE VIRTUAL TABLE ask_one USING fts5(text,content='',contentless_delete=1,tokenize='unicode61');
CREATE TRIGGER page_ask_ins AFTER INSERT ON page_ask BEGIN INSERT OR IGNORE INTO word_todo SELECT id FROM page WHERE book_id=new.book_id AND no=new.page_no; END;
CREATE TRIGGER page_word_del AFTER DELETE ON page BEGIN DELETE FROM page_word WHERE rowid=old.id; DELETE FROM ask_page WHERE rowid=old.id; DELETE FROM ask_one WHERE rowid BETWEEN old.id*32 AND old.id*32+31; DELETE FROM word_todo WHERE page_id=old.id; END;
"""

    /** v22 eski sorular, aynı eser — `semalar/v22-eski-sorular.sql` ile aynı (4.2.0, K104). */
    const val V22 = """-- v22: eski sorular ve aynı eserin öbür dildeki kitabı (4.2.0, K104).
-- asked: Sor'a yazılan soru ve cevabı. key: sorunun normalize yazısı; scope: aranan kitapların özeti ('' = hepsi). body: JSON, cevabın
-- dayandığı yerler (kitap, sayfa, gösterilen parça, cümleler); boşsa cevap alınamamıştır. Yer gösterilirken sayfada aynen aranır,
-- bulunamazsa gösterilmez. Yapay zekâya gönderilmez, aramada kullanılmaz.
CREATE TABLE asked(key TEXT NOT NULL CHECK(length(key) BETWEEN 1 AND 2000),scope TEXT NOT NULL,question TEXT NOT NULL,body TEXT NOT NULL,created_at INTEGER NOT NULL,PRIMARY KEY(key,scope)) WITHOUT ROWID;
-- same_work: aynı eserin öbür dildeki kitabı. NULL: uygulama adlardan bulur; '' : kullanıcı "Yok" dedi; değilse kitabın kimliği.
-- Bağlı kitap silinse de kayıt kalır (yabancı anahtar yok).
ALTER TABLE book ADD COLUMN same_work TEXT CHECK(same_work IS NULL OR length(same_work)<=64);
"""

    /** v23 Kürtçe, kaydın yenisi, bekleyen kitaplar — `semalar/v23-kurtce-bekleyenler.sql` ile aynı (4.3.0, K106). */
    const val V23 = """-- v23: Kürtçe kitaplar, kaydın son değiştiği an ve henüz telefonda olmayan kitapların bilgisi (4.3.0, K106).
-- kurdish: kitap Kürtçedir. lang yazının yönünü söylemeye devam eder: Latin harfli Kürtçe 'tr', Arap harfli Kürtçe 'ar'.
-- repo_path: kitabın, kullanıcının kendi kitap deposundaki yolu; NULL = oradan gelmedi.
-- edited_at: kullanıcının kitap bilgisini son değiştirdiği an; highlight.updated_at: vurgunun ya da notunun son değiştiği an (NULL: hiç
-- değişmedi). Kişisel yedek birleştirilirken yenisi kalır.
ALTER TABLE book ADD COLUMN kurdish INTEGER NOT NULL DEFAULT 0 CHECK(kurdish IN (0,1));
ALTER TABLE book ADD COLUMN repo_path TEXT CHECK(repo_path IS NULL OR length(repo_path) BETWEEN 1 AND 1024);
ALTER TABLE book ADD COLUMN edited_at INTEGER CHECK(edited_at IS NULL OR edited_at>0);
ALTER TABLE highlight ADD COLUMN updated_at INTEGER CHECK(updated_at IS NULL OR updated_at>0);
-- book_wait, toc_wait: kişisel yedekten dönen ama telefonda olmayan kitapların bilgisi, son sayfası (page_no, read_at) ve kullanıcının
-- İçindekiler başlıkları. Aynı kitap yeniden eklenince uygulanır ve buradan silinir. Kişisel veridir, yedeğe girer.
CREATE TABLE book_wait(id TEXT PRIMARY KEY,title TEXT NOT NULL,title_ar TEXT,author TEXT,lang TEXT NOT NULL,lang_mixed INTEGER NOT NULL,kurdish INTEGER NOT NULL,category TEXT,category_auto INTEGER NOT NULL,volume TEXT,edition TEXT,commentary_of TEXT,same_work TEXT,archived_at INTEGER,edited_at INTEGER,source_kind TEXT,source_name TEXT,repo_path TEXT,page_no INTEGER,read_at INTEGER) WITHOUT ROWID;
CREATE TABLE toc_wait(id TEXT PRIMARY KEY,book_id TEXT NOT NULL,page_no INTEGER NOT NULL,title TEXT NOT NULL,level INTEGER NOT NULL,hidden INTEGER NOT NULL,created_at INTEGER NOT NULL) WITHOUT ROWID;
"""

    val GECISLER: List<Gecis> = listOf(
        Gecis(1, "v1 okuyucu şeması") { it.betik(V1) },
        Gecis(2, "kitap bilgisi: ilim dalı ve cilt") { it.betik(V2) },
        Gecis(3, "arama dizini durumu") { it.betik(V3) },
        Gecis(4, "Defterim pasajları") { it.betik(V4) },
        Gecis(5, "kitap arşivi") { it.betik(V5) },
        Gecis(6, "anlam dizini") { it.betik(V6) },
        Gecis(7, "Mim sohbet geçmişi") { it.betik(V7) },
        Gecis(8, "Ayn sohbetleri (sohbet kipine 'ayn')") { it.betik(V8) },
        Gecis(9, "künye ve şerh bağlantısı") { it.betik(V9) },
        Gecis(10, "belge kaynağı ve otomatik ilim dalı") { it.betik(V10) },
        Gecis(11, "OCR ile okunan sayfalar ve düzeltme") { it.betik(V11) },
        Gecis(12, "kullanıcının İçindekiler başlıkları ve kitap dili") { it.betik(V12) },
        Gecis(13, "kullanıcının sayfa düzeltmeleri") { it.betik(V13) },
        Gecis(14, "anlam dizininde parça dili") { it.betik(V14) },
        Gecis(15, "Mim'in hafızası") { it.betik(V15) },
        Gecis(16, "ezber defteri") { it.betik(V16) },
        Gecis(17, "hatırlama ve Arapça dersi") { it.betik(V17) },
        Gecis(18, "Defterim etiketleri") { it.betik(V18) },
        Gecis(19, "binlerce kitapta arama") { it.betik(V19) },
        Gecis(20, "üç kip: Bul, Sor, Tercüme") { it.betik(V20) },
        Gecis(21, "Sor için hazırlık") { it.betik(V21) },
        Gecis(22, "eski sorular, aynı eser") { it.betik(V22) },
        Gecis(23, "Kürtçe, kaydın yenisi, bekleyen kitaplar") { it.betik(V23) },
    )

    /**
     * Kütüphane veritabanını açar ve şemayı günceller. Yükseltmeden önce yedek `yedekKlasoru`na
     * yazılır. Hata olursa bağlantı kapatılır ve hata yukarı iletilir (veri silinmez).
     */
    fun ac(dosya: File, yedekKlasoru: File): Veritabani {
        val vt = Veritabani.ac(dosya)
        try {
            // Onlarca GB'lık kitap metni telefonda ikinci kez yazılamaz; kitaplar yeniden eklenebilir, kişisel kayıtlar kopyalanır (K97).
            GecisYoneticisi.uygula(vt, GECISLER, yedekKlasoru) { v, hedef ->
                if (dosya.length() < TAM_KOPYA_SINIRI) v.yedekle(hedef) else tr.mehaz.app.core.database.yedek.Yedek.kopyala(dosya, hedef, sayfalar = false)
            }
        } catch (t: Throwable) {
            vt.close()
            throw t
        }
        return vt
    }
}
