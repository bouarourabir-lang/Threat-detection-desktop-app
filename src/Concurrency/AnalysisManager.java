package Concurrency;

import Csv.CsvParserService;
import Data.AnalysisStatus;
import Data.InputItem;
import Data.ThreatResult;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.Set;

public class AnalysisManager {

    private final ExecutorService executorService;
    private final int poolSize;


    private final List<ThreatResult> results;
    private final List<AnalysisProgress> progressList;
    private final Map<AnalysisProgress, Future<ThreatResult>> taskFutureMap;
    private final List<String> executionHistoryLog;


    private final AtomicInteger totalSubmittedCount = new AtomicInteger(0);
    private final AtomicInteger completedCount = new AtomicInteger(0);
    private final AtomicInteger cancelledCount = new AtomicInteger(0);
    private final AtomicInteger errorCount = new AtomicInteger(0);
    private final Set<AnalysisProgress> countedTasks = ConcurrentHashMap.newKeySet();
    private boolean batchSubmitted = false;

    private final Object lock = new Object();

    public AnalysisManager() {
        this(Math.max(2, Runtime.getRuntime().availableProcessors()));
    }

    public AnalysisManager(int poolSize) {
        if (poolSize <= 0) {
            throw new IllegalArgumentException("Pool size must be greater than 0");
        }
        this.poolSize = poolSize;
        this.executorService = Executors.newFixedThreadPool(poolSize);
        this.results = Collections.synchronizedList(new ArrayList<>());
        this.progressList = Collections.synchronizedList(new ArrayList<>());
        this.taskFutureMap = new ConcurrentHashMap<>();
        this.executionHistoryLog = Collections.synchronizedList(new ArrayList<>());
    }
    private boolean countCompletedOnce(AnalysisProgress progress) {
        if (countedTasks.add(progress)) {
            completedCount.incrementAndGet();
            return true;
        }
        return false;
    }

    private boolean countCancelledOnce(AnalysisProgress progress) {
        if (countedTasks.add(progress)) {
            cancelledCount.incrementAndGet();
            return true;
        }
        return false;
    }

    private boolean countErrorOnce(AnalysisProgress progress) {
        if (countedTasks.add(progress)) {
            errorCount.incrementAndGet();
            return true;
        }
        return false;
    }

    public List<AnalysisProgress> submitTasks(List<InputItem> items) {

        if (items == null) {
            throw new IllegalArgumentException("Input list cannot be null");
        }

        synchronized (lock) {

            if (batchSubmitted) {
                throw new IllegalStateException(
                        "This AnalysisManager already has a submitted batch."
                );
            }

            if (executorService.isShutdown()) {
                throw new IllegalStateException(
                        "Cannot submit tasks: ExecutorService is shut down."
                );
            }

            batchSubmitted = true;

            for (InputItem item : items) {

                AnalysisProgress progress = new AnalysisProgress(item);
                AnalysisTask task = new AnalysisTask(item, progress);

                progressList.add(progress);
                totalSubmittedCount.incrementAndGet();

                Future<ThreatResult> future = executorService.submit(() -> {

                    try {

                        ThreatResult res = task.call();

                        AnalysisStatus status = progress.getStatus();

                        if (res != null && status == AnalysisStatus.COMPLETED) {

                            results.add(res);
                            countCompletedOnce(progress);

                            logEvent("COMPLETED: " + item.getContent()
                                    + " | Score: " + res.getScore());

                        } else if (status == AnalysisStatus.CANCELLED) {

                            countCancelledOnce(progress);

                            logEvent("CANCELLED: " + item.getContent());

                        } else if (status == AnalysisStatus.ERROR) {

                            countErrorOnce(progress);

                            logEvent("ERROR: " + item.getContent());
                        }

                        return res;

                    } catch (CancellationException e) {

                        progress.requestCancel();
                        countCancelledOnce(progress);

                        logEvent("CANCELLED: " + item.getContent());

                        return null;

                    } catch (Exception e) {

                        if (progress.isCancelRequested()
                                || Thread.currentThread().isInterrupted()) {

                            progress.requestCancel();
                            countCancelledOnce(progress);

                            logEvent("CANCELLED during execution: "
                                    + item.getContent());

                        } else {

                            countErrorOnce(progress);

                            logEvent("ERROR: " + item.getContent()
                                    + " -> " + e.getMessage());
                        }

                        throw e;
                    }
                });

                taskFutureMap.put(progress, future);
            }

            return new ArrayList<>(progressList);
        }
    }


    public boolean cancelTask(AnalysisProgress progress) {

        if (progress == null) {
            return false;
        }

        Future<ThreatResult> future = taskFutureMap.get(progress);

        if (future == null) {
            return false;
        }

        boolean marked = progress.requestCancel();

        if (progress.getStatus() == AnalysisStatus.CANCELLED) {

            boolean counted = countCancelledOnce(progress);

            boolean futureCancelled = future.cancel(true);

            if (marked || counted || futureCancelled) {

                logEvent("USER CANCELLED TASK: "
                        + progress.getItem().getContent());

                return true;
            }
        }

        return false;
    }


    public void cancelAllTasks() {

        synchronized (lock) {

            int newlyCancelled = 0;

            for (Map.Entry<AnalysisProgress, Future<ThreatResult>> entry
                    : taskFutureMap.entrySet()) {

                AnalysisProgress progress = entry.getKey();
                Future<ThreatResult> future = entry.getValue();

                boolean marked = progress.requestCancel();

                if (progress.getStatus() == AnalysisStatus.CANCELLED) {

                    if (countCancelledOnce(progress)) {
                        newlyCancelled++;
                    }

                    future.cancel(true);
                }
            }

            if (newlyCancelled > 0) {

                logEvent("CANCEL ALL TRIGGERED: "
                        + newlyCancelled + " tasks cancelled.");
            }
        }
    }



    public List<ThreatResult> analyzeInputsConcurrently(List<InputItem> items) {
        submitTasks(items);
        List<Future<ThreatResult>> currentFutures;
        synchronized (lock) {
            currentFutures = new ArrayList<>(taskFutureMap.values());
        }

        for (Future<ThreatResult> future : currentFutures) {
            try {
                future.get();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                cancelAllTasks();
                break;
            } catch (CancellationException | ExecutionException ignored) {

            }
        }
        return getResults();
    }

    public List<ThreatResult> analyzeCsv(String filePath) throws IOException {
        CsvParserService csvParser = new CsvParserService();
        List<InputItem> items = csvParser.parseCsv(filePath);
        return analyzeInputsConcurrently(items);
    }
    private void logEvent(String message) {
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss.SSS"));
        executionHistoryLog.add("[" + timestamp + "] [" + Thread.currentThread().getName() + "] " + message);
    }

    public void shutdown() {
        executorService.shutdown();
        try {
            if (!executorService.awaitTermination(5, TimeUnit.SECONDS)) {
                executorService.shutdownNow();
            }
        } catch (InterruptedException e) {
            executorService.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    public void shutdownNow() {
        cancelAllTasks();
        executorService.shutdownNow();
    }


    public int getPoolSize() {
        return poolSize;
    }


    public List<ThreatResult> getResults() {
        synchronized (results) {
            return new ArrayList<>(results);
        }
    }

    public List<String> getExecutionHistoryLog() {
        synchronized (executionHistoryLog) {
            return new ArrayList<>(executionHistoryLog);
        }
    }

    public int getTotalSubmittedCount() { return totalSubmittedCount.get(); }
    public int getCompletedCount() { return completedCount.get(); }
    public int getCancelledCount() { return cancelledCount.get(); }
    public int getErrorCount() { return errorCount.get(); }
}