package com.greego86.exchangealert

import android.app.Activity
import android.content.Context
import android.util.Log
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val TAG = "ProStore"

/** 구매 하나의 요약 (Billing 라이브러리 없이 판정 로직을 시험하려고 분리 — iOS EntitlementRecord와 같음) */
data class EntitlementRecord(val productIds: List<String>, val purchased: Boolean)

object EntitlementRules {
    /** 프로 권한: 결제가 끝난(PURCHASED) 프로 상품이 하나라도 있으면. 대기 중(PENDING)은 권한 없음. 환불되면 목록에서 빠진다. */
    fun isPro(records: List<EntitlementRecord>, productId: String): Boolean =
        records.any { productId in it.productIds && it.purchased }
}

/**
 * 환율알라미 프로 (Google Play 한 번 구입 상품 1개, iOS와 같은 상품 ID). 서버 없이 Play 결제 라이브러리만으로 관리한다.
 * - 앱 시작·화면 복귀 때 queryPurchases로 다시 계산 (환불·다른 기기 구매 반영)
 * - 마지막 결과를 기기에 저장해 두고 오프라인·시작 직후에는 그 값을 쓴다
 * - 3일 안에 확인(acknowledge)하지 않으면 Google이 자동 환불하므로 결제 직후 확인한다
 */
object ProStore {
    /** Play Console에 등록할 상품 ID (한 번 구입, 바꿀 수 없음) */
    const val PRODUCT_ID = "com.greego86.exchangealert.pro.lifetime"
    private const val PREFS = "pro"
    private const val KEY_CACHED = "isProCached"

    sealed interface PurchaseState {
        data object Idle : PurchaseState
        data object Purchasing : PurchaseState
        data object Pending : PurchaseState
        data class Failed(val message: String) : PurchaseState
        data object Purchased : PurchaseState
    }

    private val _isPro = MutableStateFlow(false)
    val isPro: StateFlow<Boolean> = _isPro.asStateFlow()

    private val _product = MutableStateFlow<ProductDetails?>(null)
    val product: StateFlow<ProductDetails?> = _product.asStateFlow()

    private val _state = MutableStateFlow<PurchaseState>(PurchaseState.Idle)
    val state: StateFlow<PurchaseState> = _state.asStateFlow()

    private val _loadingProduct = MutableStateFlow(false)
    val loadingProduct: StateFlow<Boolean> = _loadingProduct.asStateFlow()

    /** 개발용 강제 값 (-e forcePro true|false). 출시 빌드에서는 무시 */
    var debugOverride: Boolean? = null
        set(value) {
            field = if (BuildConfig.DEBUG) value else null
            field?.let { _isPro.value = it }
        }

    private lateinit var appContext: Context
    private var client: BillingClient? = null

    private val listener = PurchasesUpdatedListener { result, purchases ->
        when (result.responseCode) {
            BillingClient.BillingResponseCode.OK -> handlePurchases(purchases.orEmpty(), fromFlow = true)
            BillingClient.BillingResponseCode.USER_CANCELED -> _state.value = PurchaseState.Idle
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> refresh()
            else -> _state.value = PurchaseState.Failed(message(result))
        }
    }

    fun start(context: Context) {
        if (client != null) return
        appContext = context.applicationContext
        _isPro.value = prefs().getBoolean(KEY_CACHED, false)
        debugOverride?.let { _isPro.value = it }
        client = BillingClient.newBuilder(appContext)
            .setListener(listener)
            .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
            .build()
        connect { refresh(); loadProduct() }
    }

    private var connecting = false
    private val waiting = mutableListOf<() -> Unit>()

    /** 연결돼 있으면 바로, 아니면 연결한 뒤 실행한다. 연결 중에 들어온 일은 모았다가 한꺼번에 실행 */
    private fun connect(then: () -> Unit) {
        val c = client ?: return
        if (c.isReady) { then(); return }
        waiting += then
        if (connecting) return
        connecting = true
        c.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                connecting = false
                val jobs = waiting.toList(); waiting.clear()
                if (result.responseCode == BillingClient.BillingResponseCode.OK) jobs.forEach { it() }
                else {
                    Log.w(TAG, "billing setup: ${result.responseCode} ${result.debugMessage}")
                    _loadingProduct.value = false
                }
            }
            // 끊기면 다음 호출 때 connect()가 다시 연결한다
            override fun onBillingServiceDisconnected() { connecting = false }
        })
    }

    fun loadProduct() {
        if (_product.value != null || _loadingProduct.value) return
        _loadingProduct.value = true
        connect {
            val params = QueryProductDetailsParams.newBuilder()
                .setProductList(listOf(
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(PRODUCT_ID)
                        .setProductType(BillingClient.ProductType.INAPP)
                        .build()
                )).build()
            client?.queryProductDetailsAsync(params) { _, result ->
                _product.value = result.productDetailsList.firstOrNull()
                _loadingProduct.value = false
            }
        }
    }

    /** 기기의 Play 구매 내역으로 권한을 다시 계산한다 (앱 시작, 화면 복귀, 구매 복원) */
    fun refresh(done: ((Boolean) -> Unit)? = null) {
        connect {
            client?.queryPurchasesAsync(
                QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build()
            ) { result, purchases ->
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    handlePurchases(purchases, fromFlow = false)
                }
                done?.invoke(_isPro.value)
            }
        }
    }

    private fun handlePurchases(purchases: List<Purchase>, fromFlow: Boolean) {
        val records = purchases.map {
            EntitlementRecord(it.products, it.purchaseState == Purchase.PurchaseState.PURCHASED)
        }
        // 결제 끝났는데 아직 확인하지 않은 구매는 확인한다 (안 하면 3일 뒤 자동 환불)
        purchases.filter { PRODUCT_ID in it.products && it.purchaseState == Purchase.PurchaseState.PURCHASED && !it.isAcknowledged }
            .forEach { p ->
                client?.acknowledgePurchase(
                    AcknowledgePurchaseParams.newBuilder().setPurchaseToken(p.purchaseToken).build()
                ) { r -> Log.d(TAG, "acknowledge: ${r.responseCode}") }
            }
        val pro = EntitlementRules.isPro(records, PRODUCT_ID)
        setPro(pro)
        if (fromFlow) {
            val pending = purchases.any { PRODUCT_ID in it.products && it.purchaseState == Purchase.PurchaseState.PENDING }
            _state.value = when {
                pro -> PurchaseState.Purchased
                pending -> PurchaseState.Pending
                else -> PurchaseState.Failed("구매를 확인하지 못했습니다. 잠시 후 '구매 복원'을 눌러 주세요.")
            }
        }
    }

    private fun setPro(value: Boolean) {
        if (debugOverride != null) return
        _isPro.value = value
        val changed = prefs().getBoolean(KEY_CACHED, false) != value
        prefs().edit().putBoolean(KEY_CACHED, value).commit()
        if (changed) RateWidget.refresh(appContext)
    }

    fun purchase(activity: Activity) {
        val details = _product.value
        if (details == null) {
            loadProduct()
            _state.value = PurchaseState.Failed("상품 정보를 불러오지 못했습니다. 네트워크 연결을 확인해 주세요.")
            return
        }
        _state.value = PurchaseState.Purchasing
        val params = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(
                BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(details).build()
            )).build()
        val result = client?.launchBillingFlow(activity, params)
        if (result == null || result.responseCode != BillingClient.BillingResponseCode.OK) {
            _state.value = if (result?.responseCode == BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED) {
                refresh(); PurchaseState.Idle
            } else PurchaseState.Failed(result?.let { message(it) } ?: "결제를 시작하지 못했습니다.")
        }
    }

    fun clearState() { _state.value = PurchaseState.Idle }

    private fun message(r: BillingResult): String = when (r.responseCode) {
        BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE,
        BillingClient.BillingResponseCode.NETWORK_ERROR -> "네트워크에 연결할 수 없습니다. 잠시 후 다시 시도해 주세요."
        BillingClient.BillingResponseCode.BILLING_UNAVAILABLE -> "이 기기에서는 Google Play 결제를 쓸 수 없습니다. Play 스토어 로그인 상태를 확인해 주세요."
        BillingClient.BillingResponseCode.ITEM_UNAVAILABLE -> "지금은 구매할 수 없는 상품입니다."
        else -> "결제를 마치지 못했습니다. (${r.responseCode})"
    }

    private fun prefs() = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
