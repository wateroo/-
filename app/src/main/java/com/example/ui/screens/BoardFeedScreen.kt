package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.BoardFilterTab
import com.example.data.model.ThreadSummary
import com.example.data.remote.DiscuzUrls
import com.example.ui.components.EmbeddedForumWebView
import com.example.ui.components.GlassIconButton
import com.example.ui.components.GlassSegmentedControl
import com.example.ui.components.ThreadListContent
import com.example.ui.theme.EnshanGlass

@Immutable
data class BoardFeedUiState(
    val fid: String = "",
    val boardName: String = "",
    val items: List<ThreadSummary> = emptyList(),
    val filterTabs: List<BoardFilterTab> = emptyList(),
    val activeFilterId: String = "all",
    val isBookmarked: Boolean = false,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val currentPage: Int = 1,
    val hasNextPage: Boolean = false,
    val errorMessage: String? = null,
    val isChallenge: Boolean = false,
)

@Composable
fun BoardFeedScreen(
    state: BoardFeedUiState,
    fontSizePercent: Int = 100,
    enhanceWebCss: Boolean = true,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onSelectFilter: (BoardFilterTab) -> Unit = {},
    onToggleBookmark: () -> Unit,
    onOpenThread: (ThreadSummary) -> Unit,
    onOpenThreadById: (tid: String, title: String) -> Unit = { _, _ -> },
    onSubmitNewThread: (fid: String, subject: String, message: String, onDone: (Boolean, String, Boolean) -> Unit) -> Unit = { _, _, _, _ -> },
    onOpenWeb: (String) -> Unit,
) {
    BackHandler { onBack() }
    val glass = EnshanGlass.palette
    var displayMode by remember(state.fid) { mutableIntStateOf(0) }
    var showNewThreadSheet by remember { mutableStateOf(false) }

    val activeBoardUrl = remember(state.fid, state.filterTabs, state.activeFilterId) {
        state.filterTabs.firstOrNull { it.id == state.activeFilterId }?.filterUrl
            ?: DiscuzUrls.canonicalBoardUrl(state.fid, 1)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "返回板块目录",
                onClick = onBack,
                modifier = Modifier.testTag("board_back_button"),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = state.boardName.ifBlank { "板块帖子" },
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = glass.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            GlassIconButton(
                icon = Icons.Outlined.Edit,
                contentDescription = "发新帖",
                onClick = { showNewThreadSheet = true },
                modifier = Modifier.testTag("board_new_thread_button"),
            )
            GlassIconButton(
                icon = if (state.isBookmarked) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                contentDescription = if (state.isBookmarked) "取消收藏板块" else "收藏板块",
                onClick = onToggleBookmark,
                active = state.isBookmarked,
                modifier = Modifier.testTag("board_bookmark_button"),
            )
            GlassIconButton(
                icon = Icons.Rounded.Language,
                contentDescription = "在原网页打开板块",
                onClick = { onOpenWeb(activeBoardUrl) },
            )
            GlassIconButton(
                icon = Icons.Rounded.Refresh,
                contentDescription = "刷新",
                onClick = onRefresh,
            )
        }

        GlassSegmentedControl(
            options = listOf("列表", "网页"),
            selectedIndex = displayMode,
            onSelected = { displayMode = it },
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            tagPrefix = "board_feed_mode",
        )

        if (displayMode == 0 && state.filterTabs.isNotEmpty()) {
            LazyRow(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxWidth()
                    .testTag("board_filter_bar"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items(
                    items = state.filterTabs,
                    key = { it.id },
                ) { tab ->
                    val selected = tab.id == state.activeFilterId
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(48.dp)
                            .clip(CircleShape)
                            .clickable { onSelectFilter(tab) }
                            .testTag("board_filter_chip_${tab.id}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .height(32.dp)
                                .clip(CircleShape)
                                .background(
                                    if (selected) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                    } else {
                                        glass.inkPrimary.copy(alpha = 0.05f)
                                    },
                                )
                                .border(
                                    BorderStroke(
                                        0.7.dp,
                                        if (selected) {
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                                        } else {
                                            glass.subtleBorder
                                        },
                                    ),
                                    CircleShape,
                                )
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = tab.label,
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selected) MaterialTheme.colorScheme.primary else glass.inkSecondary,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 760.dp)
                .fillMaxWidth(),
        ) {
            if (displayMode == 1) {
                EmbeddedForumWebView(
                    url = activeBoardUrl,
                    fontSizePercent = fontSizePercent,
                    enhanceWebCss = enhanceWebCss,
                    harvestBoards = false,
                    onOpenThreadLink = onOpenThreadById,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                ThreadListContent(
                    items = if (state.isLoading) emptyList() else state.items,
                    isLoading = state.isLoading,
                    isRefreshing = state.isRefreshing,
                    isLoadingMore = state.isLoadingMore,
                    hasNextPage = state.hasNextPage,
                    errorMessage = state.errorMessage,
                    isChallenge = state.isChallenge,
                    emptyTitle = "暂无可显示的帖子",
                    emptySubtitle = "当前分类暂无帖子，可切换其他分类或打开原网页查看。",
                    listTag = "board_feed_list",
                    resetScrollKey = state.activeFilterId,
                    bottomPadding = 44.dp,
                    onRefresh = onRefresh,
                    onLoadMore = onLoadMore,
                    onOpenThread = onOpenThread,
                    onOpenWeb = { onOpenWeb(activeBoardUrl) },
                )
            }
        }
        if (showNewThreadSheet) {
            NewThreadSheet(
                boardName = state.boardName.ifBlank { "当前板块" },
                onSubmit = { subject, body, onDone ->
                    onSubmitNewThread(state.fid, subject, body, onDone)
                },
                onOpenWebPost = {
                    showNewThreadSheet = false
                    onOpenWeb(DiscuzUrls.newThreadPageUrl(state.fid))
                },
                onDismiss = { showNewThreadSheet = false },
            )
        }
    }
}
