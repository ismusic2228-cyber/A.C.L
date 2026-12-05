package com.flowshortcuts.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.flowshortcuts.app.ui.ShortcutIcons
import com.flowshortcuts.app.ui.UiStrings
import com.flowshortcuts.app.ui.theme.LiquidGlassCard
import com.flowshortcuts.app.ui.theme.LiquidGlassPillSurface
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

private enum class OnboardingSlideKind {
    WELCOME,
    WORKFLOW_BLOCKS,
    SMART_AUTOMATIONS,
    BACKGROUND_VPN,
    NFC_AND_QUICK_ACCESS,
    GALLERY_AND_START
}

private data class OnboardingFeaturePoint(
    val icon: ImageVector,
    val text: String
)

private data class OnboardingSlide(
    val kind: OnboardingSlideKind,
    val badge: String,
    val title: String,
    val subtitle: String,
    val primaryColor: Color,
    val secondaryColor: Color,
    val highlights: List<OnboardingFeaturePoint>,
    val tags: List<String>
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    strings: UiStrings,
    onFinish: () -> Unit,
    onFinishAndOpenPermissions: () -> Unit
) {
    val isRu = strings.isRu
    val dark = isSystemInDarkTheme()
    val slides = buildOnboardingSlides(isRu)
    val pagerState = rememberPagerState(pageCount = { slides.size })
    val scope = rememberCoroutineScope()
    val currentSlide = slides[pagerState.currentPage]

    BackHandler {
        if (pagerState.currentPage > 0) {
            scope.launch {
                pagerState.animateScrollToPage(
                    pagerState.currentPage - 1,
                    animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
                )
            }
        } else {
            onFinish()
        }
    }

    val animatedPrimary by animateColorAsState(
        targetValue = currentSlide.primaryColor,
        animationSpec = tween(550, easing = FastOutSlowInEasing),
        label = "primaryAura"
    )
    val animatedSecondary by animateColorAsState(
        targetValue = currentSlide.secondaryColor,
        animationSpec = tween(550, easing = FastOutSlowInEasing),
        label = "secondaryAura"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "onboardingAmbient")
    val orbShift by infiniteTransition.animateFloat(
        initialValue = -14f,
        targetValue = 14f,
        animationSpec = infiniteRepeatable(
            animation = tween(4200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orbShift"
    )

    val density = LocalDensity.current.density

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                if (dark) Color(0xFF060A14).copy(alpha = 0.88f)
                else Color(0xFFF0F5FF).copy(alpha = 0.86f)
            )
    ) {
        // Animated Liquid Glass color-morphing orbs reacting to current slide
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .size(320.dp)
                    .align(Alignment.TopStart)
                    .offset(x = (-70 + orbShift).dp, y = (-30 - orbShift * 0.5f).dp)
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                animatedPrimary.copy(alpha = if (dark) 0.34f else 0.42f),
                                animatedPrimary.copy(alpha = 0f)
                            )
                        ),
                        shape = CircleShape
                    )
            )
            Box(
                modifier = Modifier
                    .size(300.dp)
                    .align(Alignment.BottomEnd)
                    .offset(x = (60 - orbShift).dp, y = (40 + orbShift * 0.6f).dp)
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                animatedSecondary.copy(alpha = if (dark) 0.30f else 0.38f),
                                animatedSecondary.copy(alpha = 0f)
                            )
                        ),
                        shape = CircleShape
                    )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar with animated step counter & Skip button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LiquidGlassPillSurface(shape = RoundedCornerShape(20.dp)) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = ShortcutIcons.comLabIcon,
                            contentDescription = null,
                            tint = animatedPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        AnimatedContent(
                            targetState = "${pagerState.currentPage + 1} / ${slides.size}",
                            transitionSpec = {
                                (fadeIn(tween(220)) + slideInVertically { it / 2 })
                                    .togetherWith(fadeOut(tween(180)) + slideOutVertically { -it / 2 })
                            },
                            label = "pageCounter"
                        ) { counterText ->
                            Text(
                                text = counterText,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                if (pagerState.currentPage < slides.lastIndex) {
                    LiquidGlassPillSurface(
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { onFinish() }
                    ) {
                        Text(
                            text = if (isRu) "Пропустить" else "Skip",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            // Smooth 3D parallax Liquid Glass Pager
            HorizontalPager(
                state = pagerState,
                contentPadding = PaddingValues(horizontal = 4.dp),
                pageSpacing = 12.dp,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 10.dp)
            ) { page ->
                val slide = slides[page]
                val signedOffset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                val absOffset = signedOffset.absoluteValue.coerceIn(0f, 1f)
                val scale = lerp(1f, 0.90f, absOffset)
                val cardAlpha = lerp(1f, 0.45f, absOffset)

                LiquidGlassCard(
                    shape = RoundedCornerShape(30.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            alpha = cardAlpha
                            rotationY = (signedOffset * -10f).coerceIn(-12f, 12f)
                            cameraDistance = 16f * density
                        }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        OnboardingHeroGraphic(
                            slide = slide,
                            pageOffset = absOffset,
                            isRu = isRu
                        )

                        Surface(
                            color = slide.primaryColor.copy(alpha = if (dark) 0.22f else 0.14f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, slide.primaryColor.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = slide.badge,
                                color = slide.primaryColor,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }

                        Text(
                            text = slide.title,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )

                        Text(
                            text = slide.subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            slide.highlights.forEach { point ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(
                                            if (dark) Color.White.copy(alpha = 0.06f)
                                            else Color.White.copy(alpha = 0.62f)
                                        )
                                        .border(
                                            BorderStroke(
                                                1.dp,
                                                Color.White.copy(alpha = if (dark) 0.12f else 0.78f)
                                            ),
                                            RoundedCornerShape(16.dp)
                                        )
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        color = slide.primaryColor.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = point.icon,
                                                contentDescription = null,
                                                tint = slide.primaryColor,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = point.text,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            slide.tags.forEach { tag ->
                                Surface(
                                    color = slide.secondaryColor.copy(alpha = if (dark) 0.18f else 0.12f),
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = tag,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = slide.secondaryColor,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Bottom indicator + smooth navigation controls
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Elastic animated page indicator pills
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    slides.forEachIndexed { idx, slide ->
                        val selected = idx == pagerState.currentPage
                        val pillWidth by animateDpAsState(
                            targetValue = if (selected) 28.dp else 8.dp,
                            animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
                            label = "dotWidth"
                        )
                        val dotColor by animateColorAsState(
                            targetValue = if (selected) animatedPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.30f),
                            animationSpec = tween(250),
                            label = "dotColor"
                        )
                        Box(
                            modifier = Modifier
                                .height(8.dp)
                                .width(pillWidth)
                                .clip(CircleShape)
                                .background(dotColor)
                                .clickable {
                                    scope.launch {
                                        pagerState.animateScrollToPage(
                                            idx,
                                            animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
                                        )
                                    }
                                }
                        )
                    }
                }

                val isLast = pagerState.currentPage == slides.lastIndex
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (pagerState.currentPage > 0) {
                        LiquidGlassPillSurface(
                            shape = CircleShape,
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .clickable {
                                    scope.launch {
                                        pagerState.animateScrollToPage(
                                            pagerState.currentPage - 1,
                                            animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
                                        )
                                    }
                                }
                        ) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = if (isRu) "Назад" else "Back",
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }

                    if (isLast) {
                        LiquidGlassPillSurface(
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .clickable { onFinishAndOpenPermissions() }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 12.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Security,
                                    contentDescription = null,
                                    tint = animatedPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (isRu) "Разрешения" else "Permissions",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    LiquidGlassPillSurface(
                        shape = RoundedCornerShape(24.dp),
                        tintColor = animatedPrimary,
                        modifier = Modifier
                            .weight(1.25f)
                            .height(52.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .clickable {
                                if (isLast) {
                                    onFinish()
                                } else {
                                    scope.launch {
                                        pagerState.animateScrollToPage(
                                            pagerState.currentPage + 1,
                                            animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
                                        )
                                    }
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AnimatedContent(
                                targetState = isLast,
                                transitionSpec = { fadeIn(tween(200)).togetherWith(fadeOut(tween(150))) },
                                label = "nextButtonLabel"
                            ) { last ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = if (last) {
                                            if (isRu) "Начать работу" else "Get Started"
                                        } else {
                                            if (isRu) "Далее" else "Next"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    Icon(
                                        imageVector = if (last) Icons.Rounded.CheckCircle else Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingHeroGraphic(
    slide: OnboardingSlide,
    pageOffset: Float,
    isRu: Boolean
) {
    val infinite = rememberInfiniteTransition(label = "heroAnim_${slide.kind}")
    val floatY by infinite.animateFloat(
        initialValue = -6f,
        targetValue = 6f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "floatY"
    )
    val pulse1 by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse1"
    )
    val pulse2 by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, delayMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse2"
    )

    val centerIcon: ImageVector = when (slide.kind) {
        OnboardingSlideKind.WELCOME -> ShortcutIcons.comLabIcon
        OnboardingSlideKind.WORKFLOW_BLOCKS -> Icons.Rounded.Bolt
        OnboardingSlideKind.SMART_AUTOMATIONS -> Icons.Rounded.Schedule
        OnboardingSlideKind.BACKGROUND_VPN -> Icons.Rounded.VpnKey
        OnboardingSlideKind.NFC_AND_QUICK_ACCESS -> Icons.Rounded.Nfc
        OnboardingSlideKind.GALLERY_AND_START -> Icons.Rounded.AutoAwesome
    }

    val parallaxOffset = lerp(0f, -26f, pageOffset)

    Box(
        modifier = Modifier
            .size(152.dp)
            .graphicsLayer { translationX = parallaxOffset },
        contentAlignment = Alignment.Center
    ) {
        // Two staggered pulsing energy waves
        listOf(pulse1, pulse2).forEach { progress ->
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .scale(1f + progress * 0.65f)
                    .alpha((1f - progress) * 0.45f)
                    .border(2.dp, slide.primaryColor, CircleShape)
            )
        }

        // Main Liquid Glass hero emblem
        LiquidGlassPillSurface(
            shape = CircleShape,
            tintColor = slide.primaryColor,
            modifier = Modifier
                .size(92.dp)
                .graphicsLayer { translationY = floatY }
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = centerIcon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(46.dp)
                )
            }
        }

        // Orbiting contextual badges specific to each slide
        when (slide.kind) {
            OnboardingSlideKind.WELCOME -> {
                FloatingMiniBadge(
                    icon = Icons.Rounded.PlayArrow,
                    color = slide.secondaryColor,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = (-6).dp, y = (12 - floatY * 0.5f).dp)
                )
                FloatingMiniBadge(
                    icon = Icons.Rounded.Tune,
                    color = Color(0xFF10B981),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .offset(x = 8.dp, y = (-10 + floatY * 0.5f).dp)
                )
            }
            OnboardingSlideKind.WORKFLOW_BLOCKS -> {
                FloatingPillBadge(
                    text = if (isRu) "Если → То" else "If → Then",
                    color = slide.secondaryColor,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(y = (8 - floatY * 0.4f).dp)
                )
                FloatingPillBadge(
                    text = if (isRu) "Буфер / Заряд" else "Clipboard / Bat",
                    color = Color(0xFF0EA5E9),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .offset(y = (-6 + floatY * 0.4f).dp)
                )
            }
            OnboardingSlideKind.SMART_AUTOMATIONS -> {
                FloatingPillBadge(
                    text = if (isRu) "Авто-откат" else "Auto-revert",
                    color = slide.secondaryColor,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(y = (10 - floatY * 0.5f).dp)
                )
                FloatingPillBadge(
                    text = if (isRu) "Исключения" else "Exceptions",
                    color = Color(0xFFEF4444),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(y = (-8 + floatY * 0.5f).dp)
                )
            }
            OnboardingSlideKind.BACKGROUND_VPN -> {
                FloatingMiniBadge(
                    icon = Icons.Rounded.Shield,
                    color = slide.secondaryColor,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = (-4).dp, y = (12 - floatY * 0.6f).dp)
                )
                FloatingPillBadge(
                    text = if (isRu) "Фон • tun0" else "Silent • tun0",
                    color = Color(0xFF0284C7),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .offset(y = (-4 + floatY * 0.4f).dp)
                )
            }
            OnboardingSlideKind.NFC_AND_QUICK_ACCESS -> {
                FloatingMiniBadge(
                    icon = Icons.Rounded.Widgets,
                    color = Color(0xFF6366F1),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(x = 6.dp, y = (12 - floatY * 0.5f).dp)
                )
                FloatingMiniBadge(
                    icon = Icons.Rounded.Tune,
                    color = slide.secondaryColor,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = (-6).dp, y = (-10 + floatY * 0.5f).dp)
                )
            }
            OnboardingSlideKind.GALLERY_AND_START -> {
                FloatingMiniBadge(
                    icon = Icons.Rounded.History,
                    color = Color(0xFF0EA5E9),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(x = 6.dp, y = (12 - floatY * 0.5f).dp)
                )
                FloatingMiniBadge(
                    icon = Icons.Rounded.CheckCircle,
                    color = Color(0xFF10B981),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = (-6).dp, y = (-10 + floatY * 0.5f).dp)
                )
            }
        }
    }
}

@Composable
private fun FloatingMiniBadge(
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier
) {
    LiquidGlassPillSurface(
        shape = CircleShape,
        tintColor = color,
        modifier = modifier.size(36.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun FloatingPillBadge(
    text: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    LiquidGlassPillSurface(
        shape = RoundedCornerShape(50),
        tintColor = color,
        modifier = modifier
    ) {
        Text(
            text = text,
            color = Color.White,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

private fun buildOnboardingSlides(isRu: Boolean): List<OnboardingSlide> {
    return listOf(
        OnboardingSlide(
            kind = OnboardingSlideKind.WELCOME,
            badge = "A.C.L • Android Command Lab",
            title = if (isRu) "Добро пожаловать в A.C.L" else "Welcome to A.C.L",
            subtitle = if (isRu) {
                "Ваша лаборатория автоматизации и быстрых команд для Android в стиле Liquid Glass."
            } else {
                "Your visual Liquid Glass laboratory for Android shortcuts and smart automations."
            },
            primaryColor = Color(0xFF2563EB),
            secondaryColor = Color(0xFF6366F1),
            highlights = listOf(
                OnboardingFeaturePoint(
                    Icons.Rounded.Bolt,
                    if (isRu) "Собирайте сценарии из готовых блоков без единой строчки кода"
                    else "Assemble visual workflows from ready blocks with zero code"
                ),
                OnboardingFeaturePoint(
                    Icons.Rounded.Schedule,
                    if (isRu) "Запускайте действия автоматически по 18 событиям устройства"
                    else "Trigger actions automatically across 18 system and app events"
                ),
                OnboardingFeaturePoint(
                    Icons.Rounded.Shield,
                    if (isRu) "Полностью локально на вашем устройстве — с журналом каждого шага"
                    else "100% on-device execution with full step-by-step logs"
                )
            ),
            tags = if (isRu) listOf("Liquid Glass", "RU / EN", "Офлайн") else listOf("Liquid Glass", "EN / RU", "On-Device")
        ),
        OnboardingSlide(
            kind = OnboardingSlideKind.WORKFLOW_BLOCKS,
            badge = if (isRu) "Редактор команд" else "Workflow Builder",
            title = if (isRu) "41+ действие и понятные переменные" else "41+ Actions & Clear Variables",
            subtitle = if (isRu) {
                "Комбинируйте условия, циклы, HTTP-запросы, системные настройки, звук, яркость и файлы."
            } else {
                "Combine conditions, loops, HTTP requests, device controls, audio, brightness, and files."
            },
            primaryColor = Color(0xFF8B5CF6),
            secondaryColor = Color(0xFF6366F1),
            highlights = listOf(
                OnboardingFeaturePoint(
                    Icons.Rounded.Tune,
                    if (isRu) "Умная передача данных: кнопки «Результат прошлого шага», «Буфер обмена», «Заряд %»"
                    else "Friendly variable chips: Previous result, Clipboard, Battery %, Date & Time"
                ),
                OnboardingFeaturePoint(
                    Icons.Rounded.AutoAwesome,
                    if (isRu) "Под каждым полем сразу видна понятная подсказка, что подставит переменная"
                    else "Live human-readable hints beneath every field showing what each token resolves to"
                ),
                OnboardingFeaturePoint(
                    Icons.Rounded.PlayArrow,
                    if (isRu) "Вложенные сценарии «Если / Повторить», математика, JSON и всплывающие меню"
                    else "Nested If/Repeat logic, math, JSON extraction, and interactive prompts"
                )
            ),
            tags = if (isRu) listOf("Если / Иначе", "HTTP & JSON", "Переменные") else listOf("If / Else", "HTTP & JSON", "Variables")
        ),
        OnboardingSlide(
            kind = OnboardingSlideKind.SMART_AUTOMATIONS,
            badge = if (isRu) "Умные правила" else "Smart Rules",
            title = if (isRu) "Ограничения, исключения и авто-откат" else "Conditions, Exceptions & Auto-Revert",
            subtitle = if (isRu) {
                "Настраивайте правила «Когда → Кроме → То», которые сами остановятся, когда условия устареют."
            } else {
                "Build When → Except → Then rules that automatically stop and revert when conditions end."
            },
            primaryColor = Color(0xFF0EA5E9),
            secondaryColor = Color(0xFF14B8A6),
            highlights = listOf(
                OnboardingFeaturePoint(
                    Icons.Rounded.Schedule,
                    if (isRu) "18 триггеров: открытие приложения, Wi-Fi SSID, Bluetooth, заряд, геозона, звук, встряхивание"
                    else "18 triggers: app launch, Wi-Fi SSID, Bluetooth, battery, geofence, volume, shake"
                ),
                OnboardingFeaturePoint(
                    Icons.Rounded.Shield,
                    if (isRu) "Ограничения «И» + Исключения «КРОМЕ» (время, Wi-Fi, батарея, открытое приложение)"
                    else "AND filters + EXCEPT exclusions (time windows, Wi-Fi, battery, foreground app)"
                ),
                OnboardingFeaturePoint(
                    Icons.Rounded.CheckCircle,
                    if (isRu) "Авто-откат по умолчанию: закрыли YouTube — VPN выключился; ушли с Wi-Fi — настройки вернулись"
                    else "Default auto-revert: close YouTube to turn VPN off, or restore volume/DND on exit"
                )
            ),
            tags = if (isRu) listOf("18 триггеров", "Исключения", "Авто-откат") else listOf("18 Triggers", "Exceptions", "Auto-Revert")
        ),
        OnboardingSlide(
            kind = OnboardingSlideKind.BACKGROUND_VPN,
            badge = if (isRu) "Фоновый VPN" else "Background VPN",
            title = if (isRu) "Авто-VPN без открытия приложения" else "Silent Background VPN",
            subtitle = if (isRu) {
                "Автоподбор туннелей AmneziaWG и WireGuard, подключение и отключение в фоне без всплывающих окон."
            } else {
                "Auto-discover AmneziaWG & WireGuard tunnels and toggle VPN silently in the background."
            },
            primaryColor = Color(0xFF10B981),
            secondaryColor = Color(0xFF059669),
            highlights = listOf(
                OnboardingFeaturePoint(
                    Icons.Rounded.VpnKey,
                    if (isRu) "Прямые сигналы туннеля для AmneziaWG и WireGuard с проверкой подключения tun0"
                    else "Direct tunnel control for AmneziaWG & WireGuard with live tun0 verification"
                ),
                OnboardingFeaturePoint(
                    Icons.Rounded.AutoAwesome,
                    if (isRu) "Список конфигов определяется автоматически из VPN-клиента"
                    else "Automatic tunnel config detection directly from your VPN app"
                ),
                OnboardingFeaturePoint(
                    Icons.Rounded.Tune,
                    if (isRu) "Запасные режимы: плитка быстрых настроек шторки или автонажатие кнопки"
                    else "Fallback modes via Quick Settings tile toggle or accessibility tap"
                )
            ),
            tags = listOf("AmneziaWG", "WireGuard", "Quick Tile")
        ),
        OnboardingSlide(
            kind = OnboardingSlideKind.NFC_AND_QUICK_ACCESS,
            badge = if (isRu) "NFC и быстрый запуск" else "NFC & Quick Access",
            title = if (isRu) "NFC-метки, виджеты и меню «Поделиться»" else "NFC Tags, Widgets & Share Sheet",
            subtitle = if (isRu) {
                "Запускайте команды одним касанием метки, с рабочего стола или из шторки быстрых настроек."
            } else {
                "Launch shortcuts with a physical NFC tap, Home screen widgets, or Quick Settings."
            },
            primaryColor = Color(0xFFEC4899),
            secondaryColor = Color(0xFFF43F5E),
            highlights = listOf(
                OnboardingFeaturePoint(
                    Icons.Rounded.Nfc,
                    if (isRu) "Чтение и запись команд прямо на NFC-метки — приложите телефон, чтобы запустить сценарий"
                    else "Read & write shortcuts onto NFC tags — tap your phone to trigger instantly"
                ),
                OnboardingFeaturePoint(
                    Icons.Rounded.Widgets,
                    if (isRu) "Виджеты и ярлыки на экран «Домой», а также целевая плитка в шторке Android"
                    else "Home screen widgets, pinned shortcuts, and a dedicated Android Quick Tile"
                ),
                OnboardingFeaturePoint(
                    Icons.Rounded.Bolt,
                    if (isRu) "Передача текста или ссылок из любого приложения прямо в ваш сценарий через «Поделиться»"
                    else "Send text or URLs from any app straight into a workflow via Share Sheet"
                )
            ),
            tags = if (isRu) listOf("NFC Запись", "Виджеты", "Поделиться") else listOf("NFC Write", "Widgets", "Share Sheet")
        ),
        OnboardingSlide(
            kind = OnboardingSlideKind.GALLERY_AND_START,
            badge = if (isRu) "Галерея и старт" else "Gallery & Ready",
            title = if (isRu) "Готовые сценарии и контроль работы" else "Templates, Logs & Permissions",
            subtitle = if (isRu) {
                "Начните с готовых шаблонов в Галерее, следите за каждым шагом в Журнале и выгружайте резервные копии."
            } else {
                "Start fast with Gallery templates, inspect every run in Activity Logs, and back up via JSON."
            },
            primaryColor = Color(0xFFF59E0B),
            secondaryColor = Color(0xFF2563EB),
            highlights = listOf(
                OnboardingFeaturePoint(
                    Icons.Rounded.AutoAwesome,
                    if (isRu) "Галерея готовых рецептов: утренний брифинг, заметки, перевод и авто-VPN"
                    else "Built-in Gallery templates: morning briefing, quick notes, translate & auto-VPN"
                ),
                OnboardingFeaturePoint(
                    Icons.Rounded.History,
                    if (isRu) "Журнал фиксирует время, результат и автоматический откат каждого правила"
                    else "Activity Log tracks timing, step outputs, errors, and automatic reverts"
                ),
                OnboardingFeaturePoint(
                    Icons.Rounded.Security,
                    if (isRu) "Выдайте ключевые разрешения (Спец. возможности, DND, туннели), чтобы всё работало в фоне"
                    else "Grant key permissions (Accessibility, DND, Tunnels) for seamless background runs"
                )
            ),
            tags = if (isRu) listOf("Галерея", "Журнал", "Экспорт JSON") else listOf("Gallery", "Activity Log", "JSON Backup")
        )
    )
}
