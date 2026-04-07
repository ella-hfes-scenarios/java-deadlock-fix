package com.ella.hfes.transfer;

import com.ella.hfes.account.Account;

/**
 * Processes money transfers between accounts using synchronized blocks.
 *
 * BUG: Acquires locks on accounts in the order they are passed as arguments.
 * When Thread 1 transfers A→B and Thread 2 transfers B→A simultaneously,
 * Thread 1 locks A then waits for B, while Thread 2 locks B then waits for A.
 * This is a classic deadlock.
 *
 * The fix is to always acquire locks in a consistent order (e.g., by account ID).
 */
public class TransactionProcessor {

    /**
     * Transfers money from one account to another.
     * Uses synchronized blocks to ensure thread safety.
     *
     * BUG: Lock ordering depends on parameter order, not a deterministic property
     * of the accounts. This causes deadlock when two threads transfer between
     * the same accounts in opposite directions.
     */
    public TransferResult transfer(Account from, Account to, double amount) {
        if (from == to) {
            return new TransferResult(false, "Cannot transfer to same account");
        }
        if (amount <= 0) {
            return new TransferResult(false, "Transfer amount must be positive");
        }

        // BUG: Lock ordering is from → to (parameter order)
        // Thread 1: transfer(A, B) locks A then B
        // Thread 2: transfer(B, A) locks B then A
        // → DEADLOCK
        synchronized (from) {
            synchronized (to) {
                if (from.getBalance() < amount) {
                    return new TransferResult(false,
                            "Insufficient funds in account " + from.getId());
                }

                from.withdraw(amount);
                to.deposit(amount);

                return new TransferResult(true,
                        "Transferred " + amount + " from " + from.getId() +
                        " to " + to.getId());
            }
        }
    }

    /**
     * Result of a transfer operation.
     */
    public record TransferResult(boolean success, String message) {}
}
