// Çekirdekteki AppModel'i Compose'a bağlar: model her değiştiğinde (observers) sayaç artar, sayacı okuyan ekranlar
// yeniden çizilir. Model uygulama boyunca tek (SolvatoApplication); ekran döndürmede ya da etkinlik yeniden kurulunca
// kaybolmaz.
package com.solvato.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import com.solvato.core.AppModel

class ModelState(val model: AppModel) {
    var version by mutableIntStateOf(0)
        private set

    init {
        model.observers += { version += 1 }
    }
}

val LocalModelState = staticCompositionLocalOf<ModelState> { error("ModelState verilmedi") }

/**
 * Modeli okur ve değişikliklerine abone olur. Modeli parametre alan her ekran da bunu çağırır: Compose aynı nesneyi
 * alan parçayı atlar, abone olmayan ekran değişikliği görmez.
 */
@Composable
fun observedModel(): AppModel {
    val s = LocalModelState.current
    s.version
    return s.model
}
