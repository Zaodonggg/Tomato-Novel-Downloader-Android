package com.caspion.tomato

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * 底欄用的實心 / 鏤空圖標。
 *
 * 形狀照 HyperOS（Miuix）與 ColorOS 17（COUI）的底欄圖標語言重畫：
 * 圓角房子、下載箭頭 + 托盤、齒輪，各提供 filled（實心）與 outlined（鏤空）兩版，
 * 讓「選中實心、未選中鏤空」在四種底欄樣式下都一致。
 */
object AppNavIcons {

    private fun build(
        name: String,
        fillType: PathFillType = PathFillType.NonZero,
        block: ImageVector.Builder.() -> Unit,
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        block()
    }.build()

    private fun ImageVector.Builder.shape(
        d: String,
        fill: Boolean,
        stroke: Boolean,
        strokeWidth: Float = 1.7f,
        fillType: PathFillType = PathFillType.NonZero,
    ) {
        addPath(
            pathData = PathParser().parsePathString(d).toNodes(),
            pathFillType = fillType,
            fill = if (fill) SolidColor(Color.Black) else null,
            stroke = if (stroke) SolidColor(Color.Black) else null,
            strokeLineWidth = strokeWidth,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }

    // 房子：圓角屋頂 + 方形屋身，中間留門
    private const val HOME_SOLID =
        "M12 2.9c0.42 0 0.83 0.14 1.16 0.41l7.1 5.86c0.44 0.36 0.7 0.9 0.7 1.47V19.6" +
            "c0 1.05-0.85 1.9-1.9 1.9h-3.9v-5.1c0-0.61-0.49-1.1-1.1-1.1h-2.12" +
            "c-0.61 0-1.1 0.49-1.1 1.1v5.1H4.94c-1.05 0-1.9-0.85-1.9-1.9v-8.96" +
            "c0-0.57 0.26-1.11 0.7-1.47l7.1-5.86C11.17 3.04 11.58 2.9 12 2.9Z"

    private const val HOME_OUTLINE =
        "M12 3.6c0.24 0 0.47 0.08 0.66 0.23l7.1 5.86c0.25 0.2 0.39 0.51 0.39 0.83v8.96" +
            "c0 0.58-0.47 1.05-1.05 1.05h-4.75v-5.1c0-1.03-0.84-1.87-1.87-1.87h-1.36" +
            "c-1.03 0-1.87 0.84-1.87 1.87v5.1H4.74c-0.58 0-1.05-0.47-1.05-1.05V10.52" +
            "c0-0.32 0.14-0.63 0.39-0.83l7.1-5.86c0.19-0.15 0.42-0.23 0.66-0.23Z"

    // 下載：向下箭頭 + 底部托盤
    private const val DOWNLOAD_SOLID_ARROW =
        "M12 2.6c0.61 0 1.1 0.49 1.1 1.1v8.03l2.62-2.62c0.43-0.43 1.13-0.43 1.56 0" +
            "c0.43 0.43 0.43 1.13 0 1.56l-4.5 4.5c-0.43 0.43-1.13 0.43-1.56 0l-4.5-4.5" +
            "c-0.43-0.43-0.43-1.13 0-1.56c0.43-0.43 1.13-0.43 1.56 0l2.62 2.62V3.7" +
            "c0-0.61 0.49-1.1 1.1-1.1Z"

    private const val DOWNLOAD_SOLID_TRAY =
        "M4.2 15.9c0.61 0 1.1 0.49 1.1 1.1v2.3h13.4v-2.3c0-0.61 0.49-1.1 1.1-1.1" +
            "s1.1 0.49 1.1 1.1v2.3c0 1.22-0.98 2.2-2.2 2.2H5.3c-1.22 0-2.2-0.98-2.2-2.2" +
            "v-2.3c0-0.61 0.49-1.1 1.1-1.1Z"

    private const val DOWNLOAD_OUTLINE_ARROW =
        "M12 3.1c0.3 0 0.55 0.25 0.55 0.55v9.02l3.06-3.06c0.21-0.21 0.56-0.21 0.78 0" +
            "c0.21 0.21 0.21 0.56 0 0.78l-4.0 4.0c-0.21 0.21-0.56 0.21-0.78 0" +
            "l-4.0-4.0c-0.21-0.21-0.21-0.56 0-0.78c0.21-0.21 0.56-0.21 0.78 0" +
            "l3.06 3.06V3.65c0-0.3 0.25-0.55 0.55-0.55Z"

    private const val DOWNLOAD_OUTLINE_TRAY =
        "M4.7 16.1c0.3 0 0.55 0.25 0.55 0.55v2.55c0 0.39 0.31 0.7 0.7 0.7h12.1" +
            "c0.39 0 0.7-0.31 0.7-0.7v-2.55c0-0.3 0.25-0.55 0.55-0.55" +
            "s0.55 0.25 0.55 0.55v2.55c0 0.99-0.81 1.8-1.8 1.8H5.95" +
            "c-0.99 0-1.8-0.81-1.8-1.8v-2.55c0-0.3 0.25-0.55 0.55-0.55Z"

    // 齒輪：外環 + 內孔 + 8 個齒
    private const val GEAR_RING =
        "M12 3.1a8.9 8.9 0 1 1 0 17.8a8.9 8.9 0 1 1 0-17.8Z" +
            "M12 6.05a5.95 5.95 0 1 0 0 11.9a5.95 5.95 0 1 0 0-11.9Z"

    private const val GEAR_RING_OUTLINE =
        "M12 2.9a9.1 9.1 0 1 1 0 18.2a9.1 9.1 0 1 1 0-18.2Z"

    private const val GEAR_HOLE_OUTLINE =
        "M12 6.2a5.8 5.8 0 1 1 0 11.6a5.8 5.8 0 1 1 0-11.6Z"

    private val GEAR_TEETH = listOf(
        "M12 0.9v2.1", "M12 21v2.1",
        "M0.9 12h2.1", "M21 12h2.1",
        "M4.15 4.15l1.5 1.5", "M18.35 18.35l1.5 1.5",
        "M19.85 4.15l-1.5 1.5", "M5.65 18.35l-1.5 1.5",
    )

    private val HOME_FILLED by lazy {
        build("NavHomeFilled") {
            shape(HOME_SOLID, fill = true, stroke = false, fillType = PathFillType.EvenOdd)
        }
    }

    private val HOME_OUTLINED by lazy {
        build("NavHomeOutlined") {
            shape(HOME_OUTLINE, fill = false, stroke = true, strokeWidth = 1.75f)
        }
    }

    private val DOWNLOAD_FILLED by lazy {
        build("NavDownloadFilled") {
            shape(DOWNLOAD_SOLID_ARROW, fill = true, stroke = false)
            shape(DOWNLOAD_SOLID_TRAY, fill = true, stroke = false)
        }
    }

    private val DOWNLOAD_OUTLINED by lazy {
        build("NavDownloadOutlined") {
            shape(DOWNLOAD_OUTLINE_ARROW, fill = false, stroke = true, strokeWidth = 1.6f)
            shape(DOWNLOAD_OUTLINE_TRAY, fill = false, stroke = true, strokeWidth = 1.6f)
        }
    }

    private val SETTINGS_FILLED by lazy {
        build("NavSettingsFilled") {
            // 齒輪主體：外圓挖內圓（EvenOdd）
            shape(GEAR_RING, fill = true, stroke = false, fillType = PathFillType.EvenOdd)
            // 8 個齒（粗圓頭線段）
            GEAR_TEETH.forEach { d ->
                shape(d, fill = false, stroke = true, strokeWidth = 2.4f)
            }
        }
    }

    private val SETTINGS_OUTLINED by lazy {
        build("NavSettingsOutlined") {
            shape(GEAR_RING_OUTLINE, fill = false, stroke = true, strokeWidth = 1.7f)
            shape(GEAR_HOLE_OUTLINE, fill = false, stroke = true, strokeWidth = 1.6f)
            GEAR_TEETH.forEach { d ->
                shape(d, fill = false, stroke = true, strokeWidth = 1.6f)
            }
        }
    }

    fun home(filled: Boolean): ImageVector = if (filled) HOME_FILLED else HOME_OUTLINED
    fun download(filled: Boolean): ImageVector = if (filled) DOWNLOAD_FILLED else DOWNLOAD_OUTLINED
    fun settings(filled: Boolean): ImageVector = if (filled) SETTINGS_FILLED else SETTINGS_OUTLINED
}
