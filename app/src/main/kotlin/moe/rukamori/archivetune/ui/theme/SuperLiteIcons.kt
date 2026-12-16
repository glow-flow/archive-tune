// Inlined subset of 18 Material Icons (androidx.compose.material:material-icons-extended 1.7.8)
// Replaces the ~45 MB material-icons-extended AAR for faster builds and smaller unminified APKs.
package moe.rukamori.archivetune.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.DefaultFillType
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

private const val MATERIAL_ICON_DIMENSION = 24f

private inline fun materialIcon(
    name: String,
    autoMirror: Boolean = false,
    block: ImageVector.Builder.() -> ImageVector.Builder,
): ImageVector = ImageVector.Builder(
    name = name,
    defaultWidth = MATERIAL_ICON_DIMENSION.dp,
    defaultHeight = MATERIAL_ICON_DIMENSION.dp,
    viewportWidth = MATERIAL_ICON_DIMENSION,
    viewportHeight = MATERIAL_ICON_DIMENSION,
    autoMirror = autoMirror,
).block().build()

private inline fun ImageVector.Builder.materialPath(
    fillAlpha: Float = 1f,
    strokeAlpha: Float = 1f,
    pathFillType: PathFillType = DefaultFillType,
    pathBuilder: PathBuilder.() -> Unit,
) = path(
    fill = SolidColor(Color.Black),
    fillAlpha = fillAlpha,
    stroke = null,
    strokeAlpha = strokeAlpha,
    strokeLineWidth = 1f,
    strokeLineCap = StrokeCap.Butt,
    strokeLineJoin = StrokeJoin.Bevel,
    strokeLineMiter = 1f,
    pathFillType = pathFillType,
    pathBuilder = pathBuilder,
)

object SuperLiteIcons {
    object Filled {
        val BatteryChargingFull: ImageVector by lazy {
            materialIcon(name = "Filled.BatteryChargingFull") {
            materialPath {
            moveTo(15.67f, 4.0f)
            horizontalLineTo(14.0f)
            verticalLineTo(2.0f)
            horizontalLineToRelative(-4.0f)
            verticalLineToRelative(2.0f)
            horizontalLineTo(8.33f)
            curveTo(7.6f, 4.0f, 7.0f, 4.6f, 7.0f, 5.33f)
            verticalLineToRelative(15.33f)
            curveTo(7.0f, 21.4f, 7.6f, 22.0f, 8.33f, 22.0f)
            horizontalLineToRelative(7.33f)
            curveToRelative(0.74f, 0.0f, 1.34f, -0.6f, 1.34f, -1.33f)
            verticalLineTo(5.33f)
            curveTo(17.0f, 4.6f, 16.4f, 4.0f, 15.67f, 4.0f)
            close()
            moveTo(11.0f, 20.0f)
            verticalLineToRelative(-5.5f)
            horizontalLineTo(9.0f)
            lineTo(13.0f, 7.0f)
            verticalLineToRelative(5.5f)
            horizontalLineToRelative(2.0f)
            lineTo(11.0f, 20.0f)
            close()
            }
            }
        }

        val BatteryFull: ImageVector by lazy {
            materialIcon(name = "Filled.BatteryFull") {
            materialPath {
            moveTo(15.67f, 4.0f)
            horizontalLineTo(14.0f)
            verticalLineTo(2.0f)
            horizontalLineToRelative(-4.0f)
            verticalLineToRelative(2.0f)
            horizontalLineTo(8.33f)
            curveTo(7.6f, 4.0f, 7.0f, 4.6f, 7.0f, 5.33f)
            verticalLineToRelative(15.33f)
            curveTo(7.0f, 21.4f, 7.6f, 22.0f, 8.33f, 22.0f)
            horizontalLineToRelative(7.33f)
            curveToRelative(0.74f, 0.0f, 1.34f, -0.6f, 1.34f, -1.33f)
            verticalLineTo(5.33f)
            curveTo(17.0f, 4.6f, 16.4f, 4.0f, 15.67f, 4.0f)
            close()
            }
            }
        }

        val BatteryStd: ImageVector by lazy {
            materialIcon(name = "Filled.BatteryStd") {
            materialPath {
            moveTo(15.67f, 4.0f)
            horizontalLineTo(14.0f)
            verticalLineTo(2.0f)
            horizontalLineToRelative(-4.0f)
            verticalLineToRelative(2.0f)
            horizontalLineTo(8.33f)
            curveTo(7.6f, 4.0f, 7.0f, 4.6f, 7.0f, 5.33f)
            verticalLineToRelative(15.33f)
            curveTo(7.0f, 21.4f, 7.6f, 22.0f, 8.33f, 22.0f)
            horizontalLineToRelative(7.33f)
            curveToRelative(0.74f, 0.0f, 1.34f, -0.6f, 1.34f, -1.33f)
            verticalLineTo(5.33f)
            curveTo(17.0f, 4.6f, 16.4f, 4.0f, 15.67f, 4.0f)
            close()
            }
            }
        }

        val CloudDone: ImageVector by lazy {
            materialIcon(name = "Filled.CloudDone") {
            materialPath {
            moveTo(19.35f, 10.04f)
            curveTo(18.67f, 6.59f, 15.64f, 4.0f, 12.0f, 4.0f)
            curveTo(9.11f, 4.0f, 6.6f, 5.64f, 5.35f, 8.04f)
            curveTo(2.34f, 8.36f, 0.0f, 10.91f, 0.0f, 14.0f)
            curveToRelative(0.0f, 3.31f, 2.69f, 6.0f, 6.0f, 6.0f)
            horizontalLineToRelative(13.0f)
            curveToRelative(2.76f, 0.0f, 5.0f, -2.24f, 5.0f, -5.0f)
            curveToRelative(0.0f, -2.64f, -2.05f, -4.78f, -4.65f, -4.96f)
            close()
            moveTo(10.0f, 17.0f)
            lineToRelative(-3.5f, -3.5f)
            lineToRelative(1.41f, -1.41f)
            lineTo(10.0f, 14.17f)
            lineTo(15.18f, 9.0f)
            lineToRelative(1.41f, 1.41f)
            lineTo(10.0f, 17.0f)
            close()
            }
            }
        }

        val CloudOff: ImageVector by lazy {
            materialIcon(name = "Filled.CloudOff") {
            materialPath {
            moveTo(19.35f, 10.04f)
            curveTo(18.67f, 6.59f, 15.64f, 4.0f, 12.0f, 4.0f)
            curveToRelative(-1.48f, 0.0f, -2.85f, 0.43f, -4.01f, 1.17f)
            lineToRelative(1.46f, 1.46f)
            curveTo(10.21f, 6.23f, 11.08f, 6.0f, 12.0f, 6.0f)
            curveToRelative(3.04f, 0.0f, 5.5f, 2.46f, 5.5f, 5.5f)
            verticalLineToRelative(0.5f)
            horizontalLineTo(19.0f)
            curveToRelative(1.66f, 0.0f, 3.0f, 1.34f, 3.0f, 3.0f)
            curveToRelative(0.0f, 1.13f, -0.64f, 2.11f, -1.56f, 2.62f)
            lineToRelative(1.45f, 1.45f)
            curveTo(23.16f, 18.16f, 24.0f, 16.68f, 24.0f, 15.0f)
            curveToRelative(0.0f, -2.64f, -2.05f, -4.78f, -4.65f, -4.96f)
            close()
            moveTo(3.0f, 5.27f)
            lineToRelative(2.75f, 2.74f)
            curveTo(2.56f, 8.15f, 0.0f, 10.77f, 0.0f, 14.0f)
            curveToRelative(0.0f, 3.31f, 2.69f, 6.0f, 6.0f, 6.0f)
            horizontalLineToRelative(11.73f)
            lineToRelative(2.0f, 2.0f)
            lineTo(21.0f, 20.73f)
            lineTo(4.27f, 4.0f)
            lineTo(3.0f, 5.27f)
            close()
            moveTo(7.73f, 10.0f)
            lineToRelative(8.0f, 8.0f)
            horizontalLineTo(6.0f)
            curveToRelative(-2.21f, 0.0f, -4.0f, -1.79f, -4.0f, -4.0f)
            reflectiveCurveToRelative(1.79f, -4.0f, 4.0f, -4.0f)
            horizontalLineToRelative(1.73f)
            close()
            }
            }
        }

        val Lock: ImageVector by lazy {
            materialIcon(name = "Filled.Lock") {
            materialPath {
            moveTo(18.0f, 8.0f)
            horizontalLineToRelative(-1.0f)
            lineTo(17.0f, 6.0f)
            curveToRelative(0.0f, -2.76f, -2.24f, -5.0f, -5.0f, -5.0f)
            reflectiveCurveTo(7.0f, 3.24f, 7.0f, 6.0f)
            verticalLineToRelative(2.0f)
            lineTo(6.0f, 8.0f)
            curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
            verticalLineToRelative(10.0f)
            curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
            horizontalLineToRelative(12.0f)
            curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
            lineTo(20.0f, 10.0f)
            curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
            close()
            moveTo(12.0f, 17.0f)
            curveToRelative(-1.1f, 0.0f, -2.0f, -0.9f, -2.0f, -2.0f)
            reflectiveCurveToRelative(0.9f, -2.0f, 2.0f, -2.0f)
            reflectiveCurveToRelative(2.0f, 0.9f, 2.0f, 2.0f)
            reflectiveCurveToRelative(-0.9f, 2.0f, -2.0f, 2.0f)
            close()
            moveTo(15.1f, 8.0f)
            lineTo(8.9f, 8.0f)
            lineTo(8.9f, 6.0f)
            curveToRelative(0.0f, -1.71f, 1.39f, -3.1f, 3.1f, -3.1f)
            curveToRelative(1.71f, 0.0f, 3.1f, 1.39f, 3.1f, 3.1f)
            verticalLineToRelative(2.0f)
            close()
            }
            }
        }

        val LockOpen: ImageVector by lazy {
            materialIcon(name = "Filled.LockOpen") {
            materialPath {
            moveTo(12.0f, 17.0f)
            curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
            reflectiveCurveToRelative(-0.9f, -2.0f, -2.0f, -2.0f)
            reflectiveCurveToRelative(-2.0f, 0.9f, -2.0f, 2.0f)
            reflectiveCurveToRelative(0.9f, 2.0f, 2.0f, 2.0f)
            close()
            moveTo(18.0f, 8.0f)
            horizontalLineToRelative(-1.0f)
            lineTo(17.0f, 6.0f)
            curveToRelative(0.0f, -2.76f, -2.24f, -5.0f, -5.0f, -5.0f)
            reflectiveCurveTo(7.0f, 3.24f, 7.0f, 6.0f)
            horizontalLineToRelative(1.9f)
            curveToRelative(0.0f, -1.71f, 1.39f, -3.1f, 3.1f, -3.1f)
            curveToRelative(1.71f, 0.0f, 3.1f, 1.39f, 3.1f, 3.1f)
            verticalLineToRelative(2.0f)
            lineTo(6.0f, 8.0f)
            curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
            verticalLineToRelative(10.0f)
            curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
            horizontalLineToRelative(12.0f)
            curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
            lineTo(20.0f, 10.0f)
            curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
            close()
            moveTo(18.0f, 20.0f)
            lineTo(6.0f, 20.0f)
            lineTo(6.0f, 10.0f)
            horizontalLineToRelative(12.0f)
            verticalLineToRelative(10.0f)
            close()
            }
            }
        }

        val Visibility: ImageVector by lazy {
            materialIcon(name = "Filled.Visibility") {
            materialPath {
            moveTo(12.0f, 4.5f)
            curveTo(7.0f, 4.5f, 2.73f, 7.61f, 1.0f, 12.0f)
            curveToRelative(1.73f, 4.39f, 6.0f, 7.5f, 11.0f, 7.5f)
            reflectiveCurveToRelative(9.27f, -3.11f, 11.0f, -7.5f)
            curveToRelative(-1.73f, -4.39f, -6.0f, -7.5f, -11.0f, -7.5f)
            close()
            moveTo(12.0f, 17.0f)
            curveToRelative(-2.76f, 0.0f, -5.0f, -2.24f, -5.0f, -5.0f)
            reflectiveCurveToRelative(2.24f, -5.0f, 5.0f, -5.0f)
            reflectiveCurveToRelative(5.0f, 2.24f, 5.0f, 5.0f)
            reflectiveCurveToRelative(-2.24f, 5.0f, -5.0f, 5.0f)
            close()
            moveTo(12.0f, 9.0f)
            curveToRelative(-1.66f, 0.0f, -3.0f, 1.34f, -3.0f, 3.0f)
            reflectiveCurveToRelative(1.34f, 3.0f, 3.0f, 3.0f)
            reflectiveCurveToRelative(3.0f, -1.34f, 3.0f, -3.0f)
            reflectiveCurveToRelative(-1.34f, -3.0f, -3.0f, -3.0f)
            close()
            }
            }
        }

        val VisibilityOff: ImageVector by lazy {
            materialIcon(name = "Filled.VisibilityOff") {
            materialPath {
            moveTo(12.0f, 7.0f)
            curveToRelative(2.76f, 0.0f, 5.0f, 2.24f, 5.0f, 5.0f)
            curveToRelative(0.0f, 0.65f, -0.13f, 1.26f, -0.36f, 1.83f)
            lineToRelative(2.92f, 2.92f)
            curveToRelative(1.51f, -1.26f, 2.7f, -2.89f, 3.43f, -4.75f)
            curveToRelative(-1.73f, -4.39f, -6.0f, -7.5f, -11.0f, -7.5f)
            curveToRelative(-1.4f, 0.0f, -2.74f, 0.25f, -3.98f, 0.7f)
            lineToRelative(2.16f, 2.16f)
            curveTo(10.74f, 7.13f, 11.35f, 7.0f, 12.0f, 7.0f)
            close()
            moveTo(2.0f, 4.27f)
            lineToRelative(2.28f, 2.28f)
            lineToRelative(0.46f, 0.46f)
            curveTo(3.08f, 8.3f, 1.78f, 10.02f, 1.0f, 12.0f)
            curveToRelative(1.73f, 4.39f, 6.0f, 7.5f, 11.0f, 7.5f)
            curveToRelative(1.55f, 0.0f, 3.03f, -0.3f, 4.38f, -0.84f)
            lineToRelative(0.42f, 0.42f)
            lineTo(19.73f, 22.0f)
            lineTo(21.0f, 20.73f)
            lineTo(3.27f, 3.0f)
            lineTo(2.0f, 4.27f)
            close()
            moveTo(7.53f, 9.8f)
            lineToRelative(1.55f, 1.55f)
            curveToRelative(-0.05f, 0.21f, -0.08f, 0.43f, -0.08f, 0.65f)
            curveToRelative(0.0f, 1.66f, 1.34f, 3.0f, 3.0f, 3.0f)
            curveToRelative(0.22f, 0.0f, 0.44f, -0.03f, 0.65f, -0.08f)
            lineToRelative(1.55f, 1.55f)
            curveToRelative(-0.67f, 0.33f, -1.41f, 0.53f, -2.2f, 0.53f)
            curveToRelative(-2.76f, 0.0f, -5.0f, -2.24f, -5.0f, -5.0f)
            curveToRelative(0.0f, -0.79f, 0.2f, -1.53f, 0.53f, -2.2f)
            close()
            moveTo(11.84f, 9.02f)
            lineToRelative(3.15f, 3.15f)
            lineToRelative(0.02f, -0.16f)
            curveToRelative(0.0f, -1.66f, -1.34f, -3.0f, -3.0f, -3.0f)
            lineToRelative(-0.17f, 0.01f)
            close()
            }
            }
        }

    }

    object Outlined {
        val Album: ImageVector by lazy {
            materialIcon(name = "Outlined.Album") {
            materialPath {
            moveTo(12.0f, 2.0f)
            curveTo(6.48f, 2.0f, 2.0f, 6.48f, 2.0f, 12.0f)
            reflectiveCurveToRelative(4.48f, 10.0f, 10.0f, 10.0f)
            reflectiveCurveToRelative(10.0f, -4.48f, 10.0f, -10.0f)
            reflectiveCurveTo(17.52f, 2.0f, 12.0f, 2.0f)
            close()
            moveTo(12.0f, 20.0f)
            curveToRelative(-4.41f, 0.0f, -8.0f, -3.59f, -8.0f, -8.0f)
            reflectiveCurveToRelative(3.59f, -8.0f, 8.0f, -8.0f)
            reflectiveCurveToRelative(8.0f, 3.59f, 8.0f, 8.0f)
            reflectiveCurveToRelative(-3.59f, 8.0f, -8.0f, 8.0f)
            close()
            moveTo(12.0f, 7.5f)
            curveToRelative(-2.49f, 0.0f, -4.5f, 2.01f, -4.5f, 4.5f)
            reflectiveCurveToRelative(2.01f, 4.5f, 4.5f, 4.5f)
            reflectiveCurveToRelative(4.5f, -2.01f, 4.5f, -4.5f)
            reflectiveCurveToRelative(-2.01f, -4.5f, -4.5f, -4.5f)
            close()
            moveTo(12.0f, 13.0f)
            curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
            reflectiveCurveToRelative(0.45f, -1.0f, 1.0f, -1.0f)
            reflectiveCurveToRelative(1.0f, 0.45f, 1.0f, 1.0f)
            reflectiveCurveToRelative(-0.45f, 1.0f, -1.0f, 1.0f)
            close()
            }
            }
        }

        val LibraryMusic: ImageVector by lazy {
            materialIcon(name = "Outlined.LibraryMusic") {
            materialPath {
            moveTo(20.0f, 2.0f)
            lineTo(8.0f, 2.0f)
            curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
            verticalLineToRelative(12.0f)
            curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
            horizontalLineToRelative(12.0f)
            curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
            lineTo(22.0f, 4.0f)
            curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
            close()
            moveTo(20.0f, 16.0f)
            lineTo(8.0f, 16.0f)
            lineTo(8.0f, 4.0f)
            horizontalLineToRelative(12.0f)
            verticalLineToRelative(12.0f)
            close()
            moveTo(12.5f, 15.0f)
            curveToRelative(1.38f, 0.0f, 2.5f, -1.12f, 2.5f, -2.5f)
            lineTo(15.0f, 7.0f)
            horizontalLineToRelative(3.0f)
            lineTo(18.0f, 5.0f)
            horizontalLineToRelative(-4.0f)
            verticalLineToRelative(5.51f)
            curveToRelative(-0.42f, -0.32f, -0.93f, -0.51f, -1.5f, -0.51f)
            curveToRelative(-1.38f, 0.0f, -2.5f, 1.12f, -2.5f, 2.5f)
            reflectiveCurveToRelative(1.12f, 2.5f, 2.5f, 2.5f)
            close()
            moveTo(4.0f, 6.0f)
            lineTo(2.0f, 6.0f)
            verticalLineToRelative(14.0f)
            curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
            horizontalLineToRelative(14.0f)
            verticalLineToRelative(-2.0f)
            lineTo(4.0f, 20.0f)
            lineTo(4.0f, 6.0f)
            close()
            }
            }
        }

        val MusicNote: ImageVector by lazy {
            materialIcon(name = "Outlined.MusicNote") {
            materialPath {
            moveTo(12.0f, 3.0f)
            lineToRelative(0.01f, 10.55f)
            curveToRelative(-0.59f, -0.34f, -1.27f, -0.55f, -2.0f, -0.55f)
            curveTo(7.79f, 13.0f, 6.0f, 14.79f, 6.0f, 17.0f)
            reflectiveCurveToRelative(1.79f, 4.0f, 4.01f, 4.0f)
            reflectiveCurveTo(14.0f, 19.21f, 14.0f, 17.0f)
            lineTo(14.0f, 7.0f)
            horizontalLineToRelative(4.0f)
            lineTo(18.0f, 3.0f)
            horizontalLineToRelative(-6.0f)
            close()
            moveTo(10.01f, 19.0f)
            curveToRelative(-1.1f, 0.0f, -2.0f, -0.9f, -2.0f, -2.0f)
            reflectiveCurveToRelative(0.9f, -2.0f, 2.0f, -2.0f)
            reflectiveCurveToRelative(2.0f, 0.9f, 2.0f, 2.0f)
            reflectiveCurveToRelative(-0.9f, 2.0f, -2.0f, 2.0f)
            close()
            }
            }
        }

        val QueueMusic: ImageVector by lazy {
            materialIcon(name = "Outlined.QueueMusic") {
            materialPath {
            moveTo(22.0f, 6.0f)
            horizontalLineToRelative(-5.0f)
            verticalLineToRelative(8.18f)
            curveTo(16.69f, 14.07f, 16.35f, 14.0f, 16.0f, 14.0f)
            curveToRelative(-1.66f, 0.0f, -3.0f, 1.34f, -3.0f, 3.0f)
            reflectiveCurveToRelative(1.34f, 3.0f, 3.0f, 3.0f)
            reflectiveCurveToRelative(3.0f, -1.34f, 3.0f, -3.0f)
            verticalLineTo(8.0f)
            horizontalLineToRelative(3.0f)
            verticalLineTo(6.0f)
            close()
            moveTo(15.0f, 6.0f)
            horizontalLineTo(3.0f)
            verticalLineToRelative(2.0f)
            horizontalLineToRelative(12.0f)
            verticalLineTo(6.0f)
            close()
            moveTo(15.0f, 10.0f)
            horizontalLineTo(3.0f)
            verticalLineToRelative(2.0f)
            horizontalLineToRelative(12.0f)
            verticalLineTo(10.0f)
            close()
            moveTo(11.0f, 14.0f)
            horizontalLineTo(3.0f)
            verticalLineToRelative(2.0f)
            horizontalLineToRelative(8.0f)
            verticalLineTo(14.0f)
            close()
            }
            }
        }

    }

    object Rounded {
        val Bluetooth: ImageVector by lazy {
            materialIcon(name = "Rounded.Bluetooth") {
            materialPath {
            moveTo(17.0f, 7.0f)
            lineToRelative(-4.29f, -4.29f)
            curveToRelative(-0.63f, -0.63f, -1.71f, -0.19f, -1.71f, 0.7f)
            verticalLineToRelative(6.18f)
            lineTo(7.11f, 5.7f)
            curveToRelative(-0.39f, -0.39f, -1.02f, -0.39f, -1.41f, 0.0f)
            curveToRelative(-0.39f, 0.39f, -0.39f, 1.02f, 0.0f, 1.41f)
            lineTo(10.59f, 12.0f)
            lineTo(5.7f, 16.89f)
            curveToRelative(-0.39f, 0.39f, -0.39f, 1.02f, 0.0f, 1.41f)
            curveToRelative(0.39f, 0.39f, 1.02f, 0.39f, 1.41f, 0.0f)
            lineTo(11.0f, 14.41f)
            verticalLineToRelative(6.18f)
            curveToRelative(0.0f, 0.89f, 1.08f, 1.34f, 1.71f, 0.71f)
            lineTo(17.0f, 17.0f)
            curveToRelative(0.39f, -0.39f, 0.39f, -1.02f, 0.0f, -1.41f)
            lineTo(13.41f, 12.0f)
            lineTo(17.0f, 8.42f)
            curveToRelative(0.39f, -0.39f, 0.39f, -1.03f, 0.0f, -1.42f)
            close()
            moveTo(13.0f, 5.83f)
            lineToRelative(1.88f, 1.88f)
            lineTo(13.0f, 9.59f)
            lineTo(13.0f, 5.83f)
            close()
            moveTo(14.88f, 16.29f)
            lineTo(13.0f, 18.17f)
            verticalLineToRelative(-3.76f)
            lineToRelative(1.88f, 1.88f)
            close()
            }
            }
        }

        val Cable: ImageVector by lazy {
            materialIcon(name = "Rounded.Cable") {
            materialPath {
            moveTo(20.0f, 5.0f)
            verticalLineTo(4.0f)
            curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
            horizontalLineToRelative(-2.0f)
            curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
            verticalLineToRelative(1.0f)
            horizontalLineToRelative(0.0f)
            curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
            verticalLineToRelative(3.0f)
            curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
            horizontalLineToRelative(1.0f)
            lineToRelative(0.0f, 6.91f)
            curveToRelative(0.0f, 1.04f, -0.76f, 1.98f, -1.79f, 2.08f)
            curveTo(14.01f, 19.11f, 13.0f, 18.17f, 13.0f, 17.0f)
            lineToRelative(0.0f, -9.86f)
            curveToRelative(0.0f, -2.13f, -1.61f, -3.99f, -3.74f, -4.13f)
            curveTo(6.93f, 2.86f, 5.0f, 4.7f, 5.0f, 7.0f)
            verticalLineToRelative(7.0f)
            horizontalLineTo(4.0f)
            curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
            verticalLineToRelative(3.0f)
            curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
            horizontalLineToRelative(0.0f)
            verticalLineToRelative(1.0f)
            curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
            horizontalLineToRelative(2.0f)
            curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
            verticalLineToRelative(-1.0f)
            horizontalLineToRelative(0.0f)
            curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
            verticalLineToRelative(-3.0f)
            curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
            horizontalLineTo(7.0f)
            lineToRelative(0.0f, -6.91f)
            curveToRelative(0.0f, -1.04f, 0.76f, -1.98f, 1.79f, -2.08f)
            curveTo(9.99f, 4.89f, 11.0f, 5.83f, 11.0f, 7.0f)
            lineToRelative(0.0f, 9.86f)
            curveToRelative(0.0f, 2.13f, 1.61f, 3.99f, 3.74f, 4.13f)
            curveTo(17.07f, 21.14f, 19.0f, 19.3f, 19.0f, 17.0f)
            verticalLineToRelative(-7.0f)
            horizontalLineToRelative(1.0f)
            curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
            verticalLineTo(6.0f)
            curveTo(21.0f, 5.45f, 20.55f, 5.0f, 20.0f, 5.0f)
            lineTo(20.0f, 5.0f)
            close()
            }
            }
        }

        val Headphones: ImageVector by lazy {
            materialIcon(name = "Rounded.Headphones") {
            materialPath {
            moveTo(3.0f, 12.0f)
            verticalLineToRelative(7.0f)
            curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
            horizontalLineToRelative(2.0f)
            curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
            verticalLineToRelative(-4.0f)
            curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
            horizontalLineTo(5.0f)
            verticalLineToRelative(-1.0f)
            curveToRelative(0.0f, -3.87f, 3.13f, -7.0f, 7.0f, -7.0f)
            reflectiveCurveToRelative(7.0f, 3.13f, 7.0f, 7.0f)
            verticalLineToRelative(1.0f)
            horizontalLineToRelative(-2.0f)
            curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
            verticalLineToRelative(4.0f)
            curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
            horizontalLineToRelative(2.0f)
            curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
            verticalLineToRelative(-7.0f)
            curveToRelative(0.0f, -4.97f, -4.03f, -9.0f, -9.0f, -9.0f)
            reflectiveCurveTo(3.0f, 7.03f, 3.0f, 12.0f)
            close()
            }
            }
        }

        val Speaker: ImageVector by lazy {
            materialIcon(name = "Rounded.Speaker") {
            materialPath {
            moveTo(17.0f, 2.0f)
            lineTo(7.0f, 2.0f)
            curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
            verticalLineToRelative(16.0f)
            curveToRelative(0.0f, 1.1f, 0.9f, 1.99f, 2.0f, 1.99f)
            lineTo(17.0f, 22.0f)
            curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
            lineTo(19.0f, 4.0f)
            curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
            close()
            moveTo(12.0f, 4.0f)
            curveToRelative(1.1f, 0.0f, 2.0f, 0.9f, 2.0f, 2.0f)
            reflectiveCurveToRelative(-0.9f, 2.0f, -2.0f, 2.0f)
            curveToRelative(-1.11f, 0.0f, -2.0f, -0.9f, -2.0f, -2.0f)
            reflectiveCurveToRelative(0.89f, -2.0f, 2.0f, -2.0f)
            close()
            moveTo(12.0f, 20.0f)
            curveToRelative(-2.76f, 0.0f, -5.0f, -2.24f, -5.0f, -5.0f)
            reflectiveCurveToRelative(2.24f, -5.0f, 5.0f, -5.0f)
            reflectiveCurveToRelative(5.0f, 2.24f, 5.0f, 5.0f)
            reflectiveCurveToRelative(-2.24f, 5.0f, -5.0f, 5.0f)
            close()
            moveTo(12.0f, 12.0f)
            curveToRelative(-1.66f, 0.0f, -3.0f, 1.34f, -3.0f, 3.0f)
            reflectiveCurveToRelative(1.34f, 3.0f, 3.0f, 3.0f)
            reflectiveCurveToRelative(3.0f, -1.34f, 3.0f, -3.0f)
            reflectiveCurveToRelative(-1.34f, -3.0f, -3.0f, -3.0f)
            close()
            }
            }
        }

        val Usb: ImageVector by lazy {
            materialIcon(name = "Rounded.Usb") {
            materialPath {
            moveTo(18.0f, 7.0f)
            horizontalLineToRelative(-2.0f)
            curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
            verticalLineToRelative(2.0f)
            curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
            verticalLineToRelative(2.0f)
            horizontalLineToRelative(-3.0f)
            verticalLineTo(5.0f)
            horizontalLineToRelative(1.0f)
            curveToRelative(0.41f, 0.0f, 0.65f, -0.47f, 0.4f, -0.8f)
            lineToRelative(-2.0f, -2.67f)
            curveToRelative(-0.2f, -0.27f, -0.6f, -0.27f, -0.8f, 0.0f)
            lineToRelative(-2.0f, 2.67f)
            curveToRelative(-0.25f, 0.33f, -0.01f, 0.8f, 0.4f, 0.8f)
            horizontalLineToRelative(1.0f)
            verticalLineToRelative(8.0f)
            horizontalLineTo(8.0f)
            verticalLineToRelative(-2.07f)
            curveToRelative(0.83f, -0.44f, 1.38f, -1.36f, 1.14f, -2.43f)
            curveToRelative(-0.17f, -0.77f, -0.77f, -1.4f, -1.52f, -1.61f)
            curveTo(6.15f, 6.48f, 4.8f, 7.59f, 4.8f, 9.0f)
            curveToRelative(0.0f, 0.85f, 0.5f, 1.56f, 1.2f, 1.93f)
            verticalLineTo(13.0f)
            curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
            horizontalLineToRelative(3.0f)
            verticalLineToRelative(3.05f)
            curveToRelative(-0.86f, 0.45f, -1.39f, 1.42f, -1.13f, 2.49f)
            curveToRelative(0.18f, 0.75f, 0.79f, 1.38f, 1.54f, 1.58f)
            curveToRelative(1.46f, 0.39f, 2.8f, -0.7f, 2.8f, -2.12f)
            curveToRelative(0.0f, -0.85f, -0.49f, -1.58f, -1.2f, -1.95f)
            verticalLineTo(15.0f)
            horizontalLineToRelative(3.0f)
            curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
            verticalLineToRelative(-2.0f)
            curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
            verticalLineTo(8.0f)
            curveTo(19.0f, 7.45f, 18.55f, 7.0f, 18.0f, 7.0f)
            close()
            }
            }
        }

    }

}
