package com.example.data.model

import androidx.compose.runtime.Immutable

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
    NEW_THREAD("newthread", "最新主题"),
    NEW_REPLY("new", "最新回复"),
    HOT("hot", "论坛热帖"),
    DIGEST("digest", "精华帖子"),
}

enum class BookmarkType(val key: String, val label: String) {
    THREAD("thread", "帖子"),
    BOARD("board", "板块"),
}

enum class ResourceKind(val label: String) {
    ATTACHMENT("论坛附件"),
    CLOUD_DRIVE("网盘链接"),
    FIRMWARE_LINK("固件/下载"),
}

enum class NoticeTab(val key: String, val label: String) {
    SYSTEM("notice", "系统提醒"),
    PM("pm", "站内私信"),
}

enum class MyThreadsTab(val key: String, val label: String) {
    THREADS("thread", "我的主题"),
    REPLIES("reply", "我的回复"),
}

@Immutable
data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val fontSizePercent: Int = 100, // 80..150
    val lineHeightScale: Float = 1.6f, // 1.3..2.0
    val defaultOpenMode: DefaultOpenMode = DefaultOpenMode.NATIVE,
    val enhanceWebCss: Boolean = true,
)

@Immutable
data class AccountInfo(
    val isLoggedIn: Boolean = false,
    val username: String = "",
    val uid: String = "",
    val noticeCount: Int = 0,
    val avatarUrl: String = "",
)

@Immutable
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
    val summary: String = "",
    val imageUrls: List<String> = emptyList(),
    val isPinned: Boolean = false,
    val isDigest: Boolean = false,
    val hasImage: Boolean = false,
)

@Immutable
sealed interface PostBlock {
    @Immutable
    data class Paragraph(val text: String, val html: String = "") : PostBlock
    @Immutable
    data class Code(val content: String) : PostBlock
    @Immutable
    data class Quote(val author: String, val text: String) : PostBlock
    @Immutable
    data class Image(val url: String) : PostBlock
    @Immutable
    data class Attachment(val name: String, val meta: String, val url: String) : PostBlock
    @Immutable
    data class Notice(val text: String) : PostBlock
}

@Immutable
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

@Immutable
data class PollOption(
    val id: String,
    val label: String,
    val votes: String = "",
    val percent: Float = 0f,
)

@Immutable
data class ThreadDetail(
    val tid: String,
    val title: String,
    val canonicalUrl: String,
    val fid: String = "",
    val formhash: String = "",
    val charsetName: String = "UTF-8",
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
    val recommendCount: Int = 0,
    val rewardText: String = "",
    val isPoll: Boolean = false,
    val pollIsMultiple: Boolean = false,
    val pollOptions: List<PollOption> = emptyList(),
    val pollCanVote: Boolean = false,
)

@Immutable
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

@Immutable
data class BoardFilterTab(
    val id: String,
    val label: String,
    val filterUrl: String,
)

@Immutable
data class ExtractedResource(
    val id: String,
    val label: String,
    val url: String,
    val kind: ResourceKind,
    val sourceTag: String = "",
    val code: String = "",
    val floorLabel: String = "",
)

@Immutable
data class RateCreditField(
    val name: String,     // e.g. score1, score2
    val label: String,    // e.g. 贡献, 恩山币
    val rangeHint: String = "",
    val todayLeft: String = "",
)

@Immutable
data class RateFormInfo(
    val tid: String,
    val pid: String,
    val formhash: String,
    val charsetName: String = "UTF-8",
    val fields: List<RateCreditField> = emptyList(),
)

@Immutable
data class UserProfileInfo(
    val uid: String,
    val username: String = "",
    val avatarUrl: String = "",
    val groupName: String = "",
    val stats: List<Pair<String, String>> = emptyList(),
)

@Immutable
data class ForumNotice(
    val id: String,
    val title: String,
    val summary: String,
    val timeText: String,
    val targetUrl: String,
    val tid: String = "",
    val isUnread: Boolean = false,
)

sealed interface LoadResult<out T> {
    data class Success<T>(val data: T, val requiresChallenge: Boolean = false) : LoadResult<T>
    data class Error(val message: String, val url: String = "", val isChallenge: Boolean = false) : LoadResult<Nothing>
}
