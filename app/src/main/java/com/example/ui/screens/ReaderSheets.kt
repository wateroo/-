package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ThemeMode
import com.example.data.model.UserPreferences
import com.example.ui.components.GlassSegmentedControl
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
