package com.greego86.exchangealert

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** iOS AppSettingsView: 프로 줄 · 처리방침 · 텔레그램 · 달러인베스트 · 버전 · 제작사 */
@Composable
fun SettingsScreen(onClose: () -> Unit, onPro: () -> Unit) {
    val ctx = LocalContext.current
    val isPro by ProStore.isPro.collectAsState()
    fun open(url: String) = runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    val version = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).let { "${it.versionName} (${it.longVersionCode})" } }.getOrDefault("")

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SheetHeader("설정", onClose)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 20.dp, bottom = 40.dp).navigationBarsPadding()) {
            Row(
                Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(AppColors.card()).clickable(onClick = onPro).padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(painterResource(R.drawable.app_logo), null, Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)))
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("환율알라미 프로", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    Text(if (isPro) "사용 중 · 감사합니다" else "광고 제거 · 위젯 · 차트 평단선", fontSize = 15.sp, color = AppColors.secondary())
                }
                if (isPro) Icon(Icons.Filled.CheckCircle, null, tint = AppColors.accentText())
                else Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = AppColors.secondary())
            }
            Spacer(Modifier.height(20.dp))
            Column(Modifier.padding(horizontal = 20.dp).clip(RoundedCornerShape(12.dp)).background(AppColors.card())) {
                MenuRow(Icons.Filled.Lock, "개인정보 처리방침", Color(0xFF34C759)) { open("https://giroklabs.github.io/privacy.html") }
                RowDivider()
                MenuRow(Icons.AutoMirrored.Filled.Send, "텔레그램 채널", Color(0xFF007AFF)) { open("https://t.me/dollar_invest_pro") }
                RowDivider()
                MenuRow(Icons.Filled.Home, "달러인베스트 사이트", Color(0xFFFF9500)) { open("https://dollarinvest.pro") }
                RowDivider()
                ValueRow(Icons.Filled.Info, "현재 버전", version)
                RowDivider()
                ValueRow(Icons.Filled.Person, "제작사", "GIROK Labs.")
            }
        }
    }
}

@Composable private fun RowDivider() = HorizontalDivider(Modifier.padding(start = 60.dp), color = MaterialTheme.colorScheme.outlineVariant)

@Composable
private fun MenuRow(icon: ImageVector, title: String, tint: Color, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(24.dp)); Spacer(Modifier.width(16.dp))
        Text(title, fontSize = 17.sp, modifier = Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = AppColors.secondary())
    }
}

@Composable
private fun ValueRow(icon: ImageVector, title: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = Color.Gray, modifier = Modifier.size(24.dp)); Spacer(Modifier.width(16.dp))
        Text(title, fontSize = 17.sp, modifier = Modifier.weight(1f))
        Text(value, fontSize = 17.sp, color = AppColors.secondary())
    }
}
