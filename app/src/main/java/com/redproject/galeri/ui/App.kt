package com.redproject.galeri.ui

import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.redproject.galeri.AppState
import com.redproject.galeri.Screen

@Composable
fun App(
    state: AppState,
    denied: Boolean,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val activity = LocalActivity.current
    val secure = state.stack.any { it.secret }
    // FLAG_SECURE: layar brankas tidak bisa di-screenshot dan kosong di daftar Recent.
    LaunchedEffect(secure) {
        activity?.window?.let {
            if (secure) it.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            else it.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    if (!state.hasPermission) {
        PermissionScreen(denied, onRequestPermission, onOpenSettings)
        return
    }

    BackHandler(enabled = state.stack.size > 1) { state.pop() }

    when (val top = state.top) {
        Screen.Main -> MainScreen(state)
        is Screen.AlbumDetail -> AlbumDetailScreen(state, top)
        is Screen.Viewer -> ViewerScreen(state, top)
        Screen.Trash -> TrashScreen(state)
        Screen.Cleanup -> CleanupScreen(state)
        Screen.Storage -> StorageScreen(state)
        Screen.Lock -> LockScreen(state)
        is Screen.Setup -> SetupScreen(state, top.first)
        Screen.Vault -> VaultScreen(state)
        Screen.VaultPick -> VaultPickScreen(state)
    }

    state.busy?.let { BusyDialog(it) }
}

@Composable
private fun PermissionScreen(denied: Boolean, onRequest: () -> Unit, onOpenSettings: () -> Unit) {
    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Galeri", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.size(12.dp))
            Text(
                "Izinkan akses foto dan video supaya galeri bisa menampilkannya.",
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.size(24.dp))
            Button(onClick = onRequest) { Text("Izinkan") }
            if (denied) {
                TextButton(onClick = onOpenSettings) { Text("Buka pengaturan aplikasi") }
            }
        }
    }
}

@Composable
private fun BusyDialog(text: String) {
    Dialog(onDismissRequest = {}, properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)) {
        Surface(shape = MaterialTheme.shapes.large, tonalElevation = 6.dp) {
            Row(Modifier.padding(24.dp), verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(28.dp))
                Spacer(Modifier.width(16.dp))
                Text(text)
            }
        }
    }
}
