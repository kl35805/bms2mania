# bms2mania

[![Build](https://github.com/kl35805/bms2mania/actions/workflows/build.yml/badge.svg?branch=develop)](https://github.com/kl35805/bms2mania/actions/workflows/build.yml)

[한국어](README.md) | English

A Windows program that converts 7-key BMS charts into osu!mania 7K beatmaps (`.osz`). It mixes all keysounds into a single audio track and writes difficulty table levels into the difficulty name.

![bms2mania window](docs/images/gui.png)

## Features

- Scans multiple BMS folders and finds 7-key charts by title, artist, or difficulty table level.
- Writes difficulty table levels (Satellite, Stella, Dystopia, Delayjoy, Overjoy) into the difficulty name, e.g. `st12 · dy7`.
- Builds an `.osz` with an mp3 of all keysounds mixed together. BPM changes, STOPs, and long notes are kept.
- Includes silent samples that turn off osu!'s default hitsounds, so you hear only the song when you press keys.
- Detects the text encoding (UTF-8, Shift_JIS, EUC-KR) and lets you choose it when detection is wrong.
- Works from both a window and the command line.

The program's screens and messages are in Korean.

## Installation (Windows)

1. Download `bms2mania-<version>-windows.zip` from [Releases](https://github.com/kl35805/bms2mania/releases) and extract it anywhere. You don't need to install Java.
2. Install ffmpeg. It is needed to include audio and is not bundled. You can install it with `winget install Gyan.FFmpeg` or `choco install ffmpeg`.
3. Run `bms2mania.exe`.

- If ffmpeg is not on your PATH, choose `ffmpeg.exe` in [설정] (Settings).
- Settings and caches are stored in `~/.bms2mania`, so they stay when you switch to a new version's folder.
- Tested on: Windows 11 64-bit, osu! stable

## Usage (window)

1. Add your BMS folders in [폴더 관리] (Manage folders). You can add several, and each is scanned right away.
2. Type a title, artist, or table level in the search box, e.g. `big love st3`.
3. Select a chart and click [변환] (Convert). The first time, choose an output folder for `.osz` files.
4. Double-click the `.osz` or drag it onto the osu! window to import it.

- The right panel shows the selected chart's details (Version, BPM, note count, encoding, and more). If the title looks garbled, change [인코딩] (Encoding). The choice is used for conversion and resets to [자동] (Auto) when you select another chart.
- To convert without audio, check [채보만 변환] (Chart only). This choice is not saved.
- The right panel shows the ffmpeg version in use. If ffmpeg cannot run, the reason and a hint appear in red, and [변환] works only with [채보만 변환] checked.
- The conversion report (Version, encoding, dropped scratch notes, `#RANDOM` choices, warnings, audio, elapsed time) is written to the log at the bottom.
- Click a column header to sort. The table level column sorts by table order (sl → st → dy → dl → oj) and level order (`dl BEGINNER` → `dl-2` → … → `dl12` → `dl DELAYMASTER`). If the search contains a table, such as `dl`, that table's level is compared first.
- On startup, the saved scan result is shown. [다시 스캔] (Rescan) reads only changed files. Missing folders (for example, an unplugged external drive) are skipped, and their charts stay in the list.
- [표 동기화] (Sync tables) downloads the tables at any time. On startup, they are downloaded only if the last download is more than a day old. "마지막" (Last) at the top is the oldest of the four tables; hover over it to see each table's time.
- If the settings file (`~/.bms2mania/settings.json`) is broken, it is moved to `settings.broken.json` and the program starts with defaults.

### Search rules

- With several words, only charts that match all of them are shown.
- Table levels (`st12`) and table symbols (`st`) must match exactly. `st1` does not match `st12`. `unlisted` means charts in no table.
- Spaced levels such as `dl BEGINNER` can be found with both `dl beginner` and `dlbeginner`.
- Other words match if the title or artist contains them. Case and full-width/half-width characters are ignored.

## Usage (command line)

Use `bms2mania-cli.exe` in the extracted folder. With no arguments, it opens the window.

### Converting

```bat
:: Convert with audio
bms2mania-cli.exe <BMS file> <output folder>
:: Chart only, without audio
bms2mania-cli.exe --chart-only <BMS file> <output folder>
:: Download the tables first, then convert / only download the tables
bms2mania-cli.exe --sync <BMS file> <output folder>
bms2mania-cli.exe --sync
:: Choose ffmpeg or the encoding yourself
bms2mania-cli.exe --ffmpeg <path to ffmpeg.exe> <BMS file> <output folder>
bms2mania-cli.exe --encoding shift_jis <BMS file> <output folder>
```

- ffmpeg is taken from PATH; use `--ffmpeg` to choose another one. If ffmpeg cannot be found, nothing is converted and a hint is shown.
- `--encoding` is one of `UTF-8`, `Shift_JIS`, `EUC-KR`. Case, `-`, and `_` are ignored.
- Tables are stored in `~/.bms2mania/tables` and downloaded only when none are stored. `--sync` alone only downloads the tables and fails (exit code 1) if any table cannot be downloaded.
- On the Windows command line, characters outside the system code page (for example, some Japanese kanji on Korean Windows) turn into `?`. For such folders, `cd /d` into the folder and pass only the file name.

```bat
cd /d "C:\BMS\[DJ Raisei vs. Setca. feat. 咲良ゆの] 花嵐、空に溶けて"
C:\bms2mania\bms2mania-cli.exe 7key_Farewell.bms C:\bms2mania-out
```

### Scanning and searching

```bat
bms2mania-cli.exe --scan <folder> [<folder>...]
bms2mania-cli.exe --search <words...>
```

- Scanning finds `.bms`, `.bme`, and `.bml` files in subfolders and saves the result to `~/.bms2mania/library.json`, the same file the window uses.
- Only the folders given this time stay registered; charts in other folders are removed from the cache. A missing folder makes the scan fail (exit code 1).
- If a folder name turns into `?`, give its parent folder instead. Everything below it is scanned normally.
- Search rules are the same as in the window. Only the first 20 results are shown.

### Checking keysounds

```bat
bms2mania-cli.exe --keysounds <BMS file>
bms2mania-cli.exe --keysounds --wav <WAV file to save> <BMS file>
```

- Finds and decodes the keysounds without converting. Shows missing keysound files, files that could not be decoded, elapsed time, and memory.
- With `--wav`, all keysounds are mixed and saved as a WAV file. `--ffmpeg` and `--encoding` also work.

## Conversion result

- **Difficulty name (Version)**: the table levels, e.g. `st12`, `st12 · dy7`, `dl DELAYMASTER`. Charts in no table get `Unlisted`. The levels are also written to Tags, so you can search `st12` in osu!.
- **File name**: `Artist - Title [Version].osz`. For `Unlisted`, the first 8 characters of the original file's MD5 are added. Converting the same chart again overwrites the file with the same name.
- **Chart**: the 7 keys become 7 lanes. Scratch, hidden notes, mines, and BGA are dropped, and the number of dropped scratch notes is reported. Notes closer than 2 ms in the same lane can't be hit in osu!, so they are moved up to 16 ms later, or dropped if that is not enough. `#RANDOM` always takes branch 1. In `#BASE 62` charts, definition IDs are read as base 62 (case-sensitive).
- **Audio**: all keysounds of the converted BMS file are mixed into an mp3 (192 kbps). Sounds of dropped scratch notes are included. If the mix is too loud, the whole song is turned down by the same amount.
- **Hitsounds**: silent samples are included, so pressing keys makes no sound. With "Ignore beatmap hitsounds" on in osu!, your skin's hitsounds play.
- **Background**: the `#STAGEFILE` image is included, or the `#BACKBMP` image if there is none. PNG and JPG are kept as they are. BMP is converted to PNG because osu! cannot read it. Chart-only conversion includes it too. The small thumbnail in the song select list is downloaded from the osu! server, so converted maps don't have one.
- Made for osu! stable. Difficulty values are fixed at OD 8 and HP 7.

## Development

Requires JDK 25. The Gradle Wrapper is used, so you don't need to install Gradle.

GitHub Actions runs `gradlew build` on Windows for every PR and every push to `develop` and `main`.

```bash
gradlew build             # build + tests + Javadoc check
gradlew :app:run          # run the window
gradlew ffmpegTest        # tests that need a real ffmpeg (-Pffmpeg=<path> to choose ffmpeg)
gradlew networkTest       # tests that connect to the real difficulty table sites
gradlew :app:installDist  # command-line scripts (app\build\install\app\bin\app.bat)
gradlew :app:jpackageZip  # distribution zip (app\build\distributions\)
```

- The distribution zip includes a Java runtime trimmed with jlink and JavaFX (about 45 MB, about 63 MB extracted). ffmpeg is not included. It is built only for the OS you build on, so build the Windows zip on Windows.
- Running with `gradlew :app:run` or `installDist` prints an `Unsupported JavaFX configuration` warning in the terminal. It does not affect anything, and the distribution zip does not print it.
- On Windows, `gradlew :app:run --args=...` garbles Korean output because it goes through Gradle. Run command-line features with the `installDist` scripts or `bms2mania-cli.exe` from the distribution zip.

Documents (in Korean)

- [File formats](docs/format.md)
- [Requirements](docs/requirements.md)
- [Architecture](docs/architecture.md)
- [Development rules](docs/conventions.md)
- [Roadmap](docs/roadmap.md) (Korean)

## License

[MIT](LICENSE)

`core/src/main/resources/io/github/kl35805/bms2mania/table/overjoy.json` combines the hashes, levels, titles, and artists of the three versions of the Overjoy difficulty table (구 오버조이, 오버조이, 제3기 오버조이). This file is not covered by the MIT License; the rights to the data belong to the makers of each table. Its sources are listed in `scripts/merge_overjoy.py`.
