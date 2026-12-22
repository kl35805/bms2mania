package io.github.kl35805.bms2mania.app;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;

import io.github.kl35805.bms2mania.config.AppSettings;
import io.github.kl35805.bms2mania.config.SettingsStore;

/**
 * 프로그램을 시작할 때 설정을 읽는다.
 * <p>
 * 설정 파일이 깨졌으면 원본을 {@link SettingsStore#brokenFile()}로 옮겨 보존하고 기본값으로 시작한다.
 * 원본을 옮기지 못했거나 파일을 읽지 못했으면, 저장하면 원본을 덮어쓰게 되므로 저장을 막는다.
 * JavaFX와 떼어 두어 화면 없이 테스트한다.
 */
final class SettingsLoader {

    /**
     * 읽은 결과.
     *
     * @param settings 쓸 설정 (문제가 있으면 기본값)
     * @param problem  사용자에게 알릴 문제 (없으면 빈 값)
     * @param canSave  저장해도 되는지 (원본을 덮어쓸 위험이 있으면 {@code false})
     */
    record Result(AppSettings settings, Optional<String> problem, boolean canSave) {

        Result {
            Objects.requireNonNull(settings, "settings");
            Objects.requireNonNull(problem, "problem");
        }
    }

    private SettingsLoader() {
    }

    static Result load(SettingsStore store) {
        try {
            return new Result(store.load(), Optional.empty(), true);
        } catch (IllegalArgumentException broken) {
            try {
                Path kept = store.keepBroken();
                return new Result(AppSettings.defaults(),
                        Optional.of("설정 파일이 깨져서 기본값으로 시작합니다. 원래 파일은 " + kept + "에 보관했습니다."),
                        true);
            } catch (IOException e) {
                return new Result(AppSettings.defaults(),
                        Optional.of("설정 파일이 깨져서 기본값으로 시작합니다. 원래 파일을 보관하지 못해 설정을 저장하지 않습니다: "
                                + e),
                        false);
            }
        } catch (IOException e) {
            return new Result(AppSettings.defaults(),
                    Optional.of("설정 파일을 읽지 못해 기본값으로 시작합니다. 원래 파일을 덮어쓰지 않도록 설정을 저장하지 않습니다: " + e),
                    false);
        }
    }
}
