// Uygulama nesnesi: modeli bir kez kurar; kayıtlar uygulamanın dosya klasöründe, iOS'taki anahtar adlarıyla. Son açılan
// ders gibi yedeğe girmeyecek anahtarlar yedeklenmeyen klasörde.
package com.solvato.app

import android.app.Application
import com.solvato.core.AppModel
import com.solvato.core.FileStore
import com.solvato.core.Persistence
import java.io.File

class SolvatoApplication : Application() {
    val state: ModelState by lazy {
        ModelState(AppModel(Persistence(FileStore(File(filesDir, "kayitlar"), File(noBackupFilesDir, "kayitlar")))))
    }
}
