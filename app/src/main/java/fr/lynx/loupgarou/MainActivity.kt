package fr.lynx.loupgarou

import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import dagger.hilt.android.AndroidEntryPoint
import fr.lynx.loupgarou.navigation.LoupGarouNavHost
import fr.lynx.loupgarou.ui.theme.LoupGarouTheme

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val localNetworkPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* refus : erreur réseau claire plus tard */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestLocalNetworkAccess()
        setContent {
            LoupGarouTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    LoupGarouNavHost()
                }
            }
        }
    }

    /**
     * Depuis Android 17, joindre une adresse du réseau local (serveur de jeu sur un PC du Wi-Fi,
     * ou 10.0.2.2 depuis l'émulateur) demande une permission accordée par l'utilisateur.
     */
    private fun requestLocalNetworkAccess() {
        if (Build.VERSION.SDK_INT < ANDROID_17) return
        val granted = ContextCompat.checkSelfPermission(this, ACCESS_LOCAL_NETWORK) == PackageManager.PERMISSION_GRANTED
        if (!granted) localNetworkPermission.launch(ACCESS_LOCAL_NETWORK)
    }

    private companion object {
        const val ANDROID_17 = 37
        const val ACCESS_LOCAL_NETWORK = "android.permission.ACCESS_LOCAL_NETWORK"
    }
}
