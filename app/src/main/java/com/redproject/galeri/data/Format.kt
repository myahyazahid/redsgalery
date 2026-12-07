package com.redproject.galeri.data

import java.text.SimpleDateFormat
import java.util.Date

fun formatDuration(ms: Long): String {
    val s = ms / 1000
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s % 3600 / 60, s % 60)
    else "%d:%02d".format(s / 60, s % 60)
}

fun formatDay(ms: Long): String = SimpleDateFormat("d MMMM yyyy", ID_LOCALE).format(Date(ms))

fun formatTime(ms: Long): String = SimpleDateFormat("HH.mm", ID_LOCALE).format(Date(ms))

fun formatFull(ms: Long): String = SimpleDateFormat("EEEE, d MMMM yyyy, HH.mm", ID_LOCALE).format(Date(ms))
