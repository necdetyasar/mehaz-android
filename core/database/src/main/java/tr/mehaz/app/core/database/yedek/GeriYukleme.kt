package tr.mehaz.app.core.database.yedek

import tr.mehaz.app.core.database.GecisYoneticisi
import tr.mehaz.app.core.database.KutuphaneSemasi
import tr.mehaz.app.core.database.Veritabani
import tr.mehaz.app.core.database.kitap.SayfaDuzeltme
import java.io.File

/**
 * Yedekten geri yükleme (Görev 4.2b, VERI.md "Yedek"): doğrulanmış yedek → deneme gösterimi ([plan]) →
 * mevcut verinin kopyası → tek işlem içinde değiştirme ([uygula]). Sessiz üzerine yazma yoktur: her değişiklik
 * deneme gösteriminde sayıyla görünür.
 *
 * - **Tam** yedek: kütüphanenin tamamı (kitaplar, sayfalar, dizin, kişisel veri, okuyucu ayarları) yedektekiyle
 *   değiştirilir. Cihazda olup yedekte olmayan kitap ve kayıtlar gider (deneme gösteriminde ayrıca yazılır).
 * - **Kişisel** yedek: birleştirilir. Yedekteki kayıt cihazda yoksa eklenir; aynı kayıt farklıysa yedekteki gelir;
 *   cihazda olup yedekte olmayan kayıt kalır. Kitap bilgisi (ad, müellif, ilim dalı, cilt) yalnız kütüphanede
 *   bulunan kitaplara uygulanır; kütüphanede olmayan kitabın son sayfası atlanır, işaretleri yine eklenir.
 *
 * [yedekVt], [Yedek.ac] ile açılmış kopyadır; eski şemadaysa önce bu kopyada güncel şemaya yükseltilir.
 */
class GeriYukleme(private val vt: Veritabani) {

    /** Deneme gösteriminden sonra veri değişti; onaylanan plan artık doğru değil. Hiçbir şey değişmedi. */
    class PlanDegisti(val yeni: Plan) : Exception("Deneme gösteriminden sonra veri değişti.")

    /** Bir kayıt türünde: eklenecek, yedektekiyle değişecek ve (tam yedekte) silinecek sayısı. */
    data class Degisim(val eklenecek: Int, val degisecek: Int, val silinecek: Int) {
        val bos: Boolean get() = eklenecek == 0 && degisecek == 0 && silinecek == 0
    }

    data class Plan(
        val kapsam: YedekKapsami,
        val mevcut: YedekSayilari,
        val yedek: YedekSayilari,
        val kitap: Degisim,
        val konum: Degisim,
        val yerImi: Degisim,
        val vurgu: Degisim,
        val pasaj: Degisim,
        val ayar: Degisim,
        /** Tam yedekte: cihazda olup yedekte olmayan, silinecek kitapların adları. */
        val gidecekKitaplar: List<String>,
        /** Kişisel yedekte: yedekte adı geçen ama kütüphanede olmayan kitaplar (bilgisi ve son sayfası uygulanmaz). */
        val eksikKitaplar: List<String>,
        /** Değişmeden önce alınacak kopyanın yaklaşık boyutu ve yedeğin uygulanması için gereken boş yer. */
        val gerekenYer: Long,
        /** Mim sohbetleri (v7); birim sohbettir, mesajları sohbetle birlikte gelir. */
        val sohbet: Degisim = Degisim(0, 0, 0),
        /** Kullanıcının İçindekiler başlıkları (v12, 3.0.0). */
        val baslik: Degisim = Degisim(0, 0, 0),
        /** Kullanıcının düzelttiği ya da kontrol ettiği sayfalar (v13, 3.0.3). */
        val duzeltme: Degisim = Degisim(0, 0, 0),
        /** Mim'in hafızası (v15, 3.3.0): iki kapsamda da yalnız eklenir; cihazdaki silinmez ve değişmez. */
        val hafiza: Degisim = Degisim(0, 0, 0),
        /** Ezber defteri (v16, 3.3.2): iki kapsamda da yalnız eklenir; cihazdaki bölümün günü ve kaydı değişmez. */
        val ezber: Degisim = Degisim(0, 0, 0),
        /** Defterim etiketleri (v18, 3.6.0): kişiselde eklenir; tamda yedektekiyle değişir. */
        val etiket: Degisim = Degisim(0, 0, 0),
    ) {
        val degisiklikYok: Boolean
            get() = listOf(kitap, konum, yerImi, vurgu, pasaj, ayar, sohbet, baslik, duzeltme, hafiza, ezber, etiket).all { it.bos }
    }

    /** Yedek kopyasını güncel şemaya yükseltir (kopyada; özgün yedek dosyasına dokunulmaz). */
    fun hazirla(yedekVt: File) {
        val onceki = Veritabani.ac(yedekVt).use { y ->
            GecisYoneticisi.uygula(y, KutuphaneSemasi.GECISLER, File(yedekVt.parentFile, "gecis")).onceki
        }
        File(yedekVt.parentFile, "gecis").deleteRecursively()
        // 1.24.0 (K66): v9'dan eski yedekte baskı ve şerh bağı yoktur (NULL). Geri yüklemede cihazdaki değerler
        // silinmesin diye kopyaya cihazdakiler yazılır (yalnız kopya; özgün yedek dosyasına dokunulmaz).
        if (onceki in 1 until BASKI_SURUMU) {
            ekli(yedekVt) {
                vt.calistir(
                    """UPDATE y.book SET edition=(SELECT m.edition FROM main.book m WHERE m.id=book.id),
                       commentary_of=(SELECT m.commentary_of FROM main.book m WHERE m.id=book.id)""",
                )
            }
        }
        // 3.0.0 (11.6): v12'den eski yedekte kitap dili elle değiştirilemezdi; cihazda elle seçilmiş dil ve "Karma"
        // işareti eski yedekle geri alınmasın diye kopyaya cihazdakiler yazılır.
        if (onceki in 1 until DIL_SURUMU) {
            ekli(yedekVt) {
                vt.calistir(
                    """UPDATE y.book SET lang=coalesce((SELECT m.lang FROM main.book m WHERE m.id=book.id), lang),
                       lang_mixed=coalesce((SELECT m.lang_mixed FROM main.book m WHERE m.id=book.id), lang_mixed)""",
                )
            }
        }
    }

    fun plan(yedekVt: File, kapsam: YedekKapsami): Plan = ekli(yedekVt) {
        val mevcut = Yedek.say(vt)
        val yedek = say("y")
        fun n(sql: String) = vt.tek(sql) { it.int(0) } ?: 0
        val gereken = (vt.dosya?.let { it.length() + File(it.path + "-wal").length() } ?: 0L) + yedekVt.length() * 2

        if (kapsam == YedekKapsami.TAM) {
            fun tablo(t: String, ayni: String) = Degisim(
                eklenecek = n("SELECT count(*) FROM y.$t s WHERE NOT EXISTS (SELECT 1 FROM main.$t m WHERE $ayni)"),
                degisecek = 0,
                silinecek = n("SELECT count(*) FROM main.$t m WHERE NOT EXISTS (SELECT 1 FROM y.$t s WHERE $ayni)"),
            )
            return@ekli Plan(
                kapsam, mevcut, yedek,
                kitap = tablo("book", "m.id=s.id").copy(degisecek = n(KITAP_FARKLI)),
                konum = tablo("position", "m.book_id=s.book_id").copy(degisecek = n(KONUM_FARKLI)),
                yerImi = tablo("bookmark", "m.id=s.id"),
                vurgu = tablo("highlight", "m.id=s.id").copy(degisecek = n(VURGU_FARKLI)),
                pasaj = tablo("saved_passage", "m.id=s.id").copy(degisecek = n(PASAJ_FARKLI)),
                ayar = tablo("pref", "m.key=s.key").copy(degisecek = n(AYAR_FARKLI)),
                sohbet = tablo("chat_thread", "m.id=s.id").copy(degisecek = n(SOHBET_FARKLI)),
                baslik = tablo("toc_user", "m.id=s.id").copy(degisecek = n(BASLIK_FARKLI)),
                duzeltme = tablo("page_edit", "m.book_id=s.book_id AND m.page_no=s.page_no").copy(degisecek = n(DUZELTME_FARKLI)),
                hafiza = Degisim(n(HAFIZA_YENI), 0, 0),
                ezber = Degisim(n(EZBER_YENI), 0, 0),
                etiket = tablo("tag", "m.kind=s.kind AND m.ref=s.ref AND m.key=s.key"),
                gidecekKitaplar = vt.sorgu("SELECT title FROM main.book m WHERE NOT EXISTS (SELECT 1 FROM y.book s WHERE s.id=m.id) ORDER BY title") { it.metin(0) ?: "" },
                eksikKitaplar = emptyList(),
                gerekenYer = gereken,
            )
        }
        Plan(
            kapsam, mevcut, yedek,
            kitap = Degisim(0, n(KITAP_FARKLI), 0),
            konum = Degisim(
                n("SELECT count(*) FROM y.position s WHERE s.book_id IN (SELECT id FROM main.book) AND NOT EXISTS (SELECT 1 FROM main.position m WHERE m.book_id=s.book_id)"),
                n(KONUM_FARKLI), 0,
            ),
            yerImi = Degisim(n("SELECT count(*) FROM y.bookmark s WHERE NOT EXISTS (SELECT 1 FROM main.bookmark m WHERE m.id=s.id OR (m.book_id=s.book_id AND m.page_no=s.page_no))"), 0, 0),
            vurgu = Degisim(n("SELECT count(*) FROM y.highlight s WHERE NOT EXISTS (SELECT 1 FROM main.highlight m WHERE m.id=s.id)"), n(VURGU_FARKLI), 0),
            pasaj = Degisim(
                n("SELECT count(*) FROM y.saved_passage s WHERE NOT EXISTS (SELECT 1 FROM main.saved_passage m WHERE m.id=s.id OR (m.book_id=s.book_id AND m.page_no=s.page_no AND m.quote=s.quote))"),
                n(PASAJ_FARKLI_BIRLESTIRME), 0,
            ),
            ayar = Degisim(n("SELECT count(*) FROM y.pref s WHERE NOT EXISTS (SELECT 1 FROM main.pref m WHERE m.key=s.key)"), n(AYAR_FARKLI), 0),
            sohbet = Degisim(n("SELECT count(*) FROM y.chat_thread s WHERE NOT EXISTS (SELECT 1 FROM main.chat_thread m WHERE m.id=s.id)"), n(SOHBET_FARKLI_BIRLESTIRME), 0),
            baslik = Degisim(
                n("SELECT count(*) FROM y.toc_user s WHERE s.book_id IN (SELECT id FROM main.book) AND NOT EXISTS (SELECT 1 FROM main.toc_user m WHERE m.id=s.id)"),
                0, 0,
            ),
            duzeltme = Degisim(
                n("SELECT count(*) FROM y.page_edit s WHERE NOT EXISTS (SELECT 1 FROM main.page_edit m WHERE m.book_id=s.book_id AND m.page_no=s.page_no)"),
                n("$DUZELTME_FARKLI AND s.updated_at>m.updated_at"), 0,
            ),
            hafiza = Degisim(n(HAFIZA_YENI), 0, 0),
            ezber = Degisim(n(EZBER_YENI), 0, 0),
            etiket = Degisim(n(ETIKET_YENI), 0, 0),
            gidecekKitaplar = emptyList(),
            eksikKitaplar = vt.sorgu("SELECT title FROM y.book s WHERE NOT EXISTS (SELECT 1 FROM main.book m WHERE m.id=s.id) ORDER BY title") { it.metin(0) ?: "" },
            gerekenYer = gereken,
        )
    }

    /**
     * Yedeği uygular. Önce mevcut veritabanının tam kopyası [oncekiKopya] dosyasına yazılır (alınamazsa hiçbir şey
     * değişmez). Değişiklik tek işlemdedir: yabancı anahtar denetimi geçmezse veya herhangi bir adım hata verirse
     * hepsi geri alınır. Dönen değer uygulamadan sonraki sayılardır.
     */
    fun uygula(yedekVt: File, kapsam: YedekKapsami, oncekiKopya: File, onaylanan: Plan? = null): YedekSayilari {
        // Kullanıcının gördüğü plan hâlâ geçerli mi (bu arada not, kitap vb. eklenmiş olabilir)?
        if (onaylanan != null) {
            val yeni = plan(yedekVt, kapsam)
            if (yeni.copy(gerekenYer = 0) != onaylanan.copy(gerekenYer = 0)) throw PlanDegisti(yeni)
        }
        vt.yedekle(oncekiKopya)
        ekli(yedekVt) {
            vt.islem {
                if (kapsam == YedekKapsami.TAM) tamDegistir() else { birlestir(); SayfaDuzeltme.saklananlariUygula(vt) }
                vt.calistir("INSERT OR IGNORE INTO main.memory SELECT * FROM y.memory")
                vt.calistir("INSERT OR IGNORE INTO main.approach SELECT * FROM y.approach")
                // Cihazda zaten bulunan bölümün eski günleri de gelir; şimdiki durumu ve kendi günleri değişmez.
                vt.calistir("INSERT OR IGNORE INTO main.hifz SELECT * FROM y.hifz")
                vt.calistir("INSERT OR IGNORE INTO main.hifz_log SELECT * FROM y.hifz_log")
                vt.calistir("INSERT OR IGNORE INTO main.lesson SELECT * FROM y.lesson")
                vt.calistir("INSERT OR IGNORE INTO main.lesson_miss SELECT * FROM y.lesson_miss")
                val ihlal = vt.sorgu("PRAGMA main.foreign_key_check") { it.metin(0) }
                if (ihlal.isNotEmpty()) throw YedekHatasi("Yedek uygulanamadı: kayıtlar birbirini tutmuyor. Hiçbir veri değişmedi.")
            }
        }
        return Yedek.say(vt)
    }

    private fun tamDegistir() {
        // Çocuk tablolardan başlayarak boşalt, sonra ana tablolardan başlayarak yedektekini yaz.
        for (t in listOf("page_fts", "search_index", "position", "toc", "toc_user", "page", "book", "bookmark", "highlight", "saved_passage", "pref", "chat_message", "chat_thread", "page_edit", "tag")) {
            vt.calistir("DELETE FROM main.$t")
        }
        for (t in listOf("book", "page", "toc", "toc_user", "position", "search_index", "bookmark", "highlight", "saved_passage", "pref", "chat_thread", "chat_message", "page_edit", "tag")) {
            vt.calistir("INSERT INTO main.$t SELECT * FROM y.$t")
        }
        vt.calistir("INSERT INTO main.page_fts(rowid, text) SELECT rowid, text FROM y.page_fts")
    }

    private fun birlestir() {
        vt.calistir(
            // K73: dal değişiyorsa "otomatik" işareti yedektekinden gelir; değişmiyorsa cihazdaki kalır.
            """UPDATE main.book SET category_auto=CASE WHEN main.book.category IS s.category THEN main.book.category_auto ELSE s.category_auto END,
                  title=s.title, title_ar=s.title_ar, author=s.author, lang=s.lang, lang_mixed=s.lang_mixed, category=s.category, volume=s.volume, edition=s.edition, commentary_of=s.commentary_of, archived_at=s.archived_at
               FROM y.book s WHERE main.book.id=s.id AND ($KITAP_FARK_KOSULU)""",
        )
        vt.calistir(
            """INSERT INTO main.position(book_id,page_no,updated_at)
               SELECT book_id,page_no,updated_at FROM y.position WHERE book_id IN (SELECT id FROM main.book)
               ON CONFLICT(book_id) DO UPDATE SET page_no=excluded.page_no, updated_at=excluded.updated_at""",
        )
        vt.calistir("INSERT OR IGNORE INTO main.bookmark SELECT * FROM y.bookmark")
        // 3.0.0 (K76): kullanıcının İçindekiler başlıkları; yalnız cihazda bulunan kitaplara, kimlik yoksa eklenir.
        vt.calistir("INSERT OR IGNORE INTO main.toc_user SELECT * FROM y.toc_user WHERE book_id IN (SELECT id FROM main.book)")
        // 3.0.3 (v13): düzeltilen ve kontrol edilen sayfalar. Aynı sayfada iki kayıt varsa yenisi kalır; kitabı kütüphanede
        // olmayan kayıt da saklanır, kitap yeniden eklenince uygulanır.
        vt.calistir(
            """INSERT INTO main.page_edit(book_id,page_no,blocks,ocr,ocr_conf,edited_at,updated_at)
               SELECT book_id,page_no,blocks,ocr,ocr_conf,edited_at,updated_at FROM y.page_edit WHERE true
               ON CONFLICT(book_id,page_no) DO UPDATE SET blocks=excluded.blocks, ocr=excluded.ocr, ocr_conf=excluded.ocr_conf,
                 edited_at=excluded.edited_at, updated_at=excluded.updated_at WHERE excluded.updated_at>page_edit.updated_at""",
        )
        vt.calistir(
            """UPDATE main.highlight SET book_id=s.book_id, page_no=s.page_no, block=s.block, start=s.start, "end"=s."end",
                  color=s.color, quote=s.quote, note=s.note, text_revision=s.text_revision, created_at=s.created_at
               FROM y.highlight s WHERE main.highlight.id=s.id""",
        )
        vt.calistir("INSERT OR IGNORE INTO main.highlight SELECT * FROM y.highlight")
        vt.calistir(
            """UPDATE main.saved_passage SET page_no=s.page_no, quote=s.quote, marks=s.marks, terms=s.terms,
                  text_revision=s.text_revision, created_at=s.created_at, book_id=s.book_id
               FROM y.saved_passage s WHERE main.saved_passage.id=s.id
                 AND NOT EXISTS (SELECT 1 FROM main.saved_passage o WHERE o.book_id=s.book_id AND o.page_no=s.page_no AND o.quote=s.quote AND o.id<>s.id)""",
        )
        vt.calistir("INSERT OR IGNORE INTO main.saved_passage SELECT * FROM y.saved_passage")
        // 3.6.0 (v18): yedekteki etiketler eklenir, cihazdakiler kalır; kaydı gelmeyen etiket yazılmaz.
        vt.calistir("INSERT OR IGNORE INTO main.tag SELECT s.* FROM y.tag s WHERE $ETIKET_KAYDI_VAR")
        vt.calistir("INSERT INTO main.pref(key,value) SELECT key,value FROM y.pref WHERE true ON CONFLICT(key) DO UPDATE SET value=excluded.value")
        // Sohbetler: cihazdaki mesajlar hiç silinmez. Ad, kip ve sabitleme yedektekinden gelir; yedekte olup cihazda
        // olmayan mesajlar (kimliğe göre) sohbetin sonuna, yedekteki sırasıyla eklenir; yeni sohbetler eklenir.
        vt.calistir(
            """UPDATE main.chat_thread SET title=s.title, kip=s.kip, pinned=s.pinned,
                  created_at=min(main.chat_thread.created_at, s.created_at), updated_at=max(main.chat_thread.updated_at, s.updated_at)
               FROM y.chat_thread s WHERE main.chat_thread.id=s.id AND (main.chat_thread.title IS NOT s.title OR main.chat_thread.kip IS NOT s.kip
                 OR main.chat_thread.pinned IS NOT s.pinned OR EXISTS (SELECT 1 FROM y.chat_message ys WHERE ys.thread_id=s.id
                 AND NOT EXISTS (SELECT 1 FROM main.chat_message o WHERE o.id=ys.id)))""",
        )
        vt.calistir("INSERT OR IGNORE INTO main.chat_thread SELECT * FROM y.chat_thread")
        vt.calistir(
            """INSERT INTO main.chat_message(id,thread_id,ord,role,kip,text,state,label,model,sources,created_at)
               SELECT s.id, s.thread_id,
                      (SELECT coalesce(max(o.ord), -1) FROM main.chat_message o WHERE o.thread_id=s.thread_id)
                        + row_number() OVER (PARTITION BY s.thread_id ORDER BY s.ord),
                      s.role, s.kip, s.text, s.state, s.label, s.model, s.sources, s.created_at
               FROM y.chat_message s
               WHERE NOT EXISTS (SELECT 1 FROM main.chat_message o WHERE o.id=s.id)""",
        )
    }

    /** Yedek kopyasını `y` adıyla bağlar; iş bitince ayırır. ATTACH işlem içinde yapılamaz. */
    private fun <T> ekli(yedekVt: File, blok: () -> T): T {
        vt.calistir("ATTACH DATABASE ? AS y", yedekVt.absolutePath)
        var asil: Throwable? = null
        try {
            val surum = vt.tek("PRAGMA y.user_version") { it.int(0) }
            if (surum != KutuphaneSemasi.GECISLER.size) throw YedekHatasi("Yedek hazırlanmadan uygulanamaz.")
            return blok()
        } catch (e: Throwable) {
            asil = e
            throw e
        } finally {
            // Ayırma hatası asıl hatanın yerine geçmesin (asıl hata yoksa bildirilir).
            try {
                vt.calistir("DETACH DATABASE y")
            } catch (d: Throwable) {
                if (asil != null) asil.addSuppressed(d) else throw d
            }
        }
    }

    private fun say(sema: String): YedekSayilari {
        fun n(sql: String) = vt.tek(sql) { it.int(0) } ?: 0
        return YedekSayilari(
            kitap = n("SELECT count(*) FROM $sema.book"),
            sayfa = n("SELECT count(*) FROM $sema.page"),
            konum = n("SELECT count(*) FROM $sema.position"),
            yerImi = n("SELECT count(*) FROM $sema.bookmark"),
            vurgu = n("SELECT count(*) FROM $sema.highlight"),
            not = n("SELECT count(*) FROM $sema.highlight WHERE note<>''"),
            pasaj = n("SELECT count(*) FROM $sema.saved_passage"),
            sohbet = n("SELECT count(*) FROM $sema.chat_thread"),
            duzeltme = n("SELECT count(*) FROM $sema.page_edit"),
            hafiza = n("SELECT count(*) FROM $sema.memory"),
            ezber = n("SELECT count(*) FROM $sema.hifz"),
        )
    }

    private companion object {
        /** Baskı ve şerh bağının geldiği şema (v9). */
        const val BASKI_SURUMU = 9
        const val HAFIZA_YENI = "SELECT count(*) FROM y.memory s WHERE NOT EXISTS (SELECT 1 FROM main.memory m WHERE m.id=s.id)"
        const val EZBER_YENI = "SELECT count(*) FROM y.hifz s WHERE NOT EXISTS (SELECT 1 FROM main.hifz m WHERE m.id=s.id)"
        fun kayitVar(sema: String) =
            "((s.kind='bookmark' AND s.ref IN (SELECT id FROM $sema.bookmark)) OR (s.kind='highlight' AND s.ref IN (SELECT id FROM $sema.highlight)) OR (s.kind='passage' AND s.ref IN (SELECT id FROM $sema.saved_passage)))"
        val ETIKET_KAYDI_VAR = kayitVar("main")
        /** Kaydı birazdan eklenecek etiketler de sayılır. Aynı yerde kendi kaydı olduğu için gelmeyen kayıt sayılmaz. */
        val ETIKET_YENI =
            "SELECT count(*) FROM y.tag s WHERE NOT EXISTS (SELECT 1 FROM main.tag m WHERE m.kind=s.kind AND m.ref=s.ref AND m.key=s.key) AND (${kayitVar("main")} OR " +
                "(s.kind='bookmark' AND EXISTS (SELECT 1 FROM y.bookmark b WHERE b.id=s.ref AND NOT EXISTS (SELECT 1 FROM main.bookmark o WHERE o.book_id=b.book_id AND o.page_no=b.page_no))) OR " +
                "(s.kind='highlight' AND s.ref IN (SELECT id FROM y.highlight)) OR " +
                "(s.kind='passage' AND EXISTS (SELECT 1 FROM y.saved_passage b WHERE b.id=s.ref AND NOT EXISTS (SELECT 1 FROM main.saved_passage o WHERE o.book_id=b.book_id AND o.page_no=b.page_no AND o.quote=b.quote))))"
        /** Kitap dilinin elle seçilebildiği şema (v12, 3.0.0). */
        const val DIL_SURUMU = 12
        const val KITAP_FARK_KOSULU =
            "main.book.title IS NOT s.title OR main.book.lang IS NOT s.lang OR main.book.lang_mixed IS NOT s.lang_mixed OR main.book.title_ar IS NOT s.title_ar OR main.book.author IS NOT s.author OR main.book.category IS NOT s.category OR main.book.volume IS NOT s.volume OR main.book.edition IS NOT s.edition OR main.book.commentary_of IS NOT s.commentary_of OR main.book.archived_at IS NOT s.archived_at"
        const val KITAP_FARKLI =
            "SELECT count(*) FROM main.book m JOIN y.book s ON s.id=m.id WHERE m.title IS NOT s.title OR m.lang IS NOT s.lang OR m.lang_mixed IS NOT s.lang_mixed OR m.title_ar IS NOT s.title_ar OR m.author IS NOT s.author OR m.category IS NOT s.category OR m.volume IS NOT s.volume OR m.edition IS NOT s.edition OR m.commentary_of IS NOT s.commentary_of OR m.archived_at IS NOT s.archived_at"
        const val BASLIK_FARKLI =
            "SELECT count(*) FROM main.toc_user m JOIN y.toc_user s ON s.id=m.id WHERE m.book_id IS NOT s.book_id OR m.page_no<>s.page_no OR m.title IS NOT s.title OR m.level<>s.level OR m.hidden<>s.hidden"
        const val DUZELTME_FARKLI =
            "SELECT count(*) FROM main.page_edit m JOIN y.page_edit s ON s.book_id=m.book_id AND s.page_no=m.page_no WHERE (m.blocks<>s.blocks OR m.ocr<>s.ocr OR m.edited_at IS NOT s.edited_at)"
        const val KONUM_FARKLI =
            "SELECT count(*) FROM main.position m JOIN y.position s ON s.book_id=m.book_id WHERE m.page_no<>s.page_no"
        const val VURGU_FARKLI =
            "SELECT count(*) FROM main.highlight m JOIN y.highlight s ON s.id=m.id WHERE m.book_id IS NOT s.book_id OR m.page_no<>s.page_no OR m.block<>s.block OR m.start<>s.start OR m.\"end\"<>s.\"end\" OR m.color<>s.color OR m.quote IS NOT s.quote OR m.note IS NOT s.note"
        const val PASAJ_FARKLI_ICIN =
            "SELECT count(*) FROM main.saved_passage m JOIN y.saved_passage s ON s.id=m.id WHERE (m.book_id IS NOT s.book_id OR m.page_no<>s.page_no OR m.quote IS NOT s.quote OR m.marks IS NOT s.marks OR m.terms IS NOT s.terms)"
        const val PASAJ_FARKLI = PASAJ_FARKLI_ICIN
        /** Birleştirmede, başka bir kayıtla çakışacağı için atlanan güncellemeler sayılmaz ([birlestir] ile aynı koşul). */
        const val PASAJ_FARKLI_BIRLESTIRME =
            "$PASAJ_FARKLI_ICIN AND NOT EXISTS (SELECT 1 FROM main.saved_passage o WHERE o.book_id=s.book_id AND o.page_no=s.page_no AND o.quote=s.quote AND o.id<>s.id)"
        /** Tamda: sohbet herhangi bir yönden farklı. */
        const val SOHBET_FARKLI =
            "SELECT count(*) FROM main.chat_thread m JOIN y.chat_thread s ON s.id=m.id WHERE m.title IS NOT s.title OR m.kip IS NOT s.kip OR m.pinned IS NOT s.pinned OR m.created_at IS NOT s.created_at OR m.updated_at IS NOT s.updated_at OR (SELECT count(*) FROM main.chat_message x WHERE x.thread_id=m.id) <> (SELECT count(*) FROM y.chat_message x WHERE x.thread_id=s.id)"
        /** Kişiselde: ad/kip/sabitleme farklı ya da yedekte cihazda olmayan mesaj var ([birlestir] ile aynı koşul). */
        const val SOHBET_FARKLI_BIRLESTIRME =
            "SELECT count(*) FROM main.chat_thread m JOIN y.chat_thread s ON s.id=m.id WHERE m.title IS NOT s.title OR m.kip IS NOT s.kip OR m.pinned IS NOT s.pinned OR EXISTS (SELECT 1 FROM y.chat_message ys WHERE ys.thread_id=s.id AND NOT EXISTS (SELECT 1 FROM main.chat_message o WHERE o.id=ys.id))"
        const val AYAR_FARKLI =
            "SELECT count(*) FROM main.pref m JOIN y.pref s ON s.key=m.key WHERE m.value IS NOT s.value"
    }
}
