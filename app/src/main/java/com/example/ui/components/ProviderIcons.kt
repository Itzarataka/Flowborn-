package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.ApiProvider
import com.example.ui.theme.LocalFlowbornColors

private val AniListGlyph = Color(0xFFF7FBFF)
private val KitsuCream = Color(0xFFFFF1EA)
private val KitsuShade = Color(0xFFB93A28)

/**
 * Pixel-stable brand marks for each catalog provider. Each mark is drawn into a square
 * bounds so callers can use any size without layout shifts between providers.
 */
@Composable
fun ProviderLogoMark(
    provider: ApiProvider,
    size: Dp = 32.dp,
    modifier: Modifier = Modifier,
) {
    when (provider) {
        ApiProvider.ANILIST -> AniListMark(size = size, modifier = modifier)
        ApiProvider.MAL -> MalMark(size = size, modifier = modifier)
        ApiProvider.KITSU -> KitsuMark(size = size, modifier = modifier)
    }
}

@Composable
private fun AniListMark(size: Dp, modifier: Modifier) {
    val blue = ApiProvider.ANILIST.brandAccent()
    Canvas(modifier = modifier.size(size)) {
        val s = this.size.minDimension
        drawRoundRect(
            color = blue,
            cornerRadius = CornerRadius(s * 0.24f),
        )
        val glyph = Path().apply {
            moveTo(s * 0.50f, s * 0.15f)
            lineTo(s * 0.81f, s * 0.85f)
            lineTo(s * 0.66f, s * 0.85f)
            lineTo(s * 0.50f, s * 0.45f)
            lineTo(s * 0.34f, s * 0.85f)
            lineTo(s * 0.19f, s * 0.85f)
            close()
        }
        drawPath(path = glyph, color = AniListGlyph)
        drawRoundRect(
            color = AniListGlyph,
            topLeft = Offset(s * 0.335f, s * 0.615f),
            size = Size(s * 0.33f, s * 0.105f),
            cornerRadius = CornerRadius(s * 0.04f),
        )
    }
}

@Composable
private fun MalMark(size: Dp, modifier: Modifier) {
    val colors = LocalFlowbornColors.current
    val indigo = ApiProvider.MAL.brandAccent()
    val letterColor = if (colors.isLight) Color(0xFF182B63) else Color(0xFFEAF0FF)
    val fontScale = LocalDensity.current.fontScale.takeIf { it > 0f } ?: 1f
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(size * 0.05f),
        ) {
            Text(
                text = "MAL",
                color = letterColor,
                fontWeight = FontWeight.Black,
                fontSize = (size.value * 0.36f / fontScale).sp,
                letterSpacing = (-0.6).sp,
                maxLines = 1,
                softWrap = false,
            )
            Box(
                modifier = Modifier
                    .width(size * 0.82f)
                    .height(size * 0.09f)
                    .clip(RoundedCornerShape(50))
                    .background(indigo),
            )
        }
    }
}

@Composable
private fun KitsuMark(size: Dp, modifier: Modifier) {
    val coral = ApiProvider.KITSU.brandAccent()
    Canvas(modifier = modifier.size(size)) {
        val s = this.size.minDimension
        val head = Path().apply {
            moveTo(s * 0.50f, s * 0.95f)
            cubicTo(s * 0.43f, s * 0.87f, s * 0.29f, s * 0.72f, s * 0.17f, s * 0.52f)
            lineTo(s * 0.14f, s * 0.17f)
            lineTo(s * 0.34f, s * 0.33f)
            quadraticBezierTo(s * 0.50f, s * 0.26f, s * 0.66f, s * 0.33f)
            lineTo(s * 0.86f, s * 0.17f)
            lineTo(s * 0.83f, s * 0.52f)
            cubicTo(s * 0.71f, s * 0.72f, s * 0.57f, s * 0.87f, s * 0.50f, s * 0.95f)
            close()
        }
        drawPath(path = head, color = coral)

        val muzzle = Path().apply {
            moveTo(s * 0.50f, s * 0.86f)
            lineTo(s * 0.385f, s * 0.60f)
            quadraticBezierTo(s * 0.50f, s * 0.53f, s * 0.615f, s * 0.60f)
            close()
        }
        drawPath(path = muzzle, color = KitsuShade)

        drawCircle(color = KitsuCream, radius = s * 0.038f, center = Offset(s * 0.365f, s * 0.465f))
        drawCircle(color = KitsuCream, radius = s * 0.038f, center = Offset(s * 0.635f, s * 0.465f))

        val nose = Path().apply {
            moveTo(s * 0.50f, s * 0.755f)
            lineTo(s * 0.465f, s * 0.70f)
            lineTo(s * 0.535f, s * 0.70f)
            close()
        }
        drawPath(path = nose, color = KitsuShade)
    }
}
