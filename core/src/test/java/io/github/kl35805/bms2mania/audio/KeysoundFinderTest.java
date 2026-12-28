package io.github.kl35805.bms2mania.audio;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class KeysoundFinderTest {

    @TempDir
    Path dir;

    private Path bms() throws IOException {
        return Files.writeString(dir.resolve("song.bms"), "");
    }

    private Path touch(String name) throws IOException {
        Path file = dir.resolve(name);
        Files.createDirectories(file.getParent());
        return Files.writeString(file, "");
    }

    private Optional<Path> find(String name) throws IOException {
        return new KeysoundFinder(bms()).find(name);
    }

    @Test
    void findsFileNextToBms() throws IOException {
        Path kick = touch("kick.wav");

        assertEquals(Optional.of(kick), find("kick.wav"));
    }

    @Test
    void ignoresCase() throws IOException {
        Path kick = touch("Kick.WAV");

        assertEquals(Optional.of(kick), find("kick.wav"));
    }

    @Test
    void fallsBackToOtherExtension() throws IOException {
        Path kick = touch("kick.ogg");

        assertEquals(Optional.of(kick), find("kick.wav"));
    }

    @Test
    void exactNameWinsOverFallback() throws IOException {
        touch("kick.wav");
        Path ogg = touch("kick.ogg");

        assertEquals(Optional.of(ogg), find("kick.ogg"));
    }

    @Test
    void fallbackFollowsExtensionOrder() throws IOException {
        touch("kick.mp3");
        Path ogg = touch("kick.ogg");

        assertEquals(Optional.of(ogg), find("kick.flac"));
    }

    @Test
    void followsSubfoldersWithBackslash() throws IOException {
        Path snare = touch("Sound/Drum/snare.ogg");

        assertEquals(Optional.of(snare), find("sound\\drum\\snare.wav"));
    }

    @Test
    void followsParentFolder() throws IOException {
        Path common = touch("common.wav");
        Path bms = Files.createDirectories(dir.resolve("chart")).resolve("song.bms");
        Files.writeString(bms, "");

        assertEquals(Optional.of(common), new KeysoundFinder(bms).find("../common.wav"));
    }

    @Test
    void trimsSpaces() throws IOException {
        Path kick = touch("kick.wav");

        assertEquals(Optional.of(kick), find(" kick.wav "));
    }

    @Test
    void namesThatAreNotValidPathsAreMissing() throws IOException {
        // Windows에서 쓸 수 없는 문자라도 예외 없이 못 찾음으로 끝난다
        assertEquals(Optional.empty(), find("a*b?.wav"));
        assertEquals(Optional.empty(), find("/"));
    }

    @Test
    void folderIsNotAFile() throws IOException {
        Files.createDirectories(dir.resolve("kick.wav"));

        assertEquals(Optional.empty(), find("kick.wav"));
    }

    @Test
    void reportsFoundMissingAndUndefined() throws IOException {
        Path kick = touch("kick.wav");
        Map<Integer, String> wavs = Map.of(1, "kick.wav", 2, "kick.wav", 3, "lost.wav");

        KeysoundFinder.Result result = new KeysoundFinder(bms()).find(List.of(1, 2, 3, 4), wavs);

        assertEquals(Map.of(1, kick, 2, kick), result.found());
        assertEquals(Map.of(3, "lost.wav"), result.missing());
        assertEquals(1, result.undefined());
    }
}
