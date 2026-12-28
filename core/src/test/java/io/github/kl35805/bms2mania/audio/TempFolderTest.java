package io.github.kl35805.bms2mania.audio;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

class TempFolderTest {

    @Test
    void closingDeletesTheFolderAndItsFiles() throws IOException {
        Path path;
        try (TempFolder temp = TempFolder.create()) {
            path = temp.path();
            Files.writeString(Files.createDirectories(path.resolve("sub")).resolve("a.wav"), "x");
            assertTrue(Files.isDirectory(path));
        }

        assertFalse(Files.exists(path));
    }
}
