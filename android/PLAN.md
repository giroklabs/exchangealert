# 환율알라미 안드로이드 — 진행표

iOS 1.9.0(프로 포함)을 기준으로 옮긴다. 2026-12-01 main에 합침.

## 끝난 것 (2026-12-01)
| 단위 | 내용 | 확인 |
|---|---|---|
| 뼈대 | android-port 템플릿, 패키지 `com.greego86.exchangealert`, 노랑 #FFCC00, iOS 아이콘 | 디버그 빌드 |
| 데이터 | 고시 환율(GitHub `data/exchange-rates.json`), 일별 기록(`fx-chart-history.json`)으로 전일 대비·차트, 시장 환율(Firestore `rates/live`, 익명 로그인) — 받은 원본은 캐시에 두고 오프라인에 사용 | 단위 시험, 에뮬레이터 |
| 알림 | iOS·서버와 같은 판정(처음 넘을 때만, 0.2% 되돌아와야 다시, 5분 반복 금지, 서버 푸시 30분 안이면 생략) · 15분 백그라운드 작업(WorkManager) · FCM 푸시 받기 · Firestore `alerts/{토큰}_{통화}` 동기화(보안 규칙 validAlert 모양) | 단위 시험 |
| 화면 | 메인(환율 카드·통화 바꾸기·알림 설정·환율 추이 차트·당겨서 새로고침), 환차익 계산기(추가·전체/분할 매도·되돌리기·삭제), 알림 센터(밀어서 삭제·테스트 알림), 설정, 프로 | 에뮬레이터 라이트·다크 |
| 프로 | Play 한 번 구입 `com.greego86.exchangealert.pro.lifetime`(iOS와 같은 ID): 광고 제거·홈 화면 위젯·차트 평단/목표가 선 | 에뮬레이터(`-e forcePro true`), 실결제 미확인 |
| 위젯 | 2×2, 앱에서 고른 통화·전일 대비·고시/시장 기준 시각·UniRateAPI 표기, 무료면 잠금 안내 | 에뮬레이터 |

iOS와 다른 점: 잠금화면 위젯 없음(안드로이드에 없음), 애플워치 없음.

| Play 준비 | 업로드 키(`keystore/upload.jks`, 백업 `~/.config/giroklabs/exchangealert-upload.*`), 문안 `../docs/listing.json`(play 칸·프로 상품), 스크린샷 6장·그래픽 이미지·아이콘 `docs/store/`(다시 만들기 `make_play_shots.py`) | play-fill check 막힘 0, 서명된 AAB 시험 빌드(시험 ID라 지움) |

## 대표 할 일 (Claude가 못 하는 것)
1. **Firebase 콘솔**(exchange-alert-91b92) → 앱 추가 → Android, 패키지 `com.greego86.exchangealert` → 받은 `google-services.json`을 `android/app/`에 넣기. 넣기 전에는 시장 환율·서버 푸시 없이 고시 환율·기기 안 알림으로만 동작한다. (공개 저장소라 이 파일은 `.gitignore`에 있음)
2. ~~업로드 키~~ — Claude가 만듦(2026-12-01). 키 파일·비밀번호는 `~/.config/giroklabs/exchangealert-upload.jks·.properties`에 백업, 맥 밖(외장·클라우드)에도 한 부 두기.
3. **AdMob** 안드로이드 앱(패키지 `com.greego86.exchangealert`)·배너 만들기 → `android/admob.properties`에 `ADMOB_APP_ID=…`, `ADMOB_BANNER_ID=…` (커밋 안 됨). 넣으면 Claude가 `./gradlew bundleRelease`로 AAB를 만든다.
4. **Play Console**: 앱 만들기 → 내부 테스트에 첫 AAB 올리기(앱 서명) → 앱 콘텐츠(데이터 보안 아래 메모, 콘텐츠 등급, 타깃 연령, 광고 포함). 그다음 이름·설명·스크린샷·**프로 상품**은 Claude가 API(`play-fill.mjs apply·images·iap`)로 넣는다.

데이터 보안 양식 메모: AdMob(대략 위치·광고 ID·앱 상호작용·진단 수집·공유) + Firebase(기기 식별값: FCM 토큰·익명 사용자 ID, 앱 설정: 알림 기준값 — 목표 환율 푸시용, 전송 중 암호화). 개인 이름·연락처·결제 정보는 받지 않음.

## 남은 개발
- Firebase 넣은 뒤: 시장 환율 표시·FCM 푸시·`alerts` 문서 생성 실제 확인
- AdMob ID 받으면: 출시 AAB 만들기
- 첫 AAB 올린 뒤: `node ~/.claude/skills/store-ready/scripts/play-fill.mjs diff|apply|images|iap ../docs/listing.json`
- 실기기(대표 폰) 확인: 실결제(테스트 계정), 실광고, 알림 권한 흐름
- 출시 빌드 `./gradlew bundleRelease`(키·AdMob ID 넣은 뒤)
