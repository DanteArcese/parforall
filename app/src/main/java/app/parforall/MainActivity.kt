package app.parforall

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import app.parforall.ui.ParForAllRoot
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as ParForAllApp).container
        container.updates.checkQuietlyIfDue()
        container.appScope.launch { runCatching { container.courses.recenterGreens() } }
        setContent { ParForAllRoot(container) }
    }
}
