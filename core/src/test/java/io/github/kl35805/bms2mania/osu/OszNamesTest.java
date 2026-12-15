package io.github.kl35805.bms2mania.osu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import io.github.kl35805.bms2mania.bms.ChartHash;
import io.github.kl35805.bms2mania.table.LevelFormatter;

class OszNamesTest {

    private static final ChartHash HASH = new ChartHash("a1b2c3d4" + "0".repeat(24), "f".repeat(64));

    // ---- .osz 이름 ----

    @Test
    void listedChartHasNoHash() {
        assertEquals("Artist - Moon [st12].osz", OszNames.oszFileName("Artist", "Moon", "st12", HASH));
    }

    @Test
    void unlistedChartEndsWithMd5Prefix() {
        assertEquals("Artist - Moon [Unlisted] (a1b2c3d4).osz",
                OszNames.oszFileName("Artist", "Moon", LevelFormatter.UNLISTED, HASH));
    }

    @Test
    void usesMd5OfOriginalBytes() {
        ChartHash hash = ChartHash.of("#TITLE Moon".getBytes(StandardCharsets.UTF_8));

        String name = OszNames.oszFileName("Artist", "Moon", LevelFormatter.UNLISTED, hash);

        assertTrue(name.endsWith(" (" + hash.md5().substring(0, 8) + ").osz"));
    }

    @Test
    void keepsMiddleDotInVersion() {
        assertEquals("Artist - Moon [st12 \u00B7 dy7].osz",
                OszNames.oszFileName("Artist", "Moon", "st12 \u00B7 dy7", HASH));
    }

    @Test
    void sanitizesVersionInOszName() {
        assertEquals("Artist - Moon [st12 _ dy7].osz", OszNames.oszFileName("Artist", "Moon", "st12 / dy7", HASH));
    }

    // ---- .osu 이름 ----

    @Test
    void osuFileNameIncludesCreator() {
        assertEquals("Artist - Moon (bms2mania) [Unlisted].osu",
                OszNames.osuFileName("Artist", "Moon", LevelFormatter.UNLISTED));
    }

    @Test
    void osuFileNameIsSanitized() {
        assertEquals("A_B - C_D (bms2mania) [st12 _ dy7].osu", OszNames.osuFileName("A/B", "C:D", "st12 / dy7"));
    }

    // ---- 빈 제목·아티스트 ----

    @Test
    void blankArtistAndTitleBecomeUnknown() {
        assertEquals("Unknown - Unknown [st12].osz", OszNames.oszFileName("", " ", "st12", HASH));
        assertEquals("Unknown - Unknown (bms2mania) [st12].osu", OszNames.osuFileName("", " ", "st12"));
    }

    // ---- 문자 치환 ----

    @Test
    void replacesWindowsForbiddenCharacters() {
        assertEquals("a_b_c_d_e_f_g_h_i_j", OszNames.sanitize("a\\b/c:d*e?f\"g<h>i|j"));
    }

    @Test
    void replacesControlCharacters() {
        assertEquals("a_b_c", OszNames.sanitize("a\tb\u0001c"));
    }

    @Test
    void removesTrailingSpacesAndDots() {
        assertEquals("a. b", OszNames.sanitize("a. b. . "));
    }

    @Test
    void keepsUnicodeAndAllowedSymbols() {
        String name = "Sobrem × Silentroom - 薄雲 [六角形的+] (L9의 U9 차분)";

        assertEquals(name, OszNames.sanitize(name));
    }
}
