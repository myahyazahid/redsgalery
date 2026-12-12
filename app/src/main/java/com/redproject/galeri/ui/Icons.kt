package com.redproject.galeri.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Ikon garis sendiri (bukan material-icons-extended) supaya APK tetap kecil. */
object Ic {
    private fun stroke(name: String, vararg paths: String) = build(name, false, *paths)
    private fun fill(name: String, vararg paths: String) = build(name, true, *paths)

    private fun build(name: String, filled: Boolean, vararg paths: String): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            paths.forEach { d ->
                addPath(
                    pathData = addPathNodes(d),
                    fill = if (filled) SolidColor(Color.Black) else null,
                    stroke = if (filled) null else SolidColor(Color.Black),
                    strokeLineWidth = 2f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()

    private const val CIRCLE_SHARE = "M21 5a3 3 0 1 1-6 0a3 3 0 1 1 6 0zM9 12a3 3 0 1 1-6 0a3 3 0 1 1 6 0zM21 19a3 3 0 1 1-6 0a3 3 0 1 1 6 0z"
    private const val LOCK_BODY = "M6.5 11h11a2.5 2.5 0 0 1 2.5 2.5v5a2.5 2.5 0 0 1-2.5 2.5h-11A2.5 2.5 0 0 1 4 18.5v-5A2.5 2.5 0 0 1 6.5 11z"

    val Back by lazy { stroke("back", "M15 5 8 12l7 7") }
    val Close by lazy { stroke("close", "M6 6l12 12M18 6 6 18") }
    val Share by lazy { stroke("share", CIRCLE_SHARE, "M8.6 13.5l6.8 4M15.4 6.5l-6.8 4") }
    val Delete by lazy { stroke("delete", "M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13") }
    val Info by lazy { stroke("info", "M21 12a9 9 0 1 1-18 0a9 9 0 1 1 18 0z", "M12 11v6M12 7.5v.5") }
    val More by lazy {
        fill(
            "more",
            "M13.8 5a1.8 1.8 0 1 1-3.6 0a1.8 1.8 0 1 1 3.6 0z",
            "M13.8 12a1.8 1.8 0 1 1-3.6 0a1.8 1.8 0 1 1 3.6 0z",
            "M13.8 19a1.8 1.8 0 1 1-3.6 0a1.8 1.8 0 1 1 3.6 0z",
        )
    }
    val SelectAll by lazy {
        stroke("selectall", "M8 3h8a5 5 0 0 1 5 5v8a5 5 0 0 1-5 5H8a5 5 0 0 1-5-5V8a5 5 0 0 1 5-5z", "M8 12l3 3 5-6")
    }
    val Edit by lazy { stroke("edit", "M4 20h4L19 9l-4-4L4 16z", "M13.5 6.5l4 4") }
    val Lock by lazy { stroke("lock", LOCK_BODY, "M8 11V7a4 4 0 0 1 8 0v4") }
    val Unlock by lazy { stroke("unlock", LOCK_BODY, "M8 11V7a4 4 0 0 1 7.5-2") }
    val Settings by lazy {
        stroke(
            "settings",
            "M15 12a3 3 0 1 1-6 0a3 3 0 1 1 6 0z",
            "M19.4 15a1.7 1.7 0 0 0 .3 1.8l.1.1a2 2 0 1 1-2.8 2.8l-.1-.1a1.7 1.7 0 0 0-1.8-.3 1.7 1.7 0 0 0-1 1.5V21a2 2 0 1 1-4 0v-.1a1.7 1.7 0 0 0-1.1-1.5 1.7 1.7 0 0 0-1.8.3l-.1.1a2 2 0 1 1-2.8-2.8l.1-.1a1.7 1.7 0 0 0 .3-1.8 1.7 1.7 0 0 0-1.5-1H3a2 2 0 1 1 0-4h.1a1.7 1.7 0 0 0 1.5-1.1 1.7 1.7 0 0 0-.3-1.8l-.1-.1a2 2 0 1 1 2.8-2.8l.1.1a1.7 1.7 0 0 0 1.8.3H9a1.7 1.7 0 0 0 1-1.5V3a2 2 0 1 1 4 0v.1a1.7 1.7 0 0 0 1 1.5 1.7 1.7 0 0 0 1.8-.3l.1-.1a2 2 0 1 1 2.8 2.8l-.1.1a1.7 1.7 0 0 0-.3 1.8V9a1.7 1.7 0 0 0 1.5 1H21a2 2 0 1 1 0 4h-.1a1.7 1.7 0 0 0-1.5 1z",
        )
    }
    val Photo by lazy {
        stroke(
            "photo",
            "M6 4h12a3 3 0 0 1 3 3v10a3 3 0 0 1-3 3H6a3 3 0 0 1-3-3V7a3 3 0 0 1 3-3z",
            "M11 10a2 2 0 1 1-4 0a2 2 0 1 1 4 0z",
            "M21 16l-5-5-9 9",
        )
    }
    val Albums by lazy {
        stroke(
            "albums",
            "M5 3h4a2 2 0 0 1 2 2v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z",
            "M15 3h4a2 2 0 0 1 2 2v4a2 2 0 0 1-2 2h-4a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z",
            "M5 13h4a2 2 0 0 1 2 2v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4a2 2 0 0 1 2-2z",
            "M15 13h4a2 2 0 0 1 2 2v4a2 2 0 0 1-2 2h-4a2 2 0 0 1-2-2v-4a2 2 0 0 1 2-2z",
        )
    }
    val Play by lazy { fill("play", "M7 4l13 8-13 8z") }
    val Pause by lazy { fill("pause", "M6 5h4v14H6z", "M14 5h4v14h-4z") }
    val Rotate by lazy {
        stroke(
            "rotate",
            "M5 9h14a2 2 0 0 1 2 2v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-7a2 2 0 0 1 2-2z",
            "M7 5.5C10 2.5 14.5 2.5 17 5M17 2v3h-3",
        )
    }
    private const val HEART = "M12 20s-8-4.7-8-10.5A4.5 4.5 0 0 1 12 6.6a4.5 4.5 0 0 1 8 2.9C20 15.3 12 20 12 20z"
    private const val SPEAKER = "M4 9h4l5-4v14l-5-4H4z"

    val Heart by lazy { stroke("heart", HEART) }
    val HeartFilled by lazy { fill("heartfilled", HEART) }
    val Volume by lazy { stroke("volume", SPEAKER, "M16.5 8.5a5 5 0 0 1 0 7M19 6a8.5 8.5 0 0 1 0 12") }
    val Muted by lazy { stroke("muted", SPEAKER, "M17 9l5 6M22 9l-5 6") }
    val Check by lazy { stroke("check", "M5 12l5 5 9-10") }
    val Plus by lazy { stroke("plus", "M12 5v14M5 12h14") }
    val Restore by lazy { stroke("restore", "M3 12a9 9 0 1 0 2.6-6.4L3 8", "M3 3v5h5") }
    val Backspace by lazy { stroke("backspace", "M21 5H9l-6 7 6 7h12z", "M12 9l6 6M18 9l-6 6") }
}
