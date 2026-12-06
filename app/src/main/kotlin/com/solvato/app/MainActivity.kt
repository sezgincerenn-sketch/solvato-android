// Uygulamanın tek etkinliği: kenardan kenara Compose içeriğini açar. Ekranlar A2–A4 aşamalarında buraya bağlanır.
package com.solvato.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { Box(Modifier.fillMaxSize()) }
    }
}
