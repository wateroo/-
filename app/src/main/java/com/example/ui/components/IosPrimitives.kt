package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.EnshanGlass
import com.example.ui.theme.IosGreen

/**
 * Authentic iOS Inset Grouped section header (13sp subtle gray label placed outside card).
 */
@Composable
fun IosSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    color: Color? = null,
) {
    val glass = EnshanGlass.palette
    Text(
        text = title,
        fontSize = 13.sp,
        fontWeight = FontWeight.Normal,
        color = color ?: glass.inkSecondary,
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 6.dp),
    )
}

/**
 * Authentic iOS Inset Grouped white/dark container with flat hairline rim (no chunky shadows).
 */
@Composable
fun IosGroupedContainer(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val glass = EnshanGlass.palette
    val shape = RoundedCornerShape(cornerRadius)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (glass.isDark) glass.glassSurface else Color.White)
            .border(
                width = 0.5.dp,
                color = if (glass.isDark) Color(0x1FFFFFFF) else Color(0x0D000000),
                shape = shape,
            ),
        content = content,
    )
}

/**
 * Virtualization-friendly iOS Inset Grouped row wrapper for direct use inside LazyColumn itemsIndexed.
 * Rounds only the first/last items and clips only when needed so middle rows scroll with zero clip layers.
 */
@Composable
fun IosGroupedListItem(
    index: Int,
    totalCount: Int,
    dividerStartIndent: Dp = 16.dp,
    cornerRadius: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val glass = EnshanGlass.palette
    val isFirst = index == 0
    val isLast = index >= totalCount - 1
    val needsRoundClip = isFirst || isLast
    val shape = remember(isFirst, isLast, cornerRadius) {
        when {
            isFirst && isLast -> RoundedCornerShape(cornerRadius)
            isFirst -> RoundedCornerShape(topStart = cornerRadius, topEnd = cornerRadius)
            isLast -> RoundedCornerShape(bottomStart = cornerRadius, bottomEnd = cornerRadius)
            else -> RectangleShape
        }
    }
    val bgColor = if (glass.isDark) glass.glassSurface else Color.White
    val borderColor = if (glass.isDark) Color(0x1FFFFFFF) else Color(0x0D000000)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (needsRoundClip) Modifier.clip(shape) else Modifier)
            .background(bgColor)
            .drawBehind {
                val stroke = 0.5.dp.toPx()
                drawLine(borderColor, Offset(0f, 0f), Offset(0f, size.height), stroke)
                drawLine(borderColor, Offset(size.width, 0f), Offset(size.width, size.height), stroke)
                if (isFirst) {
                    drawLine(borderColor, Offset(0f, 0f), Offset(size.width, 0f), stroke)
                }
                if (isLast) {
                    drawLine(borderColor, Offset(0f, size.height), Offset(size.width, size.height), stroke)
                }
            },
    ) {
        content()
        if (!isLast) {
            IosHairlineDivider(startIndent = dividerStartIndent)
        }
    }
}

/**
 * Razor-thin iOS inset hairline separator.
 */
@Composable
fun IosHairlineDivider(
    startIndent: Dp = 16.dp,
    endIndent: Dp = 0.dp,
) {
    val glass = EnshanGlass.palette
    HorizontalDivider(
        thickness = 0.5.dp,
        color = if (glass.isDark) Color(0xFF38383A) else Color(0xFFE5E5EA),
        modifier = Modifier.padding(start = startIndent, end = endIndent),
    )
}

/**
 * Authentic iOS Settings / List Row with optional rounded square icon, subtitle, value, and chevron.
 */
@Composable
fun IosListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailingText: String? = null,
    icon: ImageVector? = null,
    iconBgColor: Color? = null,
    iconTint: Color? = null,
    showChevron: Boolean = true,
    onClick: (() -> Unit)? = null,
) {
    val glass = EnshanGlass.palette
    val clickMod = if (onClick != null) {
        Modifier.clickable(onClick = onClick)
    } else {
        Modifier
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(clickMod)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        iconBgColor ?: if (glass.isDark) Color(0xFF2C2C2E) else Color(0xFFF2F2F7),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint ?: glass.inkPrimary,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 16.sp,
                fontWeight = FontWeight.Normal,
                color = glass.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontSize = 13.sp,
                    color = glass.inkTertiary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (!trailingText.isNullOrBlank()) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = trailingText,
                fontSize = 15.sp,
                color = glass.inkTertiary,
            )
        }
        if (showChevron) {
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = if (glass.isDark) Color(0xFF5A5A5E) else Color(0xFFC7C7CC),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/**
 * Authentic iOS rounded filled search bar (UISearchBar).
 */
@Composable
fun IosSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    inputModifier: Modifier = Modifier,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    onClear: (() -> Unit)? = { onValueChange("") },
) {
    val glass = EnshanGlass.palette
    val fieldBg = if (glass.isDark) Color(0x3D767680) else Color(0x1F767680)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .height(48.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(fieldBg)
                .padding(start = 10.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = glass.inkTertiary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        fontSize = 15.sp,
                        color = glass.inkTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = glass.inkPrimary,
                        fontSize = 15.sp,
                    ),
                    cursorBrush = SolidColor(glass.inkPrimary),
                    keyboardOptions = keyboardOptions,
                    keyboardActions = keyboardActions,
                    modifier = inputModifier.fillMaxWidth(),
                )
            }
            if (value.isNotEmpty() && onClear != null) {
                IconButton(onClick = onClear) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(glass.inkTertiary.copy(alpha = 0.55f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "清空",
                            tint = if (glass.isDark) Color.Black else Color.White,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Authentic iOS toggle switch (green active pill + crisp floating white thumb).
 */
@Composable
fun IosSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = EnshanGlass.palette
    val trackColor by animateColorAsState(
        targetValue = if (checked) IosGreen else if (glass.isDark) Color(0xFF39393D) else Color(0xFFE9E9EB),
        label = "ios_switch_track",
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 22.dp else 2.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "ios_switch_thumb",
    )
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Switch,
                onClick = { onCheckedChange(!checked) },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .width(51.dp)
                .height(31.dp)
                .clip(CircleShape)
                .background(trackColor),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .size(27.dp)
                    .shadow(3.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.16f))
                    .clip(CircleShape)
                    .background(Color.White),
            )
        }
    }
}
