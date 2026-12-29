package io.github.kl35805.bms2mania.app;

import java.util.Optional;

import javafx.scene.Parent;
import javafx.scene.text.Font;

/**
 * 화면 글꼴.
 * <p>
 * 한국어 Windows에서 JavaFX는 시스템 글꼴 이름을 "맑은 고딕"으로 받는다.
 * 그런데 글꼴 목록에는 "Malgun Gothic"으로 올라 있어 찾지 못하고,
 * 다른 글꼴(Constantia 등)로 대신해서 영문과 숫자가 세리프체로 나온다.
 * 그래서 맑은 고딕이 있으면 영어 이름으로 직접 지정한다.
 * 맑은 고딕은 한글, 영문, 가나와 대부분의 한자를 담고 있다.
 * 장면(창)마다 따로 지정해야 하므로 메인 창과 각 대화 상자의 최상위 노드에 적용한다.
 */
final class AppFont {

    private static final String PREFERRED = "Malgun Gothic";

    private static Optional<String> family;

    private AppFont() {
    }

    /** 지정할 글꼴. 없으면 JavaFX 기본 글꼴을 그대로 쓴다. JavaFX 스레드에서만 부른다. */
    static Optional<String> family() {
        if (family == null) {
            family = Font.getFamilies().contains(PREFERRED) ? Optional.of(PREFERRED) : Optional.empty();
        }
        return family;
    }

    static void apply(Parent root) {
        family().ifPresent(name -> root.setStyle("-fx-font-family: \"" + name + "\";"));
    }
}
