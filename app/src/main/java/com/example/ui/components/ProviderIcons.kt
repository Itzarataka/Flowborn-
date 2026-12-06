package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.model.ApiProvider
import com.example.ui.theme.LocalFlowbornColors

/**
 * Original provider identifiers drawn on the same rounded tile so switching sources
 * never shifts layout. Each silhouette is Flowborn's own interpretation of the
 * provider's identity: a split peak for AniList, a folded ribbon for MAL, and a
 * fox-cut chevron for Kitsu.
 */
@Composable
fun ProviderLogoMark(
    provider: ApiProvider,
    size: Dp = 32.dp,
    modifier: Modifier = Modifier,
) {
    val colors = LocalFlowbornColors.current
    val brand = when (provider) {
        ApiProvider.ANILIST -> Color(0xFF19B5FF)
        ApiProvider.MAL -> Color(0xFF5B7CFF)
        ApiProvider.KITSU -> Color(0xFFFF5C47)
    }
    val glyphColor = when (provider) {
        ApiProvider.ANILIST -> Color(0xFF061016)
        ApiProvider.MAL -> Color(0xFFF7F9FF)
        ApiProvider.KITSU -> Color(0xFFFFF4F0)
    }
    val rim = if (colors.isLight) brand.copy(alpha = 0.22f) else brand.copy(alpha = 0.14f)

    Canvas(modifier = modifier.size(size)) {
        val s = this.size.minDimension
        drawRoundRect(
            color = rim,
            cornerRadius = CornerRadius(s * 0.26f),
        )
        drawRoundRect(
            color = brand,
            topLeft = Offset(s * 0.045f, s * 0.045f),
            size = androidx.compose.ui.geometry.Size(s * 0.91f, s * 0.91f),
            cornerRadius = CornerRadius(s * 0.23f),
        )
        when (provider) {
            ApiProvider.ANILIST -> drawPath(aniListGlyph(s), glyphColor)
            ApiProvider.MAL -> drawPath(malGlyph(s), glyphColor)
            ApiProvider.KITSU -> drawPath(kitsuGlyph(s), glyphColor)
        }
    }
}

private fun aniListGlyph(s: Float): Path = Path().apply {
    fillType = PathFillType.NonZero
    moveTo(s * 0.46f, s * 0.16f)
    lineTo(s * 0.57f, s * 0.16f)
    lineTo(s * 0.35f, s * 0.84f)
    lineTo(s * 0.19f, s * 0.84f)
    close()
    moveTo(s * 0.54f, s * 0.16f)
    lineTo(s * 0.65f, s * 0.16f)
    lineTo(s * 0.81f, s * 0.84f)
    lineTo(s * 0.65f, s * 0.84f)
    close()
    moveTo(s * 0.34f, s * 0.60f)
    lineTo(s * 0.66f, s * 0.60f)
    lineTo(s * 0.63f, s * 0.68f)
    lineTo(s * 0.37f, s * 0.68f)
    close()
}

private fun malGlyph(s: Float): Path = Path().apply {
    fillType = PathFillType.NonZero
    moveTo(s * 0.17f, s * 0.82f)
    lineTo(s * 0.17f, s * 0.20f)
    lineTo(s * 0.33f, s * 0.20f)
    lineTo(s * 0.50f, s * 0.45f)
    lineTo(s * 0.67f, s * 0.20f)
    lineTo(s * 0.83f, s * 0.20f)
    lineTo(s * 0.83f, s * 0.82f)
    lineTo(s * 0.68f, s * 0.82f)
    lineTo(s * 0.68f, s * 0.47f)
    lineTo(s * 0.50f, s * 0.72f)
    lineTo(s * 0.32f, s * 0.47f)
    lineTo(s * 0.32f, s * 0.82f)
    close()
}

private fun kitsuGlyph(s: Float): Path = Path().apply {
    fillType = PathFillType.NonZero
    moveTo(s * 0.26f, s * 0.16f)
    lineTo(s * 0.42f, s * 0.16f)
    lineTo(s * 0.42f, s * 0.43f)
    lineTo(s * 0.70f, s * 0.16f)
    lineTo(s * 0.87f, s * 0.33f)
    lineTo(s * 0.63f, s * 0.57f)
    lineTo(s * 0.87f, s * 0.82f)
    lineTo(s * 0.70f, s * 0.98f)
    lineTo(s * 0.42f, s * 0.72f)
    lineTo(s * 0.42f, s * 0.88f)
    lineTo(s * 0.26f, s * 0.88f)
    close()
}
