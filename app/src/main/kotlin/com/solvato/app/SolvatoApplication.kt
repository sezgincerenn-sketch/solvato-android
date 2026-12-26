// Uygulama nesnesi: modeli bir kez kurar; kayıtlar uygulamanın dosya klasöründe, iOS'taki anahtar adlarıyla. Son açılan
// ders gibi yedeğe girmeyecek anahtarlar yedeklenmeyen klasörde. Kullanım verisi ve hesap servisleri de burada kurulur
// (hesap kapalıyken hiçbir şey yapmaz).
package com.solvato.app

import android.app.Application
import com.solvato.app.account.AccountService
import com.solvato.app.account.GoogleDrive
import com.solvato.app.account.SessionStore
import com.solvato.core.AppModel
import com.solvato.core.FileStore
import com.solvato.core.Persistence
import java.io.File

class SolvatoApplication : Application() {
    val state: ModelState by lazy {
        ModelState(AppModel(Persistence(FileStore(File(filesDir, "kayitlar"), File(noBackupFilesDir, "kayitlar")))))
    }
    val analytics: AnalyticsService by lazy { AnalyticsService(this).also { it.attach(state.model) } }
    /** Süreç yeni başladı: etkinliğin saklanan ekran durumu (AppRestore) yalnız bu durumda uygulanır */
    var freshProcess = true
    val account: AccountService by lazy { AccountService(SessionStore(this), GoogleDrive(this)).also { it.attach(state.model) } }
}
