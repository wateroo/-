package com.example.data.model

enum class ThemeMode(val label: String) {
    SYSTEM("跟随系统"),
    LIGHT("浅色冰透"),
    DARK("深色黑曜"),
}

enum class DefaultOpenMode(val label: String) {
    NATIVE("原生阅读"),
    WEB("原网页"),
}

enum class FeedTab(val key: String, val label: String) {
    HOT("hot", "热门"),
    NEW_THREAD("newthread", "最新"),
    DIGEST("digest", "精华"),
    NEW_REPLY("new", "回复"),
}

enum class BookmarkType(val key: String, val label: String) {
    THREAD("thread", "帖子"),
    BOARD("board", "板块"),
}

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val fontSizePercent: Int = 100, // 80..150
    val lineHeightScale: Float = 1.6f, // 1.3..2.0
    val defaultOpenMode: DefaultOpenMode = DefaultOpenMode.NATIVE,
    val enhanceWebCss: Boolean = true,
)

data class AccountInfo(
    val isLoggedIn: Boolean = false,
    val username: String = "",
    val uid: String = "",
    val noticeCount: Int = 0,
    val avatarUrl: String = "",
)

data class ThreadSummary(
    val tid: String,
    val url: String,
    val title: String,
    val boardName: String = "",
    val categoryTag: String = "",
    val author: String = "",
    val authorId: String = "",
    val timeText: String = "",
    val replies: String = "",
    val views: String = "",
    val isPinned: Boolean = false,
    val isDigest: Boolean = false,
    val hasImage: Boolean = false,
)

sealed interface PostBlock {
    data class Paragraph(val text: String) : PostBlock
    data class Code(val content: String) : PostBlock
    data class Quote(val author: String, val text: String) : PostBlock
    data class Image(val url: String) : PostBlock
    data class Attachment(val name: String, val meta: String, val url: String) : PostBlock
    data class Notice(val text: String) : PostBlock
}

data class PostFloor(
    val pid: String,
    val floorLabel: String,
    val author: String,
    val authorId: String,
    val authorTitle: String = "",
    val avatarUrl: String = "",
    val timeText: String = "",
    val isAuthor: Boolean = false,
    val blocks: List<PostBlock>,
)

data class ThreadDetail(
    val tid: String,
    val title: String,
    val canonicalUrl: String,
    val boardName: String = "",
    val boardUrl: String = "",
    val authorId: String = "",
    val currentPage: Int = 1,
    val totalPages: Int = 1,
    val totalReplies: String = "",
    val isOnlyAuthor: Boolean = false,
    val posts: List<PostFloor> = emptyList(),
    val replyUrl: String = "",
    val allImageUrls: List<String> = emptyList(),
    val requiresWebFallback: Boolean = false,
    val fallbackReason: String = "",
)

data class ForumBoard(
    val fid: String,
    val url: String,
    val name: String,
    val groupName: String,
    val summary: String = "",
    val isPinned: Boolean = false,
    val sortOrder: Int = 0,
    val lastSyncedAt: Long = 0L,
)

sealed interface LoadResult<out T> {
    data class Success<T>(val data: T, val requiresChallenge: Boolean = false) : LoadResult<T>
    data class Error(val message: String, val url: String = "", val isChallenge: Boolean = false) : LoadResult<Nothing>
}
