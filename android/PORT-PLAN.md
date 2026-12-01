# 안드로이드 옮기기 계획표 — exchange_alert
Swift 파일 21개 · 코드 5,003줄(빈 줄·주석 뺌). 대응표: `~/.claude/skills/android-port/references/mapping.md`.

## 쓰는 기능 → 안드로이드
| 기능 | 안드로이드 | 어려움 |
|---|---|---|
| 설정 저장 | DataStore/SharedPreferences | ● |
| 알림 | NotificationManager + WorkManager(13+ 권한) | ●● |
| AdMob | play-services-ads + fragment 1.3+ | ●● |
| SwiftUI 화면 | Compose 화면 | ● |
| 파일 저장 | filesDir + 자동 저장 | ● |
| 네트워크 | OkHttp/Ktor 또는 HttpURLConnection | ● |
| StoreKit 결제 | Play Billing 8.x(판정 로직 분리) | ●● |
| 위젯 | Glance App Widget | ●●● |

## 다른 앱으로 열기·권한
- 받는 문서 형식(UTI): 없음 → Manifest intent-filter mimeType으로
- iOS 권한 문구: NSBackgroundModesUsageDescription, NSUserNotificationsUsageDescription → Android 권한(필요한 것만, 런타임 요청)

## 파일별 (옮길 순서대로: 로직 → 저장 → 결제·광고 → 화면 → 어려운 것)
| # | Swift 파일 | 줄 | Kotlin 짝 | 쓰는 기능 | 어려움 |
|---|---|---|---|---|---|
| 1 | Models/Investment.swift | 25 | Investment.kt | - | ● |
| 2 | Managers/CloudIdentity.swift | 32 | CloudIdentity.kt | - | ● |
| 3 | Managers/AlertTriggerGate.swift | 60 | AlertTriggerGate.kt | 설정 저장 | ● |
| 4 | Managers/MarketRates.swift | 78 | MarketRates.kt | - | ● |
| 5 | Theme/AppTheme.swift | 106 | AppTheme.kt | - | ● |
| 6 | Managers/InvestmentManager.swift | 113 | InvestmentManager.kt | 설정 저장 | ● |
| 7 | Models/ExchangeRate.swift | 203 | ExchangeRate.kt | - | ● |
| 8 | Managers/NotificationManager.swift | 216 | NotificationManager.kt | 설정 저장·알림 | ●● |
| 9 | ExchangeAlertApp.swift | 61 | ExchangeAlertApp.kt | AdMob | ●● |
| 10 | Components/AdMobBannerView.swift | 66 | AdMobBannerScreen.kt | AdMob | ●● |
| 11 | Views/ProView.swift | 113 | ProScreen.kt | SwiftUI 화면 | ● |
| 12 | Views/AppSettingsView.swift | 161 | AppSettingsScreen.kt | SwiftUI 화면 | ● |
| 13 | Components/NotificationManagementPopup.swift | 195 | NotificationManagementPopup.kt | SwiftUI 화면·설정 저장 | ● |
| 14 | Views/SettingsView.swift | 229 | SettingsScreen.kt | SwiftUI 화면 | ● |
| 15 | Views/RateChartCard.swift | 330 | RateChartCard.kt | SwiftUI 화면·설정 저장·파일 저장·네트워크 | ●● |
| 16 | Views/ProfitCalculatorView.swift | 422 | ProfitCalculatorScreen.kt | SwiftUI 화면 | ●● |
| 17 | AppDelegate.swift | 513 | AppDelegate.kt | 설정 저장·알림·네트워크 | ●●● |
| 18 | Components/ExchangeComponents.swift | 579 | ExchangeComponents.kt | SwiftUI 화면 | ●● |
| 19 | Managers/ExchangeRateManager.swift | 1068 | ExchangeRateManager.kt | 설정 저장·알림·네트워크 | ●●● |
| 20 | Managers/ProStore.swift | 109 | ProStore.kt | StoreKit 결제·설정 저장·위젯 | ●●● |
| 21 | Views/ContentView.swift | 324 | ContentScreen.kt | SwiftUI 화면·AdMob | ●●● |

## 함께 옮길 것
- 색·글꼴: `AppTheme.swift`의 색 값 그대로 → Compose 테마
- 결제 상품 ID·가격, AdMob 앱/배너 ID(안드로이드용 새로 발급), 처리방침·지원 URL
- 단위 테스트가 있는 순수 로직(계산·판정)은 Kotlin 테스트로 같이 옮겨 결과를 맞춘다

