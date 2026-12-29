# bms2mania

7키 BMS 채보를 osu!mania 7K 비트맵(.osz)으로 변환하는 데스크톱 프로그램입니다.

> 🚧 개발 중입니다.

## 주요 기능 (1차 MVP 목표)

- BMS 폴더 스캔 및 7키 채보 검색
- 난이도표(Satellite, Stella, Dystopia, Delayjoy, Overjoy 통합) 레벨을 비트맵 난이도 이름에 표기
- 키음을 하나의 음원(mp3)으로 합성해 .osz로 변환

## 문서

- [파일 형식 정리](docs/format.md)
- [요구사항](docs/requirements.md)
- [아키텍처](docs/architecture.md)
- [개발 규칙](docs/conventions.md)

## 요구 환경

- 사용: Windows 64비트 (Windows 11에서 확인), ffmpeg (음원까지 넣어 변환할 때)
- 빌드: JDK 25

## 설치 (Windows)

배포 zip(`bms2mania-0.1.0-windows.zip`)을 원하는 곳에 풉니다. Java는 따로 설치하지 않아도 됩니다. 배포 zip은 GitHub Releases에 올릴 예정이며, 직접 만들려면 아래 [배포 zip 만들기](#배포-zip-만들기)를 봅니다.

ffmpeg는 함께 들어 있지 않으므로 따로 설치합니다. `winget install Gyan.FFmpeg` 또는 `choco install ffmpeg`로 설치할 수 있습니다. PATH에 없는 곳에 두었다면 화면의 [설정]에서 `ffmpeg.exe`를 고릅니다.

- `bms2mania.exe`: 화면을 엽니다.
- `bms2mania-cli.exe`: 명령줄로 씁니다. 사용법은 아래 [명령줄 변환](#명령줄-변환)과 같고, `app\build\install\app\bin\app.bat` 대신 `bms2mania-cli.exe`를 씁니다.
- 설정과 캐시는 `~/.bms2mania`에 저장되므로 새 버전의 폴더로 바꿔도 그대로 남습니다.

## 빌드 및 실행

Gradle Wrapper를 사용하므로 Gradle을 따로 설치할 필요가 없습니다. JDK 25만 있으면 됩니다.

```bash
# Windows
gradlew build        # 빌드 + 테스트
gradlew :app:run     # 프로그램 실행

# macOS / Linux
./gradlew build
./gradlew :app:run
```

### 배포 zip 만들기

```bash
gradlew :app:jpackageZip
```

- `app\build\distributions\bms2mania-0.1.0-windows.zip`이 생깁니다(약 45MB, 풀면 약 63MB).
- jlink로 줄인 Java 런타임과 JavaFX가 함께 들어가서, 받는 사람은 Java를 설치하지 않아도 됩니다. ffmpeg는 넣지 않습니다.
- 빌드한 OS용으로만 만들어집니다. Windows용은 Windows에서 만듭니다.

### 명령줄 변환

키음을 모두 합친 음원(mp3)까지 넣은 `.osz`를 만듭니다. ffmpeg가 필요합니다.

```bash
# Windows
gradlew :app:installDist
app\build\install\app\bin\app.bat <BMS 파일> <출력 폴더>          # 변환
app\build\install\app\bin\app.bat --sync <BMS 파일> <출력 폴더>   # 난이도표를 새로 받은 뒤 변환
app\build\install\app\bin\app.bat --sync                          # 난이도표만 새로 받기
app\build\install\app\bin\app.bat --chart-only <BMS 파일> <출력 폴더>  # 음원 없이 채보만

# macOS / Linux
./gradlew :app:installDist
./app/build/install/app/bin/app <BMS 파일> <출력 폴더>
./app/build/install/app/bin/app --sync <BMS 파일> <출력 폴더>
./app/build/install/app/bin/app --sync
```

제목이 깨져 나오면 인코딩을 직접 지정합니다. 이름은 `UTF-8`, `Shift_JIS`, `EUC-KR` 중 하나이고, 대소문자와 `-`·`_`는 가리지 않습니다.

```bash
app\build\install\app\bin\app.bat --encoding shift_jis <BMS 파일> <출력 폴더>
```

- 난이도 이름(Version)에는 난이도표 레벨을 적습니다. 예: `st12 · dy7`, `dl DELAYMASTER`. 어느 표에도 없으면 `Unlisted`입니다.
- 난이도표는 `~/.bms2mania/tables`에 저장해 두고 씁니다. 저장된 표가 없을 때만 새로 받습니다.
- `--sync`만 쓰면 표를 받기만 하고, 하나라도 받지 못하면 실패(종료 코드 1)로 끝납니다.
- ffmpeg는 PATH에 있는 것을 씁니다. 다른 ffmpeg를 쓰려면 `--ffmpeg <ffmpeg.exe 경로>`를 붙입니다. ffmpeg를 찾지 못하면 변환하지 않고 안내를 보여 줍니다.
- `.osz`에는 osu! 기본 타격음을 끄는 무음 샘플이 들어 있습니다. osu! 설정의 "Ignore beatmap hitsounds"를 켜면 스킨 타격음이 납니다.
- 폴더 이름에 한국어 Windows에서 쓸 수 없는 글자(예: 일본어 한자 일부)가 있으면 명령줄 경로가 `?`로 깨질 수 있습니다. 그 폴더로 `cd`한 뒤 파일 이름만 주면 됩니다.

### 명령줄 스캔

BMS 폴더를 스캔해 채보 목록을 캐시에 저장합니다. 폴더를 여러 개 등록할 수 있습니다.

```bash
# Windows
app\build\install\app\bin\app.bat --scan <폴더> [<폴더>...]

# macOS / Linux
./app/build/install/app/bin/app --scan <폴더> [<폴더>...]
```

- 확장자가 `.bms`, `.bme`, `.bml`인 파일을 하위 폴더까지 찾고, 7키 채보 수를 함께 보여 줍니다.
- 스캔 결과는 `~/.bms2mania/library.json`에 저장합니다. 다시 스캔하면 크기·수정 시각이 같은 파일은 다시 읽지 않습니다.
- 이번에 준 폴더만 등록 폴더로 남고, 빠진 폴더의 채보는 캐시에서 지웁니다.
- 없는 폴더를 주면 스캔하지 않고 실패(종료 코드 1)로 끝납니다.
- Windows 명령줄에서는 시스템 코드 페이지에 없는 글자(예: 일본어 한자)가 `?`로 깨집니다. 이런 폴더는 그 위의 폴더를 지정하세요.

### 명령줄 검색

스캔한 7키 채보를 제목·아티스트·난이도표 레벨로 찾습니다. 먼저 `--scan`으로 스캔해야 합니다.

```bash
# Windows
app\build\install\app\bin\app.bat --search <검색어...>

# macOS / Linux
./app/build/install/app/bin/app --search <검색어...>
```

- 단어를 여러 개 쓰면 모두 맞는 채보만 찾습니다. 예: `--search big love st3`
- 표 레벨(`st12`)과 표 기호(`st`)는 정확히 같을 때만 맞습니다. `unlisted`는 어느 표에도 없는 채보입니다.
- `dl BEGINNER`처럼 띄어 쓴 레벨은 `dl beginner`, `dlbeginner` 둘 다로 찾을 수 있습니다.
- 대소문자와 전각·반각은 가리지 않습니다.
- 결과는 앞 20개만 보여 줍니다.

### 명령줄 키음 확인

BMS 파일 하나의 키음을 찾아 디코딩해 봅니다. 변환은 하지 않습니다. ffmpeg가 필요합니다.

```bash
# Windows
app\build\install\app\bin\app.bat --keysounds <BMS 파일>
app\build\install\app\bin\app.bat --keysounds --ffmpeg <ffmpeg.exe 경로> <BMS 파일>
app\build\install\app\bin\app.bat --keysounds --wav <저장할 WAV 파일> <BMS 파일>

# macOS / Linux
./app/build/install/app/bin/app --keysounds <BMS 파일>
```

- 못 찾은 키음 파일, 디코딩하지 못한 파일, 걸린 시간, 메모리를 보여 줍니다.
- `--wav`를 주면 키음을 모두 합친 음원을 WAV로 저장합니다. 소리가 넘쳐 곡 전체를 줄였다면 줄인 정도(dB)도 보여 줍니다.
- `--ffmpeg`가 없으면 PATH에 있는 ffmpeg를 씁니다. 제목처럼 키음 파일 이름이 깨지면 `--encoding`도 쓸 수 있습니다.

### 화면 (GUI)

인자 없이 실행하면 화면이 뜹니다. BMS 폴더 등록, 스캔, 검색, 변환(음원 포함 또는 채보만), 난이도표 동기화가 동작합니다.

```bash
# Windows
app\build\install\app\bin\app.bat

# macOS / Linux
./app/build/install/app/bin/app
```

- BMS 폴더는 [폴더 관리]에서 여러 개 등록합니다. 폴더 선택 창으로 고르므로 일본어 폴더도 그대로 등록됩니다.
- 설정은 `~/.bms2mania/settings.json`에 저장합니다. 파일이 깨졌으면 `settings.broken.json`으로 옮겨 두고 기본값으로 시작합니다.
- 시작할 때는 저장된 스캔 결과를 보여 줍니다. 폴더를 바꾸면 바로 스캔하고, [다시 스캔]으로 언제든 다시 스캔할 수 있습니다. 바뀐 파일만 다시 읽습니다.
- 등록한 폴더가 없으면(외장 드라이브를 뺀 경우 등) 건너뛰고, 그 폴더의 채보는 목록에 그대로 둡니다.
- 검색 규칙은 명령줄 검색과 같습니다. 열 머리글을 누르면 정렬합니다. 표 레벨 열은 표 순서(sl → st → dy → dl → oj)와 레벨 순서(`dl BEGINNER` → `dl-2` → … → `dl12` → `dl DELAYMASTER`)로 정렬합니다. `dl`처럼 검색어에 표가 있으면 그 표의 레벨부터 비교합니다.
- 스캔 결과는 명령줄과 같은 `~/.bms2mania/library.json`을 씁니다.
- 목록에서 채보를 고르면 오른쪽에 정보(Version, BPM, 노트 수, 인코딩 등)가 보이고, [변환]으로 음원까지 넣어 변환합니다. 결과는 명령줄 변환과 같습니다.
- 음원 없이 변환하려면 [채보만 변환]을 켭니다. 이 선택은 저장하지 않습니다.
- ffmpeg는 [설정]에서 `ffmpeg.exe`를 고릅니다. 비워 두면 PATH의 ffmpeg를 씁니다. 오른쪽 칸에 쓰는 ffmpeg의 버전이 보입니다.
- ffmpeg를 실행할 수 없으면 오른쪽 칸에 이유와 안내가 빨간 글씨로 나오고, [채보만 변환]을 켜야 [변환]을 누를 수 있습니다.
- 출력 폴더를 정하지 않았으면 변환할 때 고르게 하고 설정에 저장합니다. [출력 폴더 열기]로 탐색기에서 엽니다.
- 제목이 깨져 보이면 정보 칸의 [인코딩]을 바꿉니다. 정보 칸 제목이 바로 바뀌고 변환에도 반영됩니다. 다른 채보를 고르면 [자동]으로 돌아갑니다.
- 변환 리포트(Version, 인코딩, 버린 스크래치, `#RANDOM` 선택, 경고, 음원, 걸린 시간)는 아래 로그 칸에 남습니다.
- 난이도표는 [표 동기화]로 언제든 새로 받습니다. 시작할 때는 마지막으로 받은 지 하루가 넘었을 때만 자동으로 받습니다. 위 줄의 "마지막"은 네 표 중 가장 오래된 시각이고, 마우스를 올리면 표마다 시각이 보입니다.
- `gradlew :app:run`이나 `installDist`로 실행하면 터미널에 `Unsupported JavaFX configuration` 경고가 나오지만 동작에는 영향이 없습니다. 배포 zip에서는 나오지 않습니다.

Windows에서 `gradlew :app:run --args=...`로 실행하면 출력이 Gradle을 거치면서 한글이 깨집니다. 명령줄 실행은 위처럼 `installDist`로 만든 스크립트로 실행하세요.

## 라이선스

[MIT](LICENSE)

`core/src/main/resources/io/github/kl35805/bms2mania/table/overjoy.json`은 오버조이 난이도표 세 버전(구 오버조이, 오버조이, 제3기 오버조이)의 해시·레벨·제목·아티스트를 합친 데이터입니다. 이 파일은 MIT 라이선스 대상이 아니며, 데이터의 권리는 각 난이도표 제작자에게 있습니다. 출처는 `scripts/merge_overjoy.py`에 적었습니다.
