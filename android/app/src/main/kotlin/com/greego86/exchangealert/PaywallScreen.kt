package com.greego86.exchangealert

import android.app.Activity
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 광고 제거 한 번 구매(iOS PaywallView와 같은 말). 들어간 기능만 적는다(없는 기능을 팔면 Play 정책 위반). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaywallScreen(onClose: () -> Unit) {
    val ctx = LocalContext.current
    val isPro by ProStore.isPro.collectAsState()
    val product by ProStore.product.collectAsState()
    val state by ProStore.state.collectAsState()
    Scaffold(topBar = { TopAppBar(title = {}, actions = { IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = "닫기") } }) }) { p ->
        Column(Modifier.fillMaxSize().padding(p).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("광고 제거", fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Text("한 번 구매하면 하단 배너가 사라져요.\n구독이 아니라 다시 결제할 일이 없어요.", textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (isPro) Text("광고 제거를 구매했어요", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
            else Button(onClick = { (ctx as? Activity)?.let { ProStore.purchase(it) } }, enabled = state != ProStore.PurchaseState.Purchasing, modifier = Modifier.fillMaxWidth().height(54.dp)) {
                Text(product?.oneTimePurchaseOfferDetails?.formattedPrice?.let { "$it · 한 번 구매" } ?: "구매하기")
            }
            TextButton(onClick = { ProStore.refresh() }) { Text("구매 복원") }
            (state as? ProStore.PurchaseState.Failed)?.let { Text(it.message, color = MaterialTheme.colorScheme.error) }
        }
    }
}
