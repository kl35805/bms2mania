package io.github.kl35805.bms2mania.bms;

import java.util.Objects;

/**
 * 파싱 중 발견한 문제 하나.
 * <p>
 * 형식이 깨진 줄을 만나도 파싱을 멈추지 않고 이 경고로 남긴 뒤 다음 줄로 넘어간다.
 * 사용자가 결과를 보고 어떤 줄이 무시됐는지 알 수 있게 하기 위해서다.
 *
 * @param lineNumber 문제가 있는 줄 번호 (1부터)
 * @param line       원래 줄 내용
 * @param reason     문제 설명
 */
public record ParseWarning(int lineNumber, String line, String reason) {

    public ParseWarning {
        if (lineNumber < 1) {
            throw new IllegalArgumentException("lineNumber must be positive: " + lineNumber);
        }
        Objects.requireNonNull(line, "line");
        Objects.requireNonNull(reason, "reason");
        if (reason.isBlank()) {
            throw new IllegalArgumentException("reason must not be blank");
        }
    }

    /** 보고서용 한 줄 요약. 예: {@code 12행: 데이터 길이가 홀수 (#00111:010)} */
    public String message() {
        return lineNumber + "행: " + reason + " (" + line + ")";
    }
}
