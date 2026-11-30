# 운영·기기 설치

가끔 쓰는 명령과 절차. 일상 개발 명령은 `AGENTS.md`의 Commands. 서버 운영·접근 키 생성은 원본 `../futureETP_ReactNative/docs/ops.md`. 모두 저장소 루트에서 실행한다.

## prod 변형 개인 기기 설치 (AOS-024)

준비(처음 한 번)
- 서명 키: RN과 같은 `~/.config/futureetp/android-release.jks`·`android-release.properties`(D-039, D-135 백업에 들어 있음). 다른 곳에 두면 `-Pfutureetp.signingProperties=<경로>`로 넘긴다. 파일이 없으면 이름에 `release`가 들어간 gradle 작업은 시작 전에 멈춘다
- `app/google-services.json`: RN과 같은 파일(prod·dev 패키지가 모두 들어 있음). 없으면 빌드는 되지만 푸시 토큰 없이 기기가 등록된다(AOS-023)
- 기기: 개발자 옵션 → USB 디버깅(또는 무선 디버깅 `adb pair <IP:포트>` → `adb connect <IP:포트>`). `adb devices`에 보이면 된다

빌드·설치
1. `git switch main && git pull` 뒤 미커밋 변경이 없는지 본다. `versionCode`가 커밋 수라 main 최신에서 빌드해야 이전 설치보다 커진다
2. `./gradlew assembleProdRelease` → `app/build/outputs/apk/prod/release/app-prod-release.apk`
3. 서명 확인(선택): `$ANDROID_HOME/build-tools/<버전>/apksigner verify --print-certs <apk>`의 SHA-256이 `keytool -list -v -keystore ~/.config/futureetp/android-release.jks`의 SHA256과 같다
4. `adb -s <기기> install -r app/build/outputs/apk/prod/release/app-prod-release.apk`(기기가 하나면 `-s` 생략). 에뮬레이터는 전용 `AOS_Pixel_API_36`만 쓴다
5. 처음 설치면 앱을 열어 B-b에서 접근 키를 넣는다. 키 QR은 Mac에서 `../futureETP_ReactNative`의 `npm run access-key -- --show < 키 파일`

## 업데이트

- OTA는 없다. 앱이 바뀌면 위 빌드·설치를 다시 한다(`adb install -r`). 같은 서명 키·같거나 큰 `versionCode`면 앱 데이터(접근 키·installation ID·표시 설정)가 그대로 남는다
- `INSTALL_FAILED_VERSION_DOWNGRADE`면 더 오래된 커밋에서 빌드했거나 RN 앱이 깔려 있는 것이다. 아래 "RN 앱과 바꿔 설치"를 본다
- `INSTALL_FAILED_UPDATE_INCOMPATIBLE`면 서명 키가 다르다. 키 파일이 바뀌었는지 먼저 확인하고, 지우고 깔면 데이터가 사라진다

## RN 앱과 바꿔 설치 (AOS-002)

앱 ID가 같아 한 기기에 하나만 깔린다. 서명 키는 같지만 두 앱은 접근 키·installation ID를 다른 저장소에 두어 서로 읽지 못하고, `versionCode`도 저장소별 커밋 수라 RN이 크다. 그래서 어느 쪽으로 바꾸든 지우고 설치한다.

1. 바꾸기 전에 지금 앱의 B-a 알림 설정(알림 원자재·rare 레벨·거부 시간)과 B 표시 설정(언어·등락 색 등)을 적어 둔다
2. `adb uninstall io.github.seyoon.futureetp`(또는 기기에서 앱 삭제)
3. 새 앱을 설치한다. Android는 위 빌드·설치, RN은 원본 `docs/ops.md`의 Android 기기 설치(Firebase App Distribution)
4. 앱을 열어 접근 키를 다시 넣고, 알림 권한을 허용하고, 1에서 적은 설정을 다시 맞춘다
5. 새 installation ID로 서버에 새 기기 행이 생긴다(D-120). 옛 행은 남지만 FCM 토큰이 무효가 되면 서버가 토큰을 비워 알림을 받지 않는다

## 서명 키를 잃었을 때

- D-135 암호화 백업(`futureetp-secrets-YYYYMMDD.dmg`)에서 `~/.config/futureetp`를 되살린다. 백업도 없으면 새 키로는 기존 앱을 업데이트할 수 없어, 지우고 설치(위 "RN 앱과 바꿔 설치"의 1·2·4)해야 한다. RN 앱도 같은 키라 함께 영향을 받는다
