package io.github.kl35805.bms2mania.app;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import io.github.kl35805.bms2mania.library.Library;
import io.github.kl35805.bms2mania.library.LibraryCache;
import io.github.kl35805.bms2mania.table.TableIndex;
import io.github.kl35805.bms2mania.table.TableSync;

/**
 * 시작할 때 저장된 스캔 결과와 난이도표를 읽는다. 스캔은 하지 않는다.
 * <p>
 * 스캔 결과는 수십 MB가 될 수 있고, 캐시가 없는 난이도표는 새로 받으므로 백그라운드에서 부른다.
 * 스캔 캐시는 다시 만들 수 있으므로, 깨졌거나 읽지 못하면 빈 목록으로 시작하고 다음 스캔에서 덮어쓴다.
 * JavaFX와 떼어 두어 화면 없이 테스트한다.
 */
final class LibraryLoader {

    /**
     * 읽은 결과.
     *
     * @param library  스캔 결과 (없거나 읽지 못하면 빈 목록)
     * @param index    표 레벨 색인
     * @param messages 로그에 남길 줄
     */
    record Loaded(Library library, TableIndex index, List<String> messages) {

        Loaded {
            Objects.requireNonNull(library, "library");
            Objects.requireNonNull(index, "index");
            messages = List.copyOf(messages);
        }
    }

    private LibraryLoader() {
    }

    static Loaded load(LibraryCache cache, TableSync tables) {
        List<String> messages = new ArrayList<>();
        Library library;
        try {
            library = cache.load();
            if (library.roots().isEmpty()) {
                messages.add("스캔한 결과가 없습니다. 폴더를 등록하고 [다시 스캔]을 누르세요.");
            }
        } catch (IllegalArgumentException e) {
            library = Library.empty();
            messages.add("스캔 캐시가 깨져서 빈 목록으로 시작합니다. 다시 스캔하면 처음부터 읽습니다: " + cache.file());
        } catch (IOException e) {
            library = Library.empty();
            messages.add("스캔 캐시를 읽지 못해 빈 목록으로 시작합니다. 다시 스캔하면 처음부터 읽습니다: " + e);
        }
        List<TableSync.Result> results = tables.loadAll();
        messages.addAll(LibraryLog.tables(results));
        return new Loaded(library, TableSync.index(results), messages);
    }
}
