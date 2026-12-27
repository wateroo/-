package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "bookmarks")
data class BookmarkEntity(
    @PrimaryKey val url: String,
    val title: String,
    val type: String, // "thread" or "board"
    val boardName: String = "",
    val savedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "history")
data class HistoryEntity(
    @PrimaryKey val url: String,
    val title: String,
    val type: String, // "thread" or "board"
    val boardName: String = "",
    val lastPage: Int = 1,
    val lastFloorIndex: Int = 0,
    val lastFloorLabel: String = "",
    val visitedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "forum_boards")
data class ForumBoardEntity(
    @PrimaryKey val fid: String,
    val url: String,
    val name: String,
    val groupName: String,
    val summary: String = "",
    val isPinned: Boolean = false,
    val sortOrder: Int = 0,
    val lastSyncedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey val query: String,
    val searchedAt: Long = System.currentTimeMillis(),
)
