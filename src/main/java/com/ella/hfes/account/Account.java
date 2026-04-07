package com.ella.hfes.account;

/**
 * Represents a bank account with a balance.
 * Used as a lock target for synchronized transfers.
 */
public class Account {
    private final String id;
    private final String ownerName;
    private double balance;

    public Account(String id, String ownerName, double initialBalance) {
        this.id = id;
        this.ownerName = ownerName;
        this.balance = initialBalance;
    }

    public String getId() { return id; }
    public String getOwnerName() { return ownerName; }

    public double getBalance() { return balance; }

    public void deposit(double amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("Deposit amount must be positive");
        }
        this.balance += amount;
    }

    public void withdraw(double amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("Withdrawal amount must be positive");
        }
        if (amount > balance) {
            throw new InsufficientFundsException(
                    "Cannot withdraw " + amount + " from account " + id +
                    " (balance: " + balance + ")");
        }
        this.balance -= amount;
    }

    @Override
    public String toString() {
        return "Account{id='" + id + "', owner='" + ownerName + "', balance=" + balance + "}";
    }
}
