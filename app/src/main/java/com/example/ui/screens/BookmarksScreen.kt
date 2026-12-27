package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.BookmarkEntity
import com.example.data.local.HistoryEntity
import com.example.ui.components.GlassIconButton
import com.example.ui.components.GlassSegmentedControl
import com.example.ui.components.GlassStatusCard
import com.example.ui.components.GlassTagChip
import com.example.ui.components.IosGroupedListItem
import com.example.ui.components.IosSearchField
import com.example.ui.components.IosSectionHeader
import com.example.ui.theme.EnshanGlass
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun BookmarksScreen(
    bookmarks: List<BookmarkEntity>,
    history: List<HistoryEntity>,
    onOpenSavedUrl: (String, String, String) -> Unit,
    onRemoveBookmark: (String) -> Unit,
    onRemoveHistory: (String) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = EnshanGlass.palette
    var sectionIndex by remember { mutableIntStateOf(0) } // 0=Bookmarks, 1=History
    var filterMode by remember { mutableIntStateOf(0) }   // 0=All, 1=Threads, 2=Boards
    var searchQuery by remember { mutableStateOf("") }
    var showClearDialog by remember { mutableStateOf(false) }

    val timeFormatter = remember { SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()) }

    val filteredBookmarks = remember(bookmarks, filterMode, searchQuery) {
        val q = searchQuery.trim()
        bookmarks.filter { bm ->
            val typeOk = when (filterMode) {
                1 -> bm.type == "thread"
                2 -> bm.type == "board"
                else -> true
            }
            val queryOk = q.isEmpty() || bm.title.contains(q, true) || bm.boardName.contains(q, true)
            typeOk && queryOk
        }
    }

    val filteredHistory = remember(history, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) history
        else history.filter { it.title.contains(q, true) || it.boardName.contains(q, true) }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = 6.dp, bottom = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "收藏与足迹",
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.6).sp,
                    color = glass.inkPrimary,
                )
                if (sectionIndex == 1 && history.isNotEmpty()) {
                    GlassIconButton(
                        icon = Icons.Rounded.DeleteSweep,
                        contentDescription = "清空浏览历史",
                        onClick = { showClearDialog = true },
                        modifier = Modifier.testTag("clear_history_button"),
                    )
                }
            }

            GlassSegmentedControl(
                options = listOf("收藏夹", "浏览历史"),
                selectedIndex = sectionIndex,
                onSelected = { sectionIndex = it },
                modifier = Modifier.fillMaxWidth(),
                tagPrefix = "library_tab",
            )

            IosSearchField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = if (sectionIndex == 0) "检索本地收藏..." else "检索浏览历史...",
            )

            if (sectionIndex == 0) {
                GlassSegmentedControl(
                    options = listOf("全部", "帖子", "板块"),
                    selectedIndex = filterMode,
                    onSelected = { filterMode = it },
                    modifier = Modifier.fillMaxWidth(),
                    tagPrefix = "bookmark_filter",
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 760.dp)
                .fillMaxWidth(),
        ) {
            if (sectionIndex == 0) {
                if (filteredBookmarks.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 100.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        GlassStatusCard(
                            icon = Icons.Outlined.BookmarkBorder,
                            title = if (searchQuery.isNotBlank()) "未找到匹配收藏" else "还没有收藏内容",
                            subtitle = "在阅读帖子或浏览板块时点击书签图标，即可保存在本地。",
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 112.dp),
                    ) {
                        item(key = "bookmarks_header") {
                            IosSectionHeader(title = "共 ${filteredBookmarks.size} 项")
                        }
                        val bmCount = filteredBookmarks.size
                        itemsIndexed(
                            items = filteredBookmarks,
                            key = { _, bm -> bm.url },
                            contentType = { _, _ -> "bookmark_row" },
                        ) { idx, bm ->
                            IosGroupedListItem(
                                index = idx,
                                totalCount = bmCount,
                                dividerStartIndent = 58.dp,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenSavedUrl(bm.url, bm.title, bm.type) }
                                        .padding(start = 16.dp, end = 4.dp, top = 11.dp, bottom = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (glass.isDark) Color(0xFF2C2C2E) else Color(0xFFF2F2F7)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = if (bm.type == "board") Icons.Rounded.Router else Icons.Rounded.Bookmark,
                                            contentDescription = null,
                                            tint = glass.inkPrimary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = bm.title,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = glass.inkPrimary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            GlassTagChip(label = if (bm.type == "board") "板块" else "帖子")
                                            if (bm.boardName.isNotBlank()) {
                                                Text(
                                                    text = bm.boardName,
                                                    fontSize = 12.sp,
                                                    color = glass.inkTertiary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            Text(
                                                text = timeFormatter.format(Date(bm.savedAt)),
                                                fontSize = 11.sp,
                                                fontFamily = JetBrainsMonoFontFamily,
                                                color = glass.inkTertiary,
                                            )
                                        }
                                    }
                                    IconButton(onClick = { onRemoveBookmark(bm.url) }) {
                                        Icon(
                                            Icons.Outlined.DeleteOutline,
                                            contentDescription = "删除收藏",
                                            tint = glass.inkTertiary,
                                            modifier = Modifier.size(19.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                if (filteredHistory.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 100.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        GlassStatusCard(
                            icon = Icons.Outlined.History,
                            title = if (searchQuery.isNotBlank()) "未找到匹配历史" else "暂无浏览记录",
                            subtitle = "阅读过的帖子与访问进度会自动记录在本地，方便随时断点续读。",
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 112.dp),
                    ) {
                        item(key = "history_header") {
                            IosSectionHeader(title = "最近浏览 ${filteredHistory.size} 项")
                        }
                        val historyCount = filteredHistory.size
                        itemsIndexed(
                            items = filteredHistory,
                            key = { _, h -> h.url },
                            contentType = { _, _ -> "history_row" },
                        ) { idx, h ->
                            IosGroupedListItem(
                                index = idx,
                                totalCount = historyCount,
                                dividerStartIndent = 48.dp,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenSavedUrl(h.url, h.title, h.type) }
                                        .padding(start = 16.dp, end = 4.dp, top = 11.dp, bottom = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.History,
                                        contentDescription = null,
                                        tint = glass.inkTertiary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = h.title,
                                            fontSize = 15.sp,
                                            color = glass.inkPrimary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            if (h.lastFloorLabel.isNotBlank()) {
                                                GlassTagChip(
                                                    label = "读至 P${h.lastPage} ${h.lastFloorLabel}",
                                                    containerColor = glass.inkPrimary.copy(alpha = 0.08f),
                                                    contentColor = glass.inkPrimary,
                                                )
                                            }
                                            Text(
                                                text = timeFormatter.format(Date(h.visitedAt)),
                                                fontSize = 11.sp,
                                                fontFamily = JetBrainsMonoFontFamily,
                                                color = glass.inkTertiary,
                                            )
                                        }
                                    }
                                    IconButton(onClick = { onRemoveHistory(h.url) }) {
                                        Icon(
                                            Icons.Outlined.DeleteOutline,
                                            contentDescription = "删除历史记录",
                                            tint = glass.inkTertiary,
                                            modifier = Modifier.size(19.dp),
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

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = if (glass.isDark) Color(0xFF1C1C1E) else Color.White,
            title = { Text("清空浏览历史？") },
            text = { Text("这将清除所有本地浏览记录与断点阅读位置，不影响收藏夹。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        onClearHistory()
                    },
                ) {
                    Text("确定清空", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("取消", color = glass.inkPrimary)
                }
            },
        )
    }
}
