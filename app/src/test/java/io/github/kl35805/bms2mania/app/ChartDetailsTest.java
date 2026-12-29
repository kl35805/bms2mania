package io.github.kl35805.bms2mania.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.kl35805.bms2mania.bms.ChartHash;
import io.github.kl35805.bms2mania.bms.TextEncoding;
import io.github.kl35805.bms2mania.table.BuiltInTable;
import io.github.kl35805.bms2mania.table.TableEntry;
import io.github.kl35805.bms2mania.table.TableIndex;

class ChartDetailsTest {

    private static final TableIndex NO_TABLES = TableIndex.of(Map.of());

    private static Path bms(Path dir, Charset charset, String... lines) throws IOException {
        Path path = dir.resolve("黒鳶.bms");
        Files.write(path, String.join("\r\n", lines).getBytes(charset));
        return path;
    }

    private static ChartHash hash(Path path) throws IOException {
        return ChartHash.of(Files.readAllBytes(path));
    }

    @Test
    void showsWhatConversionWillUse(@TempDir Path dir) throws IOException {
        Path path = bms(dir, Charset.forName("windows-31j"),
                "#TITLE 黒鳶", "#SUBTITLE [INSANE]", "#ARTIST うまるつふり", "#PLAYLEVEL 12", "#BPM 120",
                "#BPM01 240", "#STOP01 96", "#LNTYPE 1",
                "#00112:0101", "#00151:0101", "#00116:01", "#00108:0001", "#00109:0001");
        TableIndex index = TableIndex.of(Map.of(BuiltInTable.STELLA,
                List.of(new TableEntry(hash(path).md5(), null, "3", "黒鳶", ""))));

        ChartDetails details = ChartDetails.read(path, hash(path), index, Optional.empty());

        assertEquals(List.of(
                new ChartDetails.Field("제목", "黒鳶 [INSANE]"),
                new ChartDetails.Field("아티스트", "うまるつふり"),
                new ChartDetails.Field("레벨", "12"),
                new ChartDetails.Field("Version", "st3"),
                new ChartDetails.Field("BPM", "120 ~ 240 (시작 120) · 정지 1개"),
                new ChartDetails.Field("노트", "3개 (롱노트 1개) · 버릴 스크래치 1개"),
                new ChartDetails.Field("인코딩", "Shift_JIS (자동 판별)"),
                new ChartDetails.Field("파일", path.toString())), details.fields());
    }

    @Test
    void showsRandomAndChangedFile(@TempDir Path dir) throws IOException {
        Path path = bms(dir, Charset.forName("UTF-8"), "#TITLE Moon", "#BPM 150.5",
                "#RANDOM 2", "#IF 1", "#00111:01", "#ENDIF", "#ENDRANDOM");

        List<ChartDetails.Field> fields = ChartDetails.read(path, ChartHash.of(new byte[0]), NO_TABLES,
                Optional.empty()).fields();

        assertEquals(new ChartDetails.Field("Version", "Unlisted"), fields.get(3));
        assertEquals(new ChartDetails.Field("BPM", "150.5"), fields.get(4));
        assertEquals(new ChartDetails.Field("#RANDOM", "1개 (1번 분기로 변환)"), fields.get(7));
        assertEquals(new ChartDetails.Field("주의", "스캔한 뒤 파일이 바뀌었습니다. 다시 스캔하면 목록에도 반영됩니다."),
                fields.getLast());
    }

    @Test
    void chosenEncodingRereadsTitle(@TempDir Path dir) throws IOException {
        // 반각 가타카나만 있는 Shift_JIS 파일. 자동 판별은 EUC-KR로 틀린다
        Path path = bms(dir, TextEncoding.SHIFT_JIS.charset(), "#TITLE ｶﾀｶﾅ", "#ARTIST ｱｰﾃｨｽﾄ", "#00111:01");

        List<ChartDetails.Field> detected = ChartDetails.read(path, hash(path), NO_TABLES, Optional.empty()).fields();
        List<ChartDetails.Field> chosen = ChartDetails.read(path, hash(path), NO_TABLES,
                Optional.of(TextEncoding.SHIFT_JIS)).fields();

        assertEquals(new ChartDetails.Field("인코딩", "EUC-KR (자동 판별)"), detected.get(6));
        assertEquals(new ChartDetails.Field("제목", "ｶﾀｶﾅ"), chosen.get(0));
        assertEquals(new ChartDetails.Field("아티스트", "ｱｰﾃｨｽﾄ"), chosen.get(1));
        assertEquals(new ChartDetails.Field("인코딩", "Shift_JIS (직접 지정)"), chosen.get(6));
    }

    @Test
    void missingFileFails(@TempDir Path dir) {
        assertThrows(IOException.class, () -> ChartDetails.read(dir.resolve("gone.bms"), ChartHash.of(new byte[0]),
                NO_TABLES, Optional.empty()));
    }
}
