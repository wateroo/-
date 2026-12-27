package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.EnshanGlass

data class GlassNavDestination(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
    val badgeCount: Int = 0,
)

/**
 * Pure native iOS grouped background (#F2F2F7 light / #000000 true black dark).
 */
@Composable
fun AtmosphericBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val glass = EnshanGlass.palette
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(glass.backdropTop),
        content = content,
    )
}

@Composable
fun specularBorderBrush(): Brush {
    val glass = EnshanGlass.palette
    return remember(glass.isDark) {
        Brush.verticalGradient(
            colors = if (glass.isDark) {
                listOf(Color(0x2EFFFFFF), Color(0x14FFFFFF))
            } else {
                listOf(Color(0xFFFFFFFF), Color(0x14000000))
            },
        )
    }
}

/**
 * Flat native iOS card surface with subtle hairline rim (replaces heavy shadowed Android cards).
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
    strong: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val glass = EnshanGlass.palette
    val bgColor = if (glass.isDark) {
        if (strong) Color(0xE8242426) else Color(0xFF1C1C1E)
    } else {
        if (strong) Color(0xF5FFFFFF) else Color.White
    }
    val borderColor = if (glass.isDark) Color(0x26FFFFFF) else Color(0x12000000)
    val clickableModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = ripple(color = glass.inkPrimary.copy(alpha = 0.2f)),
            onClick = onClick,
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .then(
                if (strong) {
                    Modifier.shadow(
                        elevation = if (glass.isDark) 10.dp else 12.dp,
                        shape = shape,
                        ambientColor = Color.Black.copy(alpha = 0.14f),
                        spotColor = Color.Black.copy(alpha = 0.08f),
                    )
                } else {
                    Modifier
                },
            )
            .clip(shape)
            .background(bgColor)
            .border(BorderStroke(0.5.dp, borderColor), shape)
            .then(clickableModifier),
        content = content,
    )
}

/**
 * Clean circular iOS toolbar icon button (keeps 48.dp touch target, sleek 36.dp frosted circle).
 */
@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    active: Boolean = false,
    visualSize: Dp = 36.dp,
) {
    val glass = EnshanGlass.palette
    val fillColor by animateColorAsState(
        targetValue = when {
            active && glass.isDark -> Color(0x38FFFFFF)
            active -> Color(0x18000000)
            glass.isDark -> Color(0xD9242426)
            else -> Color(0xEBFFFFFF)
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "ios_icon_fill",
    )
    val borderColor = if (glass.isDark) Color(0x29FFFFFF) else Color(0x12000000)
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(visualSize)
                .clip(CircleShape)
                .background(fillColor)
                .border(0.5.dp, borderColor, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(19.dp),
            )
        }
    }
}

/**
 * Authentic native UISegmentedControl (#767680 12% track, sliding crisp white/gray thumb).
 */
@Composable
fun GlassSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    tagPrefix: String = "segment",
) {
    val glass = EnshanGlass.palette
    val safeIndex = selectedIndex.coerceIn(0, (options.size - 1).coerceAtLeast(0))
    val trackBg = if (glass.isDark) Color(0x3D767680) else Color(0x1F767680)
    val thumbBg = if (glass.isDark) Color(0xFF636366) else Color.White
    val trackShape = RoundedCornerShape(10.dp)
    val thumbShape = RoundedCornerShape(8.dp)

    BoxWithConstraints(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(48.dp),
        contentAlignment = Alignment.Center,
    ) {
        val segmentWidth = if (options.isNotEmpty()) (maxWidth - 5.dp) / options.size else maxWidth
        val indicatorOffset by animateDpAsState(
            targetValue = segmentWidth * safeIndex,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMedium,
            ),
            label = "ios_seg_slide",
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .clip(trackShape)
                .background(trackBg)
                .padding(2.5.dp),
        ) {
            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(segmentWidth)
                    .fillMaxHeight()
                    .shadow(
                        elevation = if (glass.isDark) 0.dp else 2.dp,
                        shape = thumbShape,
                        ambientColor = Color.Black.copy(alpha = 0.12f),
                        spotColor = Color.Black.copy(alpha = 0.08f),
                    )
                    .clip(thumbShape)
                    .background(thumbBg),
            )
        }

        Row(modifier = Modifier.fillMaxSize()) {
            options.forEachIndexed { idx, label ->
                val isSelected = idx == safeIndex
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) glass.inkPrimary else glass.inkSecondary,
                    label = "ios_seg_text",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(thumbShape)
                        .testTag("${tagPrefix}_$idx")
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Tab,
                            onClick = { onSelected(idx) },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        fontSize = 13.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = textColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * Sleek native iOS 26 floating translucent Tab Bar capsule.
 */
@Composable
fun FloatingGlassBottomBar(
    destinations: List<GlassNavDestination>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = EnshanGlass.palette
    val selectedIndex = destinations.indexOfFirst { it.id == selectedId }.coerceAtLeast(0)
    val barBg = if (glass.isDark) Color(0xEB1C1C1E) else Color(0xF2FFFFFF)
    val barBorder = if (glass.isDark) Color(0x2EFFFFFF) else Color(0x14000000)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .height(60.dp)
                .shadow(
                    elevation = if (glass.isDark) 12.dp else 14.dp,
                    shape = CircleShape,
                    ambientColor = Color.Black.copy(alpha = 0.14f),
                    spotColor = Color.Black.copy(alpha = 0.08f),
                )
                .clip(CircleShape)
                .background(barBg)
                .border(0.6.dp, barBorder, CircleShape)
                .padding(4.dp),
        ) {
            val itemWidth = maxWidth / destinations.size
            val offset by animateDpAsState(
                targetValue = itemWidth * selectedIndex,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
                label = "ios_tab_offset",
            )

            Box(
                modifier = Modifier
                    .offset(x = offset)
                    .width(itemWidth)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(if (glass.isDark) Color(0x29FFFFFF) else Color(0x0D000000)),
            )

            Row(modifier = Modifier.fillMaxSize()) {
                destinations.forEach { dest ->
                    val selected = dest.id == selectedId
                    val tint by animateColorAsState(
                        targetValue = if (selected) glass.inkPrimary else glass.inkTertiary,
                        label = "ios_tab_tint",
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .testTag("nav_${dest.id}")
                            .clickable(role = Role.Tab, onClick = { onSelect(dest.id) }),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box {
                            Icon(
                                imageVector = if (selected) dest.selectedIcon else dest.icon,
                                contentDescription = dest.label,
                                tint = tint,
                                modifier = Modifier.size(21.dp),
                            )
                            if (dest.badgeCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .offset(x = 5.dp, y = (-3).dp)
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.error),
                                )
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = dest.label,
                            fontSize = 10.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = tint,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FloatingGlassNavRail(
    destinations: List<GlassNavDestination>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = EnshanGlass.palette
    val barBg = if (glass.isDark) Color(0xEB1C1C1E) else Color(0xF2FFFFFF)
    val barBorder = if (glass.isDark) Color(0x2EFFFFFF) else Color(0x14000000)

    Column(
        modifier = modifier
            .padding(start = 12.dp, top = 16.dp, bottom = 16.dp, end = 6.dp)
            .width(74.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(barBg)
            .border(0.6.dp, barBorder, RoundedCornerShape(28.dp))
            .padding(vertical = 12.dp, horizontal = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        destinations.forEach { dest ->
            val selected = dest.id == selectedId
            val tint by animateColorAsState(
                targetValue = if (selected) glass.inkPrimary else glass.inkTertiary,
                label = "ios_rail_tint",
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        if (selected) {
                            if (glass.isDark) Color(0x29FFFFFF) else Color(0x0D000000)
                        } else Color.Transparent,
                    )
                    .testTag("nav_${dest.id}")
                    .clickable(role = Role.Tab, onClick = { onSelect(dest.id) }),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = if (selected) dest.selectedIcon else dest.icon,
                    contentDescription = dest.label,
                    tint = tint,
                    modifier = Modifier.size(21.dp),
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = dest.label,
                    fontSize = 10.sp,
                    color = tint,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun GlassTagChip(
    label: String,
    modifier: Modifier = Modifier,
    containerColor: Color = EnshanGlass.palette.inkPrimary.copy(alpha = 0.06f),
    contentColor: Color = EnshanGlass.palette.inkSecondary,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = containerColor,
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

@Composable
fun ShimmerThreadSkeleton(
    modifier: Modifier = Modifier,
    count: Int = 6,
) {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val alpha by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.55f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "shimmer_alpha",
    )
    val glass = EnshanGlass.palette
    val barColor = if (glass.isDark) Color.White.copy(alpha = alpha * 0.16f) else Color.Black.copy(alpha = alpha * 0.12f)

    IosGroupedContainer(
        modifier = modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        repeat(count) { idx ->
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                Box(
                    Modifier
                        .fillMaxWidth(if (idx % 2 == 0) 0.90f else 0.78f)
                        .height(16.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(barColor),
                )
                Spacer(Modifier.height(7.dp))
                Box(
                    Modifier
                        .fillMaxWidth(0.50f)
                        .height(14.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(barColor),
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Box(
                        Modifier
                            .width(96.dp)
                            .height(11.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(barColor),
                    )
                    Box(
                        Modifier
                            .width(36.dp)
                            .height(11.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(barColor),
                    )
                }
            }
            if (idx < count - 1) IosHairlineDivider()
        }
    }
}

@Composable
fun GlassStatusCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    primaryActionLabel: String? = null,
    onPrimaryAction: (() -> Unit)? = null,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
) {
    val glass = EnshanGlass.palette
    IosGroupedContainer(
        modifier = modifier.padding(horizontal = 16.dp),
        cornerRadius = 18.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(if (glass.isDark) Color(0xFF2C2C2E) else Color(0xFFF2F2F7)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = glass.inkSecondary,
                    modifier = Modifier.size(26.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = title,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = glass.inkPrimary,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = subtitle,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = glass.inkSecondary,
                textAlign = TextAlign.Center,
            )
            if (primaryActionLabel != null && onPrimaryAction != null) {
                Spacer(Modifier.height(18.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (secondaryActionLabel != null && onSecondaryAction != null) {
                        OutlinedButton(
                            onClick = onSecondaryAction,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(0.8.dp, glass.subtleBorder),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Text(secondaryActionLabel, color = glass.inkPrimary)
                        }
                    }
                    Button(
                        onClick = onPrimaryAction,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = glass.inkPrimary,
                            contentColor = if (glass.isDark) Color.Black else Color.White,
                        ),
                        modifier = Modifier.height(48.dp),
                    ) {
                        Text(primaryActionLabel)
                    }
                }
            }
        }
    }
}
