package io.github.kl35805.bms2mania.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.kl35805.bms2mania.config.AppSettings;
import io.github.kl35805.bms2mania.config.SettingsStore;

class SettingsLoaderTest {

    @Test
    void loadsSavedSettings(@TempDir Path dir) throws IOException {
        SettingsStore store = new SettingsStore(dir.resolve("settings.json"));
        AppSettings saved = AppSettings.defaults().withBmsFolder(dir.resolve("[うまるつふり] 黒鳶～こくえん～"));
        store.save(saved);

        SettingsLoader.Result result = SettingsLoader.load(store);

        assertEquals(saved, result.settings());
        assertEquals(Optional.empty(), result.problem());
        assertTrue(result.canSave());
    }

    @Test
    void missingFileStartsWithDefaults(@TempDir Path dir) {
        SettingsLoader.Result result = SettingsLoader.load(new SettingsStore(dir.resolve("settings.json")));

        assertEquals(AppSettings.defaults(), result.settings());
        assertEquals(Optional.empty(), result.problem());
        assertTrue(result.canSave());
    }

    @Test
    void brokenFileIsKeptBeforeStartingOver(@TempDir Path dir) throws IOException {
        SettingsStore store = new SettingsStore(dir.resolve("settings.json"));
        Files.writeString(store.file(), "broken");

        SettingsLoader.Result result = SettingsLoader.load(store);

        assertEquals(AppSettings.defaults(), result.settings());
        assertTrue(result.problem().orElseThrow().contains(store.brokenFile().toString()));
        assertTrue(result.canSave());
        assertEquals("broken", Files.readString(store.brokenFile()));
        assertFalse(Files.exists(store.file()));
    }

    @Test
    void brokenFileThatCannotBeKeptBlocksSaving(@TempDir Path dir) throws IOException {
        SettingsStore store = new SettingsStore(dir.resolve("settings.json"));
        Files.writeString(store.file(), "broken");
        // 보관할 자리에 비어 있지 않은 폴더가 있으면 옮기지 못한다
        Files.createDirectories(store.brokenFile().resolve("child"));

        SettingsLoader.Result result = SettingsLoader.load(store);

        assertEquals(AppSettings.defaults(), result.settings());
        assertTrue(result.problem().orElseThrow().contains("저장하지 않습니다"));
        assertFalse(result.canSave());
        assertEquals("broken", Files.readString(store.file()));
    }

    @Test
    void unreadableFileBlocksSaving(@TempDir Path dir) throws IOException {
        // 설정 파일 자리에 폴더가 있으면 읽지 못한다
        SettingsStore store = new SettingsStore(Files.createDirectories(dir.resolve("settings.json")));

        SettingsLoader.Result result = SettingsLoader.load(store);

        assertEquals(AppSettings.defaults(), result.settings());
        assertTrue(result.problem().orElseThrow().startsWith("설정 파일을 읽지 못해"));
        assertFalse(result.canSave());
    }
}
