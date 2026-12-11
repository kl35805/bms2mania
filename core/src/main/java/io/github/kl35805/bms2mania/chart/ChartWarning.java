package io.github.kl35805.bms2mania.chart;

import java.util.Objects;

/**
 * 채보를 해석하다 발견한 문제 하나.
 * <p>
 * 파싱 단계의 {@code ParseWarning}과 달리 줄 번호가 아니라 채보 위치로 가리킨다.
 * 이 단계에서는 여러 줄에서 모인 이벤트를 다루기 때문이다.
 *
 * @param position 문제가 있는 위치
 * @param reason   문제 설명
 */
public record ChartWarning(Position position, String reason) {

    public ChartWarning {
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(reason, "reason");
        if (reason.isBlank()) {
            throw new IllegalArgumentException("reason must not be blank");
        }
    }

    /** 보고서용 한 줄 요약. 예: {@code 마디 052 (1/2): 정의되지 않은 STOP FD} */
    public String message() {
        return String.format("마디 %03d (%d/%d): %s",
                position.measure(), position.index(), position.size(), reason);
    }
}
