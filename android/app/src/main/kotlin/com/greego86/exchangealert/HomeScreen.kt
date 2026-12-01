package com.greego86.exchangealert

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** iOS HomeView와 같은 구성으로 채운다: 제목(첫 글자만 색) · 안심 표시 · 카드 · 주 버튼 · 아래 배너. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(onSettings: () -> Unit) {
    val isPro by ProStore.isPro.collectAsState()
    Scaffold(
        topBar = { TopAppBar(title = {}, actions = { IconButton(onClick = onSettings) { Icon(Icons.Filled.Settings, contentDescription = "설정") } }) },
        bottomBar = { if (!isPro) AdBanner(Modifier.fillMaxWidth()) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text("환율알라미".take(1), color = MaterialTheme.colorScheme.primary, fontSize = 28.sp, fontWeight = FontWeight.Black)
                Text("환율알라미".drop(1), fontSize = 28.sp, fontWeight = FontWeight.Bold)
            }
            Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Text("원/달러 등 환율 조회와 목표 환율 알림", modifier = Modifier.padding(18.dp))
            }
            Button(onClick = { /* TODO: 핵심 기능. 일을 끝낸 순간에 ReviewAsk.didFinishTask(activity) */ }, modifier = Modifier.fillMaxWidth().height(54.dp)) { Text("시작하기") }
        }
    }
}
