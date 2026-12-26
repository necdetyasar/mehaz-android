package tr.mehaz.yardimci

import android.app.Activity
import android.os.Bundle

/** Yalnız süreci başlatır; ekranda görünmez. */
class UyanmaEkrani : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        finish()
    }
}
