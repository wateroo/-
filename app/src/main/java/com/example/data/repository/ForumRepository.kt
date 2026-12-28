package com.example.data.repository

import com.example.data.local.BookmarkEntity
import com.example.data.local.ForumBoardEntity
import com.example.data.local.ForumDao
import com.example.data.local.HistoryEntity
import com.example.data.local.PreferencesRepository
import com.example.data.local.SearchHistoryEntity
import com.example.data.model.BookmarkType
import com.example.data.model.DefaultOpenMode
import com.example.data.model.FeedTab
import com.example.data.model.ForumBoard
import com.example.data.model.LoadResult
import com.example.data.model.MyThreadsTab
import com.example.data.model.PostFloor
import com.example.data.model.ThemeMode
import com.example.data.model.ThreadDetail
import com.example.data.model.UserPreferences
import com.example.data.remote.DiscuzUrls
import com.example.data.remote.ForumSessionEngine
import com.example.data.remote.NoticeListPayload
import com.example.data.remote.ReplyPostOutcome
import com.example.data.remote.ThreadListPayload
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ForumRepository(
    private val dao: ForumDao,
    private val prefs: PreferencesRepository,
    private val engine: ForumSessionEngine,
) {
    val preferences: Flow<UserPreferences> = prefs.preferences
    val bookmarks: Flow<List<BookmarkEntity>> = dao.observeBookmarks()
    val history: Flow<List<HistoryEntity>> = dao.observeHistory()
    val searchHistory: Flow<List<SearchHistoryEntity>> = dao.observeSearchHistory()
    val boards: Flow<List<ForumBoard>> = dao.observeBoards().map { entities ->
        entities.map {
            ForumBoard(
                fid = it.fid,
                url = it.url,
                name = it.name,
                groupName = it.groupName,
                summary = it.summary,
                isPinned = it.isPinned,
                sortOrder = it.sortOrder,
                lastSyncedAt = it.lastSyncedAt,
            )
        }
    }

    fun observeIsBookmarked(url: String): Flow<Boolean> = dao.observeIsBookmarked(url)

    suspend fun loadFeed(tab: FeedTab, page: Int): LoadResult<ThreadListPayload> =
        engine.fetchGuideFeed(tab, page)

    suspend fun loadBoardFeed(fid: String, page: Int, filterUrl: String? = null): LoadResult<ThreadListPayload> =
        engine.fetchBoardThreadList(fid, page, filterUrl)

    suspend fun loadSearch(keyword: String, page: Int): LoadResult<ThreadListPayload> =
        engine.fetchThreadList(DiscuzUrls.searchUrl(keyword, page))

    suspend fun loadThread(tid: String, page: Int, authorId: String?): LoadResult<ThreadDetail> =
        engine.fetchThreadDetail(tid, page, authorId)

    suspend fun submitThreadReply(
        tid: String,
        fid: String,
        formhashHint: String,
        charsetName: String,
        message: String,
        quoteFloor: PostFloor? = null,
    ): ReplyPostOutcome = engine.submitThreadReply(
        tid = tid,
        fid = fid,
        formhashHint = formhashHint,
        charsetName = charsetName,
        message = message,
        quoteFloor = quoteFloor,
    )

    suspend fun recommendThread(tid: String, formhashHint: String, doAdd: Boolean = true): ReplyPostOutcome =
        engine.recommendThread(tid, formhashHint, doAdd)

    suspend fun favoriteThreadCloud(tid: String, formhashHint: String): ReplyPostOutcome =
        engine.favoriteThreadCloud(tid, formhashHint)

    suspend fun submitFloorComment(
        tid: String,
        pid: String,
        formhashHint: String,
        charsetName: String,
        message: String,
    ): ReplyPostOutcome = engine.submitFloorComment(tid, pid, formhashHint, charsetName, message)

    suspend fun votePoll(
        fid: String,
        tid: String,
        formhashHint: String,
        optionIds: List<String>,
        charsetName: String,
    ): ReplyPostOutcome = engine.votePoll(fid, tid, formhashHint, optionIds, charsetName)

    suspend fun submitNewThread(fid: String, subject: String, message: String): ReplyPostOutcome =
        engine.submitNewThread(fid, subject, message)

    suspend fun fetchNotices(isPm: Boolean, page: Int): LoadResult<NoticeListPayload> =
        engine.fetchNotices(isPm, page)

    suspend fun fetchMyThreads(tab: MyThreadsTab, page: Int): LoadResult<ThreadListPayload> =
        engine.fetchMyThreads(tab, page)

    suspend fun fetchCloudFavorites(page: Int = 1): LoadResult<NoticeListPayload> =
        engine.fetchCloudFavorites(page)

    suspend fun fetchUserProfile(uid: String, nameHint: String = ""): LoadResult<com.example.data.model.UserProfileInfo> =
        engine.fetchUserProfile(uid, nameHint)

    suspend fun fetchRateForm(tid: String, pid: String): LoadResult<com.example.data.model.RateFormInfo> =
        engine.fetchRateForm(tid, pid)

    suspend fun submitRate(
        tid: String,
        pid: String,
        formhash: String,
        charsetName: String,
        scores: Map<String, String>,
        reason: String,
        sendNotice: Boolean = true,
    ): ReplyPostOutcome = engine.submitRate(tid, pid, formhash, charsetName, scores, reason, sendNotice)

    suspend fun syncBoards(): LoadResult<List<ForumBoard>> {
        val result = engine.fetchBoards()
        if (result is LoadResult.Success && result.data.isNotEmpty()) {
            saveBoards(result.data)
        }
        return result
    }

    suspend fun saveBoards(boards: List<ForumBoard>) {
        if (boards.isEmpty()) return
        val pinnedIds = dao.getPinnedBoardIds().toSet()
        val entities = boards.mapIndexed { index, board ->
            ForumBoardEntity(
                fid = board.fid,
                url = board.url,
                name = board.name,
                groupName = board.groupName,
                summary = board.summary,
                isPinned = board.fid in pinnedIds,
                sortOrder = index,
                lastSyncedAt = board.lastSyncedAt,
            )
        }
        if (entities.size >= 3) {
            dao.replaceBoards(entities)
        } else {
            dao.upsertBoards(entities)
        }
    }

    suspend fun toggleBoardPinned(board: ForumBoard) {
        dao.setBoardPinned(board.fid, !board.isPinned)
    }

    suspend fun toggleBookmark(url: String, title: String, type: BookmarkType, boardName: String = ""): Boolean {
        val exists = dao.isBookmarked(url)
        return if (exists) {
            dao.deleteBookmark(url)
            false
        } else {
            dao.upsertBookmark(
                BookmarkEntity(
                    url = url,
                    title = title,
                    type = type.key,
                    boardName = boardName,
                ),
            )
            true
        }
    }

    suspend fun removeBookmark(url: String) = dao.deleteBookmark(url)

    suspend fun recordHistory(
        url: String,
        title: String,
        type: BookmarkType,
        boardName: String = "",
        page: Int = 1,
    ) {
        val existing = dao.getHistory(url)
        dao.upsertHistory(
            HistoryEntity(
                url = url,
                title = title,
                type = type.key,
                boardName = boardName.ifBlank { existing?.boardName.orEmpty() },
                lastPage = page.coerceAtLeast(existing?.lastPage ?: 1),
                lastFloorIndex = existing?.lastFloorIndex ?: 0,
                lastFloorLabel = existing?.lastFloorLabel.orEmpty(),
                visitedAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun saveReadingProgress(url: String, page: Int, floorIndex: Int, floorLabel: String) {
        dao.updateReadingProgress(url, page, floorIndex, floorLabel)
    }

    suspend fun getReadingProgress(url: String): HistoryEntity? = dao.getHistory(url)

    suspend fun removeHistory(url: String) = dao.deleteHistory(url)

    suspend fun clearHistory() = dao.clearHistory()

    suspend fun saveSearchQuery(query: String) {
        val trimmed = query.trim()
        if (trimmed.isNotEmpty()) {
            dao.upsertSearchQuery(SearchHistoryEntity(query = trimmed))
        }
    }

    suspend fun removeSearchQuery(query: String) = dao.deleteSearchQuery(query)

    suspend fun clearSearchHistory() = dao.clearSearchHistory()

    suspend fun setThemeMode(mode: ThemeMode) = prefs.setThemeMode(mode)
    suspend fun setFontSizePercent(percent: Int) = prefs.setFontSizePercent(percent)
    suspend fun setLineHeightScale(scale: Float) = prefs.setLineHeightScale(scale)
    suspend fun setDefaultOpenMode(mode: DefaultOpenMode) = prefs.setDefaultOpenMode(mode)
    suspend fun setEnhanceWebCss(enabled: Boolean) = prefs.setEnhanceWebCss(enabled)

    suspend fun fetchAccountInfo(): com.example.data.model.AccountInfo = engine.fetchAccountInfo()

    fun logoutLocal() = com.example.data.remote.DiscuzHttpClient.clearAuthCookies()

    fun clearSessionCache() = engine.clearSessionCache()
    fun release() = engine.destroy()
}
