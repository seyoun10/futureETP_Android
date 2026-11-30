# 결정 기록 (Decision Log)

> Kotlin/Jetpack Compose 앱의 결정과 근거를 시간순으로 추가한다. 번호는 `AOS-xxx`이고 공통 결정 D-xxx(`../futureETP_ReactNative/docs/decisions.md`)와 겹치지 않는다.
> 번복 시 기존 항목은 지우지 말고 상태를 `대체됨`으로 바꾼다. 공통으로 바뀌어야 할 결정(제품·API·화면 동작)은 여기가 아니라 futureETP에 D-xxx로 적는다.

<!--
## AOS-001: <제목>
- 날짜: YYYY-MM-DD
- 상태: 확정 | 검토중 | 대체됨(AOS-xxx)
- 맥락:
- 선택지:
- 결정:
- 근거:
- 영향:
-->

## AOS-001: 공통 문서는 futureETP 원본을 상대경로로 읽는다
- 날짜: 2026-11-18
- 상태: 확정 (사용자 요청, D-141)
- 맥락: 같은 서버로 RN·Flutter·Swift·Kotlin 앱 네 개를 만든다. 제품·화면·API 계약 문서를 저장소마다 둘지 정해야 했다.
- 선택지: (a) futureETP 원본 + 상대경로 참조 (b) 저장소마다 복사 (c) 상위 공통 폴더로 이동
- 결정: (a). 이 저장소는 `CLAUDE.md`·`TODO.md`·`docs/tech-stack.md`·`architecture.md`·`decisions.md`만 갖고, 나머지는 `../futureETP_ReactNative/...`를 읽는다. 두 저장소는 같은 상위 폴더(`_project/futureETP/`)에 나란히 있어야 한다.
- 근거: 복사하면 제품 결정이 바뀔 때 네 곳을 고쳐야 해 어긋난다. 원본 변경은 futureETP가 이 저장소 `TODO.md`의 "원본 변경 반영"에 적는다.
- 영향: `CLAUDE.md` "공통 문서", `TODO.md` "원본 변경 반영".

## AOS-002: 앱 ID를 RN과 같이 쓰고 `appVersion` 접두사로 구분한다
- 날짜: 2026-11-18
- 상태: 확정 (사용자 요청, D-141)
- 맥락: 앱마다 다른 ID면 한 기기에 함께 설치할 수 있지만 서버 푸시 설정(FCM 앱 등록·APNs topic)을 여러 앱으로 늘려야 한다.
- 결정: 앱 ID `io.github.seyoon.futureetp`, dev 변형 `io.github.seyoon.futureetp.dev`. `PUT /v1/devices`의 `appVersion`은 `aos-<버전>`.
- 근거: 서버·Firebase·APNs 설정을 바꾸지 않는다. `appVersion`은 64자 문자열이라 스키마 변경 없이 어느 클라이언트인지 서버 기록에서 알 수 있다.
- 영향: 한 기기에 RN 앱과 함께 설치할 수 없다. 바꿔 설치하면 새 installation ID로 새 기기 행이 생겨 접근 키·기기 설정을 다시 넣는다. 서명 키가 다르면 기존 앱을 지운 뒤 설치해야 한다(Android).

## AOS-003: 빌드 도구와 SDK 버전
- 날짜: 2026-11-27
- 상태: 확정
- 맥락: 1단계에서 빌드 도구 버전을 최신 안정판으로 정한다.
- 결정: Kotlin 2.4.21, Gradle 9.9.2, AGP 9.5.3, Compose BOM 2026.11.01, JDK 17. compileSdk·targetSdk 37, minSdk 29. 버전은 `gradle/libs.versions.toml` 한 곳에만 둔다.
- 근거: 2026-11-27 Maven 메타데이터 기준 최신 안정판. minSdk는 개인 앱(D-011)이라 넓게 받을 필요가 없어 Android 10으로 두고, 오래된 API 분기를 줄인다.
- 영향: `docs/tech-stack.md`. Android Studio 2026.2가 AGP 9.5를 열지 못하면 Studio를 올린다(명령줄 빌드는 상관없음).
- 보충(2026-11-27, 2단계): Compose 1.13(BOM 2026.11.01)이 compileSdk 37.1 이상을 요구해 compileSdk를 37.2(`release(37) { minorApiLevel = 2 }`)로 둔다. targetSdk는 37.

## AOS-004: 내비게이션은 Navigation 3
- 날짜: 2026-11-27
- 상태: 확정 (사용자 선택)
- 선택지: (a) Navigation 3 1.2.2 (b) Navigation Compose 2.10 타입 안전 route
- 결정: (a). 백스택을 `@Serializable` 키 리스트(`NavKey`)로 두고 `NavDisplay`로 그린다. C의 하단 탭 4개는 C 화면 안 상태로 두고, 탭 밖 C-d-a는 백스택 키로 쌓는다.
- 근거: 2025-11 안정화된 Compose 상태 기반 새 권장안이고 Nav2 사용자에게도 이전을 권한다. `UNAUTHORIZED` → B-b 이동(D-079)이나 키 없을 때 첫 화면 B-b를 리스트 조작으로 단순하게 표현한다.
- 영향: `navigation/`. 딥 링크(알림 탭 → C 화면, 5단계)는 백스택 리스트를 직접 만든다.

## AOS-005: DI는 수동 컨테이너
- 날짜: 2026-11-27
- 상태: 확정 (사용자 선택)
- 선택지: (a) 수동 `AppContainer` (b) Hilt 2.60.1 (c) Koin 4.2.2
- 결정: (a). `Application`이 `AppContainer`(API client·repository·저장소)를 갖고, ViewModel은 `viewModelFactory { initializer { ... } }`로 받는다.
- 근거: 화면 8개 안팎 개인 앱이라 KSP·플러그인·빌드 시간을 늘릴 이유가 없다. 테스트는 생성자에 가짜 구현을 넘긴다.
- 영향: 커지면 Hilt로 옮길 수 있게 생성자 주입만 쓴다.

## AOS-006: HTTP는 Ktor Client(OkHttp 엔진) + kotlinx.serialization
- 날짜: 2026-11-27
- 상태: 확정 (사용자 선택)
- 선택지: (a) Ktor 3.6.2 + OkHttp 엔진 (b) Retrofit 3.0 + OkHttp 5.5
- 결정: (a). 타임아웃은 `HttpTimeout` 15초, 재시도는 `HttpRequestRetry`로 `NETWORK`·`TIMEOUT`·`INTERNAL`만 최대 2회, 변경 요청(PATCH·PUT·POST·DELETE)은 재시도하지 않는다(D-072). 봉투 디코딩과 `AppError` 매핑은 client 한 곳에서 한다(D-042).
- 근거: D-072 규칙을 내장 플러그인 설정으로 쓰고, 봉투 처리를 인터셉터·CallAdapter 없이 직접 짠다. `MockEngine`으로 단위 테스트한다.
- 영향: `core/api`. JSON은 `Json { ignoreUnknownKeys = true }`로 서버 필드 추가에 견딘다(계약 테스트는 3단계).

## AOS-007: 보안 저장소는 androidx datastore-tink
- 날짜: 2026-11-27
- 상태: 확정 (사용자 선택)
- 선택지: (a) `androidx.datastore:datastore-tink` 1.3.0 + Tink Android 1.24.0 (b) Preferences DataStore에 Tink AEAD로 직접 암호화
- 결정: (a). 키셋은 `AndroidKeysetManager`로 만들고 Android Keystore 마스터 키로 보호한다. 접근 키와 installation ID만 이 저장소에 둔다(D-043, D-044, D-120).
- 근거: 공식 암호화 DataStore라 암·복호화 코드를 직접 쓰지 않는다. `EncryptedSharedPreferences`는 deprecated.
- 영향: 앱 데이터를 지우면 키셋도 지워져 접근 키를 다시 넣는다(재설치와 같음, AOS-002). 백업에서 제외한다.
- 구현(2026-11-27): 파일 `files/datastore/secure.json`(JSON을 AES256-GCM으로 암호화), 키셋 `shared_prefs/secure_keyset_prefs.xml`. 풀 수 없으면(키셋을 잃음 등) 빈 값으로 바꿔 새 기기·키 재입력이 된다. 저장소를 열 수 없으면 이번 실행만 메모리의 installation ID를 쓴다(RN `deviceId.ts`와 같음). Android용 `datastore-tink`은 `tink-android`에 기대므로 JVM `tink`을 뺄 일은 없다.

## AOS-008: lint·포맷·정적 분석
- 날짜: 2026-11-27
- 상태: 확정 (사용자 선택)
- 선택지: detekt (a) 2.0.0-alpha.6 (b) 쓰지 않음. 1.23.8 안정판은 Kotlin 2.4를 지원한다는 근거가 없다
- 결정: Android lint(경고를 오류로, D-128 대응) + ktlint(`org.jlleitschuh.gradle.ktlint` 14.2.0) + detekt 2.0.0-alpha.6(`dev.detekt`). 모두 `./gradlew check`에 묶는다.
- 근거: detekt 2.0은 Kotlin 2.4·AGP 9·Gradle 9로 빌드·테스트된다. 검사 도구라 앱에 들어가지 않아 alpha 위험이 작다.
- 영향: detekt 2.0 안정판이 나오면 올린다. Kotlin deprecated 경고는 `allWarningsAsErrors`로 막는다(D-128).

## AOS-009: 테스트는 JUnit 4 + Robolectric
- 날짜: 2026-11-27
- 상태: 확정 (사용자 선택)
- 선택지: (a) JUnit 4 하나 + Robolectric (b) JUnit 6 + JUnit 4(vintage)
- 결정: (a). 단위 테스트와 Compose UI 테스트(`createComposeRule`)를 모두 JUnit 4로 `src/test`에서 Robolectric 4.18.1로 돌린다. 코루틴은 kotlinx-coroutines-test.
- 근거: Compose UI test가 JUnit 4 rule 기반이라 한 가지로 통일하면 설정이 하나다. 기기 없이 `check`에서 돈다.
- 영향: 기기에서만 확인되는 것(손동작·성능·QR)은 기기 확인으로 남긴다.
- 보충(2026-11-27, 2단계): Robolectric 4.18은 SDK 36부터 Java 21이 필요하다. JDK 17(D-055)을 유지하려고 Robolectric은 SDK 35로 돌린다(`robolectric.properties`). UI 테스트는 `@Config(qualifiers = "ko")`로 ko 원문을 본다.

## AOS-010: 단일 app 모듈과 Konsist로 import 방향 검사
- 날짜: 2026-11-27
- 상태: 확정 (사용자 선택, D-041 대응)
- 선택지: (a) 단일 `app` 모듈 + Konsist 0.18.1 테스트 (b) Gradle 멀티 모듈
- 결정: (a). 패키지 `feature.*`·`core.*`·`navigation`으로 나누고, Konsist 단위 테스트가 feature 간 import, `core` → `feature`·`navigation`, `feature` → `navigation`을 막는다.
- 근거: 개인 앱에 모듈별 build 설정·convention plugin은 무겁다. 테스트라 `check`에서 함께 돈다.
- 영향: `app/src/test/.../ArchitectureTest.kt`. 빌드 시간이 문제가 되면 멀티 모듈로 나눈다.

## AOS-011: 문구 리소스 기본 언어는 한국어
- 날짜: 2026-11-27
- 상태: 확정 (사용자 선택, D-033 대응)
- 선택지: (a) `values`=ko, `values-en` (b) `values`=en, `values-ko`
- 결정: (a). 앱 안 언어는 `AppCompatDelegate.setApplicationLocales` + `locales_config.xml`(ko·en).
- 근거: RN i18n `fallbackLng: 'ko'`와 같게 기기 언어가 ko·en이 아니면 한국어로 보인다.
- 영향: `res/values/strings.xml`이 ko 원문이다.

## AOS-012: 응답 모델은 손으로 쓰고 계약 복사본·실제 응답 예시로 검사
- 날짜: 2026-11-27
- 상태: 확정 (사용자 선택, 2026-11-27 생성 도구 검토 뒤)
- 선택지: (a) `@Serializable` 모델을 손으로 쓰고 계약 테스트로 맞춘다 (b) quicktype 26.0.0(`--framework kotlinx`) (c) OpenAPI Generator 7.28.0(`kotlin`, `kotlinx_serialization`, 스키마를 OpenAPI 3.1 components로 감싸서) (d) json-kotlin-schema-codegen 0.123
- 검토(2026-11-27, 계약 복사본으로 실제 생성):
  - (b) 스키마 여러 개를 한 번에 넣으면 내부 오류(`Defined value expected`)라 하나씩 생성해야 하고, 그러면 `Basis`·`Window` 같은 enum이 파일마다 따로 생긴다. 필수 nullable 필드에 `= null` 기본값이 붙어 키가 빠져도 null로 통과한다(SCHEMA_MISMATCH를 못 잡음). `maPeriod`는 `Double`, 정수는 `Long`, `contractMonth`·`at`은 `String`. enum 이름을 속성 이름에서 지어 `alertCommodity` → `AlertCommodity`, `direction` → `Side`가 된다
  - (c) 필수 nullable은 맞게 나오지만 enum이 클래스마다 중첩돼(`DisparityChart.Basis`·`SettingsPatch.Basis`가 다른 타입) 공용 `CommodityCode` 등이 없고, 숫자 enum `maPeriod`는 `BigDecimal` 값에 문자열 인자(`_20("20")`)를 넣는 코드와 문자열 `@SerialName`이 나와 서버 숫자 `20`과 맞지 않는다. `rareLevels`는 `@Contextual BigDecimal`, 안쪽 타입 이름은 `DisparityChartBarsInnerHoldingsInner`. OpenAPI 3.1 지원은 beta 경고
  - (b)(c) 공통: `SettingsPatch`에서 "보내지 않음"과 "null로 지우기"(`alertCommodity: null`, 알림 대상 없음 D-124)를 구분하지 못한다. 생성 코드는 ktlint·detekt 규칙에 맞지 않아 검사에서 빼야 한다. 원본 스키마는 생성 파일이라 `$ref`로 공용 enum을 뽑도록 고칠 수 없다(D-142, 읽기만)
  - (d) Draft 07 기준이고 마지막 릴리스가 2025-07이라 draft 2020-12 계약에는 시험하지 않았다
- 결정: (a). `core/api/model`에 계약 필드·nullable·enum 그대로 쓴다. 날짜·시각·월물은 java.time(`LocalDate`·`Instant`·`YearMonth`·`LocalTime`)으로 디코딩하고, 형식이 다르거나 모르는 enum 값이면 `SCHEMA_MISMATCH`(D-042). 계약 테스트(`ContractTest`)는 networknt json-schema-validator 3.0.9(draft 2020-12)로
  1) 커밋한 계약 복사본(`app/src/test/resources/contract/schemas`, `scripts/sync-contract.sh`)이 원본과 같은지(원본 저장소가 옆에 있을 때),
  2) dev 서버 실제 응답 data(`contract/fixtures`, `scripts/capture-fixtures.sh`, 차트는 마지막 60거래일)가 스키마를 통과하고 모델로 디코딩되며 다시 인코딩하면 같은 JSON인지,
  3) 요청 본문(`SettingsPatch`·`DeviceRegistration`)과 query가 요청 스키마를 통과하는지 본다.
- 근거: 스키마가 작고(응답 10개) zod refine·주석은 생성기로 옮겨지지 않는다. 위 검토처럼 생성 결과를 그대로 쓸 수 없고 손보면 생성의 이점이 사라진다. 계약 변경은 손 작성이어도 `ContractTest`(원본 일치·왕복 비교)가 바로 알려 준다. iOS(IOS-007)·Flutter(FL-007)도 손 작성 + 예시 검사다. 왕복 비교가 빠진 필드를, 스키마 검사가 예시 자체의 계약 위반을 잡는다.
- 영향: 원본 계약이 바뀌면 `ContractTest.schemaCopyMatchesUpstream`이 실패하므로 `scripts/sync-contract.sh` → 모델 수정 → `scripts/capture-fixtures.sh`. 요청 본문은 `requestJson`(null을 빼지 않음)으로 인코딩한다. rare 레벨 query는 `formatLevel`로 숫자 기본 문자열(`1`, `2.5`)을 만든다.

## AOS-013: 접근 키 QR은 CameraX + ML Kit 화면 안 미리보기
- 날짜: 2026-11-27
- 상태: 확정
- 맥락: B-b QR 읽기(D-044, D-078). RN은 `expo-camera` `CameraView`를 B-b 안에 띄우고 시스템 스캐너(`launchScanner`)는 쓰지 않았다.
- 선택지: (a) CameraX `Preview`·`ImageAnalysis` + `camera-compose` `CameraXViewfinder` + `camera-mlkit-vision` `MlKitAnalyzer` + ML Kit `barcode-scanning`(모델 번들) (b) Google 코드 스캐너(`play-services-code-scanner`, 권한 없이 Play 서비스 전체 화면)
- 결정: (a). CameraX 1.7.0(2026-11-18), barcode-scanning 17.3.0(QR 형식만). 정사각형 미리보기와 [취소]를 B-b 안에 두고 RN과 같은 순서로 다룬다.
  - [QR 읽기] → 권한이 있으면 바로, 없으면 `RequestPermission`으로 `CAMERA`를 받는다. 거부되면 "카메라를 쓸 수 없습니다. 키를 붙여넣어 주세요."
  - 뒤 카메라가 없거나 연결에 실패하면 카메라를 닫고 같은 안내. 매니페스트 `android.hardware.camera`는 `required="false"`. 마이크 권한은 넣지 않는다.
  - 읽은 값은 `parseAccessKey(requirePrefix = true)`. 아니면 "접근 키 QR이 아닙니다." 후 계속 읽고, 받아들인 값은 한 번만 넘겨 카메라를 닫고 붙여넣기와 같은 확인·저장으로 간다.
  - 카메라 영역은 화면의 `scanner` 슬롯이라 Robolectric 테스트는 가짜 스캐너로 이벤트를 넣는다. 실제 카메라는 기기에서 확인한다.
- 근거: (b)는 Play 서비스 모듈 내려받기·모달 생명주기에 따라 달라지고 RN과 화면 흐름이 다르다(D-078 근거와 같음). 모델 번들은 처음 읽을 때 내려받기를 기다리지 않는다(앱 크기는 개인용이라 문제 삼지 않음).
- 영향: 권한 `CAMERA`. 의존성 `camera-camera2`·`camera-lifecycle`·`camera-compose`·`camera-mlkit-vision`·`com.google.mlkit:barcode-scanning`.

## AOS-014: 표시 설정은 Preferences DataStore, 읽기 전에는 빈 화면
- 날짜: 2026-11-27
- 상태: 확정
- 맥락: 테마 토큰·등락 색 설정 저장(D-031, D-073). RN은 동기 kv-store로 persist를 복원해 첫 렌더부터 저장된 색이다. DataStore는 비동기라 같은 방법이 없다.
- 선택지: (a) Preferences DataStore + 첫 값을 읽기 전 빈 배경 (b) `SharedPreferences` 동기 읽기 (c) 시작 때 `runBlocking`으로 DataStore 읽기
- 결정: (a). `core/settings/DisplaySettingsStore`(`datastore-preferences`, 파일 `display_settings.preferences_pb`)가 `upDownStyle`만 둔다. `MainActivity`는 첫 값이 오기 전 `AppColors.background`만 그리고, 온 뒤 `FutureEtpTheme(upDownStyle)`이 `LocalUpDownPalette`로 등락 색을 넣는다.
  - 기본값: 처음 읽을 때 값이 없으면 시스템 지역(`Resources.getSystem()`, 앱 언어와 상관없음)이 `KR`이면 한국식, 그 밖은 미국식을 저장한다(D-073 "첫 기기 지역"). 모르는 값·읽기 실패는 기본값.
  - 언어는 여기 두지 않는다. per-app language(AOS-011)가 시스템에 저장한다(i18n 항목).
  - 토큰은 `core/theme/Tokens.kt`(RN `tokens.ts`와 같은 값). 최소 터치 영역 `Size.touchTarget`만 RN 44pt 대신 Material 접근성 기준 48dp.
- 근거: 첫 읽기는 작은 파일 하나라 빈 화면은 접근 키 읽기(D-077)와 같은 수준이다. `SharedPreferences` 동기 읽기는 메인 스레드 디스크 읽기(StrictMode)이고, `runBlocking`은 DataStore 권장 사용법이 아니다.
- 영향: 의존성 `androidx.datastore:datastore-preferences` 1.3.0. 등락 색은 `changeColor`·`changePairColor`(`core/theme/UpDownPalette.kt`)로 읽는다.

## AOS-015: 앱 안 언어는 AppCompat per-app language에 첫 기본값을 저장
- 날짜: 2026-11-27
- 상태: 확정
- 맥락: i18n·앱 안 언어(D-033, D-073, D-137). RN은 표시 설정 store에 `language`를 persist하고, 첫 기기 언어가 `ko`면 한국어, 그 밖은 영어를 고른다. AOS-011은 per-app language를 쓰기로 했지만 첫 값·minSdk 29 지원 방법은 정하지 않았다.
- 선택지: (a) AppCompat 1.8.0 `AppCompatDelegate.setApplicationLocales` + `AppCompatActivity` + `autoStoreLocales`(Android 12 이하 저장) (b) 프레임워크 `LocaleManager`만(Android 13+, 그 아래는 기기 언어를 따름) (c) DataStore에 언어를 두고 `Context`를 직접 감싸기
- 결정: (a).
  - `core/settings/AppLocale`: 저장된 앱 언어가 없거나 ko·en이 아니면 `MainActivity.onCreate`에서 그때의 기기 언어(`LocaleManagerCompat.getSystemLocales`)로 `ko`/`en`을 저장한다. 이후 기기 언어가 바뀌어도 첫 값을 유지한다(RN persist와 같음). 처음 정할 때 Activity가 한 번 다시 만들어진다.
  - 기기 언어가 ko·en이 아니면 영어다(RN과 같음). `values`=ko(AOS-011)는 저장 전 첫 프레임과 키 누락 대비로만 보인다.
  - 서버 기기 설정 맞추기 `feature/settings/DeviceSettingsSync`(RN 같은 이름): 키가 있는 동안 앱이 STARTED가 될 때마다 `GET /v1/settings`를 받아 기기 시간대(`TimeZone.getDefault().id`, IANA ID가 아니면 빼기)·앱 언어가 다르면 한 번의 PATCH로 보낸다. 같은 값은 프로세스당 한 번만 보내고 실패해도 되풀이하지 않는다(D-084, D-137). 언어를 바꾸면 Activity가 다시 만들어져 다음 STARTED에서 보낸다.
- 근거: (b)는 minSdk 29~32 기기에서 앱 안 언어 설정이 동작하지 않는다. (c)는 Compose·시스템 설정 화면의 앱 언어 항목(`generateLocaleConfig`)과 따로 놀아 값이 둘이 된다. AppCompat은 13+에서 시스템 LocaleManager에 위임해 시스템 설정과 같은 값을 쓴다.
- 영향: 의존성 `androidx.appcompat:appcompat` 1.8.0(2026-08-12), `MainActivity`는 `AppCompatActivity`, 테마 부모 `Theme.AppCompat.NoActionBar`, 매니페스트 `AppLocalesMetadataHolderService`(`autoStoreLocales`). 언어를 고르는 화면은 B 화면 항목.

## AOS-016: 조회 상태·자동 새로고침은 작은 `Query` 클래스로 직접
- 날짜: 2026-11-27
- 상태: 확정
- 맥락: 공용 조회 UI(D-048, D-075, D-077). RN은 TanStack Query가 조회 상태(데이터·오류·조회 중), 앱 복귀 재조회(focusManager), 새 키 저장 뒤 `invalidateQueries`를 맡고, `useAutoRefresh`가 화면이 보이는 동안 `nextUpdateAt` + 1분에 다시 조회한다. Android에는 같은 역할의 표준 라이브러리가 없다.
- 선택지: (a) `core/query/Query`(ViewModel 하나에 조회 하나, `StateFlow<QueryState>`)를 직접 (b) Store5 같은 캐시 라이브러리 (c) 화면마다 ViewModel에서 따로
- 결정: (a).
  - `Query`는 만들 때 조회하고, 새로고침이 실패해도 데이터를 남긴다. `refetch(cancelRunning)`는 RN `cancelRefetch`와 같다.
  - 자동 새로고침 `autoRefresh()`는 `max(nextUpdateAt + 1분, 마지막 조회 + 1분)`에 다시 조회하고, 조회가 끝날 때마다 다시 예약한다. 화면은 `AutoRefreshEffect`로 STARTED 동안만 돌린다.
  - 앱 복귀(`appReturns`, ProcessLifecycleOwner라 화면 회전에는 반응하지 않음)는 `staleTimeMs`가 지난 조회만 다시 부른다. 새 접근 키 저장(`StoredCredentials.keySaves`)은 진행 중인 조회를 취소하고 다시 부른다(RN `invalidateQueries`).
  - 화면 사이 캐시(A → C 미리 조회, `gcTime`, 무한 조회)는 repository(`core/data`)가 맡고 `Query`의 `fetch`가 repository를 부른다. 필요한 화면을 만들 때 넣는다.
- 근거: 필요한 동작이 위 네 가지뿐이라 라이브러리보다 짧고, RN 동작과 하나씩 대조해 테스트하기 쉽다. (c)는 같은 타이머·복귀 규칙을 화면마다 되풀이한다.
- 영향: 의존성 `androidx.lifecycle:lifecycle-process`(lifecycle 2.11.1과 같은 버전). 공용 Composable `QueryStateView`·`LoadingView`·`CenterSpinner`·`ErrorView`·`FreshnessFooter`·`AsOfFooter`·`FooterLine`(`core/ui`).

## AOS-017: 아이콘은 vector drawable, 서버 설정은 앱 범위 repository
- 날짜: 2026-11-27
- 상태: 확정
- 맥락: B 화면에서 title-bar 아이콘([←]·초기화·›)과 서버 설정 낙관적 PATCH가 처음 필요해졌다. RN은 MaterialCommunityIcons 글꼴과 TanStack Query 캐시·mutation scope를 쓴다.
- 선택지: 아이콘 (a) 쓰는 아이콘만 `res/drawable` vector로 (b) `material-icons-extended`. 설정 (a) `AppContainer`가 갖는 `SettingsRepository` 하나 (b) 화면마다 ViewModel에서 따로
- 결정: 둘 다 (a).
  - 아이콘은 Material Icons(Apache 2.0) path를 `ic_*.xml`로 옮기고 `Icon(painterResource)`로 tint한다.
  - `SettingsRepository`는 앱 범위 CoroutineScope에서 `Query` 하나와 PATCH 줄(Channel)을 갖는다. 진행 중인 조회를 PATCH 앞뒤로 끊고(`Query.cancel`) 응답 값을 넣는다(`Query.setData`). 실패하면 서버 값을 다시 조회한다.
- 근거: extended 아이콘 묶음은 크고 더 이상 갱신되지 않는다. 설정은 B·B-a·A(알림 꺼짐 점)·C-a(차트 조회 값)가 같은 값을 봐야 하고, 화면을 떠나도 보낸 PATCH가 끝나야 한다.
- 영향: 새 아이콘은 drawable을 추가한다. 설정을 읽는 화면은 `container.settingsRepository.state`를 쓴다.

## AOS-018: 알림 권한은 B-a 배너에서 묻고, 다시 물을 수 없으면 앱 알림 설정을 연다
- 날짜: 2026-11-27
- 상태: 확정
- 맥락: B-a는 권한이 꺼져 있으면 배너와 [허용](OS가 다시 물을 수 있을 때)·[설정 열기]를 보인다(screens.md B-a). RN은 expo-notifications의 `canAskAgain`을 쓰지만 Android에는 같은 값이 없다. `shouldShowRequestPermissionRationale`은 처음 묻기 전과 두 번 거절한 뒤 모두 false다.
- 선택지: (a) [허용]을 누르고 창 없이 거절되면(결과 거절 + rationale false) 그때부터 [설정 열기] (b) 물은 적이 있는지 DataStore에 저장
- 결정: (a). 켜짐 여부는 `NotificationManagerCompat.areNotificationsEnabled()`(권한과 앱 알림 스위치 모두)로 보고, 화면이 올라올 때마다 다시 읽는다. Android 12 이하나 권한은 있는데 앱 알림이 꺼진 경우는 바로 [설정 열기](`ACTION_APP_NOTIFICATION_SETTINGS`)다.
- 근거: 저장값은 앱 데이터 삭제·설정 앱의 권한 초기화와 어긋날 수 있다. (a)는 한 번 더 누르게 될 뿐 잘못된 버튼으로 막히지 않는다.
- 영향: 5단계 푸시 작업에서 첫 실행 권한 요청을 넣을 때 같은 `rememberNotificationPermission`을 쓴다.

## AOS-019: 당겨서 새로고침은 Material3 `PullToRefreshBox`, 실패 안내는 `AlertDialog`
- 날짜: 2026-11-27
- 상태: 확정
- 맥락: A 당겨서 새로고침(D-138). RN은 `RefreshControl`, 걸리는 순간 `impactAsync(Light)`, 조회 중 투명 층으로 화면 전체 터치 차단, 5초 시간 초과·실패면 `Alert.alert`(떠 있으면 겹쳐 띄우지 않음)를 쓴다.
- 선택지: 새로고침 (a) Material3 `PullToRefreshBox` (b) 직접 nestedScroll 구현. 안내 (a) Compose `AlertDialog` (b) Toast·Snackbar
- 결정: 둘 다 (a).
  - 햅틱은 `HapticFeedbackType.GestureThresholdActivate`(`rememberRefreshHaptic`). 선택 햅틱(`SegmentTick`)보다 또렷하다.
  - 시간 초과는 ViewModel이 `withTimeoutOrNull(5초)`로 기다리기만 끊고, 조회는 앱 범위에서 계속돼 늦게 끝나면 목록이 바뀐다(`Query.refetchAndAwait`).
  - 안내는 ViewModel의 `refreshFailed` 하나로 띄워 겹치지 않는다. [확인]·바깥 누르기는 닫기만 한다.
  - 터치 차단은 헤더까지 덮는 투명 `Box`가 포인터 이벤트를 모두 소비한다.
- 근거: Material3 기본 부품이 RN `RefreshControl`과 같은 동작(당김 임계점, 진행 중 유지)을 준다. Snackbar는 RN의 [확인] 모달과 다르다.
- 영향: C-a 이전 3년 받기의 시간 초과·실패 안내(D-139)도 같은 `AlertDialog` 문구 틀을 쓴다. 두 곳이 되면 공용(`core/ui`)으로 옮긴다.

## AOS-020: 휴장 달력 조회는 범위 하나를 기억하는 repository, 화면 재진입 때 stale 확인
- 날짜: 2026-11-30
- 상태: 확정
- 맥락: A-a(D-143)는 `GET /v1/calendar?from&to`를 이번 달~다다음 달(앞뒤 하루 넓힘, D-144)로 부른다. RN은 queryKey `calendar(from, to)`에 staleTime(missing 없으면 12시간, 있으면 5분)을 두고 화면 마운트·앱 복귀 때 stale이면 다시 받는다. Android `Query`는 만들 때 조회하고 앱 복귀 때만 stale을 확인했다.
- 선택지: (a) 앱 범위 `CalendarRepository`가 마지막 범위의 `Query` 하나를 들고, 같은 범위로 들어오면 `Query.refetchIfStale()`, 다른 범위(달이 바뀜)면 옛 조회의 자식 scope를 끊고 새로 만든다 (b) 범위별 Map 캐시 (c) ViewModel마다 새 조회
- 결정: (a). `Query.refetchIfStale`를 public으로 열어 화면 재진입에도 쓴다.
- 근거: 범위는 달이 바뀔 때만 달라져 옛 범위를 다시 볼 일이 없다. (c)는 12시간 캐시를 지키지 못한다.
- 영향: C-a·C-c처럼 키가 있는 조회(원자재·기간별)는 Map 캐시가 필요할 수 있어 그때 다시 정한다.

## AOS-021: 차트는 Compose `Canvas` 직접 구현, 확대·이동은 봉 순번 창으로 다룬다
- 날짜: 2026-11-30
- 상태: 확정 (핀치 손동작·햅틱 촉감은 실기기 확인 대기)
- 맥락: TODO 4단계 첫 항목 C-a 스파이크. 검증 항목은 RN D-056과 같다: 봉 756개 이상 + 이평선·rare-level 선, x만 핀치·드래그, 보이는 봉 기준 y 자동 맞춤(log 축), 길게 누르기 십자선, 가장 과거 봉이 보이면 이전 3년을 붙이고 범위 유지(D-104), 60fps. 스파이크 화면은 dev 변형 전용 `app/src/dev/.../spike/ChartSpikeActivity`(시드 고정 합성 일봉, `adb shell am start -n io.github.seyoon.futureetp.dev/io.github.seyoon.futureetp.spike.ChartSpikeActivity`). C-a 본 구현과 함께 지웠다.
- 선택지: (a) Compose `Canvas` 직접 구현 (b) Vico 등 차트 라이브러리
- 결정: (a). 엔진은 `core/chart`에 두고 C-a·C-c가 함께 쓴다.
  - 보이는 범위는 픽셀 변환 행렬이 아니라 봉 순번 창 `BarWindow(first, span)`(화면 왼쪽 끝 소수 봉 순번, 화면 폭의 봉 수)이다. 범위 제한·기간 맞춤·핀치 고정점·드래그가 모두 `ChartViewport.kt`의 순수 함수이고, 과거 봉이 붙으면 `first`에 붙은 봉 수를 더하기만 하면 같은 날짜가 같은 자리에 온다. RN의 `shiftedView`·`sameX`·좌표 보고(`useReportGeom`)가 필요 없다.
  - y는 그리기마다 보이는 봉의 envelope(봉 위 선 포함) 최저·최고로 log 축(`LogYScale`, 위·아래 6% 여백)을 다시 정한다. 행렬을 고쳐 쓰지 않으니 RN의 '전체'에서 드래그할 때 쓰기 충돌(47~55fps)이 없지만, 같은 동작을 위해 '전체'에서는 드래그를 막는다.
  - 상태는 `ChartViewportState`(Compose state) 하나이고 그리기 단계에서만 읽어 제스처 중에는 recomposition 없이 다시 그리기만 한다. 제스처는 `pointerInput` 하나가 터치마다 핀치·드래그·십자선 중 하나로 정한다(`ChartGestures.kt`). 핀치를 시작한 터치에서는 십자선을 켜지 않고(D-056 보충 2026-11-23), 데이터가 바뀌면 십자선을 지우고, 과거 데이터를 받는 동안(locked) 진행 중인 핀치·드래그를 멈춘다(D-108).
  - 봉은 등락 색마다 `android.graphics.Canvas.drawLines` 두 번(꼬리 헤어라인, 몸통 = 굵은 세로선)으로 그려 봉 수와 상관없이 호출 수가 4번이다. 좌표 배열은 데이터마다 한 번 잡아 프레임마다 다시 쓴다. 선은 D-106처럼 보이는 구간만 1px에 점 하나 이하로(`LineSampling.kt`).
- 측정(에뮬레이터 `AOS_Pixel_API_36` `-gpu host`, 60Hz, 이평선 1 + rare-level 선 10 + 롤 음영, 자동 핀치(전체 ↔ 20봉)·자동 드래그 각 240프레임, `withFrameNanos` 간격 평균)

  | 조건 | debug | release(R8) |
  |---|---|---|
  | 756봉 핀치 | 56fps | 58fps |
  | 756봉 드래그 | 58fps | 59fps |
  | 3,988봉 핀치 | 56fps | 56fps |
  | 3,988봉 드래그 | 60fps | 59fps |

  34ms 넘는 프레임은 조건마다 0~2개. adb 스와이프로 끝까지 끌면 이전 3년을 붙인 뒤 보던 봉 범위가 그대로 이어진다(0..251 → 756..1007).
- 근거: 검증 항목이 모두 `Canvas`와 Compose 제스처만으로 통과했고 코드가 RN(victory 위에 직접 만든 y 맞춤·범위 제한·핀치·십자선 유지)보다 짧다. 라이브러리를 써도 이 동작들(최소 봉 수 제한, 손가락 가운데 고정 핀치, 보이는 봉 기준 log y 맞춤, 십자선 유지·탭으로 숨김, 과거 봉 앞붙임 범위 유지)은 직접 맞춰야 해 의존성만 는다.
- 위험: 실기기(120Hz)·실제 핀치 손동작은 아직 보지 않았다. 축소한 봉 4,000개에서 핀치 프레임 일부(240개 중 15개)가 17ms를 넘는다. 끊김이 보이면 축소 때 봉을 묶어 그리기를 검토한다.
- 영향: `core/chart/`(ChartViewport·ChartViewportState·ChartGestures·CandleChart·LineSampling). C-a 본 구현에서 RN 규칙을 순수 함수로 옮겨 붙였다: y축 log 눈금(d3 `scaleLog().ticks` 대응 `logTicks`)·특수 라벨 밀기(`AxisTicks`), x축 월 눈금(`MonthTick`), 상세 박스 귀퉁이(`DetailCorner`), 꼬리표 배치(`ExtremeTagLayout`), 기간 칩(`ChartPeriod`). 축·꼬리표·십자선 글자는 프레임마다 그려 Compose 글자 측정 대신 `android.graphics.Paint`로 바로 그린다(`ChartText`). 한글은 Android 시스템 글꼴 대체로 나와 RN(D-087 Skia Paragraph)과 달리 따로 할 일이 없다. 차트 상태(`ChartViewportState`)는 C-a ViewModel이 가져, 새 데이터가 오는 같은 프레임에 보던 범위 보정과 십자선 지우기를 한다.

## AOS-022: C 차트 캐시는 앱 범위 `ChartCache`, A의 C-a 미리 조회는 두지 않는다
- 날짜: 2026-11-30
- 상태: 확정
- 맥락: RN은 C 차트 query(C-a·C-b·C-c)에 `staleTime`을 `nextUpdateAt`까지, `gcTime`을 1시간 두고(`chartCache.ts`), A에서 원자재를 누르면 화면 전환 동안 C-a를 미리 조회한다(`prefetchDisparityChart`). Android는 C 화면 ViewModel이 조회를 들고 있어 C를 떠나면 데이터가 사라지고, 다시 들어오거나 앱으로 돌아올 때마다 큰 차트 응답을 다시 받았다.
- 선택지: (a) 앱 범위 `ChartCache`(키: 탭·원자재·조회 값)에 응답·받은 시각·이어 받은 페이지 수를 두고, ViewModel이 만들 때 캐시 값으로 시작한다 (b) C 화면 ViewModel을 A 범위로 올려 오래 산다 (c) 지금처럼 매번 조회
- 결정: (a).
  - `Query`가 `initial`(캐시 값)을 받고, 오래되지 않았으면(`isChartStale`: `nextUpdateAt` 전) 만들 때 조회하지 않는다. 앱 복귀도 같은 판정이다. 자동 새로고침·다시 시도는 판정과 상관없이 조회한다.
  - C-a·C-c는 `ChartPages`가 캐시 자리에 이어 받은 페이지 수까지 두어, 오래된 캐시를 다시 받을 때 그만큼 받는다. C-a 키에는 설정 조회 값(기준값·이평선·윈도·rare 레벨)이 들어간다.
  - C-b는 기준일 요청마다 둔다. 본 적 있는 기준일로 옮기면 캐시 값을 바로 보이고, 오래됐으면 이어서 다시 받는다.
  - 마지막으로 넣거나 화면이 놓은 뒤 1시간이 지나면 버린다. 새 접근 키를 저장하면 비운다.
  - A의 C-a 미리 조회는 두지 않는다. Navigation 3는 A에서 누른 그 프레임에 C 항목을 그려 C-a ViewModel이 바로 조회를 시작하므로, RN처럼 화면 전환 동안 앞당길 틈이 없다.
- 근거: RN과 같은 캐시 동작을 화면 생명주기와 떼어 낸다. (b)는 원자재·탭마다 ViewModel이 남고 기간·기준일 같은 화면 상태까지 남아 D-107(목록으로 나가면 기간을 잊음)과 어긋난다.
- 영향: `Query`의 `staleTimeMs`를 `isStale(data, updatedAt)`로 바꿨다(A-a `CalendarRepository`도 이 판정을 쓴다).

## AOS-023: 푸시는 FCM 등록 토큰, Firebase 플러그인은 설정 파일이 있을 때만, 알림 탭은 컨테이너 값으로 백스택에 넘긴다
- 날짜: 2026-11-30
- 상태: 확정
- 맥락: 5단계 푸시(D-037, D-120). RN은 `getDevicePushTokenAsync`로 FCM 등록 토큰을 받아 `PUT /v1/devices`로 보내고, 서버는 FCM HTTP v1 `token`으로 보낸다. firebase-messaging 25.1+는 `getToken`·`onNewToken`을 deprecated로 두고 FID 등록(`register`·`onRegistered`, v1 `fid` 대상)을 권한다. `google-services.json`은 커밋하지 않아(D-141) CI에는 없다. 알림 탭은 Activity intent로 오는데 화면 이동은 Compose 백스택이 한다.
- 결정:
  - 토큰은 `FirebaseMessaging.getToken()`·`onNewToken`을 그 자리에서 deprecated 경고만 억제하고 쓴다. FID로 옮기는 것은 서버 전송 대상과 RN 앱이 함께 바뀌어야 해서 원본(`../futureETP_ReactNative`)에서 정한다.
  - google-services 플러그인은 `app/google-services.json`이 있을 때만 적용한다. 없으면 Firebase가 초기화되지 않아 `FirebasePushTokenSource`가 null을 주고 기기는 토큰 없이 등록된다.
  - 등록은 `core/push/DeviceRegistrar`(프로세스당 한 번, 새 키 저장 때 다시, 토큰 갱신은 마지막 보낸 값과 다를 때만, 실패는 로그만). `MainBackStack`이 키가 있을 때 부르고, 알림 권한을 안 받았고 물을 수 있으면 그때 한 번 묻는다(거부돼도 등록).
  - FCM 서비스 `PushMessagingService`는 `AppContainer`가 필요해 `MainActivity`와 같은 루트 패키지에 둔다(`core`는 루트를 모른다). 앱 사용 중 알림은 메시지의 `channelId`로 직접 띄운다.
  - `MainActivity`는 `singleTask`(RN과 같음)이고 `onCreate`(새로 만들 때만)·`onNewIntent`에서 `type` extra가 있으면 `notificationTarget`으로 `AppContainer.pushTaps`에 넣는다. `MainBackStack`이 받아 백스택을 A 또는 A → C로 바꾸고 비운다. 키가 거절돼 B-b에 있으면 키를 넣은 뒤 간다.
  - `PUT /v1/devices`가 401이면 Android 공통 처리대로 B-b로 간다. RN은 이 요청만 경고하고 넘어가지만, 같은 키로 다른 조회도 곧 401이라 결과는 같다.
- 근거: 서버·RN과 같은 토큰을 써야 지금 서버로 알림이 온다. 조건부 플러그인이면 비밀 파일 없이 CI `check`가 돈다.
- 영향: 원본 D-146(2026-11-30)이 토큰 유지로 정했다. D-146의 조건이 차서 원본이 FID로 옮기면 `PushTokenSource`·`onRegistered`로 바꾼다.

## AOS-024: prod release는 RN과 같은 서명 키로, 설치·업데이트는 adb 재설치
- 날짜: 2026-11-30
- 상태: 확정 (사용자 선택)
- 맥락: 6단계. prod release APK가 서명 없이 만들어져 기기에 설치할 수 없었다. RN은 `~/.config/futureetp/android-release.jks`로 서명하고(D-039) 그 키를 암호화 이미지로 백업한다(D-135). RN은 Firebase App Distribution으로 설치하고 JS는 EAS Update로 받는다. 이 앱은 OTA가 없다.
- 선택지: 서명 (a) RN 키 그대로 (b) Android 전용 새 키 / 설치 (가) adb 직접 설치 (나) Firebase App Distribution
- 결정: (a), (가)
  - `app/build.gradle.kts`가 `~/.config/futureetp/android-release.properties`(gradle 속성 `futureetp.signingProperties`로 바꿈)를 읽어 release 서명을 만든다. 파일이 없으면 이름에 `release`가 들어간 작업을 시작 전에 멈추고, `check`·dev debug 빌드는 그대로 돈다(CI에는 키가 없다).
  - 설치·업데이트는 main 최신에서 `assembleProdRelease` → `adb install -r`. OTA는 두지 않는다. `versionCode`는 지금처럼 이 저장소 커밋 수다.
  - RN 앱과 바꿀 때는 어느 방향이든 지우고 설치한다. 절차는 `docs/ops.md`.
- 근거
  - (a)는 이미 백업된 키 하나만 관리하면 된다. (b)는 백업을 다시 만들어야 하고 전환이 쉬워지지도 않는다. 두 앱은 접근 키를 다른 저장소에 두고 `versionCode`도 RN(커밋 수 574)이 이 저장소(49)보다 커서, 같은 키여도 RN → Android는 다운그레이드로 거부되고 Android → RN은 깔려도 접근 키를 읽지 못한다.
  - (가)는 설치할 도구·스크립트가 없고 본인 기기 하나라 케이블·무선 디버깅으로 충분하다. (나)는 업로드 스크립트와 Firebase 테스터 설정을 이 저장소에 더해야 한다.
- 영향: `app/build.gradle.kts`, `docs/ops.md`(새로 만듦), `AGENTS.md` Commands. 서명 키를 잃으면 RN·Android 둘 다 지우고 설치해야 한다. release 빌드(R8 축소)는 에뮬레이터에서 실행해 B-b까지 확인했고, 접근 키를 넣은 조회는 실기기 설치 때 확인한다.
