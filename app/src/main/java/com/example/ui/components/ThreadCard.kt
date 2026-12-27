package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.example.data.model.ThreadSummary
import com.example.ui.theme.EnshanGlass
import com.example.ui.theme.JetBrainsMonoFontFamily

private const val INLINE_PIN_ID = "inline_pin_badge"
private const val INLINE_DIGEST_ID = "inline_digest_badge"

/**
 * Clean native iOS Inset Grouped thread row (matches Apple Mail / Apollo / native forum readers).
 */
@Composable
fun ThreadSummaryRow(
    thread: ThreadSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = EnshanGlass.palette
    val hasExtraTags = thread.boardName.isNotBlank() ||
        (thread.categoryTag.isNotBlank() && thread.categoryTag != thread.boardName)

    val pinTextColor = glass.pinInkColor
    val pinBgColor = glass.pinColor.copy(alpha = if (glass.isDark) 0.20f else 0.13f)
    val pinBorderColor = glass.pinColor.copy(alpha = if (glass.isDark) 0.36f else 0.28f)

    val annotatedTitle = remember(thread.title, thread.isPinned, thread.isDigest) {
        buildAnnotatedString {
            if (thread.isPinned) {
                appendInlineContent(INLINE_PIN_ID, "[置顶]")
            }
            if (thread.isDigest) {
                appendInlineContent(INLINE_DIGEST_ID, "[精华]")
            }
            append(thread.title)
        }
    }

    val inlineContent = remember(thread.isPinned, thread.isDigest, glass.isDark) {
        buildMap {
            if (thread.isPinned) {
                put(
                    INLINE_PIN_ID,
                    InlineTextContent(
                        Placeholder(
                            width = 2.55.em,
                            height = 1.25.em,
                            placeholderVerticalAlign = PlaceholderVerticalAlign.Center,
                        ),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(end = 5.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(5.dp),
                                color = pinBgColor,
                                border = BorderStroke(0.5.dp, pinBorderColor),
                            ) {
                                Text(
                                    text = "置顶",
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = pinTextColor,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                )
                            }
                        }
                    },
                )
            }
            if (thread.isDigest) {
                put(
                    INLINE_DIGEST_ID,
                    InlineTextContent(
                        Placeholder(
                            width = 2.55.em,
                            height = 1.25.em,
                            placeholderVerticalAlign = PlaceholderVerticalAlign.Center,
                        ),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(end = 5.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(5.dp),
                                color = glass.inkPrimary.copy(alpha = 0.08f),
                                border = BorderStroke(0.5.dp, glass.inkPrimary.copy(alpha = 0.16f)),
                            ) {
                                Text(
                                    text = "精华",
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = glass.inkPrimary,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                )
                            }
                        }
                    },
                )
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("thread_card_${thread.tid}")
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
    ) {
        if (hasExtraTags) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 5.dp),
            ) {
                if (thread.boardName.isNotBlank()) {
                    FastTagPill(label = thread.boardName)
                }
                if (thread.categoryTag.isNotBlank() && thread.categoryTag != thread.boardName) {
                    FastTagPill(label = thread.categoryTag)
                }
            }
        }

        Text(
            text = annotatedTitle,
            inlineContent = inlineContent,
            fontSize = 16.sp,
            lineHeight = 22.sp,
            fontWeight = FontWeight.Medium,
            color = glass.inkPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        Spacer(Modifier.height(7.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f, fill = false),
            ) {
                if (thread.author.isNotBlank()) {
                    Text(
                        text = thread.author,
                        fontSize = 12.sp,
                        color = glass.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (thread.timeText.isNotBlank()) {
                    if (thread.author.isNotBlank()) {
                        Text(" · ", fontSize = 12.sp, color = glass.inkTertiary)
                    }
                    Text(
                        text = thread.timeText,
                        fontSize = 12.sp,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = glass.inkTertiary,
                        maxLines = 1,
                    )
                }
                if (thread.hasImage) {
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Outlined.Image,
                        contentDescription = "含图片",
                        tint = glass.inkTertiary,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (thread.views.isNotBlank()) {
                    Icon(
                        imageVector = Icons.Outlined.Visibility,
                        contentDescription = "浏览",
                        tint = glass.inkTertiary,
                        modifier = Modifier.size(12.dp),
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = thread.views,
                        fontSize = 11.sp,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = glass.inkTertiary,
                    )
                    Spacer(Modifier.width(8.dp))
                }
                if (thread.replies.isNotBlank()) {
                    Icon(
                        imageVector = Icons.Outlined.ChatBubbleOutline,
                        contentDescription = "回复",
                        tint = glass.inkTertiary,
                        modifier = Modifier.size(12.dp),
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = thread.replies,
                        fontSize = 11.sp,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = glass.inkSecondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun FastTagPill(label: String) {
    val glass = EnshanGlass.palette
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(glass.inkPrimary.copy(alpha = 0.06f))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = glass.inkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun ThreadSummaryCard(
    thread: ThreadSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassCard(modifier = modifier.fillMaxWidth()) {
        ThreadSummaryRow(thread = thread, onClick = onClick)
    }
}
