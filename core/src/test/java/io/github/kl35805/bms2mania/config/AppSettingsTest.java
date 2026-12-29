package io.github.kl35805.bms2mania.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

class AppSettingsTest {

    private static Path absolute(String path) {
        return Path.of(path).toAbsolutePath().normalize();
    }

    @Test
    void defaultsAreEmpty() {
        AppSettings settings = AppSettings.defaults();

        assertEquals(List.of(), settings.bmsFolders());
        assertEquals(Optional.empty(), settings.outputFolder());
        assertEquals(Optional.empty(), settings.ffmpeg());
    }

    @Test
    void addsFoldersInOrderAsAbsolutePaths() {
        AppSettings settings = AppSettings.defaults()
                .withBmsFolder(Path.of("bms", "insane"))
                .withBmsFolder(Path.of("bms", "normal"));

        assertEquals(List.of(absolute("bms/insane"), absolute("bms/normal")), settings.bmsFolders());
    }

    @Test
    void sameFolderIsAddedOnce() {
        AppSettings settings = AppSettings.defaults()
                .withBmsFolder(Path.of("bms"))
                .withBmsFolder(Path.of("bms", "..", "bms"))
                .withBmsFolder(absolute("bms"));

        assertEquals(List.of(absolute("bms")), settings.bmsFolders());
    }

    @Test
    void keepsNestedFolders() {
        AppSettings settings = AppSettings.defaults()
                .withBmsFolder(Path.of("bms"))
                .withBmsFolder(Path.of("bms", "[うまるつふり] 黒鳶～こくえん～"));

        assertEquals(2, settings.bmsFolders().size());
    }

    @Test
    void removesFolder() {
        AppSettings settings = AppSettings.defaults()
                .withBmsFolder(Path.of("a"))
                .withBmsFolder(Path.of("b"));

        assertEquals(List.of(absolute("b")), settings.withoutBmsFolder(Path.of("a")).bmsFolders());
        assertEquals(settings, settings.withoutBmsFolder(Path.of("none")));
    }

    @Test
    void setsOutputFolderAndFfmpeg() {
        AppSettings settings = AppSettings.defaults()
                .withOutputFolder(Path.of("out"))
                .withFfmpeg(Path.of("tools", "ffmpeg.exe"));

        assertEquals(Optional.of(absolute("out")), settings.outputFolder());
        assertEquals(Optional.of(absolute("tools/ffmpeg.exe")), settings.ffmpeg());
    }

    @Test
    void clearsFfmpeg() {
        AppSettings settings = AppSettings.defaults()
                .withOutputFolder(Path.of("out"))
                .withFfmpeg(Path.of("tools", "ffmpeg.exe"));

        AppSettings cleared = settings.withoutFfmpeg();

        assertEquals(Optional.empty(), cleared.ffmpeg());
        assertEquals(settings.outputFolder(), cleared.outputFolder());
        assertEquals(AppSettings.defaults(), AppSettings.defaults().withoutFfmpeg());
    }

    @Test
    void changesReturnNewSettings() {
        AppSettings original = AppSettings.defaults();

        original.withBmsFolder(Path.of("bms")).withOutputFolder(Path.of("out"));

        assertEquals(AppSettings.defaults(), original);
    }

    @Test
    void copiesFolderList() {
        List<Path> folders = new ArrayList<>(List.of(Path.of("bms")));
        AppSettings settings = new AppSettings(folders, Optional.empty(), Optional.empty());
        folders.clear();

        assertEquals(1, settings.bmsFolders().size());
        assertThrows(UnsupportedOperationException.class, () -> settings.bmsFolders().clear());
    }

    @Test
    void rejectsNull() {
        assertThrows(NullPointerException.class, () -> new AppSettings(null, Optional.empty(), Optional.empty()));
        assertThrows(NullPointerException.class, () -> new AppSettings(List.of(), null, Optional.empty()));
        assertThrows(NullPointerException.class, () -> new AppSettings(List.of(), Optional.empty(), null));
    }
}
