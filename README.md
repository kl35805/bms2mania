# bms2mania

7키 BMS 채보를 osu!mania 7K 비트맵(.osz)으로 변환하는 데스크톱 프로그램입니다.

> 🚧 개발 중입니다.

## 주요 기능 (1차 MVP 목표)

- BMS 폴더 스캔 및 7키 채보 검색
- 난이도표(Satellite, Stella, Dystopia, 제3기 Overjoy) 레벨을 비트맵 난이도 이름에 표기
- 키음을 하나의 음원(mp3)으로 합성해 .osz로 변환

## 문서

- [파일 형식 정리](docs/format.md)
- [요구사항](docs/requirements.md)
- [아키텍처](docs/architecture.md)
- [개발 규칙](docs/conventions.md)

## 요구 환경

- JDK 25
- ffmpeg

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

### 명령줄 변환 (채보만)

음원 없이 `.osu`만 담은 `.osz`를 만듭니다. 개발 중 osu!에서 채보를 확인하는 용도입니다.

```bash
# Windows
gradlew :app:installDist
app\build\install\app\bin\app.bat <BMS 파일> <출력 폴더>

# macOS / Linux
./gradlew :app:installDist
./app/build/install/app/bin/app <BMS 파일> <출력 폴더>
```

Windows에서 `gradlew :app:run --args=...`로 실행하면 출력이 Gradle을 거치면서 한글이 깨집니다. 명령줄 변환은 위처럼 `installDist`로 만든 스크립트로 실행하세요.

## 라이선스

추후 결정
