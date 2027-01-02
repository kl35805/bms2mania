# bms2mania 아키텍처

1차 MVP 기준의 대략적인 아키텍처입니다.
요구사항은 [requirements.md](./requirements.md), 파일 형식은 [format.md](./format.md)를 참고하세요.

---

## 1. 모듈 구성

Gradle 멀티모듈 2개로 구성한다.

```
bms2mania/
├── core/   ← 변환·스캔·난이도표 로직 (순수 Java, JavaFX 의존 없음)
└── app/    ← JavaFX 화면 (core를 호출만 함)
```

나누는 이유:
- **테스트 용이성**: core에 JavaFX 의존이 없어서 JUnit만으로 변환 로직 전체를 테스트할 수 있다.
- **경계 강제**: 화면 코드가 변환 로직에 섞이는 것을 Gradle 의존 관계가 막는다.
- **설계 의도 표현**: 로직과 UI를 분리했다는 점이 레포 구조에서 바로 드러난다.

---

## 2. 데이터 흐름

```
 [BMS 폴더]                         [난이도표 URL]
     │                                   │
     ▼                                   ▼
 library: 스캔·7키 판별·캐시       table: 동기화·캐시·해시 색인
     │                                   │
     └──────────► GUI 검색·선택 ◄────────┘
                       │ (채보 1개)
                       ▼
               convert: 변환 총괄
                       │
   ┌───────────────────┼─────────────────────────┐
   ▼                   ▼                         ▼
 bms: 파싱          chart: 시간 계산·          table: 레벨 조회
 (바이트→해시,       노트 추출                  (Version/Tags)
  인코딩→BmsChart)  (BmsChart→Chart)
                       │
          ┌────────────┴────────────┐
          ▼                         ▼
   osu: .osu 작성             audio: 디코딩→믹싱→mp3
          └────────────┬────────────┘
                       ▼
              osu: .osz 패키징 + 변환 리포트
```

---

## 3. core 모듈 패키지

기준 패키지: `io.github.kl35805.bms2mania`

| 패키지 | 책임 | 주요 클래스 |
|---|---|---|
| `bms` | BMS 파일 읽기: 원본 바이트로 해시 계산, 인코딩 판별, 헤더·채널 파싱 | `BmsFile`(바이트·해시·인코딩), `ChartHash`(MD5·SHA-256), `EncodingDetector`(UTF-8·Shift_JIS·EUC-KR), `TextEncoding`(지원 인코딩, 이름으로 찾기), `RandomResolver`(`#RANDOM` 분기), `BmsParser`, `BmsChart`(파일 내용 그대로), `ResourceFinder`(BMS에 적힌 파일 찾기: 대소문자 무시, 확장자 대체), `IdBase`(정의 번호 진법: 36진수, `#BASE 62`) |
| `chart` | BMS를 형식 중립적인 채보 모델로 해석 | `TimingEngine`(BPM·마디 길이·STOP → `Timing`), `Timing`(위치 → ms), `NoteExtractor`(레인·롱노트), `Note`, `Sound`(BGM·버린 스크래치처럼 노트가 아닌 소리), `Position`(마디 + 분수 위치), `Chart`(메타데이터·타이밍·노트·소리) |
| `osu` | osu 출력 | `OsuWriter`(.osu 텍스트), `TimingPoints`(빨간선·노트 시각), `OszWriter`(.osz 묶기), `OszNames`(파일 이름), `Hitsounds`(기본 타격음을 끄는 무음 샘플), `BackgroundImage`(배경 이미지 찾기·PNG 변환), `LaneSpacing`(같은 레인에서 너무 가까운 노트 정리) |
| `audio` | 키음을 합쳐 단일 음원 생성 | `Ffmpeg`(실행 파일·프로세스), `AudioDecoder`(디코딩 인터페이스), `FfmpegDecoder`(묶음 디코딩·채널 맞추기), `Pcm`(44.1kHz 16비트 스테레오), `SoundEvent`(소리가 시작하는 프레임), `KeysoundFinder`(`#WAV` 파일 찾기), `KeysoundLoader`(동시 디코딩·실패 모으기), `Mixer`(배치·choke·정규화), `WavWriter`(WAV 저장), `Mp3Encoder`(mp3 192kbps), `TempFolder`(ffmpeg와 주고받는 임시 폴더), `SongAudio`(채보 하나의 음원 만들기) |
| `table` | 난이도표 | `TableDownloader`(페이지 → meta → header → data), `HttpTableFetcher`(HTTP·리다이렉트), `TableParser`(JSON), `TableCache`, `TableSync`(실패 시 캐시), `OverjoyTable`(통합 오버조이), `TableIndex`(해시 → 레벨), `LevelFormatter`(`st12 · dy7`) |
| `library` | 폴더 스캔·검색 | `LibraryEntry`(목록의 채보 하나), `KeyModeDetector`(7키 판별), `LibraryScanner`(등록 폴더 스캔·재사용, 없는 폴더 처리 `MissingRoots`), `Library`·`LibraryFile`(스캔 결과), `LibraryCache`(JSON), `SearchService`(검색), `SearchQuery`(검색어 해석), `SearchItem`(결과 한 줄) |
| `convert` | 위 패키지를 순서대로 엮는 변환 총괄 | `ConversionService`(음원 포함 변환과 채보만 변환, 인코딩 직접 지정 가능, 결과가 변환 리포트 역할) |
| `config` | 설정 저장·로드 | `AppSettings`(BMS 폴더 목록, 출력 폴더, ffmpeg 경로), `SettingsStore`(JSON, 깨진 파일 보존) |
| `common` | 공통 인터페이스 | `ProgressListener`, `Warning` |

`common`은 아직 구현 전이라 클래스 이름이 계획(안)이다.

---

## 4. app 모듈 (JavaFX)

### 화면 배치

```
┌──────────────────────────────────────────────────────────┐
│ BMS 폴더 3개 [폴더 관리][다시 스캔]  [표 동기화] 마지막: 12-23 22:17 [설정]│
├──────────────────────────────────────────────────────────┤
│ 검색: [____________]                                       │
├───────────────────────────────┬──────────────────────────┤
│ 결과 목록 (TableView)          │ 선택한 채보 정보            │
│ 제목 | 아티스트 | 레벨 | 표 레벨 │ 제목/부제/BPM/노트 수       │
│ ...                           │ Version 미리보기: st12 · dy7│
│                               │ 인코딩: [자동 ▼]            │
│                               │ [ ] 채보만 변환             │
│                               │ ffmpeg 버전 또는 설치 안내   │
│                               │ [변환][출력 폴더 열기]       │
├───────────────────────────────┴──────────────────────────┤
│ 변환 리포트 / 로그                                          │
└──────────────────────────────────────────────────────────┘
+ 설정 창: 출력 폴더, ffmpeg 경로 (비우면 PATH)
+ 폴더 관리 창: BMS 폴더 추가·삭제 (여러 개)
```

설정, 폴더 관리, 스캔, 검색, 선택한 채보 정보, 인코딩 직접 선택, 변환(음원 포함 또는 채보만), 표 동기화가 동작한다.

### 클래스

| 클래스 | 책임 |
|---|---|
| `Launcher` | 실행 시작점. 인자가 있으면 `CommandLine`, 없으면 `MainApp` |
| `CommandLine` | 명령줄 변환(음원 포함, `--chart-only`, `--ffmpeg`, `--encoding`)·동기화·스캔·검색·키음 확인 |
| `ConsoleOutput` | 명령줄 출력 스트림. Windows 콘솔이면 코드 페이지를 UTF-8(65001)로 바꿨다가 끝날 때 되돌림(FFM으로 kernel32 호출). 파일·파이프 출력은 그대로 |
| `KeysoundCheck` | `--keysounds`: 키음 찾기·디코딩 진단 (못 찾은 파일, 시간, 메모리), `--wav`로 합친 음원 저장 |
| `MainApp` | 메인 창: 화면 배치, 백그라운드 작업, 검색, 인코딩 선택, ffmpeg 검사, 변환, 표 동기화, 로그, 설정 저장 |
| `SettingsLoader` | 시작할 때 설정 읽기. 깨진 파일 보존, 저장해도 되는지 판단 (JavaFX 없이 테스트) |
| `FolderDialog` | 폴더 관리 창 |
| `SettingsDialog` | 설정 창: 출력 폴더, ffmpeg 경로 |
| `FfmpegStatus` | 설정의 ffmpeg 경로 또는 PATH의 ffmpeg 검사, 화면에 보일 글자 (JavaFX 없이 테스트) |
| `AppFont` | 화면 글꼴 지정 |
| `LibraryLoader` | 시작할 때 저장된 스캔 결과·난이도표 읽기 (JavaFX 없이 테스트) |
| `LibraryLog` | 스캔 결과·난이도표 상태를 로그 줄로 (JavaFX 없이 테스트) |
| `ChartRow` | 목록 한 줄의 글자와 정렬 순서 (JavaFX 없이 테스트) |
| `ChartDetails` | 선택한 채보 정보 칸의 항목. 파일을 다시 읽어 변환과 같은 방법으로 만듦 (JavaFX 없이 테스트) |
| `ConversionLog` | 변환 리포트를 로그 줄로, 음원 줄은 명령줄 변환과 함께 씀 (JavaFX 없이 테스트) |
| `SyncTimes` | 표마다 마지막 동기화 시각, 시작할 때 자동 동기화 판단 (JavaFX 없이 테스트) |

### 동작 원칙
- 스캔·동기화·변환처럼 오래 걸리는 작업은 JavaFX `Task`로 백그라운드에서 실행한다.
- 진행 상황은 core의 콜백으로 전달받는다(스캔: `LibraryScanner.Progress`). core는 JavaFX에 의존하지 않는다.
- 백그라운드 작업 중에는 진행 막대와 상태를 보여 주고 [폴더 관리]·[다시 스캔]·[변환]·[표 동기화]를 막는다. 한 번에 하나만 돌려서, 표 레벨이 바뀌는 동안 스캔·변환이 섞이지 않게 한다. 검색용 목록 만들기(4만여 개)도 백그라운드에서 한다.
- 목록이 바뀌어도(검색어·스캔·표 동기화) 고른 채보가 결과에 있으면 다시 골라, 정보 칸을 새 내용으로 다시 읽는다.
- 검색은 입력이 0.25초 멈추면 한다. 글자마다 검색하지 않는다.
- GUI 스캔은 없는 등록 폴더를 건너뛰고 이전 결과를 유지한다(`MissingRoots.KEEP`). 명령줄은 실패한다(`FAIL`).
- 선택한 채보 정보도 백그라운드에서 읽지만 다른 버튼은 막지 않는다. 선택을 빠르게 바꾸면 마지막 선택의 결과만 보여 준다.
- 출력 폴더는 `java.awt.Desktop`으로 연다. JavaFX `showDocument`는 경로를 URI로 넘기므로, 유니코드 경로도 파일 경로 그대로 넘기려는 것이다.
- 처음 폴더를 훑을 때는 Windows 파일 캐시가 비어 있어 느릴 수 있다. 데스크탑 6만여 개 기준으로 바뀐 파일이 없어도 처음 35.7초, 이어서 3.8초였다.
- 폴더는 폴더 선택 창(`DirectoryChooser`)으로 고른다. 명령줄 인자와 달리 유니코드 경로를 그대로 받으므로 일본어 폴더도 깨지지 않는다.
- 설정 파일을 읽지 못했거나 깨진 원본을 보존하지 못했으면, 원본을 덮어쓰지 않도록 그 실행에서는 저장을 막고 알린다.
- 한국어 Windows에서 JavaFX가 시스템 글꼴(맑은 고딕)을 찾지 못해 영문이 세리프체로 나온다. 그래서 `AppFont`가 `Malgun Gothic`을 직접 지정한다.

---

## 5. 설계 원칙

1. **중간 모델(`Chart`)을 둔다.** BMS 파서와 osu 출력이 서로 직접 알지 않게 해서 단계별로 테스트할 수 있게 한다.
2. **해시는 디코딩 전에 계산한다.** 난이도표 매칭이 원본 파일 바이트 기준이다.
3. **ffmpeg는 인터페이스 뒤에 둔다.** 테스트에서 가짜 구현으로 바꿔 끼울 수 있게 해서, ffmpeg가 없는 환경에서도 테스트가 돌아가게 한다.
4. **경고는 예외 대신 리포트에 모은다.** 키음 하나가 없다고 변환 전체가 실패하지 않게 한다.
5. **core는 상태를 최소화한다.** 입력을 받아 결과를 돌려주는 서비스 형태로 만들고, 캐시와 설정만 파일로 저장한다.

---

## 6. 빌드 구성과 외부 라이브러리

### 빌드 구성

```
bms2mania/
├── .github/workflows/build.yml   CI (PR·푸시마다 Windows에서 gradlew build)
├── settings.gradle.kts           모듈 등록 (core, app)
├── gradle/
│   ├── libs.versions.toml        버전 카탈로그 (라이브러리·플러그인 버전)
│   └── wrapper/                  Gradle Wrapper
├── buildSrc/src/main/kotlin/
│   └── bms2mania.java-conventions.gradle.kts   공통 설정 (JDK 25 toolchain, UTF-8, JUnit, Javadoc 검사)
├── core/build.gradle.kts         java-library + 공통 설정, networkTest·ffmpegTest 작업
└── app/build.gradle.kts          application + JavaFX 플러그인 + 공통 설정, core 의존, 배포 zip 작업
```

- 공통 설정은 루트 `subprojects {}` 대신 **컨벤션 플러그인**(`buildSrc`)으로 공유한다. Gradle 권장 방식이다.
- 버전은 `gradle/libs.versions.toml`에서만 관리한다.
  - 버전 키가 다른 키의 접두어가 되지 않게 짓는다. 예: `javafx`와 `javafx-plugin`을 같이 쓰면 `libs.versions.javafx`가 값이 아닌 묶음이 된다.
- app의 실행 시작점은 `Application`을 상속하지 않는 `Launcher` 클래스다. IDE 실행이나 단일 jar 실행에서 JavaFX 런타임 오류를 피하기 위해서다.

### 외부 라이브러리

| 용도 | 라이브러리 | 버전 | 상태 |
|---|---|---|---|
| 빌드 | Gradle (Wrapper) | 9.9.1 | 적용 |
| GUI | JavaFX + `org.openjfx.javafxplugin` | 25.0.5.1 / 0.1.0 | 적용 |
| 테스트 | JUnit (BOM) | 6.1.3 | 적용 |
| JSON (난이도표, 캐시, 설정) | Jackson | 3.3.0 | 적용 |
| 인코딩 판별 | 없음 (JDK `Charset`) | – | 적용 |
| HTTP | JDK 내장 `HttpClient` | – | 적용 |
| 오디오 디코딩·인코딩 | ffmpeg (외부 프로그램, 동봉하지 않음) | 9.1에서 확인 | 적용 |
| 배포 | JDK `jlink` + `jpackage` (Gradle `Exec` 작업) | JDK 25 | 적용 |

- 인코딩 판별은 외부 라이브러리 없이 한다. BMS에 쓰이는 인코딩을 UTF-8, Shift_JIS, EUC-KR 셋으로 좁혀서, 엄격하게 디코딩해 보고 직접 고른다.
- 캐시(스캔 결과, 난이도표)와 설정은 **JSON 파일**로 저장한다. SQLite는 MVP 규모에 필요하지 않다.
- "예정" 항목의 버전은 의존성을 추가하는 시점에 확인한다.
- 배포 zip은 플러그인 없이 JDK 도구로 만든다. `jlinkRuntime` → `jpackageImage` → `jpackageZip` 순서다.
  - 런타임 모듈: `java.desktop`, `java.net.http`, `java.sql`, `jdk.charsets`, `javafx.controls`(와 그 의존 모듈).
  - JavaFX는 Maven jar를 그대로 jlink에 넣는다. 런타임 모듈이 되므로 `Unsupported JavaFX configuration` 경고가 없다. 네이티브 DLL은 처음 실행할 때 사용자 폴더의 캐시로 풀린다.
  - `jdk.charsets`는 Shift_JIS(`windows-31j`)·EUC-KR(`x-windows-949`)에 필요하다. 이름으로 찾는 문자셋이라 jdeps로 잡히지 않아 직접 넣는다. 빠지면 BMS를 읽자마자 실패한다.
  - 앱 jar(app, core, Jackson)는 앱 폴더에 두고, 실행 파일은 화면용 `bms2mania.exe`와 콘솔용 `bms2mania-cli.exe` 둘이다.

---

## 7. 구현 순서

불확실한 부분을 최대한 빨리 검증하는 순서로 구성했다.

| 순서 | 작업 | 확인하는 것 |
|---|---|---|
| 1 | Gradle 멀티모듈 설정 + 빈 JavaFX 창 | 빌드 환경 |
| 2 | `bms`: 파일 읽기·해시·인코딩·파싱 | 일본어·한국어 제목이 깨지지 않는지 |
| 3 | `chart`: 타이밍 엔진 | 손으로 계산한 ms와 일치하는지 |
| 4 | `chart`: 노트 추출 (레인, 롱노트) | |
| 5 | `osu`: .osu 작성 + .osz 패키징 (채보만) | **osu에서 플레이 가능한지, UTF-8이 정상인지** |
| 6 | `table`: 동기화·캐시·매칭 | 4개 표 URL의 실제 응답 |
| 7 | `library`: 스캔·7키 판별·검색 | |
| 8 | `app`: GUI 연결 | |
| 9 | `audio`: ffmpeg 연동·믹싱·mp3 | 무음 샘플로 기본 타격음이 꺼지는지 |
| 10 | 변환 리포트, 마무리, README | |

5번이 끝나면 음원 없이도 osu에서 채보를 직접 플레이해 볼 수 있다. 타이밍과 파일 형식이라는 가장 큰 위험을 일찍 확인하는 것이 목적이다.
