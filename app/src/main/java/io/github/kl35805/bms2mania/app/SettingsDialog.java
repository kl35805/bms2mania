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
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.stage.DirectoryChooser;
import javafx.stage.FileChooser;
import javafx.stage.Window;

import io.github.kl35805.bms2mania.config.AppSettings;

/**
 * 설정 창. 출력 폴더와 ffmpeg 실행 파일을 고른다.
 * ffmpeg를 비워 두면 PATH의 ffmpeg를 쓴다.
 * "확인"을 누르면 바뀐 설정을, "취소"를 누르면 빈 값을 돌려준다.
 */
final class SettingsDialog {

    private SettingsDialog() {
    }

    static Optional<AppSettings> show(Window owner, AppSettings settings) {
        TextField output = pathField(settings.outputFolder(), "변환한 .osz를 저장할 폴더");
        Button browseOutput = new Button("찾기");
        browseOutput.setOnAction(event -> {
            DirectoryChooser chooser = new DirectoryChooser();
            chooser.setTitle("출력 폴더 선택");
            Path current = Path.of(output.getText().isEmpty() ? "." : output.getText());
            if (Files.isDirectory(current)) {
                chooser.setInitialDirectory(current.toFile());
            }
            File chosen = chooser.showDialog(output.getScene().getWindow());
            if (chosen != null) {
                output.setText(absolute(chosen));
            }
        });

        TextField ffmpeg = pathField(settings.ffmpeg(), "비워 두면 PATH의 ffmpeg를 씁니다");
        Button browseFfmpeg = new Button("찾기");
        browseFfmpeg.setOnAction(event -> {
            FileChooser chooser = new FileChooser();
            chooser.setTitle("ffmpeg 실행 파일 선택");
            chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("ffmpeg", "ffmpeg.exe", "ffmpeg"));
            chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("모든 파일", "*"));
            Path current = Path.of(ffmpeg.getText().isEmpty() ? "." : ffmpeg.getText());
            Path folder = Files.isDirectory(current) ? current : current.getParent();
            if (folder != null && Files.isDirectory(folder)) {
                chooser.setInitialDirectory(folder.toFile());
            }
            File chosen = chooser.showOpenDialog(ffmpeg.getScene().getWindow());
            if (chosen != null) {
                ffmpeg.setText(absolute(chosen));
            }
        });
        Button clearFfmpeg = new Button("비우기");
        clearFfmpeg.disableProperty().bind(ffmpeg.textProperty().isEmpty());
        clearFfmpeg.setOnAction(event -> ffmpeg.clear());

        GridPane grid = new GridPane(8, 8);
        grid.setPadding(new Insets(8));
        grid.addRow(0, new Label("출력 폴더"), output, new HBox(8, browseOutput));
        grid.addRow(1, new Label("ffmpeg"), ffmpeg, new HBox(8, browseFfmpeg, clearFfmpeg));
        grid.setPrefWidth(640);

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
            AppSettings changed = settings.withoutFfmpeg();
            if (!output.getText().isEmpty()) {
                changed = changed.withOutputFolder(Path.of(output.getText()));
            }
            if (!ffmpeg.getText().isEmpty()) {
                changed = changed.withFfmpeg(Path.of(ffmpeg.getText()));
            }
            return changed;
        });
        return dialog.showAndWait();
    }

    /** 직접 고치지 못하는 경로 칸. 찾기와 비우기로만 바꾼다. */
    private static TextField pathField(Optional<Path> path, String prompt) {
        TextField field = new TextField(path.map(Path::toString).orElse(""));
        field.setEditable(false);
        field.setPromptText(prompt);
        GridPane.setHgrow(field, Priority.ALWAYS);
        return field;
    }

    private static String absolute(File file) {
        return file.toPath().toAbsolutePath().normalize().toString();
    }
}
