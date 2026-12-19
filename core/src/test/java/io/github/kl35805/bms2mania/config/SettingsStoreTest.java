package io.github.kl35805.bms2mania.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SettingsStoreTest {

    private static AppSettings settings(Path dir) {
        return AppSettings.defaults()
                .withBmsFolder(dir.resolve("Insane BMS (2026-12-15)"))
                .withBmsFolder(dir.resolve("[うまるつふり] 黒鳶～こくえん～"))
                .withBmsFolder(dir.resolve("노래"))
                .withOutputFolder(dir.resolve("bms2mania-out"))
                .withFfmpeg(dir.resolve("ffmpeg/bin/ffmpeg.exe"));
    }

    @Test
    void missingFileGivesDefaults(@TempDir Path dir) throws IOException {
        assertEquals(AppSettings.defaults(), new SettingsStore(dir.resolve("settings.json")).load());
    }

    @Test
    void savesAndLoads(@TempDir Path dir) throws IOException {
        SettingsStore store = new SettingsStore(dir.resolve("config/settings.json"));

        store.save(settings(dir));

        assertEquals(settings(dir), store.load());
    }

    @Test
    void savesUtf8(@TempDir Path dir) throws IOException {
        SettingsStore store = new SettingsStore(dir.resolve("settings.json"));

        store.save(settings(dir));

        String text = new String(Files.readAllBytes(store.file()), StandardCharsets.UTF_8);
        assertTrue(text.contains("黒鳶～こくえん～"));
        assertTrue(text.contains("노래"));
    }

    @Test
    void emptyOptionalPathsAreLeftOut(@TempDir Path dir) throws IOException {
        SettingsStore store = new SettingsStore(dir.resolve("settings.json"));

        store.save(AppSettings.defaults().withBmsFolder(dir));

        String text = Files.readString(store.file());
        assertFalse(text.contains("outputFolder"));
        assertFalse(text.contains("ffmpeg"));
        assertEquals(AppSettings.defaults().withBmsFolder(dir), store.load());
    }

    @Test
    void readsMissingOrNullOptionalPathsAsEmpty(@TempDir Path dir) throws IOException {
        SettingsStore store = new SettingsStore(dir.resolve("settings.json"));
        Files.writeString(store.file(), "{\"version\":1,\"bmsFolders\":[],\"outputFolder\":null,\"theme\":\"dark\"}");

        AppSettings settings = store.load();

        assertEquals(Optional.empty(), settings.outputFolder());
        assertEquals(Optional.empty(), settings.ffmpeg());
    }

    @Test
    void overwritesWithoutLeavingTempFiles(@TempDir Path dir) throws IOException {
        SettingsStore store = new SettingsStore(dir.resolve("settings.json"));

        store.save(settings(dir));
        store.save(AppSettings.defaults());

        assertEquals(AppSettings.defaults(), store.load());
        try (var files = Files.list(dir)) {
            assertEquals(List.of(store.file()), files.toList());
        }
    }

    @Test
    void brokenFileFails(@TempDir Path dir) throws IOException {
        SettingsStore store = new SettingsStore(dir.resolve("settings.json"));

        for (String text : List.of("not json", "[]", "{\"version\":2,\"bmsFolders\":[]}", "{\"version\":1}",
                "{\"version\":1,\"bmsFolders\":[1]}", "{\"version\":1,\"bmsFolders\":[],\"ffmpeg\":3}")) {
            Files.writeString(store.file(), text);
            assertThrows(IllegalArgumentException.class, store::load, text);
        }
    }

    @Test
    void nonUtf8FileFails(@TempDir Path dir) throws IOException {
        SettingsStore store = new SettingsStore(dir.resolve("settings.json"));
        Files.write(store.file(), new byte[] { (byte) 0x82, (byte) 0xA0 });

        assertThrows(IllegalArgumentException.class, store::load);
    }

    @Test
    void keepsBrokenFileBeforeStartingOver(@TempDir Path dir) throws IOException {
        SettingsStore store = new SettingsStore(dir.resolve("settings.json"));
        Files.writeString(store.file(), "broken");

        Path kept = store.keepBroken();

        assertEquals(dir.resolve("settings.broken.json"), kept);
        assertEquals("broken", Files.readString(kept));
        assertFalse(Files.exists(store.file()));
        assertEquals(AppSettings.defaults(), store.load());
    }

    @Test
    void keepingAgainReplacesOldBrokenFile(@TempDir Path dir) throws IOException {
        SettingsStore store = new SettingsStore(dir.resolve("settings.json"));
        Files.writeString(store.file(), "first");
        store.keepBroken();
        Files.writeString(store.file(), "second");

        store.keepBroken();

        assertEquals("second", Files.readString(store.brokenFile()));
    }

    @Test
    void defaultLocationIsUserHome() {
        SettingsStore store = SettingsStore.inUserHome();

        assertEquals(Path.of(System.getProperty("user.home"), ".bms2mania", "settings.json"), store.file());
        assertEquals(Path.of(System.getProperty("user.home"), ".bms2mania", "settings.broken.json"),
                store.brokenFile());
    }
}
