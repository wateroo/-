package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.BookmarkEntity
import com.example.data.local.HistoryEntity
import com.example.data.local.SearchHistoryEntity
import com.example.data.model.AccountInfo
import com.example.data.model.BoardFilterTab
import com.example.data.model.BookmarkType
import com.example.data.model.DefaultOpenMode
import com.example.data.model.FeedTab
import com.example.data.model.ForumBoard
import com.example.data.model.ForumNotice
import com.example.data.model.LoadResult
import com.example.data.model.MyThreadsTab
import com.example.data.model.NoticeTab
import com.example.data.model.PostFloor
import com.example.data.model.RateFormInfo
import com.example.data.model.ThemeMode
import com.example.data.model.ThreadSummary
import com.example.data.model.UserPreferences
import com.example.data.remote.DiscuzUrls
import com.example.data.repository.ForumRepository
import com.example.ui.screens.BoardFeedUiState
import com.example.ui.screens.BoardsUiState
import com.example.ui.screens.CloudFavoritesUiState
import com.example.ui.screens.FeedUiState
import com.example.ui.screens.MyThreadsUiState
import com.example.ui.screens.NoticesUiState
import com.example.ui.screens.SearchUiState
import com.example.ui.screens.ThreadReaderUiState
import com.example.ui.screens.UserSpaceUiState
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface AppRoute {
    data object HomeTabs : AppRoute
    data class BoardFeed(val fid: String, val name: String) : AppRoute
    data class ThreadReader(val tid: String, val title: String) : AppRoute
    data object Search : AppRoute
    data object Notices : AppRoute
    data object MyThreads : AppRoute
    data object CloudFavorites : AppRoute
    data object AccountProfile : AppRoute
    data class UserSpace(val uid: String, val name: String) : AppRoute
    data class WebBrowser(val url: String, val title: String) : AppRoute
}

class MainViewModel(private val repository: ForumRepository) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = repository.preferences.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = UserPreferences(),
    )

    val bookmarks: StateFlow<List<BookmarkEntity>> = repository.bookmarks.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val history: StateFlow<List<HistoryEntity>> = repository.history.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val searchHistory: StateFlow<List<SearchHistoryEntity>> = repository.searchHistory.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    private val _selectedTab = MutableStateFlow("explore")
    val selectedTab: StateFlow<String> = _selectedTab.asStateFlow()

    private val _routeStack = MutableStateFlow<List<AppRoute>>(listOf(AppRoute.HomeTabs))
    val routeStack: StateFlow<List<AppRoute>> = _routeStack.asStateFlow()

    private val _account = MutableStateFlow(AccountInfo())
    val account: StateFlow<AccountInfo> = _account.asStateFlow()

    private val _feedState = MutableStateFlow(FeedUiState(isLoading = true))
    val feedState: StateFlow<FeedUiState> = _feedState.asStateFlow()

    private val _boardsSyncState = MutableStateFlow(BoardsUiState())
    val boardsState: StateFlow<BoardsUiState> = combine(
        repository.boards,
        _boardsSyncState,
    ) { list, sync ->
        sync.copy(boards = list)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = BoardsUiState(),
    )

    private val _boardFeedState = MutableStateFlow(BoardFeedUiState())
    val boardFeedState: StateFlow<BoardFeedUiState> = _boardFeedState.asStateFlow()

    private val _threadReaderState = MutableStateFlow(ThreadReaderUiState())
    val threadReaderState: StateFlow<ThreadReaderUiState> = _threadReaderState.asStateFlow()

    private val _searchState = MutableStateFlow(SearchUiState())
    val searchState: StateFlow<SearchUiState> = _searchState.asStateFlow()

    private val _noticesState = MutableStateFlow(NoticesUiState())
    val noticesState: StateFlow<NoticesUiState> = _noticesState.asStateFlow()

    private val _myThreadsState = MutableStateFlow(MyThreadsUiState())
    val myThreadsState: StateFlow<MyThreadsUiState> = _myThreadsState.asStateFlow()

    private val _cloudFavoritesState = MutableStateFlow(CloudFavoritesUiState())
    val cloudFavoritesState: StateFlow<CloudFavoritesUiState> = _cloudFavoritesState.asStateFlow()

    private val _userSpaceState = MutableStateFlow(UserSpaceUiState())
    val userSpaceState: StateFlow<UserSpaceUiState> = _userSpaceState.asStateFlow()

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastEvents: SharedFlow<String> = _toastEvents.asSharedFlow()

    init {
        loadFeed(FeedTab.NEW_THREAD, page = 1, isRefresh = false)
    }

    fun selectTab(tabId: String) {
        _selectedTab.value = tabId
        if (tabId == "boards" && !boardsState.value.isSyncing) {
            val current = boardsState.value.boards
            if (current.isEmpty()) {
                syncBoards(silent = false)
            } else if (current.size > 1 && current.all { it.sortOrder == 0 }) {
                syncBoards(silent = true)
            }
        }
    }

    fun popRoute(): Boolean {
        val current = _routeStack.value
        if (current.size <= 1) return false
        _routeStack.value = current.dropLast(1)
        return true
    }

    fun openSearch() {
        pushRoute(AppRoute.Search)
    }

    fun openWeb(url: String, title: String = "恩山原网页") {
        val safeUrl = DiscuzUrls.resolveAbsolute(url).ifBlank { DiscuzUrls.FORUM_HOME }
        pushRoute(AppRoute.WebBrowser(safeUrl, title))
    }

    fun openBoard(board: ForumBoard) {
        openBoardById(board.fid, board.name)
    }

    fun openBoardById(fid: String, name: String) {
        pushRoute(AppRoute.BoardFeed(fid = fid, name = name))
        viewModelScope.launch {
            val canonical = DiscuzUrls.canonicalBoardUrl(fid)
            val saved = repository.bookmarks.first().any { it.url == canonical }
            repository.recordHistory(canonical, name, BookmarkType.BOARD, name)
            _boardFeedState.value = BoardFeedUiState(
                fid = fid,
                boardName = name,
                filterTabs = DiscuzUrls.defaultBoardFilterTabs(fid),
                activeFilterId = "all",
                isBookmarked = saved,
                isLoading = true,
            )
            fetchBoardFeedPage(fid, page = 1, filterUrl = null, isRefresh = false)
        }
    }

    fun openThread(thread: ThreadSummary) {
        openThreadById(thread.tid, thread.title, thread.boardName)
    }

    fun openThreadById(tid: String, title: String, boardName: String = "") {
        val openMode = preferences.value.defaultOpenMode
        if (openMode == DefaultOpenMode.WEB) {
            openWeb(DiscuzUrls.threadUrl(tid, 1, null), title)
            return
        }
        pushRoute(AppRoute.ThreadReader(tid = tid, title = title))
        viewModelScope.launch {
            val canonical = DiscuzUrls.canonicalThreadUrl(tid)
            val savedBookmark = repository.bookmarks.first().any { it.url == canonical }
            val previousProgress = repository.getReadingProgress(canonical)
            repository.recordHistory(canonical, title, BookmarkType.THREAD, boardName, page = 1)
            val hasResume = previousProgress != null &&
                (previousProgress.lastPage > 1 || previousProgress.lastFloorIndex >= 2)
            _threadReaderState.value = ThreadReaderUiState(
                tid = tid,
                initialTitle = title,
                isBookmarked = savedBookmark,
                isLoading = true,
                currentPage = 1,
                savedResumePage = previousProgress?.lastPage ?: 1,
                savedResumeFloorIndex = previousProgress?.lastFloorIndex ?: 0,
                savedResumeLabel = previousProgress?.lastFloorLabel.orEmpty(),
                showResumeBanner = hasResume,
            )
            fetchThreadPage(tid = tid, page = 1, authorId = null)
        }
    }

    fun openSavedUrl(url: String, title: String, type: String) {
        val tid = DiscuzUrls.extractTid(url)
        val fid = DiscuzUrls.extractFid(url)
        when {
            tid != null -> openThreadById(tid, title)
            fid != null || type == BookmarkType.BOARD.key && fid != null -> openBoardById(fid, title)
            else -> openWeb(url, title)
        }
    }

    // Feed operations
    fun selectFeedTab(tab: FeedTab) {
        if (_feedState.value.activeTab == tab && _feedState.value.items.isNotEmpty()) return
        loadFeed(tab, page = 1, isRefresh = false)
    }

    fun refreshFeed() {
        loadFeed(_feedState.value.activeTab, page = 1, isRefresh = true)
    }

    fun loadMoreFeed() {
        val s = _feedState.value
        if (s.isLoading || s.isLoadingMore || !s.hasNextPage) return
        loadFeed(s.activeTab, page = s.currentPage + 1, isRefresh = false)
    }

    private fun loadFeed(tab: FeedTab, page: Int, isRefresh: Boolean) {
        viewModelScope.launch {
            _feedState.update {
                if (page == 1) {
                    it.copy(
                        activeTab = tab,
                        isLoading = !isRefresh && it.activeTab != tab || it.items.isEmpty(),
                        isRefreshing = isRefresh,
                        errorMessage = null,
                        isChallenge = false,
                    )
                } else {
                    it.copy(isLoadingMore = true)
                }
            }
            when (val res = repository.loadFeed(tab, page)) {
                is LoadResult.Success -> {
                    val payload = res.data
                    if (payload.account.isLoggedIn) {
                        val cur = _account.value
                        _account.value = AccountInfo(
                            isLoggedIn = true,
                            username = payload.account.username.ifBlank { cur.username },
                            uid = payload.account.uid.ifBlank { cur.uid },
                            noticeCount = maxOf(payload.account.noticeCount, cur.noticeCount),
                            avatarUrl = payload.account.avatarUrl.ifBlank { cur.avatarUrl },
                        )
                    } else if (!_account.value.isLoggedIn) {
                        _account.value = payload.account
                    }
                    _feedState.update { prev ->
                        val merged = if (page == 1) {
                            payload.items
                        } else {
                            (prev.items + payload.items).distinctBy { it.tid }
                        }
                        prev.copy(
                            activeTab = tab,
                            items = merged,
                            isLoading = false,
                            isRefreshing = false,
                            isLoadingMore = false,
                            currentPage = page,
                            hasNextPage = payload.hasNextPage && payload.items.isNotEmpty(),
                            errorMessage = null,
                            isChallenge = false,
                        )
                    }
                }
                is LoadResult.Error -> {
                    _feedState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            isLoadingMore = false,
                            errorMessage = res.message,
                            errorUrl = res.url,
                            isChallenge = res.isChallenge,
                        )
                    }
                }
            }
        }
    }

    // Boards operations
    fun syncBoards(silent: Boolean = false) {
        viewModelScope.launch {
            _boardsSyncState.update { it.copy(isSyncing = true, errorMessage = null, isChallenge = false) }
            when (val res = repository.syncBoards()) {
                is LoadResult.Success -> {
                    _boardsSyncState.update {
                        it.copy(isSyncing = false, errorMessage = null, isChallenge = false)
                    }
                    if (!silent) {
                        val msg = if (res.data.isEmpty()) "未检测到新板块，可打开原网页浏览" else "已同步 ${res.data.size} 个论坛板块"
                        emitToast(msg)
                    }
                }
                is LoadResult.Error -> {
                    _boardsSyncState.update {
                        it.copy(isSyncing = false, errorMessage = res.message, isChallenge = res.isChallenge)
                    }
                    if (!silent) emitToast(res.message)
                }
            }
        }
    }

    fun saveExtractedBoards(boards: List<ForumBoard>) {
        if (boards.isEmpty()) return
        val prevCount = boardsState.value.boards.size
        viewModelScope.launch {
            repository.saveBoards(boards)
            _boardsSyncState.update {
                it.copy(isSyncing = false, errorMessage = null, isChallenge = false)
            }
            if (prevCount == 0 || boards.size > prevCount) {
                emitToast("已从网页同步 ${boards.size} 个板块")
            }
        }
    }

    fun toggleBoardPin(board: ForumBoard) {
        viewModelScope.launch {
            repository.toggleBoardPinned(board)
            emitToast(if (board.isPinned) "已取消置顶" else "已置顶「${board.name}」")
        }
    }

    fun toggleBoardGroupCollapsed(groupKey: String) {
        _boardsSyncState.update { prev ->
            val next = if (groupKey in prev.collapsedGroups) {
                prev.collapsedGroups - groupKey
            } else {
                prev.collapsedGroups + groupKey
            }
            prev.copy(collapsedGroups = next)
        }
    }

    fun setAllBoardGroupsCollapsed(groupKeys: Set<String>, collapse: Boolean) {
        _boardsSyncState.update { prev ->
            prev.copy(collapsedGroups = if (collapse) groupKeys else emptySet())
        }
    }

    // Board feed operations
    fun selectBoardFilter(tab: BoardFilterTab) {
        val s = _boardFeedState.value
        if (s.fid.isBlank() || (s.activeFilterId == tab.id && s.items.isNotEmpty() && !s.isLoading)) return
        _boardFeedState.update {
            it.copy(
                activeFilterId = tab.id,
                isLoading = true,
                isRefreshing = false,
                isLoadingMore = false,
                currentPage = 1,
                errorMessage = null,
                isChallenge = false,
            )
        }
        val targetFilterUrl = if (tab.id == "all") null else tab.filterUrl
        viewModelScope.launch { fetchBoardFeedPage(s.fid, page = 1, filterUrl = targetFilterUrl, isRefresh = false) }
    }

    fun refreshBoardFeed() {
        val s = _boardFeedState.value
        if (s.fid.isBlank()) return
        val activeUrl = s.filterTabs.firstOrNull { it.id == s.activeFilterId }
            ?.takeIf { it.id != "all" }?.filterUrl
        _boardFeedState.update { it.copy(isRefreshing = true, errorMessage = null) }
        viewModelScope.launch { fetchBoardFeedPage(s.fid, 1, filterUrl = activeUrl, isRefresh = true) }
    }

    fun loadMoreBoardFeed() {
        val s = _boardFeedState.value
        if (s.fid.isBlank() || s.isLoading || s.isLoadingMore || !s.hasNextPage) return
        val activeUrl = s.filterTabs.firstOrNull { it.id == s.activeFilterId }
            ?.takeIf { it.id != "all" }?.filterUrl
        _boardFeedState.update { it.copy(isLoadingMore = true) }
        viewModelScope.launch { fetchBoardFeedPage(s.fid, s.currentPage + 1, filterUrl = activeUrl, isRefresh = false) }
    }

    private suspend fun fetchBoardFeedPage(
        fid: String,
        page: Int,
        filterUrl: String? = null,
        isRefresh: Boolean,
    ) {
        when (val res = repository.loadBoardFeed(fid, page, filterUrl)) {
            is LoadResult.Success -> {
                val payload = res.data
                _boardFeedState.update { prev ->
                    val merged = if (page == 1) payload.items else (prev.items + payload.items).distinctBy { it.tid }
                    val updatedTabs = if (page == 1 && prev.activeFilterId == "all" && payload.filterTabs.isNotEmpty()) {
                        payload.filterTabs
                    } else if (prev.filterTabs.isEmpty() && payload.filterTabs.isNotEmpty()) {
                        payload.filterTabs
                    } else {
                        prev.filterTabs
                    }
                    prev.copy(
                        boardName = prev.boardName.ifBlank { payload.boardTitle },
                        items = merged,
                        filterTabs = updatedTabs,
                        isLoading = false,
                        isRefreshing = false,
                        isLoadingMore = false,
                        currentPage = page,
                        hasNextPage = payload.hasNextPage && payload.items.isNotEmpty(),
                        errorMessage = null,
                        isChallenge = false,
                    )
                }
            }
            is LoadResult.Error -> {
                _boardFeedState.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        isLoadingMore = false,
                        errorMessage = res.message,
                        isChallenge = res.isChallenge,
                    )
                }
            }
        }
    }

    fun toggleCurrentBoardBookmark() {
        val s = _boardFeedState.value
        if (s.fid.isBlank()) return
        viewModelScope.launch {
            val saved = repository.toggleBookmark(
                url = DiscuzUrls.canonicalBoardUrl(s.fid),
                title = s.boardName.ifBlank { "板块 #${s.fid}" },
                type = BookmarkType.BOARD,
            )
            _boardFeedState.update { it.copy(isBookmarked = saved) }
            emitToast(if (saved) "已收藏板块" else "已取消收藏")
        }
    }

    // Thread reader operations
    fun reloadThread() {
        val s = _threadReaderState.value
        if (s.tid.isBlank()) return
        _threadReaderState.update { it.copy(isLoading = true, errorMessage = null, isChallenge = false) }
        val authorFilter = s.filterAuthorId.takeIf { it.isNotBlank() }
            ?: if (s.isOnlyAuthor) s.detail?.authorId?.takeIf { it.isNotBlank() } else null
        viewModelScope.launch { fetchThreadPage(s.tid, s.currentPage, authorFilter) }
    }

    fun jumpThreadPage(page: Int) {
        val s = _threadReaderState.value
        if (s.tid.isBlank()) return
        val targetPage = page.coerceAtLeast(1)
        _threadReaderState.update { it.copy(isLoading = true, isLoadingMore = false, currentPage = targetPage, showResumeBanner = false) }
        val authorFilter = s.filterAuthorId.takeIf { it.isNotBlank() }
            ?: if (s.isOnlyAuthor) s.detail?.authorId?.takeIf { it.isNotBlank() } else null
        viewModelScope.launch { fetchThreadPage(s.tid, targetPage, authorFilter, append = false) }
    }

    fun loadNextThreadPage() {
        val s = _threadReaderState.value
        val detail = s.detail ?: return
        if (s.tid.isBlank() || s.isLoading || s.isLoadingMore) return
        if (s.loadedMaxPage >= detail.totalPages) return
        val nextPage = s.loadedMaxPage + 1
        _threadReaderState.update { it.copy(isLoadingMore = true) }
        val authorFilter = s.filterAuthorId.takeIf { it.isNotBlank() }
            ?: if (s.isOnlyAuthor) detail.authorId.takeIf { it.isNotBlank() } else null
        viewModelScope.launch { fetchThreadPage(s.tid, nextPage, authorFilter, append = true) }
    }

    fun toggleOnlyAuthor() {
        val s = _threadReaderState.value
        val opId = s.detail?.authorId.orEmpty()
        if (!s.isOnlyAuthor && opId.isBlank()) {
            emitToast("未获取到楼主信息，可尝试切换原网页")
            return
        }
        val nextOnly = !s.isOnlyAuthor
        _threadReaderState.update {
            it.copy(
                isOnlyAuthor = nextOnly,
                filterAuthorId = if (nextOnly) opId else "",
                filterAuthorName = if (nextOnly) "楼主" else "",
                currentPage = 1,
                isLoading = true,
            )
        }
        viewModelScope.launch {
            fetchThreadPage(s.tid, 1, if (nextOnly) opId else null)
        }
    }

    fun filterByAuthor(authorId: String, authorName: String) {
        val s = _threadReaderState.value
        if (s.tid.isBlank() || authorId.isBlank()) {
            emitToast("未获取到作者信息")
            return
        }
        val isClearing = s.filterAuthorId == authorId
        val nextId = if (isClearing) "" else authorId
        val nextName = if (isClearing) "" else authorName
        val isOp = !isClearing && authorId == s.detail?.authorId
        _threadReaderState.update {
            it.copy(
                isOnlyAuthor = isOp,
                filterAuthorId = nextId,
                filterAuthorName = nextName,
                currentPage = 1,
                isLoading = true,
            )
        }
        viewModelScope.launch {
            fetchThreadPage(s.tid, 1, nextId.takeIf { it.isNotBlank() })
        }
    }

    fun openReplySheet(quoteFloor: PostFloor? = null) {
        _threadReaderState.update {
            it.copy(
                showReplySheet = true,
                replyQuoteFloor = quoteFloor,
                replyError = null,
                replyRequiresLogin = false,
                replyRequiresWebFallback = false,
            )
        }
    }

    fun dismissReplySheet() {
        _threadReaderState.update {
            it.copy(
                showReplySheet = false,
                replyQuoteFloor = null,
                replyError = null,
                replyRequiresLogin = false,
                replyRequiresWebFallback = false,
            )
        }
    }

    fun clearReplyQuote() {
        _threadReaderState.update { it.copy(replyQuoteFloor = null) }
    }

    fun submitReply(message: String) {
        val s = _threadReaderState.value
        val detail = s.detail
        if (s.tid.isBlank() || s.isSubmittingReply) return
        val trimmed = message.trim()
        if (trimmed.isEmpty()) {
            _threadReaderState.update { it.copy(replyError = "请输入回复内容") }
            return
        }
        _threadReaderState.update {
            it.copy(
                isSubmittingReply = true,
                replyError = null,
                replyRequiresLogin = false,
                replyRequiresWebFallback = false,
            )
        }
        viewModelScope.launch {
            val outcome = repository.submitThreadReply(
                tid = s.tid,
                fid = detail?.fid.orEmpty(),
                formhashHint = detail?.formhash.orEmpty(),
                charsetName = detail?.charsetName ?: "UTF-8",
                message = trimmed,
                quoteFloor = s.replyQuoteFloor,
            )
            if (outcome.success) {
                _threadReaderState.update {
                    it.copy(
                        isSubmittingReply = false,
                        showReplySheet = false,
                        replyQuoteFloor = null,
                        replyError = null,
                        replyRequiresLogin = false,
                        replyRequiresWebFallback = false,
                    )
                }
                emitToast(outcome.message.ifBlank { "回复已发布，正在刷新..." })
                val authorFilter = _threadReaderState.value.filterAuthorId.takeIf { it.isNotBlank() }
                fetchThreadPage(s.tid, s.currentPage, authorFilter)
            } else {
                _threadReaderState.update {
                    it.copy(
                        isSubmittingReply = false,
                        replyError = outcome.message,
                        replyRequiresLogin = outcome.requiresLogin,
                        replyRequiresWebFallback = outcome.requiresWebFallback,
                    )
                }
            }
        }
    }

    fun recommendCurrentThread() {
        val s = _threadReaderState.value
        if (s.tid.isBlank()) return
        viewModelScope.launch {
            val outcome = repository.recommendThread(s.tid, s.detail?.formhash.orEmpty(), doAdd = true)
            emitToast(outcome.message)
            if (outcome.success) {
                _threadReaderState.update { prev ->
                    prev.copy(
                        detail = prev.detail?.copy(recommendCount = prev.detail.recommendCount + 1),
                    )
                }
            }
        }
    }

    fun cloudFavoriteCurrentThread() {
        val s = _threadReaderState.value
        if (s.tid.isBlank()) return
        viewModelScope.launch {
            val outcome = repository.favoriteThreadCloud(s.tid, s.detail?.formhash.orEmpty())
            emitToast(outcome.message)
        }
    }

    fun bookmarkFloor(floor: PostFloor) {
        val s = _threadReaderState.value
        if (s.tid.isBlank()) return
        viewModelScope.launch {
            val floorUrl = "${DiscuzUrls.canonicalThreadUrl(s.tid)}#pid${floor.pid}"
            val title = "${s.detail?.title ?: s.initialTitle} · ${floor.floorLabel}"
            val saved = repository.toggleBookmark(
                url = floorUrl,
                title = title,
                type = BookmarkType.THREAD,
                boardName = floor.author,
            )
            emitToast(if (saved) "已收藏 ${floor.floorLabel}" else "已取消收藏 ${floor.floorLabel}")
        }
    }

    fun openCommentSheet(floor: PostFloor) {
        _threadReaderState.update {
            it.copy(commentTargetFloor = floor, commentError = null)
        }
    }

    fun dismissCommentSheet() {
        _threadReaderState.update {
            it.copy(commentTargetFloor = null, commentError = null, isSubmittingComment = false)
        }
    }

    fun submitFloorComment(message: String) {
        val s = _threadReaderState.value
        val floor = s.commentTargetFloor ?: return
        if (s.tid.isBlank() || s.isSubmittingComment) return
        val trimmed = message.trim()
        if (trimmed.isEmpty()) {
            _threadReaderState.update { it.copy(commentError = "请输入点评内容") }
            return
        }
        _threadReaderState.update { it.copy(isSubmittingComment = true, commentError = null) }
        viewModelScope.launch {
            val outcome = repository.submitFloorComment(
                tid = s.tid,
                pid = floor.pid,
                formhashHint = s.detail?.formhash.orEmpty(),
                charsetName = s.detail?.charsetName ?: "UTF-8",
                message = trimmed,
            )
            if (outcome.success) {
                _threadReaderState.update {
                    it.copy(isSubmittingComment = false, commentTargetFloor = null, commentError = null)
                }
                emitToast(outcome.message.ifBlank { "点评已发布" })
                val authorFilter = _threadReaderState.value.filterAuthorId.takeIf { it.isNotBlank() }
                fetchThreadPage(s.tid, s.currentPage, authorFilter)
            } else {
                _threadReaderState.update {
                    it.copy(isSubmittingComment = false, commentError = outcome.message)
                }
            }
        }
    }

    fun submitPollVote(optionIds: List<String>) {
        val s = _threadReaderState.value
        val detail = s.detail ?: return
        viewModelScope.launch {
            val outcome = repository.votePoll(
                fid = detail.fid,
                tid = s.tid,
                formhashHint = detail.formhash,
                optionIds = optionIds,
                charsetName = detail.charsetName,
            )
            emitToast(outcome.message)
            if (outcome.success) {
                fetchThreadPage(s.tid, s.currentPage, s.filterAuthorId.takeIf { it.isNotBlank() })
            }
        }
    }

    fun submitNewThread(fid: String, subject: String, message: String, onDone: (Boolean, String, Boolean) -> Unit) {
        viewModelScope.launch {
            val outcome = repository.submitNewThread(fid, subject, message)
            emitToast(outcome.message)
            if (outcome.success) {
                refreshBoardFeed()
            }
            onDone(outcome.success, outcome.message, outcome.requiresWebFallback || outcome.requiresLogin)
        }
    }

    fun openRateSheet(floor: PostFloor) {
        val tid = _threadReaderState.value.tid
        if (tid.isBlank()) return
        _threadReaderState.update {
            it.copy(
                rateTargetFloor = floor,
                isLoadingRateForm = true,
                rateForm = null,
                rateError = null,
                isSubmittingRate = false,
            )
        }
        viewModelScope.launch {
            when (val res = repository.fetchRateForm(tid, floor.pid)) {
                is LoadResult.Success -> _threadReaderState.update {
                    it.copy(isLoadingRateForm = false, rateForm = res.data, rateError = null)
                }
                is LoadResult.Error -> _threadReaderState.update {
                    it.copy(isLoadingRateForm = false, rateForm = null, rateError = res.message)
                }
            }
        }
    }

    fun dismissRateSheet() {
        _threadReaderState.update {
            it.copy(
                rateTargetFloor = null,
                isLoadingRateForm = false,
                isSubmittingRate = false,
                rateForm = null,
                rateError = null,
            )
        }
    }

    fun submitRate(scores: Map<String, String>, reason: String) {
        val s = _threadReaderState.value
        val form = s.rateForm ?: return
        if (s.isSubmittingRate) return
        _threadReaderState.update { it.copy(isSubmittingRate = true, rateError = null) }
        viewModelScope.launch {
            val outcome = repository.submitRate(
                tid = form.tid,
                pid = form.pid,
                formhash = form.formhash,
                charsetName = form.charsetName,
                scores = scores,
                reason = reason,
            )
            if (outcome.success) {
                _threadReaderState.update {
                    it.copy(
                        isSubmittingRate = false,
                        rateTargetFloor = null,
                        rateForm = null,
                        rateError = null,
                    )
                }
                emitToast(outcome.message.ifBlank { "评分成功" })
            } else {
                _threadReaderState.update {
                    it.copy(isSubmittingRate = false, rateError = outcome.message)
                }
            }
        }
    }

    // Native Account Screens
    fun openNotices() {
        pushRoute(AppRoute.Notices)
        loadNotices(_noticesState.value.activeTab)
    }

    fun selectNoticeTab(tab: NoticeTab) {
        _noticesState.update { it.copy(activeTab = tab) }
        loadNotices(tab)
    }

    fun refreshNotices() = loadNotices(_noticesState.value.activeTab)

    private fun loadNotices(tab: NoticeTab) {
        _noticesState.update { it.copy(isLoading = true, errorMessage = null, requiresLogin = false, isChallenge = false) }
        viewModelScope.launch {
            when (val res = repository.fetchNotices(isPm = tab == NoticeTab.PM, page = 1)) {
                is LoadResult.Success -> _noticesState.update {
                    it.copy(
                        isLoading = false,
                        items = res.data.items,
                        requiresLogin = res.data.requiresLogin,
                        errorMessage = null,
                    )
                }
                is LoadResult.Error -> _noticesState.update {
                    it.copy(isLoading = false, errorMessage = res.message, isChallenge = res.isChallenge)
                }
            }
        }
    }

    fun openMyThreads() {
        pushRoute(AppRoute.MyThreads)
        loadMyThreads(_myThreadsState.value.activeTab)
    }

    fun selectMyThreadsTab(tab: MyThreadsTab) {
        _myThreadsState.update { it.copy(activeTab = tab) }
        loadMyThreads(tab)
    }

    fun refreshMyThreads() = loadMyThreads(_myThreadsState.value.activeTab)

    private fun loadMyThreads(tab: MyThreadsTab) {
        _myThreadsState.update { it.copy(isLoading = true, errorMessage = null, isChallenge = false) }
        viewModelScope.launch {
            when (val res = repository.fetchMyThreads(tab, page = 1)) {
                is LoadResult.Success -> _myThreadsState.update {
                    it.copy(isLoading = false, items = res.data.items, errorMessage = null)
                }
                is LoadResult.Error -> _myThreadsState.update {
                    it.copy(isLoading = false, errorMessage = res.message, isChallenge = res.isChallenge)
                }
            }
        }
    }

    fun openCloudFavorites() {
        pushRoute(AppRoute.CloudFavorites)
        loadCloudFavorites()
    }

    fun refreshCloudFavorites() = loadCloudFavorites()

    private fun loadCloudFavorites() {
        _cloudFavoritesState.update { it.copy(isLoading = true, errorMessage = null, requiresLogin = false, isChallenge = false) }
        viewModelScope.launch {
            when (val res = repository.fetchCloudFavorites(page = 1)) {
                is LoadResult.Success -> _cloudFavoritesState.update {
                    it.copy(
                        isLoading = false,
                        items = res.data.items,
                        requiresLogin = res.data.requiresLogin,
                        errorMessage = null,
                    )
                }
                is LoadResult.Error -> _cloudFavoritesState.update {
                    it.copy(isLoading = false, errorMessage = res.message, isChallenge = res.isChallenge)
                }
            }
        }
    }

    fun openAccountProfile() {
        pushRoute(AppRoute.AccountProfile)
        refreshAccountInfo()
    }

    fun refreshAccountInfo() {
        viewModelScope.launch {
            val fetched = repository.fetchAccountInfo()
            if (fetched.isLoggedIn) {
                val cur = _account.value
                _account.value = AccountInfo(
                    isLoggedIn = true,
                    username = fetched.username.ifBlank { cur.username },
                    uid = fetched.uid.ifBlank { cur.uid },
                    noticeCount = maxOf(fetched.noticeCount, cur.noticeCount),
                    avatarUrl = fetched.avatarUrl.ifBlank { cur.avatarUrl },
                )
            }
        }
    }

    fun logoutAccount() {
        repository.logoutLocal()
        _account.value = AccountInfo()
        emitToast("已退出登录")
    }

    fun openUserSpace(uid: String, name: String) {
        if (uid.isBlank()) {
            emitToast("未获取到该用户 UID")
            return
        }
        pushRoute(AppRoute.UserSpace(uid, name))
        loadUserSpace(uid, name)
    }

    fun refreshUserSpace() {
        val s = _userSpaceState.value
        if (s.uid.isNotBlank()) loadUserSpace(s.uid, s.nameHint)
    }

    private fun loadUserSpace(uid: String, nameHint: String) {
        _userSpaceState.value = UserSpaceUiState(uid = uid, nameHint = nameHint, isLoading = true)
        viewModelScope.launch {
            when (val res = repository.fetchUserProfile(uid, nameHint)) {
                is LoadResult.Success -> _userSpaceState.update {
                    it.copy(isLoading = false, profile = res.data, errorMessage = null)
                }
                is LoadResult.Error -> _userSpaceState.update {
                    it.copy(isLoading = false, errorMessage = res.message, isChallenge = res.isChallenge)
                }
            }
        }
    }

    fun openNoticeTarget(notice: ForumNotice) {
        when {
            notice.tid.isNotBlank() -> openThreadById(notice.tid, notice.title)
            notice.targetUrl.isNotBlank() -> openSavedUrl(notice.targetUrl, notice.title, "thread")
            else -> emitToast("该提醒无关联帖子链接")
        }
    }

    private suspend fun fetchThreadPage(tid: String, page: Int, authorId: String?, append: Boolean = false) {
        when (val res = repository.loadThread(tid, page, authorId)) {
            is LoadResult.Success -> {
                val detail = res.data
                repository.recordHistory(
                    url = detail.canonicalUrl,
                    title = detail.title,
                    type = BookmarkType.THREAD,
                    boardName = detail.boardName,
                    page = detail.currentPage,
                )
                _threadReaderState.update { prev ->
                    if (append && prev.detail != null) {
                        val existingPids = prev.detail.posts.map { it.pid }.toHashSet()
                        val newPosts = detail.posts.filter { it.pid !in existingPids }
                        val mergedImages = (prev.detail.allImageUrls + detail.allImageUrls).distinct()
                        prev.copy(
                            detail = prev.detail.copy(
                                posts = prev.detail.posts + newPosts,
                                allImageUrls = mergedImages,
                                currentPage = detail.currentPage,
                                totalPages = maxOf(prev.detail.totalPages, detail.totalPages),
                                formhash = detail.formhash.ifBlank { prev.detail.formhash },
                            ),
                            isLoading = false,
                            isLoadingMore = false,
                            currentPage = detail.currentPage,
                            loadedMaxPage = maxOf(prev.loadedMaxPage, detail.currentPage),
                            errorMessage = null,
                            isChallenge = false,
                        )
                    } else {
                        prev.copy(
                            detail = detail,
                            isLoading = false,
                            isLoadingMore = false,
                            currentPage = detail.currentPage,
                            loadedMaxPage = detail.currentPage,
                            scrollResetKey = prev.scrollResetKey + 1,
                            errorMessage = null,
                            isChallenge = false,
                        )
                    }
                }
            }
            is LoadResult.Error -> {
                _threadReaderState.update {
                    it.copy(
                        isLoading = false,
                        isLoadingMore = false,
                        errorMessage = if (append) null else res.message,
                        isChallenge = if (append) false else res.isChallenge,
                    )
                }
                if (append) {
                    emitToast(res.message.ifBlank { "加载下一页失败" })
                }
            }
        }
    }

    fun toggleCurrentThreadBookmark() {
        val s = _threadReaderState.value
        if (s.tid.isBlank()) return
        viewModelScope.launch {
            val saved = repository.toggleBookmark(
                url = DiscuzUrls.canonicalThreadUrl(s.tid),
                title = s.detail?.title ?: s.initialTitle.ifBlank { "恩山帖子 #${s.tid}" },
                type = BookmarkType.THREAD,
                boardName = s.detail?.boardName.orEmpty(),
            )
            _threadReaderState.update { it.copy(isBookmarked = saved) }
            emitToast(if (saved) "已加入本地收藏" else "已取消收藏")
        }
    }

    fun saveReadingProgress(page: Int, floorIndex: Int, floorLabel: String) {
        val tid = _threadReaderState.value.tid
        if (tid.isBlank()) return
        viewModelScope.launch {
            repository.saveReadingProgress(
                url = DiscuzUrls.canonicalThreadUrl(tid),
                page = page,
                floorIndex = floorIndex,
                floorLabel = floorLabel,
            )
        }
    }

    fun dismissResumeBanner() {
        _threadReaderState.update { it.copy(showResumeBanner = false) }
    }

    // Search operations
    fun updateSearchQuery(query: String) {
        _searchState.update { it.copy(query = query) }
    }

    fun submitSearch(rawQuery: String) {
        val query = rawQuery.trim()
        if (query.isEmpty()) return
        viewModelScope.launch {
            repository.saveSearchQuery(query)
            _searchState.update {
                it.copy(query = query, hasSearched = true, isLoading = true, errorMessage = null, isChallenge = false)
            }
            when (val res = repository.loadSearch(query, 1)) {
                is LoadResult.Success -> {
                    _searchState.update {
                        it.copy(isLoading = false, results = res.data.items, errorMessage = null)
                    }
                }
                is LoadResult.Error -> {
                    _searchState.update {
                        it.copy(isLoading = false, results = emptyList(), errorMessage = res.message, isChallenge = res.isChallenge)
                    }
                }
            }
        }
    }

    fun clearSearchHistory() {
        viewModelScope.launch {
            repository.clearSearchHistory()
            emitToast("已清空搜索记录")
        }
    }

    // Library operations
    fun removeBookmark(url: String) {
        viewModelScope.launch {
            repository.removeBookmark(url)
            emitToast("已移出收藏夹")
        }
    }

    fun removeHistory(url: String) {
        viewModelScope.launch { repository.removeHistory(url) }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearHistory()
            emitToast("已清空浏览历史")
        }
    }

    // Preferences
    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun setFontSizePercent(percent: Int) {
        viewModelScope.launch { repository.setFontSizePercent(percent) }
    }

    fun setLineHeightScale(scale: Float) {
        viewModelScope.launch { repository.setLineHeightScale(scale) }
    }

    fun setDefaultOpenMode(mode: DefaultOpenMode) {
        viewModelScope.launch { repository.setDefaultOpenMode(mode) }
    }

    fun setEnhanceWebCss(enabled: Boolean) {
        viewModelScope.launch { repository.setEnhanceWebCss(enabled) }
    }

    fun clearCache() {
        repository.clearSessionCache()
        emitToast("已清理网页缓存（保留登录态）")
    }

    fun onWebSessionUpdated(domAccount: AccountInfo? = null) {
        val wasLoggedIn = _account.value.isLoggedIn
        if (domAccount != null && domAccount.isLoggedIn) {
            val prev = _account.value
            _account.value = AccountInfo(
                isLoggedIn = true,
                username = domAccount.username.ifBlank { prev.username },
                uid = domAccount.uid.ifBlank { prev.uid },
                noticeCount = maxOf(domAccount.noticeCount, prev.noticeCount),
                avatarUrl = domAccount.avatarUrl.ifBlank { prev.avatarUrl },
            )
        }

        viewModelScope.launch {
            val needAccountFetch = !(domAccount != null &&
                domAccount.isLoggedIn &&
                domAccount.username.isNotBlank() &&
                domAccount.uid.isNotBlank())

            if (needAccountFetch) {
                val fetched = repository.fetchAccountInfo()
                if (fetched.isLoggedIn) {
                    val cur = _account.value
                    val merged = AccountInfo(
                        isLoggedIn = true,
                        username = fetched.username.ifBlank { cur.username },
                        uid = fetched.uid.ifBlank { cur.uid },
                        noticeCount = maxOf(fetched.noticeCount, cur.noticeCount),
                        avatarUrl = fetched.avatarUrl.ifBlank { cur.avatarUrl },
                    )
                    _account.value = merged
                    if (!wasLoggedIn) {
                        val label = merged.username.ifBlank {
                            if (merged.uid.isNotBlank()) "UID ${merged.uid}" else "恩山账号"
                        }
                        emitToast("已登录：$label")
                    }
                } else if (domAccount?.isLoggedIn != true) {
                    _account.value = AccountInfo()
                } else if (!wasLoggedIn) {
                    val cur = _account.value
                    val label = cur.username.ifBlank {
                        if (cur.uid.isNotBlank()) "UID ${cur.uid}" else "恩山账号"
                    }
                    emitToast("已登录：$label")
                }
            } else if (!wasLoggedIn) {
                val cur = _account.value
                val label = cur.username.ifBlank {
                    if (cur.uid.isNotBlank()) "UID ${cur.uid}" else "恩山账号"
                }
                emitToast("已登录：$label")
            }

            // Avoid blasting multiple concurrent requests right after returning from a slider/login page
            var hitChallenge = false
            if (_feedState.value.items.isEmpty()) {
                when (val res = repository.loadFeed(_feedState.value.activeTab, 1)) {
                    is LoadResult.Success -> {
                        val feedAcc = res.data.account
                        if (feedAcc.isLoggedIn) {
                            val cur = _account.value
                            _account.value = AccountInfo(
                                isLoggedIn = true,
                                username = cur.username.ifBlank { feedAcc.username },
                                uid = cur.uid.ifBlank { feedAcc.uid },
                                noticeCount = maxOf(cur.noticeCount, feedAcc.noticeCount),
                                avatarUrl = cur.avatarUrl.ifBlank { feedAcc.avatarUrl },
                            )
                        }
                        _feedState.update {
                            it.copy(
                                items = res.data.items,
                                isLoading = false,
                                hasNextPage = res.data.hasNextPage,
                                errorMessage = null,
                                isChallenge = false,
                            )
                        }
                    }
                    is LoadResult.Error -> {
                        hitChallenge = res.isChallenge
                    }
                }
            }

            // Re-sync boards only when missing/errored and not immediately blocked by a challenge
            if (!hitChallenge && (boardsState.value.boards.isEmpty() || _boardsSyncState.value.errorMessage != null)) {
                syncBoards(silent = boardsState.value.boards.isNotEmpty())
            }

            // If user returned directly to an empty/errored BoardFeed screen, refresh it gently
            val topRoute = _routeStack.value.lastOrNull()
            if (!hitChallenge && topRoute is AppRoute.BoardFeed &&
                (_boardFeedState.value.items.isEmpty() || _boardFeedState.value.errorMessage != null)
            ) {
                val activeUrl = _boardFeedState.value.filterTabs
                    .firstOrNull { it.id == _boardFeedState.value.activeFilterId }
                    ?.takeIf { it.id != "all" }?.filterUrl
                fetchBoardFeedPage(topRoute.fid, page = 1, filterUrl = activeUrl, isRefresh = false)
            }

            // Always reload the current thread when returning from web login/verification so auth content shows immediately
            if (!hitChallenge && topRoute is AppRoute.ThreadReader) {
                val s = _threadReaderState.value
                val authorFilter = if (s.isOnlyAuthor) s.detail?.authorId?.takeIf { it.isNotBlank() } else null
                fetchThreadPage(topRoute.tid, s.currentPage, authorFilter)
            }
        }
    }

    fun showToast(message: String) = emitToast(message)

    private fun pushRoute(route: AppRoute) {
        _routeStack.update { it + route }
    }

    private fun emitToast(message: String) {
        _toastEvents.tryEmit(message)
    }

    override fun onCleared() {
        super.onCleared()
        repository.release()
    }

    class Factory(private val repository: ForumRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(repository) as T
        }
    }
}
