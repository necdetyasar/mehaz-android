package tr.mehaz.app.core.database.anlam

import tr.mehaz.app.core.database.Veritabani
import tr.mehaz.app.core.database.arama.AramaNormu
import java.security.MessageDigest

/**
 * Anlam dizini (ARAMA.md 6, Görev 6.3a–b). Her aranır sayfa parçalara bölünür ([Parcalayici]), her parça anlam
 * modeliyle vektöre çevrilir ve `sem_chunk` tablosuna yazılır. Arama sqlite-vec'in `vec_distance_cosine`
 * işleviyle tam taramadır (telefon ölçeğinde yeterli; ARAMA.md 6).
 *
 * - Kuşak: model özeti + boyut + normalizasyon ve parçalama sürümü. Model değişirse yeni kuşak kurulur; eski kuşak
 *   yeni kuşak bitene kadar durur, bitince tek işlemde silinir ve yeni kuşak etkin olur.
 * - Artımlı, kaldığı yerden: kitap başına `sem_index.next_idx`; her parti parçaları ve ilerlemeyi tek işlemde yazar.
 *   Vektör hesabı (yavaş) veritabanı işlemi dışında yapılır.
 * - Kitabın metin sürümü değişirse o kitabın parçaları silinip baştan kurulur; silinen sayfanın parçaları kendiliğinden
 *   (yabancı anahtar) silinir.
 * - Dizin türetilmiş veridir; kitap metnine hiç dokunulmaz.
 */
class AnlamDizini(private val vt: Veritabani, private val saat: () -> Long = System::currentTimeMillis) {

    data class Kusak(val id: Long, val modelOzeti: String, val boyut: Int, val etkin: Boolean)

    /** [hazir] yalnız bu modelin kuşağı bütün kitaplarda gerçekten bitince true. */
    data class Durum(val hazirSayfa: Int, val toplamSayfa: Int, val hazirKitap: Int, val toplamKitap: Int) {
        val hazir: Boolean get() = hazirKitap == toplamKitap
    }

    enum class Sonuc { HAZIR, IPTAL, YER_YOK }

    /** Bu modele ait kuşak (etkin ya da kurulmakta); yoksa null. */
    fun kusak(modelOzeti: String, boyut: Int): Kusak? = vt.tek(
        "SELECT id, state FROM sem_gen WHERE model_sha256=? AND dim=? AND norm_version=? AND chunk_version=? ORDER BY id DESC LIMIT 1",
        modelOzeti, boyut, AramaNormu.SURUM, Parcalayici.SURUM,
    ) { Kusak(it.long(0), modelOzeti, boyut, it.metin(1) == "active") }

    /**
     * Aramada kullanılacak kuşak (1.22.0, denetim): bu sürümün kuşağı etkinse o; değilse (yeni kuşak kurulurken,
     * ör. Parcalayici.SURUM değişince) aynı modelin son etkin kuşağı — bitene dek anlam araması kesilmez; o da yoksa
     * kurulmakta olan kuşak (yarım sonuç).
     */
    fun aramaKusagi(modelOzeti: String, boyut: Int): Kusak? {
        val k = kusak(modelOzeti, boyut)
        if (k?.etkin == true) return k
        return vt.tek(
            "SELECT id FROM sem_gen WHERE model_sha256=? AND dim=? AND norm_version=? AND state='active' ORDER BY id DESC LIMIT 1",
            modelOzeti, boyut, AramaNormu.SURUM,
        ) { Kusak(it.long(0), modelOzeti, boyut, true) } ?: k
    }

    private fun kusakAc(modelOzeti: String, boyut: Int): Kusak = vt.islem {
        kusak(modelOzeti, boyut) ?: run {
            vt.calistir(
                "INSERT INTO sem_gen(model_sha256,dim,norm_version,chunk_version,state,created_at) VALUES(?,?,?,?, 'building', ?)",
                modelOzeti, boyut, AramaNormu.SURUM, Parcalayici.SURUM, saat(),
            )
            Kusak(vt.sonEklenenId, modelOzeti, boyut, false)
        }
    }

    /** Bu modelin kuşağının durumu (kuşak yoksa hiç hazır sayfa yok). */
    fun durum(modelOzeti: String, boyut: Int): Durum {
        val k = kusak(modelOzeti, boyut)
        var hazirSayfa = 0
        var toplamSayfa = 0
        var hazirKitap = 0
        var toplamKitap = 0
        vt.sorgu(
            """SELECT b.text_revision, (SELECT count(*) FROM page p WHERE p.book_id=b.id AND p.searchable=1),
                      s.text_revision, s.indexed_pages, s.done
               FROM book b LEFT JOIN sem_index s ON s.book_id=b.id AND s.gen=?""",
            k?.id ?: -1L,
        ) { r ->
            val toplam = r.int(1)
            toplamKitap++
            toplamSayfa += toplam
            if (r.intVeyaBos(2) == r.int(0)) {
                hazirSayfa += minOf(r.int(3), toplam)
                if (r.int(4) == 1) hazirKitap++
            }
        }
        return Durum(hazirSayfa, toplamSayfa, hazirKitap, toplamKitap)
    }

    /** Bütün anlam dizinini siler (model silindiğinde ya da kullanıcı isteyince). Kitaplara dokunmaz. */
    fun hepsiniSil() {
        vt.islem { vt.calistir("DELETE FROM sem_gen") }
    }

    /** Bu modelden türetilmiş kuşakları siler (model silinince). */
    fun modelinKusaklariniSil(modelOzeti: String) {
        vt.islem { vt.calistir("DELETE FROM sem_gen WHERE model_sha256=?", modelOzeti) }
    }

    /**
     * Eksik dizini [g] ile tamamlar. [iptalMi] ve [yerVar] her partiden önce sorulur; iptalde iş yarıda bırakılır
     * (sonra kaldığı yerden sürer; partinin bitmiş sayfaları yazılır). [ilerleme] her partiden sonra; [parcaIlerleme]
     * uzun sayfada her gömme grubundan sonra (bu sayfada biten / toplam parça). Bir parti en çok [PARCA_BUTCESI] parça
     * kadar sayfa alır: çok uzun sayfalı kitapta ilerleme dakikalarca donmasın. Kuşak bitince etkin olur, eski kuşaklar silinir.
     */
    fun calis(
        g: Gomucu,
        parti: Int = PARTI,
        iptalMi: () -> Boolean = { false },
        yerVar: () -> Boolean = { true },
        ilerleme: (Durum) -> Unit = {},
        oncelik: List<String> = emptyList(),
        parcaIlerleme: ((bitenParca: Int, sayfaParcasi: Int) -> Unit)? = null,
    ): Sonuc {
        require(parti > 0)
        require(g.boyut in 1..4096)
        val k = kusakAc(g.modelOzeti, g.boyut)
        vt.islem { vt.calistir("DELETE FROM sem_index WHERE gen=? AND book_id NOT IN (SELECT id FROM book)", k.id) }
        // Kullanıcının seçtiği kitaplar önce (seçim sırasıyla), sonra eklenme sırası.
        val sira = oncelik.withIndex().associate { (i, k) -> k to i }
        val kitaplar = vt.sorgu("SELECT id, text_revision, title FROM book ORDER BY added_at, rowid") {
            Triple(it.metin(0)!!, it.int(1), it.metin(2) ?: "")
        }.sortedBy { sira[it.first] ?: Int.MAX_VALUE }
        for ((kitap, surum, _) in kitaplar) kitabiHazirla(k.id, kitap, surum)
        var d = durum(g.modelOzeti, g.boyut)
        ilerleme(d)
        for ((kitap, surum, baslik) in kitaplar) {
            if (!bitmemis(k.id, kitap, surum)) continue
            while (true) {
                if (iptalMi()) return Sonuc.IPTAL
                if (!yerVar()) return Sonuc.YER_YOK
                val (yazilan, bitti) = partiYaz(k.id, kitap, baslik, g, parti, iptalMi, parcaIlerleme)
                d = d.copy(hazirSayfa = d.hazirSayfa + yazilan, hazirKitap = d.hazirKitap + if (bitti) 1 else 0)
                ilerleme(d)
                if (bitti) break
                if (yazilan == 0 && iptalMi()) return Sonuc.IPTAL
            }
        }
        d = durum(g.modelOzeti, g.boyut)
        if (!d.hazir) return Sonuc.IPTAL
        // Hazır: tek işlemde etkin olur, eski kuşaklar (eski model) silinir.
        vt.islem {
            vt.calistir("DELETE FROM sem_gen WHERE id<>?", k.id)
            vt.calistir("UPDATE sem_gen SET state='active' WHERE id=?", k.id)
        }
        return Sonuc.HAZIR
    }

    private fun kitabiHazirla(gen: Long, kitap: String, surum: Int) = vt.islem {
        val kayit = vt.tek("SELECT text_revision FROM sem_index WHERE gen=? AND book_id=?", gen, kitap) { it.int(0) }
        if (kayit == surum) return@islem
        vt.calistir("DELETE FROM sem_chunk WHERE gen=? AND page_id IN (SELECT id FROM page WHERE book_id=?)", gen, kitap)
        val toplam = vt.tek("SELECT count(*) FROM page WHERE book_id=? AND searchable=1", kitap) { it.int(0) } ?: 0
        vt.calistir(
            """INSERT INTO sem_index(gen,book_id,text_revision,next_idx,indexed_pages,total_pages,done,updated_at)
               VALUES(?,?,?,0,0,?,0,?)
               ON CONFLICT(gen,book_id) DO UPDATE SET text_revision=excluded.text_revision, next_idx=0, indexed_pages=0,
                 total_pages=excluded.total_pages, done=0, updated_at=excluded.updated_at""",
            gen, kitap, surum, toplam, saat(),
        )
    }

    private fun bitmemis(gen: Long, kitap: String, surum: Int): Boolean =
        vt.tek("SELECT done FROM sem_index WHERE gen=? AND book_id=? AND text_revision=?", gen, kitap, surum) { it.int(0) } == 0

    private class Yazilacak(val sayfa: Long, val parca: Parcalayici.Parca, val vektor: FloatArray)

    /** Bir parti: (yazılan sayfa, kitap bitti mi). Gömme işlem dışında; yazma tek işlemde. */
    private fun partiYaz(
        gen: Long, kitap: String, baslik: String, g: Gomucu, parti: Int, iptalMi: () -> Boolean,
        parcaIlerleme: ((Int, Int) -> Unit)?,
    ): Pair<Int, Boolean> {
        val bas = vt.tek("SELECT next_idx FROM sem_index WHERE gen=? AND book_id=?", gen, kitap) { it.int(0) } ?: return 0 to true
        data class Ham(val id: Long, val sira: Int, val bolum: String?, val bloklar: String, val no: Int)
        val hamlar = vt.sorgu(
            "SELECT id, idx, title, blocks, no FROM page WHERE book_id=? AND idx>=? AND searchable=1 ORDER BY idx LIMIT ?",
            kitap, bas, parti,
        ) { Ham(it.long(0), it.int(1), it.metin(2), it.metin(3) ?: "[]", it.int(4)) }
        // 1.25.0: parça başlığı içindekilerden bölüm yolu (Bab › Fasıl).
        val icindekiler = vt.sorgu("SELECT level, title, page_no FROM toc WHERE book_id=? ORDER BY ord", kitap) {
            Parcalayici.Baslik(it.int(0), it.metin(1) ?: "", it.int(2))
        }
        val yazilacak = ArrayList<Yazilacak>()
        // Bitmiş sayfalar: iptal ya da parça bütçesi dolunca yalnız bunlar yazılır (yarım sayfa atılır, tam sayfa kaybolmaz).
        val islenen = ArrayList<Ham>()
        var kesildi = false
        sayfalar@ for (h in hamlar) {
            if (islenen.isNotEmpty() && yazilacak.size >= PARCA_BUTCESI) {
                kesildi = true
                break
            }
            if (iptalMi()) {
                kesildi = true
                break
            }
            val parcalar = Parcalayici.parcala(h.bloklar, g::belirtecSay)
            if (parcalar.isEmpty()) {
                islenen += h
                continue
            }
            val ad = Parcalayici.parcaBasligi(baslik, Parcalayici.bolumYolu(icindekiler, h.no), h.bolum)
            // Uzun sayfada Durdur beklemesin: parçalar küçük gruplarla gömülür, aralarda iptal denetlenir.
            val vektorler = ArrayList<FloatArray>(parcalar.size)
            for (grup in parcalar.chunked(GOMME_GRUBU)) {
                if (iptalMi()) {
                    kesildi = true
                    break@sayfalar
                }
                vektorler += g.belgeler(grup.map { ad to Parcalayici.modelMetni(it.metin) })
                parcaIlerleme?.invoke(vektorler.size, parcalar.size)
            }
            check(vektorler.size == parcalar.size) { "gömücü eksik vektör döndürdü" }
            parcalar.forEachIndexed { i, p ->
                val v = vektorler[i]
                check(v.size == g.boyut) { "vektör boyutu ${v.size}, beklenen ${g.boyut}" }
                yazilacak += Yazilacak(h.id, p, v)
            }
            islenen += h
        }
        if (kesildi && islenen.isEmpty()) return 0 to false
        val bitti = !kesildi && hamlar.size < parti
        val yazildi = vt.islem {
            // Başka bir çalışma bu partiyi yazdıysa tekrar yazılmaz.
            val simdi = vt.tek("SELECT next_idx FROM sem_index WHERE gen=? AND book_id=?", gen, kitap) { it.int(0) }
            if (simdi != bas) return@islem false
            for (h in islenen) vt.calistir("DELETE FROM sem_chunk WHERE gen=? AND page_id=?", gen, h.id)
            vt.hazirla("INSERT INTO sem_chunk(gen,page_id,ord,start,\"end\",text_sha256,embedding) VALUES(?,?,?,?,?,?,?)").use { ekle ->
                for (y in yazilacak) {
                    ekle.calistir(gen, y.sayfa, y.parca.sira, y.parca.bas, y.parca.son, ozet(y.parca.metin), Vektor.blob(y.vektor))
                }
            }
            val sonraki = islenen.lastOrNull()?.let { it.sira + 1 } ?: bas
            vt.calistir(
                "UPDATE sem_index SET next_idx=?, indexed_pages=indexed_pages+?, done=?, updated_at=? WHERE gen=? AND book_id=?",
                sonraki, islenen.size, if (bitti) 1 else 0, saat(), gen, kitap,
            )
            true
        }
        return if (yazildi) islenen.size to bitti else 0 to false
    }

    /** Anlam eşleşmesi: sayfa ve o sayfadaki en yakın parça. [uzaklik] kosinüs uzaklığı (0 = aynı yön). */
    data class Eslesme(val sayfaId: Long, val kitap: String, val bas: Int, val son: Int, val uzaklik: Double)

    /**
     * Sorgu vektörüne en yakın [adet] sayfa (her sayfanın en yakın parçası), bu modelin kuşağında. [kitaplar] null ise
     * arşivde olmayan bütün kitaplar. Kuşak yoksa boş.
     */
    fun ara(sorgu: FloatArray, modelOzeti: String, kitaplar: Collection<String>?, adet: Int): List<Eslesme> {
        require(adet > 0)
        if (kitaplar != null && kitaplar.isEmpty()) return emptyList()
        val k = aramaKusagi(modelOzeti, sorgu.size) ?: return emptyList()
        val kapsam = if (kitaplar == null) "" else " AND p.book_id IN (${kitaplar.joinToString(",") { "?" }})"
        // Önce parça düzeyinde en yakınlar (sayfa başına birden çok parça olabilir), sonra sayfa başına en iyisi.
        val ham = vt.sorgu(
            """SELECT c.page_id, p.book_id, c.start, c."end", vec_distance_cosine(c.embedding, ?) AS d
               FROM sem_chunk c JOIN page p ON p.id=c.page_id
               WHERE c.gen=? AND p.book_id IN (SELECT id FROM book WHERE archived_at IS NULL)$kapsam
               ORDER BY d LIMIT ?""",
            Vektor.blob(sorgu), k.id, *(kitaplar?.toTypedArray() ?: emptyArray()), adet * 4,
        ) { Eslesme(it.long(0), it.metin(1) ?: "", it.int(2), it.int(3), it.double(4)) }
        val gorulen = HashSet<Long>()
        return ham.filter { gorulen.add(it.sayfaId) }.take(adet)
    }

    companion object {
        /** Bir partide sayfa: telefonda bir parti birkaç saniyelik gömme işidir (iptal hızlı tepki versin). */
        const val PARTI = 12
        /** Bir gömme çağrısında en çok parça; aralarda iptal denetlenir (Durdur birkaç saniyede tutsun). */
        const val GOMME_GRUBU = 4
        /** Bir partide (yaklaşık) en çok parça; aşılınca parti o sayfada kapanır (en az bir sayfa yazılır). */
        const val PARCA_BUTCESI = 48

        fun ozet(metin: String): String =
            MessageDigest.getInstance("SHA-256").digest(metin.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it.toInt() and 0xFF) }
    }
}
