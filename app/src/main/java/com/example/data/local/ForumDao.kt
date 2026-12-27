package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface ForumDao {
    // Bookmarks
    @Query("SELECT * FROM bookmarks ORDER BY savedAt DESC")
    fun observeBookmarks(): Flow<List<BookmarkEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM bookmarks WHERE url = :url)")
    fun observeIsBookmarked(url: String): Flow<Boolean>

    @Query("SELECT EXISTS(SELECT 1 FROM bookmarks WHERE url = :url)")
    suspend fun isBookmarked(url: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBookmark(bookmark: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE url = :url")
    suspend fun deleteBookmark(url: String)

    // History & reading progress
    @Query("SELECT * FROM history ORDER BY visitedAt DESC LIMIT 120")
    fun observeHistory(): Flow<List<HistoryEntity>>

    @Query("SELECT * FROM history WHERE url = :url LIMIT 1")
    suspend fun getHistory(url: String): HistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHistory(entry: HistoryEntity)

    @Query(
        "UPDATE history SET lastPage = :page, lastFloorIndex = :floorIndex, " +
            "lastFloorLabel = :floorLabel, visitedAt = :visitedAt WHERE url = :url"
    )
    suspend fun updateReadingProgress(
        url: String,
        page: Int,
        floorIndex: Int,
        floorLabel: String,
        visitedAt: Long = System.currentTimeMillis(),
    )

    @Query("DELETE FROM history WHERE url = :url")
    suspend fun deleteHistory(url: String)

    @Query("DELETE FROM history")
    suspend fun clearHistory()

    // Dynamic forum boards (strictly preserve synced webpage order instead of alphabetical sorting)
    @Query("SELECT * FROM forum_boards ORDER BY isPinned DESC, sortOrder ASC, rowid ASC")
    fun observeBoards(): Flow<List<ForumBoardEntity>>

    @Query("SELECT fid FROM forum_boards WHERE isPinned = 1")
    suspend fun getPinnedBoardIds(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBoards(boards: List<ForumBoardEntity>)

    @Query("DELETE FROM forum_boards")
    suspend fun clearBoards()

    @Transaction
    suspend fun replaceBoards(boards: List<ForumBoardEntity>) {
        clearBoards()
        upsertBoards(boards)
    }

    @Query("UPDATE forum_boards SET isPinned = :pinned WHERE fid = :fid")
    suspend fun setBoardPinned(fid: String, pinned: Boolean)

    // Search history
    @Query("SELECT * FROM search_history ORDER BY searchedAt DESC LIMIT 20")
    fun observeSearchHistory(): Flow<List<SearchHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSearchQuery(entry: SearchHistoryEntity)

    @Query("DELETE FROM search_history WHERE query = :query")
    suspend fun deleteSearchQuery(query: String)

    @Query("DELETE FROM search_history")
    suspend fun clearSearchHistory()
}
