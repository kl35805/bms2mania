package io.github.kl35805.bms2mania.app;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.ToolBar;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import io.github.kl35805.bms2mania.config.AppSettings;
import io.github.kl35805.bms2mania.config.SettingsStore;
import io.github.kl35805.bms2mania.library.SearchItem;

/**
 * bms2mania JavaFX 애플리케이션.
 * <p>
 * 화면은 위(폴더·버튼 줄), 가운데(검색칸·결과 목록), 오른쪽(선택한 채보 정보), 아래(로그)로 나뉜다.
 * 지금은 설정 읽기·저장과 폴더 관리, 출력 폴더 선택만 동작한다. 스캔·검색·변환·표 동기화는 다음 이슈에서 채운다.
 */
public class MainApp extends Application {

    private static final DateTimeFormatter LOG_TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final SettingsStore store = SettingsStore.inUserHome();
    private AppSettings settings;
    private boolean canSave;

    private Stage stage;
    private final Label folders = new Label();
    private final TextArea log = new TextArea();

    @Override
    public void start(Stage stage) {
        this.stage = stage;
        SettingsLoader.Result loaded = SettingsLoader.load(store);
        settings = loaded.settings();
        canSave = loaded.canSave();

        BorderPane root = new BorderPane();
        AppFont.apply(root);
        root.setTop(toolBar());
        root.setCenter(new SplitPane(listArea(), detailArea()));
        root.setBottom(logArea());

        stage.setTitle("bms2mania");
        stage.setScene(new Scene(root, 1100, 700));
        stage.setMinWidth(800);
        stage.setMinHeight(500);
        stage.show();

        showFolderCount();
        log("Java " + System.getProperty("java.version") + " / JavaFX " + System.getProperty("javafx.version")
                + " / 글꼴 " + AppFont.family().orElse("JavaFX 기본"));
        log("설정: " + store.file());
        loaded.problem().ifPresent(problem -> {
            log(problem);
            // 창이 뜬 뒤에 알려야 안내 창이 메인 창 위에 뜬다
            Platform.runLater(() -> warn("설정 파일 문제", problem));
        });
    }

    /** 위 줄: 등록 폴더 수, 폴더 관리, 다시 스캔 | 표 동기화, 마지막 동기화, 설정. */
    private ToolBar toolBar() {
        Button manage = new Button("폴더 관리");
        manage.setOnAction(event -> manageFolders());
        Button rescan = new Button("다시 스캔");
        rescan.setDisable(true); // 다음 이슈
        Button sync = new Button("표 동기화");
        sync.setDisable(true); // 다음 이슈
        Label lastSync = new Label("마지막: -");
        Button settingsButton = new Button("설정");
        settingsButton.setOnAction(event -> editSettings());

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        return new ToolBar(folders, manage, rescan, spacer, sync, lastSync, settingsButton);
    }

    /** 가운데: 검색칸과 결과 목록. */
    private VBox listArea() {
        TextField search = new TextField();
        search.setPromptText("검색: 제목, 아티스트, 표 레벨 (예: big love st3)");
        search.setDisable(true); // 다음 이슈

        TableView<SearchItem> table = new TableView<>();
        table.setPlaceholder(new Label("스캔한 채보가 없습니다. 폴더를 등록하고 다시 스캔하세요."));
        for (String title : List.of("제목", "아티스트", "레벨", "표 레벨")) {
            table.getColumns().add(new TableColumn<>(title));
        }
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        VBox.setVgrow(table, Priority.ALWAYS);

        VBox box = new VBox(8, search, table);
        box.setPadding(new Insets(8));
        return box;
    }

    /** 오른쪽: 선택한 채보 정보와 변환 버튼. */
    private VBox detailArea() {
        Button convert = new Button("변환");
        convert.setDisable(true); // 다음 이슈
        VBox box = new VBox(8, new Label("선택한 채보"), new Label("목록에서 채보를 고르면 정보가 보입니다."), convert);
        box.setPadding(new Insets(8));
        box.setMinWidth(260);
        return box;
    }

    /** 아래: 로그. */
    private TextArea logArea() {
        log.setEditable(false);
        log.setPrefRowCount(6);
        log.setWrapText(true);
        return log;
    }

    private void manageFolders() {
        Optional<List<Path>> chosen = FolderDialog.show(stage, settings.bmsFolders());
        chosen.ifPresent(list -> {
            if (save(new AppSettings(list, settings.outputFolder(), settings.ffmpeg()))) {
                log("BMS 폴더 " + settings.bmsFolders().size() + "개를 저장했습니다.");
                settings.bmsFolders().forEach(folder -> log("  " + FolderDialog.describe(folder)));
            }
            showFolderCount();
        });
    }

    private void editSettings() {
        SettingsDialog.show(stage, settings).ifPresent(changed -> {
            if (save(changed)) {
                log("출력 폴더: " + settings.outputFolder().map(Path::toString).orElse("(정하지 않음)"));
            }
        });
    }

    /** 저장에 성공하면 화면의 설정도 바꾼다. 실패하면 알리고 예전 설정을 유지한다. */
    private boolean save(AppSettings changed) {
        if (!canSave) {
            String message = "원래 설정 파일을 보호하려고 설정을 저장하지 않았습니다: " + store.file();
            log(message);
            warn("설정을 저장하지 않음", message);
            return false;
        }
        try {
            store.save(changed);
            settings = changed;
            return true;
        } catch (IOException e) {
            String message = "설정을 저장하지 못했습니다: " + e;
            log(message);
            warn("설정 저장 실패", message);
            return false;
        }
    }

    private void showFolderCount() {
        folders.setText("BMS 폴더 " + settings.bmsFolders().size() + "개");
    }

    private void log(String message) {
        log.appendText(LocalTime.now().format(LOG_TIME) + "  " + message + System.lineSeparator());
    }

    private void warn(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.WARNING, message);
        alert.initOwner(stage);
        AppFont.apply(alert.getDialogPane());
        alert.setTitle(title);
        alert.setHeaderText(title);
        alert.showAndWait();
    }
}
