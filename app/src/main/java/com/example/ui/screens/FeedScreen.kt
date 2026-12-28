package com.example.ui.screens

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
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
import com.example.ui.components.ThreadListContent
import com.example.ui.theme.EnshanGlass

@Immutable
data class FeedUiState(
    val activeTab: FeedTab = FeedTab.NEW_THREAD,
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
    val tabs = FeedTab.entries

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
                    text = "无线助手",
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
            ThreadListContent(
                items = state.items,
                isLoading = state.isLoading,
                isRefreshing = state.isRefreshing,
                isLoadingMore = state.isLoadingMore,
                hasNextPage = state.hasNextPage,
                errorMessage = state.errorMessage,
                isChallenge = state.isChallenge,
                emptyTitle = "当前导读暂无帖子",
                emptySubtitle = "你可以下拉刷新或切换到原网页查看论坛实时内容。",
                listTag = "feed_list",
                resetScrollKey = state.activeTab,
                bottomPadding = 108.dp,
                onRefresh = onRefresh,
                onLoadMore = onLoadMore,
                onOpenThread = onOpenThread,
                onOpenWeb = {
                    onOpenWeb(
                        state.errorUrl.ifBlank { DiscuzUrls.canonicalFeedUrl(state.activeTab, 1) },
                    )
                },
            )
        }
    }
}
