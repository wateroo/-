package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ThreadSummary
import com.example.ui.theme.EnshanGlass
import com.example.ui.theme.JetBrainsMonoFontFamily

/**
 * Clean native iOS Inset Grouped thread row (matches Apple Mail / Apollo / native forum readers).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThreadSummaryRow(
    thread: ThreadSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = EnshanGlass.palette
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("thread_card_${thread.tid}")
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
    ) {
        if (thread.isPinned || thread.isDigest || thread.boardName.isNotBlank() || thread.categoryTag.isNotBlank()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(bottom = 5.dp),
            ) {
                if (thread.isPinned) {
                    GlassTagChip(
                        label = "置顶",
                        containerColor = glass.pinColor.copy(alpha = 0.14f),
                        contentColor = glass.pinColor,
                    )
                }
                if (thread.isDigest) {
                    GlassTagChip(
                        label = "精华",
                        containerColor = glass.inkPrimary.copy(alpha = 0.08f),
                        contentColor = glass.inkPrimary,
                    )
                }
                if (thread.boardName.isNotBlank()) {
                    GlassTagChip(label = thread.boardName)
                }
                if (thread.categoryTag.isNotBlank() && thread.categoryTag != thread.boardName) {
                    GlassTagChip(label = thread.categoryTag)
                }
            }
        }

        Text(
            text = thread.title,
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
fun ThreadSummaryCard(
    thread: ThreadSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassCard(modifier = modifier.fillMaxWidth()) {
        ThreadSummaryRow(thread = thread, onClick = onClick)
    }
}
