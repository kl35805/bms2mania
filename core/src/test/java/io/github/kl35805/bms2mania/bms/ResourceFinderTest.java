package io.github.kl35805.bms2mania.bms;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 경로·대소문자 규칙은 {@code KeysoundFinderTest}가 함께 확인한다. 여기서는 확장자 목록만 본다. */
class ResourceFinderTest {

    @TempDir
    Path dir;

    private Path bms() throws IOException {
        return Files.writeString(dir.resolve("song.bms"), "");
    }

    private Path touch(String name) throws IOException {
        return Files.writeString(dir.resolve(name), "");
    }

    @Test
    void fallsBackToGivenExtensionsInOrder() throws IOException {
        touch("title.jpg");
        Path png = touch("title.png");

        assertEquals(Optional.of(png), new ResourceFinder(bms(), List.of("png", "jpg")).find("title.bmp"));
    }

    @Test
    void ignoresExtensionsNotInList() throws IOException {
        touch("title.png");

        assertEquals(Optional.empty(), new ResourceFinder(bms(), List.of("wav", "ogg")).find("title.bmp"));
    }

    @Test
    void withoutExtensionsFindsOnlyExactName() throws IOException {
        Path bmp = touch("Title.BMP");
        touch("other.png");

        ResourceFinder finder = new ResourceFinder(bms(), List.of());

        assertEquals(Optional.of(bmp), finder.find("title.bmp"));
        assertEquals(Optional.empty(), finder.find("other.bmp"));
    }
}
