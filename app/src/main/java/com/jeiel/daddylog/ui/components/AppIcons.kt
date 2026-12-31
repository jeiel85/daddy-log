package com.jeiel.daddylog.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** 굵기가 같은 선으로만 그린 아이콘. */
object AppIcons {
    private fun icon(name: String, data: String, filled: Boolean = false, mirror: Boolean = false, width: Float = 1.8f) =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f, autoMirror = mirror).addPath(
            pathData = addPathNodes(data),
            fill = if (filled) SolidColor(Color.Black) else null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = width,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ).build()


    val Today by lazy { icon("today", "M4 12.500l5 5L20 6.500") }
    val Photos by lazy { icon("photos", "M4 4.500h7v7H4zM13 4.500h7v7h-7zM4 13.500h7v7H4zM13 13.500h7v7h-7z") }
    val Compare by lazy { icon("compare", "M4 5h16v14H4zM12 3v18M7 9.500v5M17 9.500v5") }
    val Camera by lazy { icon("camera", "M4 8h3.500l1.500-2.500h6L16.500 8H20v11.500H4zM12 10a3.500 3.500 0 1 0 0 7a3.500 3.500 0 0 0 0-7z") }
    val Flip by lazy { icon("flip", "M4.500 10a8 8 0 0 1 14-2.500M19 4v4h-4M19.500 14a8 8 0 0 1-14 2.500M5 20v-4h4") }
    val Import by lazy { icon("import", "M4 5h16v14H4zM4 16l4.500-4.500 4 4 2.500-2.500 5 4.500M15 8.500v.1") }
    val Minus by lazy { icon("minus", "M5 12h14") }
    val Pill by lazy { icon("pill", "M9.200 19.800a4.200 4.200 0 0 1-6-6l9.800-9.800a4.200 4.200 0 0 1 6 6zM8 9l6 6") }
    val Drop by lazy { icon("drop", "M12 3.500c4 5 6 7.500 6 10.500a6 6 0 0 1-12 0c0-3 2-5.500 6-10.500z") }
    val Bottle by lazy { icon("bottle", "M9.500 3.500h5v3.500h-5zM8 10a3 3 0 0 1 3-3h2a3 3 0 0 1 3 3v10.500H8zM8 13h8") }
    val Hand by lazy { icon("hand", "M7 12V7a1.500 1.500 0 0 1 3 0v4V5a1.500 1.500 0 0 1 3 0v6V6.500a1.500 1.500 0 0 1 3 0V13c0 4-1.500 7.500-5.500 7.500S6 18 4.500 14.500A1.500 1.500 0 0 1 7 13z") }
    val Clinic by lazy { icon("clinic", "M4.500 4.500h15v15h-15zM12 8v8M8 12h8") }
    val More by lazy { icon("more", "M4.5 7h15M4.5 12h15M4.5 17h15") }
    val Dots by lazy { icon("dots", "M12 5.500v.1M12 12v.1M12 18.500v.1", width = 2.6f) }
    val Plus by lazy { icon("plus", "M12 5v14M5 12h14") }
    val Back by lazy { icon("back", "M15 5l-7 7 7 7", mirror = true) }
    val Forward by lazy { icon("forward", "M9 5l7 7-7 7", mirror = true) }
    val Down by lazy { icon("down", "M6 9l6 6 6-6") }
    val Close by lazy { icon("close", "M6 6l12 12M18 6L6 18") }
    val Calendar by lazy { icon("calendar", "M4 5.5h16v15H4zM4 10h16M8 3v4M16 3v4") }
    val Check by lazy { icon("check", "M5 12.500l4.500 4.500L19 7") }
    val Edit by lazy { icon("edit", "M4.500 19.500l1-4L16 5l3 3L8.500 18.500zM13.500 7.500l3 3") }
    val Trash by lazy { icon("trash", "M4.500 7h15M9.500 7V4h5v3M6.500 7l.8 13h9.400l.8-13M10.300 11v5.500M13.700 11v5.500") }
    val Chart by lazy { icon("chart", "M4 20.500h16M7 17v-5M12 17V5M17 17V9") }
}
