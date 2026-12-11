package UI;

import Concurrency.AnalysisProgress;
import Data.AnalysisStatus;
import Data.ThreatResult;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;


public class ResultsPane {

    // Row layout: 0=#, 1=input, 2=risk, 3=status, 4=date, 5=description, 6=type
    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private TableView<ObservableList<String>> table;

    private ProgressPane progressPane;

    private VBox resultsLayout;
    private Label totalBadge;


    public ResultsPane() {

        // Create Root (card)
        VBox root = new VBox();
        root.getStyleClass().add("card");
        resultsLayout = root;

        // ===== Card header =====
        Label title = new Label("Analysis Results");
        title.getStyleClass().add("card-title");

        Label subtitle = new Label("Threat detection results and details");
        subtitle.getStyleClass().add("card-subtitle");

        VBox titles = new VBox(2, title, subtitle);

        totalBadge = new Label("Total: 0");
        totalBadge.getStyleClass().add("total-badge");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox header = new HBox(12, Icons.create(Icons.CHART, 20, "icon-white"), titles, spacer, totalBadge);
        header.setAlignment(Pos.CENTER_LEFT);
        header.getStyleClass().add("card-header");

        // ===== Table =====
        table = new TableView<>();
        table.setItems(FXCollections.observableArrayList());
        table.getStyleClass().add("results-table");
        table.setFixedCellSize(40);
        table.setMinHeight(130);
        table.prefHeightProperty().bind(Bindings.size(table.getItems()).multiply(40).add(50));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setPlaceholder(new Label("No results yet"));

        // Create Columns
        TableColumn<ObservableList<String>, String> numColumn = new TableColumn<>("#");
        TableColumn<ObservableList<String>, String> inputColumn = new TableColumn<>("Input");
        TableColumn<ObservableList<String>, String> riskColumn = new TableColumn<>("Risk Level");
        TableColumn<ObservableList<String>, String> statusColumn = new TableColumn<>("Status");
        TableColumn<ObservableList<String>, String> dateColumn = new TableColumn<>("Date");
        TableColumn<ObservableList<String>, String> actionColumn = new TableColumn<>("Action");

        // Connect Columns to Data
        numColumn.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().get(0)));
        inputColumn.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().get(1)));
        riskColumn.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().get(2)));
        statusColumn.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().get(3)));
        dateColumn.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().get(4)));
        actionColumn.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().get(5)));

        // Column widths (relative, the table fills the card)
        numColumn.setPrefWidth(50);
        inputColumn.setPrefWidth(300);
        riskColumn.setPrefWidth(130);
        statusColumn.setPrefWidth(170);
        dateColumn.setPrefWidth(150);
        actionColumn.setPrefWidth(100);

        inputColumn.setStyle("-fx-font-weight: bold;");

        for (TableColumn<ObservableList<String>, String> c : java.util.List.of(
                numColumn, inputColumn, riskColumn, statusColumn, dateColumn, actionColumn)) {
            c.setSortable(false);
            c.setReorderable(false);
        }

        // Risk badge
        riskColumn.setCellFactory(col -> new TableCell<ObservableList<String>, String>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                setText(null);
                if (empty || item == null) {
                    setGraphic(null);
                    return;
                }
                Circle dot = new Circle(3);
                dot.getStyleClass().add("dot");

                Label badge = new Label(item, dot);
                badge.getStyleClass().addAll("badge", riskClass(item));
                setGraphic(badge);
            }
        });

        // Status (icon + text)
        statusColumn.setCellFactory(col -> new TableCell<ObservableList<String>, String>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                setText(null);
                if (empty || item == null) {
                    setGraphic(null);
                    return;
                }
                Node icon;
                String css;
                if ("Threat Detected".equals(item)) {
                    icon = Icons.create(Icons.WARNING, 13);
                    css = "status-threat";

                } else if ("Suspicious".equals(item)) {
                    icon = Icons.create(Icons.WARNING, 13);
                    css = "status-suspicious";

                } else if ("Failed".equals(item)) {
                    icon = Icons.create(Icons.CLOSE, 13);
                    css = "status-failed";

                } else if ("Cancelled".equals(item)) {
                    icon = Icons.create(Icons.CLOSE, 13);
                    css = "status-cancelled";

                } else if ("Unverified".equals(item)) {
                    icon = Icons.create(Icons.WARNING, 13);
                    css = "status-unverified";

                } else {
                    icon = Icons.create(Icons.CHECK, 13);
                    css = "status-ok";
                }
                Label label = new Label(item, icon);
                label.getStyleClass().addAll("status", css);
                setGraphic(label);
            }
        });

        // View button
        actionColumn.setCellFactory(col -> new TableCell<ObservableList<String>, String>() {
            private final Button view = new Button("View", Icons.create(Icons.EYE, 12));

            {
                view.getStyleClass().add("view-button");
                view.setOnAction(e -> {
                    int i = getIndex();
                    if (i >= 0 && i < getTableView().getItems().size()) {
                        showDetails(getTableView().getItems().get(i));
                    }
                });
            }

            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                setText(null);
                setGraphic(empty ? null : view);
            }
        });

        // Add Columns
        table.getColumns().addAll(numColumn, inputColumn, riskColumn, statusColumn, dateColumn, actionColumn);

        VBox.setMargin(table, new Insets(0, 8, 0, 8));

        // Create ProgressPane (overall bar + one row per URL / message + Cancel)
        progressPane = new ProgressPane();

        // Add Components to Root
        root.getChildren().addAll(header, progressPane.getProgressLayout(), table);
    }

    // Risk text -> css class
    private static String riskClass(String risk) {
        String r = risk == null ? "" : risk.toLowerCase();

        if (r.contains("high") || r.contains("critical") || r.contains("danger")
                || r.contains("malicious") || r.contains("unsafe")) {
            return "risk-high";
        }
        if (r.contains("medium") || r.contains("moderate") || r.contains("suspicious")) {
            return "risk-medium";
        }
        if (r.contains("low") || r.contains("safe")) {
            return "risk-low";
        }
        return "risk-unverified";
    }

    private static String resolveStatus(String risk, String status) {

        if (status != null && status.equalsIgnoreCase("Failed")) {
            return "Failed";
        }

        if (status != null && status.equalsIgnoreCase("Cancelled")) {
            return "Cancelled";
        }

        String riskType = riskClass(risk);

        if (riskType.equals("risk-high")) {
            return "Threat Detected";
        }

        if (riskType.equals("risk-medium")) {
            return "Suspicious";
        }

        if (riskType.equals("risk-low")) {
            return "Verified";
        }

        return "Unverified";
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }

    // Runs now if we are already on the FX thread, otherwise later on it
    private static void runFx(Runnable action) {
        if (Platform.isFxApplicationThread()) {
            action.run();
        } else {
            Platform.runLater(action);
        }
    }

    private void showDetails(ObservableList<String> row) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("Analysis Details");
        alert.setHeaderText("Result #" + row.get(0));
        alert.setContentText(
                "Type: " + row.get(6) + "\n"
                        + "Input: " + row.get(1) + "\n"
                        + "Risk level: " + row.get(2) + "\n"
                        + "Status: " + row.get(3) + "\n"
                        + "Date: " + row.get(4) + "\n\n"
                        + "Description:\n" + row.get(5));
        alert.getDialogPane().setMinWidth(480);
        alert.showAndWait();
    }

    // ------------------------------------------------------------------
    // API used by MainController (Sprint 2)
    // ------------------------------------------------------------------

    // Start a new batch: one progress row per item
    public void startBatch(List<AnalysisProgress> items, int poolSize) {
        runFx(() -> {
            table.getItems().clear();
            totalBadge.setText("Total: " + items.size());
            progressPane.startBatch(items, poolSize);
        });
    }

    // Refresh all progress bars from the real task states
    public void refreshProgress(long elapsedMillis) {
        runFx(() -> progressPane.refresh(elapsedMillis));
    }

    // The user pressed Cancel: show it immediately
    public void setCancelling() {
        runFx(() -> progressPane.setCancelling());
    }

    // Every task reached a final state
    public void finishBatch(boolean cancelled) {
        runFx(() -> progressPane.finish(cancelled));
    }

    public void setOnCancelItem(java.util.function.IntConsumer handler) {
        progressPane.setOnCancelItem(handler);
    }

    public Button getCancelButton() {
        return progressPane.getCancelButton();
    }

    // Add the result row of a finished task (completed, failed or cancelled).
    // index = position of the item in the batch (1-based), so rows stay in input order
    // even though the tasks finish in any order.
    public void addItemResult(int index, AnalysisProgress progress) {
        runFx(() -> {

            AnalysisStatus state = progress.getStatus();
            ThreatResult result = progress.getResult();

            String type = progress.getItem().getType().toString();
            String content = progress.getItem().getContent();
            String risk;
            String description;
            String status;

            if (state == AnalysisStatus.COMPLETED && result != null) {

                content = result.getInput();
                risk = result.getLevel();
                description = result.getDescription();
                status = "Completed";

            } else if (state == AnalysisStatus.CANCELLED) {

                risk = "Unverified";
                description = "Cancelled by the user.";
                status = "Cancelled";

            } else if (state == AnalysisStatus.ERROR) {

                String error = progress.getErrorMessage();
                risk = "Unverified";
                description = error == null ? "Analysis failed." : error;
                status = "Failed";

            } else {

                risk = "Unverified";
                description = "Analysis result is unavailable.";
                status = "Unverified";
            }
            insertRow(index, type, content, risk, description, status);
        });
    }

    private void insertRow(int index, String type, String content, String risk,
                           String description, String status) {

        ObservableList<String> row = FXCollections.observableArrayList(
                String.valueOf(index),
                nz(content),
                nz(risk),
                resolveStatus(risk, status),
                LocalDateTime.now().format(DATE_FORMAT),
                nz(description),
                nz(type));

        // keep the table sorted by input position
        ObservableList<ObservableList<String>> rows = table.getItems();
        int position = rows.size();

        for (int i = 0; i < rows.size(); i++) {
            if (Integer.parseInt(rows.get(i).get(0)) > index) {
                position = i;
                break;
            }
        }

        rows.add(position, row);
    }

    public VBox getResultsLayout() {
        return resultsLayout;
    }

}
