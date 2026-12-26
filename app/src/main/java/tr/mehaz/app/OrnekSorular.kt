package tr.mehaz.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import kotlin.random.Random

/** Araştır'ın ilk ekranındaki örnek sorular (4.2.0, K104; soruları kullanıcı onayladı): her açılışta üç ayrı ilim dalından üç soru. */
object OrnekSorular {
    val SORULAR: Map<String, List<String>> = mapOf(
        "cat-01" to listOf("Kur'an okumanın âdâbı nelerdir?", "Tecvid öğrenmek farz mıdır?", "Mekkî ve Medenî sûre ne demektir?"),
        "cat-02" to listOf("Fâtiha sûresi neyi anlatır?", "Âyetü'l-kürsî nasıl tefsir edilmiştir?", "Nüzul sebebini bilmek niçin gerekir?"),
        "cat-03" to listOf("“Ameller niyetlere göredir” ne demektir?", "Sahih ile zayıf hadisin farkı nedir?", "Komşu hakkı hakkında hangi hadisler var?"),
        "cat-04" to listOf("Namazı bozan şeyler nelerdir?", "Zekât kimlere verilir?", "Orucu bozmayan şeyler nelerdir?"),
        "cat-05" to listOf("İmanın şartları nelerdir?", "Kader ile irade nasıl bağdaşır?", "Büyük günah işleyen dinden çıkar mı?"),
        "cat-06" to listOf("Hicret nasıl gerçekleşti?", "Peygamberimizin ahlâkı nasıldı?", "Veda hutbesinde neler söylendi?"),
        "cat-07" to listOf("Hz. Ebû Bekir nasıl halife seçildi?", "Kur'an ne zaman kitap hâline getirildi?", "Endülüs nasıl fethedildi?"),
        "cat-08" to listOf("Kalp nasıl temizlenir?", "Tevekkül çalışmayı bırakmak mıdır?", "Riyadan nasıl kurtulunur?"),
        "cat-09" to listOf("İsim, fiil ve harf nasıl ayırt edilir?", "Fâil ile mef'ûlün farkı nedir?", "İ'rab ne demektir?"),
        "cat-10" to listOf("Takva kelimesinin kökü ne anlama gelir?", "Fıkıh kelimesinin sözlük anlamı nedir?", "İhsan ne demektir?"),
        "cat-11" to listOf("İmam Şâfiî kimdir?", "En çok hadis rivayet eden sahabî kimdir?", "İmam Nevevî'nin eserleri hangileridir?"),
        "cat-12" to listOf("Sabah akşam okunacak dualar nelerdir?", "Dua hangi vakitlerde kabul olur?", "Ehl-i kitap kimlere denir?"),
    )

    /** Uygulama her açıldığında ([MehazUygulamasi]) değişir; sayfa değişince aynı kalır. */
    var acilis by mutableLongStateOf(System.nanoTime())
        private set
    fun yeniAcilis() { acilis = System.nanoTime() }

    /** [dallar]: kitabı olan ana dallar; üçten azsa o kadar soru gelir. */
    fun sec(dallar: Set<String>, r: Random): List<String> =
        SORULAR.keys.filter { it in dallar }.shuffled(r).take(3).map { SORULAR.getValue(it).random(r) }
}
