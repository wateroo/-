package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.data.model.AccountInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ForumNotice
import com.example.data.model.MyThreadsTab
import com.example.data.model.NoticeTab
import com.example.data.model.ThreadSummary
import com.example.data.model.UserProfileInfo
import com.example.data.remote.DiscuzUrls
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassIconButton
import com.example.ui.components.GlassSegmentedControl
import com.example.ui.components.GlassStatusCard
import com.example.ui.components.GlassTagChip
import com.example.ui.components.ThreadListContent
import com.example.ui.theme.EnshanGlass
import com.example.ui.theme.JetBrainsMonoFontFamily

@Immutable
data class NoticesUiState(
    val activeTab: NoticeTab = NoticeTab.SYSTEM,
    val items: List<ForumNotice> = emptyList(),
    val isLoading: Boolean = false,
    val requiresLogin: Boolean = false,
    val errorMessage: String? = null,
    val isChallenge: Boolean = false,
)

@Immutable
data class MyThreadsUiState(
    val activeTab: MyThreadsTab = MyThreadsTab.THREADS,
    val items: List<ThreadSummary> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val isChallenge: Boolean = false,
)

@Immutable
data class CloudFavoritesUiState(
    val items: List<ForumNotice> = emptyList(),
    val isLoading: Boolean = false,
    val requiresLogin: Boolean = false,
    val errorMessage: String? = null,
    val isChallenge: Boolean = false,
)

@Composable
fun NoticesScreen(
    state: NoticesUiState,
    onSelectTab: (NoticeTab) -> Unit,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
    onOpenNotice: (ForumNotice) -> Unit,
    onOpenLogin: () -> Unit,
    onOpenWeb: (String) -> Unit,
) {
    BackHandler { onBack() }
    val glass = EnshanGlass.palette
    val tabs = NoticeTab.entries

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "返回", onBack)
            Spacer(Modifier.width(8.dp))
            Text(
                text = "消息提醒",
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = glass.inkPrimary,
                modifier = Modifier.weight(1f),
            )
            GlassIconButton(Icons.Rounded.Language, "原网页", {
                onOpenWeb(DiscuzUrls.myNoticesUrl(isPm = state.activeTab == NoticeTab.PM, page = 1))
            })
            GlassIconButton(Icons.Rounded.Refresh, "刷新", onRefresh)
        }

        GlassSegmentedControl(
            options = tabs.map { it.label },
            selectedIndex = tabs.indexOf(state.activeTab).coerceAtLeast(0),
            onSelected = { onSelectTab(tabs[it]) },
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            tagPrefix = "notices_tab",
        )

        Box(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            when {
                state.isLoading && state.items.isEmpty() -> CircularProgressIndicator(modifier = Modifier.size(28.dp))
                state.requiresLogin -> GlassStatusCard(
                    icon = Icons.Outlined.Notifications,
                    title = "请先登录",
                    subtitle = "登录恩山账号后即可原生查看系统提醒与私信",
                    primaryActionLabel = "去登录",
                    onPrimaryAction = onOpenLogin,
                    secondaryActionLabel = "刷新",
                    onSecondaryAction = onRefresh,
                )
                state.errorMessage != null && state.items.isEmpty() -> GlassStatusCard(
                    icon = Icons.Rounded.Language,
                    title = "暂未加载到消息",
                    subtitle = state.errorMessage,
                    primaryActionLabel = "打开原网页",
                    onPrimaryAction = {
                        onOpenWeb(DiscuzUrls.myNoticesUrl(isPm = state.activeTab == NoticeTab.PM, page = 1))
                    },
                    secondaryActionLabel = "重试",
                    onSecondaryAction = onRefresh,
                )
                state.items.isEmpty() -> Text(
                    text = "暂无${state.activeTab.label}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = glass.inkTertiary,
                )
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(state.items, key = { it.id }) { item ->
                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenNotice(item) },
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = glass.inkPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (item.isUnread) {
                                        Spacer(Modifier.width(6.dp))
                                        GlassTagChip("未读")
                                    }
                                }
                                if (item.summary.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = item.summary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = glass.inkSecondary,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (item.timeText.isNotBlank()) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = item.timeText,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = glass.inkTertiary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MyThreadsScreen(
    state: MyThreadsUiState,
    onSelectTab: (MyThreadsTab) -> Unit,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
    onOpenThread: (ThreadSummary) -> Unit,
    onOpenWeb: (String) -> Unit,
) {
    BackHandler { onBack() }
    val glass = EnshanGlass.palette
    val tabs = MyThreadsTab.entries

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "返回", onBack)
            Spacer(Modifier.width(8.dp))
            Text(
                text = "我的主题与回复",
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = glass.inkPrimary,
                modifier = Modifier.weight(1f),
            )
            GlassIconButton(Icons.Rounded.Language, "原网页", {
                onOpenWeb(DiscuzUrls.myThreadsUrl(type = state.activeTab.key, page = 1))
            })
            GlassIconButton(Icons.Rounded.Refresh, "刷新", onRefresh)
        }

        GlassSegmentedControl(
            options = tabs.map { it.label },
            selectedIndex = tabs.indexOf(state.activeTab).coerceAtLeast(0),
            onSelected = { onSelectTab(tabs[it]) },
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            tagPrefix = "my_threads_tab",
        )

        ThreadListContent(
            items = state.items,
            isLoading = state.isLoading,
            isRefreshing = false,
            isLoadingMore = false,
            hasNextPage = false,
            errorMessage = state.errorMessage,
            isChallenge = state.isChallenge,
            emptyTitle = "暂无${state.activeTab.label}",
            emptySubtitle = "登录后可在原网页或此处刷新查看",
            listTag = "my_threads_list",
            onRefresh = onRefresh,
            onLoadMore = {},
            onOpenThread = onOpenThread,
            onOpenWeb = {
                onOpenWeb(DiscuzUrls.myThreadsUrl(type = state.activeTab.key, page = 1))
            },
            bottomPadding = 24.dp,
            modifier = Modifier
                .widthIn(max = 760.dp)
                .weight(1f)
                .fillMaxWidth(),
        )
    }
}

@Composable
fun CloudFavoritesScreen(
    state: CloudFavoritesUiState,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
    onOpenFavorite: (ForumNotice) -> Unit,
    onOpenLogin: () -> Unit,
    onOpenWeb: (String) -> Unit,
) {
    BackHandler { onBack() }
    val glass = EnshanGlass.palette

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "返回", onBack)
            Spacer(Modifier.width(8.dp))
            Text(
                text = "论坛云端收藏",
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = glass.inkPrimary,
                modifier = Modifier.weight(1f),
            )
            GlassIconButton(Icons.Rounded.Language, "原网页", {
                onOpenWeb(DiscuzUrls.MY_FAVORITES_URL)
            })
            GlassIconButton(Icons.Rounded.Refresh, "刷新", onRefresh)
        }

        Box(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            when {
                state.isLoading && state.items.isEmpty() -> CircularProgressIndicator(modifier = Modifier.size(28.dp))
                state.requiresLogin -> GlassStatusCard(
                    icon = Icons.Outlined.BookmarkBorder,
                    title = "请先登录",
                    subtitle = "登录恩山账号后即可同步查看云端收藏",
                    primaryActionLabel = "去登录",
                    onPrimaryAction = onOpenLogin,
                    secondaryActionLabel = "刷新",
                    onSecondaryAction = onRefresh,
                )
                state.errorMessage != null && state.items.isEmpty() -> GlassStatusCard(
                    icon = Icons.Rounded.Language,
                    title = "暂未加载到云端收藏",
                    subtitle = state.errorMessage,
                    primaryActionLabel = "打开原网页",
                    onPrimaryAction = { onOpenWeb(DiscuzUrls.MY_FAVORITES_URL) },
                    secondaryActionLabel = "重试",
                    onSecondaryAction = onRefresh,
                )
                state.items.isEmpty() -> Text(
                    text = "暂无云端收藏",
                    style = MaterialTheme.typography.bodyMedium,
                    color = glass.inkTertiary,
                )
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(state.items, key = { it.id }) { item ->
                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenFavorite(item) },
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = glass.inkPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (item.timeText.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = item.timeText,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = glass.inkTertiary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Immutable
data class UserSpaceUiState(
    val uid: String = "",
    val nameHint: String = "",
    val profile: UserProfileInfo? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val isChallenge: Boolean = false,
)

@Composable
fun UserSpaceScreen(
    state: UserSpaceUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onCopyLink: (String) -> Unit,
    onOpenWeb: (String) -> Unit,
) {
    BackHandler { onBack() }
    val glass = EnshanGlass.palette
    val profile = state.profile
    val displayName = profile?.username?.ifBlank { state.nameHint } ?: state.nameHint.ifBlank { "UID ${state.uid}" }
    val profileUrl = DiscuzUrls.userSpaceUrl(state.uid)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "返回", onBack)
            Spacer(Modifier.width(8.dp))
            Text(
                text = displayName,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = glass.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            GlassIconButton(Icons.Rounded.Language, "原网页", { onOpenWeb(profileUrl) })
            GlassIconButton(Icons.Rounded.Refresh, "刷新", onRefresh)
        }

        Box(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            when {
                state.isLoading && profile == null -> CircularProgressIndicator(modifier = Modifier.size(28.dp))
                state.errorMessage != null && profile == null -> GlassStatusCard(
                    icon = Icons.Rounded.Language,
                    title = "暂未加载到用户资料",
                    subtitle = state.errorMessage,
                    primaryActionLabel = "打开原网页",
                    onPrimaryAction = { onOpenWeb(profileUrl) },
                    secondaryActionLabel = "重试",
                    onSecondaryAction = onRefresh,
                )
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(key = "user_header") {
                        GlassCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(60.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    SubcomposeAsyncImage(
                                        model = ImageRequest.Builder(LocalContext.current)
                                            .data(profile?.avatarUrl?.ifBlank {
                                                "${DiscuzUrls.FORUM_BASE}uc_server/avatar.php?uid=${state.uid}&size=middle"
                                            })
                                            .addHeader("Referer", "https://www.right.com.cn/forum/")
                                            .crossfade(true)
                                            .build(),
                                        contentDescription = displayName,
                                        contentScale = ContentScale.Crop,
                                        error = {
                                            Icon(Icons.Rounded.Person, null, tint = glass.inkPrimary, modifier = Modifier.size(30.dp))
                                        },
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                                Spacer(Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = displayName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = glass.inkPrimary,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "UID ${state.uid}${if (!profile?.groupName.isNullOrBlank()) " · ${profile?.groupName}" else ""}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = glass.inkSecondary,
                                    )
                                }
                            }
                        }
                    }

                    if (!profile?.stats.isNullOrEmpty()) {
                        item(key = "user_stats") {
                            GlassCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                                Column(modifier = Modifier.padding(vertical = 6.dp)) {
                                    profile?.stats.orEmpty().forEach { (k, v) ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp, vertical = 10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(k, style = MaterialTheme.typography.bodySmall, color = glass.inkTertiary)
                                            Spacer(Modifier.width(12.dp))
                                            Text(
                                                v,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Medium,
                                                color = glass.inkPrimary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item(key = "user_actions") {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = { onCopyLink(profileUrl) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(44.dp),
                            ) {
                                Text("复制空间链接")
                            }
                            Button(
                                onClick = { onOpenWeb(profileUrl) },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = glass.inkPrimary,
                                    contentColor = if (glass.isDark) Color.Black else Color.White,
                                ),
                                modifier = Modifier.weight(1f).height(44.dp),
                            ) {
                                Text("原网页空间")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AccountProfileScreen(
    account: AccountInfo,
    bookmarkCount: Int,
    historyCount: Int,
    onBack: () -> Unit,
    onRefreshAccount: () -> Unit,
    onOpenNotices: () -> Unit,
    onOpenMyThreads: () -> Unit,
    onOpenCloudFavorites: () -> Unit,
    onLoginOrSwitch: () -> Unit,
    onLogout: () -> Unit,
) {
    BackHandler { onBack() }
    val glass = EnshanGlass.palette

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "返回", onBack)
            Spacer(Modifier.width(8.dp))
            Text(
                text = "账号与个人空间",
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = glass.inkPrimary,
                modifier = Modifier.weight(1f),
            )
            GlassIconButton(Icons.Rounded.Refresh, "同步账号", onRefreshAccount)
        }

        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "acc_header") {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (account.isLoggedIn && account.avatarUrl.isNotBlank()) {
                                SubcomposeAsyncImage(
                                    model = ImageRequest.Builder(LocalContext.current)
                                        .data(account.avatarUrl)
                                        .addHeader("Referer", "https://www.right.com.cn/forum/")
                                        .crossfade(true)
                                        .build(),
                                    contentDescription = account.username,
                                    contentScale = ContentScale.Crop,
                                    error = {
                                        Icon(Icons.Rounded.Person, null, tint = glass.inkPrimary, modifier = Modifier.size(30.dp))
                                    },
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Icon(Icons.Rounded.Person, null, tint = glass.inkPrimary, modifier = Modifier.size(30.dp))
                            }
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = when {
                                        account.isLoggedIn && account.username.isNotBlank() -> account.username
                                        account.isLoggedIn && account.uid.isNotBlank() -> "UID ${account.uid}"
                                        account.isLoggedIn -> "已登录恩山账号"
                                        else -> "未登录"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = glass.inkPrimary,
                                )
                                if (account.isLoggedIn) {
                                    Icon(Icons.Rounded.CheckCircle, null, tint = Color(0xFF34C759), modifier = Modifier.size(16.dp))
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (account.isLoggedIn) {
                                    "UID ${account.uid.ifBlank { "-" }} · 提醒 ${account.noticeCount}"
                                } else {
                                    "登录后同步消息、云收藏与发帖回帖权限"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.inkSecondary,
                            )
                            Text(
                                text = "本地收藏 $bookmarkCount · 浏览足迹 $historyCount",
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.inkTertiary,
                            )
                        }
                    }
                }
            }

            item(key = "acc_quick") {
                GlassCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onOpenNotices)
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("消息提醒与私信", color = glass.inkPrimary, style = MaterialTheme.typography.bodyMedium)
                            Text(if (account.noticeCount > 0) "${account.noticeCount} 条" else "查看", color = glass.inkTertiary, style = MaterialTheme.typography.bodySmall)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onOpenMyThreads)
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("我的主题与回复", color = glass.inkPrimary, style = MaterialTheme.typography.bodyMedium)
                            Text("查看", color = glass.inkTertiary, style = MaterialTheme.typography.bodySmall)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onOpenCloudFavorites)
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("论坛云端收藏", color = glass.inkPrimary, style = MaterialTheme.typography.bodyMedium)
                            Text("查看", color = glass.inkTertiary, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            item(key = "acc_actions") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onLoginOrSwitch,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = glass.inkPrimary,
                            contentColor = if (glass.isDark) Color.Black else Color.White,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                    ) {
                        Text(if (account.isLoggedIn) "切换账号 / 重新登录" else "登录恩山账号", fontWeight = FontWeight.SemiBold)
                    }
                    if (account.isLoggedIn) {
                        OutlinedButton(
                            onClick = onLogout,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                        ) {
                            Text("退出当前登录", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}
