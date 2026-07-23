# YT Music Widget

유튜브 뮤직(및 기타 미디어 앱)의 재생 상태를 홈 화면 위젯으로 표시하고 제어하는 안드로이드 앱입니다.

`MediaSession` / `NotificationListenerService` 기반이므로 유튜브 뮤직의 비공개 API를 사용하지 않습니다.

## 구성

- 앨범아트 전체 배경 + 둥근 모서리
- 제목(크게), 게시자(작게)
- 진행바 + 경과/전체 시간
- 이전 곡, 재생/일시정지, 다음 곡, 셔플 (셔플 켜짐 시 아이콘 아래 점 표시)
- 위젯 크기 3단계 (자동 / 작게 / 보통 / 크게)
- 앨범아트 투명도 및 어둡게 덮기 조절

## 요구 사항

- Android Studio Ladybug 이상
- JDK 17
- Android SDK Platform 36
- 기기: Android 8.0 (API 26) 이상

## 안드로이드 스튜디오에서 열기

1. 압축을 풀고 Android Studio에서 `File > Open`으로 `YTMusicWidget` 폴더를 선택합니다.
2. Gradle Sync가 자동으로 실행되며 의존성을 내려받습니다.
3. `local.properties`는 Android Studio가 자동 생성합니다. 수동으로 만들 경우 `local.properties.example`을 참고하세요.

## 명령줄에서 APK 빌드

Android SDK 경로를 먼저 지정합니다.

```bash
cd YTMusicWidget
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

1. 앱을 실행하고 **알림 접근 권한 설정 열기**를 눌러 목록에서 이 앱을 허용합니다. 이 권한이 없으면 위젯에 아무것도 표시되지 않습니다.
2. **배터리 최적화 설정 열기**에서 이 앱을 제외합니다. 갤럭시(One UI)는 백그라운드 제한이 강해 이 단계를 건너뛰면 위젯 갱신이 끊길 수 있습니다.
3. 홈 화면을 길게 눌러 위젯을 추가합니다. 배치 시 설정 화면이 뜹니다.
4. 유튜브 뮤직에서 곡을 재생합니다.

## 크기 단계

| 단계 | 기준 | 구성 |
|---|---|---|
| 작게 | 높이 70dp 미만 또는 너비 180dp 미만 | 제목 + 재생/일시정지 |
| 보통 | 높이 70~110dp | 제목 + 게시자 + 컨트롤 4개 |
| 크게 | 높이 110dp 이상 | 제목 + 게시자 + 진행바 + 컨트롤 4개 |

Android 12 이상에서는 크기 모드를 "자동"으로 두면 시스템이 리사이즈 즉시 알맞은 레이아웃을 고릅니다. 그 이하 버전에서는 `onAppWidgetOptionsChanged` 시점에 갱신됩니다.

## 알려진 제약

- `RemoteViews`는 드래그 가능한 `SeekBar`를 지원하지 않습니다. 진행바를 누르면 반투명 화면이 떠서 탐색할 수 있게 우회 구현했습니다.
- 셔플 상태 조회 및 토글은 미디어 앱이 `setShuffleMode`를 노출할 때만 동작합니다. 지원하지 않으면 무시됩니다.
- 재생 중에는 1초 간격으로 진행바를 갱신합니다. 배터리 소모가 신경 쓰이면 `MediaNotificationListener.TICK_MS` 값을 늘리세요.
- 유튜브 뮤직이 표준 `MediaSession`을 노출하지 않도록 변경하면 곡 정보를 가져올 수 없게 됩니다.
