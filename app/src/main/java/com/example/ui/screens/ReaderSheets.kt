package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ExtractedResource
import com.example.data.model.PostBlock
import com.example.data.model.PostFloor
import com.example.data.model.ResourceKind
import com.example.data.model.ThemeMode
import com.example.data.model.UserPreferences
import com.example.ui.components.GlassIconButton
import com.example.ui.components.GlassSegmentedControl
import com.example.ui.components.GlassTagChip
import com.example.ui.components.IosGroupedContainer
import com.example.ui.components.IosHairlineDivider
import com.example.ui.theme.EnshanGlass
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderSettingsSheet(
    preferences: UserPreferences,
    onSelectTheme: (ThemeMode) -> Unit,
    onFontSizeChange: (Int) -> Unit,
    onLineHeightChange: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    val glass = EnshanGlass.palette
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = if (glass.isDark) Color(0xFF000000) else Color(0xFFF2F2F7),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "阅读外观",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = glass.inkPrimary,
                modifier = Modifier.padding(horizontal = 4.dp),
            )

            // Live typography preview card
            IosGroupedContainer {
                val previewSize = (15.5f * preferences.fontSizePercent / 100f).sp
                val previewLine = (15.5f * preferences.fontSizePercent / 100f * preferences.lineHeightScale).sp
                Text(
                    text = "预览：在 MT7986 硬路由上编译 OpenWrt 固件时，建议保留默认分区布局，刷机前请先备份 EEPROM 与编程器固件。",
                    fontSize = previewSize,
                    lineHeight = previewLine,
                    color = glass.inkPrimary,
                    modifier = Modifier.padding(16.dp),
                )
            }

            IosGroupedContainer {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                    Text(
                        text = "主题模式",
                        fontSize = 15.sp,
                        color = glass.inkPrimary,
                    )
                    Spacer(Modifier.height(10.dp))
                    val modes = ThemeMode.entries
                    GlassSegmentedControl(
                        options = modes.map { it.label },
                        selectedIndex = modes.indexOf(preferences.themeMode).coerceAtLeast(0),
                        onSelected = { idx -> onSelectTheme(modes[idx]) },
                        modifier = Modifier.fillMaxWidth(),
                        tagPrefix = "reader_theme",
                    )
                }

                IosHairlineDivider()

                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(text = "正文字号", fontSize = 15.sp, color = glass.inkPrimary)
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
                            thumbColor = Color.White,
                            activeTrackColor = glass.inkPrimary,
                            inactiveTrackColor = if (glass.isDark) Color(0xFF3A3A3C) else Color(0xFFE5E5EA),
                        ),
                        modifier = Modifier.testTag("reader_font_slider"),
                    )
                }

                IosHairlineDivider()

                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(text = "行距舒适度", fontSize = 15.sp, color = glass.inkPrimary)
                        Text(
                            text = String.format("%.1fx", preferences.lineHeightScale),
                            fontSize = 14.sp,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = glass.inkSecondary,
                        )
                    }
                    Slider(
                        value = preferences.lineHeightScale,
                        onValueChange = { onLineHeightChange((it * 10f).roundToInt() / 10f) },
                        valueRange = 1.3f..2.0f,
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = glass.inkPrimary,
                            inactiveTrackColor = if (glass.isDark) Color(0xFF3A3A3C) else Color(0xFFE5E5EA),
                        ),
                        modifier = Modifier.testTag("reader_line_height_slider"),
                    )
                }
            }
        }
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PageJumpSheet(
    currentPage: Int,
    totalPages: Int,
    onJump: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val glass = EnshanGlass.palette
    val safeTotal = totalPages.coerceAtLeast(1)
    var sliderPage by remember(currentPage) { mutableFloatStateOf(currentPage.coerceIn(1, safeTotal).toFloat()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = if (glass.isDark) Color(0xFF000000) else Color(0xFFF2F2F7),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "跳转页码",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = glass.inkPrimary,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "第 ${sliderPage.roundToInt()} 页 / 共 $safeTotal 页",
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = JetBrainsMonoFontFamily,
                color = glass.inkPrimary,
            )
            Spacer(Modifier.height(14.dp))
            if (safeTotal > 1) {
                Slider(
                    value = sliderPage,
                    onValueChange = { sliderPage = it },
                    valueRange = 1f..safeTotal.toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = glass.inkPrimary,
                        inactiveTrackColor = if (glass.isDark) Color(0xFF3A3A3C) else Color(0xFFE5E5EA),
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = {
                        onJump(1)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (glass.isDark) Color(0xFF2C2C2E) else Color.White,
                        contentColor = glass.inkPrimary,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                ) {
                    Text("首页")
                }
                Button(
                    onClick = {
                        onJump(sliderPage.roundToInt())
                        onDismiss()
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = glass.inkPrimary,
                        contentColor = if (glass.isDark) Color.Black else Color.White,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                ) {
                    Text("确定跳转")
                }
                Button(
                    onClick = {
                        onJump(safeTotal)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (glass.isDark) Color(0xFF2C2C2E) else Color.White,
                        contentColor = glass.inkPrimary,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                ) {
                    Text("尾页")
                }
            }
        }
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReplyComposerSheet(
    threadTitle: String,
    quoteFloor: PostFloor?,
    isSubmitting: Boolean,
    errorMessage: String?,
    requiresLogin: Boolean,
    requiresWebFallback: Boolean,
    onClearQuote: () -> Unit,
    onSubmit: (String) -> Unit,
    onOpenLogin: () -> Unit,
    onOpenWebReply: () -> Unit,
    onDismiss: () -> Unit,
) {
    val glass = EnshanGlass.palette
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var draft by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = if (glass.isDark) Color(0xFF000000) else Color(0xFFF2F2F7),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (quoteFloor != null) "引用回复 ${quoteFloor.floorLabel}" else "回复帖子",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = glass.inkPrimary,
                    )
                    Text(
                        text = threadTitle,
                        fontSize = 12.sp,
                        color = glass.inkTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                TextButton(onClick = onOpenWebReply, enabled = !isSubmitting) {
                    Text("原网页回复", fontSize = 12.sp)
                }
            }

            if (quoteFloor != null) {
                val snippet = quoteFloor.blocks.firstNotNullOfOrNull {
                    if (it is PostBlock.Paragraph) it.text else null
                }?.replace('\n', ' ')?.take(90).orEmpty()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(glass.quoteBackground)
                        .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${quoteFloor.author} · ${quoteFloor.floorLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = glass.inkSecondary,
                        )
                        if (snippet.isNotBlank()) {
                            Text(
                                text = snippet,
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.inkTertiary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    IconButton(onClick = onClearQuote, enabled = !isSubmitting) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "取消引用",
                            tint = glass.inkTertiary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = { Text("输入回复内容（发布后将自动刷新本页）") },
                enabled = !isSubmitting,
                minLines = 3,
                maxLines = 8,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("reply_input"),
            )

            if (!errorMessage.isNullOrBlank()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.error.copy(alpha = 0.12f))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                    if (requiresLogin || requiresWebFallback) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (requiresLogin) {
                                OutlinedButton(
                                    onClick = onOpenLogin,
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 14.dp),
                                    modifier = Modifier.height(36.dp),
                                ) {
                                    Text("去登录", fontSize = 12.sp)
                                }
                            }
                            if (requiresWebFallback) {
                                OutlinedButton(
                                    onClick = onOpenWebReply,
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 14.dp),
                                    modifier = Modifier.height(36.dp),
                                ) {
                                    Text("打开原网页回复", fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }

            Button(
                onClick = { onSubmit(draft) },
                enabled = !isSubmitting && draft.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = glass.inkPrimary,
                    contentColor = if (glass.isDark) Color.Black else Color.White,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("reply_submit_button"),
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = if (glass.isDark) Color.Black else Color.White,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("正在发布...")
                } else {
                    Text("发布回复", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResourceExtractorSheet(
    resources: List<ExtractedResource>,
    onCopyText: (String, String) -> Unit,
    onShareLink: (String, String) -> Unit,
    onOpenExternal: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val glass = EnshanGlass.palette
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = if (glass.isDark) Color(0xFF000000) else Color(0xFFF2F2F7),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "提取本页资源（${resources.size}）",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = glass.inkPrimary,
                )
            }

            if (resources.isEmpty()) {
                Text(
                    text = "当前页未检测到网盘链接、固件直链或论坛附件。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = glass.inkTertiary,
                    modifier = Modifier.padding(vertical = 20.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(resources, key = { it.id }) { item ->
                        IosGroupedContainer(cornerRadius = 14.dp) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenExternal(item.url) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = when (item.kind) {
                                        ResourceKind.ATTACHMENT -> Icons.Outlined.AttachFile
                                        ResourceKind.CLOUD_DRIVE -> Icons.Outlined.CloudDownload
                                        ResourceKind.FIRMWARE_LINK -> Icons.Outlined.FolderZip
                                    },
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        GlassTagChip(label = item.sourceTag.ifBlank { item.kind.label })
                                        if (item.floorLabel.isNotBlank()) {
                                            Text(
                                                text = item.floorLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = glass.inkTertiary,
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = item.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = glass.inkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = item.url,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = glass.inkTertiary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (item.code.isNotBlank()) {
                                        Spacer(Modifier.height(4.dp))
                                        Surface(
                                            onClick = { onCopyText(item.code, "已复制提取码：${item.code}") },
                                            shape = RoundedCornerShape(6.dp),
                                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                        ) {
                                            Text(
                                                text = "提取码：${item.code}（点此复制）",
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            )
                                        }
                                    }
                                }
                                GlassIconButton(
                                    icon = Icons.Rounded.ContentCopy,
                                    contentDescription = "复制链接",
                                    onClick = { onCopyText(item.url, "已复制资源链接") },
                                    visualSize = 34.dp,
                                )
                                GlassIconButton(
                                    icon = Icons.Rounded.Share,
                                    contentDescription = "分享链接",
                                    onClick = { onShareLink(item.label, item.url) },
                                    visualSize = 34.dp,
                                )
                                GlassIconButton(
                                    icon = Icons.Outlined.OpenInBrowser,
                                    contentDescription = "浏览器打开",
                                    onClick = { onOpenExternal(item.url) },
                                    visualSize = 34.dp,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FloorCommentSheet(
    floor: PostFloor,
    isSubmitting: Boolean,
    errorMessage: String?,
    onSubmit: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val glass = EnshanGlass.palette
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var draft by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = if (glass.isDark) Color(0xFF000000) else Color(0xFFF2F2F7),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "点评 ${floor.floorLabel} · ${floor.author}",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = glass.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = { Text("输入简短点评（最多约 200 字）") },
                enabled = !isSubmitting,
                minLines = 2,
                maxLines = 5,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            if (!errorMessage.isNullOrBlank()) {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Button(
                onClick = { onSubmit(draft) },
                enabled = !isSubmitting && draft.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = glass.inkPrimary,
                    contentColor = if (glass.isDark) Color.Black else Color.White,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                Text(if (isSubmitting) "正在提交..." else "发布点评", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewThreadSheet(
    boardName: String,
    onSubmit: (subject: String, message: String, onDone: (Boolean, String, Boolean) -> Unit) -> Unit,
    onOpenWebPost: () -> Unit,
    onDismiss: () -> Unit,
) {
    val glass = EnshanGlass.palette
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var subject by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var submitting by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var needWeb by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = { if (!submitting) onDismiss() },
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = if (glass.isDark) Color(0xFF000000) else Color(0xFFF2F2F7),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "发新帖 · $boardName",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = glass.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onOpenWebPost, enabled = !submitting) {
                    Text("原网页发帖", fontSize = 12.sp)
                }
            }
            OutlinedTextField(
                value = subject,
                onValueChange = { subject = it },
                placeholder = { Text("输入标题") },
                singleLine = true,
                enabled = !submitting,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = body,
                onValueChange = { body = it },
                placeholder = { Text("输入正文内容（如遇分类/验证码提示可一键切原网页）") },
                enabled = !submitting,
                minLines = 4,
                maxLines = 10,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            if (!errorMsg.isNullOrBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = errorMsg.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                    if (needWeb) {
                        OutlinedButton(onClick = onOpenWebPost, shape = CircleShape) {
                            Text("切换原网页发帖", fontSize = 12.sp)
                        }
                    }
                }
            }
            Button(
                onClick = {
                    submitting = true
                    errorMsg = null
                    needWeb = false
                    onSubmit(subject, body) { ok, msg, fallback ->
                        submitting = false
                        if (ok) {
                            onDismiss()
                        } else {
                            errorMsg = msg
                            needWeb = fallback
                        }
                    }
                },
                enabled = !submitting && subject.isNotBlank() && body.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = glass.inkPrimary,
                    contentColor = if (glass.isDark) Color.Black else Color.White,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                Text(if (submitting) "正在发布..." else "发布新帖", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RateFloorSheet(
    floor: PostFloor,
    isLoading: Boolean,
    isSubmitting: Boolean,
    form: com.example.data.model.RateFormInfo?,
    errorMessage: String?,
    onSubmit: (scores: Map<String, String>, reason: String) -> Unit,
    onOpenWebRate: () -> Unit,
    onDismiss: () -> Unit,
) {
    val glass = EnshanGlass.palette
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var reason by remember { mutableStateOf("") }
    var scoreInputs by remember(form) {
        mutableStateOf(form?.fields?.associate { it.name to "" } ?: emptyMap())
    }

    ModalBottomSheet(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = if (glass.isDark) Color(0xFF000000) else Color(0xFFF2F2F7),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "评分 ${floor.floorLabel} · ${floor.author}",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = glass.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onOpenWebRate, enabled = !isSubmitting) {
                    Text("原网页评分", fontSize = 12.sp)
                }
            }

            when {
                isLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.4.dp)
                    }
                }
                form != null && form.fields.isNotEmpty() -> {
                    form.fields.forEach { field ->
                        OutlinedTextField(
                            value = scoreInputs[field.name].orEmpty(),
                            onValueChange = { v ->
                                scoreInputs = scoreInputs.toMutableMap().apply { put(field.name, v) }
                            },
                            label = {
                                Text(
                                    buildString {
                                        append(field.label)
                                        if (field.rangeHint.isNotBlank()) append("（${field.rangeHint}）")
                                        if (field.todayLeft.isNotBlank()) append(" · 今日剩余 ${field.todayLeft}")
                                    },
                                )
                            },
                            singleLine = true,
                            enabled = !isSubmitting,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        placeholder = { Text("评分理由（可选）") },
                        singleLine = true,
                        enabled = !isSubmitting,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (!errorMessage.isNullOrBlank()) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    Button(
                        onClick = { onSubmit(scoreInputs, reason) },
                        enabled = !isSubmitting && scoreInputs.values.any { it.isNotBlank() && it != "0" },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = glass.inkPrimary,
                            contentColor = if (glass.isDark) Color.Black else Color.White,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                    ) {
                        Text(if (isSubmitting) "正在提交..." else "确认评分", fontWeight = FontWeight.SemiBold)
                    }
                }
                else -> {
                    Text(
                        text = errorMessage ?: "暂未获取到可评分项目，请确认已登录且有评分权限。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = glass.inkSecondary,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                    OutlinedButton(
                        onClick = onOpenWebRate,
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("在原网页打开评分")
                    }
                }
            }
        }
    }
}
