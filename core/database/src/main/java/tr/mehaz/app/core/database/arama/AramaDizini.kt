package tr.mehaz.app.core.database.arama

import tr.mehaz.app.core.database.SqliteHatasi
import tr.mehaz.app.core.database.Veritabani

/**
 * Lafız dizini (ARAMA.md 2–3): her aranır sayfanın normalize metni `page_fts`'te (FTS5 trigram, rowid = page.id).
 *
 * - Dizin türetilmiş veridir; kitabın metninden her an yeniden üretilebilir. Kaynak metne dokunulmaz.
 * - Artımlı ve kaldığı yerden sürer: her kitap küçük partilerle yazılır; her parti dizin satırlarını ve
 *   `search_index.next_idx`'i tek işlemde ilerletir. Uygulama kapanırsa sonraki çalışmada aynı yerden devam eder.
 * - Aynı iş anahtarı (kitap, metin sürümü, normalizasyon sürümü): iş tekrar çalışırsa aynı sonucu verir.
 *   Sürümlerden biri değişirse o kitabın dizini silinip baştan kurulur.
 * - Kütüphanede artık olmayan sayfaların dizin satırları silinir.
 * - Dizin bozuksa (SQLITE_CORRUPT) bütün dizin silinip yeniden kurulur; başka hatada dizine dokunulmaz.
 * - Yer azsa (çağıranın [calis] `yerVar` denetimi) durur; dizin kaynak metnin yaklaşık 2–3 katı yer kaplar.
 */
class AramaDizini(private val vt: Veritabani, private val saat: () -> Long = System::currentTimeMillis) {

    /** [hazirSayfa]/[toplamSayfa]: aranır sayfalar. [hazir] yalnız bütün kitaplar gerçekten bitince true. */
    data class Durum(val hazirSayfa: Int, val toplamSayfa: Int, val hazirKitap: Int, val toplamKitap: Int) {
        val hazir: Boolean get() = hazirKitap == toplamKitap
    }

    /** Dizinin şu anki durumu (kitaplar ve aranır sayfalar, durum kaydına bakarak). */
    fun durum(): Durum {
        var hazirSayfa = 0
        var toplamSayfa = 0
        var hazirKitap = 0
        var toplamKitap = 0
        vt.sorgu(
            """SELECT b.text_revision,
                      (SELECT count(*) FROM page p WHERE p.book_id=b.id AND p.searchable=1),
                      s.text_revision, s.norm_version, s.indexed_pages, s.done
               FROM book b LEFT JOIN search_index s ON s.book_id=b.id""",
        ) { r ->
            val toplam = r.int(1)
            val gecerli = r.intVeyaBos(2) == r.int(0) && r.intVeyaBos(3) == AramaNormu.SURUM
            toplamKitap++
            toplamSayfa += toplam
            if (gecerli) {
                hazirSayfa += minOf(r.int(4), toplam)
                if (r.int(5) == 1) hazirKitap++
            }
        }
        return Durum(hazirSayfa, toplamSayfa, hazirKitap, toplamKitap)
    }

    enum class Sonuc { HAZIR, IPTAL, YER_YOK }

    /**
     * Eksik dizini tamamlar. [iptalMi] ve [yerVar] her partiden önce sorulur; iptalde veya yer azaldığında iş
     * yarıda bırakılır (sonra kaldığı yerden sürer). [ilerleme] her partiden sonra çağrılır (sayım bellekte
     * tutulur, veritabanı yeniden sayılmaz). Dizin bozuksa (SQLITE_CORRUPT) bir kez yeniden kurulur; başka
     * hatalar (ör. kilit beklemesi) olduğu gibi yukarı gider, dizin silinmez.
     */
    fun calis(
        parti: Int = PARTI,
        iptalMi: () -> Boolean = { false },
        yerVar: () -> Boolean = { true },
        ilerleme: (Durum) -> Unit = {},
    ): Sonuc {
        require(parti > 0)
        return try {
            tur(parti, iptalMi, yerVar, ilerleme)
        } catch (e: SqliteHatasi) {
            if (e.birincilKod != SQLITE_CORRUPT) throw e
            yenidenKur()
            tur(parti, iptalMi, yerVar, ilerleme)
        }
    }

    private fun tur(parti: Int, iptalMi: () -> Boolean, yerVar: () -> Boolean, ilerleme: (Durum) -> Unit): Sonuc {
        // Artık olmayan sayfa ve kitapların kalıntıları.
        vt.islem {
            vt.calistir("DELETE FROM page_fts WHERE rowid NOT IN (SELECT id FROM page)")
            vt.calistir("DELETE FROM search_index WHERE book_id NOT IN (SELECT id FROM book)")
        }
        val kitaplar = vt.sorgu("SELECT id, text_revision FROM book ORDER BY added_at, rowid") { it.metin(0)!! to it.int(1) }
        for ((kitap, surum) in kitaplar) kitabiHazirla(kitap, surum)
        var d = durum()
        for ((kitap, surum) in kitaplar) {
            if (!bitmemis(kitap, surum)) continue
            while (true) {
                if (iptalMi()) return Sonuc.IPTAL
                if (!yerVar()) return Sonuc.YER_YOK
                val (yazilan, bitti) = partiYaz(kitap, parti)
                d = d.copy(hazirSayfa = d.hazirSayfa + yazilan, hazirKitap = d.hazirKitap + if (bitti) 1 else 0)
                ilerleme(d)
                if (bitti) break
            }
        }
        return if (durum().hazir) Sonuc.HAZIR else Sonuc.IPTAL
    }

    /**
     * FTS5 bütünlük denetimi. Yazma kilidi ister ve büyük dizinde saniyeler sürer; bu yüzden kendiliğinden
     * çalışmaz. Dizin bozuksa ([onar] ise) yeniden kurar ve false döner; başka hata yukarı gider.
     */
    fun butunlukDenetle(onar: Boolean = true): Boolean = try {
        vt.calistir("INSERT INTO page_fts(page_fts, rank) VALUES('integrity-check', 1)")
        true
    } catch (e: SqliteHatasi) {
        if (e.birincilKod != SQLITE_CORRUPT) throw e
        // Sistem ekranı onarmadan önce kullanıcıya sorar (Görev 4.3): onar=false ise yalnız sonucu döner.
        if (onar) yenidenKur()
        false
    }

    /**
     * Bütün dizini siler; sonraki [calis] baştan kurar. Kaynak metne dokunmaz. Tablo bozuk olsa da çalışsın diye
     * silinip v1 şemasındaki tanımıyla yeniden oluşturulur.
     */
    fun yenidenKur() {
        vt.islem {
            vt.betik("DROP TABLE IF EXISTS page_fts; $FTS_TANIMI")
            vt.calistir("DELETE FROM search_index")
        }
    }

    /** Durum kaydı bu kitabın güncel sürümüyle değilse kitabın dizinini siler ve baştan başlatır. Bitmişse false. */
    private fun kitabiHazirla(kitap: String, surum: Int): Boolean = vt.islem {
        val kayit = vt.tek("SELECT text_revision, norm_version, done FROM search_index WHERE book_id=?", kitap) {
            Triple(it.int(0), it.int(1), it.int(2))
        }
        if (kayit != null && kayit.first == surum && kayit.second == AramaNormu.SURUM) return@islem kayit.third == 0
        vt.calistir("DELETE FROM page_fts WHERE rowid IN (SELECT id FROM page WHERE book_id=?)", kitap)
        val toplam = vt.tek("SELECT count(*) FROM page WHERE book_id=? AND searchable=1", kitap) { it.int(0) } ?: 0
        vt.calistir(
            """INSERT INTO search_index(book_id,text_revision,norm_version,next_idx,indexed_pages,total_pages,done,updated_at)
               VALUES(?,?,?,0,0,?,0,?)
               ON CONFLICT(book_id) DO UPDATE SET text_revision=excluded.text_revision, norm_version=excluded.norm_version,
                 next_idx=0, indexed_pages=0, total_pages=excluded.total_pages, done=0, updated_at=excluded.updated_at""",
            kitap, surum, AramaNormu.SURUM, toplam, saat(),
        )
        true
    }

    private fun bitmemis(kitap: String, surum: Int): Boolean =
        vt.tek("SELECT done FROM search_index WHERE book_id=? AND text_revision=? AND norm_version=?", kitap, surum, AramaNormu.SURUM) { it.int(0) } == 0

    private class Satir(val id: Long, val sira: Int, val metin: String)

    /** Bir parti yazar: (yazılan sayfa, kitap bitti mi). Metin işlemden önce hazırlanır (yazma kilidi kısa sürsün). */
    private fun partiYaz(kitap: String, parti: Int): Pair<Int, Boolean> {
        val bas = vt.tek("SELECT next_idx FROM search_index WHERE book_id=?", kitap) { it.int(0) } ?: return 0 to true
        // Ham satırlar okunur; normalizasyon bağlantı kilidi dışında yapılır (içe aktarma beklemesin).
        val satirlar = vt.sorgu(
            "SELECT id, idx, blocks FROM page WHERE book_id=? AND idx>=? AND searchable=1 ORDER BY idx LIMIT ?",
            kitap, bas, parti,
        ) { r -> Triple(r.long(0), r.int(1), r.metin(2) ?: "[]") }
            .map { (id, sira, bloklar) -> Satir(id, sira, AramaNormu.normallestir(SayfaMetni.cikar(bloklar))) }
        val bitti = satirlar.size < parti
        val yazildi = vt.islem {
            // Başka bir çalışma aynı partiyi yazdıysa tekrar yazılmaz; sonraki turda kaldığı yerden okunur.
            val simdi = vt.tek("SELECT next_idx FROM search_index WHERE book_id=?", kitap) { it.int(0) }
            if (simdi != bas) return@islem false
            for (s in satirlar) {
                vt.calistir("DELETE FROM page_fts WHERE rowid=?", s.id)
                vt.calistir("INSERT INTO page_fts(rowid,text) VALUES(?,?)", s.id, s.metin)
            }
            val sonraki = satirlar.lastOrNull()?.let { it.sira + 1 } ?: bas
            vt.calistir(
                "UPDATE search_index SET next_idx=?, indexed_pages=indexed_pages+?, done=?, updated_at=? WHERE book_id=?",
                sonraki, satirlar.size, if (bitti) 1 else 0, saat(), kitap,
            )
            true
        }
        return if (yazildi) satirlar.size to bitti else 0 to false
    }

    companion object {
        const val PARTI = 200
        private const val SQLITE_CORRUPT = 11

        /** `semalar/v1-reader.sql` ile aynı (AramaDiziniTest denetler). */
        const val FTS_TANIMI = "CREATE VIRTUAL TABLE page_fts USING fts5(text,tokenize='trigram');"
    }
}
