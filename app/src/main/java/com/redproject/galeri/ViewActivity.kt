package com.redproject.galeri

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.redproject.galeri.ui.ExternalViewer
import com.redproject.galeri.ui.GaleriTheme

/**
 * Membuka satu foto/video kiriman aplikasi lain. Sengaja terpisah dari MainActivity supaya
 * tidak menyentuh tumpukan layar dan brankas, serta tidak butuh izin akses galeri.
 */
class ViewActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val uri = intent.data
        if (uri == null) {
            finish()
            return
        }
        val mime = intent.type ?: contentResolver.getType(uri) ?: "image/*"
        val name = displayName(uri)
        setContent {
            GaleriTheme {
                ExternalViewer(
                    uri = uri,
                    isVideo = mime.startsWith("video/"),
                    name = name,
                    onClose = { finish() },
                    onShare = { share(uri, mime) },
                )
            }
        }
    }

    private fun displayName(uri: Uri): String = runCatching {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull() ?: ""

    private fun share(uri: Uri, mime: String) {
        val send = Intent(Intent.ACTION_SEND)
            .setType(mime)
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        runCatching { startActivity(Intent.createChooser(send, null)) }
    }
}
