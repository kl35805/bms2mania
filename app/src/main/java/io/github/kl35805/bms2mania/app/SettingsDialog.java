package io.github.kl35805.bms2mania.app;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.stage.DirectoryChooser;
import javafx.stage.Window;

import io.github.kl35805.bms2mania.config.AppSettings;

/**
 * 설정 창. 지금은 출력 폴더만 고른다. ffmpeg 경로와 "채보만 변환" 옵션은 9단계에서 추가한다.
 * "확인"을 누르면 바뀐 설정을, "취소"를 누르면 빈 값을 돌려준다.
 */
final class SettingsDialog {

    private SettingsDialog() {
    }

    static Optional<AppSettings> show(Window owner, AppSettings settings) {
        TextField output = new TextField(settings.outputFolder().map(Path::toString).orElse(""));
        output.setEditable(false);
        output.setPromptText("변환한 .osz를 저장할 폴더");
        GridPane.setHgrow(output, Priority.ALWAYS);

        Button browse = new Button("찾기");
        browse.setOnAction(event -> {
            DirectoryChooser chooser = new DirectoryChooser();
            chooser.setTitle("출력 폴더 선택");
            Path current = Path.of(output.getText().isEmpty() ? "." : output.getText());
            if (Files.isDirectory(current)) {
                chooser.setInitialDirectory(current.toFile());
            }
            File chosen = chooser.showDialog(output.getScene().getWindow());
            if (chosen != null) {
                output.setText(chosen.toPath().toAbsolutePath().normalize().toString());
            }
        });

        GridPane grid = new GridPane(8, 8);
        grid.setPadding(new Insets(8));
        grid.addRow(0, new Label("출력 폴더"), output, browse);
        grid.setPrefWidth(560);

        Dialog<AppSettings> dialog = new Dialog<>();
        dialog.initOwner(owner);
        dialog.setTitle("설정");
        dialog.getDialogPane().setContent(grid);
        AppFont.apply(dialog.getDialogPane());
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        dialog.setResultConverter(button -> {
            if (button != ButtonType.OK) {
                return null;
            }
            return output.getText().isEmpty() ? settings : settings.withOutputFolder(Path.of(output.getText()));
        });
        return dialog.showAndWait();
    }
}
