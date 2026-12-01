# 환율알라미 안드로이드

iOS 앱(`~/Desktop/exchange alert/exchange_alert/exchange_alert`, 읽기만)을 Kotlin·Compose로 옮긴 앱. android-port 스킬 뼈대(오픈한글 안드로이드에서 뜸).
- 패키지 `com.greego86.exchangealert`, 주 색 #FFCC00(iOS와 같게), 결제 상품 `com.greego86.exchangealert.pro.lifetime`(Play Console에 같은 ID로 한 번 구입 상품 등록 — 대표), 처리방침 https://giroklabs.github.io/privacy.html.
- 옮길 순서·대응표: `PORT-PLAN.md`, `~/.claude/skills/android-port/references/mapping.md`. 교훈은 스킬 SKILL.md 3절(iOS 색·배치 그대로, 저장은 생명주기에 맞춰, SAF, fragment 1.3+).
- 빌드: `./gradlew assembleDebug` / 출시: `./gradlew bundleRelease`(keystore.properties와 admob.properties의 ADMOB_APP_ID·ADMOB_BANNER_ID 필요 — 둘 다 이 폴더, 커밋 안 함. 업로드 키 백업: ~/.config/giroklabs/exchangealert-upload.jks·.properties). 점검: `node ~/.claude/skills/android-port/scripts/play-check.mjs .`
- 하지 않는 것: 키·AdMob ID 출력·커밋, iOS 폴더 고치기, Play 제출(대표).
