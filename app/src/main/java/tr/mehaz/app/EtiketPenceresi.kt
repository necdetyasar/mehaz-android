package tr.mehaz.app

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import tr.mehaz.app.core.database.kitap.Defter

/** Kaydın etiketleri (3.6.0, K93): yenisi yazılır, kullanılanlar işaretlenir. Etiket Defterim süzgecinde ve aramada çıkar. */
@Composable
internal fun EtiketPenceresi(k: Defter.Kayit, kullanilan: List<String>, onKapat: () -> Unit, onKaydet: (List<String>) -> Unit) {
    var secili by remember(k.id) { mutableStateOf(k.etiketler) }
    var yazi by remember(k.id) { mutableStateOf("") }
    // Bu kayda yeni yazılanlar da listede durur; işareti kalkan hemen kaybolmaz.
    var liste by remember(k.id) { mutableStateOf(k.etiketler + kullanilan.filter { it !in k.etiketler }) }
    fun ekle(): List<String> {
        val ad = Defter.etiketAdi(yazi) ?: return secili
        val a = Defter.etiketAnahtari(ad)
        val var_ = liste.firstOrNull { Defter.etiketAnahtari(it) == a } ?: ad.also { liste = listOf(it) + liste }
        yazi = ""
        if (var_ !in secili) secili = secili + var_
        return secili
    }
    val dolu = secili.size >= Defter.EN_COK_ETIKET
    AlertDialog(
        onDismissRequest = onKapat,
        title = { Text("Etiketler") },
        text = {
            Column {
                OutlinedTextField(
                    yazi, { yazi = it.take(Defter.EN_UZUN_ETIKET) },
                    enabled = !dolu, singleLine = true, placeholder = { Text("Yeni etiket") },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { ekle() }),
                    trailingIcon = { TextButton(enabled = Defter.etiketAdi(yazi) != null, onClick = { ekle() }) { Text("Ekle") } },
                    modifier = Modifier.fillMaxWidth(),
                )
                Column(Modifier.heightIn(max = 280.dp).verticalScroll(rememberScrollState())) {
                    liste.forEach { ad ->
                        val on = ad in secili
                        CokluSecimSatiri(ad, secili = on, onChange = { if (on) secili = secili - ad else if (!dolu) secili = secili + ad })
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onKaydet(ekle()) }) { Text("Kaydet") } },
        dismissButton = { TextButton(onClick = onKapat) { Text("Vazgeç") } },
    )
}
