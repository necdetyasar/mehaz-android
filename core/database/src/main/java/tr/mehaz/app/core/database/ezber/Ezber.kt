package tr.mehaz.app.core.database.ezber

import tr.mehaz.app.core.database.MiniJson
import tr.mehaz.app.core.database.Satir
import tr.mehaz.app.core.database.Veritabani
import java.util.UUID

/** Kullanıcının değerlendirmesi; [puan] FSRS'e gider. Yarım kaldı değerlendirme değildir, bölüm ilerlemez. */
enum class EzberNotu(val ad: String, val puan: Int?) { SAGLAM("strong", 4), IYI("good", 3), ZAYIF("weak", 1), YARIM("half", null);
    companion object { fun of(a: String?) = entries.firstOrNull { it.ad == a } }
}

enum class EzberTuru { YENI, YAKIN, ESKI }

/**
 * Ezber defteri (3.3.2, K87, şema v16): yeni ders, yakın tekrar, eski tekrar. Model karışmaz; günü [Fsrs] ve aşağıdaki
 * sınırlar belirler. Bir bölümün bir günde tek kaydı olur: aynı gün yeniden değerlendirmek eskisini düzeltir.
 */
class Ezber(private val vt: Veritabani) {
    data class Bolum(
        val id: String, val baslik: String, val sure: Int?, val ilk: Int?, val son: Int?, val ezberGunu: Long?, val kart: Fsrs.Kart?,
        val sonGun: Long?, val vade: Long, val not: EzberNotu?, val takildigi: String,
    ) {
        fun tur(bugun: Long): EzberTuru = when {
            ezberGunu == null -> EzberTuru.YENI
            bugun - ezberGunu < YAKIN_GUN -> EzberTuru.YAKIN
            else -> EzberTuru.ESKI
        }

        /** Eski tekrarda vadesi bir haftadan çok geçti. */
        fun gecikti(bugun: Long) = tur(bugun) == EzberTuru.ESKI && sonGun != null && bugun - vade > 7
    }

    /** [kalan]: bugün yapılacaklar; [biten]: bugün kaydı olanlar (yarım kalan dahil); [birikmis]: günlük sınıra sığmayan eski tekrar. */
    data class Gun(val kalan: List<Bolum>, val biten: List<Pair<Bolum, EzberNotu>>, val birikmis: Int) {
        val toplam get() = kalan.size + biten.size
    }

    fun liste(): List<Bolum> = vt.sorgu("SELECT $SUTUN FROM hifz ORDER BY created_at, rowid", oku = ::bolum)

    fun bul(id: String): Bolum? = vt.tek("SELECT $SUTUN FROM hifz WHERE id=?", id, oku = ::bolum)

    /**
     * [ezberde]: önceden ezberlenmiş, eski tekrara girer. Sırayla eklenen eski ezberler aynı güne yığılmaz: günlük sınır
     * [Gun.birikmis] ile korunur.
     */
    fun ekle(baslik: String, sure: Int?, ilk: Int?, son: Int?, ezberde: Boolean, bugun: Long, zaman: Long = System.currentTimeMillis()): Bolum = vt.islem {
        val ad = baslik.trim().replace(Regex("\\s+"), " ").take(120)
        require(ad.isNotEmpty())
        liste().firstOrNull { it.baslik == ad } ?: run {
            val id = UUID.randomUUID().toString()
            vt.calistir(
                "INSERT INTO hifz(id,title,sura,first,last,created_at,memorized_day,due_day) VALUES(?,?,?,?,?,?,?,?)",
                id, ad, sure, ilk, son, zaman, if (ezberde) bugun - YAKIN_GUN else null, bugun,
            )
            bul(id)!!
        }
    }

    /** Yalnız adı ve yeri değişir; günleri ve geçmişi kalır. */
    fun duzelt(id: String, baslik: String, sure: Int?, ilk: Int?, son: Int?): Boolean {
        val ad = baslik.trim().replace(Regex("\\s+"), " ").take(120)
        return ad.isNotEmpty() && vt.calistir("UPDATE hifz SET title=?, sura=?, first=?, last=? WHERE id=?", ad, sure, ilk, son, id) > 0
    }

    fun sil(id: String) { vt.calistir("DELETE FROM hifz WHERE id=?", id) }

    /** Seçilirse kaç gün sonra gelir (değerlendirme sayfasındaki yazı). */
    fun aralik(b: Bolum, not: EzberNotu, bugun: Long): Int = hesapla(oncekiDurum(b, bugun), not, bugun).vade.minus(bugun).toInt()

    /** Bugünün kaydı. Bugün zaten değerlendirildiyse önceki kaydın yerine geçer. */
    fun kaydet(id: String, not: EzberNotu, takildigi: String, bugun: Long, zaman: Long = System.currentTimeMillis()): Bolum? = vt.islem {
        val b = bul(id) ?: return@islem null
        val once = oncekiDurum(b, bugun)
        val y = hesapla(once, not, bugun)
        vt.calistir(
            "UPDATE hifz SET memorized_day=?, stability=?, difficulty=?, last_day=?, due_day=?, rating=?, stuck=? WHERE id=?",
            y.ezberGunu, y.kart?.kararlilik, y.kart?.zorluk, y.sonGun, y.vade, y.not?.ad, takildigi.trim().take(500), id,
        )
        vt.calistir(
            "INSERT INTO hifz_log(hifz_id,day,rating,at,prev) VALUES(?,?,?,?,?) ON CONFLICT(hifz_id,day) DO UPDATE SET rating=excluded.rating, at=excluded.at",
            id, bugun, not.ad, zaman, durumYaz(once),
        )
        bul(id)
    }

    /**
     * Günün işi: yeni ders ve yakın tekrar hep; eski tekrarın en çok [eskiSinir] tanesi (bugün yapılanlar dahil), en çok
     * gecikenden başlayarak. Kaçırılan günler yığılmaz, kalanı sonraki günlere geçer.
     */
    fun gun(bugun: Long, eskiSinir: Int): Gun {
        val hepsi = liste()
        val kayit = vt.sorgu("SELECT hifz_id, rating FROM hifz_log WHERE day=?", bugun) { (it.metin(0) ?: "") to EzberNotu.of(it.metin(1)) }.toMap()
        val biten = hepsi.mapNotNull { b -> kayit[b.id]?.let { b to it } }
        val acik = hepsi.filter { it.id !in kayit && it.vade <= bugun }
        val eski = acik.filter { it.tur(bugun) == EzberTuru.ESKI }.sortedWith(compareBy({ it.vade }, { it.sonGun ?: Long.MIN_VALUE }))
        val yer = (eskiSinir - biten.count { oncekiDurum(it.first, bugun).tur(bugun) == EzberTuru.ESKI }).coerceAtLeast(0)
        return Gun(acik.filter { it.tur(bugun) != EzberTuru.ESKI }.sortedBy { it.tur(bugun) } + eski.take(yer), biten, (eski.size - yer).coerceAtLeast(0))
    }

    /** Son [gun] günde (bugün dahil) kaç ayrı günde çalışıldı; yarım kalan gün de emek sayılır. */
    fun calisilanGun(bugun: Long, gun: Int = 7): Int = vt.tek("SELECT count(DISTINCT day) FROM hifz_log WHERE day>? AND day<=?", bugun - gun, bugun) { it.int(0) } ?: 0

    /** Son [gun] günde çalışılan bölümler, her çalışma günü için bir kez (yarım kalan sayılmaz). */
    fun haftaninBolumleri(bugun: Long, gun: Int = 7): List<Bolum> =
        vt.sorgu("SELECT ${SUTUN.split(',').joinToString(",") { "h.$it" }} FROM hifz_log l JOIN hifz h ON h.id=l.hifz_id WHERE l.day>? AND l.day<=? AND l.rating<>'half'", bugun - gun, bugun, oku = ::bolum)

    /** [andan] sonra yapılmış bir değerlendirme var mı (yarım kalan sayılmaz). */
    fun calistiMi(andan: Long, ana: Long): Boolean = vt.tek("SELECT 1 FROM hifz_log WHERE at>? AND at<=? AND rating<>'half' LIMIT 1", andan, ana) { 1 } != null

    private fun oncekiDurum(b: Bolum, bugun: Long): Bolum {
        val j = vt.tek("SELECT prev FROM hifz_log WHERE hifz_id=? AND day=?", b.id, bugun) { it.metin(0) } ?: return b
        val m = MiniJson.oku(j) as? Map<*, *> ?: return b
        fun gun(k: String) = (m[k] as? Double)?.toLong()
        val s = m["s"] as? Double
        return b.copy(ezberGunu = gun("m"), kart = s?.let { Fsrs.Kart(it, m["d"] as Double) }, sonGun = gun("l"), vade = gun("v") ?: b.vade, not = EzberNotu.of(m["r"] as? String))
    }

    private fun durumYaz(b: Bolum) = MiniJson.yaz(linkedMapOf("m" to b.ezberGunu, "s" to b.kart?.kararlilik, "d" to b.kart?.zorluk, "l" to b.sonGun, "v" to b.vade, "r" to b.not?.ad))

    private fun bolum(s: Satir) = Bolum(
        s.metin(0) ?: "", s.metin(1) ?: "", s.intVeyaBos(2), s.intVeyaBos(3), s.intVeyaBos(4), s.longVeyaBos(5),
        if (s.bosMu(7)) null else Fsrs.Kart(s.double(7), s.double(8)), s.longVeyaBos(9), s.long(6), EzberNotu.of(s.metin(10)), s.metin(11) ?: "",
    )

    companion object {
        /** Ezberlendikten sonra bu kadar gün "yakın tekrar"dır. */
        const val YAKIN_GUN = 14
        /** Yakın ve eski tekrarda iki tekrarın arası en çok bu kadar gün olur (seçilmiş değer, ölçüm değil). */
        const val YAKIN_ARA = 2
        const val ESKI_ARA = 30
        private const val SUTUN = "id,title,sura,first,last,memorized_day,due_day,stability,difficulty,last_day,rating,stuck"

        /** Saf kural: [b] bugün [not] alırsa yeni durumu. */
        internal fun hesapla(b: Bolum, not: EzberNotu, bugun: Long): Bolum {
            val puan = not.puan ?: return b.copy(vade = bugun + 1)
            val kart = Fsrs.degerlendir(b.kart, (bugun - (b.sonGun ?: bugun)).toInt(), puan)
            // Yeni ders ancak takılmadan okununca ezbere geçer; zayıfsa ertesi gün yine derstir.
            val ezberGunu = b.ezberGunu ?: bugun.takeIf { not != EzberNotu.ZAYIF }
            val ara = when {
                ezberGunu == null -> 1
                bugun - ezberGunu < YAKIN_GUN -> Fsrs.aralik(kart, YAKIN_ARA)
                else -> Fsrs.aralik(kart, ESKI_ARA)
            }
            return b.copy(ezberGunu = ezberGunu, kart = kart, sonGun = bugun, vade = bugun + ara, not = not)
        }
    }
}
