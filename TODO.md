# TODO

목표: Kotlin/Jetpack Compose로 RN 앱(`../futureETP_ReactNative/apps/mobile`)과 같은 기능의 앱 만들기(Android, 개인용, D-011)
지침: 남은 항목만 둔다. 최상위 항목이 하위 항목까지 모두 끝나면 블록째 `docs/history.md`의 같은 절 끝으로 옮긴다. 새 단계·항목은 여기에 추가한다
원본 변경 따라가기: `../futureETP_ReactNative`에서 API·shared 스키마·화면 동작이 바뀌면 그쪽에서 이 파일의 "원본 변경 반영"에 항목을 적는다

## 원본 변경 반영
마지막 대조: futureETP `f55a475`(2026-11-30). 적힌 항목 밖에 빠진 것이 있는지는 `git -C ../futureETP_ReactNative log --oneline f55a475..HEAD -- apps/mobile packages/shared`로 그 뒤 커밋만 이 저장소 구현과 맞춰 본다. 다 보면 이 줄의 커밋을 그 HEAD로 바꾼다
- [ ] 핀치 중 십자선 막기(2026-11-23, futureETP D-087 보충): 두 손가락으로 핀치하다 멈추면 길게 누르기 십자선이 켜지던 것. 핀치를 시작한 터치에서는 손가락을 댄 채 멈춰도 십자선·봉 스냅 햅틱·상세 박스를 띄우지 않고, 손을 모두 떼고 다시 길게 눌러야 나타난다(C-a·C-c 공통, futureETP `charts/useChartViewport.ts` `pinchedInTouch`). screens.md C-a 길게 누르기. `core/chart` 엔진에 반영(AOS-021), C-a 화면에서 기기 확인 뒤 체크
- [x] 레이어 import 방향 lint 강제(2026-11-19, futureETP D-041 변경): feature 간 import 금지, 공용 계층 → features·라우트 금지. `docs/architecture.md` "규칙"과 아래 2단계에 반영됨, 확인 뒤 체크
- [x] 첫 로딩 가운데 스피너(2026-11-19, futureETP 527a3b2, 공용 막대 스켈레톤 `LoadingView`는 반영, 차트 자리는 C-a와 함께): 첫 조회 중 스켈레톤(공용 막대·차트 격자) 위 가운데에 큰 스피너를 겹친다. 차트 탭은 차트 자리 가운데이고, 데이터가 온 뒤 첫 기간 맞춤 전(차트를 감춘 동안)에도 띄운다(e94b2c2). `../futureETP_ReactNative/docs/wireframes/screens.md` 공통 로딩 항목
- [x] 차트 데이터가 바뀌면 십자선·상세 박스 지우기(2026-11-21, futureETP E1 수정): C-a·C-c에서 이전 3년을 앞에 붙이거나 자동 새로고침으로 데이터 배열이 바뀌면 십자선과 상세 박스를 지운다(옛 순번으로 다른 봉을 가리키지 않게). `../futureETP_ReactNative/docs/wireframes/screens.md` C-a 길게 누르기. `ChartViewportState.setData`에 반영(AOS-021), C-a 화면에서 확인 뒤 체크

## 2. 스캐폴딩
- [x] CI(GitHub Actions `.github/workflows/check.yml`에서 `./gradlew check`). 원격은 `github.com/seyoun10/futureETP_Android`(Public, 2026-11-27)

## 3. 공통 기반
- [x] [⟲] 가로 전환·ETP 탭 세로 복귀(D-076, D-103): C title-bar의 [⟲](C-a~C-c, 바뀔 방향 휴대폰 회전 아이콘)로 `SENSOR_LANDSCAPE`/세로를 잠그고, ETP 탭으로 가거나 C를 떠나면 세로로 돌아간다. 가로는 줄인 title-bar와 차트만(탭 바·기준 시각 줄·기간 칩·C-b 기준일 버튼 숨김), 좌우는 컷아웃·옆 내비게이션 바 안쪽. 회전 때 activity를 다시 만들지 않는다(`configChanges`)

## 4. 화면 수직 슬라이스 (RN 순서)
- [x] A 원자재 목록: `GET /v1/commodities`, 대표월물 ●·알림 🔔·거래 없음, 당겨서 새로고침(햅틱·터치 차단·5초 시간 초과 Alert, D-138), C-a 이동·미리 조회 (D-085)
  - 목록·●·🔔·거래 없음·당겨서 새로고침(햅틱·터치 차단·5초 시간 초과 안내)·자동 새로고침·[⚙] 빨간 점은 끝(`feature/commoditylist`, AOS-019). 행을 누르면 C(`feature/commodity`)로 간다. C 차트 캐시(`nextUpdateAt`까지·1시간)는 `ChartCache`, C-a 미리 조회는 두지 않는다(AOS-022)
- [ ] C-a 이격도차트: `GET /v1/commodities/:code/disparity`, 기간 버튼 6개(D-102), 롤 음영, 십자선 상세, 가로 모드, 이전 3년 받기 중 화면 터치 차단·5초 시간 초과·실패 Alert (D-086, D-103, D-108, D-139)
  - 끝(`feature/commodity/disparity`, `core/chart`, AOS-021): 실제 조회(설정 → 조회, 자동 새로고침, 이전 3년 이어 받기·받는 중 C 화면 터치 차단·5초 시간 초과·실패 Alert), 정보 줄 두 줄(기준값 안내 포함), y축 log 눈금·특수 라벨·가이드 점선, x축 월 눈금, 고가·저가 꼬리표, 롤 음영·전환일 점선, 십자선 날짜·가격 라벨과 상세 박스, 기간 칩·가까운 기간 테두리·[↻]. 에뮬레이터에서 dev 서버 NG로 확인
  - 남은 것: 실기기 핀치·봉 스냅 햅틱 확인(확인하면 "원본 변경 반영"의 핀치 중 십자선 막기도 체크)
- [x] C-c 월물차트: `GET /v1/commodities/:code/contracts`, log y축(0 이하면 선형), 보이는 범위 끝값 라벨, 범례·상세 박스 대표월물 `●`, 양끝 월물 롤 수익률, 이어 받기·기간·실패 Alert는 C-a와 공용(`ChartTabController`·`ChartPages`) (D-092, D-093, D-113, D-118)
- [x] C 탭 바 4개(이격도차트 / 월물차트 / 월물커브 / ETP, D-111): 선택 탭 둥근 `surfaceSelected`, 탭이 바뀔 때만 햅틱(D-109), 기준 시각 줄은 지금 탭 것(C-d는 수집 시각만). C-c·C-b·C-d ViewModel은 탭을 처음 열 때 만든다
- [x] C-b 월물커브: `GET /v1/commodities/:code/curve?baseDate`, 기준일 OS 날짜 피커(spinner), 이전·다음 기준일·[↻], 휴장일 이동 안내, 변화율 라벨 배치(`core/chart/CurveLayout.kt`), 롤 수익률 (D-090, D-091, D-114~D-123)
  - 남은 것: 실기기 십자선 햅틱 확인
- [x] C-d ETP 목록(필터·정렬은 앱에서, 기억하지 않음)·C-d-a 상세(탭 밖 스택, 웹 주소만 열기) (D-017, D-047)
- [ ] B 설정·B-a 알림 설정: 낙관적 PATCH, rare-level 입력 검증, 알림 대상 없음 빨간 점 (D-081~D-083, D-124)
  - B·데이터 출처·B-a는 끝(history). A·C title-bar [⚙] 빨간 점과 첫 화면 A도 끝. 기기에서 B·B-a 조회와 저장(PATCH)도 확인했다
- [ ] 화면별 세부 동작은 `../futureETP_ReactNative/docs/wireframes/screens.md`와 하나씩 대조

## 5. 푸시
- [ ] FCM 토큰 등록, 알림 채널 `alerts`·`ops`, 키가 있을 때 앱을 열면 권한 묻기, `PUT /v1/devices`(`aos-<버전>`), 알림 탭 A·A → C, 앱 사용 중 알림 (D-037, D-120, AOS-023)
  - 에뮬레이터(dev 서버)에서 첫 실행 권한 창, 등록(토큰·`aos-1.0.0`), 백그라운드·포그라운드·콜드 스타트 알림과 탭(RARE_LEVEL → C-a, 운영 → A) 확인. 남은 것: 실기기 확인
- [ ] FID 등록(`register`·`onRegistered`, v1 `fid`)으로 옮길지 원본에서 정하기(firebase-messaging 25.1+가 토큰 API를 deprecated로 둠, AOS-023)

## 6. 기기 설치·운영
- [ ] prod 변형 release 빌드를 개인 기기에 설치하는 절차를 `docs/ops.md`(새로 만든다)에 기록
- [ ] RN 앱과 같은 앱 ID라 바꿔 설치할 때 할 일(기존 앱 삭제, 접근 키 다시 입력, 기기 설정 다시 맞춤) 기록
- [ ] 업데이트 배포 방식(OTA 없음, 재설치) 결정
