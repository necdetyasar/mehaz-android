package tr.mehaz.app.model.merkez

import tr.mehaz.app.core.database.MiniJson
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest

/**
 * Model Merkezi'nin dosya kaydı (Görev 6.2). Android'e bağlı değildir; birim testte geçici klasörle denenir.
 *
 * Yapı (`files/modeller/`):
 * - `<modelId>/manifest.json` + model dosyası: kayıtlı model. Klasör ancak bütün dosyalar yazılıp özet doğrulanınca
 *   tek bir yeniden adlandırmayla (atomik) yerine konur; yarım kayıt listede hiç görünmez.
 * - `.gelen-*`: sürmekte olan içe aktarma; `.silinecek-*`: silinmekte olan model. İkisi de iş yokken temizlenir.
 * - `etkin.json`: rol başına etkin ve bir önceki model (geri dönüş için).
 * - `deneme/`: Görev 6.1 Model denemesinin dosyaları (manifestsiz; Merkez'e taşınabilir).
 * Model dosyaları yedeğe girmez; telefondaki asıl dosyaya hiç dokunulmaz.
 */
class ModelKaydi(val kok: File) {
    data class Kayitli(val manifest: ModelManifesti, val klasor: File) {
        val dosya: File get() = File(klasor, manifest.anaDosya.path)
    }

    data class RolDurumu(val etkin: String?, val onceki: String?)

    /** Okunabilen modeller ve manifesti bozuk klasörler (silinebilsinler diye ayrı). */
    data class Liste(val modeller: List<Kayitli>, val bozuk: List<File>)

    fun listele(): Liste {
        val modeller = ArrayList<Kayitli>()
        val bozuk = ArrayList<File>()
        kok.listFiles()?.filter { it.isDirectory && !it.name.startsWith('.') && it.name != DENEME }?.forEach { k ->
            val m = runCatching { ModelManifesti.coz(File(k, MANIFEST).readText()) }.getOrNull()
            if (m != null && m.modelId == k.name && m.files.all { File(k, it.path).isFile }) modeller += Kayitli(m, k) else bozuk += k
        }
        modeller.sortWith(compareBy({ it.manifest.role }, { it.manifest.name.lowercase() }))
        return Liste(modeller, bozuk.sortedBy { it.name })
    }

    fun bul(modelId: String?): Kayitli? = modelId?.let { id -> listele().modeller.firstOrNull { it.manifest.modelId == id } }

    fun ayniOzet(sha256: String): Kayitli? = listele().modeller.firstOrNull { k -> k.manifest.files.any { it.sha256 == sha256 } }

    /** Yarım içe aktarma ve silme artıkları. Yalnız hiçbir model işi sürmüyorken çağrılır. */
    fun artiklariTemizle() {
        // Model denemesinden taşınırken yarıda kalan dosya silinmez, denemeye geri konur.
        kok.listFiles()?.filter { it.isDirectory && it.name.startsWith(GELEN) && File(it, TASINAN).isFile }?.forEach { g ->
            val ad = runCatching { File(g, TASINAN).readText().trim() }.getOrNull()
            val deneme = File(kok, DENEME)
            if (ad != null && ModelManifesti.guvenliYol(ad)) {
                g.listFiles()?.filter { it.isFile && it.name.endsWith(".gguf", ignoreCase = true) }?.forEach { f ->
                    deneme.mkdirs()
                    val hedef = File(deneme, ad)
                    if (!hedef.exists()) f.renameTo(hedef)
                }
            }
            // Geri konamayan dosya varsa klasör kalır (kullanıcının kopyası silinmez).
            if (g.listFiles()?.none { it.isFile && it.name.endsWith(".gguf", ignoreCase = true) } == true) g.deleteRecursively()
        }
        kok.listFiles()?.filter { it.isDirectory && (it.name.startsWith(GELEN) || it.name.startsWith(SILINECEK)) && !File(it, TASINAN).isFile }
            ?.forEach { it.deleteRecursively() }
        File(kok, ETKIN + YAZILIYOR).delete()
    }

    /** Yeni içe aktarma için boş geçici klasör. */
    fun geciciKlasor(): File {
        kok.mkdirs()
        val k = File(kok, GELEN + System.nanoTime().toString(36))
        if (!k.mkdir()) throw IOException("geçici klasör açılamadı")
        return k
    }

    /**
     * [gecici] klasördeki dosyalarla modeli kaydeder: manifest önce geçici adla yazılıp diske işlenir, sonra klasör
     * tek adımda `<modelId>` adını alır. Aynı kimlik varsa kayıt yapılmaz.
     */
    fun kaydet(gecici: File, manifest: ModelManifesti): Kayitli {
        manifest.files.forEach { f ->
            val d = File(gecici, f.path)
            require(d.isFile && d.length() == f.bytes) { "manifestteki dosya klasörde yok ya da boyutu farklı: ${f.path}" }
        }
        atomikYaz(File(gecici, MANIFEST), manifest.json())
        File(gecici, TASINAN).delete()
        val hedef = File(kok, manifest.modelId)
        if (hedef.exists()) throw IOException("bu kimlikle model zaten var")
        if (!gecici.renameTo(hedef)) throw IOException("model klasörü yerine konamadı")
        return Kayitli(manifest, hedef)
    }

    /**
     * Modeli siler. Önce klasör `.silinecek-*` adını alır (listeden hemen düşer), sonra içi silinir; yarıda kalırsa
     * artık temizliği bitirir. Etkin ya da önceki modelse rol durumu güncellenir: etkin silinince önceki model etkin olur.
     */
    fun sil(modelId: String) {
        val k = File(kok, modelId)
        require(k.parentFile == kok && !modelId.startsWith('.') && modelId != DENEME) { "geçersiz kimlik" }
        if (k.exists()) {
            val cop = File(kok, SILINECEK + modelId + "-" + System.nanoTime().toString(36))
            if (!k.renameTo(cop)) throw IOException("silinemedi")
            cop.deleteRecursively()
        }
        // Rol durumu klasör listeden düştükten sonra güncellenir; önceki model ancak okunabiliyorsa etkin olur.
        val durum = etkinler()
        val yeni = durum.mapValues { (_, r) ->
            when (modelId) {
                r.etkin -> RolDurumu(r.onceki?.takeIf { it != modelId && bul(it) != null }, null)
                r.onceki -> RolDurumu(r.etkin, null)
                else -> r
            }
        }
        if (yeni != durum) etkinleriYaz(yeni)
    }

    // ───────────── Yükleme sırasında kapanma ─────────────
    // Model yüklenirken ya da çalışırken Android uygulamayı bellek yüzünden kapatırsa bunu yakalayacak kod çalışmaz.
    // Bu yüzden yüklemeden önce işaret yazılır, bellekten çıkınca silinir. Uygulama yeniden açıldığında işaret
    // duruyorsa model o bağlamda kapanmış demektir: bir dahaki planda o bağlam ve üstü denenmez.

    fun yuklemeIsaretiYaz(modelId: String, baglam: Int) {
        kok.mkdirs()
        atomikYaz(File(kok, YUKLENIYOR), "$modelId\t$baglam")
    }

    fun yuklemeIsaretiniSil() {
        File(kok, YUKLENIYOR).delete()
    }

    /** Uygulama açılışında bir kez: önceki oturumdan kalan işaret varsa modele "kapandı" kaydı düşer. Kayıt döner. */
    fun oncekiKapanmayiIsle(): Pair<String, Int>? {
        val f = File(kok, YUKLENIYOR)
        if (!f.isFile) return null
        val parca = runCatching { f.readText().split('\t') }.getOrNull()
        f.delete()
        val id = parca?.getOrNull(0)?.takeIf { ModelManifesti.KIMLIK.matches(it) } ?: return null
        val baglam = parca.getOrNull(1)?.toIntOrNull()?.takeIf { it > 0 } ?: return null
        val k = File(kok, id)
        if (!k.isDirectory) return null
        val eski = kapandiBaglam(id)
        val yeni = if (eski == null) baglam else minOf(eski, baglam)
        atomikYaz(File(k, KAPANDI), yeni.toString())
        return id to yeni
    }

    /** Bu modelde uygulamanın kapandığı en küçük bağlam; yoksa null. */
    fun kapandiBaglam(modelId: String): Int? =
        runCatching { File(File(kok, modelId), KAPANDI).readText().trim().toInt() }.getOrNull()?.takeIf { it > 0 }

    /** Kullanıcı "yeniden dene" derse kapanma kaydı silinir. */
    fun kapanmaKaydiniSil(modelId: String) {
        require(ModelManifesti.KIMLIK.matches(modelId)) { "geçersiz kimlik" }
        File(File(kok, modelId), KAPANDI).delete()
    }

    // ───────────── Rol başına etkin model ─────────────

    fun etkinler(): Map<String, RolDurumu> {
        val f = File(kok, ETKIN)
        if (!f.isFile) return emptyMap()
        return runCatching {
            val m = MiniJson.oku(f.readText()) as Map<*, *>
            val roller = m["roller"] as Map<*, *>
            roller.entries.mapNotNull { (k, v) ->
                val r = v as? Map<*, *> ?: return@mapNotNull null
                val rol = k as? String ?: return@mapNotNull null
                if (rol !in ModelManifesti.ROLLER && rol !in YUVALAR) return@mapNotNull null
                rol to RolDurumu(
                    (r["etkin"] as? String)?.takeIf { ModelManifesti.KIMLIK.matches(it) },
                    (r["onceki"] as? String)?.takeIf { ModelManifesti.KIMLIK.matches(it) },
                )
            }.toMap()
        }.getOrDefault(emptyMap())
    }

    fun rol(rol: String): RolDurumu = etkinler()[rol] ?: RolDurumu(null, null)

    /**
     * [modelId] bu rolün (ya da yuvanın) etkin modeli olur; eski etkin "önceki" olarak saklanır (geri dönüş).
     * Yuva (1.15.0): aynı roldeki modeller için ayrı etkin seçim; ör. Ayn'ın dil modeli [YUVA_AYN] ("llm" rolünden).
     */
    fun etkinlestir(rol: String, modelId: String) {
        val k = bul(modelId) ?: throw IOException("model bulunamadı")
        require(k.manifest.role == (YUVALAR[rol] ?: rol)) { "model bu role ait değil" }
        val r = rol(rol)
        if (r.etkin == modelId) return
        etkinleriYaz(etkinler() + (rol to RolDurumu(modelId, r.etkin ?: r.onceki)))
    }

    /** Önceki modele dön: etkin ile önceki yer değiştirir. Önceki model artık yoksa hiçbir şey değişmez. */
    fun geriDon(rol: String): Boolean {
        val r = rol(rol)
        val onceki = r.onceki ?: return false
        if (bul(onceki) == null) return false
        etkinleriYaz(etkinler() + (rol to RolDurumu(onceki, r.etkin)))
        return true
    }

    /** Yuvayı boşaltır (1.24.0, Mana modeli): etkin model kalkar, "önceki" olarak saklanır. Model silinmez. */
    fun yuvayiBosalt(rol: String) {
        require(rol in YUVALAR) { "yalnız yuva boşaltılır" }
        val r = rol(rol)
        val etkin = r.etkin ?: return
        etkinleriYaz(etkinler() + (rol to RolDurumu(null, etkin)))
    }

    private fun etkinleriYaz(durum: Map<String, RolDurumu>) {
        kok.mkdirs()
        val roller = durum.toSortedMap().mapValues { (_, r) -> linkedMapOf("etkin" to r.etkin, "onceki" to r.onceki) }
        atomikYaz(File(kok, ETKIN), MiniJson.yaz(linkedMapOf("schemaVersion" to 1, "roller" to roller)))
    }

    companion object {
        /** Eski Ayn yuvası (1.15.0, K54; K60'ta kalktı). Kayıtta durabilir; kodda kullanılmaz. */
        const val YUVA_AYN = "llm.ayn"
        /** Tercüme modeli yuvası (Görev 6.7a, K59): Arapça → Türkçe düz tercüme; Mim ve Vird'den ("llm") bağımsız seçim. */
        const val YUVA_TERCUME = "llm.tercume"
        /** Yuva → modelin manifest rolü. */
        val YUVALAR = mapOf(YUVA_AYN to "llm", YUVA_TERCUME to "llm")
        const val MANIFEST = "manifest.json"
        const val ETKIN = "etkin.json"
        const val DENEME = "deneme"
        const val YUKLENIYOR = ".yukleniyor"
        const val KAPANDI = "kapandi"
        const val GELEN = ".gelen-"
        const val SILINECEK = ".silinecek-"
        /** Taşıma klasöründeki işaret: içinde dosyanın denemedeki asıl adı yazar. */
        const val TASINAN = ".tasinan"
        private const val YAZILIYOR = ".yaziliyor"
        private const val TAMPON = 1 shl 20

        /** Metni önce yan dosyaya yazar, diske işler, sonra yerine koyar: yarım dosya kalmaz. */
        fun atomikYaz(hedef: File, metin: String) {
            val gecici = File(hedef.parentFile, hedef.name + YAZILIYOR)
            FileOutputStream(gecici).use { c ->
                c.write(metin.toByteArray(Charsets.UTF_8))
                c.fd.sync()
            }
            if (!gecici.renameTo(hedef)) {
                gecici.delete()
                throw IOException("yazılamadı: ${hedef.name}")
            }
        }

        fun hex(b: ByteArray): String = b.joinToString("") { "%02x".format(it.toInt() and 0xFF) }

        /**
         * [girdi]'yi [hedef]'e akışlı kopyalar ve aynı anda SHA-256 hesaplar. Dosya diske işlenir.
         * [ilerleme] okunan baytla çağrılır (her ~32 MB'de); [devam] false dönerse ya da yer biterse [IptalHatasi]/[IOException].
         */
        fun kopyala(
            girdi: InputStream,
            hedef: File,
            ilerleme: (Long) -> Unit = {},
            devam: () -> Boolean = { true },
        ): Pair<Long, String> {
            val md = MessageDigest.getInstance("SHA-256")
            var okunan = 0L
            FileOutputStream(hedef).use { c ->
                val t = ByteArray(TAMPON)
                var son = 0L
                while (true) {
                    if (!devam()) throw IptalHatasi()
                    val r = girdi.read(t)
                    if (r < 0) break
                    md.update(t, 0, r)
                    c.write(t, 0, r)
                    okunan += r
                    if (okunan - son >= 32L * 1024 * 1024) {
                        son = okunan
                        ilerleme(okunan)
                    }
                }
                c.fd.sync()
            }
            ilerleme(okunan)
            return okunan to hex(md.digest())
        }

        /** Dosyanın SHA-256 özeti (yazılan kopyayı diskten yeniden okuyarak doğrulamak için). */
        fun ozet(dosya: File, ilerleme: (Long) -> Unit = {}, devam: () -> Boolean = { true }): String {
            val md = MessageDigest.getInstance("SHA-256")
            dosya.inputStream().use { g ->
                val t = ByteArray(TAMPON)
                var okunan = 0L
                var son = 0L
                while (true) {
                    if (!devam()) throw IptalHatasi()
                    val r = g.read(t)
                    if (r < 0) break
                    md.update(t, 0, r)
                    okunan += r
                    if (okunan - son >= 32L * 1024 * 1024) {
                        son = okunan
                        ilerleme(okunan)
                    }
                }
            }
            return hex(md.digest())
        }
    }
}

class IptalHatasi : Exception("iptal")
