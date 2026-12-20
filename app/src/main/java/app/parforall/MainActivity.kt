package app.parforall

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import app.parforall.ui.ParForAllRoot

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as ParForAllApp).container
        container.updates.checkQuietlyIfDue()
        setContent { ParForAllRoot(container) }
    }
}
