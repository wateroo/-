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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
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
import com.example.data.model.ForumBoard
import com.example.data.remote.DiscuzUrls
import com.example.ui.components.EmbeddedForumWebView
import com.example.ui.components.GlassIconButton
import com.example.ui.components.GlassSegmentedControl
import com.example.ui.components.GlassStatusCard
import com.example.ui.components.IosGroupedContainer
import com.example.ui.components.IosHairlineDivider
import com.example.ui.components.IosSearchField
import com.example.ui.components.IosSectionHeader
import com.example.ui.theme.EnshanGlass

data class BoardsUiState(
    val boards: List<ForumBoard> = emptyList(),
    val isSyncing: Boolean = false,
    val errorMessage: String? = null,
    val isChallenge: Boolean = false,
)

@Composable
fun BoardsScreen(
    state: BoardsUiState,
    fontSizePercent: Int = 100,
    enhanceWebCss: Boolean = true,
    onSync: () -> Unit,
    onTogglePin: (ForumBoard) -> Unit,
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
                            IosSectionHeader(title = "已置顶", color = glass.pinColor)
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

                    groupedBoards.forEach { (group, boardsInGroup) ->
                        item(key = "group_$group") {
                            IosSectionHeader(title = group)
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

@Composable
private fun BoardRowItem(
    board: ForumBoard,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
) {
    val glass = EnshanGlass.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("board_card_${board.fid}")
            .clickable(onClick = onClick)
            .padding(start = 16.dp, end = 4.dp, top = 9.dp, bottom = 9.dp),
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
                fontSize = 16.sp,
                fontWeight = FontWeight.Normal,
                color = glass.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (board.summary.isNotBlank()) {
                Spacer(Modifier.height(1.dp))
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
