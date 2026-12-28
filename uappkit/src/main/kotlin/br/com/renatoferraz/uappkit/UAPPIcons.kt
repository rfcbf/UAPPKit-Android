package br.com.renatoferraz.uappkit

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Ícones do kit: traço de 2 pontos numa área de 24, desenho próprio. */
internal object UAPPIcons {
    val ArrowDown by lazy { line("M6 9 L12 15 L18 9") }
    val ArrowUp by lazy { line("M6 15 L12 9 L18 15") }
    val Back by lazy { line("M19 12 H5 M11 6 L5 12 L11 18") }
    val Bug by lazy { line("M8 10 A4 4 0 0 1 16 10 V15 A4 4 0 0 1 8 15 Z M12 10 V19 M8 12 H4 M16 12 H20 M8 16 L5 18 M16 16 L19 18 M9 7 L7 4 M15 7 L17 4") }
    val Check by lazy { line("M5 12.5 L10 17.5 L19 7") }
    val Close by lazy { line("M6 6 L18 18 M18 6 L6 18") }
    val Clock by lazy { line("M12 4 A8 8 0 1 1 12 20 A8 8 0 1 1 12 4 M12 8 V12 L15 14") }
    val Comment by lazy { line("M4 5 H20 V16 H11 L7 20 V16 H4 Z") }
    val Document by lazy { line("M6 3 H14 L18 7 V21 H6 Z M9 11 H15 M9 15 H15") }
    val Edit by lazy { line("M4 20 L5 16 L16 5 L19 8 L8 19 Z M14 7 L17 10") }
    val External by lazy { line("M8 16 L17 7 M9 7 H17 V15") }
    val Filter by lazy { line("M4 7 H20 M7 12 H17 M10 17 H14") }
    val Globe by lazy { line("M12 4 A8 8 0 1 1 12 20 A8 8 0 1 1 12 4 M4 12 H20 M12 4 C7.5 9 7.5 15 12 20 M12 4 C16.5 9 16.5 15 12 20") }
    val Idea by lazy { line("M9 17 C9 14 6 13 6 9.5 A6 6 0 0 1 18 9.5 C18 13 15 14 15 17 Z M10 21 H14") }
    val Image by lazy { line("M4 5 H20 V19 H4 Z M4 16 L9 11 L13 15 L15 13 L20 17 M15.5 8.5 V8.6") }
    val Keyboard by lazy { line("M4 6 H20 V15 H4 Z M8 12 H16 M9 19 L12 22 L15 19") }
    val Lock by lazy { line("M6 11 H18 V20 H6 Z M8 11 V8 A4 4 0 0 1 16 8 V11") }
    val Question by lazy { line("M12 4 A8 8 0 1 1 12 20 A8 8 0 1 1 12 4 M9.7 10 A2.3 2.3 0 1 1 12 12.6 V13.4 M12 16.2 V16.3") }
    val Reply by lazy { line("M9 7 L4 12 L9 17 M4 12 H15 A5 5 0 0 1 20 17 V18") }
    val Search by lazy { line("M10.5 4.5 A6 6 0 1 1 10.5 16.5 A6 6 0 1 1 10.5 4.5 M15 15 L20 20") }
    val Send by lazy { line("M4 12 L20 5 L15 20 L11.5 13.5 Z M11.5 13.5 L20 5") }
    val Sort by lazy { line("M8 5 V19 M5 8 L8 5 L11 8 M16 19 V5 M13 16 L16 19 L19 16") }
    val Star by lazy { line("M12 4 L14.4 9.2 L20 9.9 L15.9 13.7 L17 19.3 L12 16.5 L7 19.3 L8.1 13.7 L4 9.9 L9.6 9.2 Z") }
    val Vote by lazy { line("M12 4 A8 8 0 1 1 12 20 A8 8 0 1 1 12 4 M12 16 V8.5 M8.7 11.5 L12 8.2 L15.3 11.5") }
    val Warning by lazy { line("M12 4 L21 19 H3 Z M12 10 V14 M12 16.5 V16.6") }
    val Wrench by lazy { line("M14 6 A4.5 4.5 0 0 0 10 12 L4.5 17.5 L6.5 19.5 L12 14 A4.5 4.5 0 0 0 18 10 L15 11.5 L12.5 9 Z") }

    private fun line(path: String): ImageVector = ImageVector.Builder(
        defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f,
    ).addPath(
        pathData = addPathNodes(path),
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    ).build()
}
