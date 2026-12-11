package UI;

import Controller.MainController;
import javafx.animation.FadeTransition;
import javafx.application.Application;
import javafx.util.Duration;
import javafx.geometry.Pos;

import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.input.Dragboard;
import javafx.scene.input.TransferMode;
import javafx.stage.Stage;
import javafx.stage.FileChooser;

import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import Data.InputItem;
import Data.InputType;
import Csv.CsvParserService;
import Concurrency.AnalysisTask;


public class InputPane extends Application {
    private MainController controller;
    private static final long MAX_CSV_SIZE = 20L * 1024 * 1024;

    private boolean validateCsvFile(File file) {

        if (file == null) {
            return false;
        }

        if (!file.getName().toLowerCase().endsWith(".csv")) {
            Alert alert = new Alert(Alert.AlertType.WARNING);
            alert.setTitle("Invalid File");
            alert.setHeaderText("Invalid file format");
            alert.setContentText("Please select a CSV file.");
            alert.showAndWait();
            return false;
        }

        if (file.length() > MAX_CSV_SIZE) {
            Alert alert = new Alert(Alert.AlertType.WARNING);
            alert.setTitle("File Too Large");
            alert.setHeaderText("CSV file is too large");
            alert.setContentText("CSV file must not exceed 20 MB.");
            alert.showAndWait();
            return false;
        }

        return true;
    }
    @Override
    public void start(Stage stage) {

        List<TextField> urlFields = new ArrayList<>();
        List<TextArea> messageFields = new ArrayList<>();
        File[] selectedCSV = new File[1];

        // Scene root (gets the ".root" style class, used for light/dark theme)
        BorderPane appRoot = new BorderPane();

        // Page content
        VBox page = new VBox(18);
        page.getStyleClass().add("page");

        // ===== Results card (hidden until the first analysis) =====
        ResultsPane resultsPane = new ResultsPane();
        VBox resultsLayout = resultsPane.getResultsLayout();
        resultsLayout.setVisible(false);
        resultsLayout.setManaged(false);

        controller = new MainController(resultsPane);

        // ===== Header =====
        Label welcome = new Label("Welcome back!");
        welcome.getStyleClass().add("welcome-title");

        Label welcomeSub = new Label("Stay secure, stay safe.");
        welcomeSub.getStyleClass().add("welcome-subtitle");

        VBox welcomeBox = new VBox(2, welcome, welcomeSub);

        Button themeBtn = new Button("Dark mode", Icons.create(Icons.MOON, 14));
        themeBtn.getStyleClass().add("header-pill");
        themeBtn.setOnAction(e -> {
            if (appRoot.getStyleClass().contains("dark")) {
                appRoot.getStyleClass().remove("dark");
                themeBtn.setText("Dark mode");
                themeBtn.setGraphic(Icons.create(Icons.MOON, 14));
            } else {
                appRoot.getStyleClass().add("dark");
                themeBtn.setText("Light mode");
                themeBtn.setGraphic(Icons.create(Icons.SUN, 14));
            }
        });

        HBox actions = new HBox(10, themeBtn);
        actions.setAlignment(Pos.CENTER_RIGHT);

        Region headerSpacer = new Region();
        HBox.setHgrow(headerSpacer, Priority.ALWAYS);

        HBox header = new HBox(10, welcomeBox, headerSpacer, actions);
        header.setAlignment(Pos.CENTER_LEFT);

        // ===== Tabs =====
        ToggleGroup group = new ToggleGroup();

        ToggleButton urlTab = new ToggleButton("URL", Icons.create(Icons.LINK, 16));
        ToggleButton mesTab = new ToggleButton("Message", Icons.create(Icons.MAIL, 16));
        ToggleButton csvTab = new ToggleButton("CSV File", Icons.create(Icons.FILE, 16));

        for (ToggleButton t : new ToggleButton[]{urlTab, mesTab, csvTab}) {
            t.setToggleGroup(group);
            t.getStyleClass().add("tab-toggle");
            t.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(t, Priority.ALWAYS);
        }

        // A tab can't be deselected
        group.selectedToggleProperty().addListener((obs, oldT, newT) -> {
            if (newT == null && oldT != null) {
                oldT.setSelected(true);
            }
        });

        HBox tabsBox = new HBox(10, urlTab, mesTab, csvTab);

        // ===== URL section =====
        VBox urlFieldsBox = new VBox(10);

        Runnable addUrlField = () -> {
            TextField urlField = new TextField();
            urlField.setPromptText("Enter URL here...");
            urlFieldsBox.getChildren().add(urlField);
            urlFields.add(urlField);
        };
        addUrlField.run();

        Button addUrl = new Button("+ Add URL");
        addUrl.getStyleClass().add("secondary-button");
        addUrl.setOnAction(e -> addUrlField.run());

        VBox urlBox = new VBox(10, urlFieldsBox, addUrl);

        // ===== Message section =====
        VBox mesFieldsBox = new VBox(10);

        Runnable addMesField = () -> {
            TextArea mesArea = new TextArea();
            mesArea.setPromptText("Enter Message here...");
            mesArea.setPrefRowCount(4);
            mesFieldsBox.getChildren().add(mesArea);
            messageFields.add(mesArea);
        };
        addMesField.run();

        Button addMes = new Button("+ Add Message");
        addMes.getStyleClass().add("secondary-button");
        addMes.setOnAction(e -> addMesField.run());

        VBox mesBox = new VBox(10, mesFieldsBox, addMes);

        // ===== CSV section =====
        Label dropTitle = new Label("Drag & drop your file here");
        dropTitle.getStyleClass().add("drop-zone-title");

        Label dropHint = new Label("Supports .csv files up to 20 MB");
        dropHint.getStyleClass().add("drop-zone-hint");

        Button browseCSV = new Button("Browse files");
        browseCSV.getStyleClass().add("secondary-button");

        VBox dropZone = new VBox(8, Icons.create(Icons.UPLOAD, 30), dropTitle, dropHint, browseCSV);
        dropZone.getStyleClass().add("drop-zone");
        dropZone.setAlignment(Pos.CENTER);

        // Selected file chip
        StackPane fileIconBox = new StackPane(Icons.create(Icons.FILE, 16, "icon-white"));
        fileIconBox.getStyleClass().add("file-icon-box");

        Label fileName = new Label();
        fileName.getStyleClass().add("file-name");

        Label fileMeta = new Label();
        fileMeta.getStyleClass().add("file-meta");

        VBox fileInfo = new VBox(2, fileName, fileMeta);

        Region chipSpacer = new Region();
        HBox.setHgrow(chipSpacer, Priority.ALWAYS);

        Button removeBtn = new Button("Remove", Icons.create(Icons.CLOSE, 10));
        removeBtn.getStyleClass().add("link-button");

        HBox fileChip = new HBox(12, fileIconBox, fileInfo, chipSpacer, removeBtn);
        fileChip.getStyleClass().add("file-chip");
        fileChip.setAlignment(Pos.CENTER_LEFT);

        VBox csvBox = new VBox(12, dropZone, fileChip);

        Consumer<File> setCsv = f -> {
            selectedCSV[0] = f;
            boolean has = f != null;

            if (has) {
                fileName.setText(f.getName());
                fileMeta.setText(Math.max(1, f.length() / 1024) + " KB");
            }

            dropZone.setVisible(!has);
            dropZone.setManaged(!has);
            fileChip.setVisible(has);
            fileChip.setManaged(has);
        };
        setCsv.accept(null);

        removeBtn.setOnAction(e -> setCsv.accept(null));

        browseCSV.setOnAction(e -> {

            FileChooser fileChooser = new FileChooser();

            fileChooser.setTitle("Select CSV File");

            fileChooser.getExtensionFilters().add(
                    new FileChooser.ExtensionFilter("CSV Files", "*.csv")
            );

            File chosen = fileChooser.showOpenDialog(stage);
            if (chosen != null) {
                setCsv.accept(chosen);
            }
        });

        // Drag & drop a CSV file
        dropZone.setOnDragOver(ev -> {
            if (ev.getDragboard().hasFiles()) {
                ev.acceptTransferModes(TransferMode.COPY);
            }
            ev.consume();
        });

        dropZone.setOnDragDropped(ev -> {
            Dragboard db = ev.getDragboard();
            boolean ok = false;

            if (db.hasFiles()) {
                File f = db.getFiles().get(0);
                if (f.getName().toLowerCase().endsWith(".csv")) {
                    setCsv.accept(f);
                    ok = true;
                }
            }

            ev.setDropCompleted(ok);
            ev.consume();
        });

        // ===== Show only the selected section =====
        Consumer<Node> showOnly = target -> {
            for (Node n : new Node[]{urlBox, mesBox, csvBox}) {
                boolean on = (n == target);
                n.setVisible(on);
                n.setManaged(on);
            }
        };

        urlTab.setOnAction(e -> showOnly.accept(urlBox));
        mesTab.setOnAction(e -> showOnly.accept(mesBox));
        csvTab.setOnAction(e -> showOnly.accept(csvBox));

        urlTab.setSelected(true);
        showOnly.accept(urlBox);


        // ===== Analyze button =====
        Button analyze = new Button("Analyze Threat  \u203A", Icons.create(Icons.SEARCH, 16));
        analyze.getStyleClass().add("analyze-button");
        analyze.setMaxWidth(Double.MAX_VALUE);

        controller.setOnRunningChanged(running -> {
            analyze.setDisable(running);
        });

        resultsPane.getCancelButton().setOnAction(e -> controller.cancelAnalysis());
        resultsPane.setOnCancelItem(index -> controller.cancelItem(index));

        analyze.setOnAction(e -> {

            List<InputItem> items = new ArrayList<>();

            // Collect URLs
            for (TextField field : urlFields) {

                String url = field.getText();

                if (url != null && !url.trim().isEmpty()) {
                    items.add(new InputItem(InputType.URL, url));
                }
            }

            // Collect Messages
            for (TextArea area : messageFields) {

                String message = area.getText();

                if (message != null && !message.trim().isEmpty()) {
                    items.add(new InputItem(InputType.MESSAGE, message));
                }
            }

            // Collect CSV data
// Collect CSV data
            if (selectedCSV[0] != null) {

                if (!validateCsvFile(selectedCSV[0])) {
                    return;
                }

                try {
                    CsvParserService csvParser = new CsvParserService();

                    List<InputItem> csvItems =
                            csvParser.parseCsv(selectedCSV[0].getAbsolutePath());

                    items.addAll(csvItems);

                    List<String> csvErrors = csvParser.getErrors();

                    if (!csvErrors.isEmpty()) {
                        Alert alert = new Alert(Alert.AlertType.WARNING);
                        alert.setTitle("CSV Warnings");
                        alert.setHeaderText("Some rows could not be read");
                        alert.setContentText(String.join("\n", csvErrors));
                        alert.showAndWait();
                    }

                } catch (IOException ex) {
                    Alert alert = new Alert(Alert.AlertType.ERROR);
                    alert.setTitle("CSV Error");
                    alert.setHeaderText("Cannot read CSV file");
                    alert.setContentText(ex.getMessage());
                    alert.showAndWait();
                    return;
                }
            }
            if (items.isEmpty()) {
                Alert alert = new Alert(Alert.AlertType.WARNING);
                alert.setTitle("No Input");
                alert.setHeaderText("No data to analyze");
                alert.setContentText("Please enter data or select a CSV file.");
                alert.showAndWait();
                return;
            }

            // Show Results
            resultsLayout.setVisible(true);
            resultsLayout.setManaged(true);

            // Non-blocking: the tasks run in the thread pool, the controller updates the progress rows
// Enable slow mode internally for testing
            AnalysisTask.TEST_DELAY_MS = 5000;

// Start concurrent analysis
            int poolSize = Math.max(2, Runtime.getRuntime().availableProcessors());
            controller.startAnalysis(items, poolSize);
            // Clear the inputs so the next analysis only contains new data
            setCsv.accept(null);

            urlFields.clear();
            urlFieldsBox.getChildren().clear();
            addUrlField.run();

            messageFields.clear();
            mesFieldsBox.getChildren().clear();
            addMesField.run();

        });

        // ===== Inputs card =====
        Label inputsTitle = new Label("Inputs");
        inputsTitle.getStyleClass().add("card-title");

        Label inputsSub = new Label("Enter a URL, message or upload a file to analyze");
        inputsSub.getStyleClass().add("card-subtitle");

        HBox inputsHeader = new HBox(12,
                Icons.create(Icons.SHIELD, 22, "icon-white"),
                new VBox(2, inputsTitle, inputsSub));
        inputsHeader.setAlignment(Pos.CENTER_LEFT);
        inputsHeader.getStyleClass().add("card-header");

        VBox inputsBody = new VBox(14, tabsBox, urlBox, mesBox, csvBox, analyze);        inputsBody.getStyleClass().add("card-body");
        VBox inputsCard = new VBox(inputsHeader, inputsBody);
        inputsCard.getStyleClass().add("card");

        // ===== Assemble =====
        page.getChildren().addAll(header, inputsCard, resultsLayout);

        ScrollPane scroll = new ScrollPane(page);
        scroll.setFitToWidth(true);

        // First screen = Welcome. "Get Started" switches to the main screen (same window)
        WelcomePane welcomePane = new WelcomePane(() -> {
            scroll.setOpacity(0);
            appRoot.setCenter(scroll);

            FadeTransition fade = new FadeTransition(Duration.millis(350), scroll);
            fade.setFromValue(0);
            fade.setToValue(1);
            fade.play();
        });
        appRoot.setCenter(welcomePane.getView());

        Scene scene = new Scene(appRoot, 1000, 720);
        scene.getStylesheets().add(getClass().getResource("/style.css").toExternalForm());

        stage.setScene(scene);
        stage.setMinWidth(780);
        stage.setMinHeight(560);
        stage.setTitle("Security Analyzer");
        stage.show();
    }

    // Window closed: stop the thread pool so the application can exit
    @Override
    public void stop() {
        if (controller != null) {
            controller.shutdown();
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}

