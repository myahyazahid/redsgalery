package com.redproject.galeri.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.redproject.galeri.AppState
import com.redproject.galeri.vault.LockMethod
import kotlinx.coroutines.launch

/**
 * Layar kode yang netral: tanpa judul, tidak menyebut "privat" atau "brankas".
 * Kode salah = diam-diam kembali ke galeri.
 */
@Composable
fun LockScreen(state: AppState) {
    val method = remember { state.lock.method }
    val pinLength = remember { state.lock.pinLength }
    val scope = rememberCoroutineScope()
    var pin by remember { mutableStateOf("") }
    var pw by remember { mutableStateOf("") }
    var checking by remember { mutableStateOf(false) }

    fun submit(code: String) {
        if (checking) return
        checking = true
        scope.launch {
            if (state.lock.verify(code)) state.unlockVault() else state.failLock()
        }
    }

    CodeScaffold(onClose = { state.pop() }) {
        Text(
            when (method) {
                LockMethod.PIN -> "Masukkan PIN"
                LockMethod.PATTERN -> "Gambar pola"
                LockMethod.PASSWORD -> "Masukkan kode"
            },
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(28.dp))
        when (method) {
            LockMethod.PIN -> PinPad(pin, pinLength, okEnabled = false) {
                pin = it
                if (it.length == pinLength) submit(it)
            }
            LockMethod.PATTERN -> PatternPad { submit(it.joinToString("")) }
            LockMethod.PASSWORD -> PasswordField(pw, { pw = it }) { submit(pw) }
        }
    }
}

/** Membuat atau mengganti kode: pilih metode, masukkan, ulangi. */
@Composable
fun SetupScreen(state: AppState, first: Boolean) {
    val scope = rememberCoroutineScope()
    var method by remember { mutableStateOf(if (state.lock.hasCode) state.lock.method else LockMethod.PIN) }
    var firstCode by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var pin by remember { mutableStateOf("") }
    var pw by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }

    fun accept(code: String) {
        val fc = firstCode
        when {
            fc == null -> {
                if (code.length < 4) {
                    error = when (method) {
                        LockMethod.PATTERN -> "Hubungkan minimal 4 titik"
                        LockMethod.PIN -> "Minimal 4 angka"
                        LockMethod.PASSWORD -> "Minimal 4 karakter"
                    }
                    return
                }
                firstCode = code; error = null
            }
            fc == code -> {
                if (saving) return
                saving = true
                scope.launch {
                    state.lock.set(method, code)
                    state.onSetupDone(first)
                }
            }
            else -> {
                firstCode = null; error = "Tidak cocok, ulangi dari awal"
            }
        }
        pin = ""; pw = ""
    }

    CodeScaffold(onClose = { state.pop() }) {
        Text(
            if (firstCode == null) "Buat kode" else "Ulangi kode",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            error ?: when (method) {
                LockMethod.PIN -> "4 sampai 8 angka"
                LockMethod.PATTERN -> "Hubungkan minimal 4 titik"
                LockMethod.PASSWORD -> "Minimal 4 karakter"
            },
            color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))
        if (firstCode == null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LockMethod.entries.forEach { m ->
                    FilterChip(
                        selected = method == m,
                        onClick = { method = m; pin = ""; pw = ""; error = null },
                        label = { Text(m.label) },
                    )
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        when (method) {
            LockMethod.PIN -> PinPad(pin, null, okEnabled = pin.length >= 4, onOk = { accept(pin) }) {
                if (it.length <= 8) pin = it
            }
            LockMethod.PATTERN -> PatternPad { accept(it.joinToString("")) }
            LockMethod.PASSWORD -> PasswordField(pw, { pw = it }) { accept(pw) }
        }
    }
}

@Composable
private fun CodeScaffold(onClose: () -> Unit, content: @Composable () -> Unit) {
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
            IconButton(onClose, Modifier.padding(8.dp)) {
                Icon(Ic.Close, "Tutup", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(
                Modifier.fillMaxWidth().weight(1f).padding(horizontal = 32.dp).padding(bottom = 40.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) { content() }
        }
    }
}

@Composable
private fun PinPad(
    value: String,
    length: Int?,
    okEnabled: Boolean,
    onOk: (() -> Unit)? = null,
    onChange: (String) -> Unit,
) {
    val fg = MaterialTheme.colorScheme.onSurface
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        val dots = length ?: maxOf(4, value.length)
        Row(Modifier.height(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            repeat(dots) { i ->
                Box(
                    Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .border(2.dp, fg, CircleShape)
                        .background(if (i < value.length) fg else Color.Transparent),
                )
            }
        }
        Spacer(Modifier.height(28.dp))
        val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "<", "0", "ok")
        keys.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                row.forEach { k ->
                    val digit = k.length == 1 && k[0].isDigit()
                    val enabled = when (k) {
                        "<" -> value.isNotEmpty()
                        "ok" -> onOk != null && okEnabled
                        else -> true
                    }
                    Box(
                        Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(if (digit) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent)
                            .clickable(enabled = enabled) {
                                when (k) {
                                    "<" -> onChange(value.dropLast(1))
                                    "ok" -> onOk?.invoke()
                                    else -> onChange(value + k)
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        when {
                            digit -> Text(k, fontSize = 28.sp, fontWeight = FontWeight.Medium)
                            k == "<" -> Icon(Ic.Backspace, "Hapus angka")
                            onOk != null -> Icon(
                                Ic.Check, "OK",
                                tint = if (okEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

/** Pola 3x3. Titik yang dilewati di tengah garis ikut terhubung, seperti pola kunci Android. */
@Composable
private fun PatternPad(onDone: (List<Int>) -> Unit) {
    val path = remember { mutableStateListOf<Int>() }
    var finger by remember { mutableStateOf<Offset?>(null) }
    val done by rememberUpdatedState(onDone)
    val color = MaterialTheme.colorScheme.onSurface
    val accent = MaterialTheme.colorScheme.primary

    fun add(n: Int) {
        if (n in path) return
        val last = path.lastOrNull()
        if (last != null) {
            val r1 = last / 3; val c1 = last % 3; val r2 = n / 3; val c2 = n % 3
            if ((r1 + r2) % 2 == 0 && (c1 + c2) % 2 == 0) {
                val mid = (r1 + r2) / 2 * 3 + (c1 + c2) / 2
                if (mid != last && mid != n && mid !in path) path.add(mid)
            }
        }
        path.add(n)
    }

    Canvas(
        Modifier
            .size(280.dp)
            .pointerInput(Unit) {
                val cell = size.width / 3f
                fun hit(p: Offset): Int? {
                    val c = (p.x / cell).toInt()
                    val r = (p.y / cell).toInt()
                    if (c !in 0..2 || r !in 0..2) return null
                    val center = Offset((c + 0.5f) * cell, (r + 0.5f) * cell)
                    return if ((p - center).getDistance() < cell * 0.38f) r * 3 + c else null
                }
                detectDragGestures(
                    onDragStart = { p -> path.clear(); hit(p)?.let(::add); finger = p },
                    onDrag = { change, _ ->
                        finger = change.position
                        hit(change.position)?.let(::add)
                    },
                    onDragEnd = {
                        val result = path.toList()
                        path.clear(); finger = null
                        if (result.isNotEmpty()) done(result)
                    },
                    onDragCancel = { path.clear(); finger = null },
                )
            },
    ) {
        val cell = size.width / 3f
        fun center(i: Int) = Offset((i % 3 + 0.5f) * cell, (i / 3 + 0.5f) * cell)
        for (i in 1 until path.size) {
            drawLine(accent.copy(alpha = 0.6f), center(path[i - 1]), center(path[i]), 5.dp.toPx(), StrokeCap.Round)
        }
        val f = finger
        if (f != null && path.isNotEmpty()) {
            drawLine(accent.copy(alpha = 0.4f), center(path.last()), f, 5.dp.toPx(), StrokeCap.Round)
        }
        for (i in 0..8) {
            val on = i in path
            if (on) drawCircle(accent.copy(alpha = 0.15f), radius = 26.dp.toPx(), center = center(i))
            drawCircle(if (on) accent else color.copy(alpha = 0.45f), radius = if (on) 9.dp.toPx() else 7.dp.toPx(), center = center(i))
        }
    }
}

@Composable
private fun PasswordField(value: String, onChange: (String) -> Unit, onDone: () -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Column(Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = value,
            onValueChange = onChange,
            label = { Text("Kode") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
            modifier = Modifier.fillMaxWidth().focusRequester(focus),
        )
        Spacer(Modifier.height(12.dp))
        Button(onClick = onDone, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("OK") }
    }
}
