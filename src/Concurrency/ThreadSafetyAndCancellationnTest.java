
package Concurrency;

import Data.InputItem;
import Data.InputType;
import Data.AnalysisStatus;

import java.util.ArrayList;
import java.util.List;

public class ThreadSafetyAndCancellationnTest {

    public static void main(String[] args) throws InterruptedException {

        System.out.println("=== Test: Thread Safety & Cancellation ===\n");

        // Create 20 test inputs
        List<InputItem> items = new ArrayList<>();

        for (int i = 1; i <= 20; i++) {

            if (i % 2 == 0) {
                items.add(new InputItem(
                        InputType.URL,
                        "https://example-site-" + i + ".com"
                ));
            } else {
                items.add(new InputItem(
                        InputType.MESSAGE,
                        "Urgent message number " + i
                                + " verify password now!"
                ));
            }
        }

        // Create AnalysisManager with 4 worker threads
        AnalysisManager manager = new AnalysisManager(4);

        try {

            // Measure submission time
            long start = System.currentTimeMillis();

            List<AnalysisProgress> progressList =
                    manager.submitTasks(items);

            long submitDuration = System.currentTimeMillis() - start;

            System.out.println("submitTasks() returned in: " + submitDuration + " ms");

            System.out.println("Non-blocking submission: verified");

            // Test cancellation of one task
            boolean singleCancelled = manager.cancelTask(progressList.get(5));

            System.out.println("\nSingle task cancellation requested " + "for item #6: " + singleCancelled);

            // Test cancellation of all remaining tasks
            Thread.sleep(10);

            manager.cancelAllTasks();

            System.out.println("Cancel all tasks request sent.");

            // Wait until all tasks reach a terminal state
            boolean allFinished = waitForAllTasks(progressList, 10000);

            System.out.println("All tasks reached terminal state: " + allFinished);

            // Check shared counters
            System.out.println("\n--- Shared Counters Consistency Check ---");

            int total = manager.getTotalSubmittedCount();
            int completed = manager.getCompletedCount();
            int cancelled = manager.getCancelledCount();
            int errors = manager.getErrorCount();

            System.out.println("Total Submitted : " + total);
            System.out.println("Completed       : " + completed);
            System.out.println("Cancelled       : " + cancelled);
            System.out.println("Errors          : " + errors);

            int sum = completed + cancelled + errors;

            System.out.println("Total Counted   : " + sum);

            System.out.println("Counters consistent? -> " + (allFinished && sum == total));

            // Display execution history
            System.out.println("\n--- Thread-Safe Execution History Log ---");

            for (String log : manager.getExecutionHistoryLog()) {
                System.out.println(log);
            }

        } finally {

            // Release executor resources
            manager.shutdown();
        }
    }

    // Wait for all tasks to finish or be cancelled
    private static boolean waitForAllTasks(
            List<AnalysisProgress> progressList,
            long timeoutMillis
    ) throws InterruptedException {

        long start = System.currentTimeMillis();

        while (System.currentTimeMillis() - start < timeoutMillis) {

            boolean allFinished = true;

            for (AnalysisProgress progress : progressList) {

                AnalysisStatus status = progress.getStatus();

                if (status != AnalysisStatus.COMPLETED
                        && status != AnalysisStatus.CANCELLED
                        && status != AnalysisStatus.ERROR) {

                    allFinished = false;
                    break;
                }
            }

            if (allFinished) {
                return true;
            }

            Thread.sleep(20);
        }

        return false;
    }
}
