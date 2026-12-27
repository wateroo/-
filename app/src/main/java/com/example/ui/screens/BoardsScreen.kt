package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.UnfoldLess
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ForumBoard
import com.example.data.remote.DiscuzUrls
import com.example.ui.components.EmbeddedForumWebView
import com.example.ui.components.GlassIconButton
import com.example.ui.components.GlassSegmentedControl
import com.example.ui.components.GlassStatusCard
import com.example.ui.components.IosGroupedContainer
import com.example.ui.components.IosHairlineDivider
import com.example.ui.components.IosSearchField
import com.example.ui.theme.EnshanGlass
import com.example.ui.theme.JetBrainsMonoFontFamily

data class BoardsUiState(
    val boards: List<ForumBoard> = emptyList(),
    val collapsedGroups: Set<String> = emptySet(),
    val isSyncing: Boolean = false,
    val errorMessage: String? = null,
    val isChallenge: Boolean = false,
)

internal data class BoardStatMetric(
    val label: String,
    val isToday: Boolean = false,
    val hasPositiveValue: Boolean = false,
)

private val TOTAL_POSTS_STAT_REGEX = Regex("""(?:总?帖数)\s*[:：]?\s*([0-9]+(?:\.[0-9]+)?[万千亿kKmM]?)""")
private val TOPIC_STAT_REGEX = Regex("""主题\s*[:：]?\s*([0-9]+(?:\.[0-9]+)?[万千亿kKmM]?)""")
private val TODAY_STAT_REGEX = Regex("""今日\s*[:：]?\s*([0-9]+(?:\.[0-9]+)?[万千亿kKmM]?)""")

internal fun parseBoardStats(summary: String): List<BoardStatMetric> {
    val trimmed = summary.trim()
    if (trimmed.isEmpty()) return emptyList()

    val metrics = mutableListOf<BoardStatMetric>()
    TOTAL_POSTS_STAT_REGEX.find(trimmed)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }?.let { count ->
        metrics.add(BoardStatMetric(label = "总帖 $count", isToday = false))
    }
    TOPIC_STAT_REGEX.find(trimmed)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }?.let { count ->
        metrics.add(BoardStatMetric(label = "主题 $count", isToday = false))
    }
    TODAY_STAT_REGEX.find(trimmed)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }?.let { count ->
        val positive = count != "0" && count != "0.0"
        metrics.add(
            BoardStatMetric(
                label = if (positive) "今日 +$count" else "今日 0",
                isToday = true,
                hasPositiveValue = positive,
            ),
        )
    }
    return metrics
}

@Composable
fun BoardsScreen(
    state: BoardsUiState,
    fontSizePercent: Int = 100,
    enhanceWebCss: Boolean = true,
    onSync: () -> Unit,
    onTogglePin: (ForumBoard) -> Unit,
    onToggleGroupCollapsed: (String) -> Unit = {},
    onSetAllGroupsCollapsed: (Set<String>, Boolean) -> Unit = { _, _ -> },
    onOpenBoard: (ForumBoard) -> Unit,
    onOpenBoardById: (fid: String, name: String) -> Unit = { _, _ -> },
    onOpenThreadById: (tid: String, title: String) -> Unit = { _, _ -> },
    onBoardsExtracted: (List<ForumBoard>) -> Unit = {},
    onOpenWeb: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = EnshanGlass.palette
    var filterQuery by remember { mutableStateOf("") }
    // 0 = native directory list, 1 = live embedded themed web view (opened explicitly by user)
    var displayMode by remember { mutableIntStateOf(0) }

    val filtered = remember(state.boards, filterQuery) {
        val q = filterQuery.trim()
        if (q.isEmpty()) state.boards
        else state.boards.filter {
            it.name.contains(q, ignoreCase = true) || it.groupName.contains(q, ignoreCase = true)
        }
    }

    val pinnedBoards = remember(filtered) { filtered.filter { it.isPinned } }
    val groupedBoards = remember(filtered) {
        filtered.filterNot { it.isPinned }.groupBy { it.groupName }
    }
    val collapsibleGroupKeys = remember(pinnedBoards, groupedBoards) {
        buildSet {
            if (pinnedBoards.isNotEmpty()) add(PINNED_SECTION_KEY)
            addAll(groupedBoards.keys)
        }
    }
    val allCollapsed = collapsibleGroupKeys.isNotEmpty() &&
        collapsibleGroupKeys.all { it in state.collapsedGroups }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Authentic iOS Large Navigation Header
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = 6.dp, bottom = 4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "板块目录",
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.6).sp,
                    color = glass.inkPrimary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (displayMode == 0 && collapsibleGroupKeys.size > 1 && filterQuery.isBlank()) {
                        GlassIconButton(
                            icon = if (allCollapsed) Icons.Rounded.UnfoldMore else Icons.Rounded.UnfoldLess,
                            contentDescription = if (allCollapsed) "展开全部分类" else "折叠全部分类",
                            onClick = { onSetAllGroupsCollapsed(collapsibleGroupKeys, !allCollapsed) },
                            modifier = Modifier.testTag("boards_collapse_all_button"),
                        )
                    }
                    GlassIconButton(
                        icon = Icons.Rounded.Language,
                        contentDescription = "在原网页查看板块",
                        onClick = { onOpenWeb(DiscuzUrls.BOARD_LIST_URL) },
                    )
                    if (state.isSyncing) {
                        Box(
                            modifier = Modifier.size(48.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.2.dp,
                                color = glass.inkPrimary,
                            )
                        }
                    } else {
                        GlassIconButton(
                            icon = Icons.Rounded.Sync,
                            contentDescription = "同步板块",
                            onClick = onSync,
                            modifier = Modifier.testTag("boards_sync_button"),
                        )
                    }
                }
            }

            GlassSegmentedControl(
                options = listOf(
                    if (state.boards.isNotEmpty()) "目录 (${state.boards.size})" else "目录",
                    "网页",
                ),
                selectedIndex = displayMode,
                onSelected = { displayMode = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 2.dp),
                tagPrefix = "boards_mode",
            )

            if (displayMode == 0) {
                IosSearchField(
                    value = filterQuery,
                    onValueChange = { filterQuery = it },
                    placeholder = "筛选板块（OpenWrt、软路由、小米）",
                    inputModifier = Modifier.testTag("boards_filter_input"),
                )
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
                    url = DiscuzUrls.BOARD_LIST_URL,
                    fontSizePercent = fontSizePercent,
                    enhanceWebCss = enhanceWebCss,
                    harvestBoards = true,
                    onBoardsExtracted = onBoardsExtracted,
                    onOpenBoardLink = onOpenBoardById,
                    onOpenThreadLink = onOpenThreadById,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 84.dp),
                )
            } else if (state.boards.isEmpty() && !state.isSyncing) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 100.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    GlassStatusCard(
                        icon = Icons.Rounded.Forum,
                        title = if (state.isChallenge) "已支持网页直览" else "尚未同步板块目录",
                        subtitle = state.errorMessage
                            ?: "从实时论坛首页提取最新板块结构并缓存至本地。",
                        primaryActionLabel = "切换网页浏览",
                        onPrimaryAction = { displayMode = 1 },
                        secondaryActionLabel = "重试原生同步",
                        onSecondaryAction = onSync,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("boards_list"),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 2.dp,
                        bottom = 112.dp,
                    ),
                ) {
                    if (pinnedBoards.isNotEmpty()) {
                        item(key = "section_pinned") {
                            val isPinnedCollapsed = filterQuery.isBlank() &&
                                PINNED_SECTION_KEY in state.collapsedGroups
                            Column(modifier = Modifier.fillMaxWidth()) {
                                CollapsibleBoardSectionHeader(
                                    title = "已置顶",
                                    count = pinnedBoards.size,
                                    isCollapsed = isPinnedCollapsed,
                                    titleColor = glass.pinColor,
                                    sectionKey = PINNED_SECTION_KEY,
                                    onToggle = { onToggleGroupCollapsed(PINNED_SECTION_KEY) },
                                )
                                AnimatedVisibility(
                                    visible = !isPinnedCollapsed,
                                    enter = expandVertically(animationSpec = tween(220)) + fadeIn(animationSpec = tween(180)),
                                    exit = shrinkVertically(animationSpec = tween(200)) + fadeOut(animationSpec = tween(150)),
                                ) {
                                    IosGroupedContainer {
                                        pinnedBoards.forEachIndexed { idx, board ->
                                            BoardRowItem(
                                                board = board,
                                                onClick = { onOpenBoard(board) },
                                                onTogglePin = { onTogglePin(board) },
                                            )
                                            if (idx < pinnedBoards.lastIndex) {
                                                IosHairlineDivider(startIndent = 58.dp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    groupedBoards.forEach { (group, boardsInGroup) ->
                        item(key = "group_$group") {
                            val isCollapsed = filterQuery.isBlank() && group in state.collapsedGroups
                            Column(modifier = Modifier.fillMaxWidth()) {
                                CollapsibleBoardSectionHeader(
                                    title = group,
                                    count = boardsInGroup.size,
                                    isCollapsed = isCollapsed,
                                    sectionKey = group,
                                    onToggle = { onToggleGroupCollapsed(group) },
                                )
                                AnimatedVisibility(
                                    visible = !isCollapsed,
                                    enter = expandVertically(animationSpec = tween(220)) + fadeIn(animationSpec = tween(180)),
                                    exit = shrinkVertically(animationSpec = tween(200)) + fadeOut(animationSpec = tween(150)),
                                ) {
                                    IosGroupedContainer {
                                        boardsInGroup.forEachIndexed { idx, board ->
                                            BoardRowItem(
                                                board = board,
                                                onClick = { onOpenBoard(board) },
                                                onTogglePin = { onTogglePin(board) },
                                            )
                                            if (idx < boardsInGroup.lastIndex) {
                                                IosHairlineDivider(startIndent = 58.dp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (state.boards.isNotEmpty()) {
                        item(key = "boards_footer") {
                            Text(
                                text = "已同步 ${state.boards.size} 个实时论坛板块",
                                fontSize = 12.sp,
                                color = glass.inkTertiary,
                                modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 8.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

private const val PINNED_SECTION_KEY = "__PINNED__"

@Composable
private fun CollapsibleBoardSectionHeader(
    title: String,
    count: Int,
    isCollapsed: Boolean,
    sectionKey: String,
    onToggle: () -> Unit,
    titleColor: Color? = null,
) {
    val glass = EnshanGlass.palette
    val arrowRotation by animateFloatAsState(
        targetValue = if (isCollapsed) -90f else 0f,
        animationSpec = tween(durationMillis = 200),
        label = "board_group_chevron",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onToggle)
            .testTag("board_section_header_$sectionKey")
            .padding(start = 12.dp, end = 8.dp, top = 10.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = titleColor ?: glass.inkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = "$count",
            fontSize = 11.5.sp,
            fontFamily = JetBrainsMonoFontFamily,
            color = glass.inkTertiary,
        )
        Spacer(Modifier.weight(1f))
        Icon(
            imageVector = Icons.Rounded.KeyboardArrowDown,
            contentDescription = if (isCollapsed) "展开 $title" else "折叠 $title",
            tint = glass.inkTertiary,
            modifier = Modifier
                .size(18.dp)
                .rotate(arrowRotation),
        )
    }
}

@Composable
private fun BoardRowItem(
    board: ForumBoard,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
) {
    val glass = EnshanGlass.palette
    val stats = remember(board.summary) { parseBoardStats(board.summary) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("board_card_${board.fid}")
            .clickable(onClick = onClick)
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
                imageVector = Icons.Rounded.Router,
                contentDescription = null,
                tint = glass.inkPrimary,
                modifier = Modifier.size(17.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = board.name,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Medium,
                color = glass.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (stats.isNotEmpty()) {
                Spacer(Modifier.height(5.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    stats.forEach { metric ->
                        val bg = if (metric.isToday && metric.hasPositiveValue) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.11f)
                        } else {
                            glass.inkPrimary.copy(alpha = 0.055f)
                        }
                        val fg = if (metric.isToday && metric.hasPositiveValue) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            glass.inkTertiary
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(bg)
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = metric.label,
                                fontSize = 11.5.sp,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = if (metric.isToday && metric.hasPositiveValue) FontWeight.Medium else FontWeight.Normal,
                                color = fg,
                                maxLines = 1,
                            )
                        }
                    }
                }
            } else if (board.summary.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = board.summary,
                    fontSize = 12.sp,
                    color = glass.inkTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        IconButton(
            onClick = onTogglePin,
            modifier = Modifier.testTag("pin_board_${board.fid}"),
        ) {
            Icon(
                imageVector = if (board.isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                contentDescription = if (board.isPinned) "取消置顶" else "置顶板块",
                tint = if (board.isPinned) glass.pinColor else glass.inkTertiary,
                modifier = Modifier.size(18.dp),
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = if (glass.isDark) Color(0xFF5A5A5E) else Color(0xFFC7C7CC),
            modifier = Modifier
                .padding(end = 8.dp)
                .size(19.dp),
        )
    }
}
