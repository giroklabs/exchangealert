package com.greego86.exchangealert

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// iOS AppTheme.swift와 같은 색·모양

object AppColors {
    val primary = Color(0xFFFFCC00)          // systemYellow
    val onPrimary = Color.Black
    val rising = Color(0xFFFF3B30)            // systemRed (한국 관례: 오르면 빨강)
    val falling = Color(0xFF007AFF)           // systemBlue
    val warning = Color(0xFFFF9500)           // systemOrange (목표가 선)
    val purple = Color(0xFFAF52DE)            // 평단 선

    /** 밝은 화면에서 노랑 글씨는 안 보여서 진한 금색 (iOS accentText) */
    @Composable fun accentText() = if (isSystemInDarkTheme()) Color(0xFFFFD60A) else Color(0xFFB07300)
    @Composable fun secondary() = MaterialTheme.colorScheme.onSurfaceVariant
    @Composable fun card() = MaterialTheme.colorScheme.surfaceContainer
    @Composable fun fieldBg() = if (isSystemInDarkTheme()) Color(0xFF1C1C1E) else Color(0xFFF2F2F7)
    @Composable fun fieldBorder() = if (isSystemInDarkTheme()) Color(0xFF3A3A3C) else Color(0xFFD1D1D6)
}

/** iOS CardView: 둥근 16, 안쪽 12, 옅은 그림자 */
@Composable
fun CardView(modifier: Modifier = Modifier, padding: Int = 12, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .shadow(4.dp, RoundedCornerShape(16.dp), ambientColor = Color.Black.copy(alpha = 0.06f), spotColor = Color.Black.copy(alpha = 0.06f))
            .clip(RoundedCornerShape(16.dp))
            .background(AppColors.card())
            .padding(padding.dp),
        content = content,
    )
}

/** 머리 아래 가는 줄 */
@Composable
fun TopSeparator() {
    HorizontalDivider(Modifier.padding(horizontal = 12.dp), thickness = 0.75.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
}

/** 계산기·알림 센터·설정 공용 머리: 제목 · (오른쪽 버튼) · 닫기 */
@Composable
fun SheetHeader(title: String, onClose: () -> Unit, trailing: @Composable RowScope.() -> Unit = {}) {
    Column(Modifier.statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            trailing()
            TextButton(onClick = onClose) { Text("닫기", color = AppColors.accentText(), fontSize = 17.sp) }
        }
        TopSeparator()
    }
}

/** 노란 바탕 큰 버튼 (iOS 주 버튼, 글씨 검정) */
@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, height: Int = 52, onClick: () -> Unit) {
    Box(
        modifier
            .fillMaxWidth()
            .height(height.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(AppColors.primary.copy(alpha = if (enabled) 1f else 0.4f))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = AppColors.onPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }
}

/** iOS 세그먼트 선택 (회색 바탕 위 흰 알약) */
@Composable
fun <T> Segmented(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    val dark = isSystemInDarkTheme()
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(9.dp))
            .background(if (dark) Color(0xFF2C2C2E) else Color(0xFFEEEEEF)).padding(2.dp),
    ) {
        options.forEach { o ->
            val on = o == selected
            val bg by animateColorAsState(if (on) (if (dark) Color(0xFF636366) else Color.White) else Color.Transparent, label = "seg")
            Box(
                Modifier.weight(1f).height(30.dp).clip(RoundedCornerShape(7.dp)).background(bg).clickable { onSelect(o) },
                contentAlignment = Alignment.Center,
            ) {
                Text(label(o), fontSize = 13.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1, textAlign = TextAlign.Center)
            }
        }
    }
}

/** iOS CustomTextFieldStyle 바탕 */
fun Modifier.fieldBackground(bg: Color, border: Color) =
    this.clip(RoundedCornerShape(12.dp)).background(bg).border(0.5.dp, border, RoundedCornerShape(12.dp))

@Composable
fun ProBadge() {
    Surface(color = AppColors.primary, shape = RoundedCornerShape(4.dp)) {
        Text("PRO", color = AppColors.onPrimary, fontSize = 11.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp))
    }
}

/** 이익 빨강, 손실 파랑 */
@Composable
fun profitColor(v: Double): Color = when { v > 0 -> AppColors.rising; v < 0 -> AppColors.falling; else -> AppColors.secondary() }
