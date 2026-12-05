package com.flowshortcuts.app.ui.theme

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun LiquidGlassBackdrop(
    modifier: Modifier = Modifier,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable BoxScope.() -> Unit
) {
    val baseGradient = if (darkTheme) {
        Brush.linearGradient(
            colors = listOf(
                Color(0xFF070B14),
                Color(0xFF0F172A),
                Color(0xFF141028)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color(0xFFE7EEFF),
                Color(0xFFF3EEFF),
                Color(0xFFE6F6FB)
            )
        )
    }

    val blurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier.blur(64.dp)
    } else {
        Modifier
    }

    val orb1 = if (darkTheme) Color(0xFF4F46E5) else Color(0xFF7C9BFF)
    val orb2 = if (darkTheme) Color(0xFF06B6D4) else Color(0xFF67E8F9)
    val orb3 = if (darkTheme) Color(0xFFEC4899) else Color(0xFFF9A8D4)
    val orb4 = if (darkTheme) Color(0xFF3B82F6) else Color(0xFFA5B4FC)

    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(baseGradient)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(blurModifier)
            ) {
                Box(
                    modifier = Modifier
                        .size(280.dp)
                        .offset(x = (-60).dp, y = (-40).dp)
                        .background(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    orb1.copy(alpha = if (darkTheme) 0.34f else 0.42f),
                                    orb1.copy(alpha = 0f)
                                )
                            ),
                            shape = CircleShape
                        )
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(260.dp)
                        .offset(x = 70.dp, y = 80.dp)
                        .background(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    orb2.copy(alpha = if (darkTheme) 0.28f else 0.42f),
                                    orb2.copy(alpha = 0f)
                                )
                            ),
                            shape = CircleShape
                        )
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .size(300.dp)
                        .offset(x = (-40).dp, y = 60.dp)
                        .background(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    orb3.copy(alpha = if (darkTheme) 0.26f else 0.35f),
                                    orb3.copy(alpha = 0f)
                                )
                            ),
                            shape = CircleShape
                        )
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(250.dp)
                        .offset(x = 60.dp, y = 30.dp)
                        .background(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    orb4.copy(alpha = if (darkTheme) 0.28f else 0.36f),
                                    orb4.copy(alpha = 0f)
                                )
                            ),
                            shape = CircleShape
                        )
                )
            }

            content()
        }
    }
}

@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    tintColor: Color? = null,
    @Suppress("UNUSED_PARAMETER") elevation: Dp = 6.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val dark = isSystemInDarkTheme()

    val fillBrush = when {
        tintColor != null -> {
            val topTone = lerp(tintColor, Color.White, if (dark) 0.14f else 0.20f)
            val midTone = tintColor
            val bottomTone = lerp(tintColor, Color(0xFF0F172A), if (dark) 0.22f else 0.12f)
            Brush.linearGradient(
                colors = listOf(
                    topTone.copy(alpha = if (dark) 0.78f else 0.88f),
                    midTone.copy(alpha = if (dark) 0.72f else 0.84f),
                    bottomTone.copy(alpha = if (dark) 0.68f else 0.80f)
                )
            )
        }
        dark -> Brush.linearGradient(
            colors = listOf(
                Color(0xFF232D47).copy(alpha = 0.78f),
                Color(0xFF171F33).copy(alpha = 0.72f)
            )
        )
        else -> Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.82f),
                Color(0xFFF3F6FF).copy(alpha = 0.70f)
            )
        )
    }

    val specularRim = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = if (dark) 0.34f else 0.92f),
            Color.White.copy(alpha = if (dark) 0.10f else 0.28f),
            Color.White.copy(alpha = if (dark) 0.22f else 0.58f)
        )
    )

    // Smooth white-to-transparent-white sheen (never Color.Transparent which is transparent black)
    val sheenOverlay = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = if (tintColor != null) 0.16f else if (dark) 0.07f else 0.28f),
            Color.White.copy(alpha = 0f)
        )
    )

    val resolvedContentColor = if (tintColor != null) {
        Color.White
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    CompositionLocalProvider(LocalContentColor provides resolvedContentColor) {
        Box(
            modifier = modifier
                .clip(shape)
                .background(fillBrush)
                .background(sheenOverlay)
                .border(BorderStroke(1.dp, specularRim), shape)
                .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
        ) {
            Column(content = content)
        }
    }
}

@Composable
fun LiquidGlassPillSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(28.dp),
    tintColor: Color? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val dark = isSystemInDarkTheme()
    val bgBrush = if (tintColor != null) {
        val lighter = lerp(tintColor, Color.White, 0.14f)
        Brush.linearGradient(
            colors = listOf(
                lighter.copy(alpha = if (dark) 0.84f else 0.92f),
                tintColor.copy(alpha = if (dark) 0.76f else 0.86f)
            )
        )
    } else {
        val base = if (dark) Color(0xFF1D263E).copy(alpha = 0.82f) else Color.White.copy(alpha = 0.82f)
        Brush.linearGradient(colors = listOf(base, base))
    }

    val borderBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = if (dark) 0.36f else 0.92f),
            Color.White.copy(alpha = if (dark) 0.12f else 0.30f)
        )
    )

    val resolvedContentColor = if (tintColor != null) {
        Color.White
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    CompositionLocalProvider(LocalContentColor provides resolvedContentColor) {
        Box(
            modifier = modifier
                .clip(shape)
                .background(bgBrush)
                .border(1.dp, borderBrush, shape),
            content = content
        )
    }
}

data class GlassNavItem(
    val label: String,
    val icon: ImageVector
)

@Composable
fun FloatingLiquidGlassNavBar(
    items: List<GlassNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val dark = isSystemInDarkTheme()

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        LiquidGlassPillSurface(
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp),
            shape = RoundedCornerShape(33.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEachIndexed { idx, item ->
                    val selected = idx == selectedIndex
                    val activeFill = if (selected) {
                        if (dark) Color.White.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.88f)
                    } else {
                        Color.Transparent
                    }
                    val activeTint = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }

                    Surface(
                        color = activeFill,
                        shape = RoundedCornerShape(26.dp),
                        border = if (selected) {
                            BorderStroke(
                                1.dp,
                                Color.White.copy(alpha = if (dark) 0.28f else 0.95f)
                            )
                        } else null,
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .clip(RoundedCornerShape(26.dp))
                            .clickable { onSelect(idx) }
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.label,
                                tint = activeTint,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = item.label,
                                color = activeTint,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
