package io.github.kl35805.bms2mania.app;

import java.awt.Desktop;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;

import javafx.animation.PauseTransition;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.SortedList;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.VPos;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.ToolBar;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;
import javafx.stage.Stage;
import javafx.util.Duration;

import io.github.kl35805.bms2mania.bms.TextEncoding;
import io.github.kl35805.bms2mania.config.AppSettings;
import io.github.kl35805.bms2mania.config.SettingsStore;
import io.github.kl35805.bms2mania.convert.ConversionService;
import io.github.kl35805.bms2mania.library.Library;
import io.github.kl35805.bms2mania.library.LibraryCache;
import io.github.kl35805.bms2mania.library.LibraryEntry;
import io.github.kl35805.bms2mania.library.LibraryScanner;
import io.github.kl35805.bms2mania.library.SearchItem;
import io.github.kl35805.bms2mania.library.SearchService;
import io.github.kl35805.bms2mania.table.HttpTableFetcher;
import io.github.kl35805.bms2mania.table.TableCache;
import io.github.kl35805.bms2mania.table.TableDownloader;
import io.github.kl35805.bms2mania.table.TableIndex;
import io.github.kl35805.bms2mania.table.TableSync;

/**
 * bms2mania JavaFX 애플리케이션.
 * <p>
 * 화면은 위(폴더·버튼 줄), 가운데(검색칸·결과 목록), 오른쪽(선택한 채보 정보), 아래(로그)로 나뉜다.
 * 설정, 폴더 관리, 스캔, 검색, 선택한 채보 정보, 인코딩 직접 선택, 변환, 표 동기화가 동작한다.
 * 변환은 기본으로 음원까지 넣고, "채보만 변환"을 켜면 음원 없이 한다.
 * <p>
 * 스캔 결과 읽기, 스캔, 변환, 표 동기화는 백그라운드에서 하고, 그동안 이 작업들의 버튼을 막는다.
 * 한 번에 하나만 돌려서, 표 레벨이 바뀌는 동안 스캔·변환이 섞이지 않게 한다.
 * 선택한 채보 정보 읽기와 ffmpeg 검사도 백그라운드에서 하지만 다른 버튼은 막지 않는다.
 * ffmpeg를 쓸 수 없으면 "채보만 변환"을 켰을 때만 변환할 수 있다.
 */
public class MainApp extends Application {

    private static final DateTimeFormatter LOG_TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    /** 인코딩 선택 칸에서 자동 판별을 뜻하는 항목. */
    private static final String AUTO_ENCODING = "자동";

    /** 검색칸 입력이 이만큼 멈추면 검색한다. 글자마다 검색하지 않으려는 것이다. */
    private static final Duration SEARCH_DELAY = Duration.millis(250);

    private final SettingsStore store = SettingsStore.inUserHome();
    private final LibraryCache libraryCache = LibraryCache.inUserHome();
    private final TableCache tableCache = TableCache.inUserHome();
    private final TableSync tables = new TableSync(new TableDownloader(new HttpTableFetcher()), tableCache);
    private AppSettings settings;
    private boolean canSave;

    /** 지금 목록의 바탕인 스캔 결과. 다시 스캔할 때 이전 결과로 쓴다. */
    private Library library = Library.empty();
    private TableIndex index = TableIndex.of(Map.of());
    /** 스캔 결과를 읽기 전에는 없다. */
    private SearchService service;

    /** 백그라운드 작업 중인지. 시작하자마자 스캔 결과를 읽으므로 처음에는 참이다. */
    private final BooleanProperty busy = new SimpleBooleanProperty(true);

    private Stage stage;
    private final Label folders = new Label();
    private final Label lastSync = new Label();
    private final ProgressBar progress = new ProgressBar();
    private final Label status = new Label();
    private final TextField search = new TextField();
    private final Label count = new Label();
    private final TableView<ChartRow> table = new TableView<>();
    private final TableColumn<ChartRow, ChartRow> tableLevelColumn = tableLevelColumn();
    private final ObservableList<ChartRow> rows = FXCollections.observableArrayList();
    private final PauseTransition searchDelay = new PauseTransition(SEARCH_DELAY);
    private final Label detailHint = new Label();
    private final GridPane details = new GridPane(8, 4);
    /** 고른 채보를 읽을 인코딩. 다른 채보를 고르면 자동으로 돌아간다. */
    private final ComboBox<String> encodingChoice = new ComboBox<>();
    /** 선택을 빠르게 바꿨을 때 마지막 선택의 정보만 보이도록 매기는 번호. */
    private long detailRequest;
    private final TextArea log = new TextArea();
    /** 음원 없이 변환할지. 저장하지 않으므로 켤 때마다 꺼진 상태로 시작한다. */
    private final CheckBox chartOnly = new CheckBox("채보만 변환");
    /** 마지막 ffmpeg 검사 결과. 검사하는 동안에는 {@code null}이다. */
    private final ObjectProperty<FfmpegStatus> ffmpegStatus = new SimpleObjectProperty<>();
    private final Label ffmpegInfo = new Label();
    /** 설정을 빠르게 바꿨을 때 마지막 검사의 결과만 쓰도록 매기는 번호. */
    private long ffmpegRequest;

    /** 백그라운드에서 만든 목록. */
    private record Listing(Library library, SearchService service) {
    }

    /** 시작할 때 읽은 결과. */
    private record Startup(LibraryLoader.Loaded loaded, Listing listing) {
    }

    /** 표 동기화를 마친 결과. */
    private record Synced(List<TableSync.Result> results, TableIndex index, Listing listing) {
    }

    /** 스캔을 마친 결과. */
    private record Scanned(LibraryScanner.Result result, double seconds, Listing listing, Optional<String> saveError) {
    }

    @Override
    public void start(Stage stage) {
        this.stage = stage;
        SettingsLoader.Result loaded = SettingsLoader.load(store);
        settings = loaded.settings();
        canSave = loaded.canSave();

        BorderPane root = new BorderPane();
        AppFont.apply(root);
        root.setTop(toolBar());
        SplitPane center = new SplitPane(listArea(), detailArea());
        center.setDividerPositions(0.68); // 목록을 넓게, 오른쪽 정보 칸은 최소 260px
        root.setCenter(center);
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
        loadLibrary();
        checkFfmpeg();
    }

    /** 위 줄: 등록 폴더 수, 폴더 관리, 다시 스캔, 진행 표시 | 표 동기화, 마지막 동기화, 설정. */
    private ToolBar toolBar() {
        Button manage = new Button("폴더 관리");
        manage.setOnAction(event -> manageFolders());
        manage.disableProperty().bind(busy);
        Button rescan = new Button("다시 스캔");
        rescan.setOnAction(event -> rescan());
        rescan.disableProperty().bind(busy);
        progress.setPrefWidth(160);
        progress.managedProperty().bind(progress.visibleProperty());
        progress.setVisible(false);
        Button sync = new Button("표 동기화");
        sync.setOnAction(event -> syncTables());
        sync.disableProperty().bind(busy);
        showLastSync();
        Button settingsButton = new Button("설정");
        settingsButton.setOnAction(event -> editSettings());

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        return new ToolBar(folders, manage, rescan, progress, status, spacer, sync, lastSync, settingsButton);
    }

    /** 가운데: 검색칸과 결과 목록. 머리글을 누르면 그 열로 정렬한다. */
    private VBox listArea() {
        search.setPromptText("검색: 제목, 아티스트, 표 레벨 (예: big love st3)");
        search.setDisable(true); // 스캔 결과를 읽은 뒤에 켠다
        search.textProperty().addListener((property, before, after) -> searchDelay.playFromStart());
        searchDelay.setOnFinished(event -> applySearch());
        HBox.setHgrow(search, Priority.ALWAYS);
        HBox searchRow = new HBox(8, search, count);
        searchRow.setAlignment(Pos.CENTER_LEFT);

        TableColumn<ChartRow, String> title = column("제목", ChartRow::title);
        title.setPrefWidth(320);
        TableColumn<ChartRow, String> artist = column("아티스트", ChartRow::artist);
        artist.setPrefWidth(200);
        TableColumn<ChartRow, String> level = column("레벨", ChartRow::level);
        level.setPrefWidth(60);
        table.getColumns().addAll(List.of(title, artist, level, tableLevelColumn));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setPlaceholder(new Label("스캔한 결과를 읽는 중입니다."));
        SortedList<ChartRow> sorted = new SortedList<>(rows);
        sorted.comparatorProperty().bind(table.comparatorProperty());
        table.setItems(sorted);
        VBox.setVgrow(table, Priority.ALWAYS);

        VBox box = new VBox(8, searchRow, table);
        box.setPadding(new Insets(8));
        return box;
    }

    /**
     * 표 레벨 열. 글자({@code st6 · dy1})를 보여 주고, 정렬은 표 레벨 순서로 한다.
     * 검색어에 표가 나오면 그 표의 레벨을 먼저 비교한다({@link #applySearch()}).
     */
    private static TableColumn<ChartRow, ChartRow> tableLevelColumn() {
        TableColumn<ChartRow, ChartRow> column = new TableColumn<>("표 레벨");
        column.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(cell.getValue()));
        column.setCellFactory(cells -> new TableCell<>() {
            @Override
            protected void updateItem(ChartRow row, boolean empty) {
                super.updateItem(row, empty);
                setText(empty || row == null ? null : row.tableLevel());
            }
        });
        column.setComparator(ChartRow.TABLE_LEVEL_ORDER);
        return column;
    }

    private static TableColumn<ChartRow, String> column(String title, Function<ChartRow, String> text) {
        TableColumn<ChartRow, String> column = new TableColumn<>(title);
        column.setCellValueFactory(cell -> new ReadOnlyStringWrapper(text.apply(cell.getValue())));
        column.setComparator(ChartRow.ORDER);
        return column;
    }

    /** 오른쪽: 선택한 채보 정보, 인코딩 선택, 채보만 변환, ffmpeg 상태, 변환, 출력 폴더 열기. */
    private VBox detailArea() {
        Label heading = new Label("선택한 채보");
        heading.setStyle("-fx-font-weight: bold;");
        detailHint.setWrapText(true);
        detailHint.managedProperty().bind(detailHint.textProperty().isNotEmpty());
        detailHint.visibleProperty().bind(detailHint.managedProperty());
        ColumnConstraints names = new ColumnConstraints();
        names.setMinWidth(Region.USE_PREF_SIZE);
        ColumnConstraints values = new ColumnConstraints();
        values.setHgrow(Priority.ALWAYS);
        details.getColumnConstraints().setAll(names, values);
        // 다른 채보를 고르면 인코딩을 자동으로 돌린다. 이미 자동이면 바로 정보를 읽는다
        table.getSelectionModel().selectedItemProperty().addListener((property, before, row) -> {
            if (encodingChoice.getValue().equals(AUTO_ENCODING)) {
                showDetails(row);
            } else {
                encodingChoice.setValue(AUTO_ENCODING); // 아래 리스너가 정보를 다시 읽는다
            }
        });
        encodingChoice.getItems().add(AUTO_ENCODING);
        for (TextEncoding encoding : TextEncoding.values()) {
            encodingChoice.getItems().add(encoding.displayName());
        }
        encodingChoice.setValue(AUTO_ENCODING);
        encodingChoice.valueProperty().addListener(
                (property, before, after) -> showDetails(table.getSelectionModel().getSelectedItem()));
        encodingChoice.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
        HBox encodingRow = new HBox(8, new Label("인코딩"), encodingChoice);
        encodingRow.setAlignment(Pos.CENTER_LEFT);
        showDetails(null);

        ffmpegInfo.setWrapText(true);
        ffmpegInfo.textProperty().bind(Bindings.createStringBinding(this::ffmpegText, ffmpegStatus));
        ffmpegInfo.styleProperty().bind(Bindings.when(ffmpegMissing()).then("-fx-text-fill: #b00020;").otherwise(""));

        Button convert = new Button("변환");
        BooleanBinding noFfmpeg = chartOnly.selectedProperty().not().and(ffmpegReady().not());
        BooleanBinding noSelection = table.getSelectionModel().selectedItemProperty().isNull();
        convert.disableProperty().bind(busy.or(noSelection).or(noFfmpeg));
        convert.setOnAction(event -> convert());
        Button open = new Button("출력 폴더 열기");
        open.setOnAction(event -> openOutputFolder());

        VBox box = new VBox(8, heading, detailHint, details, encodingRow, chartOnly, ffmpegInfo,
                new HBox(8, convert, open));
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

    /** 저장된 스캔 결과와 난이도표를 읽어 목록을 띄운다. 스캔은 하지 않는다. */
    private void loadLibrary() {
        Task<Startup> task = new Task<>() {
            @Override
            protected Startup call() {
                updateMessage("스캔 결과와 난이도표를 읽는 중…");
                LibraryLoader.Loaded loaded = LibraryLoader.load(libraryCache, tables);
                updateMessage("목록을 만드는 중…");
                return new Startup(loaded, listing(loaded.library(), loaded.index()));
            }
        };
        runInBackground(task, startup -> {
            index = startup.loaded().index();
            startup.loaded().messages().forEach(this::log);
            List<Path> scanned = startup.loaded().library().roots();
            if (!scanned.isEmpty() && !scanned.equals(settings.bmsFolders())) {
                log("등록 폴더가 마지막 스캔 때와 다릅니다. [다시 스캔]을 누르면 지금 등록 폴더로 다시 스캔합니다.");
            }
            show(startup.listing());
            showLastSync();
            if (SyncTimes.read(tableCache).needsSync(Instant.now())) {
                log("받은 지 하루가 넘었거나 받은 적 없는 난이도표가 있어 새로 받습니다.");
                syncTables();
            }
        }, failure -> log("스캔 결과를 읽지 못했습니다: " + failure));
    }

    /** 등록 폴더를 스캔한다. 없는 폴더는 건너뛰고 그 폴더의 이전 결과를 그대로 둔다. */
    private void rescan() {
        List<Path> roots = settings.bmsFolders();
        Library previous = library;
        TableIndex levels = index;
        Task<Scanned> task = new Task<>() {
            @Override
            protected Scanned call() throws IOException {
                updateMessage("폴더를 훑는 중…");
                long start = System.nanoTime();
                LibraryScanner.Result result = LibraryScanner.scan(roots, previous, (done, total) -> {
                    updateMessage("스캔 중: " + done + " / " + total);
                    updateProgress(done, total);
                }, LibraryScanner.MissingRoots.KEEP);
                double seconds = (System.nanoTime() - start) / 1e9;

                updateMessage("목록을 만드는 중…");
                updateProgress(-1, 1);
                Optional<String> saveError = Optional.empty();
                try {
                    libraryCache.save(result.library());
                } catch (IOException e) {
                    saveError = Optional.of("스캔 결과를 저장하지 못했습니다. 다음에 시작하면 이전 결과가 보입니다: " + e);
                }
                return new Scanned(result, seconds, listing(result.library(), levels), saveError);
            }
        };
        log("스캔 시작: 등록 폴더 " + roots.size() + "개");
        runInBackground(task, scanned -> {
            LibraryLog.scan(scanned.result(), scanned.seconds()).forEach(this::log);
            scanned.saveError().ifPresent(this::log);
            show(scanned.listing());
        }, failure -> log("스캔 실패: " + failure));
    }

    /** 받아 오는 표를 모두 새로 받고, 새 레벨로 목록과 정보 칸을 다시 만든다. 받지 못한 표는 캐시를 쓴다. */
    private void syncTables() {
        Library current = library;
        Task<Synced> task = new Task<>() {
            @Override
            protected Synced call() {
                updateMessage("난이도표를 받는 중…");
                List<TableSync.Result> results = tables.syncAll();
                TableIndex synced = TableSync.index(results);
                updateMessage("목록을 만드는 중…");
                return new Synced(results, synced, listing(current, synced));
            }
        };
        log("난이도표 동기화 시작");
        runInBackground(task, synced -> {
            index = synced.index();
            LibraryLog.tables(synced.results()).forEach(this::log);
            show(synced.listing());
            showLastSync();
        }, failure -> log("난이도표 동기화 실패: " + failure));
    }

    /** 위 줄의 마지막 동기화 시각. 마우스를 올리면 표마다 시각이 보인다. */
    private void showLastSync() {
        SyncTimes times = SyncTimes.read(tableCache);
        ZoneId zone = ZoneId.systemDefault();
        lastSync.setText(times.label(zone));
        lastSync.setTooltip(new Tooltip(times.details(zone)));
    }

    private static Listing listing(Library library, TableIndex index) {
        return new Listing(library, new SearchService(library, index));
    }

    /** 새 목록으로 바꾸고 지금 검색어로 다시 찾는다. */
    private void show(Listing listing) {
        library = listing.library();
        service = listing.service();
        search.setDisable(false);
        applySearch();
    }

    private void applySearch() {
        if (service == null) {
            return;
        }
        // 목록을 바꿔도 고른 채보가 결과에 있으면 다시 고른다 (스캔·표 동기화 뒤 정보 칸 갱신)
        Optional<Path> selected = Optional.ofNullable(table.getSelectionModel().getSelectedItem())
                .map(row -> row.item().entry().path());
        List<SearchItem> items = service.search(search.getText());
        // 표 레벨 열로 정렬했으면 검색한 표의 레벨 순서가 되도록, 목록을 바꾸기 전에 정한다
        tableLevelColumn.setComparator(ChartRow.tableLevelOrder(service.tables(search.getText())));
        rows.setAll(items.stream().map(ChartRow::of).toList());
        selected.flatMap(path -> table.getItems().stream().filter(row -> row.item().entry().path().equals(path))
                .findFirst()).ifPresent(row -> {
                    table.getSelectionModel().select(row);
                    table.scrollTo(row);
                });
        count.setText(items.size() + " / " + service.size() + "개");
        table.setPlaceholder(new Label(service.size() == 0
                ? "스캔한 7키 채보가 없습니다. [폴더 관리]에서 BMS 폴더를 등록하세요."
                : "검색 결과가 없습니다."));
    }

    /** 고른 채보의 파일을 다시 읽어 정보 칸을 채운다. 선택을 지우면 안내만 보인다. */
    private void showDetails(ChartRow row) {
        long request = ++detailRequest;
        details.getChildren().clear();
        if (row == null) {
            detailHint.setText("목록에서 채보를 고르면 정보가 보입니다.");
            return;
        }
        detailHint.setText("읽는 중…");
        LibraryEntry entry = row.item().entry();
        TableIndex levels = index;
        Optional<TextEncoding> encoding = chosenEncoding();
        Task<ChartDetails> task = new Task<>() {
            @Override
            protected ChartDetails call() throws IOException {
                return ChartDetails.read(entry.path(), entry.hash(), levels, encoding);
            }
        };
        task.setOnSucceeded(event -> {
            if (request == detailRequest) {
                fillDetails(task.getValue());
            }
        });
        task.setOnFailed(event -> {
            if (request == detailRequest) {
                detailHint.setText("파일을 읽지 못했습니다. 지워졌거나 옮겨졌으면 다시 스캔하세요: " + task.getException());
            }
        });
        start(task);
    }

    private void fillDetails(ChartDetails read) {
        detailHint.setText("");
        int row = 0;
        for (ChartDetails.Field field : read.fields()) {
            Label name = new Label(field.label());
            GridPane.setValignment(name, VPos.TOP);
            Label value = new Label(field.value());
            value.setWrapText(true);
            details.addRow(row++, name, value);
        }
    }

    /** 인코딩 선택 칸의 값. 자동이면 빈 값. */
    private Optional<TextEncoding> chosenEncoding() {
        return TextEncoding.fromName(encodingChoice.getValue());
    }

    /**
     * 고른 채보를 변환한다. "채보만 변환"을 켜지 않았으면 음원까지 넣는다.
     * 출력 폴더를 정하지 않았으면 먼저 고르게 한다.
     */
    private void convert() {
        ChartRow row = table.getSelectionModel().getSelectedItem();
        boolean withAudio = !chartOnly.isSelected();
        FfmpegStatus ffmpeg = ffmpegStatus.get();
        if (row == null || withAudio && (ffmpeg == null || !ffmpeg.ready())) {
            return; // 버튼이 막혀 있어 오지 않는다
        }
        Optional<Path> folder = outputFolder();
        if (folder.isEmpty()) {
            log("변환을 취소했습니다: 출력 폴더를 고르지 않았습니다.");
            return;
        }
        Path bms = row.item().entry().path();
        Path output = folder.get();
        TableIndex levels = index;
        Optional<TextEncoding> encoding = chosenEncoding();
        Task<ConversionService.Result> task = new Task<>() {
            @Override
            protected ConversionService.Result call() throws IOException {
                if (!withAudio) {
                    updateMessage("변환 중…");
                    return ConversionService.convertChartOnly(bms, output, levels, encoding);
                }
                updateMessage("변환 중… (키음 디코딩, 믹싱, mp3 인코딩)");
                return ConversionService.convertWithAudio(bms, output, levels, encoding, ffmpeg.ffmpeg());
            }
        };
        String how = withAudio ? "" : " (채보만)";
        log("변환 시작" + how + ": " + bms + encoding.map(chosen -> " (인코딩 " + chosen.displayName() + ")").orElse(""));
        long start = System.nanoTime();
        runInBackground(task, result -> {
            ConversionLog.lines(result).forEach(this::log);
            if (result.audio().isEmpty()) {
                log("  음원: 없음 (채보만 변환)");
            }
            log("  걸린 시간: " + String.format(Locale.ROOT, "%.1f", (System.nanoTime() - start) / 1e9) + "초");
        }, failure -> {
            String message = "변환하지 못했습니다: " + failure;
            log(message);
            warn("변환 실패", message);
        });
    }

    /** 정한 출력 폴더. 정하지 않았으면 폴더 선택 창으로 고르게 하고 설정에 저장한다. 취소하면 빈 값. */
    private Optional<Path> outputFolder() {
        if (settings.outputFolder().isPresent()) {
            return settings.outputFolder();
        }
        DirectoryChooser chooser = new DirectoryChooser();
        chooser.setTitle("출력 폴더 선택 (설정에 저장됩니다)");
        File chosen = chooser.showDialog(stage);
        if (chosen == null) {
            return Optional.empty();
        }
        Path folder = chosen.toPath().toAbsolutePath().normalize();
        if (save(settings.withOutputFolder(folder))) {
            log("출력 폴더: " + folder + " (설정에 저장했습니다)");
        }
        return Optional.of(folder); // 저장하지 못했어도 이번 변환에는 쓴다
    }

    /** 탐색기에서 출력 폴더를 연다. 일본어 등 유니코드 경로도 열리도록 URI가 아닌 파일 경로로 연다. */
    private void openOutputFolder() {
        Optional<Path> folder = settings.outputFolder();
        if (folder.isEmpty()) {
            log("출력 폴더를 아직 정하지 않았습니다. [설정]에서 고르거나 [변환]을 누르세요.");
            return;
        }
        if (!Files.isDirectory(folder.get())) {
            log("출력 폴더가 아직 없습니다. 변환하면 만들어집니다: " + folder.get());
            return;
        }
        if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
            log("이 환경에서는 폴더를 열 수 없습니다: " + folder.get());
            return;
        }
        Thread thread = new Thread(() -> {
            try {
                Desktop.getDesktop().open(folder.get().toFile());
            } catch (IOException | RuntimeException e) {
                Platform.runLater(() -> log("출력 폴더를 열지 못했습니다: " + e));
            }
        }, "bms2mania-open-folder");
        thread.setDaemon(true);
        thread.start();
    }

    /**
     * 작업을 백그라운드 스레드에서 실행한다.
     * 그동안 진행 막대와 상태 글자를 보여 주고 스캔·폴더 관리·변환·표 동기화를 막는다.
     * 끝나면 JavaFX 스레드에서 {@code done}을, 실패하면 {@code failed}를 부른다.
     */
    private <T> void runInBackground(Task<T> task, Consumer<T> done, Consumer<Throwable> failed) {
        busy.set(true);
        status.textProperty().bind(task.messageProperty());
        progress.progressProperty().bind(task.progressProperty());
        progress.setVisible(true);
        task.setOnSucceeded(event -> {
            finish();
            done.accept(task.getValue());
        });
        task.setOnFailed(event -> {
            finish();
            failed.accept(task.getException());
        });
        start(task);
    }

    private static void start(Task<?> task) {
        Thread thread = new Thread(task, "bms2mania-background");
        thread.setDaemon(true); // 창을 닫으면 작업도 끝낸다
        thread.start();
    }

    private void finish() {
        status.textProperty().unbind();
        status.setText("");
        progress.progressProperty().unbind();
        progress.setVisible(false);
        busy.set(false);
    }

    /** 폴더 목록이 바뀌어 저장했으면 바로 다시 스캔한다. */
    private void manageFolders() {
        Optional<List<Path>> chosen = FolderDialog.show(stage, settings.bmsFolders());
        chosen.ifPresent(list -> {
            List<Path> before = settings.bmsFolders();
            if (save(new AppSettings(list, settings.outputFolder(), settings.ffmpeg()))) {
                log("BMS 폴더 " + settings.bmsFolders().size() + "개를 저장했습니다.");
                settings.bmsFolders().forEach(folder -> log("  " + FolderDialog.describe(folder)));
                if (!settings.bmsFolders().equals(before)) {
                    rescan();
                }
            }
            showFolderCount();
        });
    }

    /** 설정을 저장하고, ffmpeg 경로가 바뀌었으면 다시 검사한다. */
    private void editSettings() {
        SettingsDialog.show(stage, settings).ifPresent(changed -> {
            Optional<Path> before = settings.ffmpeg();
            if (save(changed)) {
                log("출력 폴더: " + settings.outputFolder().map(Path::toString).orElse("(정하지 않음)"));
                log("ffmpeg: " + settings.ffmpeg().map(Path::toString).orElse("(PATH에서 찾음)"));
                if (!settings.ffmpeg().equals(before)) {
                    checkFfmpeg();
                }
            }
        });
    }

    /**
     * 설정의 ffmpeg를 백그라운드에서 검사한다. 다른 버튼은 막지 않는다.
     * 끝나기 전에 다시 부르면 마지막 검사의 결과만 쓴다.
     */
    private void checkFfmpeg() {
        long request = ++ffmpegRequest;
        Optional<Path> configured = settings.ffmpeg();
        ffmpegStatus.set(null);
        Thread.ofVirtual().name("bms2mania-ffmpeg").start(() -> {
            FfmpegStatus checked = FfmpegStatus.check(configured);
            Platform.runLater(() -> {
                if (request != ffmpegRequest) {
                    return;
                }
                ffmpegStatus.set(checked);
                log(checked.describe());
                if (!checked.ready()) {
                    log(FfmpegStatus.HINT);
                }
            });
        });
    }

    /** ffmpeg 검사를 마쳤고 쓸 수 있는지. */
    private BooleanBinding ffmpegReady() {
        return Bindings.createBooleanBinding(() -> ffmpegStatus.get() != null && ffmpegStatus.get().ready(),
                ffmpegStatus);
    }

    /** ffmpeg 검사를 마쳤는데 쓸 수 없는지. */
    private BooleanBinding ffmpegMissing() {
        return Bindings.createBooleanBinding(() -> ffmpegStatus.get() != null && !ffmpegStatus.get().ready(),
                ffmpegStatus);
    }

    /** 오른쪽 칸에 보일 ffmpeg 상태. */
    private String ffmpegText() {
        FfmpegStatus checked = ffmpegStatus.get();
        if (checked == null) {
            return "ffmpeg 확인 중…";
        }
        return checked.ready() ? checked.describe() : checked.describe() + "\n" + FfmpegStatus.HINT;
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
