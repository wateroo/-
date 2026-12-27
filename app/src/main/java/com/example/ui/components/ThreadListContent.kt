package com.example.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.ThreadSummary
import com.example.ui.theme.EnshanGlass

/**
 * Shared high-FPS thread list container used across Explore (Feed), Sub-boards,
 * and My Threads screens so scrolling, skeletons, pull-to-refresh, and pagination
 * share identical performance and visual rhythm.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThreadListContent(
    items: List<ThreadSummary>,
    isLoading: Boolean,
    isRefreshing: Boolean,
    isLoadingMore: Boolean,
    hasNextPage: Boolean,
    errorMessage: String?,
    isChallenge: Boolean,
    emptyTitle: String,
    emptySubtitle: String,
    listTag: String,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenThread: (ThreadSummary) -> Unit,
    onOpenWeb: () -> Unit,
    modifier: Modifier = Modifier,
    resetScrollKey: Any? = null,
    bottomPadding: Dp = 44.dp,
    primaryErrorLabel: String? = null,
    onPrimaryErrorAction: (() -> Unit)? = null,
    listState: LazyListState = rememberLazyListState(),
) {
    val glass = EnshanGlass.palette

    val shouldLoadMore by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val total = info.totalItemsCount
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            total >= 6 && lastVisible >= total - 4
        }
    }

    LaunchedEffect(shouldLoadMore, hasNextPage, isLoadingMore, isLoading) {
        if (shouldLoadMore && hasNextPage && !isLoadingMore && !isLoading) {
            onLoadMore()
        }
    }

    LaunchedEffect(resetScrollKey) {
        if (resetScrollKey != null && listState.firstVisibleItemIndex > 0) {
            listState.scrollToItem(0)
        }
    }

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize(),
    ) {
        when {
            isLoading && items.isEmpty() -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = bottomPadding),
                ) {
                    item { ShimmerThreadSkeleton(count = 7) }
                }
            }

            errorMessage != null && items.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = (bottomPadding - 16.dp).coerceAtLeast(0.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    val primaryLabel = primaryErrorLabel ?: if (isChallenge) "去原网页" else "重试"
                    val primaryAction = onPrimaryErrorAction ?: if (isChallenge) onOpenWeb else onRefresh
                    val secondaryLabel = if (isChallenge) "重试" else "原网页浏览"
                    val secondaryAction = if (isChallenge) onRefresh else onOpenWeb

                    GlassStatusCard(
                        icon = if (isChallenge) Icons.Rounded.Language else Icons.Rounded.WifiOff,
                        title = if (isChallenge) "需完成网页验证" else "加载列表失败",
                        subtitle = errorMessage,
                        primaryActionLabel = primaryLabel,
                        onPrimaryAction = primaryAction,
                        secondaryActionLabel = secondaryLabel,
                        onSecondaryAction = secondaryAction,
                    )
                }
            }

            items.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = (bottomPadding - 16.dp).coerceAtLeast(0.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    GlassStatusCard(
                        icon = Icons.Rounded.Language,
                        title = emptyTitle,
                        subtitle = emptySubtitle,
                        primaryActionLabel = "打开原网页",
                        onPrimaryAction = onOpenWeb,
                        secondaryActionLabel = "重试",
                        onSecondaryAction = onRefresh,
                    )
                }
            }

            else -> {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag(listTag),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 4.dp,
                        bottom = bottomPadding,
                    ),
                ) {
                    val totalCount = items.size
                    itemsIndexed(
                        items = items,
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

                    if (isLoadingMore) {
                        item(key = "${listTag}_loading_more") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 18.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.2.dp,
                                    color = glass.inkSecondary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
