# bms2mania

[![Build](https://github.com/kl35805/bms2mania/actions/workflows/build.yml/badge.svg?branch=develop)](https://github.com/kl35805/bms2mania/actions/workflows/build.yml)

한국어 | [English](README.en.md)

7키 BMS 채보를 osu!mania 7K 비트맵(`.osz`)으로 변환하는 Windows 프로그램입니다. 키음을 하나의 음원으로 합치고, 난이도표 레벨을 난이도 이름에 적어 줍니다.

![bms2mania 화면](docs/images/gui.png)

## 주요 기능

- 여러 BMS 폴더를 스캔하고, 7키 채보를 제목·아티스트·난이도표 레벨로 찾습니다.
- 난이도표(Satellite, Stella, Dystopia, Delayjoy, Overjoy) 레벨을 난이도 이름에 적습니다. 예: `st12 · dy7`
- 키음을 모두 합친 mp3를 넣어 `.osz`를 만듭니다. BPM 변화, STOP, 롱노트를 반영합니다.
- osu! 기본 타격음을 끄는 무음 샘플을 함께 넣습니다. 키를 눌러도 곡만 들립니다.
- 제목 인코딩(UTF-8, Shift_JIS, EUC-KR)을 자동으로 판별하고, 틀리면 직접 고를 수 있습니다.
- 화면과 명령줄 모두 쓸 수 있습니다.

## 설치 (Windows)

1. [Releases](https://github.com/kl35805/bms2mania/releases)에서 `bms2mania-<버전>-windows.zip`을 받아 원하는 곳에 풉니다. Java는 따로 설치하지 않아도 됩니다.
2. ffmpeg를 설치합니다. 음원까지 넣어 변환할 때 필요하고, 함께 들어 있지 않습니다. `winget install Gyan.FFmpeg` 또는 `choco install ffmpeg`로 설치할 수 있습니다.
3. `bms2mania.exe`를 실행합니다.

- ffmpeg를 PATH에 없는 곳에 두었다면 화면의 [설정]에서 `ffmpeg.exe`를 고릅니다.
- 설정과 캐시는 `~/.bms2mania`에 저장되므로 새 버전의 폴더로 바꿔도 그대로 남습니다.
- 확인한 환경: Windows 11 64비트, osu! stable

## 사용법 (화면)

1. [폴더 관리]에서 BMS 폴더를 등록합니다. 여러 개를 등록할 수 있고, 등록하면 바로 스캔합니다.
2. 검색칸에 제목, 아티스트, 표 레벨을 적습니다. 예: `big love st3`
3. 목록에서 채보를 고르고 [변환]을 누릅니다. 처음에는 `.osz`를 저장할 출력 폴더를 고릅니다.
4. 만들어진 `.osz`를 더블클릭하거나 osu! 창에 끌어다 놓으면 osu!에 들어갑니다.

- 목록에서 채보를 고르면 오른쪽에 정보(Version, BPM, 노트 수, 인코딩 등)가 보입니다. 제목이 깨져 보이면 [인코딩]을 바꿉니다. 변환에도 반영되고, 다른 채보를 고르면 [자동]으로 돌아갑니다.
- 음원 없이 변환하려면 [채보만 변환]을 켭니다. 이 선택은 저장하지 않습니다.
- 오른쪽 칸에 쓰는 ffmpeg의 버전이 보입니다. ffmpeg를 실행할 수 없으면 이유와 안내가 빨간 글씨로 나오고, [채보만 변환]을 켜야 [변환]을 누를 수 있습니다.
- 변환 리포트(Version, 인코딩, 버린 스크래치, `#RANDOM` 선택, 경고, 음원, 걸린 시간)는 아래 로그 칸에 남습니다.
- 열 머리글을 누르면 정렬합니다. 표 레벨 열은 표 순서(sl → st → dy → dl → oj)와 레벨 순서(`dl BEGINNER` → `dl-2` → … → `dl12` → `dl DELAYMASTER`)로 정렬하고, `dl`처럼 검색어에 표가 있으면 그 표의 레벨부터 비교합니다.
- 시작할 때는 저장된 스캔 결과를 보여 줍니다. [다시 스캔]은 바뀐 파일만 다시 읽습니다. 등록한 폴더가 없으면(외장 드라이브를 뺀 경우 등) 건너뛰고, 그 폴더의 채보는 목록에 그대로 둡니다.
- 난이도표는 [표 동기화]로 언제든 새로 받습니다. 시작할 때는 마지막으로 받은 지 하루가 넘었을 때만 자동으로 받습니다. 위 줄의 "마지막"은 네 표 중 가장 오래된 시각이고, 마우스를 올리면 표마다 시각이 보입니다.
- 설정 파일(`~/.bms2mania/settings.json`)이 깨졌으면 `settings.broken.json`으로 옮겨 두고 기본값으로 시작합니다.

### 검색 규칙

- 단어를 여러 개 쓰면 모두 맞는 채보만 찾습니다.
- 표 레벨(`st12`)과 표 기호(`st`)는 정확히 같을 때만 맞습니다. `st1`은 `st12`에 맞지 않습니다. `unlisted`는 어느 표에도 없는 채보입니다.
- `dl BEGINNER`처럼 띄어 쓴 레벨은 `dl beginner`, `dlbeginner` 둘 다로 찾을 수 있습니다.
- 그 밖의 단어는 제목이나 아티스트에 들어 있으면 맞습니다. 대소문자와 전각·반각은 가리지 않습니다.

## 사용법 (명령줄)

압축을 푼 폴더의 `bms2mania-cli.exe`를 씁니다. 인자 없이 실행하면 화면이 뜹니다.

### 변환

```bat
:: 음원까지 넣어 변환
bms2mania-cli.exe <BMS 파일> <출력 폴더>
:: 음원 없이 채보만
bms2mania-cli.exe --chart-only <BMS 파일> <출력 폴더>
:: 난이도표를 새로 받은 뒤 변환 / 난이도표만 새로 받기
bms2mania-cli.exe --sync <BMS 파일> <출력 폴더>
bms2mania-cli.exe --sync
:: ffmpeg나 인코딩을 직접 지정
bms2mania-cli.exe --ffmpeg <ffmpeg.exe 경로> <BMS 파일> <출력 폴더>
bms2mania-cli.exe --encoding shift_jis <BMS 파일> <출력 폴더>
```

- ffmpeg는 PATH에 있는 것을 쓰고, `--ffmpeg`로 바꿀 수 있습니다. ffmpeg를 찾지 못하면 변환하지 않고 안내를 보여 줍니다.
- `--encoding`은 `UTF-8`, `Shift_JIS`, `EUC-KR` 중 하나이고, 대소문자와 `-`·`_`는 가리지 않습니다.
- 난이도표는 `~/.bms2mania/tables`에 저장해 두고 씁니다. 저장된 표가 없을 때만 새로 받습니다. `--sync`만 쓰면 표를 받기만 하고, 하나라도 받지 못하면 실패(종료 코드 1)로 끝납니다.
- 한국어 Windows 명령줄에서는 시스템 코드 페이지에 없는 글자(예: 일본어 한자 일부)가 `?`로 깨집니다. 그런 폴더는 `cd /d`로 들어간 뒤 파일 이름만 줍니다.

```bat
cd /d "C:\BMS\[DJ Raisei vs. Setca. feat. 咲良ゆの] 花嵐、空に溶けて"
C:\bms2mania\bms2mania-cli.exe 7key_Farewell.bms C:\bms2mania-out
```

### 스캔과 검색

```bat
bms2mania-cli.exe --scan <폴더> [<폴더>...]
bms2mania-cli.exe --search <검색어...>
```

- 스캔은 `.bms`, `.bme`, `.bml` 파일을 하위 폴더까지 찾고, 결과를 `~/.bms2mania/library.json`에 저장합니다. 화면과 같은 파일을 씁니다.
- 이번에 준 폴더만 등록 폴더로 남고, 빠진 폴더의 채보는 캐시에서 지웁니다. 없는 폴더를 주면 실패(종료 코드 1)로 끝납니다.
- 이름이 `?`로 깨지는 폴더는 그 위의 폴더를 지정합니다. 그 아래는 정상으로 스캔됩니다.
- 검색 규칙은 화면과 같고, 결과는 앞 20개만 보여 줍니다.

### 키음 확인

```bat
bms2mania-cli.exe --keysounds <BMS 파일>
bms2mania-cli.exe --keysounds --wav <저장할 WAV 파일> <BMS 파일>
```

- 변환하지 않고 키음만 찾아 디코딩해 봅니다. 못 찾은 키음 파일, 디코딩하지 못한 파일, 걸린 시간, 메모리를 보여 줍니다.
- `--wav`를 주면 키음을 모두 합친 음원을 WAV로 저장합니다. `--ffmpeg`, `--encoding`도 쓸 수 있습니다.

## 변환 결과

- **난이도 이름(Version)**: 난이도표 레벨입니다. 예: `st12`, `st12 · dy7`, `dl DELAYMASTER`. 어느 표에도 없으면 `Unlisted`입니다. Tags에도 레벨을 넣어 osu!에서 `st12`로 찾을 수 있습니다.
- **파일 이름**: `Artist - Title [Version].osz`입니다. `Unlisted`면 끝에 원본 파일 MD5 앞 8자리를 붙입니다. 같은 채보를 다시 변환하면 같은 이름의 파일을 덮어씁니다.
- **채보**: 7개 키를 레인 7개로 옮깁니다. 스크래치, 숨김 노트, 지뢰, BGA는 버리고, 버린 스크래치 수를 리포트에 적습니다. 같은 레인에서 2ms보다 가까운 노트는 osu!에서 칠 수 없어 최대 16ms까지 밀고, 더 밀어야 하면 버립니다. `#RANDOM`은 항상 1번 분기를 고릅니다. `#BASE 62` 채보는 정의 번호를 62진수(대소문자 구분)로 읽습니다.
- **음원**: 변환하는 BMS 파일의 키음을 모두 합쳐 mp3(192kbps)로 만듭니다. 버린 스크래치의 소리도 들어갑니다. 소리가 넘치면 곡 전체를 같은 비율로 줄입니다.
- **타격음**: 무음 샘플이 들어 있어 키를 눌러도 소리가 나지 않습니다. osu! 설정의 "Ignore beatmap hitsounds"를 켜면 스킨 타격음이 납니다.
- **배경**: `#STAGEFILE` 이미지를 넣고, 없으면 `#BACKBMP` 이미지를 넣습니다. PNG·JPG는 그대로 넣고, BMP는 osu!가 읽지 못해 PNG로 바꿉니다. 채보만 변환해도 들어갑니다. 곡 선택 목록의 작은 그림(썸네일)은 osu! 서버에서 받아 오는 것이라 변환한 곡에는 나오지 않습니다.
- osu! stable을 기준으로 만들었습니다. 난이도 값은 OD 8, HP 7로 고정입니다.

## 개발

JDK 25가 필요합니다. Gradle Wrapper를 쓰므로 Gradle은 따로 설치하지 않아도 됩니다.

PR과 `develop`·`main` 푸시마다 GitHub Actions가 Windows에서 `gradlew build`를 실행합니다.

```bash
gradlew build             # 빌드 + 테스트 + Javadoc 검사
gradlew :app:run          # 화면 실행
gradlew ffmpegTest        # 실제 ffmpeg가 필요한 테스트 (-Pffmpeg=<경로>로 ffmpeg 지정)
gradlew networkTest       # 실제 난이도표 사이트에 접속하는 테스트
gradlew :app:installDist  # 명령줄 실행 스크립트 (app\build\install\app\bin\app.bat)
gradlew :app:jpackageZip  # 배포 zip (app\build\distributions\)
```

- 배포 zip에는 jlink로 줄인 Java 런타임과 JavaFX가 함께 들어갑니다(약 45MB, 풀면 약 63MB). ffmpeg는 넣지 않습니다. 빌드한 OS용으로만 만들어지므로 Windows용은 Windows에서 만듭니다.
- `gradlew :app:run`이나 `installDist`로 실행하면 터미널에 `Unsupported JavaFX configuration` 경고가 나오지만 동작에는 영향이 없습니다. 배포 zip에서는 나오지 않습니다.
- Windows에서 `gradlew :app:run --args=...`로 실행하면 출력이 Gradle을 거치면서 한글이 깨집니다. 명령줄 기능은 `installDist`의 스크립트나 배포 zip의 `bms2mania-cli.exe`로 실행합니다.

문서

- [파일 형식 정리](docs/format.md)
- [요구사항](docs/requirements.md)
- [아키텍처](docs/architecture.md)
- [개발 규칙](docs/conventions.md)
- [로드맵](docs/roadmap.md)

## 라이선스

[MIT](LICENSE)

`core/src/main/resources/io/github/kl35805/bms2mania/table/overjoy.json`은 오버조이 난이도표 세 버전(구 오버조이, 오버조이, 제3기 오버조이)의 해시·레벨·제목·아티스트를 합친 데이터입니다. 이 파일은 MIT 라이선스 대상이 아니며, 데이터의 권리는 각 난이도표 제작자에게 있습니다. 출처는 `scripts/merge_overjoy.py`에 적었습니다.
