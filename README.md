# MediaWidget

현재 재생 중인 미디어의 상태를 홈 화면 위젯으로 표시하고 제어하는 안드로이드 앱입니다.

`MediaSession` / `NotificationListenerService` 기반이라 특정 앱의 비공개 API를 쓰지 않으며, **표준 `MediaSession`을 노출하는 모든 미디어 앱**(유튜브 뮤직, 유튜브, Spotify, 팟캐스트 앱 등)과 동작합니다.

## 표시 대상 선택 규칙

1. **재생 중인 세션 우선** — 어떤 앱이든 지금 재생 중이면 그 앱을 표시
2. 재생 중인 게 없으면 **직전에 보여주던 세션 유지**
3. 세션이 하나도 없으면 **공백**

## 구성

- 앨범아트 전체 배경 (좌우로 긴 이미지는 확대, 둥근 모서리, 가장자리 비네트 그림자)
- 상단에 **현재 오디오 출력 장치** 표시 (블루투스 기기명 등)
- 긴 제목은 왼쪽으로 연속 스크롤하고 짧은 제목은 고정 표시
- 진행 바 + 경과 시간 및 전체 시간
- 재생한 구간 위에 앨범 색상에 맞춰 오른쪽으로 흐르는 파도
- 이전 곡 · 재생/일시정지 · 다음 곡 컨트롤
- 제목, 진행 바, 파도, 시간 또는 배경을 누르면 **재생 중인 앱 실행** (큰 위젯 기준)
- 위젯 크기 3단계 (자동 / 작게 / 보통 / 크게)
- **위젯 투명도**(배경만 반투명, 글자·버튼은 선명) 및 어둡게 덮기 조절
- 앱의 **내 위젯**에서 위젯별 파도 높이, 불투명도, 속도, 색상 연동과 절전 동작 설정

## 요구 사항

- Android Studio Ladybug 이상
- JDK 17
- Android SDK Platform 36
- 기기: Android 8.0 (API 26) 이상

## 안드로이드 스튜디오에서 열기

1. Android Studio에서 `File > Open`으로 프로젝트 폴더를 선택합니다.
2. Gradle Sync가 자동으로 실행되며 의존성을 내려받습니다.
3. `local.properties`는 Android Studio가 자동 생성합니다. 수동으로 만들 경우 `local.properties.example`을 참고하세요.

## 명령줄에서 APK 빌드

Android SDK 경로를 먼저 지정합니다.

```bash
echo "sdk.dir=$HOME/Library/Android/sdk" > local.properties   # macOS
# echo "sdk.dir=$HOME/Android/Sdk" > local.properties         # Linux
# Windows: sdk.dir=C\:\\Users\\사용자명\\AppData\\Local\\Android\\Sdk
```

디버그 APK를 빌드합니다.

```bash
./gradlew assembleDebug
```

결과물 경로:

```
app/build/outputs/apk/debug/app-debug.apk
```

기본 패키지와 독립 설치용 패키지를 함께 빌드하려면 아래 명령을 사용합니다.

```bash
./gradlew assembleRelease assembleStandalone
```

기본 패키지는 `com.example.ytmwidget`, 독립 설치용 MediaWidget Wave는 `com.example.ytmwidget.wave`입니다. 기존 앱을 업데이트할 때는 같은 패키지와 서명 키를 사용하세요.

## 스마트폰에 설치

USB 디버깅을 켠 뒤 케이블로 연결하고:

```bash
./gradlew installDebug
```

또는 APK를 직접 설치합니다.

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

`adb`가 없으면 `app-debug.apk` 파일을 휴대폰으로 옮겨 파일 관리자에서 실행해도 됩니다. 이때 "출처를 알 수 없는 앱 설치"를 허용해야 합니다.

릴리스 빌드가 필요하면 `./gradlew assembleRelease`를 사용합니다. 현재는 편의를 위해 디버그 키로 서명하도록 설정되어 있으니, 배포용으로 쓰려면 `app/build.gradle.kts`에 별도 `signingConfig`를 지정하세요.

## 최초 실행 설정

1. 앱을 실행하고 **알림 접근 허용**를 눌러 목록에서 이 앱을 허용합니다. 이 권한이 없으면 위젯에 아무것도 표시되지 않습니다.
2. **배터리 설정**에서 이 앱을 제외합니다. 갤럭시(One UI)는 백그라운드 제한이 강해 이 단계를 건너뛰면 위젯 갱신이 끊길 수 있습니다.
3. 홈 화면을 길게 눌러 위젯을 추가합니다. 배치 시 설정 화면이 뜹니다.
4. 미디어 앱에서 곡/영상을 재생하면 위젯에 표시됩니다.

> 재설치(Run) 후에는 기존 위젯이 깨질 수 있습니다. 위젯을 제거하고 새로 추가하세요.

## 크기 단계

| 단계 | 기준 | 구성 |
|---|---|---|
| 작게 | 높이 70dp 미만 또는 너비 180dp 미만 | 제목 + 재생/일시정지 |
| 보통 | 높이 70~110dp | 제목 + 게시자 + 컨트롤 + 셔플 |
| 크게 | 높이 110dp 이상 | 출력장치 + 제목 + 게시자 + 진행바 + 컨트롤 |

- 큰 위젯에서 런처가 보고한 최소 높이가 150dp 미만이면 진행 바와 시간, 재생 컨트롤을 숨깁니다.
- Android 12 이상에서 크기 모드를 "자동"으로 두면 시스템이 리사이즈 즉시 알맞은 레이아웃을 고릅니다. 그 이하에서는 `onAppWidgetOptionsChanged` 시점에 갱신됩니다.

## 권한

- `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` — 배터리 최적화 예외 요청
- `BLUETOOTH_CONNECT` — 출력 장치의 실제 블루투스 기기명 표시 (Android 12+)
- 알림 접근(`BIND_NOTIFICATION_LISTENER_SERVICE`) — 설정에서 사용자가 직접 허용

## 알려진 제약

- 진행 바는 읽기 전용입니다. 재생 위치는 미디어 앱에서 조절합니다.
- 배경에만 선택한 투명도를 적용합니다. 글자와 버튼은 원래 밝기를 유지합니다.
- 셔플은 보통(MEDIUM) 크기에서만 노출되며, 미디어 앱이 `setShuffleMode`를 지원할 때만 동작합니다.
- 출력 장치명은 `AudioManager` 기준의 근사치이며, 블루투스 기기명은 `BLUETOOTH_CONNECT` 권한이 있어야 정확히 표시됩니다.
- 화면이 켜져 있을 때 진행 바를 곡 길이와 재생 속도에 따라 0.1~1초 간격으로 갱신합니다. 절전 모드에서는 1초 간격으로 갱신합니다.
- 앱이 표준 `MediaSession`을 노출하지 않으면 곡 정보를 가져올 수 없습니다.
