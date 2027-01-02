package io.github.kl35805.bms2mania.audio;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SortedMap;
import java.util.TreeMap;

import io.github.kl35805.bms2mania.bms.ResourceFinder;

/**
 * {@code #WAV}에 적힌 이름으로 실제 소리 파일을 찾는다.
 * <p>
 * 찾는 규칙은 {@link ResourceFinder}와 같다. 적힌 파일이 없으면 wav, ogg, mp3,
 * flac 순서로 확장자만 바꿔 찾는다. 배포하면서 wav를 ogg로 바꾸고 BMS는 그대로
 * 둔 곡이 많기 때문이다.
 * <p>
 * 한 곡 안에서만 쓴다. 폴더 목록을 한 번씩만 읽어 둔다.
 */
public final class KeysoundFinder {

    /** 대신 찾아볼 확장자 (앞쪽이 먼저). */
    static final List<String> EXTENSIONS = List.of("wav", "ogg", "mp3", "flac");

    /**
     * 찾은 결과.
     *
     * @param found     ID → 파일. 여러 ID가 같은 파일을 가리킬 수 있다.
     * @param missing   파일을 찾지 못한 ID → {@code #WAV}에 적힌 이름
     * @param undefined {@code #WAV} 정의가 없는 ID 수 (소리 없이 둔다)
     */
    public record Result(SortedMap<Integer, Path> found, SortedMap<Integer, String> missing, int undefined) {

        public Result {
            found = new TreeMap<>(found);
            missing = new TreeMap<>(missing);
        }
    }

    private final ResourceFinder files;

    /** @param bmsFile BMS 파일 경로. 이 파일이 있는 폴더를 기준으로 찾는다. */
    public KeysoundFinder(Path bmsFile) {
        this.files = new ResourceFinder(bmsFile, EXTENSIONS);
    }

    /**
     * {@code ids} 각각을 {@code wavs} 정의로 찾는다.
     *
     * @throws IOException 폴더를 읽지 못했을 때
     */
    public Result find(Iterable<Integer> ids, Map<Integer, String> wavs) throws IOException {
        SortedMap<Integer, Path> found = new TreeMap<>();
        SortedMap<Integer, String> missing = new TreeMap<>();
        int undefined = 0;
        for (int id : ids) {
            String name = wavs.get(id);
            if (name == null || name.isBlank()) {
                undefined++;
                continue;
            }
            Optional<Path> file = find(name);
            if (file.isPresent()) {
                found.put(id, file.get());
            } else {
                missing.put(id, name.strip());
            }
        }
        return new Result(found, missing, undefined);
    }

    /**
     * {@code #WAV}에 적힌 이름 하나로 파일을 찾는다.
     *
     * @throws IOException 폴더를 읽지 못했을 때
     */
    public Optional<Path> find(String name) throws IOException {
        return files.find(name);
    }
}
