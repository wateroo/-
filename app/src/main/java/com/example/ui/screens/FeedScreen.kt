package com.example.ui.screens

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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.FeedTab
import com.example.data.model.ThreadSummary
import com.example.data.remote.DiscuzUrls
import com.example.ui.components.GlassIconButton
import com.example.ui.components.GlassSegmentedControl
import com.example.ui.components.GlassStatusCard
import com.example.ui.components.IosGroupedListItem
import com.example.ui.components.ShimmerThreadSkeleton
import com.example.ui.components.ThreadSummaryRow
import com.example.ui.theme.EnshanGlass

data class FeedUiState(
    val activeTab: FeedTab = FeedTab.HOT,
    val items: List<ThreadSummary> = emptyList(),
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val currentPage: Int = 1,
    val hasNextPage: Boolean = false,
    val errorMessage: String? = null,
    val errorUrl: String = "",
    val isChallenge: Boolean = false,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedScreen(
    state: FeedUiState,
    onSelectTab: (FeedTab) -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenThread: (ThreadSummary) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenWeb: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = EnshanGlass.palette
    val listState = rememberLazyListState()
    val tabs = FeedTab.entries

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
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Authentic iOS Large Title Navigation Header
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "恩山无线",
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.6).sp,
                    color = glass.inkPrimary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    GlassIconButton(
                        icon = Icons.Rounded.Language,
                        contentDescription = "打开原网页",
                        onClick = { onOpenWeb(DiscuzUrls.canonicalFeedUrl(state.activeTab, 1)) },
                        modifier = Modifier.testTag("feed_web_button"),
                    )
                    GlassIconButton(
                        icon = Icons.Rounded.Refresh,
                        contentDescription = "刷新",
                        onClick = onRefresh,
                        modifier = Modifier.testTag("feed_refresh_button"),
                    )
                }
            }

            Spacer(Modifier.height(2.dp))

            // Authentic iOS Search Bar button (38dp visual pill inside 48dp touch target)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("feed_search_button")
                    .clickable(onClick = onOpenSearch),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(if (glass.isDark) Color(0x3D767680) else Color(0x1F767680))
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = glass.inkTertiary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "搜索固件、路由器型号、教程",
                        fontSize = 15.sp,
                        color = glass.inkTertiary,
                    )
                }
            }

            GlassSegmentedControl(
                options = tabs.map { it.label },
                selectedIndex = tabs.indexOf(state.activeTab).coerceAtLeast(0),
                onSelected = { idx -> onSelectTab(tabs[idx]) },
                modifier = Modifier.fillMaxWidth(),
                tagPrefix = "feed_tab",
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 760.dp)
                .fillMaxWidth(),
        ) {
            PullToRefreshBox(
                isRefreshing = state.isRefreshing,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    state.isLoading && state.items.isEmpty() -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 110.dp),
                        ) {
                            item { ShimmerThreadSkeleton(count = 7) }
                        }
                    }

                    state.errorMessage != null && state.items.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(bottom = 100.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            GlassStatusCard(
                                icon = if (state.isChallenge) Icons.Rounded.Language else Icons.Rounded.WifiOff,
                                title = if (state.isChallenge) "需要完成网页验证" else "暂时无法加载帖子流",
                                subtitle = state.errorMessage,
                                primaryActionLabel = if (state.isChallenge) "去原网页验证" else "重试",
                                onPrimaryAction = {
                                    if (state.isChallenge) {
                                        onOpenWeb(state.errorUrl.ifBlank { DiscuzUrls.BASE_ORIGIN + "/" })
                                    } else {
                                        onRefresh()
                                    }
                                },
                                secondaryActionLabel = if (state.isChallenge) "重试" else "原网页浏览",
                                onSecondaryAction = {
                                    if (state.isChallenge) {
                                        onRefresh()
                                    } else {
                                        onOpenWeb(state.errorUrl.ifBlank { DiscuzUrls.BASE_ORIGIN + "/" })
                                    }
                                },
                            )
                        }
                    }

                    else -> {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("feed_list"),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 8.dp,
                                bottom = 108.dp,
                            ),
                        ) {
                            if (state.items.isNotEmpty()) {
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
                            }

                            if (state.isLoadingMore) {
                                item(key = "loading_more") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 18.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(24.dp),
                                            strokeWidth = 2.2.dp,
                                            color = glass.inkSecondary,
                                        )
                                    }
                                }
                            } else if (!state.isLoading && state.items.isEmpty()) {
                                item(key = "empty_feed") {
                                    GlassStatusCard(
                                        icon = Icons.Rounded.Language,
                                        title = "当前导读暂无帖子",
                                        subtitle = "你可以下拉刷新或切换到原网页查看论坛实时内容。",
                                        primaryActionLabel = "刷新",
                                        onPrimaryAction = onRefresh,
                                        secondaryActionLabel = "打开原网页",
                                        onSecondaryAction = {
                                            onOpenWeb(DiscuzUrls.BASE_ORIGIN + "/")
                                        },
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
