package com.example.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.ApiProvider

/**
 * Authentic provider marks from the Simple Icons project, tinted with the
 * provider's Flowborn accent so switching sources never shifts layout.
 */
@Composable
fun ProviderLogoMark(
    provider: ApiProvider,
    size: Dp = 32.dp,
    modifier: Modifier = Modifier,
) {
    val drawable = when (provider) {
        ApiProvider.ANILIST -> R.drawable.ic_provider_anilist
        ApiProvider.MAL -> R.drawable.ic_provider_myanimelist
        ApiProvider.KITSU -> R.drawable.ic_provider_kitsu
    }
    Icon(
        painter = painterResource(drawable),
        contentDescription = "${provider.displayName} logo",
        tint = provider.brandAccent(),
        modifier = modifier.size(size),
    )
}
