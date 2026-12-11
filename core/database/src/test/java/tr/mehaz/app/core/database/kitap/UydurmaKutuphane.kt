package tr.mehaz.app.core.database.kitap

import tr.mehaz.app.core.database.MiniJson
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.Deflater

/** Testler için Kütüphane.html biçiminde uydurma dosya üretir (gerçek kitap verisi kullanılmaz). */
object UydurmaKutuphane {
    data class Kitap(
        val id: String,
        val baslik: String,
        val nums: List<Int>,
        val ch: Int,
        val lang: String = "tr",
        val ns: List<Int> = emptyList(),
        val at: List<String?>? = null,
        val numaraKaydir: Int = 0,
        val sayfa: (Int) -> List<Any?> = { no -> listOf(listOf("p", "Uydurma sayfa $no")) },
    )

    private fun sikistir(s: String): String {
        val d = Deflater()
        d.setInput(s.toByteArray(Charsets.UTF_8))
        d.finish()
        val o = ByteArrayOutputStream()
        val b = ByteArray(4096)
        while (!d.finished()) o.write(b, 0, d.deflate(b))
        d.end()
        return Base64.getEncoder().encodeToString(o.toByteArray())
    }

    fun html(kitaplar: List<Kitap>, ters: Boolean = false): String {
        val meta = kitaplar.map { k ->
            linkedMapOf<String, Any?>(
                "id" to k.id, "title" to k.baslik, "author" to "Uydurma Müellif", "lang" to k.lang, "hue" to 200,
                "ch" to k.ch, "nums" to k.nums, "toc" to listOf(listOf(1, "Başlık", k.nums.first())), "ns" to k.ns,
            ).also { m -> if (k.at != null) m["at"] = k.at }
        }
        val parcalar = ArrayList<String>()
        for (k in kitaplar) {
            k.nums.chunked(k.ch).forEachIndexed { i, grup ->
                val icerik = grup.map { no -> listOf(no + k.numaraKaydir, k.sayfa(no)) }
                parcalar += "<script type=\"text/plain\" id=\"d-${k.id}-$i\">${sikistir(MiniJson.yaz(icerik))}</script>"
            }
        }
        if (ters) parcalar.reverse()
        return "<!DOCTYPE html><html><head><meta charset=\"utf-8\"><title>Kütüphane</title></head><body>\n" +
            "<script type=\"application/json\" id=\"meta\">${MiniJson.yaz(meta)}</script>\n" +
            parcalar.joinToString("\n") + "\n<script>/* okuyucu kodu */ var x = '<script>';</script></body></html>"
    }
}
