# AGENTS.md

This file provides guidance to AI coding agents (Claude Code, Codex) when working with code in this repository.

## Project Overview

Kotlin/Jetpack Compose로 만드는 futureETP 앱(Android). 기능·화면·동작은 RN 앱(`../futureETP_ReactNative/apps/mobile`)과 똑같이 맞춘다. 사용자 본인 1명이 쓰는 개인용 앱이고 스토어에 배포하지 않는다(D-011).

- 서버는 만들지 않는다. `../futureETP_ReactNative/apps/server`(prod VM, dev는 로컬 Mac)를 함께 쓴다
- 제품·화면·API 계약의 원본은 `../futureETP_ReactNative`다. 이 저장소는 Kotlin/Jetpack Compose 구현과 그 결정만 갖는다 (D-141, AOS-001)
- 앱 ID는 RN과 같은 `io.github.seyoon.futureetp`(dev `.dev`)라 한 기기에 RN 앱과 함께 설치할 수 없다 (AOS-002)
- 진행 단계와 남은 항목은 `TODO.md`. RN 따라잡기는 `TODO.md` "원본 변경 반영" 절의 항목과 "마지막 대조" 커밋 이후 RN 커밋으로 한다

## 공통 문서 (원본, 읽기만)

작업 전 관련 문서만 골라 읽는다. 원본 문서를 고쳐야 하면 이 저장소가 아니라 `../futureETP_ReactNative`에서 고치도록 사용자에게 제안한다.

| 무엇 | 경로 |
|---|---|
| 서비스 기획·용어·계산 정의·사용자 흐름 | `../futureETP_ReactNative/docs/product.md` |
| 화면 와이어프레임과 화면별 세부 동작 | `../futureETP_ReactNative/docs/wireframes/screens.md` |
| API 규약(요청 헤더·응답 봉투·에러 코드·값 형식·freshness·AppError·엔드포인트) | `../futureETP_ReactNative/docs/architecture.md`의 "API 통신 및 에러 처리 규약" 절 |
| 다른 클라이언트 규칙(계약 공유·앱 ID·`appVersion` 접두사) | `../futureETP_ReactNative/docs/architecture.md`의 "다른 클라이언트" 절 |
| API 계약(엔드포인트·헤더·에러 코드, 응답·본문·쿼리 JSON Schema) | `../futureETP_ReactNative/packages/shared/contract/api.json`, `schemas/*.json` (D-142, 생성 파일) |
| 응답 필드 정의 원본(zod, refine 규칙·주석은 여기만) | `../futureETP_ReactNative/packages/shared/src/*.ts` |
| 결정 기록 D-xxx(2천 줄, 통째로 읽지 않음) | `../futureETP_ReactNative/docs/decisions.md`. `grep -n '^## D-' ../futureETP_ReactNative/docs/decisions.md`로 목록을 본 뒤 필요한 항목만 |
| RN 구현(동작이 문서로 모호할 때 참고) | `../futureETP_ReactNative/apps/mobile/src/` |
| 운영(서버 주소·접근 키 생성·dev 서버 실행) | `../futureETP_ReactNative/docs/ops.md`, `../futureETP_ReactNative/.claude/rules/server.md`의 명령 |

## 이 저장소 문서

결정이 바뀌면 해당 문서도 함께 갱신한다.

- `TODO.md`: 단계별 남은 항목. 끝난 블록은 `docs/history.md`(필요해지면 만든다)로 옮긴다
- `docs/tech-stack.md`: 스택 후보와 확정 결과(버전·출처 날짜)
- `docs/architecture.md`: 디렉터리 구조, 레이어, RN 구조 대응, D-번호 적용표
- `docs/decisions.md`: 이 저장소 결정 AOS-xxx. D-xxx(공통)와 번호가 겹치지 않는다
- `docs/ops.md`: prod 기기 설치·업데이트·RN 앱과 바꿔 설치

## Domain Context

용어 정의 전체는 `../futureETP_ReactNative/docs/product.md`의 "용어"·"계산 정의".

- CME 원자재 선물 데이터를 보는 앱. 모든 계산은 서버가 CME 공식 정산가(settlement) 기준으로 하고, 날짜는 CME 거래일(미국 중부 17시에 바뀜)로 센다
- 화면: A 원자재 목록, C 원자재 화면(하단 탭), B 설정, rare 레벨 도달 푸시 알림. 화면 ID·이름·탭 순서는 `../futureETP_ReactNative/docs/wireframes/screens.md` 첫 화면 표가 원본이라 여기 적지 않는다
- 장 상태는 장중/휴장/정산 대기(`OPEN`·`CLOSED`·`SETTLEMENT_PENDING`, D-022)

## Architecture 규칙

상세는 `docs/architecture.md`, 스택은 `docs/tech-stack.md`.

- 언어: Kotlin
- 레이어: Composable 화면 → ViewModel + `StateFlow` → repository(조회·캐시) → API client. 화면에서 HTTP를 직접 부르지 않는다 (D-041 대응)
- 앱은 계산하지 않는다. 서버 값을 표시만 한다(포맷·반올림 표시는 예외)
- API
  - 기본 경로 `<서버>/v1`. `/v1/health` 밖 모든 요청에 `Authorization: Bearer <접근 키>`와 `X-Device-Id: <installation ID>` (D-036, D-120)
  - 응답은 항상 `{ success: true, data } | { success: false, error: { code, message } }`. 봉투와 `data`를 모델로 디코딩하고 실패는 `SCHEMA_MISMATCH` (D-042)
  - 모든 실패는 `AppError`(서버 코드 `UNAUTHORIZED`·`RATE_LIMITED`·`VALIDATION_FAILED`·`NOT_FOUND`·`INTERNAL` + 앱 코드 `NETWORK`·`TIMEOUT`·`SCHEMA_MISMATCH`). 타임아웃 15초, 재시도는 `NETWORK`·`TIMEOUT`·`INTERNAL`만 최대 2회, 변경 요청은 자동 재시도 없음 (D-072)
  - `UNAUTHORIZED`면 어느 화면에서든 B-b로 보내고 거절 줄을 보인다 (D-079)
  - 응답 모델은 `../futureETP_ReactNative/packages/shared/contract/schemas/*.json`과 필드·nullable·enum 값을 맞춘다. 모델 생성 도구를 쓰면 이 파일을 입력으로 한다 (D-142)
- 접근 키·installation ID는 Android Keystore 키로 암호화한 저장소(androidx `datastore-tink`, AOS-007)에만 둔다. 앱 번들·저장소에 넣지 않는다. 예외는 dev 변형의 `DEV_API_TOKEN`뿐 (D-043, D-044)
- dev 서버 주소·`DEV_API_TOKEN`은 `secrets.properties`(커밋 안 함, `secrets.example.properties`만 커밋)를 dev 변형 `BuildConfig`로만 넣는다
- 변형: Gradle buildType/flavor `dev`·`prod`, dev는 `applicationIdSuffix = ".dev"` (D-043, D-052 대응)
- 사용자에게 보이는 문구는 i18n 리소스로만 쓴다(ko 기준, en). `res/values/strings.xml`(ko 원문)·`values-en`(AOS-011) + 앱 안 언어는 `AppCompatDelegate.setApplicationLocales`(per-app language) (D-033, D-073)
- 시세 숫자·월물 표기(`2,405.1`·`+0.51%`·`DEC26`)는 언어와 상관없이 RN `../futureETP_ReactNative/apps/mobile/src/lib/formatNumber.ts` 규칙과 같게 만든다
- 다크 전용 테마 토큰, 차트 색은 토큰에서, 등락 색은 표시 설정에서 읽는다 (D-031, D-073)
- `PUT /v1/devices`의 `appVersion`은 `aos-<버전>`으로 보낸다 (AOS-002)
- 푸시: FCM 토큰(`FirebaseMessaging.getInstance().token`)을 `PUT /v1/devices`로 보낸다. Android 13+ 알림 권한 요청과 알림 채널은 RN 앱과 같은 채널 ID를 쓴다 (D-037)

## Conventions

- commit message: Conventional Commits(`feat:`, `fix:`, `chore:`, `docs:`). 관련 결정 번호를 끝에 `(D-xxx)`·`(AOS-xxx)`로 붙인다
- PR·머지: main은 보호돼 있어 브랜치 → PR → `check` 통과 → squash 머지로만 반영한다. squash 커밋 제목이 PR 제목이므로 PR 제목을 커밋 메시지 규칙대로 쓴다 (D-145)
- 커밋 전 검사 명령(아래 Commands의 `./gradlew check`) 통과. 문서만 바꾼 커밋은 생략
- `fix:` 커밋은 회귀 테스트를 함께 넣는다. 시각 조정만 예외로 기기 확인으로 대신한다
- 이름: 클래스 `UpperCamelCase`, 함수·변수 `lowerCamelCase`, Composable은 `UpperCamelCase`. Kotlin 공식 코딩 컨벤션을 따른다
- 테스트: JUnit 5(또는 4) + kotlinx-coroutines-test, Compose UI test(Robolectric 또는 기기)
- 화면 전용 코드는 해당 feature 안에 두고, 두 곳 이상에서 쓰면 공용 계층으로 옮긴다

## Commands

전용 기기: Android 에뮬레이터 `AOS_Pixel_API_36`. 다른 저장소 기기에는 설치하지 않는다(앱 ID가 같아 덮어쓴다). 전체 배정은 `../AGENTS.md`

- 처음 한 번: `cp secrets.example.properties secrets.properties` 뒤 값 넣기, `cp ../futureETP_ReactNative/apps/mobile/google-services.json app/`(둘 다 커밋 안 함)
- `./gradlew check`: 커밋 전 검사 전부(Android lint `lintDevDebug`, ktlint, detekt, dev·prod 단위 테스트 + Robolectric Compose UI 테스트 + Konsist import 방향 테스트). 통과해야 커밋
- `./gradlew installDevDebug`: dev 변형 설치(에뮬레이터 `AOS_Pixel_API_36`). 실행 `adb shell am start -n io.github.seyoon.futureetp.dev/io.github.seyoon.futureetp.MainActivity`
- `./gradlew testDevDebugUnitTest`: 단위 테스트. 단일: `--tests "*.SettingsViewModelTest"`
- `./gradlew lintDevDebug` / `ktlintCheck` / `detekt`: 검사 하나씩. 포맷 자동 수정은 `./gradlew ktlintFormat`
- 계약이 바뀌면: `scripts/sync-contract.sh`(원본 계약 복사) → 모델(`core/api/model`) 수정 → dev 서버를 띄우고 `scripts/capture-fixtures.sh [이름 ...]`(응답 예시 저장). `ContractTest`가 복사본과 원본이 다르면 실패한다 (AOS-012)
- `./gradlew assembleProdRelease`: prod release(RN과 같은 서명 키 `~/.config/futureetp/android-release.properties`, 없으면 멈춤). 기기 설치·업데이트·RN 앱과 바꿔 설치는 `docs/ops.md` (AOS-024)
- 버전은 `gradle/libs.versions.toml`에만 둔다. compileSdk 37.2(SDK Platform `android-37.2` 필요), Robolectric은 SDK 35로 돈다(`app/src/test/resources/robolectric.properties`, AOS-009)
- dev 서버 실행은 `../futureETP_ReactNative`에서 `npm run dev -w apps/server`(포트 3000). 에뮬레이터는 `http://10.0.2.2:3000`(dev 변형 기본값, `secrets.properties`의 `DEV_API_BASE_URL`로 바꿈)
