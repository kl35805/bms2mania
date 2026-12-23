package io.github.kl35805.bms2mania.app;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import io.github.kl35805.bms2mania.table.BuiltInTable;
import io.github.kl35805.bms2mania.table.TableCache;

/**
 * 받아 오는 표(sl·st·dy·dl)마다 마지막으로 동기화한 시각. 캐시 파일 수정 시각이다.
 * <p>
 * 화면에는 가장 오래된 시각을 보여 준다. 그 시각 뒤로는 모든 표가 최신이라는 뜻이다.
 * JavaFX와 떼어 두어 화면 없이 테스트한다.
 *
 * @param times 표 순서대로, 표마다 마지막 동기화 시각 (받은 적 없으면 빈 값)
 */
record SyncTimes(Map<BuiltInTable, Optional<Instant>> times) {

    /** 시작할 때 이보다 오래됐으면 자동으로 동기화한다. */
    static final Duration MAX_AGE = Duration.ofHours(24);

    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("MM-dd HH:mm");

    SyncTimes {
        times = Collections.unmodifiableMap(new EnumMap<>(times));
    }

    /** 캐시 폴더에서 읽는다. 시각을 읽지 못한 표는 받은 적 없는 것으로 본다. */
    static SyncTimes read(TableCache cache) {
        Map<BuiltInTable, Optional<Instant>> times = new EnumMap<>(BuiltInTable.class);
        for (BuiltInTable table : BuiltInTable.values()) {
            if (table.page().isEmpty()) {
                continue; // Overjoy는 받지 않는다
            }
            try {
                times.put(table, cache.lastSynced(table));
            } catch (IOException e) {
                times.put(table, Optional.empty());
            }
        }
        return new SyncTimes(times);
    }

    /** 가장 오래된 동기화 시각. 받은 적 없는 표가 있으면 빈 값. */
    Optional<Instant> oldest() {
        Instant oldest = null;
        for (Optional<Instant> time : times.values()) {
            if (time.isEmpty()) {
                return Optional.empty();
            }
            if (oldest == null || time.get().isBefore(oldest)) {
                oldest = time.get();
            }
        }
        return Optional.ofNullable(oldest);
    }

    /** 받은 적 없는 표가 있거나, 가장 오래된 시각이 {@link #MAX_AGE}보다 오래됐으면 참. */
    boolean needsSync(Instant now) {
        return oldest().map(time -> time.plus(MAX_AGE).isBefore(now)).orElse(true);
    }

    /** 위 줄에 보일 글자. 예: {@code 마지막: 12-23 22:05}, 받은 적 없는 표가 있으면 {@code 마지막: -}. */
    String label(ZoneId zone) {
        return "마지막: " + oldest().map(time -> FORMAT.format(time.atZone(zone))).orElse("-");
    }

    /** 표마다 시각. 마우스를 올리면 보인다. 예: {@code sl: 12-23 22:05}, {@code dy: 받은 적 없음}. */
    String details(ZoneId zone) {
        List<String> lines = new ArrayList<>();
        times.forEach((table, time) -> lines.add(table.symbol() + ": "
                + time.map(instant -> FORMAT.format(instant.atZone(zone))).orElse("받은 적 없음")));
        return String.join("\n", lines);
    }
}
