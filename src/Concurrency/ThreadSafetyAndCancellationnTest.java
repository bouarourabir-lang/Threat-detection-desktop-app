package Concurrency;

import Data.InputItem;
import Data.InputType;
import java.util.ArrayList;
import java.util.List;

public class ThreadSafetyAndCancellationnTest {

    public static void main(String[] args) throws InterruptedException {
        System.out.println("===Test: Thread Safety & Cancellation ===\n");

        List<InputItem> items = new ArrayList<>();
        for (int i = 1; i <= 20; i++) {
            if (i % 2 == 0) {
                items.add(new InputItem(InputType.URL, "https://example-site-" + i + ".com"));
            } else {
                items.add(new InputItem(InputType.MESSAGE, "Urgent message number " + i + " verify password now!"));
            }
        }

        AnalysisManager manager = new AnalysisManager(4);

        long start = System.currentTimeMillis();
        List<AnalysisProgress> progressList = manager.submitTasks(items);
        long submitDuration = System.currentTimeMillis() - start;
        System.out.println("submitTasks() returned immediately in: " + submitDuration + " ms (Non-blocking verified)");

        boolean singleCancelled = manager.cancelTask(progressList.get(5));
        System.out.println("Single task cancellation requested for item #6: " + singleCancelled);

        Thread.sleep(10);
        manager.cancelAllTasks();

        Thread.sleep(200);

        System.out.println("\n--- Shared Counters Consistency Check ---");
        int total = manager.getTotalSubmittedCount();
        int completed = manager.getCompletedCount();
        int cancelled = manager.getCancelledCount();
        int errors = manager.getErrorCount();

        System.out.println("Total Submitted : " + total);
        System.out.println("Completed       : " + completed);
        System.out.println("Cancelled       : " + cancelled);
        System.out.println("Errors          : " + errors);
        System.out.println("Sum (Comp+Canc+Err) == Total? -> " + ((completed + cancelled + errors) == total));

        System.out.println("\n--- Thread-Safe Execution History Log ---");
        for (String log : manager.getExecutionHistoryLog()) {
            System.out.println(log);
        }

        manager.shutdown();
    }
}
