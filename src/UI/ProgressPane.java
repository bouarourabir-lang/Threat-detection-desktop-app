package UI;

import Concurrency.AnalysisProgress;
import Data.AnalysisStatus;
import Data.InputType;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.OverrunStyle;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;

/**
 * Real-time progress of one analysis batch:
 * an overall bar, one row (bar + status + worker thread) for every URL / message,
 * and the Cancel button.
 *
 * All methods must be called on the JavaFX Application Thread
 * (MainController calls them from a Timeline).
 */
public class ProgressPane {

    // Very large CSV files: only the first rows get their own progress row
    private static final int MAX_VISIBLE_ROWS = 200;
    private static final double ROW_HEIGHT = 38;
    private static final double MAX_ROWS_HEIGHT = 230;

    private final VBox progressLayout;
    private final Label analysisLabel;
    private final Button cancelButton;
    private final ProgressBar overallBar;
    private final Label progressLabel;
    private final Label statsLabel;
    private final ScrollPane rowsScroll;
    private final VBox rowsBox;
    private final Label rowsHint;

    private final List<ItemRow> rows = new ArrayList<>();
    private List<AnalysisProgress> items = new ArrayList<>();
    private IntConsumer onCancelItem;

    public ProgressPane() {

        // ===== Title + Cancel =====
        analysisLabel = new Label("Waiting for analysis...");
        analysisLabel.getStyleClass().add("progress-title");

        cancelButton = new Button("Cancel All", Icons.create(Icons.CLOSE, 11));        cancelButton.getStyleClass().add("cancel-button");
        cancelButton.setVisible(false);
        cancelButton.setManaged(false);

        Region topSpacer = new Region();
        HBox.setHgrow(topSpacer, Priority.ALWAYS);

        HBox top = new HBox(10, analysisLabel, topSpacer, cancelButton);
        top.setAlignment(Pos.CENTER_LEFT);

        // ===== Overall progress =====
        overallBar = new ProgressBar(0);
        overallBar.setMaxWidth(Double.MAX_VALUE);
        overallBar.getStyleClass().add("analysis-progress");

        progressLabel = new Label("Progress: 0%");
        progressLabel.getStyleClass().add("progress-text");

        statsLabel = new Label("");
        statsLabel.getStyleClass().add("progress-text");

        Region statsSpacer = new Region();
        HBox.setHgrow(statsSpacer, Priority.ALWAYS);

        HBox stats = new HBox(10, progressLabel, statsSpacer, statsLabel);
        stats.setAlignment(Pos.CENTER_LEFT);

        // ===== One row per item =====
        rowsBox = new VBox();

        rowsScroll = new ScrollPane(rowsBox);
        rowsScroll.setFitToWidth(true);
        rowsScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        rowsScroll.setVisible(false);
        rowsScroll.setManaged(false);

        rowsHint = new Label("");
        rowsHint.getStyleClass().add("progress-text");
        rowsHint.setVisible(false);
        rowsHint.setManaged(false);

        progressLayout = new VBox(8, top, overallBar, stats, rowsScroll, rowsHint);
        progressLayout.getStyleClass().add("progress-box");
    }

    // ---------------------------------------------------------------- batch

    /** Builds one progress row for every item of the new batch. */
    public void startBatch(List<AnalysisProgress> batch, int poolSize) {

        items = new ArrayList<>(batch);

        rows.clear();
        rowsBox.getChildren().clear();

        int shown = Math.min(items.size(), MAX_VISIBLE_ROWS);

        for (int i = 0; i < shown; i++) {
            ItemRow row = new ItemRow(i + 1, items.get(i), this::cancelItem);
            rows.add(row);
            rowsBox.getChildren().add(row.root);
        }

        boolean hasRows = shown > 0;
        rowsScroll.setPrefHeight(Math.min(shown * ROW_HEIGHT + 4, MAX_ROWS_HEIGHT));
        rowsScroll.setVisible(hasRows);
        rowsScroll.setManaged(hasRows);

        boolean tooMany = items.size() > MAX_VISIBLE_ROWS;
        rowsHint.setText("Showing the first " + MAX_VISIBLE_ROWS + " of " + items.size()
                + " items. The overall progress covers all of them.");
        rowsHint.setVisible(tooMany);
        rowsHint.setManaged(tooMany);

        analysisLabel.setText("Analyzing " + items.size() + (items.size() == 1 ? " item" : " items")
                + "  \u00B7  " + poolSize + (poolSize == 1 ? " thread" : " threads"));

        overallBar.setProgress(0);
        progressLabel.setText("Progress: 0%");
        statsLabel.setText("");

        cancelButton.setText("Cancel All");
        cancelButton.setDisable(false);
        cancelButton.setVisible(true);
        cancelButton.setManaged(true);

        refresh(0);
    }

    /** Reads the state of every task and updates the bars. Cheap enough to call every 100 ms. */
    public void refresh(long elapsedMillis) {

        int completed = 0;
        int failed = 0;
        int cancelled = 0;
        int running = 0;
        int pending = 0;
        double sum = 0;

        for (int i = 0; i < items.size(); i++) {

            AnalysisProgress p = items.get(i);

            // one consistent read of the task state
            AnalysisStatus status = p.getStatus();
            double value = p.getProgress();

            switch (status) {
                case COMPLETED:
                    completed++;
                    sum += 1.0;
                    break;
                case ERROR:
                    failed++;
                    sum += 1.0;
                    break;
                case CANCELLED:
                    cancelled++;
                    break;
                case RUNNING:
                    running++;
                    sum += value;
                    break;
                default:
                    pending++;
                    break;
            }

            if (i < rows.size()) {
                rows.get(i).update(status, value);            }
        }

        int total = items.size();
        double overall = total == 0 ? 0 : sum / total;

        overallBar.setProgress(overall);
        progressLabel.setText("Progress: " + Math.round(overall * 100) + "%");

        List<String> parts = new ArrayList<>();
        parts.add((completed + failed) + " / " + total + " done");
        if (running > 0) parts.add(running + " running");
        if (pending > 0) parts.add(pending + " pending");
        if (failed > 0) parts.add(failed + " failed");
        if (cancelled > 0) parts.add(cancelled + " cancelled");
        parts.add(String.format(Locale.ROOT, "%.1f s", elapsedMillis / 1000.0));

        statsLabel.setText(String.join("  \u00B7  ", parts));
    }

    /** Immediate feedback after the user pressed Cancel (the tasks stop a moment later). */
    public void setCancelling() {
        cancelButton.setDisable(true);
        cancelButton.setText("Cancelling...");
        analysisLabel.setText("Cancelling...");
    }

    /** Called once every task reached a final state. */
    public void finish(boolean cancelled) {
        cancelButton.setVisible(false);
        cancelButton.setManaged(false);
        analysisLabel.setText(cancelled ? "Analysis Cancelled" : "All Analysis Completed");
    }

    /** Called with the 0-based index of the item whose small cancel button was pressed. */
    public void setOnCancelItem(IntConsumer handler) {
        this.onCancelItem = handler;
    }

    private void cancelItem(int index) {
        if (onCancelItem != null) {
            onCancelItem.accept(index);
        }
    }

    public Button getCancelButton() {
        return cancelButton;
    }

    public VBox getProgressLayout() {
        return progressLayout;
    }

    // ------------------------------------------------------------ one row

    private static class ItemRow {

        private final HBox root;
        private final ProgressBar bar;
        private final Label percent;
        private final Label state;
        private final Button cancel;

        private AnalysisStatus lastStatus = null;
        private double lastValue = -1;

        ItemRow(int index, AnalysisProgress task, IntConsumer onCancel) {

            boolean isUrl = task.getItem().getType() == InputType.URL;
            String text = task.getItem().getContent().replaceAll("\\s+", " ");

            Label indexLabel = new Label("#" + index);
            indexLabel.getStyleClass().add("item-index");
            indexLabel.setMinWidth(34);

            Label type = new Label(isUrl ? "URL" : "Message",
                    Icons.create(isUrl ? Icons.LINK : Icons.MAIL, 13));
            type.getStyleClass().add("item-type");
            type.setMinWidth(78);

            Label content = new Label(text);
            content.getStyleClass().add("item-content");
            content.setTextOverrun(OverrunStyle.ELLIPSIS);
            content.setMinWidth(0);
            content.setMaxWidth(Double.MAX_VALUE);
            content.setTooltip(new Tooltip(text));
            HBox.setHgrow(content, Priority.ALWAYS);

            bar = new ProgressBar(0);
            bar.getStyleClass().add("item-bar");
            bar.setPrefWidth(170);
            bar.setMinWidth(120);
            bar.setPrefHeight(8);

            percent = new Label("0%");
            percent.getStyleClass().add("item-percent");
            percent.setMinWidth(38);

            state = new Label("Pending");
            state.getStyleClass().add("state-chip");
            state.setMinWidth(80);

            // cancels only this item (pending or running)
            cancel = new Button("Cancel", Icons.create(Icons.CLOSE, 9));
            cancel.setMinWidth(Region.USE_PREF_SIZE);
            cancel.getStyleClass().add("item-cancel");
            cancel.setTooltip(new Tooltip("Cancel this item"));
            cancel.setOnAction(e -> {
                cancel.setDisable(true);
                cancel.setText("Cancelling...");
                onCancel.accept(index - 1);
            });
            root = new HBox(10, indexLabel, type, content, bar, percent, cancel, state);            root.setAlignment(Pos.CENTER_LEFT);
            root.setMinHeight(ROW_HEIGHT);
            root.setPrefHeight(ROW_HEIGHT);
            root.getStyleClass().add("item-row");
        }

        void update(AnalysisStatus status, double value){
            // a finished task always shows a full bar, except a cancelled one
            double shown = status == AnalysisStatus.COMPLETED || status == AnalysisStatus.ERROR
                    ? 1.0 : value;

            if (shown != lastValue) {
                bar.setProgress(shown);
                percent.setText(Math.round(shown * 100) + "%");
                lastValue = shown;
            }

            if (status != lastStatus) {
                root.getStyleClass().removeAll("row-pending", "row-running",
                        "row-completed", "row-cancelled", "row-error");

                String css;
                String label;

                switch (status) {
                    case RUNNING:
                        css = "row-running";
                        label = "Running";
                        break;
                    case COMPLETED:
                        css = "row-completed";
                        label = "Completed";
                        break;
                    case CANCELLED:
                        css = "row-cancelled";
                        label = "Cancelled";
                        break;
                    case ERROR:
                        css = "row-error";
                        label = "Error";
                        break;
                    default:
                        css = "row-pending";
                        label = "Pending";
                        break;
                }

                root.getStyleClass().add(css);
                state.setText(label);
                cancel.setDisable(status != AnalysisStatus.PENDING && status != AnalysisStatus.RUNNING);
                lastStatus = status;
            }

        }
    }
}
