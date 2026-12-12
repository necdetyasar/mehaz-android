package tr.mehaz.app.model

import tr.mehaz.app.llm.ModelOzeti
import tr.mehaz.app.llm.UretimOlcumu
import java.util.Locale

/** Bir sorunun sonucu: ya ölçüm ya hata. */
data class SoruSonucu(val soru: DenemeSorulari.Soru, val olcum: UretimOlcumu?, val hata: String? = null)

/** Bir deneme oturumunun bütün kaydı; yalnız bellekte durur, kullanıcı isterse rapor olarak kopyalar/kaydeder. */
data class DenemeKaydi(
    val cihaz: String,
    val uygulamaSurumu: String,
    val motor: String,
    val ozet: ModelOzeti,
    val baglam: Int,
    val isParcacigi: Int,
    val enCok: Int,
    val yuklemeMs: Long,
    val yuklemeOncesi: CihazOlcumu,
    val yuklemeSonrasi: CihazOlcumu,
    val son: CihazOlcumu?,
    val sonuclar: List<SoruSonucu>,
)

/** Ölçüm raporu (Markdown). Model cevapları "kaynak değil" başlığı altında, olduğu gibi. */
object DenemeRaporu {
    private val L = Locale.ROOT

    fun medyan(degerler: List<Double>): Double? {
        if (degerler.isEmpty()) return null
        val s = degerler.sorted()
        val o = s.size / 2
        return if (s.size % 2 == 1) s[o] else (s[o - 1] + s[o]) / 2
    }

    fun gb(bayt: Long?): String = if (bayt == null) "?" else String.format(L, "%.2f GB", bayt / 1073741824.0)
    private fun sn(ms: Long?): String = if (ms == null) "?" else String.format(L, "%.2f sn", ms / 1000.0)
    private fun ondalik(d: Double?): String = if (d == null) "?" else String.format(L, "%.1f", d)
    private fun derece(d: Double?): String = if (d == null) "?" else String.format(L, "%.1f °C", d)
    private fun hucre(s: String): String = s.replace("|", "\\|").replace("\n", " ")

    fun isilAdi(d: Int?): String = when (d) {
        null -> "?"
        0 -> "yok"
        1 -> "hafif"
        2 -> "orta"
        3 -> "ağır"
        4 -> "kritik"
        5 -> "acil"
        6 -> "kapanma"
        else -> d.toString()
    }

    fun ozetSatiri(sonuclar: List<SoruSonucu>, dil: DenemeSorulari.Dil?): String {
        val l = sonuclar.filter { dil == null || it.soru.dil == dil }.mapNotNull { it.olcum }.filter { !it.iptal }
        val hiz = medyan(l.mapNotNull { it.belirtecSaniye })
        val ilk = medyan(l.mapNotNull { it.ilkBelirtecMs?.toDouble() })
        val soru = medyan(l.mapNotNull { it.soruSaniye })
        return "${l.size} cevap · üretim ${ondalik(hiz)} belirteç/sn · ilk belirteç ${sn(ilk?.toLong())} · soru işleme ${ondalik(soru)} belirteç/sn (medyan)"
    }

    fun markdown(k: DenemeKaydi): String = buildString {
        val o = k.ozet
        appendLine("# Me'haz model denemesi (Görev 6.1)")
        appendLine()
        appendLine("- Cihaz: ${k.cihaz}")
        appendLine("- Uygulama: ${k.uygulamaSurumu} · motor: ${k.motor}")
        appendLine("- Model dosyası: ${o.dosyaAdi} (${gb(o.bayt)})")
        appendLine("- Model: ${o.ad.ifBlank { "?" }} · mimari ${o.mimari.ifBlank { "?" }} · ${o.aciklama}")
        appendLine("- Parametre: ${String.format(L, "%.2f", o.parametre / 1e9)} milyar · eğitim bağlamı ${o.egitimBaglami} · sohbet şablonu ${if (o.sablonVar) "var" else "yok"}")
        appendLine("- Ayarlar: bağlam ${o.baglam} (istenen ${k.baglam}) · iş parçacığı ${k.isParcacigi} · cevap sınırı ${k.enCok} belirteç · düşünme kapalı")
        appendLine("- Yükleme: ${sn(k.yuklemeMs)}")
        appendLine("- Bellek: boş ${gb(k.yuklemeOncesi.bosBellek)} → ${gb(k.yuklemeSonrasi.bosBellek)} (toplam ${gb(k.yuklemeOncesi.toplamBellek)}) · uygulama ${gb(k.yuklemeSonrasi.rss)} · tepe ${gb((k.son ?: k.yuklemeSonrasi).tepeRss)}")
        val s = k.son
        appendLine("- Isı: pil ${derece(k.yuklemeOncesi.pilSicakligi)} → ${derece(s?.pilSicakligi)} · durum ${isilAdi(k.yuklemeOncesi.isilDurum)} → ${isilAdi(s?.isilDurum)}")
        appendLine("- Pil: %${k.yuklemeOncesi.pilYuzdesi ?: "?"} → %${s?.pilYuzdesi ?: "?"}")
        appendLine()
        appendLine("## Özet")
        appendLine("- Türkçe: ${ozetSatiri(k.sonuclar, DenemeSorulari.Dil.TURKCE)}")
        appendLine("- Arapça: ${ozetSatiri(k.sonuclar, DenemeSorulari.Dil.ARAPCA)}")
        appendLine()
        appendLine("## Sorular")
        appendLine("| No | Dil | Soru belirteci | İlk belirteç | Üretim (belirteç/sn) | Belirteç | Toplam | Not |")
        appendLine("|---|---|---|---|---|---|---|---|")
        for (r in k.sonuclar) {
            val u = r.olcum
            val not = when {
                r.hata != null -> hucre(r.hata)
                u == null -> ""
                u.iptal -> "durduruldu"
                u.uretilenBelirtec >= k.enCok -> "sınırda kesildi"
                else -> ""
            }
            appendLine("| ${r.soru.no} | ${r.soru.dil.ad} | ${u?.soruBelirteci ?: "?"} | ${sn(u?.ilkBelirtecMs)} | ${ondalik(u?.belirtecSaniye)} | ${u?.uretilenBelirtec ?: "?"} | ${sn(u?.toplamMs)} | $not |")
        }
        appendLine()
        appendLine("## Cevaplar (model çıktısı · Kütüphane kaynağı değil)")
        for (r in k.sonuclar) {
            appendLine()
            appendLine("### ${r.soru.no}. ${r.soru.metin}")
            appendLine(r.olcum?.metin?.trim()?.ifBlank { "(boş)" } ?: "(${r.hata ?: "cevap yok"})")
        }
    }
}
