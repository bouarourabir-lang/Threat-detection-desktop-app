package Controller;

import AnalyseMessage.MessageAnalyzer;
import Concurrency.AnalysisManager;
import Concurrency.AnalysisProgress;
import Data.AnalysisStatus;
import Data.InputItem;
import UI.ResultsPane;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Connects the JavaFX interface to the multi-threaded backend (AnalysisManager).
 *
 * - startAnalysis(): submits all items to a new thread pool and returns immediately.
 * - A Timeline (every 100 ms, on the FX thread) reads the AnalysisProgress of every task
 *   and updates the progress rows, so the UI never blocks and never waits for a task.
 * - cancelAnalysis(): cancels the pending/running tasks from a short background thread.
 *
 * All public methods must be called on the JavaFX Application Thread.
 */
public class MainController {

    private static final int POLL_MILLIS = 100;

    // AnalysisTask sets the status ERROR just before the error message:
    // wait a few ticks for the message before showing the row

    private final ResultsPane resultsPane;
    private final Timeline poller;

    private AnalysisManager manager;
    private List<AnalysisProgress> progressList = new ArrayList<>();
    private boolean[] rowShown = new boolean[0];

    private boolean running = false;
    private boolean cancelRequested = false;
    private long startNanos;

    private Consumer<Boolean> onRunningChanged;

    public MainController(ResultsPane resultsPane) {

        if (resultsPane == null) {
            throw new IllegalArgumentException("ResultsPane cannot be null");
        }

        this.resultsPane = resultsPane;

        this.poller = new Timeline(new KeyFrame(Duration.millis(POLL_MILLIS), e -> poll()));
        this.poller.setCycleCount(Animation.INDEFINITE);
    }

    // Called with true when a batch starts and false when it is finished (used to enable/disable buttons)
    public void setOnRunningChanged(Consumer<Boolean> listener) {
        this.onRunningChanged = listener;
    }

    public boolean isRunning() {
        return running;
    }

    // ------------------------------------------------------------------ start

    public void startAnalysis(List<InputItem> items, int poolSize) {

        if (running || items == null || items.isEmpty()) {
            return;
        }

        manager = new AnalysisManager(Math.max(1, poolSize));

        try {
            // returns immediately: the tasks run in the thread pool
            progressList = manager.submitTasks(new ArrayList<>(items));
        } catch (RuntimeException ex) {
            AnalysisManager failedManager = manager;
            manager = null;

            Thread cleanup = new Thread(failedManager::shutdownNow, "failed-analysis-cleanup");
            cleanup.setDaemon(true);
            cleanup.start();

            throw ex;
        }

        rowShown = new boolean[progressList.size()];
        cancelRequested = false;
        running = true;
        startNanos = System.nanoTime();

        resultsPane.startBatch(progressList, manager.getPoolSize());
        notifyRunning(true);

        poller.playFromStart();
    }

    // ----------------------------------------------------------------- cancel

    // Non-blocking: the UI is updated at once, the tasks stop a moment later
    public void cancelAnalysis() {

        if (!running || cancelRequested) {
            return;
        }

        cancelRequested = true;
        resultsPane.setCancelling();

        final AnalysisManager current = manager;

        Thread canceller = new Thread(current::cancelAllTasks, "cancel-worker");
        canceller.setDaemon(true);
        canceller.start();
    }

    // Cancels one item only (AnalysisManager.cancelTask), also non-blocking
    public void cancelItem(int index) {

        if (!running || cancelRequested || manager == null || index < 0 || index >= progressList.size()) {
            return;
        }

        final AnalysisManager current = manager;
        final AnalysisProgress target = progressList.get(index);

        Thread canceller = new Thread(() -> current.cancelTask(target), "cancel-item-worker");
        canceller.setDaemon(true);
        canceller.start();
    }

    // ---------------------------------------------------------------- polling

    private void poll() {

        if (!running) {
            poller.stop();
            return;
        }

        long elapsed = elapsedMillis();

        // 1) update all progress bars from the real task states
        resultsPane.refreshProgress(elapsed);

        // 2) add the result row of every task that just finished
        boolean allFinished = true;

        for (int i = 0; i < progressList.size(); i++) {

            AnalysisProgress progress = progressList.get(i);
            AnalysisStatus status = progress.getStatus();

            if (!isFinished(status)) {
                allFinished = false;
                continue;
            }

            if (rowShown[i]) {
                continue;
            }

            resultsPane.addItemResult(i + 1, progress);
            rowShown[i] = true;
        }

        // 3) everything is done
        if (allFinished) {
            finish(elapsed);
        }
    }

    private void finish(long elapsed) {

        poller.stop();
        running = false;

        boolean anyCancelled = false;

        for (AnalysisProgress progress : progressList) {
            if (progress.getStatus() == AnalysisStatus.CANCELLED) {
                anyCancelled = true;
            }
        }

        resultsPane.refreshProgress(elapsed);
        resultsPane.finishBatch(anyCancelled);

        // shutdown() may wait up to 5 s, so never call it on the FX thread
        final AnalysisManager finished = manager;
        manager = null;

        if (finished != null) {
            Thread closer = new Thread(finished::shutdown, "pool-shutdown");
            closer.setDaemon(true);
            closer.start();
        }

        notifyRunning(false);
    }

    // --------------------------------------------------------------- shutdown

    // Call when the application closes
    public void shutdown() {

        poller.stop();

        boolean wasIdle = !running;
        running = false;

        if (manager != null) {

            AnalysisManager currentManager = manager;

            Thread shutdownThread = new Thread(currentManager::shutdownNow, "shutdown-worker");

            shutdownThread.setDaemon(true);
            shutdownThread.start();
        }

        // closing the AI model while a task still uses it is unsafe, so only close it when idle
        if (wasIdle) {
            try {
                MessageAnalyzer.closeSemanticAnalyzer();
            } catch (RuntimeException ignored) {
                // closing at exit: nothing useful to do
            }
        }
    }

    // ---------------------------------------------------------------- helpers

    private long elapsedMillis() {
        return (System.nanoTime() - startNanos) / 1_000_000L;
    }

    private static boolean isFinished(AnalysisStatus status) {
        return status == AnalysisStatus.COMPLETED
                || status == AnalysisStatus.ERROR
                || status == AnalysisStatus.CANCELLED;
    }

    private void notifyRunning(boolean value) {
        if (onRunningChanged != null) {
            onRunningChanged.accept(value);
        }
    }
}
