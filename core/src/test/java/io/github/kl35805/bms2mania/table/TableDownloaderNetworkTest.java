package io.github.kl35805.bms2mania.table;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.List;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * 실제 난이도표 사이트에서 받는다. 네트워크가 필요해서 {@code gradlew build}에서는 빠지고,
 * {@code gradlew networkTest}로만 실행한다. 캐시 파일은 쓰지 않는다.
 */
@Tag("network")
class TableDownloaderNetworkTest {

    private static final TableDownloader DOWNLOADER = new TableDownloader(new HttpTableFetcher());

    @ParameterizedTest
    @EnumSource(value = BuiltInTable.class, names = { "SATELLITE", "STELLA", "DYSTOPIA", "DELAYJOY" })
    void downloadsFromRealSite(BuiltInTable table) throws IOException {
        List<TableEntry> entries = DOWNLOADER.download(table.page().orElseThrow());
        long withLevel = entries.stream().filter(entry -> table.level(entry.level()).isPresent()).count();

        System.out.println(table.symbol() + ": " + entries.size() + " entries, " + withLevel + " with level");
        assertTrue(withLevel > 100, table.symbol() + ": only " + withLevel + " entries with level");
    }
}
