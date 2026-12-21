package vn.xox.xremote.android

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import vn.xox.xremote.android.navigation.AppNavigation
import vn.xox.xremote.android.ui.theme.XremoteTheme

/** AppCompatActivity so per-app language (AppCompatDelegate.setApplicationLocales) works on every API level. */
class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as XremoteApp
        setContent {
            XremoteTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    AppNavigation(app)
                }
            }
        }
    }
}
