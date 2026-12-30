package com.example.ui.components

import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.browser.customtabs.CustomTabsIntent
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
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.data.provider.ProviderUiToast
import com.example.domain.model.ApiProvider
import com.example.domain.model.CrossProviderMatchCandidate
import com.example.domain.model.CrossProviderResolution
import com.example.domain.model.ProviderAuthState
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
    authStateMap: Map<ApiProvider, ProviderAuthState> = emptyMap(),
    onSelectProvider: (ApiProvider) -> Unit,
    onRefreshHealth: () -> Unit,
    onConnectProvider: (ApiProvider) -> Unit = {},
    onDisconnectProvider: (ApiProvider) -> Unit = {},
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
                        authStateMap = authStateMap,
                        onSelectProvider = onSelectProvider,
                        onRefreshHealth = onRefreshHealth,
                        onConnectProvider = onConnectProvider,
                        onDisconnectProvider = onDisconnectProvider,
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
                    authStateMap = authStateMap,
                    onSelectProvider = onSelectProvider,
                    onRefreshHealth = onRefreshHealth,
                    onConnectProvider = onConnectProvider,
                    onDisconnectProvider = onDisconnectProvider,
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
    authStateMap: Map<ApiProvider, ProviderAuthState>,
    onSelectProvider: (ApiProvider) -> Unit,
    onRefreshHealth: () -> Unit,
    onConnectProvider: (ApiProvider) -> Unit,
    onDisconnectProvider: (ApiProvider) -> Unit,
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
                auth = authStateMap[provider],
                isSelected = isSelected,
                onClick = {
                    onDismiss()
                    onSelectProvider(provider)
                },
                onConnect = { onConnectProvider(provider) },
                onDisconnect = { onDisconnectProvider(provider) },
            )
        }

        Spacer(modifier = Modifier.height(4.dp))
    }
}

@Composable
private fun ProviderSelectionCard(
    provider: ApiProvider,
    health: ProviderHealthInfo?,
    auth: ProviderAuthState?,
    isSelected: Boolean,
    onClick: () -> Unit,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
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
    val connected = auth?.isAuthenticated == true
    val highlight by animateFloatAsState(
        targetValue = if (isSelected) 1f else 0f,
        animationSpec = tween(if (reducedMotion) 0 else 260, easing = FastOutSlowInEasing),
        label = "providerSelectedHighlight",
    )
    val containerColor by animateColorAsState(
        targetValue = when {
            isSelected -> brandColor.copy(alpha = 0.11f)
            isHovered || isFocused || isPressed -> colors.inkCard
            else -> colors.inkCard.copy(alpha = 0.55f)
        },
        animationSpec = tween(160),
        label = "providerCardContainer",
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isSelected -> brandColor.copy(alpha = 0.86f)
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
        border = BorderStroke(if (isSelected) 1.2.dp else 0.75.dp, borderColor),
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
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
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
                    Surface(
                        shape = CircleShape,
                        color = brandColor.copy(alpha = 0.16f),
                        modifier = Modifier.size(24.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = FlowbornIcons.Check,
                                contentDescription = "Active provider",
                                tint = brandColor,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (connected) Mint else colors.mistDim),
                )
                Text(
                    text = if (connected) {
                        "Connected as ${auth?.username?.takeIf { it.isNotBlank() } ?: provider.displayName}"
                    } else {
                        "Not connected · tap Connect to sign in"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (connected) colors.mist else colors.mistMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (connected) {
                    TextButton(
                        onClick = onDisconnect,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier.height(28.dp),
                    ) {
                        Text(
                            text = "Disconnect",
                            style = MaterialTheme.typography.labelSmall,
                            color = Coral,
                        )
                    }
                } else {
                    Button(
                        onClick = onConnect,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = brandColor,
                            contentColor = Color.White,
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier.height(28.dp),
                    ) {
                        Text(
                            text = "Connect",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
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
 * One-click OAuth dialog. Opens the provider's official authorization page in a Custom Tab.
 */
@Composable
fun AccountConnectDialog(
    accountName: String,
    accountId: String,
    accent: Color,
    logo: @Composable (Dp) -> Unit,
    unavailableReason: String?,
    buildAuthUrl: () -> String?,
    onLaunched: () -> Unit,
    onDismiss: () -> Unit,
    clientIdValue: String = "",
    onSaveClientId: ((String) -> Unit)? = null,
) {
    val colors = LocalFlowbornColors.current
    val context = LocalContext.current
    var launchError by remember(accountId) { mutableStateOf<String?>(null) }
    var clientIdDraft by remember(accountId) { mutableStateOf(clientIdValue) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = colors.inkRaised,
            border = BorderStroke(0.75.dp, accent.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .testTag("account_connect_dialog_$accountId"),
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
                        logo(36.dp)
                        Column {
                            Text(
                                text = "Connect $accountName",
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.mist,
                            )
                            Text(
                                text = "Official $accountName sign-in",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mistMuted,
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(FlowbornIcons.Close, contentDescription = "Close", tint = colors.mistMuted)
                    }
                }

                if (unavailableReason != null) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.coral.copy(alpha = 0.12f),
                        border = BorderStroke(0.75.dp, colors.coral.copy(alpha = 0.35f)),
                    ) {
                        Text(
                            text = unavailableReason,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.mist,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                } else {
                    Text(
                        text = "You'll be taken to $accountName to sign in and approve access. Your password and tokens never enter Flowborn.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mistMuted,
                    )
                }

                if (onSaveClientId != null) {
                    OutlinedTextField(
                        value = clientIdDraft,
                        onValueChange = { clientIdDraft = it },
                        label = { Text("$accountName public Client ID") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("account_client_id_field_$accountId"),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(
                            onClick = {
                                onSaveClientId(clientIdDraft.trim())
                                launchError = null
                            },
                            modifier = Modifier.testTag("account_save_client_id_$accountId"),
                        ) {
                            Text("Save Client ID", color = accent)
                        }
                        Text(
                            text = "Public app identifier from the provider's developer console. Redirect URI: flowborn://oauth/callback",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.mistMuted,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                launchError?.let {
                    Text(it, style = MaterialTheme.typography.labelSmall, color = colors.coral)
                }

                Button(
                    onClick = {
                        val url = buildAuthUrl()
                        if (url.isNullOrBlank()) {
                            launchError = "$accountName sign-in is unavailable right now."
                        } else {
                            launchError = null
                            if (openOAuthPage(context, url)) {
                                onLaunched()
                            } else {
                                launchError = "No browser is available to open $accountName."
                            }
                        }
                    },
                    enabled = unavailableReason == null,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("account_open_oauth_button"),
                ) {
                    Icon(FlowbornIcons.Link, null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Continue with $accountName", fontWeight = FontWeight.Bold)
                }
                if (unavailableReason == null) {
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

private fun openOAuthPage(context: Context, url: String): Boolean {
    val uri = Uri.parse(url)
    return runCatching {
        CustomTabsIntent.Builder()
            .setShowTitle(true)
            .setUrlBarHidingEnabled(true)
            .build()
            .launchUrl(context, uri)
        true
    }.recoverCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    }.getOrDefault(false)
}

@Composable
fun KitsuConnectDialog(
    accent: Color,
    logo: @Composable (Dp) -> Unit,
    isSigningIn: Boolean,
    onSignIn: (String, String, (Boolean) -> Unit) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalFlowbornColors.current
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = { if (!isSigningIn) onDismiss() }) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = colors.inkRaised,
            border = BorderStroke(0.75.dp, accent.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .testTag("account_connect_dialog_KITSU"),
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
                        logo(36.dp)
                        Column {
                            Text(
                                text = "Connect Kitsu",
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.mist,
                            )
                            Text(
                                text = "Official Kitsu OAuth sign-in",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mistMuted,
                            )
                        }
                    }
                    IconButton(onClick = onDismiss, enabled = !isSigningIn) {
                        Icon(FlowbornIcons.Close, contentDescription = "Close", tint = colors.mistMuted)
                    }
                }

                Text(
                    text = "Sign in with your Kitsu email/username and password. The password is sent only to Kitsu to obtain an encrypted session token stored on this device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mistMuted,
                )

                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it; error = null },
                    label = { Text("Kitsu email or username") },
                    singleLine = true,
                    enabled = !isSigningIn,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("kitsu_username_field"),
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it; error = null },
                    label = { Text("Kitsu password") },
                    singleLine = true,
                    enabled = !isSigningIn,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("kitsu_password_field"),
                )

                error?.let {
                    Text(it, style = MaterialTheme.typography.labelSmall, color = Coral)
                }

                Button(
                    onClick = {
                        when {
                            username.isBlank() -> error = "Enter your Kitsu email or username"
                            password.isBlank() -> error = "Enter your Kitsu password"
                            else -> {
                                error = null
                                onSignIn(username.trim(), password) { ok ->
                                    if (!ok) error = "Kitsu sign-in failed. Check your credentials and try again."
                                }
                            }
                        }
                    },
                    enabled = !isSigningIn && username.isNotBlank() && password.isNotBlank(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("account_open_oauth_button"),
                ) {
                    if (isSigningIn) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(if (isSigningIn) "Signing in…" else "Continue with Kitsu", fontWeight = FontWeight.Bold)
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
                    .widthIn(min = 250.dp, max = 330.dp),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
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
