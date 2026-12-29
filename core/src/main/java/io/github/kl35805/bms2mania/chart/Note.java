package io.github.kl35805.bms2mania.chart;

import java.util.Objects;

/**
 * 7키 레인 하나에 놓인 노트.
 * <p>
 * 일반 노트({@link Tap})와 롱노트({@link Hold}) 두 가지뿐이라 {@code sealed}로 막아 둔다.
 * 그래서 {@code switch}로 나눌 때 두 경우를 모두 처리했는지 컴파일러가 확인해 준다.
 * 위치는 {@link Position}으로 두고, ms 변환은 {@link Timing}이 맡는다.
 */
public sealed interface Note {

    /** 레인 수. 레인 번호는 0부터 {@code LANES - 1}까지다. */
    int LANES = 7;

    /** 레인 번호 (0~6). */
    int lane();

    /** 노트가 시작하는 위치. 롱노트는 시작점이다. */
    Position position();

    /** 키음 값 ({@code #WAVxx}의 xx). */
    int wav();

    /**
     * 일반 노트.
     *
     * @param lane     레인 번호 (0~6)
     * @param position 위치
     * @param wav      키음 값
     */
    record Tap(int lane, Position position, int wav) implements Note {

        public Tap {
            checkLane(lane);
            Objects.requireNonNull(position, "position");
            checkWav(wav);
        }
    }

    /**
     * 롱노트. 끝점의 키음은 쓰지 않으므로 시작점 키음만 가진다.
     *
     * @param lane     레인 번호 (0~6)
     * @param position 시작 위치
     * @param end      끝 위치 ({@code position}보다 뒤)
     * @param wav      시작점 키음 값
     */
    record Hold(int lane, Position position, Position end, int wav) implements Note {

        public Hold {
            checkLane(lane);
            Objects.requireNonNull(position, "position");
            Objects.requireNonNull(end, "end");
            if (end.compareTo(position) <= 0) {
                throw new IllegalArgumentException("end must be after position: " + position + " -> " + end);
            }
            checkWav(wav);
        }
    }

    private static void checkLane(int lane) {
        if (lane < 0 || lane >= LANES) {
            throw new IllegalArgumentException("lane out of range: " + lane);
        }
    }

    private static void checkWav(int wav) {
        if (wav <= 0) {
            throw new IllegalArgumentException("wav must be positive: " + wav);
        }
    }
}
