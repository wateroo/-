package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.SearchHistoryEntity
import com.example.data.model.ThreadSummary
import com.example.data.remote.DiscuzUrls
import com.example.ui.components.GlassIconButton
import com.example.ui.components.GlassStatusCard
import com.example.ui.components.IosGroupedContainer
import com.example.ui.components.IosGroupedListItem
import com.example.ui.components.IosListRow
import com.example.ui.components.IosSearchField
import com.example.ui.components.IosSectionHeader
import com.example.ui.components.ShimmerThreadSkeleton
import com.example.ui.components.ThreadSummaryRow
import com.example.ui.theme.EnshanGlass

data class SearchUiState(
    val query: String = "",
    val hasSearched: Boolean = false,
    val isLoading: Boolean = false,
    val results: List<ThreadSummary> = emptyList(),
    val errorMessage: String? = null,
    val isChallenge: Boolean = false,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    state: SearchUiState,
    recentQueries: List<SearchHistoryEntity>,
    onQueryChange: (String) -> Unit,
    onSubmitSearch: (String) -> Unit,
    onClearHistory: () -> Unit,
    onBack: () -> Unit,
    onOpenThread: (ThreadSummary) -> Unit,
    onOpenWeb: (String) -> Unit,
) {
    BackHandler { onBack() }
    val glass = EnshanGlass.palette
    val suggestedTopics = listOf("OpenWrt", "ImmortalWrt", "软路由", "AX6000", "光猫", "N1", "Padavan", "IPv6")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Authentic iOS search header
        Row(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            GlassIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "返回",
                onClick = onBack,
            )
            IosSearchField(
                value = state.query,
                onValueChange = onQueryChange,
                placeholder = "搜索固件、型号、教程...",
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSubmitSearch(state.query) }),
                inputModifier = Modifier.testTag("search_query_input"),
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = { onSubmitSearch(state.query) },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .height(48.dp)
                    .testTag("search_submit_button"),
            ) {
                Text(
                    text = "搜索",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = glass.inkPrimary,
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 760.dp)
                .fillMaxWidth(),
        ) {
            when {
                state.isLoading -> {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        item { ShimmerThreadSkeleton(count = 6) }
                    }
                }

                !state.hasSearched -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    ) {
                        if (recentQueries.isNotEmpty()) {
                            item(key = "recent_queries") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    IosSectionHeader(
                                        title = "最近搜索",
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(
                                        onClick = onClearHistory,
                                        modifier = Modifier.height(48.dp),
                                    ) {
                                        Text(
                                            text = "清空",
                                            fontSize = 13.sp,
                                            color = glass.inkSecondary,
                                        )
                                    }
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 4.dp),
                                ) {
                                    recentQueries.forEach { rec ->
                                        IosKeywordChip(
                                            label = rec.query,
                                            onClick = {
                                                onQueryChange(rec.query)
                                                onSubmitSearch(rec.query)
                                            },
                                        )
                                    }
                                }
                            }
                        }

                        item(key = "suggested_topics") {
                            IosSectionHeader(title = "常用关键词")
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(horizontal = 4.dp),
                            ) {
                                suggestedTopics.forEach { topic ->
                                    IosKeywordChip(
                                        label = topic,
                                        onClick = {
                                            onQueryChange(topic)
                                            onSubmitSearch(topic)
                                        },
                                    )
                                }
                            }
                        }

                        item(key = "web_search_row") {
                            Spacer(Modifier.height(16.dp))
                            IosGroupedContainer {
                                IosListRow(
                                    title = "打开论坛原网页高级搜索",
                                    icon = Icons.Rounded.Language,
                                    onClick = { onOpenWeb(DiscuzUrls.SEARCH_WEB_URL) },
                                )
                            }
                        }
                    }
                }

                state.errorMessage != null -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        GlassStatusCard(
                            icon = Icons.Rounded.Language,
                            title = if (state.isChallenge) "搜索需要完成网页验证" else "搜索未能完成",
                            subtitle = state.errorMessage,
                            primaryActionLabel = "在原网页中搜索",
                            onPrimaryAction = {
                                onOpenWeb(DiscuzUrls.searchUrl(state.query.trim(), 1))
                            },
                            secondaryActionLabel = "重试",
                            onSecondaryAction = { onSubmitSearch(state.query) },
                        )
                    }
                }

                state.results.isEmpty() -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        GlassStatusCard(
                            icon = Icons.Rounded.Search,
                            title = "未检索到相关结果",
                            subtitle = "部分搜索需登录后进行，或可尝试原网页高级搜索。",
                            primaryActionLabel = "打开原网页搜索",
                            onPrimaryAction = {
                                onOpenWeb(DiscuzUrls.searchUrl(state.query.trim(), 1))
                            },
                        )
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 36.dp),
                    ) {
                        item(key = "search_results_header") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "共 ${state.results.size} 条结果",
                                    fontSize = 13.sp,
                                    color = glass.inkSecondary,
                                    modifier = Modifier.padding(start = 16.dp, top = 10.dp, bottom = 6.dp),
                                )
                                TextButton(
                                    onClick = { onOpenWeb(DiscuzUrls.searchUrl(state.query.trim(), 1)) },
                                    modifier = Modifier.height(48.dp),
                                ) {
                                    Text(
                                        text = "原网页查看",
                                        fontSize = 13.sp,
                                        color = glass.inkPrimary,
                                    )
                                }
                            }
                        }
                        val totalResults = state.results.size
                        itemsIndexed(
                            items = state.results,
                            key = { _, thread -> thread.tid },
                            contentType = { _, _ -> "thread_row" },
                        ) { idx, thread ->
                            IosGroupedListItem(
                                index = idx,
                                totalCount = totalResults,
                            ) {
                                ThreadSummaryRow(
                                    thread = thread,
                                    onClick = { onOpenThread(thread) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IosKeywordChip(
    label: String,
    onClick: () -> Unit,
) {
    val glass = EnshanGlass.palette
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(48.dp)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(if (glass.isDark) Color(0xFF1C1C1E) else Color.White)
                .padding(horizontal = 13.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = glass.inkPrimary,
            )
        }
    }
}
