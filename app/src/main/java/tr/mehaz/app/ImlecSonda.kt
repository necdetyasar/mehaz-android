package tr.mehaz.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue

/**
 * Yazı kutusunun değeri. Metin dışarıdan değişince (mikrofon, "Düzenle", örnek soru) imleç sona gider; kullanıcı yazarken
 * kendi yerinde kalır (3.7.0, K94).
 */
@Composable
internal fun imlecSonda(yazi: String, onYazi: (String) -> Unit): Pair<TextFieldValue, (TextFieldValue) -> Unit> {
    var alan by remember { mutableStateOf(TextFieldValue(yazi, TextRange(yazi.length))) }
    val deger = if (alan.text == yazi) alan else TextFieldValue(yazi, TextRange(yazi.length))
    return deger to { alan = it; if (it.text != yazi) onYazi(it.text) }
}
