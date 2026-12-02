# 프로젝트 규칙: 미국 공항 결항/지연 알림 안드로이드 앱

## 0. 제품 개요
- 미국 전체 공항의 결항/지연 감지 → 관심공항 등록 사용자에게 푸시 알림
- 출시: Google Play 우선 (iOS는 추후 검토)
- 수익 모델: 무료 설치 + 인앱 구매 (Google Play Billing)

| 기능 | 무료 | 유료 (Pro) |
|---|---|---|
| 관심공항 지정 | 1개 | 무제한 |
| 관심공항 결항/지연 실시간 조회 | O | O |
| 푸시 알림 설정 | O | O |
| 전체 공항 결항/지연 실시간 조회 | X | O |

## 1. 기술 스택 및 환경
- **프론트엔드:** Kotlin + Jetpack Compose (Android 네이티브, MVVM + Hilt, Room, WorkManager, Play Billing Library)
- **백엔드/서버:** Node.js (TypeScript) on Firebase Cloud Functions + Firestore + Firebase Cloud Messaging (FCM, 공항별 topic 구독)
- **데이터 소스:** FAA NAS Status API (`https://nasstatus.faa.gov/api/airport-status-information`, XML) — 공항 단위 Ground Stop / Ground Delay / 출도착 지연 / 폐쇄. 항공편별 결항 API는 v1 범위 외 (공항 운항 중단 = 사실상 전 항공편 결항으로 간주)
- **구독 검증:** 서버측 Google Play Developer API로 영수증 검증 (클라이언트 단독 판단 금지)
- **빌드 JDK:** Android 빌드(`gradlew`)는 JDK 21(또는 17) 사용. Android Studio 번들 JBR 25는 Gradle 8.x 미지원이므로 금지. JDK 경로는 셸 세션의 `JAVA_HOME`으로만 지정하고 `gradle.properties`의 `org.gradle.java.home` 등 PC별 경로는 커밋 금지.

## 2. 크레딧 효율성 지침 (Token Saving Rules)
- **모듈화 및 점진적 개발:** 한 번에 거대한 코드를 짜지 말고, 기능별로 쪼개서(예: 1. API 파싱 워커 ➔ 2. 로컬 DB ➔ 3. UI 컴포넌트) 작성할 것.
- **불필요한 주석 및 설명 생략:** 인사말이나 장황한 개념 설명은 빼고, 핵심 코드와 구현 이유 위주로 간결하게 출력할 것.
- **코드 재생성 지양:** 전체 파일을 매번 다시 작성하지 말고, 수정이 필요한 함수나 블록 단위(`// ... existing code ...`)로만 패치 코드를 제공할 것.
- **반복 확인 방지:** 지시 처리에 2~3회 재확인이 필요한 경우 작업을 멈추고, "향후 지침에 이 내용을 추가해 한 번에 처리할까요?"라고 먼저 제안할 것.

## 3. 코딩 표준
- 비동기 처리(Async/Await, Kotlin Coroutines/Flow)와 예외 처리(Error Handling)를 누락하지 말 것.
- 안드로이드 백그라운드 작업 및 배터리 최적화를 고려한 구조 설계 지향.
  - 상시 폴링은 서버에서 수행, 앱은 FCM 푸시 수신 위주. 앱 내 주기 갱신은 WorkManager(제약조건: 네트워크) 사용.
- 유료 기능 게이팅은 단일 `EntitlementRepository`를 통해서만 판단.
