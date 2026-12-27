package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Article
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import androidx.compose.ui.platform.LocalContext
import com.example.R
import com.example.data.model.AccountInfo
import com.example.data.model.DefaultOpenMode
import com.example.data.model.ThemeMode
import com.example.data.model.UserPreferences
import com.example.data.remote.DiscuzUrls
import com.example.ui.components.GlassSegmentedControl
import com.example.ui.components.IosGroupedContainer
import com.example.ui.components.IosHairlineDivider
import com.example.ui.components.IosListRow
import com.example.ui.components.IosSectionHeader
import com.example.ui.components.IosSwitch
import com.example.ui.theme.EnshanGlass
import com.example.ui.theme.IosGreen
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlin.math.roundToInt

@Composable
fun ProfileScreen(
    account: AccountInfo,
    preferences: UserPreferences,
    bookmarkCount: Int,
    historyCount: Int,
    onOpenWeb: (String, String) -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onFontSizeChange: (Int) -> Unit,
    onDefaultOpenModeChange: (DefaultOpenMode) -> Unit,
    onEnhanceWebCssChange: (Boolean) -> Unit,
    onClearCache: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = EnshanGlass.palette
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_forum_banner)
    } else {
        null
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 116.dp),
        ) {
            item(key = "profile_large_title") {
                Text(
                    text = "我的",
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.6).sp,
                    color = glass.inkPrimary,
                    modifier = Modifier.padding(top = 2.dp, bottom = 12.dp),
                )
            }

            // Sleek monochrome iOS account banner card
            item(key = "account_card") {
                IosGroupedContainer(cornerRadius = 18.dp) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(2.3f)
                            .clickable {
                                val target = if (account.isLoggedIn) DiscuzUrls.MY_PROFILE_URL else DiscuzUrls.LOGIN_URL
                                onOpenWeb(target, if (account.isLoggedIn) "个人中心" else "登录无线助手")
                            },
                    ) {
                        AsyncImage(
                            model = R.drawable.img_forum_banner,
                            contentDescription = stringResource(R.string.cd_banner),
                            placeholder = previewPainter,
                            error = previewPainter,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color(0x14000000),
                                            Color(0xC80E0E10),
                                        ),
                                    ),
                                ),
                        )
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.22f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (account.isLoggedIn && account.avatarUrl.isNotBlank()) {
                                    SubcomposeAsyncImage(
                                        model = ImageRequest.Builder(LocalContext.current)
                                            .data(account.avatarUrl)
                                            .addHeader("Referer", "https://www.right.com.cn/forum/")
                                            .crossfade(true)
                                            .build(),
                                        contentDescription = account.username.ifBlank { "用户头像" },
                                        contentScale = ContentScale.Crop,
                                        error = {
                                            Icon(
                                                imageVector = Icons.Rounded.Person,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(28.dp),
                                            )
                                        },
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Person,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(28.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Text(
                                        text = when {
                                            account.isLoggedIn && account.username.isNotBlank() -> account.username
                                            account.isLoggedIn && account.uid.isNotBlank() -> "UID ${account.uid}"
                                            account.isLoggedIn -> "已登录无线助手"
                                            else -> "未登录无线助手"
                                        },
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White,
                                    )
                                    if (account.isLoggedIn) {
                                        Icon(
                                            Icons.Rounded.CheckCircle,
                                            contentDescription = "已登录",
                                            tint = IosGreen,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = if (account.isLoggedIn) {
                                        "收藏 $bookmarkCount · 足迹 $historyCount"
                                    } else {
                                        "登录后同步论坛消息与回复权限"
                                    },
                                    fontSize = 12.sp,
                                    color = Color.White.copy(alpha = 0.80f),
                                )
                            }
                            if (!account.isLoggedIn) {
                                Button(
                                    onClick = { onOpenWeb(DiscuzUrls.LOGIN_URL, "登录无线助手") },
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color.White,
                                        contentColor = Color(0xFF1C1C1E),
                                    ),
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("profile_login_button"),
                                ) {
                                    Text("登录", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                }
                            } else {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.7f),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Authentic iOS Settings section: Account
            item(key = "section_account") {
                IosSectionHeader(title = "账号与互动")
                IosGroupedContainer {
                    IosListRow(
                        icon = Icons.Outlined.Notifications,
                        title = "消息提醒",
                        trailingText = if (account.noticeCount > 0) "${account.noticeCount}" else null,
                        onClick = { onOpenWeb(DiscuzUrls.NOTICE_URL, "消息提醒") },
                    )
                    IosHairlineDivider(startIndent = 58.dp)
                    IosListRow(
                        icon = Icons.AutoMirrored.Rounded.Article,
                        title = "我的主题与回复",
                        onClick = { onOpenWeb(DiscuzUrls.MY_THREADS_URL, "我的主题") },
                    )
                    IosHairlineDivider(startIndent = 58.dp)
                    IosListRow(
                        icon = Icons.Outlined.BookmarkBorder,
                        title = "论坛云端收藏",
                        onClick = { onOpenWeb(DiscuzUrls.MY_FAVORITES_URL, "论坛收藏") },
                    )
                    IosHairlineDivider(startIndent = 58.dp)
                    IosListRow(
                        icon = Icons.Outlined.Person,
                        title = "个人空间与切换账号",
                        onClick = {
                            val target = if (account.isLoggedIn) DiscuzUrls.MY_PROFILE_URL else DiscuzUrls.LOGIN_URL
                            onOpenWeb(target, "个人中心")
                        },
                    )
                }
            }

            // Authentic iOS Settings section: Appearance & Reading
            item(key = "section_reading") {
                IosSectionHeader(title = "外观与阅读")
                IosGroupedContainer {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    ) {
                        Text(
                            text = "外观模式",
                            fontSize = 15.sp,
                            color = glass.inkPrimary,
                        )
                        Spacer(Modifier.height(10.dp))
                        val modes = ThemeMode.entries
                        GlassSegmentedControl(
                            options = modes.map { it.label },
                            selectedIndex = modes.indexOf(preferences.themeMode).coerceAtLeast(0),
                            onSelected = { onSelectTheme(modes[it]) },
                            modifier = Modifier.fillMaxWidth(),
                            tagPrefix = "profile_theme",
                        )
                    }
                    IosHairlineDivider()
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "默认阅读字号",
                                fontSize = 15.sp,
                                color = glass.inkPrimary,
                            )
                            Text(
                                text = "${preferences.fontSizePercent}%",
                                fontSize = 14.sp,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = glass.inkSecondary,
                            )
                        }
                        Slider(
                            value = preferences.fontSizePercent.toFloat(),
                            onValueChange = { onFontSizeChange((it / 5f).roundToInt() * 5) },
                            valueRange = 80f..150f,
                            colors = SliderDefaults.colors(
                                thumbColor = if (glass.isDark) Color.White else Color.White,
                                activeTrackColor = glass.inkPrimary,
                                inactiveTrackColor = if (glass.isDark) Color(0xFF3A3A3C) else Color(0xFFE5E5EA),
                            ),
                        )
                    }
                    IosHairlineDivider()
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    ) {
                        Text(
                            text = "默认打开方式",
                            fontSize = 15.sp,
                            color = glass.inkPrimary,
                        )
                        Spacer(Modifier.height(10.dp))
                        val openModes = DefaultOpenMode.entries
                        GlassSegmentedControl(
                            options = openModes.map { it.label },
                            selectedIndex = openModes.indexOf(preferences.defaultOpenMode).coerceAtLeast(0),
                            onSelected = { onDefaultOpenModeChange(openModes[it]) },
                            modifier = Modifier.fillMaxWidth(),
                            tagPrefix = "profile_open_mode",
                        )
                    }
                    IosHairlineDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "原网页外观增强",
                                fontSize = 15.sp,
                                color = glass.inkPrimary,
                            )
                            Text(
                                text = "自动注入深浅色与代码块滚动优化",
                                fontSize = 12.sp,
                                color = glass.inkTertiary,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        IosSwitch(
                            checked = preferences.enhanceWebCss,
                            onCheckedChange = onEnhanceWebCssChange,
                        )
                    }
                }
            }

            // Storage section
            item(key = "section_storage") {
                IosSectionHeader(title = "存储")
                IosGroupedContainer {
                    IosListRow(
                        icon = Icons.Outlined.CleaningServices,
                        title = "清理网页缓存",
                        subtitle = "保留账号登录状态与本地收藏",
                        showChevron = false,
                        onClick = onClearCache,
                    )
                }
            }
        }
    }
}
