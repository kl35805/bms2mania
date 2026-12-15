"""통합 오버조이 표 파일을 만든다.

오버조이 난이도표는 구 오버조이 → 오버조이 → 제3기 오버조이로 세 번 바뀌었고,
모두 갱신이 끝났다. 세 버전을 합쳐 bms2mania에 넣는 표 파일 하나를 만든다.

- 세 버전 중 하나라도 실린 채보는 모두 넣는다 (버전이 바뀌며 삭제된 채보 포함).
- 레벨은 그 채보가 실린 가장 최신 버전의 레벨을 쓴다 (제3기 > 오버조이 > 구).
- 항목은 md5, level, title, artist만 남긴다.
- 순서: 제3기의 순서 그대로, 그 뒤에 오버조이에만 있던 채보, 구 오버조이에만 있던 채보.

출처
- 제3기 오버조이: rattoto10 (원본, 2026-12-14 기준 갱신 종료)
- 오버조이: http://lr2.sakura.ne.jp/overjoy.php 의 사본 (rib2bit/BMS-database, 2018-05-26 시점)
- 구 오버조이: http://achusi.main.jp/overjoy/nanido-luna.php 의 사본 (rib2bit/BMS-database, 2017-03-09 갱신)

사용법 (Python 3.9 이상, 표준 라이브러리만 사용)
    python scripts/merge_overjoy.py
결과 파일 위치는 스크립트 위치 기준이라, 어느 폴더에서 실행해도 같은 곳에 쓴다.
"""

import json
import re
import sys
import urllib.parse
import urllib.request
from pathlib import Path

# 사본 저장소의 커밋을 고정해서, 언제 실행해도 같은 데이터를 받게 한다
MIRROR = "https://raw.githubusercontent.com/rib2bit/BMS-database/2c7f52a19d5495689ee951d60644e33922c45daf/tables/"

# 최신 버전부터
SOURCES = [
    ("제3기 오버조이", "https://rattoto10.github.io/second_table/overjoy_score.json"),
    ("오버조이", MIRROR + urllib.parse.quote("Overjoy") + "/data.json"),
    ("구 오버조이", MIRROR + urllib.parse.quote("Overjoy (旧)") + "/data.json"),
]

ROOT = Path(__file__).resolve().parent.parent
OUTPUT = Path("core/src/main/resources/io/github/kl35805/bms2mania/table/overjoy.json")

MD5 = re.compile(r"[0-9a-f]{32}")


def fetch(url):
    """URL의 JSON 배열을 읽는다."""
    with urllib.request.urlopen(url, timeout=60) as response:
        return json.loads(response.read().decode("utf-8-sig"))


def text(value):
    """문자열이나 숫자를 앞뒤 공백 없는 문자열로. 그 밖에는 빈 문자열."""
    if isinstance(value, bool) or not isinstance(value, (str, int, float)):
        return ""
    return str(value).strip()


def merge(tables):
    """최신 버전부터 받은 표 목록을 합친다. 같은 채보는 먼저(최신) 나온 항목을 쓴다."""
    merged = {}
    for entries in tables:
        for entry in entries:
            md5 = text(entry.get("md5")).lower()
            level = text(entry.get("level"))
            if not MD5.fullmatch(md5) or not level or md5 in merged:
                continue
            merged[md5] = {
                "md5": md5,
                "level": level,
                "title": text(entry.get("title")),
                "artist": text(entry.get("artist")),
            }
    return list(merged.values())


def write(entries, path):
    """항목을 한 줄에 하나씩 쓴다 (변경 내역을 비교하기 쉽게)."""
    lines = [json.dumps(entry, ensure_ascii=False) for entry in entries]
    path.parent.mkdir(parents=True, exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as file:
        file.write("[\n" + ",\n".join(lines) + "\n]\n")


def main():
    tables = []
    for name, url in SOURCES:
        entries = fetch(url)
        print(f"{name}: {len(entries)}개 ({url})")
        tables.append(entries)
    merged = merge(tables)
    write(merged, ROOT / OUTPUT)
    print(f"통합: {len(merged)}개 → {OUTPUT}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
