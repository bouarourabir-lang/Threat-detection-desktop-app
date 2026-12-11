package Concurrency;

import AnalyseMessage.MessageAnalyzer;
import AnalyseUrl.URLRiskScore;
import AnalyseUrl.URLValidation;
import Data.AnalysisStatus;
import Data.InputItem;
import Data.ThreatResult;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.concurrent.Callable;

public class AnalysisTask implements Callable<ThreatResult> {

    // TESTING ONLY: extra time (in ms) every task "works" before it finishes.
    // 0 = no delay (normal use). The UI "Slow mode" checkbox sets it, so the
    // progress bars and the Cancel buttons can be tried by hand.
    public static volatile long TEST_DELAY_MS = 0;

    private final InputItem item;
    private final AnalysisProgress progress;

    public AnalysisTask(InputItem item, AnalysisProgress progress) {
        if (item == null || progress == null) {
            throw new IllegalArgumentException("InputItem and AnalysisProgress cannot be null");
        }
        this.item = item;
        this.progress = progress;
    }

    public InputItem getItem() {
        return item;
    }

    public AnalysisProgress getProgress() {
        return progress;
    }

    private boolean isCancelled() {
        return Thread.currentThread().isInterrupted() || progress.getStatus() == AnalysisStatus.CANCELLED;
    }

    // Testing delay: moves the progress from 50% to 90% in small steps.
    // Returns false if the task was cancelled while waiting.
    private boolean simulateWork() {
        long total = TEST_DELAY_MS;
        if (total <= 0) {
            return true;
        }

        int steps = 20;
        long stepMs = Math.max(1, total / steps);

        for (int i = 1; i <= steps; i++) {
            try {
                Thread.sleep(stepMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            }
            if (isCancelled()) {
                return false;
            }
            progress.setProgress(0.5 + 0.4 * i / steps);
        }
        return true;
    }

    @Override
    public ThreatResult call() throws Exception {
        String threadName = Thread.currentThread().getName();
        progress.setWorkerThreadName(threadName);

        // Check for cancellation before starting
        if (isCancelled()) {
            progress.setStatus(AnalysisStatus.CANCELLED);
            return null;
        }

        try {
            progress.setStatus(AnalysisStatus.RUNNING);
            progress.setProgress(0.2);

            String content = item.getContent().trim();
            ThreatResult result;

            progress.setProgress(0.5);

            // Check for cancellation during execution
            if (isCancelled()) {
                progress.setStatus(AnalysisStatus.CANCELLED);
                return null;
            }

            // Testing delay (does nothing when TEST_DELAY_MS = 0)
            if (!simulateWork()) {
                progress.setStatus(AnalysisStatus.CANCELLED);
                return null;
            }

            switch (item.getType()) {
                case URL:
                    result = analyzeUrl(content);
                    break;

                case MESSAGE:
                    result = MessageAnalyzer.analyzeMessageResult(content);
                    break;

                default:
                    throw new IllegalArgumentException("Unknown input type: " + item.getType());
            }

            // Final check before saving the result
            if (isCancelled()) {
                progress.setStatus(AnalysisStatus.CANCELLED);
                return null;
            }

            progress.setResult(result);
            progress.setProgress(1.0);
            progress.setStatus(AnalysisStatus.COMPLETED);

            return result;

        } catch (Exception e) {

            if (isCancelled()) {

                progress.setStatus(AnalysisStatus.CANCELLED);

            } else {

                // Set the error message before changing the status.
                progress.setErrorMessage(
                        e.getMessage() != null
                                ? e.getMessage()
                                : "Unknown analysis error"
                );

                progress.setStatus(AnalysisStatus.ERROR);
            }

            throw e;
        }
    }

    private ThreatResult analyzeUrl(String url) {
        URLValidation validation = new URLValidation();

        if (!validation.validateURL(url)) {
            throw new IllegalArgumentException("Invalid URL: " + url);
        }

        try {
            URI uri = new URI(url);
            String scheme = uri.getScheme();
            String host = uri.getHost();
            String path = uri.getPath();

            URLRiskScore riskScore = new URLRiskScore();
            int score = riskScore.calculateScore(scheme, host, url, path);
            String level = riskScore.Risklevel(score);
            String description = riskScore.getDescription();

            return new ThreatResult(url, score, level, description);

        } catch (URISyntaxException e) {
            throw new IllegalArgumentException("Invalid URL format: " + url);
        }
    }
}

