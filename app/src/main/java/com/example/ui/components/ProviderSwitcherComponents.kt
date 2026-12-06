package com.example.ui.components

import android.animation.ValueAnimator
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.data.provider.ProviderUiToast
import com.example.domain.model.ApiProvider
import com.example.domain.model.CrossProviderMatchCandidate
import com.example.domain.model.CrossProviderResolution
import com.example.domain.model.ProviderConnectionStatus
import com.example.domain.model.ProviderHealthInfo
import com.example.domain.model.ProviderSwitchPhase
import com.example.ui.theme.Amber
import com.example.ui.theme.Coral
import com.example.ui.theme.LocalFlowbornColors
import com.example.ui.theme.Mint
import kotlinx.coroutines.delay

@Composable
fun rememberReducedMotionEnabled(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        val scale = runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        }.getOrDefault(1f)
        val animatorsOff = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !ValueAnimator.areAnimatorsEnabled()
        animatorsOff || scale == 0f
    }
}

fun ApiProvider.brandAccent(): Color = when (this) {
    ApiProvider.ANILIST -> Color(0xFF19B5FF)
    ApiProvider.MAL -> Color(0xFF5B7CFF)
    ApiProvider.KITSU -> Color(0xFFFF5C47)
}

fun ProviderConnectionStatus.statusColor(): Color = when (this) {
    ProviderConnectionStatus.ONLINE -> Mint
    ProviderConnectionStatus.SLOW -> Amber
    ProviderConnectionStatus.OFFLINE -> Coral
}

@Composable
fun ProviderSwitcherToolbarButton(
    activeProvider: ApiProvider,
    health: ProviderHealthInfo?,
    badgeCount: Int? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalFlowbornColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isHovered by interactionSource.collectIsHoveredAsState()
    val isFocused by interactionSource.collectIsFocusedAsState()
    val reducedMotion = rememberReducedMotionEnabled()
    val shape = RoundedCornerShape(14.dp)

    val pressScale by animateFloatAsState(
        targetValue = if (isPressed && !reducedMotion) 0.93f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 520f),
        label = "providerBtnPress",
    )

    val brand = activeProvider.brandAccent()
    val statusColor = (health?.status ?: ProviderConnectionStatus.ONLINE).statusColor()
    val containerColor by animateColorAsState(
        targetValue = when {
            isPressed -> colors.inkCard
            isHovered || isFocused -> colors.inkRaised.copy(alpha = 0.95f)
            else -> colors.inkRaised.copy(alpha = 0.45f)
        },
        animationSpec = tween(160),
        label = "providerSwitcherContainer",
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isFocused -> brand.copy(alpha = 0.60f)
            isHovered -> brand.copy(alpha = 0.35f)
            else -> colors.mist.copy(alpha = 0.08f)
        },
        animationSpec = tween(160),
        label = "providerSwitcherBorder",
    )

    Box(
        modifier = modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(shape)
            .background(containerColor)
            .border(1.dp, borderColor, shape)
            .hoverable(interactionSource = interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClickLabel = "Switch metadata provider, currently ${activeProvider.displayName}",
                onClick = onClick,
            )
            .testTag("provider_switcher_button"),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = activeProvider,
            transitionSpec = {
                if (reducedMotion) {
                    fadeIn(tween(80)) togetherWith fadeOut(tween(80))
                } else {
                    (fadeIn(tween(220)) + scaleIn(initialScale = 0.72f)) togetherWith
                        (fadeOut(tween(140)) + scaleOut(targetScale = 1.14f))
                }
            },
            label = "providerLogoMorph",
        ) { prov ->
            ProviderLogoMark(provider = prov, size = 28.dp)
        }

        if (badgeCount != null && badgeCount > 0) {
            Surface(
                shape = CircleShape,
                color = Coral,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(3.dp),
            ) {
                Text(
                    text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                    ),
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .align(Alignment.BottomEnd)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(colors.ink)
                    .padding(1.5.dp)
                    .clip(CircleShape)
                    .background(statusColor),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProviderSwitcherPanel(
    visible: Boolean,
    activeProvider: ApiProvider,
    healthMap: Map<ApiProvider, ProviderHealthInfo>,
    onSelectProvider: (ApiProvider) -> Unit,
    onRefreshHealth: () -> Unit,
    onDismiss: () -> Unit,
) {
    if (!visible) return
    val colors = LocalFlowbornColors.current

    BoxWithConstraints {
        val useFloatingDialog = maxWidth >= 720.dp
        if (useFloatingDialog) {
            Dialog(onDismissRequest = onDismiss) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = colors.inkRaised,
                    border = BorderStroke(0.75.dp, colors.mist.copy(alpha = 0.1f)),
                    tonalElevation = 12.dp,
                    modifier = Modifier
                        .widthIn(min = 360.dp, max = 500.dp)
                        .testTag("provider_switcher_panel"),
                ) {
                    ProviderPanelBody(
                        activeProvider = activeProvider,
                        healthMap = healthMap,
                        onSelectProvider = onSelectProvider,
                        onRefreshHealth = onRefreshHealth,
                        onDismiss = onDismiss,
                    )
                }
            }
        } else {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = onDismiss,
                sheetState = sheetState,
                containerColor = colors.inkRaised,
                contentColor = colors.mist,
                modifier = Modifier.testTag("provider_switcher_panel"),
            ) {
                ProviderPanelBody(
                    activeProvider = activeProvider,
                    healthMap = healthMap,
                    onSelectProvider = onSelectProvider,
                    onRefreshHealth = onRefreshHealth,
                    onDismiss = onDismiss,
                    modifier = Modifier.navigationBarsPadding(),
                )
            }
        }
    }
}

@Composable
private fun ProviderPanelBody(
    activeProvider: ApiProvider,
    healthMap: Map<ApiProvider, ProviderHealthInfo>,
    onSelectProvider: (ApiProvider) -> Unit,
    onRefreshHealth: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalFlowbornColors.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Catalog Source",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.mist,
                )
                Text(
                    text = "Switch AniList, MAL, or Kitsu live without losing progress",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mistMuted,
                )
            }
            IconButton(onClick = onRefreshHealth) {
                Icon(
                    imageVector = FlowbornIcons.Refresh,
                    contentDescription = "Test provider health",
                    tint = colors.accent,
                )
            }
        }

        ApiProvider.entries.forEach { provider ->
            val isSelected = provider == activeProvider
            val health = healthMap[provider]
            ProviderSelectionCard(
                provider = provider,
                health = health,
                isSelected = isSelected,
                onClick = {
                    onDismiss()
                    onSelectProvider(provider)
                },
            )
        }

        Spacer(modifier = Modifier.height(4.dp))
    }
}

@Composable
private fun ProviderSelectionCard(
    provider: ApiProvider,
    health: ProviderHealthInfo?,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalFlowbornColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isHovered by interactionSource.collectIsHoveredAsState()
    val isFocused by interactionSource.collectIsFocusedAsState()
    val reducedMotion = rememberReducedMotionEnabled()
    val shape = RoundedCornerShape(14.dp)

    val scale by animateFloatAsState(
        targetValue = if (isPressed && !reducedMotion) 0.985f else 1f,
        animationSpec = spring(dampingRatio = 0.75f, stiffness = 560f),
        label = "cardPress",
    )

    val brandColor = provider.brandAccent()
    val status = health?.status ?: ProviderConnectionStatus.ONLINE
    val containerColor by animateColorAsState(
        targetValue = when {
            isSelected -> brandColor.copy(alpha = 0.07f)
            isHovered || isFocused || isPressed -> colors.inkCard
            else -> colors.inkCard.copy(alpha = 0.55f)
        },
        animationSpec = tween(160),
        label = "providerCardContainer",
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isSelected -> brandColor.copy(alpha = 0.70f)
            isFocused -> colors.mist.copy(alpha = 0.22f)
            isHovered -> colors.mist.copy(alpha = 0.16f)
            else -> colors.mist.copy(alpha = 0.08f)
        },
        animationSpec = tween(160),
        label = "providerCardBorder",
    )

    Surface(
        shape = shape,
        color = containerColor,
        border = BorderStroke(if (isSelected) 1.dp else 0.75.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .hoverable(interactionSource = interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClickLabel = "Use ${provider.displayName} as catalog source",
                onClick = onClick,
            )
            .testTag("provider_option_${provider.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ProviderLogoMark(provider = provider, size = 36.dp)

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = provider.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.mist,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    ProviderStatusBadge(status = status, latencyMs = health?.latencyMs)
                }
                Text(
                    text = provider.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mistMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (isSelected) {
                Icon(
                    imageVector = FlowbornIcons.Check,
                    contentDescription = "Active provider",
                    tint = brandColor,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun ProviderStatusBadge(
    status: ProviderConnectionStatus,
    latencyMs: Long?,
) {
    val statusColor = status.statusColor()
    Surface(
        shape = RoundedCornerShape(5.dp),
        color = statusColor.copy(alpha = 0.12f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(statusColor),
            )
            Text(
                text = buildString {
                    append(status.label)
                    latencyMs?.let { append(" ${it}ms") }
                },
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = statusColor,
                maxLines = 1,
            )
        }
    }
}

/**
 * Unified Account Connection Dialog supporting AniList, MyAnimeList, and Kitsu.
 */
@Composable
fun ConnectTrackerDialog(
    provider: ApiProvider,
    initialClientId: String,
    isOAuthConfigured: Boolean,
    builtInOAuthUrl: (String?) -> String?,
    isBusy: Boolean,
    onSaveClientId: (String) -> Unit,
    onConnectKitsuCredentials: (String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalFlowbornColors.current
    val context = LocalContext.current
    val accent = provider.brandAccent()
    val requiresClientId = !isOAuthConfigured

    var kitsuUser by remember { mutableStateOf("") }
    var kitsuPass by remember { mutableStateOf("") }
    var oauthClientId by remember(provider, initialClientId) { mutableStateOf(initialClientId) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = colors.inkRaised,
            border = BorderStroke(0.75.dp, accent.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .testTag("connect_tracker_dialog_${provider.id}"),
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ProviderLogoMark(provider = provider, size = 36.dp)
                        Column {
                            Text(
                                text = "Connect ${provider.displayName}",
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.mist,
                            )
                            Text(
                                text = "Two-way reading list & chapter progress sync",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mistMuted,
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(FlowbornIcons.Close, contentDescription = "Close", tint = colors.mistMuted)
                    }
                }

                if (provider == ApiProvider.KITSU) {
                    OutlinedTextField(
                        value = kitsuUser,
                        onValueChange = { kitsuUser = it },
                        label = { Text("Kitsu Email or Username") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = accent,
                            focusedLabelColor = accent,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("kitsu_username_input"),
                    )
                    OutlinedTextField(
                        value = kitsuPass,
                        onValueChange = { kitsuPass = it },
                        label = { Text("Password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = accent,
                            focusedLabelColor = accent,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("kitsu_password_input"),
                    )
                    Button(
                        onClick = { onConnectKitsuCredentials(kitsuUser, kitsuPass) },
                        enabled = !isBusy && kitsuUser.isNotBlank() && kitsuPass.isNotBlank(),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("kitsu_submit_button"),
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text("Sign in to Kitsu", fontWeight = FontWeight.Bold)
                    }
                } else {
                    val authUrl = remember(provider, oauthClientId, isOAuthConfigured) {
                        builtInOAuthUrl(oauthClientId.ifBlank { null })
                    }
                    Text(
                        text = "Sign in securely with ${provider.displayName} to sync your reading list and chapter progress.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mistMuted,
                    )
                    if (requiresClientId) {
                        OutlinedTextField(
                            value = oauthClientId,
                            onValueChange = { oauthClientId = it },
                            label = { Text("${provider.displayName} OAuth Client ID") },
                            supportingText = {
                                Text("Public app ID, not a secret. Redirect URI: flowborn://oauth/callback")
                            },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = accent,
                                focusedLabelColor = accent,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("tracker_client_id_input"),
                        )
                        Text(
                            text = "Create an app in the ${provider.displayName} developer console, then add this client ID. It stays on this device.",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.mistMuted,
                        )
                    }
                    Button(
                        onClick = {
                            val trimmed = oauthClientId.trim()
                            if (trimmed.isNotBlank()) onSaveClientId(trimmed)
                            runCatching {
                                require(!authUrl.isNullOrBlank()) { "Enter a client ID to continue" }
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(authUrl)))
                            }
                        },
                        enabled = !isBusy && !authUrl.isNullOrBlank(),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("tracker_open_oauth_button"),
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                        } else {
                            Icon(FlowbornIcons.Link, null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text("Continue with ${provider.displayName}", fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = "You'll return to Flowborn automatically after authorizing.",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.mistMuted,
                    )
                }
            }
        }
    }
}

@Composable
fun ProviderSwitchOverlay(
    phase: ProviderSwitchPhase,
    modifier: Modifier = Modifier,
) {
    val connecting = phase as? ProviderSwitchPhase.Connecting
    val reducedMotion = rememberReducedMotionEnabled()

    AnimatedVisibility(
        visible = connecting != null,
        enter = if (reducedMotion) fadeIn(tween(80)) else fadeIn(tween(220)) + scaleIn(
            initialScale = 0.94f,
            animationSpec = tween(240, easing = FastOutSlowInEasing),
        ),
        exit = if (reducedMotion) fadeOut(tween(80)) else fadeOut(tween(200)) + scaleOut(
            targetScale = 0.95f,
            animationSpec = tween(200),
        ),
        modifier = modifier,
    ) {
        if (connecting == null) return@AnimatedVisibility
        val colors = LocalFlowbornColors.current
        val targetColor = connecting.toProvider.brandAccent()

        val oldScale = remember(connecting.toProvider) { Animatable(1f) }
        val newSlideX = remember(connecting.toProvider) { Animatable(if (reducedMotion) 0f else 52f) }
        val newScale = remember(connecting.toProvider) { Animatable(if (reducedMotion) 1f else 0.72f) }

        LaunchedEffect(connecting.toProvider, reducedMotion) {
            if (!reducedMotion) {
                oldScale.animateTo(0.60f, tween(180, easing = FastOutSlowInEasing))
                newSlideX.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = 360f))
                newScale.animateTo(1f, spring(dampingRatio = 0.68f, stiffness = 360f))
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.ink.copy(alpha = 0.88f))
                .testTag("provider_switch_overlay"),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = colors.inkRaised,
                border = BorderStroke(1.dp, targetColor.copy(alpha = 0.45f)),
                tonalElevation = 16.dp,
                modifier = Modifier
                    .padding(24.dp)
                    .widthIn(min = 270.dp, max = 360.dp),
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Box(
                        modifier = Modifier.size(80.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (!reducedMotion && oldScale.value > 0.72f) {
                            ProviderLogoMark(
                                provider = connecting.fromProvider,
                                size = 44.dp,
                                modifier = Modifier.graphicsLayer {
                                    scaleX = oldScale.value
                                    scaleY = oldScale.value
                                    alpha = ((oldScale.value - 0.60f) / 0.40f).coerceIn(0f, 1f)
                                },
                            )
                        }
                        ProviderLogoMark(
                            provider = connecting.toProvider,
                            size = 60.dp,
                            modifier = Modifier.graphicsLayer {
                                translationX = newSlideX.value
                                scaleX = newScale.value
                                scaleY = newScale.value
                            },
                        )
                    }

                    Text(
                        text = "Connecting to ${connecting.toProvider.displayName}",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.mist,
                        fontWeight = FontWeight.SemiBold,
                    )

                    Text(
                        text = if (connecting.isAutoFallback) {
                            "Failing over cleanly while preserving your reading progress…"
                        } else {
                            "Syncing catalog metadata & preserving your library…"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mistMuted,
                    )

                    LinearProgressIndicator(
                        color = targetColor,
                        trackColor = colors.inkCard,
                        strokeCap = StrokeCap.Round,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(CircleShape),
                    )
                }
            }
        }
    }
}

@Composable
fun ProviderToastBanner(
    toast: ProviderUiToast?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(toast?.id) {
        if (toast != null) {
            delay(3200)
            onDismiss()
        }
    }

    AnimatedVisibility(
        visible = toast != null,
        enter = slideInVertically { -it } + fadeIn(tween(200)),
        exit = slideOutVertically { -it } + fadeOut(tween(180)),
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        if (toast == null) return@AnimatedVisibility
        val colors = LocalFlowbornColors.current
        val tint = if (toast.isError) Coral else Mint
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = colors.inkRaised.copy(alpha = 0.96f),
            border = BorderStroke(0.75.dp, tint.copy(alpha = 0.45f)),
            tonalElevation = 10.dp,
            modifier = Modifier
                .widthIn(max = 520.dp)
                .testTag("provider_toast_banner"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = if (toast.isError) FlowbornIcons.Alert else FlowbornIcons.CheckBadge,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = toast.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.mist,
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(28.dp),
                ) {
                    Icon(
                        imageVector = FlowbornIcons.Close,
                        contentDescription = "Dismiss notification",
                        tint = colors.mistMuted,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun CrossProviderMatchDialog(
    confirmation: CrossProviderResolution.NeedsConfirmation?,
    onSelectCandidate: (CrossProviderMatchCandidate) -> Unit,
    onDismiss: () -> Unit,
) {
    if (confirmation == null) return
    val colors = LocalFlowbornColors.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.inkRaised,
        titleContentColor = colors.mist,
        textContentColor = colors.mistMuted,
        title = { Text("Confirm ${confirmation.targetProvider.displayName} Match") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Multiple possible matches found for \"${confirmation.sourceMedia.displayTitle}\". Choose the correct entry:",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mistMuted,
                )
                confirmation.candidates.forEach { candidate ->
                    val pct = (candidate.confidence * 100).toInt()
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.inkCard,
                        border = BorderStroke(0.75.dp, colors.mist.copy(alpha = 0.08f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectCandidate(candidate) },
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            AsyncImage(
                                model = candidate.media.bestCover,
                                contentDescription = candidate.media.displayTitle,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(width = 44.dp, height = 62.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(colors.ink),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = candidate.media.displayTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.mist,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${pct}% match • ${candidate.reason}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.accent,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = colors.mistMuted)
            }
        },
    )
}
