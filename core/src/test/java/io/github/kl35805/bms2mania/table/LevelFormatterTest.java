package io.github.kl35805.bms2mania.table;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

class LevelFormatterTest {

    private static final List<TableLevel> LEVELS = List.of(
            new TableLevel(BuiltInTable.STELLA, "7"), new TableLevel(BuiltInTable.DYSTOPIA, "2"));

    @Test
    void versionJoinsWithMiddleDot() {
        assertEquals("st7 \u00B7 dy2", LevelFormatter.version(LEVELS));
    }

    @Test
    void tagsJoinWithSpace() {
        assertEquals("st7 dy2", LevelFormatter.tags(LEVELS));
    }

    @Test
    void wordLevelIsSpacedOnlyInVersion() {
        List<TableLevel> levels = List.of(
                new TableLevel(BuiltInTable.STELLA, "7"), new TableLevel(BuiltInTable.DELAYJOY, "BEGINNER"));

        assertEquals("st7 \u00B7 dl BEGINNER", LevelFormatter.version(levels));
        assertEquals("st7 dlBEGINNER", LevelFormatter.tags(levels));
    }

    @Test
    void noLevelsIsUnlisted() {
        assertEquals("Unlisted", LevelFormatter.version(List.of()));
        assertEquals("", LevelFormatter.tags(List.of()));
    }
}
