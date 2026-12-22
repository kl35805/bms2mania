package io.github.kl35805.bms2mania.app;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.stage.DirectoryChooser;
import javafx.stage.Window;

/**
 * 등록 BMS 폴더를 추가·삭제하는 창.
 * <p>
 * 폴더는 폴더 선택 창으로 고르므로 일본어 등 유니코드 경로도 깨지지 않는다.
 * 지금 없는 폴더도 지우지 않고 "(없음)"으로 표시한다. 외장 드라이브를 잠깐 뺀 경우일 수 있기 때문이다.
 * "확인"을 누르면 바뀐 목록을, "취소"를 누르면 빈 값을 돌려준다.
 */
final class FolderDialog {

    private FolderDialog() {
    }

    /** 목록에 보일 글자: 경로, 지금 없으면 뒤에 "(없음)". */
    static String describe(Path folder) {
        return Files.isDirectory(folder) ? folder.toString() : folder + "  (없음)";
    }

    static Optional<List<Path>> show(Window owner, List<Path> folders) {
        ObservableList<Path> items = FXCollections.observableArrayList(folders);
        ListView<Path> list = new ListView<>(items);
        list.setPlaceholder(new Label("등록한 폴더가 없습니다. [추가]로 BMS 폴더를 고르세요."));
        list.setCellFactory(view -> new ListCell<>() {
            @Override
            protected void updateItem(Path folder, boolean empty) {
                super.updateItem(folder, empty);
                setText(empty || folder == null ? null : describe(folder));
            }
        });

        Button add = new Button("추가");
        add.setOnAction(event -> {
            DirectoryChooser chooser = new DirectoryChooser();
            chooser.setTitle("BMS 폴더 선택");
            File chosen = chooser.showDialog(list.getScene().getWindow());
            if (chosen != null) {
                Path folder = chosen.toPath().toAbsolutePath().normalize();
                if (!items.contains(folder)) {
                    items.add(folder);
                }
            }
        });
        Button remove = new Button("삭제");
        remove.disableProperty().bind(list.getSelectionModel().selectedItemProperty().isNull());
        remove.setOnAction(event -> items.remove(list.getSelectionModel().getSelectedItem()));

        HBox buttons = new HBox(8, add, remove);
        buttons.setPadding(new Insets(8, 0, 0, 0));
        BorderPane content = new BorderPane(list, null, null, buttons, null);
        content.setPrefSize(640, 320);

        Dialog<List<Path>> dialog = new Dialog<>();
        dialog.initOwner(owner);
        dialog.setTitle("폴더 관리");
        dialog.setHeaderText("BMS 폴더 (여러 개 등록할 수 있습니다)");
        dialog.getDialogPane().setContent(content);
        AppFont.apply(dialog.getDialogPane());
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        dialog.setResultConverter(button -> button == ButtonType.OK ? List.copyOf(items) : null);
        return dialog.showAndWait();
    }
}
