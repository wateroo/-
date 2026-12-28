package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ThemeMode
import com.example.ui.components.AtmosphericBackdrop
import com.example.ui.components.FloatingGlassBottomBar
import com.example.ui.components.FloatingGlassNavRail
import com.example.ui.components.GlassNavDestination
import com.example.ui.screens.AccountProfileScreen
import com.example.ui.screens.BoardFeedScreen
import com.example.ui.screens.BoardsScreen
import com.example.ui.screens.CloudFavoritesScreen
import com.example.ui.screens.FeedScreen
import com.example.ui.screens.MyThreadsScreen
import com.example.ui.screens.NoticesScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.ThreadReaderScreen
import com.example.ui.screens.UserSpaceScreen
import com.example.ui.screens.WebBrowserScreen
import com.example.ui.theme.EnshanGlass
import com.example.ui.theme.EnshanTheme
import com.example.ui.viewmodel.AppRoute
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.delay

@Composable
fun EnshanApp(viewModel: MainViewModel) {
    val context = LocalContext.current
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val systemDark = isSystemInDarkTheme()
    val isDark = when (preferences.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val routeStack by viewModel.routeStack.collectAsStateWithLifecycle()
    val currentRoute = routeStack.lastOrNull() ?: AppRoute.HomeTabs
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val account by viewModel.account.collectAsStateWithLifecycle()
    val feedState by viewModel.feedState.collectAsStateWithLifecycle()
    val boardsState by viewModel.boardsState.collectAsStateWithLifecycle()
    val boardFeedState by viewModel.boardFeedState.collectAsStateWithLifecycle()
    val threadReaderState by viewModel.threadReaderState.collectAsStateWithLifecycle()
    val searchState by viewModel.searchState.collectAsStateWithLifecycle()
    val noticesState by viewModel.noticesState.collectAsStateWithLifecycle()
    val myThreadsState by viewModel.myThreadsState.collectAsStateWithLifecycle()
    val cloudFavoritesState by viewModel.cloudFavoritesState.collectAsStateWithLifecycle()
    val userSpaceState by viewModel.userSpaceState.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val searchHistory by viewModel.searchHistory.collectAsStateWithLifecycle()

    var toastMessage by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        viewModel.toastEvents.collect { msg ->
            toastMessage = msg
            delay(2200L)
            if (toastMessage == msg) toastMessage = null
        }
    }

    val copyToClipboard: (String, String) -> Unit = { text, hint ->
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("enshan", text))
        viewModel.showToast(hint)
    }

    val shareLink: (String, String) -> Unit = { title, url ->
        runCatching {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, title)
                putExtra(Intent.EXTRA_TEXT, "$title\n$url")
            }
            context.startActivity(Intent.createChooser(intent, "分享链接到电脑或其他应用"))
        }
    }

    val openExternal: (String) -> Unit = { url ->
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }.onFailure {
            viewModel.showToast("无法打开外部链接")
        }
    }

    val destinations = remember(account.noticeCount) {
        listOf(
            GlassNavDestination("explore", "探索", Icons.Outlined.Explore, Icons.Rounded.Explore),
            GlassNavDestination("boards", "板块", Icons.Outlined.GridView, Icons.Rounded.GridView),
            GlassNavDestination("library", "收藏", Icons.Outlined.BookmarkBorder, Icons.Rounded.Bookmark),
            GlassNavDestination("profile", "我的", Icons.Outlined.PersonOutline, Icons.Rounded.Person, badgeCount = account.noticeCount),
        )
    }

    EnshanTheme(darkTheme = isDark) {
        AtmosphericBackdrop {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavRail = maxWidth >= 700.dp

                when (val route = currentRoute) {
                    is AppRoute.HomeTabs -> {
                        if (useNavRail) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .statusBarsPadding()
                                    .navigationBarsPadding(),
                            ) {
                                FloatingGlassNavRail(
                                    destinations = destinations,
                                    selectedId = selectedTab,
                                    onSelect = viewModel::selectTab,
                                    modifier = Modifier.fillMaxHeight(),
                                )
                                Box(modifier = Modifier.weight(1f)) {
                                    HomeTabContent(
                                        selectedTab = selectedTab,
                                        feedState = feedState,
                                        boardsState = boardsState,
                                        bookmarks = bookmarks,
                                        history = history,
                                        account = account,
                                        preferences = preferences,
                                        viewModel = viewModel,
                                    )
                                }
                            }
                        } else {
                            Box(modifier = Modifier.fillMaxSize()) {
                                HomeTabContent(
                                    selectedTab = selectedTab,
                                    feedState = feedState,
                                    boardsState = boardsState,
                                    bookmarks = bookmarks,
                                    history = history,
                                    account = account,
                                    preferences = preferences,
                                    viewModel = viewModel,
                                )
                                FloatingGlassBottomBar(
                                    destinations = destinations,
                                    selectedId = selectedTab,
                                    onSelect = viewModel::selectTab,
                                    modifier = Modifier.align(Alignment.BottomCenter),
                                )
                            }
                        }
                    }

                    is AppRoute.BoardFeed -> {
                        BoardFeedScreen(
                            state = boardFeedState,
                            fontSizePercent = preferences.fontSizePercent,
                            enhanceWebCss = preferences.enhanceWebCss,
                            onBack = viewModel::popRoute,
                            onRefresh = viewModel::refreshBoardFeed,
                            onLoadMore = viewModel::loadMoreBoardFeed,
                            onSelectFilter = viewModel::selectBoardFilter,
                            onToggleBookmark = viewModel::toggleCurrentBoardBookmark,
                            onOpenThread = viewModel::openThread,
                            onOpenThreadById = { tid, title ->
                                viewModel.openThreadById(tid, title.ifBlank { "帖子 #$tid" }, route.name)
                            },
                            onSubmitNewThread = viewModel::submitNewThread,
                            onOpenWeb = { url -> viewModel.openWeb(url, route.name) },
                        )
                    }

                    is AppRoute.ThreadReader -> {
                        ThreadReaderScreen(
                            state = threadReaderState,
                            preferences = preferences,
                            onBack = viewModel::popRoute,
                            onReload = viewModel::reloadThread,
                            onJumpPage = viewModel::jumpThreadPage,
                            onLoadNextPage = viewModel::loadNextThreadPage,
                            onToggleOnlyAuthor = viewModel::toggleOnlyAuthor,
                            onFilterByAuthor = viewModel::filterByAuthor,
                            onOpenUserSpace = viewModel::openUserSpace,
                            onToggleBookmark = viewModel::toggleCurrentThreadBookmark,
                            onRecommendThread = viewModel::recommendCurrentThread,
                            onCloudFavoriteThread = viewModel::cloudFavoriteCurrentThread,
                            onBookmarkFloor = viewModel::bookmarkFloor,
                            onOpenComment = viewModel::openCommentSheet,
                            onDismissComment = viewModel::dismissCommentSheet,
                            onSubmitComment = viewModel::submitFloorComment,
                            onOpenRate = viewModel::openRateSheet,
                            onDismissRate = viewModel::dismissRateSheet,
                            onSubmitRate = viewModel::submitRate,
                            onSubmitPollVote = viewModel::submitPollVote,
                            onOpenReply = viewModel::openReplySheet,
                            onDismissReply = viewModel::dismissReplySheet,
                            onClearReplyQuote = viewModel::clearReplyQuote,
                            onSubmitReply = viewModel::submitReply,
                            onOpenWeb = { url, title -> viewModel.openWeb(url, title) },
                            onCopyText = copyToClipboard,
                            onShareLink = shareLink,
                            onOpenExternal = openExternal,
                            onSaveProgress = viewModel::saveReadingProgress,
                            onDismissResumeBanner = viewModel::dismissResumeBanner,
                            onSelectTheme = viewModel::setThemeMode,
                            onFontSizeChange = viewModel::setFontSizePercent,
                            onLineHeightChange = viewModel::setLineHeightScale,
                        )
                    }

                    is AppRoute.Search -> {
                        SearchScreen(
                            state = searchState,
                            recentQueries = searchHistory,
                            onQueryChange = viewModel::updateSearchQuery,
                            onSubmitSearch = viewModel::submitSearch,
                            onClearHistory = viewModel::clearSearchHistory,
                            onBack = viewModel::popRoute,
                            onOpenThread = viewModel::openThread,
                            onOpenWeb = { url -> viewModel.openWeb(url, "论坛搜索") },
                        )
                    }

                    is AppRoute.Notices -> {
                        NoticesScreen(
                            state = noticesState,
                            onSelectTab = viewModel::selectNoticeTab,
                            onRefresh = viewModel::refreshNotices,
                            onBack = viewModel::popRoute,
                            onOpenNotice = viewModel::openNoticeTarget,
                            onOpenLogin = { viewModel.openWeb(com.example.data.remote.DiscuzUrls.LOGIN_URL, "登录无线助手") },
                            onOpenWeb = { url -> viewModel.openWeb(url, "消息提醒") },
                        )
                    }

                    is AppRoute.MyThreads -> {
                        MyThreadsScreen(
                            state = myThreadsState,
                            onSelectTab = viewModel::selectMyThreadsTab,
                            onRefresh = viewModel::refreshMyThreads,
                            onBack = viewModel::popRoute,
                            onOpenThread = viewModel::openThread,
                            onOpenWeb = { url -> viewModel.openWeb(url, "我的主题") },
                        )
                    }

                    is AppRoute.CloudFavorites -> {
                        CloudFavoritesScreen(
                            state = cloudFavoritesState,
                            onRefresh = viewModel::refreshCloudFavorites,
                            onBack = viewModel::popRoute,
                            onOpenFavorite = viewModel::openNoticeTarget,
                            onOpenLogin = { viewModel.openWeb(com.example.data.remote.DiscuzUrls.LOGIN_URL, "登录无线助手") },
                            onOpenWeb = { url -> viewModel.openWeb(url, "论坛云端收藏") },
                        )
                    }

                    is AppRoute.AccountProfile -> {
                        AccountProfileScreen(
                            account = account,
                            bookmarkCount = bookmarks.size,
                            historyCount = history.size,
                            onBack = viewModel::popRoute,
                            onRefreshAccount = viewModel::refreshAccountInfo,
                            onOpenNotices = viewModel::openNotices,
                            onOpenMyThreads = viewModel::openMyThreads,
                            onOpenCloudFavorites = viewModel::openCloudFavorites,
                            onLoginOrSwitch = { viewModel.openWeb(com.example.data.remote.DiscuzUrls.LOGIN_URL, "登录无线助手") },
                            onLogout = viewModel::logoutAccount,
                        )
                    }

                    is AppRoute.UserSpace -> {
                        UserSpaceScreen(
                            state = userSpaceState,
                            onBack = viewModel::popRoute,
                            onRefresh = viewModel::refreshUserSpace,
                            onCopyLink = { url -> copyToClipboard(url, "用户空间链接已复制") },
                            onOpenWeb = { url -> viewModel.openWeb(url, route.name) },
                        )
                    }

                    is AppRoute.WebBrowser -> {
                        WebBrowserScreen(
                            initialUrl = route.url,
                            titleHint = route.title,
                            isDark = isDark,
                            fontSizePercent = preferences.fontSizePercent,
                            enhanceWebCss = preferences.enhanceWebCss,
                            onBack = viewModel::popRoute,
                            onCopyLink = { url -> copyToClipboard(url, "链接已复制到剪贴板") },
                            onShareLink = shareLink,
                            onSessionUpdated = viewModel::onWebSessionUpdated,
                            onBoardsExtracted = viewModel::saveExtractedBoards,
                        )
                    }
                }

                // Floating glass toast capsule
                AnimatedVisibility(
                    visible = toastMessage != null,
                    enter = slideInVertically { -it } + fadeIn(),
                    exit = slideOutVertically { -it } + fadeOut(),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 64.dp, start = 24.dp, end = 24.dp),
                ) {
                    val glass = EnshanGlass.palette
                    Surface(
                        shape = CircleShape,
                        color = glass.glassSurfaceStrong,
                        shadowElevation = 10.dp,
                        modifier = Modifier.shadow(8.dp, CircleShape),
                    ) {
                        Text(
                            text = toastMessage.orEmpty(),
                            style = MaterialTheme.typography.labelLarge,
                            color = glass.inkPrimary,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeTabContent(
    selectedTab: String,
    feedState: com.example.ui.screens.FeedUiState,
    boardsState: com.example.ui.screens.BoardsUiState,
    bookmarks: List<com.example.data.local.BookmarkEntity>,
    history: List<com.example.data.local.HistoryEntity>,
    account: com.example.data.model.AccountInfo,
    preferences: com.example.data.model.UserPreferences,
    viewModel: MainViewModel,
) {
    Crossfade(targetState = selectedTab, label = "home_tab_fade") { tab ->
        when (tab) {
            "explore" -> FeedScreen(
                state = feedState,
                onSelectTab = viewModel::selectFeedTab,
                onRefresh = viewModel::refreshFeed,
                onLoadMore = viewModel::loadMoreFeed,
                onOpenThread = viewModel::openThread,
                onOpenSearch = viewModel::openSearch,
                onOpenWeb = { url -> viewModel.openWeb(url, "恩山导读") },
            )

            "boards" -> BoardsScreen(
                state = boardsState,
                fontSizePercent = preferences.fontSizePercent,
                enhanceWebCss = preferences.enhanceWebCss,
                onSync = { viewModel.syncBoards(silent = false) },
                onTogglePin = viewModel::toggleBoardPin,
                onToggleGroupCollapsed = viewModel::toggleBoardGroupCollapsed,
                onSetAllGroupsCollapsed = viewModel::setAllBoardGroupsCollapsed,
                onOpenBoard = viewModel::openBoard,
                onOpenBoardById = { fid, name ->
                    viewModel.openBoardById(fid, name.ifBlank { "板块 #$fid" })
                },
                onOpenThreadById = { tid, title ->
                    viewModel.openThreadById(tid, title.ifBlank { "帖子 #$tid" })
                },
                onBoardsExtracted = viewModel::saveExtractedBoards,
                onOpenWeb = { url -> viewModel.openWeb(url, "论坛板块") },
            )

            "library" -> com.example.ui.screens.BookmarksScreen(
                bookmarks = bookmarks,
                history = history,
                onOpenSavedUrl = viewModel::openSavedUrl,
                onRemoveBookmark = viewModel::removeBookmark,
                onRemoveHistory = viewModel::removeHistory,
                onClearHistory = viewModel::clearHistory,
            )

            else -> ProfileScreen(
                account = account,
                preferences = preferences,
                bookmarkCount = bookmarks.size,
                historyCount = history.size,
                onOpenWeb = viewModel::openWeb,
                onOpenNotices = viewModel::openNotices,
                onOpenMyThreads = viewModel::openMyThreads,
                onOpenCloudFavorites = viewModel::openCloudFavorites,
                onOpenAccountProfile = viewModel::openAccountProfile,
                onSelectTheme = viewModel::setThemeMode,
                onFontSizeChange = viewModel::setFontSizePercent,
                onDefaultOpenModeChange = viewModel::setDefaultOpenMode,
                onEnhanceWebCssChange = viewModel::setEnhanceWebCss,
                onClearCache = viewModel::clearCache,
            )
        }
    }
}
