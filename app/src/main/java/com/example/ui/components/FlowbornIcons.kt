package com.example.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Flowborn's original icon set. Every glyph is drawn on a 24x24 optical grid with
 * either solid silhouettes or 1.8dp rounded strokes so navigation, toolbars, and
 * reader controls keep the same visual rhythm across themes and sizes.
 */
object FlowbornIcons {
    val Home: ImageVector by lazy { vector("Flowborn.Home") { filledHome() } }
    val HomeOutlined: ImageVector by lazy { vector("Flowborn.HomeOutlined") { outlinedHome() } }
    val Discover: ImageVector by lazy { vector("Flowborn.Discover") { filledDiscover() } }
    val DiscoverOutlined: ImageVector by lazy { vector("Flowborn.DiscoverOutlined") { outlinedDiscover() } }
    val Library: ImageVector by lazy { vector("Flowborn.Library") { filledLibrary() } }
    val LibraryOutlined: ImageVector by lazy { vector("Flowborn.LibraryOutlined") { outlinedLibrary() } }
    val Sources: ImageVector by lazy { vector("Flowborn.Sources") { filledSources() } }
    val SourcesOutlined: ImageVector by lazy { vector("Flowborn.SourcesOutlined") { outlinedSources() } }
    val Settings: ImageVector by lazy { vector("Flowborn.Settings") { filledSettings() } }
    val SettingsOutlined: ImageVector by lazy { vector("Flowborn.SettingsOutlined") { outlinedSettings() } }

    val Search: ImageVector by lazy { vector("Flowborn.Search") { stroke { circle(10.5f, 10.5f, 6f); moveTo(15f, 15f); lineTo(21f, 21f) } } }
    val Close: ImageVector by lazy { vector("Flowborn.Close") { stroke { moveTo(5.5f, 5.5f); lineTo(18.5f, 18.5f); moveTo(18.5f, 5.5f); lineTo(5.5f, 5.5f) } } }
    val Check: ImageVector by lazy { vector("Flowborn.Check") { stroke { moveTo(4.5f, 12.5f); lineTo(9.5f, 17.5f); lineTo(19.5f, 6.5f) } } }
    val CheckBadge: ImageVector by lazy { vector("Flowborn.CheckBadge") { stroke { diamond(12f, 12f, 10f) }; stroke { moveTo(7.8f, 12.1f); lineTo(10.7f, 15f); lineTo(16.4f, 8.9f) } } }
    val Alert: ImageVector by lazy {
        vector("Flowborn.Alert") {
            stroke { moveTo(12f, 2.6f); lineTo(22.2f, 20.4f); lineTo(1.8f, 20.4f); close() }
            stroke { moveTo(12f, 8.4f); lineTo(12f, 14.2f); moveTo(12f, 17.5f); lineTo(12f, 17.9f) }
        }
    }
    val ArrowBack: ImageVector by lazy { vector("Flowborn.ArrowBack") { stroke { moveTo(20f, 12f); lineTo(4.5f, 12f); moveTo(10.5f, 5.8f); lineTo(4.3f, 12f); lineTo(10.5f, 18.2f) } } }
    val ArrowForward: ImageVector by lazy { vector("Flowborn.ArrowForward") { stroke { moveTo(4f, 12f); lineTo(19.5f, 12f); moveTo(13.5f, 5.8f); lineTo(19.7f, 12f); lineTo(13.5f, 18.2f) } } }
    val ArrowUp: ImageVector by lazy { vector("Flowborn.ArrowUp") { stroke { moveTo(12f, 20f); lineTo(12f, 4.5f); moveTo(5.8f, 10.5f); lineTo(12f, 4.3f); lineTo(18.2f, 10.5f) } } }
    val OpenInNew: ImageVector by lazy {
        vector("Flowborn.OpenInNew") {
            stroke { moveTo(13.5f, 4f); lineTo(20f, 4f); lineTo(20f, 10.5f); moveTo(20f, 4f); lineTo(10.8f, 13.2f) }
            stroke { moveTo(17.5f, 14f); lineTo(17.5f, 19.5f); lineTo(4.5f, 19.5f); lineTo(4.5f, 6.5f); lineTo(10f, 6.5f) }
        }
    }
    val BookOpen: ImageVector by lazy {
        vector("Flowborn.BookOpen") {
            filled { moveTo(2.5f, 4.2f); quadTo(6.8f, 3.4f, 11.8f, 6.1f); lineTo(11.8f, 20.6f); quadTo(7.4f, 18.2f, 2.5f, 18.9f); close() }
            filled { moveTo(21.5f, 4.2f); quadTo(17.2f, 3.4f, 12.2f, 6.1f); lineTo(12.2f, 20.6f); quadTo(16.6f, 18.2f, 21.5f, 18.9f); close() }
        }
    }
    val Refresh: ImageVector by lazy {
        vector("Flowborn.Refresh") {
            stroke { moveTo(19.5f, 11.2f); curveTo(19.1f, 6.8f, 15.5f, 3.7f, 11f, 4.1f); curveTo(7.9f, 4.4f, 5.2f, 6.2f, 3.9f, 8.9f) }
            stroke { moveTo(4.3f, 4.3f); lineTo(4.1f, 9.2f); lineTo(9f, 9f) }
            stroke { moveTo(4.5f, 12.8f); curveTo(4.9f, 17.2f, 8.5f, 20.3f, 13f, 19.9f); curveTo(16.1f, 19.6f, 18.8f, 17.8f, 20.1f, 15.1f) }
            stroke { moveTo(19.7f, 19.7f); lineTo(19.9f, 14.8f); lineTo(15f, 15f) }
        }
    }
    val Sync: ImageVector by lazy {
        vector("Flowborn.Sync") {
            stroke { moveTo(4.2f, 8.3f); lineTo(18.3f, 8.3f); moveTo(14.6f, 4.6f); lineTo(18.3f, 8.3f); lineTo(14.6f, 12f) }
            stroke { moveTo(19.8f, 15.7f); lineTo(5.7f, 15.7f); moveTo(9.4f, 12f); lineTo(5.7f, 15.7f); lineTo(9.4f, 19.4f) }
        }
    }
    val SwapHoriz: ImageVector by lazy {
        vector("Flowborn.SwapHoriz") {
            stroke { moveTo(3.5f, 8.4f); lineTo(19.2f, 8.4f); moveTo(15.3f, 4.5f); lineTo(19.2f, 8.4f); lineTo(15.3f, 12.3f) }
            stroke { moveTo(20.5f, 15.6f); lineTo(4.8f, 15.6f); moveTo(8.7f, 11.7f); lineTo(4.8f, 15.6f); lineTo(8.7f, 19.5f) }
        }
    }
    val SwapVert: ImageVector by lazy {
        vector("Flowborn.SwapVert") {
            stroke { moveTo(8.4f, 3.5f); lineTo(8.4f, 19.2f); moveTo(4.5f, 15.3f); lineTo(8.4f, 19.2f); lineTo(12.3f, 15.3f) }
            stroke { moveTo(15.6f, 20.5f); lineTo(15.6f, 4.8f); moveTo(11.7f, 8.7f); lineTo(15.6f, 4.8f); lineTo(19.5f, 8.7f) }
        }
    }
    val Bookmark: ImageVector by lazy { vector("Flowborn.Bookmark") { filled { moveTo(5.2f, 3.2f); lineTo(18.8f, 3.2f); lineTo(18.8f, 21f); lineTo(12f, 16.2f); lineTo(5.2f, 21f); close() } } }
    val BookmarkOutlined: ImageVector by lazy { vector("Flowborn.BookmarkOutlined") { stroke { moveTo(5.6f, 3.6f); lineTo(18.4f, 3.6f); lineTo(18.4f, 20.2f); lineTo(12f, 15.6f); lineTo(5.6f, 20.2f); close() } } }
    val Play: ImageVector by lazy { vector("Flowborn.Play") { filled { moveTo(7.3f, 3.9f); lineTo(20f, 12f); lineTo(7.3f, 20.1f); close() } } }
    val PlayBadge: ImageVector by lazy {
        vector("Flowborn.PlayBadge") {
            stroke { roundedTile(3f, 3f, 18f, 18f, 5f) }
            filled { moveTo(9.4f, 7.6f); lineTo(17f, 12f); lineTo(9.4f, 16.4f); close() }
        }
    }
    val Link: ImageVector by lazy {
        vector("Flowborn.Link") {
            stroke { moveTo(9.4f, 14.6f); curveTo(7.4f, 12.6f, 7.4f, 9.3f, 9.4f, 7.3f); lineTo(11.2f, 5.5f); curveTo(13.2f, 3.5f, 16.5f, 3.5f, 18.5f, 5.5f); curveTo(20.5f, 7.5f, 20.5f, 10.8f, 18.5f, 12.8f); lineTo(16.7f, 14.6f) }
            stroke { moveTo(14.6f, 9.4f); curveTo(16.6f, 11.4f, 16.6f, 14.7f, 14.6f, 16.7f); lineTo(12.8f, 18.5f); curveTo(10.8f, 20.5f, 7.5f, 20.5f, 5.5f, 18.5f); curveTo(3.5f, 16.5f, 3.5f, 13.2f, 5.5f, 11.2f); lineTo(7.3f, 9.4f) }
            stroke { moveTo(9f, 12f); lineTo(15f, 12f) }
        }
    }
    val AddLink: ImageVector by lazy {
        vector("Flowborn.AddLink") {
            stroke { moveTo(9.2f, 14.2f); curveTo(7.3f, 12.3f, 7.3f, 9.2f, 9.2f, 7.3f); lineTo(10.8f, 5.7f); curveTo(12.7f, 3.8f, 15.8f, 3.8f, 17.7f, 5.7f); curveTo(19.6f, 7.6f, 19.6f, 10.7f, 17.7f, 12.6f); lineTo(16.1f, 14.2f) }
            stroke { moveTo(4f, 17.6f); lineTo(10.4f, 17.6f); moveTo(7.2f, 14.4f); lineTo(7.2f, 20.8f) }
        }
    }
    val Speed: ImageVector by lazy {
        vector("Flowborn.Speed") {
            stroke { moveTo(4f, 17.5f); curveTo(1.9f, 11.9f, 5.2f, 5.6f, 12f, 4.5f); curveTo(18.8f, 5.6f, 22.1f, 11.9f, 20f, 17.5f) }
            stroke { moveTo(12f, 14.5f); lineTo(16.5f, 9.2f) }
            filled { circleAt(12f, 15.2f, 2f) }
        }
    }
    val Download: ImageVector by lazy {
        vector("Flowborn.Download") {
            stroke { moveTo(12f, 3.5f); lineTo(12f, 14.4f); moveTo(7.6f, 10.2f); lineTo(12f, 14.6f); lineTo(16.4f, 10.2f) }
            stroke { moveTo(4.2f, 15.5f); lineTo(4.2f, 20.2f); lineTo(19.8f, 20.2f); lineTo(19.8f, 15.5f) }
        }
    }
    val List: ImageVector by lazy {
        vector("Flowborn.List") {
            filled { circleAt(5f, 6.2f, 1.6f); circleAt(5f, 12f, 1.6f); circleAt(5f, 17.8f, 1.6f) }
            stroke { moveTo(9f, 6.2f); lineTo(20f, 6.2f); moveTo(9f, 12f); lineTo(20f, 12f); moveTo(9f, 17.8f); lineTo(20f, 17.8f) }
        }
    }
    val Restore: ImageVector by lazy {
        vector("Flowborn.Restore") {
            stroke { moveTo(4.6f, 11.7f); curveTo(4.9f, 7.3f, 8.5f, 4f, 13f, 4.3f); curveTo(17.7f, 4.6f, 21.2f, 8.6f, 20.7f, 13.3f); curveTo(20.2f, 18f, 16.3f, 21.4f, 11.6f, 20.9f); curveTo(8.3f, 20.5f, 5.6f, 18.3f, 4.4f, 15.2f) }
            stroke { moveTo(4.2f, 4.5f); lineTo(4.4f, 9.4f); lineTo(9.3f, 9.2f) }
            stroke { moveTo(12f, 8f); lineTo(12f, 12.5f); lineTo(15.3f, 14.4f) }
        }
    }
    val CloudCheck: ImageVector by lazy {
        vector("Flowborn.CloudCheck") {
            stroke { moveTo(7.2f, 18.5f); curveTo(3.7f, 18.6f, 2.2f, 13.8f, 4.5f, 11.6f); curveTo(5.2f, 11f, 6f, 10.7f, 6.9f, 10.7f); curveTo(7.6f, 6.7f, 11.6f, 4.2f, 15.4f, 5.8f); curveTo(17.8f, 6.8f, 19.3f, 9.1f, 19.3f, 11.7f); curveTo(21.9f, 12.1f, 22.6f, 15.6f, 20.6f, 17.2f); curveTo(19.9f, 17.8f, 19f, 18.1f, 18.1f, 18.1f) }
            stroke { moveTo(8.4f, 14.6f); lineTo(11f, 17.2f); lineTo(15.7f, 11.7f) }
        }
    }
    val Account: ImageVector by lazy {
        vector("Flowborn.Account") {
            stroke { circle(12f, 8.3f, 3.7f) }
            stroke { moveTo(4.7f, 20.2f); curveTo(5.4f, 16.2f, 8.3f, 14f, 12f, 14f); curveTo(15.7f, 14f, 18.6f, 16.2f, 19.3f, 20.2f) }
        }
    }
    val Trash: ImageVector by lazy {
        vector("Flowborn.Trash") {
            stroke { moveTo(4.5f, 7f); lineTo(19.5f, 7f); moveTo(9.2f, 4.2f); lineTo(14.8f, 4.2f) }
            stroke { moveTo(6.4f, 7f); lineTo(7.4f, 20.2f); lineTo(16.6f, 20.2f); lineTo(17.6f, 7f) }
            stroke { moveTo(10f, 10.5f); lineTo(10.4f, 16.6f); moveTo(14f, 10.5f); lineTo(13.6f, 16.6f) }
        }
    }
    val Star: ImageVector by lazy {
        vector("Flowborn.Star") {
            filled { moveTo(12f, 2.8f); lineTo(14.8f, 9f); lineTo(21.6f, 9.8f); lineTo(16.6f, 14.4f); lineTo(18f, 21.1f); lineTo(12f, 17.8f); lineTo(6f, 21.1f); lineTo(7.4f, 14.4f); lineTo(2.4f, 9.8f); lineTo(9.2f, 9f); close() }
        }
    }
}


private fun vector(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply(block).build()

private fun ImageVector.Builder.stroke(color: Color = Color.Black, block: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit) {
    path(
        stroke = SolidColor(color),
        strokeLineWidth = 1.8f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    ) { block() }
}

private fun ImageVector.Builder.filled(color: Color = Color.Black, block: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit) {
    path(fill = SolidColor(color)) { block() }
}

private fun ImageVector.Builder.filledHome() {
    filled {
        moveTo(3.2f, 10.6f)
        lineTo(12f, 3.1f)
        lineTo(20.8f, 10.6f)
        lineTo(18.9f, 10.6f)
        lineTo(18.9f, 20.7f)
        lineTo(14.1f, 20.7f)
        lineTo(14.1f, 14.5f)
        lineTo(9.9f, 14.5f)
        lineTo(9.9f, 20.7f)
        lineTo(5.1f, 20.7f)
        lineTo(5.1f, 10.6f)
        close()
    }
}

private fun ImageVector.Builder.outlinedHome() {
    stroke { moveTo(3.6f, 10.8f); lineTo(12f, 3.6f); lineTo(20.4f, 10.8f); lineTo(18.7f, 10.8f); lineTo(18.7f, 20.3f); lineTo(5.3f, 20.3f); lineTo(5.3f, 10.8f); close() }
    stroke { moveTo(9.7f, 20.3f); lineTo(9.7f, 14.4f); lineTo(14.3f, 14.4f); lineTo(14.3f, 20.3f) }
}

private fun ImageVector.Builder.filledDiscover() {
    filled {
        moveTo(12f, 2.2f); lineTo(14.6f, 9.4f); lineTo(21.8f, 12f); lineTo(14.6f, 14.6f)
        lineTo(12f, 21.8f); lineTo(9.4f, 14.6f); lineTo(2.2f, 12f); lineTo(9.4f, 9.4f); close()
    }
    filled { diamond(12f, 12f, 3.3f) }
}

private fun ImageVector.Builder.outlinedDiscover() {
    stroke { moveTo(12f, 2.6f); lineTo(14.4f, 9.6f); lineTo(21.4f, 12f); lineTo(14.4f, 14.4f); lineTo(12f, 21.4f); lineTo(9.6f, 14.4f); lineTo(2.6f, 12f); lineTo(9.6f, 9.6f); close() }
    stroke { moveTo(12f, 8.5f); lineTo(15.5f, 12f); lineTo(12f, 15.5f); lineTo(8.5f, 12f); close() }
}

private fun ImageVector.Builder.filledLibrary() {
    filled { moveTo(3.5f, 4.2f); lineTo(7.3f, 4.2f); lineTo(7.3f, 20.2f); lineTo(3.5f, 20.2f); close() }
    filled { moveTo(8.9f, 3.2f); lineTo(12.7f, 3.2f); lineTo(12.7f, 20.2f); lineTo(8.9f, 20.2f); close() }
    filled { moveTo(14.6f, 5.4f); lineTo(17.7f, 4.8f); lineTo(21.5f, 19.8f); lineTo(18.4f, 20.4f); close() }
}

private fun ImageVector.Builder.outlinedLibrary() {
    stroke { moveTo(3.9f, 4.6f); lineTo(7f, 4.6f); lineTo(7f, 19.8f); lineTo(3.9f, 19.8f); close() }
    stroke { moveTo(9.2f, 3.7f); lineTo(12.3f, 3.7f); lineTo(12.3f, 19.8f); lineTo(9.2f, 19.8f); close() }
    stroke { moveTo(15f, 5.9f); lineTo(17.5f, 5.4f); lineTo(21.1f, 19.4f); lineTo(18.6f, 19.9f); close() }
}

private fun ImageVector.Builder.filledSources() {
    filled { diamond(12f, 4.3f, 4.3f) }
    filled { diamond(7.1f, 14.8f, 4.1f) }
    filled { diamond(16.9f, 14.8f, 4.1f) }
}

private fun ImageVector.Builder.outlinedSources() {
    stroke { diamond(12f, 4.3f, 3.8f) }
    stroke { diamond(7.1f, 14.8f, 3.6f) }
    stroke { diamond(16.9f, 14.8f, 3.6f) }
}

private fun ImageVector.Builder.filledSettings() {
    stroke { moveTo(4f, 6.6f); lineTo(20f, 6.6f); moveTo(4f, 12f); lineTo(20f, 12f); moveTo(4f, 17.4f); lineTo(20f, 17.4f) }
    filled { circleAt(9.2f, 6.6f, 2.3f); circleAt(15.2f, 12f, 2.3f); circleAt(8.2f, 17.4f, 2.3f) }
}

private fun ImageVector.Builder.outlinedSettings() {
    stroke { moveTo(4f, 6.6f); lineTo(20f, 6.6f); moveTo(4f, 12f); lineTo(20f, 12f); moveTo(4f, 17.4f); lineTo(20f, 17.4f) }
    stroke { circle(9.2f, 6.6f, 1.9f) }
    stroke { circle(15.2f, 12f, 1.9f) }
    stroke { circle(8.2f, 17.4f, 1.9f) }
}

private fun androidx.compose.ui.graphics.vector.PathBuilder.circle(cx: Float, cy: Float, r: Float) {
    moveTo(cx, cy - r)
    curveTo(cx + r * 0.5523f, cy - r, cx + r, cy - r * 0.5523f, cx + r, cy)
    curveTo(cx + r, cy + r * 0.5523f, cx + r * 0.5523f, cy + r, cx, cy + r)
    curveTo(cx - r * 0.5523f, cy + r, cx - r, cy + r * 0.5523f, cx - r, cy)
    curveTo(cx - r, cy - r * 0.5523f, cx - r * 0.5523f, cy - r, cx, cy - r)
    close()
}

private fun androidx.compose.ui.graphics.vector.PathBuilder.circleAt(cx: Float, cy: Float, r: Float) {
    moveTo(cx - r, cy)
    curveTo(cx - r, cy - r * 0.5523f, cx - r * 0.5523f, cy - r, cx, cy - r)
    curveTo(cx + r * 0.5523f, cy - r, cx + r, cy - r * 0.5523f, cx + r, cy)
    curveTo(cx + r, cy + r * 0.5523f, cx + r * 0.5523f, cy + r, cx, cy + r)
    curveTo(cx - r * 0.5523f, cy + r, cx - r, cy + r * 0.5523f, cx - r, cy)
    close()
}

private fun androidx.compose.ui.graphics.vector.PathBuilder.diamond(cx: Float, cy: Float, r: Float) {
    moveTo(cx, cy - r)
    lineTo(cx + r, cy)
    lineTo(cx, cy + r)
    lineTo(cx - r, cy)
    close()
}

private fun androidx.compose.ui.graphics.vector.PathBuilder.roundedTile(x: Float, y: Float, w: Float, h: Float, r: Float) {
    moveTo(x + r, y)
    lineTo(x + w - r, y)
    quadTo(x + w, y, x + w, y + r)
    lineTo(x + w, y + h - r)
    quadTo(x + w, y + h, x + w - r, y + h)
    lineTo(x + r, y + h)
    quadTo(x, y + h, x, y + h - r)
    lineTo(x, y + r)
    quadTo(x, y, x + r, y)
    close()
}
