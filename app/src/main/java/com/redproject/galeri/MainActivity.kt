package com.redproject.galeri

import android.content.Intent
import android.content.IntentSender
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.redproject.galeri.ui.App
import com.redproject.galeri.ui.GaleriTheme

class MainActivity : ComponentActivity() {
    private val state: AppState get() = (application as GalleryApp).state
    private var resultCallback: ((Boolean) -> Unit)? = null
    private var denied by mutableStateOf(false)

    private val senderLauncher =
        registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { r ->
            val cb = resultCallback
            resultCallback = null
            cb?.invoke(r.resultCode == RESULT_OK)
        }

    private val permLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            val granted = Perms.granted(this)
            denied = !granted
            state.setPermission(granted)
        }

    private val launch: (IntentSender, (Boolean) -> Unit) -> Unit = { sender, cb ->
        resultCallback = cb
        try {
            senderLauncher.launch(IntentSenderRequest.Builder(sender).build())
        } catch (e: Exception) {
            resultCallback = null
            cb(false)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        state.launcher = launch
        setContent {
            GaleriTheme {
                App(
                    state = state,
                    denied = denied,
                    onRequestPermission = { permLauncher.launch(Perms.request) },
                    onOpenSettings = {
                        startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)),
                        )
                    },
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        state.setPermission(Perms.granted(this))
    }

    override fun onStop() {
        super.onStop()
        // Brankas otomatis terkunci begitu aplikasi ditinggalkan.
        if (!isChangingConfigurations && !state.suppressAutoLock) state.lockAll()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (state.launcher === launch) state.launcher = null
    }
}
