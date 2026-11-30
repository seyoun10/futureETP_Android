# History

> `TODO.md`에서 끝난 블록을 같은 절 이름 아래로 옮겨 둔다. 최신이 아래.

## 원본 변경 반영
- [x] API 계약 JSON Schema 생성(2026-11-19, futureETP D-142): 응답 모델·계약 테스트가 `packages/shared/contract`를 기준으로 한다(2026-11-27, AOS-012)
- [x] 핀치 중 십자선 막기(2026-11-23, futureETP D-087 보충): 두 손가락으로 핀치하다 멈추면 길게 누르기 십자선이 켜지던 것. 핀치를 시작한 터치에서는 손가락을 댄 채 멈춰도 십자선·봉 스냅 햅틱·상세 박스를 띄우지 않고, 손을 모두 떼고 다시 길게 눌러야 나타난다(C-a·C-c 공통, futureETP `charts/useChartViewport.ts` `pinchedInTouch`). screens.md C-a 길게 누르기. `core/chart` 엔진에 반영(AOS-021), C-a 화면에서 기기 확인 뒤 체크. 에뮬레이터 C-a(GC)에서 두 손가락 핀치 뒤 멈춤·한 손가락만 남긴 채 멈춤 모두 십자선·상세 박스 없음, 다 떼고 다시 길게 누르면 나타남 확인(2026-11-30)
- [x] 레이어 import 방향 lint 강제(2026-11-19, futureETP D-041 변경): feature 간 import 금지, 공용 계층 → features·라우트 금지. `docs/architecture.md` "규칙"과 아래 2단계에 반영됨, 확인 뒤 체크
- [x] 첫 로딩 가운데 스피너(2026-11-19, futureETP 527a3b2, 공용 막대 스켈레톤 `LoadingView`는 반영, 차트 자리는 C-a와 함께): 첫 조회 중 스켈레톤(공용 막대·차트 격자) 위 가운데에 큰 스피너를 겹친다. 차트 탭은 차트 자리 가운데이고, 데이터가 온 뒤 첫 기간 맞춤 전(차트를 감춘 동안)에도 띄운다(e94b2c2). `../futureETP_ReactNative/docs/wireframes/screens.md` 공통 로딩 항목
- [x] 차트 데이터가 바뀌면 십자선·상세 박스 지우기(2026-11-21, futureETP E1 수정): C-a·C-c에서 이전 3년을 앞에 붙이거나 자동 새로고침으로 데이터 배열이 바뀌면 십자선과 상세 박스를 지운다(옛 순번으로 다른 봉을 가리키지 않게). `../futureETP_ReactNative/docs/wireframes/screens.md` C-a 길게 누르기. `ChartViewportState.setData`에 반영(AOS-021), C-a 화면에서 확인 뒤 체크

## 0. 환경
- [x] Android Studio · Zulu JDK 17 · Android SDK · 에뮬레이터는 RN과 함께 쓴다(D-055). 에뮬레이터는 이 저장소 전용 `AOS_Pixel_API_36`(상위 `CLAUDE.md` 기기 표)
- [x] Compose BOM 2026.08.00은 compileSdk 37·AGP 9.1.1 이상이 필요하다. 설치된 SDK 37과 AGP 버전을 확인
- [x] `google-services.json`은 RN(`../futureETP_ReactNative/apps/mobile/google-services.json`)과 같은 Firebase 앱(같은 앱 ID)이다. 커밋하지 않고 복사해 쓴다
  - 결과(2026-11-27): Zulu JDK 17.0.21, Android Studio 2026.2, SDK platforms 34~37.0, build-tools 36.0.0·37.0.0, AVD `AOS_Pixel_API_36`, RN `google-services.json` 있음. Gradle 캐시에 AGP 9.1.1~9.3.1·Kotlin 2.3.20~2.4.20

## 1. 스택 확정
- [x] `docs/tech-stack.md`의 후보를 하나씩 정한다(2026-11-27, AOS-003~AOS-011). 버전은 Maven 메타데이터로 확인
- [x] 차트 방식: Compose `Canvas` 직접 구현(2026-11-30, C-a 스파이크, AOS-021)

## 2. 스캐폴딩
- [x] 프로젝트 생성, 앱 ID `io.github.seyoon.futureetp`·dev `.dev` 두 변형, 앱 이름·아이콘(RN `apps/mobile/assets` 재사용)
- [x] lint·format·test 설정과 검사 명령 하나(`check`), CLAUDE.md Commands를 실제 명령으로 갱신
  - import 방향 규칙(architecture.md "규칙")을 검사에 넣는다. Konsist 아키텍처 테스트(AOS-010)
- [x] dev 변형이 로컬 dev 서버 `GET /v1/health`를 부르는 최소 화면으로 연결 확인
  - 결과(2026-11-27): flavor `dev`(`futureETP Dev`, `.dev`)·`prod`(`futureETP`, `https://futureetp-api.duckdns.org`). 아이콘은 Flutter 저장소가 RN 에셋으로 만든 적응형 아이콘을 복사(minSdk 29라 PNG mipmap 없음). Compose 1.13이 compileSdk 37.1 이상을 요구해 SDK Platform 37.2를 설치했고, Robolectric은 SDK 36부터 Java 21이 필요해 SDK 35로 돈다(AOS-003, AOS-009). `AOS_Pixel_API_36`에서 dev 서버 health `OK`를 확인
- [x] CI(GitHub Actions `.github/workflows/check.yml`에서 `./gradlew check`). 원격은 `github.com/seyoun10/futureETP_Android`(Public, 2026-11-27)

## 3. 공통 기반
- [x] API client: 헤더(Bearer·`X-Device-Id`), 타임아웃 15초, 봉투 디코딩, `AppError`, 재시도 규칙 (D-042, D-072)
  - 결과(2026-11-27): `core/api/ApiClient.request`가 유일한 경로. 키가 없으면 보내지 않고 `UNAUTHORIZED`, 봉투가 아닌 응답은 5xx면 `INTERNAL`·아니면 `SCHEMA_MISMATCH`, 계약에 없는 서버 코드도 `SCHEMA_MISMATCH`. GET만 `NETWORK`·`TIMEOUT`·`INTERNAL`을 1초·2초 뒤 최대 2회 다시 보낸다(RN TanStack Query 기본 backoff). 에러 문구는 `AppErrorCode.messageRes`·`errorTextRes`(RN `errors.*`). 접근 키·기기 ID는 `ApiCredentials`로 받는다
- [x] 응답 모델: `../futureETP_ReactNative/packages/shared/contract/schemas/*.json`과 맞춘 모델 + 계약 테스트 (D-142)
  - 결과(2026-11-27, AOS-012): `core/api/model`에 손으로 쓴 `@Serializable` 모델(날짜·시각·월물은 java.time), `core/api/Endpoints.kt`에 엔드포인트 함수. `ContractTest`가 계약 복사본(futureETP `ed8194a`)과 원본 일치, dev 서버 응답 예시 16개의 스키마 통과·디코딩·왕복 일치, 요청 본문·query의 요청 스키마 통과를 본다. 필드를 하나 빼면 왕복 비교가 실패하는 것을 확인
- [x] installation ID(첫 실행 UUID v4) 생성·보안 저장소 보관 (D-120). `core/storage`의 `SecureStore`(datastore-tink)·`StoredCredentials`가 `AppContainer`의 임시 값을 바꿨다(2026-11-27, AOS-007)
  - 결과: 단위 테스트는 메모리 키셋으로 암호화 저장·복호화 실패 복구·ID 유지·형식 아닌 값 교체·저장소 실패 시 메모리 ID를 본다. `AOS_Pixel_API_36`에서 앱 데이터를 지운 뒤 두 번 실행해 같은 ID가 나오고 `secure.json`이 암호문인 것을 확인(Keystore 경로는 기기에서만 돈다)
- [x] 숫자·날짜 포맷(RN `formatNumber`·`formatDateTime`과 같은 결과) 단위 테스트
  - 결과(2026-11-27): `core/util`의 `formatPrice`·`formatChange`·`formatChangePct`·`formatContractMonth(Short)`·`formatLocalDateTime`·`formatTradeDate`·`compactAmount`(RN `formatAmount`). 반올림은 JS `toFixed`처럼 double의 정확한 값에서 절반 올림(`BigDecimal(double)` + `HALF_UP`, 1.005 → 1.00). 월물·날짜는 java.time 값을 받는다. `FormatTest`가 RN 테스트 기대값과 toFixed 경계값(node로 확인)을 본다
- [x] 세로 잠금은 코드로(`requestedOrientation`, D-076)
  - 결과(2026-11-27): `core/ui/Orientation.kt`의 `lockPortrait`(`SCREEN_ORIENTATION_PORTRAIT`, expo `PORTRAIT_UP`)·`lockLandscape`(`SENSOR_LANDSCAPE`, expo `LANDSCAPE`)·`isLandscape()`(창 크기 너비 > 높이). `MainActivity.onCreate`가 세로로 잠근다. 코드 잠금도 lint `SourceLockedOrientationActivity`가 막아 `lockPortrait`에만 `@SuppressLint`를 단다. `AOS_Pixel_API_36`에서 기기를 가로로 돌려도 앱이 세로로 남는 것을 확인. [⟲]·ETP 탭 세로 복귀는 3단계 마지막 항목
- [x] 접근 키 B-b 붙여넣기·키 확인·첫 화면 분기·거절 이동 (D-044, D-077, D-079)
  - 결과(2026-11-27): `feature/accesskey`(`parseAccessKey`·`AccessKeyViewModel`·`AccessKeyScreen`). 키는 `OutlinedSecureTextField`(`TextObfuscationMode.Hidden`, 입력값은 저장 상태에 남기지 않음)로 받고, 그 키로 `GET /v1/settings`가 성공해야 `saveAccessKey`. `StoredCredentials`가 키를 처음 한 번 읽어 메모리에 두고 `keyState`(`loaded`·`hasKey`·`rejected`)를 낸다. `AppNavigation`은 읽기 전 빈 배경, 키 없으면 백스택 대신 B-b([←] 없음), 있으면 백스택. 저장된 키로 보낸 요청의 서버 `UNAUTHORIZED`는 `ApiClient`가 `ApiCredentials.reportRejected()`로 알리고(새 키 확인·키 없음은 제외), 백스택이 B-b를 얹는다. B-b를 떠나면 거절 표시를 지운다. `AOS_Pixel_API_36` + dev 서버에서 첫 실행 B-b → 틀린 키 "키가 맞지 않습니다" → 맞는 키 저장 뒤 홈, 재실행 때 B-b 건너뜀을 확인. 거절 이동은 인증 화면이 아직 없어 단위 테스트로만 확인. QR은 남은 항목
- [x] 접근 키 B-b QR 읽기 (D-044, D-078, AOS-013)
  - 결과(2026-11-27): CameraX 1.7.0 `Preview`·`ImageAnalysis` + `CameraXViewfinder` + `MlKitAnalyzer`(barcode-scanning 17.3.0, QR만)를 B-b 안 정사각형으로(`QrCameraScanner`). [QR 읽기] → 권한 있으면 바로, 없으면 `RequestPermission(CAMERA)`, 거부·뒤 카메라 없음·연결 실패는 "카메라를 쓸 수 없습니다" 안내. `AccessKeyViewModel.scanned`가 접두사 있는 키만 받아 카메라를 닫고 붙여넣기와 같은 확인·저장, 아니면 "접근 키 QR이 아닙니다" 후 계속 읽기. 매니페스트 `CAMERA` + `android.hardware.camera` `required="false"`, 마이크 권한 없음. 화면 테스트는 `scanner` 슬롯에 가짜 스캐너. `AOS_Pixel_API_36`에서 권한 거부 안내, 허용 뒤 미리보기(가상 장면), [취소] 뒤 카메라 해제를 확인. 실제 키 QR 읽기는 에뮬레이터 장면에 QR을 띄울 수 없어 기기 미확인
- [x] 테마 토큰(다크 전용)·등락 색 설정 저장 (D-031, D-073)
  - 결과(2026-11-27, AOS-014): `core/theme/Tokens.kt`(RN `tokens.ts` 값, 터치 영역만 48dp)·`UpDownPalette.kt`(`upDownPalette`·`changeColor`·`changePairColor`·`LocalUpDownPalette`)·`FutureEtpTheme(upDownStyle)`. `core/settings/DisplaySettingsStore`(Preferences DataStore)가 첫 읽기 때 시스템 지역으로 고른 기본값을 저장하고, `MainActivity`는 첫 값 전 빈 배경. `UpDownPaletteTest`가 RN 테스트 기대값을, `DisplaySettingsStoreTest`가 지역 기본값·첫 기본값 유지·저장·모르는 값 복구를 본다. 설정을 바꾸는 화면은 B 화면 항목
- [x] i18n ko/en, 앱 안 언어 설정을 서버 기기 설정과 맞춤 (D-033, D-073, D-137) + 앱 실행 때 시간대 PATCH (D-084)
  - 결과(2026-11-27, AOS-015): `core/settings/AppLocale`(AppCompat 1.8.0 per-app language)이 첫 실행 때 기기 언어로 ko/en을 저장하고, `feature/settings/DeviceSettingsSync`가 키가 있는 동안 STARTED마다 서버 설정을 받아 시간대·언어가 다르면 한 번의 PATCH로 보낸다(같은 값은 프로세스당 한 번). `AppLocaleTest`·`DeviceSettingsSyncTest`(RN 테스트 경우). `AOS_Pixel_API_36`(기기 en-US)에서 데이터를 지운 첫 실행 뒤 앱 언어 `[en]`, `cmd locale set-app-locales --locales ko`로 B-b가 한국어로 바뀌는 것을 확인. PATCH는 저장된 키가 없어 기기에서 보지 못했고 단위 테스트로만 확인. 언어를 고르는 화면은 B 화면 항목
- [x] 공용 조회 UI: 기준 시각 줄·로딩/오류 분기·`nextUpdateAt` + 1분 자동 새로고침·앱 복귀 재조회·새 접근 키 저장 뒤 다시 조회 (D-048, D-075, D-077)
  - 결과(2026-11-27, AOS-016): `core/query/Query`(RN TanStack Query + `useAutoRefresh` 대응)와 `core/ui`의 `QueryStateView`·`LoadingView`(막대 스켈레톤 + 가운데 스피너)·`ErrorView`·`AutoRefreshEffect`·`FreshnessFooter`·`AsOfFooter`·`FooterLine`. 앱 복귀는 `appReturns`(ProcessLifecycleOwner), 새 키 저장은 `StoredCredentials.keySaves`. 빈 상태는 RN처럼 화면마다 둔다. `QueryTest`가 자동 새로고침 시각·실패 뒤 1분 재시도·staleTime 복귀·새 키 취소 재조회를, `QueryStateViewTest`가 분기와 기준 시각 줄 문구를 본다. 아직 쓰는 화면이 없어 기기 확인은 A 화면에서. C 탭 아래 줄(RN `TabFreshnessFooter`)은 C 화면 항목
- [x] 2단계 임시 화면 `feature/devhealth`·`dev_health_*` 문구 지우기(B 화면과 함께, 2026-11-27)
- [x] [⟲] 가로 전환·ETP 탭 세로 복귀(D-076, D-103): C title-bar의 [⟲](C-a~C-c, 바뀔 방향 휴대폰 회전 아이콘)로 `SENSOR_LANDSCAPE`/세로를 잠그고, ETP 탭으로 가거나 C를 떠나면 세로로 돌아간다. 가로는 줄인 title-bar와 차트만(탭 바·기준 시각 줄·기간 칩·C-b 기준일 버튼 숨김), 좌우는 컷아웃·옆 내비게이션 바 안쪽. 회전 때 activity를 다시 만들지 않는다(`configChanges`)

## 4. 화면 수직 슬라이스
- [x] C-a 차트 스파이크: 봉 756·3,988개 + 이평선·rare-level 선 10개, 핀치·드래그·십자선, 이전 3년 이어 받기 범위 유지, 에뮬레이터 56~60fps (D-056, D-087, D-104, D-106, AOS-021)
- [x] B 설정·데이터 출처 (D-081~D-083, D-141, AOS-017)
  - 결과(2026-11-27): `feature/settings`(`SettingsScreen`·`SettingsViewModel`·`RareLevelsInput`·`RareLevels`)와 `feature/datasources`. 서버 설정은 앱 범위 `core/data/SettingsRepository`(RN `useSettings`·`useUpdateSettings`): 아직 끝나지 않은 PATCH를 보낸 순서대로 얹어 보이고, PATCH는 하나씩 보낸다. 실패하면 그 변경만 빠지고 저장 실패 줄을 보이며 서버 값을 다시 조회한다. 알림 대상 변경 뒤 A 목록 갱신은 훅(`onAlertCommodityChanged`)만 두었다. rare-level은 소수 첫째 자리로 반올림한 값으로 중복을 보고, 숫자 키패드 완료 키(또는 키패드가 닫힘)에서 검증·정렬·저장한다. 키패드가 올라오면 칸과 안내 줄을 끌어올리고, 맨 아래 줄 `AOS dev: 1.0.0 (빌드 N)`은 키패드가 덮는다. [초기화]는 확인 뒤 언어·등락 색(기기 기준)과 이격도차트 기본값을 되돌린다. 공용 `ScreenHeader`·`HeaderIconButton`·`SectionHeader`·`SegmentedControl`·`rememberTapHaptic`·원자재 이름(`core/ui`). A가 아직 없어 B가 임시 첫 화면이고, 알림 행은 B-a가 생길 때 연결한다. 테스트는 `RareLevelsTest`·`SettingsRepositoryTest`·`SettingsScreenTest`(Robolectric). 이 에뮬레이터에 저장된 키가 없어 기기 확인은 못 했다
- [x] B-a 알림 설정 (D-007, D-026, D-081, D-124, AOS-018)
  - 결과(2026-11-27): `feature/alertsettings`(`AlertSettingsScreen`·`AlertSettingsViewModel`·`QuietTimeSection`·`QuietTimes`). B와 같은 `SettingsRepository`를 써서 바꾼 값이 B 알림 행에도 바로 보인다. 대상 원자재는 [없음|금|은|원유|천연가스](없음 = `alertCommodity` null), 적용 기준 요약(기준값·이평선·분포 기간, 레벨), 알림 거부 시간 스위치(켜면 23:00~07:00) + 시작·종료 버튼 → 30분 단위 48칸 시트(`ModalBottomSheet`, 반대쪽 시각은 고를 수 없음), 자정을 넘으면 `다음 날`. 권한이 꺼져 있으면 맨 위 배너 [허용]/[설정 열기](`core/push/rememberNotificationPermission`, `POST_NOTIFICATIONS`). 공용으로 옮긴 것: `SaveFailedLine`, `SegmentedControl(stacked)`, `formatRareLevel`(`core/util`), `HeaderIconButton(badge)`·`SettingsHeaderButton`(빨간 점, A·C에서 단다). 테스트는 `QuietTimesTest`·`AlertSettingsScreenTest`·`SettingsHeaderButtonTest`(Robolectric). 저장된 키가 없어 기기 확인은 못 했다
- [x] C-c 월물차트: `GET /v1/commodities/:code/contracts`, log y축(0 이하면 선형), 보이는 범위 끝값 라벨, 범례·상세 박스 대표월물 `●`, 양끝 월물 롤 수익률, 이어 받기·기간·실패 Alert는 C-a와 공용(`ChartTabController`·`ChartPages`) (D-092, D-093, D-113, D-118)
- [x] C 탭 바 4개(이격도차트 / 월물차트 / 월물커브 / ETP, D-111): 선택 탭 둥근 `surfaceSelected`, 탭이 바뀔 때만 햅틱(D-109), 기준 시각 줄은 지금 탭 것(C-d는 수집 시각만). C-c·C-b·C-d ViewModel은 탭을 처음 열 때 만든다
- [x] C-b 월물커브: `GET /v1/commodities/:code/curve?baseDate`, 기준일 OS 날짜 피커(spinner), 이전·다음 기준일·[↻], 휴장일 이동 안내, 변화율 라벨 배치(`core/chart/CurveLayout.kt`), 롤 수익률 (D-090, D-091, D-114~D-123)
- [x] C-d ETP 목록(필터·정렬은 앱에서, 기억하지 않음)·C-d-a 상세(탭 밖 스택, 웹 주소만 열기) (D-017, D-047)
- [x] A 원자재 목록: `GET /v1/commodities`, 대표월물 ●·알림 🔔·거래 없음, 당겨서 새로고침(햅틱·터치 차단·5초 시간 초과 Alert, D-138), C-a 이동·미리 조회 (D-085)
  - 목록·●·🔔·거래 없음·당겨서 새로고침(햅틱·터치 차단·5초 시간 초과 안내)·자동 새로고침·[⚙] 빨간 점은 끝(`feature/commoditylist`, AOS-019). 행을 누르면 C(`feature/commodity`)로 간다. C 차트 캐시(`nextUpdateAt`까지·1시간)는 `ChartCache`, C-a 미리 조회는 두지 않는다(AOS-022)

## 5. 푸시
- [x] FID 등록(`register`·`onRegistered`, v1 `fid`)으로 옮길지 원본에서 정하기(firebase-messaging 25.1+가 토큰 API를 deprecated로 둠, AOS-023)
  - 결과(2026-11-30, 원본 D-146): 등록 토큰 유지. 형제 앱은 deprecated 경고만 억제하고 토큰 API를 쓴다(이미 그렇게 구현됨). expo-notifications가 firebase-messaging 25.1.2+를 쓰거나 FCM이 토큰 종료일을 발표하면 원본에서 다시 정한다(원본 `npm run deps:watch`가 앞의 것을 감시)

## 6. 기기 설치·운영
- [x] prod release 서명(RN과 같은 키)과 개인 기기 설치 절차 `docs/ops.md` (AOS-024, 2026-11-30)
- [x] RN 앱과 바꿔 설치할 때 할 일(지우고 설치, 접근 키·설정 다시 맞춤) 기록 (AOS-002, AOS-024)
- [x] 업데이트 배포: OTA 없음, `adb install -r` 재설치 (AOS-024)
