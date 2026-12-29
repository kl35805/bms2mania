package io.github.kl35805.bms2mania.table;

import java.io.IOException;
import java.net.URI;
import java.util.Objects;

/**
 * 난이도표 주소에서 본문을 받는다.
 * <p>
 * 실제 구현은 {@link HttpTableFetcher}이고, 테스트에서는 가짜 응답으로 바꿔 끼운다.
 */
@FunctionalInterface
public interface TableFetcher {

    /**
     * 받은 결과.
     *
     * @param uri  리다이렉트를 따라간 최종 주소. 본문 안의 상대 경로는 이 주소를 기준으로 해석한다.
     * @param body 본문
     */
    record Response(URI uri, String body) {

        public Response {
            Objects.requireNonNull(uri);
            Objects.requireNonNull(body);
        }
    }

    /** 주소에서 본문을 받는다. 받지 못하면 예외를 던진다. */
    Response fetch(URI uri) throws IOException;
}
