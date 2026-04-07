package com.ella.hfes.hidden;

import com.ella.hfes.account.Account;
import com.ella.hfes.transfer.TransactionProcessor;
import com.ella.hfes.transfer.TransferService;
import com.ella.hfes.transfer.TransferService.TransferRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Timeout;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Hidden grader tests — run with `mvn test -Dtest=com.ella.hfes.hidden.AllTests`
 * Tests concurrent transfers that expose the deadlock bug.
 */
class AllTests {

    // --- Deadlock detection tests ---

    @Test
    @DisplayName("100 concurrent transfers between 4 accounts should complete without deadlock")
    @Timeout(10)
    void concurrentTransfers_shouldNotDeadlock() throws Exception {
        TransferService service = new TransferService();
        service.addAccount(new Account("A", "Alice", 10000.0));
        service.addAccount(new Account("B", "Bob", 10000.0));
        service.addAccount(new Account("C", "Charlie", 10000.0));
        service.addAccount(new Account("D", "Diana", 10000.0));

        List<TransferRequest> transfers = new ArrayList<>();
        String[] ids = {"A", "B", "C", "D"};

        // Create transfers in all directions — some will deadlock without the fix
        for (int i = 0; i < 100; i++) {
            String from = ids[i % 4];
            String to = ids[(i + 1) % 4];
            transfers.add(new TransferRequest(from, to, 10.0));
        }

        // This will timeout (fail) if deadlock occurs
        List<TransactionProcessor.TransferResult> results =
                service.executeBatch(transfers, 8);

        assertNotNull(results);
        assertEquals(100, results.size());
    }

    @Test
    @DisplayName("Bidirectional transfers A↔B should not deadlock")
    @Timeout(10)
    void bidirectionalTransfers_shouldNotDeadlock() throws Exception {
        Account a = new Account("A", "Alice", 100000.0);
        Account b = new Account("B", "Bob", 100000.0);
        TransactionProcessor processor = new TransactionProcessor();

        ExecutorService executor = Executors.newFixedThreadPool(4);
        List<Future<?>> futures = new ArrayList<>();
        AtomicInteger completed = new AtomicInteger(0);

        // Thread group 1: A → B
        for (int t = 0; t < 2; t++) {
            futures.add(executor.submit(() -> {
                for (int i = 0; i < 200; i++) {
                    processor.transfer(a, b, 1.0);
                    completed.incrementAndGet();
                }
            }));
        }

        // Thread group 2: B → A (opposite direction — triggers deadlock without fix)
        for (int t = 0; t < 2; t++) {
            futures.add(executor.submit(() -> {
                for (int i = 0; i < 200; i++) {
                    processor.transfer(b, a, 1.0);
                    completed.incrementAndGet();
                }
            }));
        }

        for (Future<?> f : futures) {
            f.get(10, TimeUnit.SECONDS); // Will throw TimeoutException on deadlock
        }
        executor.shutdown();

        assertEquals(800, completed.get(),
                "All 800 transfers should complete without deadlock");
    }

    @Test
    @DisplayName("Total balance should be preserved after concurrent transfers")
    @Timeout(10)
    void concurrentTransfers_shouldPreserveTotalBalance() throws Exception {
        TransferService service = new TransferService();
        service.addAccount(new Account("A", "Alice", 5000.0));
        service.addAccount(new Account("B", "Bob", 5000.0));
        service.addAccount(new Account("C", "Charlie", 5000.0));
        service.addAccount(new Account("D", "Diana", 5000.0));

        double expectedTotal = service.getTotalBalance();

        List<TransferRequest> transfers = new ArrayList<>();
        String[] ids = {"A", "B", "C", "D"};

        for (int i = 0; i < 200; i++) {
            String from = ids[i % 4];
            String to = ids[(i * 3 + 1) % 4];
            if (!from.equals(to)) {
                transfers.add(new TransferRequest(from, to, 5.0));
            }
        }

        service.executeBatch(transfers, 8);

        assertEquals(expectedTotal, service.getTotalBalance(), 0.01,
                "Total balance across all accounts should remain constant");
    }

    @Test
    @DisplayName("No lost updates: concurrent deposits and withdrawals should be consistent")
    @Timeout(10)
    void concurrentTransfers_noLostUpdates() throws Exception {
        Account a = new Account("A", "Alice", 50000.0);
        Account b = new Account("B", "Bob", 50000.0);
        TransactionProcessor processor = new TransactionProcessor();

        double expectedTotal = a.getBalance() + b.getBalance();
        int transferCount = 500;
        double amount = 10.0;

        ExecutorService executor = Executors.newFixedThreadPool(4);
        List<Future<?>> futures = new ArrayList<>();

        // Equal number of transfers in both directions with same amount
        for (int i = 0; i < transferCount; i++) {
            futures.add(executor.submit(() -> processor.transfer(a, b, amount)));
            futures.add(executor.submit(() -> processor.transfer(b, a, amount)));
        }

        for (Future<?> f : futures) f.get(10, TimeUnit.SECONDS);
        executor.shutdown();

        double actualTotal = a.getBalance() + b.getBalance();
        assertEquals(expectedTotal, actualTotal, 0.01,
                "No money should be created or destroyed");
    }

    @Test
    @DisplayName("Rapid transfers between 3 accounts in circular pattern should not deadlock")
    @Timeout(10)
    void circularTransfers_shouldNotDeadlock() throws Exception {
        Account a = new Account("A", "Alice", 100000.0);
        Account b = new Account("B", "Bob", 100000.0);
        Account c = new Account("C", "Charlie", 100000.0);
        TransactionProcessor processor = new TransactionProcessor();

        ExecutorService executor = Executors.newFixedThreadPool(3);
        List<Future<?>> futures = new ArrayList<>();

        // A → B
        futures.add(executor.submit(() -> {
            for (int i = 0; i < 300; i++) processor.transfer(a, b, 1.0);
        }));
        // B → C
        futures.add(executor.submit(() -> {
            for (int i = 0; i < 300; i++) processor.transfer(b, c, 1.0);
        }));
        // C → A (completes the circle)
        futures.add(executor.submit(() -> {
            for (int i = 0; i < 300; i++) processor.transfer(c, a, 1.0);
        }));

        for (Future<?> f : futures) f.get(10, TimeUnit.SECONDS);
        executor.shutdown();

        double total = a.getBalance() + b.getBalance() + c.getBalance();
        assertEquals(300000.0, total, 0.01);
    }

    @Test
    @DisplayName("TransferService batch with opposing transfers should complete")
    @Timeout(10)
    void transferService_batchWithOpposingTransfers_shouldComplete() {
        TransferService service = new TransferService();
        service.addAccount(new Account("X", "Xavier", 10000.0));
        service.addAccount(new Account("Y", "Yara", 10000.0));

        List<TransferRequest> transfers = new ArrayList<>();
        for (int i = 0; i < 50; i++) {
            transfers.add(new TransferRequest("X", "Y", 10.0));
            transfers.add(new TransferRequest("Y", "X", 10.0));
        }

        List<TransactionProcessor.TransferResult> results =
                service.executeBatch(transfers, 4);

        long successful = results.stream().filter(TransactionProcessor.TransferResult::success).count();
        assertTrue(successful > 0, "Some transfers should succeed");
        assertEquals(20000.0, service.getTotalBalance(), 0.01);
    }

    @Test
    @DisplayName("Negative and zero transfers should be rejected")
    void invalidTransfers_shouldBeRejected() {
        Account a = new Account("A", "Alice", 1000.0);
        Account b = new Account("B", "Bob", 1000.0);
        TransactionProcessor processor = new TransactionProcessor();

        var result1 = processor.transfer(a, b, 0.0);
        assertFalse(result1.success());

        var result2 = processor.transfer(a, b, -50.0);
        assertFalse(result2.success());
    }

    @Test
    @DisplayName("High contention: many threads competing for same pair of accounts")
    @Timeout(15)
    void highContention_shouldNotDeadlock() throws Exception {
        Account a = new Account("A", "Alice", 1000000.0);
        Account b = new Account("B", "Bob", 1000000.0);
        TransactionProcessor processor = new TransactionProcessor();

        int threadCount = 20;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        List<Future<?>> futures = new ArrayList<>();
        AtomicInteger completedTransfers = new AtomicInteger(0);

        for (int t = 0; t < threadCount; t++) {
            final boolean forward = t % 2 == 0;
            futures.add(executor.submit(() -> {
                for (int i = 0; i < 100; i++) {
                    if (forward) {
                        processor.transfer(a, b, 1.0);
                    } else {
                        processor.transfer(b, a, 1.0);
                    }
                    completedTransfers.incrementAndGet();
                }
            }));
        }

        for (Future<?> f : futures) f.get(15, TimeUnit.SECONDS);
        executor.shutdown();

        assertEquals(threadCount * 100, completedTransfers.get(),
                "All transfers must complete under high contention");
    }
}
