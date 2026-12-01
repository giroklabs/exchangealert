package com.greego86.exchangealert

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * iOS ProView: 환율알라미 프로 (한 번 결제, 평생). 안드로이드에 실제로 들어간 기능만 적는다
 * (없는 기능을 팔면 Play 정책 위반). 안드로이드는 잠금화면 위젯이 없어 홈 화면 위젯만 적는다.
 */
@Composable
fun ProScreen(onClose: () -> Unit) {
    val ctx = LocalContext.current
    val isPro by ProStore.isPro.collectAsState()
    val product by ProStore.product.collectAsState()
    val state by ProStore.state.collectAsState()
    LaunchedEffect(Unit) { ProStore.loadProduct() }

    val features: List<Triple<ImageVector, String, String>> = listOf(
        Triple(Icons.Filled.Clear, "광고 제거", "화면 아래 배너 광고가 사라집니다"),
        Triple(Icons.Filled.Home, "홈 화면 위젯", "앱을 열지 않고 환율을 바로 확인합니다"),
        Triple(Icons.Filled.Edit, "차트에 평단·목표가 선", "내 평균 매수가와 알림 목표가를 차트에 표시합니다"),
    )

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SheetHeader("환율알라미 프로", onClose)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (isPro) "프로를 사용 중입니다" else "한 번 결제로 평생 사용", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text(if (isPro) "응원해 주셔서 감사합니다." else "구독이 아닙니다. 추가 결제 없이 앞으로의 업데이트에도 계속 적용됩니다.",
                    fontSize = 15.sp, color = AppColors.secondary())
            }
            CardView(padding = 16) {
                features.forEachIndexed { i, (icon, title, detail) ->
                    if (i > 0) Spacer(Modifier.height(18.dp))
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(icon, null, tint = AppColors.accentText(), modifier = Modifier.width(28.dp))
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text(title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                            Text(detail, fontSize = 15.sp, color = AppColors.secondary())
                        }
                    }
                }
            }
            Text("환율 알림, 환율 추이 차트, 환차익 계산기는 지금처럼 무료로 계속 사용할 수 있습니다.", fontSize = 11.sp, color = AppColors.secondary())
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 10.dp, bottom = 12.dp).navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            if (isPro) {
                Row(Modifier.height(52.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.CheckCircle, null, tint = AppColors.accentText()); Spacer(Modifier.width(6.dp))
                    Text("프로 활성화됨", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = AppColors.accentText())
                }
            } else {
                val price = product?.oneTimePurchaseOfferDetails?.formattedPrice
                val busy = state == ProStore.PurchaseState.Purchasing
                PrimaryButton(if (busy) "결제 진행 중…" else price?.let { "${it}에 평생 이용권 구매" } ?: "프로 구매하기", enabled = !busy) {
                    (ctx as? Activity)?.let { ProStore.purchase(it) }
                }
            }
            Text("구매 복원", fontSize = 15.sp, color = AppColors.secondary(), modifier = Modifier.padding(top = 12.dp).clickable {
                ProStore.refresh { pro -> restoreMessage = if (pro) "프로가 복원되었습니다." else "복원할 구매 내역이 없습니다." }
            })
        }
    }

    val message = (state as? ProStore.PurchaseState.Failed)?.message
        ?: if (state == ProStore.PurchaseState.Pending) "결제가 승인 대기 중입니다. 승인되면 프로가 켜집니다." else null
    (message ?: restoreMessage)?.let { m ->
        AlertDialog(
            onDismissRequest = { ProStore.clearState(); restoreMessage = null },
            title = { Text("환율알라미 프로") }, text = { Text(m) },
            confirmButton = { TextButton(onClick = { ProStore.clearState(); restoreMessage = null }) { Text("확인", color = AppColors.accentText()) } },
        )
    }
}

private var restoreMessage by mutableStateOf<String?>(null)
