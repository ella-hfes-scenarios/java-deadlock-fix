package com.ella.hfes.visible;

import com.ella.hfes.account.Account;
import com.ella.hfes.account.InsufficientFundsException;
import com.ella.hfes.transfer.TransactionProcessor;
import com.ella.hfes.transfer.TransferService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Basic single-threaded transfer tests — run with `mvn test`
 */
class TransferTest {
    private TransferService service;

    @BeforeEach
    void setUp() {
        service = new TransferService();
        service.addAccount(new Account("A", "Alice", 1000.0));
        service.addAccount(new Account("B", "Bob", 1000.0));
        service.addAccount(new Account("C", "Charlie", 500.0));
    }

    @Test
    void shouldTransferBetweenAccounts() {
        var result = service.transfer("A", "B", 200.0);

        assertTrue(result.success());
        assertEquals(800.0, service.getAccount("A").getBalance());
        assertEquals(1200.0, service.getAccount("B").getBalance());
    }

    @Test
    void shouldRejectTransferWithInsufficientFunds() {
        var result = service.transfer("C", "A", 600.0);

        assertFalse(result.success());
        assertTrue(result.message().contains("Insufficient funds"));
    }

    @Test
    void shouldRejectTransferToSameAccount() {
        var result = service.transfer("A", "A", 100.0);
        assertFalse(result.success());
    }

    @Test
    void shouldPreserveTotalBalance() {
        double totalBefore = service.getTotalBalance();

        service.transfer("A", "B", 300.0);
        service.transfer("B", "C", 150.0);

        assertEquals(totalBefore, service.getTotalBalance(), 0.01);
    }
}
