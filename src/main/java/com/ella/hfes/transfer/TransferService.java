package com.ella.hfes.transfer;

import com.ella.hfes.account.Account;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.List;
import java.util.ArrayList;

/**
 * Orchestrates transfers between a set of accounts.
 * Provides a high-level API for executing transfers,
 * including batch transfers that run concurrently.
 */
public class TransferService {
    private final Map<String, Account> accounts = new HashMap<>();
    private final TransactionProcessor processor = new TransactionProcessor();

    public void addAccount(Account account) {
        accounts.put(account.getId(), account);
    }

    public Account getAccount(String id) {
        Account account = accounts.get(id);
        if (account == null) {
            throw new IllegalArgumentException("Account not found: " + id);
        }
        return account;
    }

    /**
     * Performs a single transfer between two accounts by ID.
     */
    public TransactionProcessor.TransferResult transfer(String fromId, String toId, double amount) {
        Account from = getAccount(fromId);
        Account to = getAccount(toId);
        return processor.transfer(from, to, amount);
    }

    /**
     * Executes a batch of transfers concurrently.
     * This is where the deadlock manifests: multiple threads transferring
     * between the same accounts in different directions.
     *
     * @param transfers list of transfers to execute concurrently
     * @param threadCount number of worker threads
     * @return list of results for each transfer
     */
    public List<TransactionProcessor.TransferResult> executeBatch(
            List<TransferRequest> transfers, int threadCount) {

        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        List<Future<TransactionProcessor.TransferResult>> futures = new ArrayList<>();

        for (TransferRequest req : transfers) {
            futures.add(executor.submit(() ->
                    transfer(req.fromId(), req.toId(), req.amount())));
        }

        List<TransactionProcessor.TransferResult> results = new ArrayList<>();
        for (Future<TransactionProcessor.TransferResult> future : futures) {
            try {
                results.add(future.get(5, TimeUnit.SECONDS));
            } catch (Exception e) {
                results.add(new TransactionProcessor.TransferResult(
                        false, "Transfer failed: " + e.getMessage()));
            }
        }

        executor.shutdown();
        return results;
    }

    /**
     * Returns the total balance across all accounts (should be constant if no external deposits/withdrawals).
     */
    public double getTotalBalance() {
        return accounts.values().stream()
                .mapToDouble(Account::getBalance)
                .sum();
    }

    /**
     * Request for a single transfer in a batch.
     */
    public record TransferRequest(String fromId, String toId, double amount) {}
}
