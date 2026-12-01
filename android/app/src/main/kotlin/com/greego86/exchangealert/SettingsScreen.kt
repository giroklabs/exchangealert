package com.greego86.exchangealert

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** iOS SettingsView와 같은 줄: 광고 제거 · 별점 남기기 · 문의 · 기록랩스 다른 앱 · 처리방침 · 버전. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit, onRemoveAds: () -> Unit) {
    val ctx = LocalContext.current
    val isPro by ProStore.isPro.collectAsState()
    fun open(url: String) = ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    Scaffold(topBar = { TopAppBar(title = { Text("설정") }, navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "뒤로") } }) }) { p ->
        Column(Modifier.padding(p)) {
            @Composable fun row(text: String, onClick: () -> Unit) = ListItem(headlineContent = { Text(text) }, modifier = Modifier.clickable(onClick = onClick))
            if (!isPro) row("광고 제거", onRemoveAds)
            row("별점 남기기") { open("https://play.google.com/store/apps/details?id=${ctx.packageName}") }
            row("문의하기") { ctx.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:giroklabs@gmail.com?subject=" + Uri.encode("환율알라미 문의")))) }
            row("기록랩스의 다른 앱") { open("https://play.google.com/store/apps/developer?id=GIROK+Labs") }
            row("개인정보 처리방침") { open("https://giroklabs.github.io/privacy.html") }
            HorizontalDivider()
            Text("버전 ${ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName} · © 2026 GIROK Labs.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(16.dp))
        }
    }
}
