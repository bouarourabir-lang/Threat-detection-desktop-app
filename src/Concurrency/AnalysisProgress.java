package Concurrency;

import Data.AnalysisStatus;
import Data.InputItem;
import Data.ThreatResult;
import java.util.concurrent.atomic.AtomicBoolean;

public class AnalysisProgress {

    private final InputItem item;
    private AnalysisStatus status;
    private double progress; // 0.0 to 1.0
    private ThreatResult result;
    private String errorMessage;
    private String workerThreadName;

    private final AtomicBoolean cancelRequested = new AtomicBoolean(false);

    public AnalysisProgress(InputItem item) {
        if (item == null) {
            throw new IllegalArgumentException("InputItem cannot be null");
        }
        this.item = item;
        this.status = AnalysisStatus.PENDING;
        this.progress = 0.0;
        this.workerThreadName = "Not assigned yet";
    }

    public InputItem getItem() {
        return item;
    }

    public synchronized AnalysisStatus getStatus() {
        return status;
    }

    public synchronized void setStatus(AnalysisStatus newStatus) {

        if (newStatus == null) {
            return;
        }

        if (this.status == AnalysisStatus.CANCELLED || this.status == AnalysisStatus.COMPLETED
                || this.status == AnalysisStatus.ERROR) {
            return;
        }

        this.status = newStatus;
    }

    public synchronized boolean requestCancel() {

        if (this.status == AnalysisStatus.COMPLETED
                || this.status == AnalysisStatus.ERROR
                || this.status == AnalysisStatus.CANCELLED) {
            return false;
        }

        cancelRequested.set(true);
        this.status = AnalysisStatus.CANCELLED;

        return true;
    }

    public boolean isCancelRequested() {
        return cancelRequested.get();
    }

    public synchronized double getProgress() {
        return progress;
    }

    public synchronized void setProgress(double progress) {

        if (status == AnalysisStatus.CANCELLED || status == AnalysisStatus.COMPLETED || status == AnalysisStatus.ERROR) {
            return;
        }

        this.progress = Math.max(0.0, Math.min(1.0, progress));
    }

    public synchronized ThreatResult getResult() {
        return result;
    }

    public synchronized void setResult(ThreatResult result) {

        if (!cancelRequested.get()
                && status != AnalysisStatus.ERROR
                && status != AnalysisStatus.CANCELLED
                && status != AnalysisStatus.COMPLETED) {

            this.result = result;
        }
    }

    public synchronized String getErrorMessage() {
        return errorMessage;
    }

    public synchronized void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    public synchronized String getWorkerThreadName() {
        return workerThreadName;
    }

    public synchronized void setWorkerThreadName(String workerThreadName) {
        this.workerThreadName = workerThreadName;
    }

    @Override
    public synchronized String toString() {
        return String.format("[%s] %s | Progress: %.0f%% | Thread: %s",
                status, item.getContent(), progress * 100, workerThreadName);
    }
}