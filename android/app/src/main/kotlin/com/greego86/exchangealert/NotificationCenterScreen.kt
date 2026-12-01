package com.greego86.exchangealert

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** iOS NotificationManagementPopup: 받은 알림 내역 · 밀어서 삭제 · 전체 삭제 · 알림 권한 설정 · 테스트 알림 */
@Composable
fun NotificationCenterScreen(onClose: () -> Unit) {
    val ctx = LocalContext.current
    val list by AppStore.history.collectAsState()
    var confirmClear by remember { mutableStateOf(false) }
    val askPermission = rememberNotificationPermission { granted ->
        if (granted) sendTest(ctx) else AppStore.addHistory("SYSTEM", "알림 권한이 거부되어 있습니다. 설정에서 권한을 허용해주세요.")
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SheetHeader("알림 센터", onClose) {
            if (list.isNotEmpty()) TextButton(onClick = { confirmClear = true }) { Text("전체 삭제", color = AppColors.secondary(), fontSize = 17.sp) }
        }
        if (list.isEmpty()) {
            Column(Modifier.weight(1f).fillMaxWidth().padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Filled.Notifications, null, tint = AppColors.secondary().copy(alpha = 0.5f), modifier = Modifier.size(36.dp))
                Spacer(Modifier.height(12.dp))
                Text("받은 알림이 없습니다", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(12.dp))
                Text("목표 환율 알림을 켜면 여기에 기록됩니다", fontSize = 15.sp, color = AppColors.secondary(), textAlign = TextAlign.Center)
            }
        } else {
            LazyColumn(Modifier.weight(1f)) {
                items(list, key = { it.id }) { n ->
                    val dismiss = rememberSwipeToDismissBoxState()
                    LaunchedEffect(dismiss.currentValue) {
                        if (dismiss.currentValue == SwipeToDismissBoxValue.EndToStart) AppStore.setHistory(AppStore.history.value.filterNot { it.id == n.id })
                    }
                    SwipeToDismissBox(dismiss, enableDismissFromStartToEnd = false, backgroundContent = {
                        Box(Modifier.fillMaxSize().background(AppColors.rising).padding(end = 20.dp), contentAlignment = Alignment.CenterEnd) { Text("삭제", color = androidx.compose.ui.graphics.Color.White) }
                    }) {
                        Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).padding(horizontal = 20.dp, vertical = 12.dp)) {
                            Row {
                                Text(if (n.currency == "SYSTEM") "테스트" else n.currency, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = AppColors.accentText(), modifier = Modifier.weight(1f))
                                Text(timeAgo(n.date), fontSize = 12.sp, color = AppColors.secondary())
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(n.message, fontSize = 17.sp)
                        }
                    }
                    HorizontalDivider(Modifier.padding(start = 20.dp), color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(Modifier.padding(horizontal = 20.dp, vertical = 12.dp).navigationBarsPadding(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(12.dp)).background(AppColors.card()).clickable { openNotificationSettings(ctx) },
                contentAlignment = Alignment.Center,
            ) { Text("알림 권한 설정", fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
            Box(
                Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(12.dp)).background(AppColors.primary).clickable {
                    if (Notifier.canNotify(ctx)) sendTest(ctx) else askPermission()
                },
                contentAlignment = Alignment.Center,
            ) { Text("테스트 알림", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = AppColors.onPrimary) }
        }
    }

    if (confirmClear) AlertDialog(
        onDismissRequest = { confirmClear = false },
        title = { Text("알림 내역 전체 삭제") }, text = { Text("되돌릴 수 없습니다.") },
        confirmButton = { TextButton(onClick = { AppStore.setHistory(emptyList()); confirmClear = false }) { Text("삭제", color = AppColors.rising) } },
        dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("취소", color = AppColors.secondary()) } },
    )
}

private fun sendTest(ctx: android.content.Context) {
    Notifier.show(ctx, "💱 환율알라미 테스트", "알림 기능이 정상적으로 작동합니다!")
    AppStore.addHistory("SYSTEM", if (Notifier.canNotify(ctx)) "테스트 알림이 발송되었습니다" else "알림이 꺼져 있습니다. '알림 권한 설정'에서 켜 주세요.")
}

/** 기기 언어와 관계없이 한국어로 (iOS와 같음): 방금 전 · N분 전 · N시간 전 · N일 전 · 날짜 */
internal fun timeAgo(t: Long, now: Long = System.currentTimeMillis()): String {
    val sec = (now - t) / 1000
    return when {
        kotlin.math.abs(sec) < 60 -> "방금 전"
        sec < 3600 -> "${sec / 60}분 전"
        sec < 86400 -> "${sec / 3600}시간 전"
        sec < 86400 * 7 -> "${sec / 86400}일 전"
        else -> java.text.SimpleDateFormat("M월 d일", java.util.Locale.KOREAN).format(java.util.Date(t))
    }
}

fun openNotificationSettings(ctx: android.content.Context) {
    val i = if (Build.VERSION.SDK_INT >= 26) Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
    else Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:${ctx.packageName}"))
    runCatching { ctx.startActivity(i) }
}

/** 알림 권한 묻기 (안드로이드 13+). 이미 있거나 낮은 버전이면 바로 결과를 돌려준다. */
@Composable
fun rememberNotificationPermission(onResult: (Boolean) -> Unit = {}): () -> Unit {
    val ctx = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onResult(it) }
    return remember(launcher) {
        {
            if (Build.VERSION.SDK_INT >= 33 && !Notifier.canNotify(ctx)) {
                AppStore.askedNotificationPermission = true
                launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else onResult(Notifier.canNotify(ctx))
        }
    }
}
