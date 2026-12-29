package io.github.kl35805.bms2mania.bms;

/**
 * {@code #RANDOM n}에서 1~n 중 어떤 값을 쓸지 정하는 규칙.
 * <p>
 * 실제 플레이어는 매번 무작위로 고르지만, 변환기는 같은 파일을 넣으면 항상 같은 결과가
 * 나와야 하므로 기본값으로 {@link #FIRST}를 쓴다. 다른 규칙이 필요하면 이 인터페이스를
 * 구현해서 넘기면 된다.
 */
@FunctionalInterface
public interface RandomStrategy {

    /** 항상 1을 고른다. */
    RandomStrategy FIRST = max -> 1;

    /**
     * 1 이상 {@code max} 이하의 값을 하나 고른다.
     *
     * @param max {@code #RANDOM}에 적힌 최댓값 (1 이상)
     * @return 고른 값
     */
    int choose(int max);
}
