package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.data.model.PostBlock
import com.example.data.model.PostFloor
import com.example.data.model.ThemeMode
import com.example.data.model.ThreadDetail
import com.example.data.model.UserPreferences
import com.example.data.remote.DiscuzUrls
import com.example.data.remote.ThreadResourceExtractor
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassIconButton
import com.example.ui.components.GlassStatusCard
import com.example.ui.components.GlassTagChip
import com.example.ui.components.ImageViewerOverlay
import com.example.ui.components.ShimmerThreadSkeleton
import com.example.ui.components.htmlToAnnotatedString
import com.example.ui.theme.EnshanGlass
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

data class ThreadReaderUiState(
    val tid: String = "",
    val initialTitle: String = "",
    val detail: ThreadDetail? = null,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val loadedMaxPage: Int = 1,
    val scrollResetKey: Int = 0,
    val isBookmarked: Boolean = false,
    val isOnlyAuthor: Boolean = false,
    val filterAuthorId: String = "",
    val filterAuthorName: String = "",
    val currentPage: Int = 1,
    val savedResumePage: Int = 1,
    val savedResumeFloorIndex: Int = 0,
    val savedResumeLabel: String = "",
    val showResumeBanner: Boolean = false,
    val errorMessage: String? = null,
    val isChallenge: Boolean = false,
    val showReplySheet: Boolean = false,
    val replyQuoteFloor: PostFloor? = null,
    val isSubmittingReply: Boolean = false,
    val replyError: String? = null,
    val replyRequiresLogin: Boolean = false,
    val replyRequiresWebFallback: Boolean = false,
    val commentTargetFloor: PostFloor? = null,
    val isSubmittingComment: Boolean = false,
    val commentError: String? = null,
    val rateTargetFloor: PostFloor? = null,
    val isLoadingRateForm: Boolean = false,
    val isSubmittingRate: Boolean = false,
    val rateForm: com.example.data.model.RateFormInfo? = null,
    val rateError: String? = null,
)

@Composable
fun ThreadReaderScreen(
    state: ThreadReaderUiState,
    preferences: UserPreferences,
    onBack: () -> Unit,
    onReload: () -> Unit,
    onJumpPage: (Int) -> Unit,
    onLoadNextPage: () -> Unit = {},
    onToggleOnlyAuthor: () -> Unit,
    onFilterByAuthor: (String, String) -> Unit = { _, _ -> },
    onOpenUserSpace: (String, String) -> Unit = { _, _ -> },
    onToggleBookmark: () -> Unit,
    onRecommendThread: () -> Unit = {},
    onCloudFavoriteThread: () -> Unit = {},
    onBookmarkFloor: (PostFloor) -> Unit = {},
    onOpenComment: (PostFloor) -> Unit = {},
    onDismissComment: () -> Unit = {},
    onSubmitComment: (String) -> Unit = {},
    onOpenRate: (PostFloor) -> Unit = {},
    onDismissRate: () -> Unit = {},
    onSubmitRate: (Map<String, String>, String) -> Unit = { _, _ -> },
    onSubmitPollVote: (List<String>) -> Unit = {},
    onOpenReply: (PostFloor?) -> Unit = {},
    onDismissReply: () -> Unit = {},
    onClearReplyQuote: () -> Unit = {},
    onSubmitReply: (String) -> Unit = {},
    onOpenWeb: (String, String) -> Unit,
    onCopyText: (String, String) -> Unit,
    onShareLink: (String, String) -> Unit,
    onOpenExternal: (String) -> Unit,
    onSaveProgress: (Int, Int, String) -> Unit,
    onDismissResumeBanner: () -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onFontSizeChange: (Int) -> Unit,
    onLineHeightChange: (Float) -> Unit,
) {
    val glass = EnshanGlass.palette
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    var showSettingsSheet by remember { mutableStateOf(false) }
    var showPageSheet by remember { mutableStateOf(false) }
    var showResourcesSheet by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var viewerImageIndex by remember { mutableStateOf<Int?>(null) }
    val extractedResources = remember(state.detail) { ThreadResourceExtractor.extract(state.detail) }

    // Auto-hide floating glass bars when scrolling down, show immediately on scroll up
    var barsVisible by remember { mutableStateOf(true) }
    var lastIndex by remember { mutableIntStateOf(0) }
    var lastScrollOffset by remember { mutableIntStateOf(0) }

    LaunchedEffect(listState) {
        snapshotFlow {
            listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
        }
            .distinctUntilChanged()
            .collect { (idx, off) ->
                if (idx == 0 && off < 120) {
                    barsVisible = true
                } else if (idx > lastIndex || (idx == lastIndex && off > lastScrollOffset + 24)) {
                    barsVisible = false
                } else if (idx < lastIndex || (idx == lastIndex && off < lastScrollOffset - 24)) {
                    barsVisible = true
                }
                lastIndex = idx
                lastScrollOffset = off
            }
    }

    // Persist reading position as the user reads through floors
    val currentFloorIndex by remember {
        derivedStateOf { (listState.firstVisibleItemIndex - 1).coerceAtLeast(0) }
    }
    LaunchedEffect(currentFloorIndex, state.detail) {
        val detail = state.detail ?: return@LaunchedEffect
        val floor = detail.posts.getOrNull(currentFloorIndex) ?: return@LaunchedEffect
        onSaveProgress(detail.currentPage, currentFloorIndex, floor.floorLabel)
    }

    // Reset scroll to top only on explicit page jump / reload / filter change (not on auto-append)
    LaunchedEffect(state.scrollResetKey) {
        if (state.scrollResetKey > 0) {
            listState.scrollToItem(0)
            barsVisible = true
        }
    }

    // Automatic infinite scroll pagination when approaching bottom of thread
    val shouldLoadMore by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val total = info.totalItemsCount
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && lastVisible >= total - 4
        }
    }
    LaunchedEffect(shouldLoadMore, state.detail, state.isLoading, state.isLoadingMore, state.loadedMaxPage) {
        val totalPages = state.detail?.totalPages ?: 1
        if (shouldLoadMore && !state.isLoading && !state.isLoadingMore && state.loadedMaxPage < totalPages) {
            onLoadNextPage()
        }
    }

    BackHandler {
        if (viewerImageIndex != null) viewerImageIndex = null
        else onBack()
    }

    val threadUrl = state.detail?.canonicalUrl ?: DiscuzUrls.canonicalThreadUrl(state.tid)
    val threadTitle = state.detail?.title ?: state.initialTitle.ifBlank { "恩山帖子" }

    Box(modifier = Modifier.fillMaxSize()) {
        // Content layer
        Box(
            modifier = Modifier
                .fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
        ) {
            when {
                state.isLoading && state.detail == null -> {
                    LazyColumn(
                        modifier = Modifier
                            .widthIn(max = 780.dp)
                            .fillMaxSize(),
                        contentPadding = PaddingValues(top = 86.dp, bottom = 120.dp),
                    ) {
                        item { ShimmerThreadSkeleton(count = 4) }
                    }
                }

                state.errorMessage != null && state.detail == null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = 64.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        GlassStatusCard(
                            icon = if (state.isChallenge) Icons.Rounded.Language else Icons.Rounded.Lock,
                            title = if (state.isChallenge) "该帖需完成网页验证" else "暂时无法解析帖子",
                            subtitle = state.errorMessage,
                            primaryActionLabel = "切换原网页阅读",
                            onPrimaryAction = {
                                onOpenWeb(
                                    DiscuzUrls.threadUrl(state.tid, state.currentPage, null),
                                    threadTitle,
                                )
                            },
                            secondaryActionLabel = "重试",
                            onSecondaryAction = onReload,
                        )
                    }
                }

                else -> {
                    val detail = state.detail
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .widthIn(max = 780.dp)
                            .fillMaxSize()
                            .testTag("reader_list"),
                        contentPadding = PaddingValues(
                            start = 14.dp,
                            end = 14.dp,
                            top = 104.dp,
                            bottom = 124.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        // Title Header Card
                        item(key = "thread_header") {
                            GlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                strong = false,
                            ) {
                                Column(modifier = Modifier.padding(18.dp)) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        if (!detail?.boardName.isNullOrBlank()) {
                                            GlassTagChip(label = detail?.boardName.orEmpty())
                                        }
                                        if (state.filterAuthorId.isNotBlank()) {
                                            GlassTagChip(
                                                label = if (state.isOnlyAuthor) "只看楼主" else "只看：${state.filterAuthorName}",
                                                containerColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f),
                                                contentColor = MaterialTheme.colorScheme.secondary,
                                            )
                                        }
                                        if (!detail?.rewardText.isNullOrBlank()) {
                                            GlassTagChip(
                                                label = detail?.rewardText.orEmpty(),
                                                containerColor = glass.pinColor.copy(alpha = 0.18f),
                                                contentColor = glass.pinColor,
                                            )
                                        }
                                        Spacer(Modifier.weight(1f))
                                        Text(
                                            text = "P${detail?.currentPage ?: state.currentPage}/${detail?.totalPages ?: 1}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                            color = glass.inkTertiary,
                                        )
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    SelectionContainer {
                                        Text(
                                            text = threadTitle,
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = glass.inkPrimary,
                                        )
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Surface(
                                            onClick = onRecommendThread,
                                            shape = CircleShape,
                                            color = glass.inkPrimary.copy(alpha = 0.06f),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Icon(
                                                    Icons.Outlined.ThumbUp,
                                                    contentDescription = "点赞支持",
                                                    tint = glass.inkSecondary,
                                                    modifier = Modifier.size(14.dp),
                                                )
                                                Text(
                                                    text = if ((detail?.recommendCount ?: 0) > 0) "赞 ${detail?.recommendCount}" else "点赞",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = glass.inkSecondary,
                                                )
                                            }
                                        }
                                        Surface(
                                            onClick = onCloudFavoriteThread,
                                            shape = CircleShape,
                                            color = glass.inkPrimary.copy(alpha = 0.06f),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Icon(
                                                    Icons.Outlined.CloudDone,
                                                    contentDescription = "云端收藏",
                                                    tint = glass.inkSecondary,
                                                    modifier = Modifier.size(14.dp),
                                                )
                                                Text(
                                                    text = "云收藏",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = glass.inkSecondary,
                                                )
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(12.dp))
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        OutlinedButton(
                                            onClick = { onCopyText(threadUrl, "帖子链接已复制，可发送到电脑打开") },
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(0.75.dp, glass.subtleBorder),
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                            modifier = Modifier.height(48.dp),
                                        ) {
                                            Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(5.dp))
                                            Text("复制链接", style = MaterialTheme.typography.labelMedium)
                                        }
                                        OutlinedButton(
                                            onClick = { onShareLink(threadTitle, threadUrl) },
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(0.75.dp, glass.subtleBorder),
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                            modifier = Modifier.height(48.dp),
                                        ) {
                                            Icon(Icons.Rounded.Share, null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(5.dp))
                                            Text("发给电脑", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                            }
                        }

                        // Resume reading banner if user previously read further down
                        if (state.showResumeBanner) {
                            item(key = "resume_banner") {
                                GlassCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = CircleShape,
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            Icons.Rounded.History,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "上次读到第 ${state.savedResumePage} 页 ${state.savedResumeLabel}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = glass.inkPrimary,
                                            modifier = Modifier.weight(1f),
                                        )
                                        TextButton(
                                            onClick = {
                                                onDismissResumeBanner()
                                                if (state.savedResumePage != state.currentPage) {
                                                    onJumpPage(state.savedResumePage)
                                                } else {
                                                    scope.launch {
                                                        listState.animateScrollToItem(state.savedResumeFloorIndex + 1)
                                                    }
                                                }
                                            },
                                        ) {
                                            Text("继续阅读")
                                        }
                                    }
                                }
                            }
                        }

                        if (detail != null && detail.requiresWebFallback) {
                            item(key = "web_fallback_notice") {
                                GlassStatusCard(
                                    icon = Icons.Rounded.Language,
                                    title = "建议切换原网页查看",
                                    subtitle = detail.fallbackReason.ifBlank { "此帖子包含特殊交互内容" },
                                    primaryActionLabel = "切换原网页",
                                    onPrimaryAction = {
                                        onOpenWeb(
                                            DiscuzUrls.threadUrl(state.tid, state.currentPage, null),
                                            threadTitle,
                                        )
                                    },
                                    secondaryActionLabel = "重试解析",
                                    onSecondaryAction = onReload,
                                )
                            }
                        }

                        // Native Poll Card (when thread includes a Discuz! poll)
                        if (detail != null && detail.isPoll && detail.pollOptions.isNotEmpty()) {
                            item(key = "thread_poll") {
                                var selectedIds by remember(detail.tid, detail.pollOptions) { mutableStateOf(emptySet<String>()) }
                                GlassCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(16.dp),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = if (detail.pollIsMultiple) "多选投票" else "单选投票",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = glass.inkPrimary,
                                            )
                                            TextButton(
                                                onClick = { onOpenWeb(DiscuzUrls.threadUrl(state.tid, 1, null), threadTitle) },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                                modifier = Modifier.height(30.dp),
                                            ) {
                                                Text("原网页投票", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                        detail.pollOptions.forEach { opt ->
                                            val isSelected = opt.id in selectedIds
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(
                                                        if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                                        else glass.quoteBackground,
                                                    )
                                                    .clickable {
                                                        if (!detail.pollCanVote) return@clickable
                                                        selectedIds = if (detail.pollIsMultiple) {
                                                            if (isSelected) selectedIds - opt.id else selectedIds + opt.id
                                                        } else {
                                                            setOf(opt.id)
                                                        }
                                                    }
                                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                ) {
                                                    Text(
                                                        text = (if (isSelected) "● " else "○ ") + opt.label,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = glass.inkPrimary,
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                    if (opt.votes.isNotBlank() || opt.percent > 0f) {
                                                        Text(
                                                            text = "${(opt.percent * 100).toInt()}% ${if (opt.votes.isNotBlank()) "(${opt.votes})" else ""}",
                                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                                            color = glass.inkTertiary,
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        if (detail.pollCanVote) {
                                            Button(
                                                onClick = { onSubmitPollVote(selectedIds.toList()) },
                                                enabled = selectedIds.isNotEmpty(),
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.fillMaxWidth().height(42.dp),
                                            ) {
                                                Text("提交投票", style = MaterialTheme.typography.labelLarge)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        val posts = detail?.posts.orEmpty()
                        itemsIndexed(
                            items = posts,
                            key = { idx, floor -> "${floor.pid}_$idx" },
                        ) { _, floor ->
                            PostFloorCard(
                                floor = floor,
                                preferences = preferences,
                                isFilteredByThisAuthor = state.filterAuthorId.isNotBlank() && state.filterAuthorId == floor.authorId,
                                onImageClick = { imgUrl ->
                                    val idx = detail?.allImageUrls?.indexOf(imgUrl)?.takeIf { it >= 0 } ?: 0
                                    viewerImageIndex = idx
                                },
                                onCopyCode = { code -> onCopyText(code, "代码已复制到剪贴板") },
                                onCopyFloorText = { text -> onCopyText(text, "本楼正文已复制") },
                                onQuoteReply = { onOpenReply(floor) },
                                onOpenUserSpace = {
                                    if (floor.authorId.isNotBlank()) {
                                        onOpenUserSpace(floor.authorId, floor.author)
                                    }
                                },
                                onCommentFloor = { onOpenComment(floor) },
                                onBookmarkFloor = { onBookmarkFloor(floor) },
                                onRateFloor = { onOpenRate(floor) },
                                onToggleFilterAuthor = {
                                    if (floor.authorId.isNotBlank()) {
                                        onFilterByAuthor(floor.authorId, floor.author)
                                    }
                                },
                                onCopyAttachment = { url -> onCopyText(url, "附件链接已复制") },
                                onShareAttachment = { name, url -> onShareLink(name, url) },
                                onOpenExternal = onOpenExternal,
                                onOpenWebReply = { onOpenReply(null) },
                            )
                        }

                        // Auto-pagination footer indicator
                        if (state.isLoadingMore) {
                            item(key = "thread_loading_more") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 18.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "正在自动加载第 ${state.loadedMaxPage + 1} 页...",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = glass.inkTertiary,
                                    )
                                }
                            }
                        } else if (detail != null && detail.totalPages > 1 && state.loadedMaxPage >= detail.totalPages) {
                            item(key = "thread_all_loaded") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 14.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "已加载全部内容（共 ${detail.totalPages} 页）",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = glass.inkTertiary,
                                    )
                                }
                            }
                        }

                        // Inline pagination buttons at end of thread
                        if (detail != null && detail.totalPages > 1) {
                            item(key = "pagination_footer") {
                                GlassCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = CircleShape,
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        TextButton(
                                            enabled = detail.currentPage > 1,
                                            onClick = { onJumpPage(detail.currentPage - 1) },
                                        ) {
                                            Text("上一页")
                                        }
                                        Text(
                                            text = "${detail.currentPage} / ${detail.totalPages}",
                                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                                            color = glass.inkPrimary,
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .clickable { showPageSheet = true }
                                                .padding(horizontal = 12.dp, vertical = 6.dp),
                                        )
                                        TextButton(
                                            enabled = detail.currentPage < detail.totalPages,
                                            onClick = { onJumpPage(detail.currentPage + 1) },
                                        ) {
                                            Text("下一页")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Auto-hiding Floating Glass Top Bar
        AnimatedVisibility(
            visible = barsVisible,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Row(
                modifier = Modifier
                    .widthIn(max = 780.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "返回",
                    onClick = onBack,
                    modifier = Modifier.testTag("reader_back_button"),
                )

                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    GlassIconButton(
                        icon = if (state.isBookmarked) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = if (state.isBookmarked) "取消收藏" else "收藏帖子",
                        onClick = onToggleBookmark,
                        active = state.isBookmarked,
                        modifier = Modifier.testTag("reader_bookmark_button"),
                    )
                    GlassIconButton(
                        icon = Icons.Rounded.Language,
                        contentDescription = "切换原网页视图",
                        onClick = {
                            val authorFilter = if (state.isOnlyAuthor) state.detail?.authorId else null
                            onOpenWeb(
                                DiscuzUrls.threadUrl(state.tid, state.currentPage, authorFilter),
                                threadTitle,
                            )
                        },
                        modifier = Modifier.testTag("reader_open_web_button"),
                    )
                    Box {
                        GlassIconButton(
                            icon = Icons.Rounded.Share,
                            contentDescription = "更多与分享",
                            onClick = { showMoreMenu = true },
                        )
                        DropdownMenu(
                            expanded = showMoreMenu,
                            onDismissRequest = { showMoreMenu = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text("分享到电脑 / 其他应用") },
                                leadingIcon = { Icon(Icons.Rounded.Share, null) },
                                onClick = {
                                    showMoreMenu = false
                                    onShareLink(threadTitle, threadUrl)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("复制帖子链接") },
                                leadingIcon = { Icon(Icons.Rounded.ContentCopy, null) },
                                onClick = {
                                    showMoreMenu = false
                                    onCopyText(threadUrl, "已复制帖子链接")
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("在外部浏览器中打开") },
                                leadingIcon = { Icon(Icons.Outlined.OpenInBrowser, null) },
                                onClick = {
                                    showMoreMenu = false
                                    onOpenExternal(threadUrl)
                                },
                            )
                        }
                    }
                }
            }
        }

        // Auto-hiding Floating Glass Reader Toolbar at Bottom
        AnimatedVisibility(
            visible = barsVisible,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            GlassCard(
                shape = CircleShape,
                strong = true,
                modifier = Modifier.widthIn(max = 520.dp),
            ) {
                val curPage = state.detail?.currentPage ?: state.currentPage
                val totalPages = state.detail?.totalPages ?: 1
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    GlassIconButton(
                        icon = if (state.isOnlyAuthor) Icons.Rounded.Person else Icons.Rounded.PersonOutline,
                        contentDescription = if (state.isOnlyAuthor) "查看全部楼层" else "只看楼主",
                        onClick = onToggleOnlyAuthor,
                        active = state.isOnlyAuthor,
                        modifier = Modifier.testTag("reader_only_author_button"),
                    )
                    GlassIconButton(
                        icon = Icons.Rounded.TextFields,
                        contentDescription = "阅读外观设置",
                        onClick = { showSettingsSheet = true },
                        modifier = Modifier.testTag("reader_settings_button"),
                    )
                    if (extractedResources.isNotEmpty()) {
                        GlassIconButton(
                            icon = Icons.Outlined.CloudDownload,
                            contentDescription = "提取本页资源（${extractedResources.size}）",
                            onClick = { showResourcesSheet = true },
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.testTag("reader_resources_button"),
                        )
                    }
                    if (totalPages > 1) {
                        GlassIconButton(
                            icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = "上一页",
                            onClick = { if (curPage > 1) onJumpPage(curPage - 1) },
                            tint = if (curPage > 1) glass.inkPrimary else glass.inkTertiary.copy(alpha = 0.35f),
                            visualSize = 36.dp,
                        )
                    }
                    // Page pill button
                    Surface(
                        onClick = { showPageSheet = true },
                        shape = CircleShape,
                        color = glass.inkPrimary.copy(alpha = 0.06f),
                        modifier = Modifier
                            .height(44.dp)
                            .testTag("reader_page_pill"),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 12.dp),
                        ) {
                            Text(
                                text = "$curPage/$totalPages",
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = glass.inkPrimary,
                            )
                        }
                    }
                    if (totalPages > 1) {
                        GlassIconButton(
                            icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "下一页",
                            onClick = { if (curPage < totalPages) onJumpPage(curPage + 1) },
                            tint = if (curPage < totalPages) glass.inkPrimary else glass.inkTertiary.copy(alpha = 0.35f),
                            visualSize = 36.dp,
                        )
                    }
                    GlassIconButton(
                        icon = Icons.AutoMirrored.Rounded.Reply,
                        contentDescription = "回复帖子",
                        onClick = { onOpenReply(null) },
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("reader_reply_button"),
                    )
                    GlassIconButton(
                        icon = Icons.Rounded.KeyboardArrowUp,
                        contentDescription = "回到顶部",
                        onClick = {
                            scope.launch { listState.animateScrollToItem(0) }
                        },
                    )
                }
            }
        }

        // Loading overlay spinner when switching page/filter while content already visible
        if (state.isLoading && state.detail != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(CircleShape)
                    .background(glass.glassSurfaceStrong)
                    .padding(16.dp),
            ) {
                CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.6.dp)
            }
        }

        if (showSettingsSheet) {
            ReaderSettingsSheet(
                preferences = preferences,
                onSelectTheme = onSelectTheme,
                onFontSizeChange = onFontSizeChange,
                onLineHeightChange = onLineHeightChange,
                onDismiss = { showSettingsSheet = false },
            )
        }

        if (showPageSheet) {
            PageJumpSheet(
                currentPage = state.detail?.currentPage ?: state.currentPage,
                totalPages = state.detail?.totalPages ?: 1,
                onJump = onJumpPage,
                onDismiss = { showPageSheet = false },
            )
        }

        if (showResourcesSheet) {
            ResourceExtractorSheet(
                resources = extractedResources,
                onCopyText = onCopyText,
                onShareLink = onShareLink,
                onOpenExternal = onOpenExternal,
                onDismiss = { showResourcesSheet = false },
            )
        }

        if (state.rateTargetFloor != null) {
            RateFloorSheet(
                floor = state.rateTargetFloor,
                isLoading = state.isLoadingRateForm,
                isSubmitting = state.isSubmittingRate,
                form = state.rateForm,
                errorMessage = state.rateError,
                onSubmit = onSubmitRate,
                onOpenWebRate = {
                    val f = state.rateTargetFloor
                    onDismissRate()
                    onOpenWeb(DiscuzUrls.rateUrl(state.tid, f.pid), "评分：${f.floorLabel}")
                },
                onDismiss = onDismissRate,
            )
        }

        if (state.commentTargetFloor != null) {
            FloorCommentSheet(
                floor = state.commentTargetFloor,
                isSubmitting = state.isSubmittingComment,
                errorMessage = state.commentError,
                onSubmit = onSubmitComment,
                onDismiss = onDismissComment,
            )
        }

        if (state.showReplySheet) {
            ReplyComposerSheet(
                threadTitle = threadTitle,
                quoteFloor = state.replyQuoteFloor,
                isSubmitting = state.isSubmittingReply,
                errorMessage = state.replyError,
                requiresLogin = state.replyRequiresLogin,
                requiresWebFallback = state.replyRequiresWebFallback,
                onClearQuote = onClearReplyQuote,
                onSubmit = onSubmitReply,
                onOpenLogin = {
                    onDismissReply()
                    onOpenWeb(DiscuzUrls.LOGIN_URL, "登录无线助手")
                },
                onOpenWebReply = {
                    val replyTarget = state.detail?.replyUrl?.takeIf { it.isNotBlank() }
                        ?: DiscuzUrls.threadUrl(state.tid, state.currentPage, null)
                    onDismissReply()
                    onOpenWeb(replyTarget, "回复：$threadTitle")
                },
                onDismiss = onDismissReply,
            )
        }

        viewerImageIndex?.let { startIndex ->
            ImageViewerOverlay(
                imageUrls = state.detail?.allImageUrls.orEmpty(),
                initialIndex = startIndex,
                onDismiss = { viewerImageIndex = null },
                onShareUrl = { imgUrl -> onShareLink("帖子图片", imgUrl) },
            )
        }
    }
}

@Composable
private fun PostFloorCard(
    floor: PostFloor,
    preferences: UserPreferences,
    isFilteredByThisAuthor: Boolean,
    onImageClick: (String) -> Unit,
    onCopyCode: (String) -> Unit,
    onCopyFloorText: (String) -> Unit,
    onQuoteReply: () -> Unit,
    onOpenUserSpace: () -> Unit,
    onCommentFloor: () -> Unit,
    onBookmarkFloor: () -> Unit,
    onRateFloor: () -> Unit,
    onToggleFilterAuthor: () -> Unit,
    onCopyAttachment: (String) -> Unit,
    onShareAttachment: (String, String) -> Unit,
    onOpenExternal: (String) -> Unit,
    onOpenWebReply: () -> Unit,
) {
    val glass = EnshanGlass.palette
    val bodySp = (15.5f * preferences.fontSizePercent / 100f).sp
    val lineSp = (15.5f * preferences.fontSizePercent / 100f * preferences.lineHeightScale).sp

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Author header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                        .clickable { onOpenUserSpace() },
                    contentAlignment = Alignment.Center,
                ) {
                    if (floor.avatarUrl.isNotBlank()) {
                        SubcomposeAsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(floor.avatarUrl)
                                .addHeader("Referer", "https://www.right.com.cn/forum/")
                                .crossfade(true)
                                .build(),
                            contentDescription = floor.author,
                            contentScale = ContentScale.Crop,
                            error = {
                                Text(
                                    text = floor.author.take(1).uppercase(),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Text(
                            text = floor.author.take(1).uppercase(),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onOpenUserSpace() },
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = floor.author,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = glass.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (floor.isAuthor) {
                            GlassTagChip(
                                label = "楼主",
                                containerColor = glass.inkPrimary.copy(alpha = 0.10f),
                                contentColor = glass.inkPrimary,
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (floor.timeText.isNotBlank()) {
                            Text(
                                text = floor.timeText,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = glass.inkTertiary,
                            )
                        }
                        if (floor.authorTitle.isNotBlank()) {
                            Text(
                                text = floor.authorTitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.inkTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                GlassTagChip(
                    label = floor.floorLabel,
                    containerColor = glass.inkPrimary.copy(alpha = 0.06f),
                    contentColor = glass.inkSecondary,
                )
            }

            Spacer(Modifier.height(12.dp))

            // Structured post blocks
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                floor.blocks.forEach { block ->
                    when (block) {
                        is PostBlock.Paragraph -> {
                            val linkColor = MaterialTheme.colorScheme.primary
                            val annotated = remember(block.html, block.text, bodySp.value, glass.isDark, linkColor) {
                                htmlToAnnotatedString(
                                    rawHtml = block.html,
                                    fallbackText = block.text,
                                    baseFontSizeSp = bodySp.value,
                                    linkColor = linkColor,
                                    isDark = glass.isDark,
                                )
                            }
                            SelectionContainer {
                                Text(
                                    text = annotated,
                                    fontSize = bodySp,
                                    lineHeight = lineSp,
                                    color = glass.inkPrimary,
                                )
                            }
                        }

                        is PostBlock.Code -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(glass.codeBackground)
                                    .border(BorderStroke(0.75.dp, glass.subtleBorder), RoundedCornerShape(16.dp)),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 2.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Rounded.Code,
                                            null,
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            "代码 / 命令",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = glass.inkSecondary,
                                        )
                                    }
                                    TextButton(
                                        onClick = { onCopyCode(block.content) },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                        modifier = Modifier.height(48.dp),
                                    ) {
                                        Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("复制", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                                ) {
                                    SelectionContainer {
                                        Text(
                                            text = block.content,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                lineHeight = 19.sp,
                                            ),
                                            color = glass.inkPrimary,
                                        )
                                    }
                                }
                            }
                        }

                        is PostBlock.Quote -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(glass.quoteBackground)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .fillMaxHeight()
                                        .clip(CircleShape)
                                        .background(glass.inkTertiary.copy(alpha = 0.55f)),
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onOpenUserSpace() },
                ) {
                                    if (block.author.isNotBlank()) {
                                        Text(
                                            text = block.author,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = glass.inkTertiary,
                                        )
                                        Spacer(Modifier.height(4.dp))
                                    }
                                    SelectionContainer {
                                        Text(
                                            text = block.text,
                                            fontSize = (bodySp.value * 0.9f).sp,
                                            lineHeight = (lineSp.value * 0.9f).sp,
                                            color = glass.inkSecondary,
                                        )
                                    }
                                }
                            }
                        }

                        is PostBlock.Image -> {
                            SubcomposeAsyncImage(
                                model = ImageRequest.Builder(LocalContext.current)
                                    .data(block.url)
                                    .addHeader("Referer", "https://www.right.com.cn/forum/")
                                    .crossfade(true)
                                    .build(),
                                contentDescription = "点击查看大图",
                                contentScale = ContentScale.FillWidth,
                                loading = {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(180.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(glass.inkPrimary.copy(alpha = 0.05f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                                    }
                                },
                                error = {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(80.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(glass.inkPrimary.copy(alpha = 0.05f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            "图片加载失败（点此重试）",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = glass.inkTertiary,
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 460.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onImageClick(block.url) },
                            )
                        }

                        is PostBlock.Attachment -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(glass.quoteBackground)
                                    .border(BorderStroke(0.7.dp, glass.subtleBorder), RoundedCornerShape(16.dp))
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    Icons.Outlined.AttachFile,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onOpenUserSpace() },
                ) {
                                    Text(
                                        text = block.name,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = glass.inkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (block.meta.isNotBlank()) {
                                        Text(
                                            text = block.meta,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = glass.inkTertiary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                GlassIconButton(
                                    icon = Icons.Rounded.ContentCopy,
                                    contentDescription = "复制附件链接",
                                    onClick = { onCopyAttachment(block.url) },
                                    visualSize = 34.dp,
                                )
                                GlassIconButton(
                                    icon = Icons.Rounded.Share,
                                    contentDescription = "分享附件到电脑",
                                    onClick = { onShareAttachment(block.name, block.url) },
                                    visualSize = 34.dp,
                                )
                                GlassIconButton(
                                    icon = Icons.Outlined.OpenInBrowser,
                                    contentDescription = "浏览器下载附件",
                                    onClick = { onOpenExternal(block.url) },
                                    visualSize = 34.dp,
                                )
                            }
                        }

                        is PostBlock.Notice -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(glass.pinColor.copy(alpha = 0.14f))
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = glass.pinColor,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                SelectionContainer(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = block.text,
                                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                                        color = glass.inkPrimary,
                                    )
                                }
                                Button(
                                    onClick = onOpenWebReply,
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                    modifier = Modifier.height(48.dp),
                                ) {
                                    Text("回复解锁", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }

            // Compact per-floor action bar
            val plainFloorText = remember(floor.blocks) {
                floor.blocks.mapNotNull { block ->
                    when (block) {
                        is PostBlock.Paragraph -> block.text
                        is PostBlock.Code -> block.content
                        is PostBlock.Quote -> block.text
                        else -> null
                    }
                }.joinToString("\n\n").trim()
            }
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (floor.authorId.isNotBlank()) {
                    TextButton(
                        onClick = onToggleFilterAuthor,
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                        modifier = Modifier.height(32.dp),
                    ) {
                        Text(
                            text = if (isFilteredByThisAuthor) "看全部" else "只看TA",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isFilteredByThisAuthor) MaterialTheme.colorScheme.secondary else glass.inkTertiary,
                        )
                    }
                }
                if (plainFloorText.isNotBlank()) {
                    TextButton(
                        onClick = { onCopyFloorText(plainFloorText) },
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                        modifier = Modifier.height(32.dp),
                    ) {
                        Text(
                            text = "复制",
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.inkTertiary,
                        )
                    }
                }
                if (floor.pid.all { it.isDigit() }) {
                    TextButton(
                        onClick = onCommentFloor,
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                        modifier = Modifier.height(32.dp),
                    ) {
                        Text("点评", style = MaterialTheme.typography.labelSmall, color = glass.inkTertiary)
                    }
                    TextButton(
                        onClick = onRateFloor,
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                        modifier = Modifier.height(32.dp),
                    ) {
                        Text("评分", style = MaterialTheme.typography.labelSmall, color = glass.inkTertiary)
                    }
                }
                TextButton(
                    onClick = onBookmarkFloor,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                    modifier = Modifier.height(32.dp),
                ) {
                    Text("收楼", style = MaterialTheme.typography.labelSmall, color = glass.inkTertiary)
                }
                TextButton(
                    onClick = onQuoteReply,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                    modifier = Modifier.height(32.dp),
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.Reply,
                        contentDescription = null,
                        tint = glass.inkSecondary,
                        modifier = Modifier.size(13.dp),
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = "回复",
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.inkSecondary,
                    )
                }
            }
        }
    }
}
