package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ThreadSummary
import com.example.data.remote.DiscuzUrls
import com.example.ui.components.EmbeddedForumWebView
import com.example.ui.components.GlassIconButton
import com.example.ui.components.GlassSegmentedControl
import com.example.ui.components.GlassStatusCard
import com.example.ui.components.IosGroupedListItem
import com.example.ui.components.ShimmerThreadSkeleton
import com.example.ui.components.ThreadSummaryRow
import com.example.ui.theme.EnshanGlass

data class BoardFeedUiState(
    val fid: String = "",
    val boardName: String = "",
    val items: List<ThreadSummary> = emptyList(),
    val isBookmarked: Boolean = false,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val currentPage: Int = 1,
    val hasNextPage: Boolean = false,
    val errorMessage: String? = null,
    val isChallenge: Boolean = false,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BoardFeedScreen(
    state: BoardFeedUiState,
    fontSizePercent: Int = 100,
    enhanceWebCss: Boolean = true,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onToggleBookmark: () -> Unit,
    onOpenThread: (ThreadSummary) -> Unit,
    onOpenThreadById: (tid: String, title: String) -> Unit = { _, _ -> },
    onOpenWeb: (String) -> Unit,
) {
    BackHandler { onBack() }
    val glass = EnshanGlass.palette
    val listState = rememberLazyListState()
    var displayMode by remember(state.fid) { mutableIntStateOf(0) }

    val shouldLoadMore by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val total = info.totalItemsCount
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            total >= 6 && lastVisible >= total - 4
        }
    }

    LaunchedEffect(shouldLoadMore, state.hasNextPage, state.isLoadingMore, state.isLoading) {
        if (shouldLoadMore && state.hasNextPage && !state.isLoadingMore && !state.isLoading) {
            onLoadMore()
        }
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
                icon = if (state.isBookmarked) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                contentDescription = if (state.isBookmarked) "取消收藏板块" else "收藏板块",
                onClick = onToggleBookmark,
                active = state.isBookmarked,
                modifier = Modifier.testTag("board_bookmark_button"),
            )
            GlassIconButton(
                icon = Icons.Rounded.Language,
                contentDescription = "在原网页打开板块",
                onClick = { onOpenWeb(DiscuzUrls.canonicalBoardUrl(state.fid, 1)) },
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

        Box(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 760.dp)
                .fillMaxWidth(),
        ) {
            if (displayMode == 1) {
                EmbeddedForumWebView(
                    url = DiscuzUrls.canonicalBoardUrl(state.fid, 1),
                    fontSizePercent = fontSizePercent,
                    enhanceWebCss = enhanceWebCss,
                    harvestBoards = false,
                    onOpenThreadLink = onOpenThreadById,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                PullToRefreshBox(
                    isRefreshing = state.isRefreshing,
                    onRefresh = onRefresh,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    when {
                        state.isLoading && state.items.isEmpty() -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(bottom = 32.dp),
                            ) {
                                item { ShimmerThreadSkeleton(count = 7) }
                            }
                        }

                    state.errorMessage != null && state.items.isEmpty() -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            GlassStatusCard(
                                icon = if (state.isChallenge) Icons.Rounded.Language else Icons.Rounded.WifiOff,
                                title = if (state.isChallenge) "需完成网页验证" else "加载板块失败",
                                subtitle = state.errorMessage,
                                primaryActionLabel = if (state.isChallenge) "去原网页" else "重试",
                                onPrimaryAction = {
                                    if (state.isChallenge) onOpenWeb(DiscuzUrls.boardUrl(state.fid, 1))
                                    else onRefresh()
                                },
                                secondaryActionLabel = if (state.isChallenge) "重试" else "原网页浏览",
                                onSecondaryAction = {
                                    if (state.isChallenge) onRefresh()
                                    else onOpenWeb(DiscuzUrls.boardUrl(state.fid, 1))
                                },
                            )
                        }
                    }

                    state.items.isEmpty() -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            GlassStatusCard(
                                icon = Icons.Rounded.WifiOff,
                                title = "暂无可显示的帖子",
                                subtitle = "当前板块可能仅对特定权限可见，或需在原网页完成验证。",
                                primaryActionLabel = "打开原网页",
                                onPrimaryAction = { onOpenWeb(DiscuzUrls.boardUrl(state.fid, 1)) },
                                secondaryActionLabel = "重试",
                                onSecondaryAction = onRefresh,
                            )
                        }
                    }

                    else -> {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 8.dp,
                                bottom = 44.dp,
                            ),
                        ) {
                            val totalCount = state.items.size
                            itemsIndexed(
                                items = state.items,
                                key = { _, thread -> thread.tid },
                                contentType = { _, _ -> "thread_row" },
                            ) { idx, thread ->
                                IosGroupedListItem(
                                    index = idx,
                                    totalCount = totalCount,
                                ) {
                                    ThreadSummaryRow(
                                        thread = thread,
                                        onClick = { onOpenThread(thread) },
                                    )
                                }
                            }
                            if (state.isLoadingMore) {
                                item(key = "board_loading_more") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 18.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(22.dp),
                                            strokeWidth = 2.2.dp,
                                            color = glass.inkPrimary,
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
    }
}
