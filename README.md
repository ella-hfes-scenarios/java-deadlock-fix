# Java Debugging: Deadlock in Transaction Processor

## Problem

The `TransactionProcessor` handles money transfers between accounts. It works perfectly in single-threaded tests, but in production with concurrent users, the service occasionally **freezes completely** — no transfers complete, no errors are thrown, the threads just stop responding.

Thread dumps show all worker threads are in `BLOCKED` state, waiting to acquire locks on `Account` objects. This is a classic **deadlock**.

## Your Task

1. **Identify the deadlock condition**: Understand why two threads can permanently block each other.
2. **Fix the lock ordering**: Ensure locks are always acquired in a consistent, deterministic order regardless of which direction the transfer goes.
3. **Verify correctness**: Transfers must still be atomic — no money can be created or destroyed.

## Project Structure

```
src/main/java/com/ella/hfes/
  account/    - Account model with balance operations
  transfer/   - TransactionProcessor (deadlock bug) and TransferService (orchestration)
```

## Running Tests

```bash
mvn test -q          # Run visible tests (single-threaded, will pass)
```

## Hint

Think about what happens when:
- Thread 1 executes `transfer(accountA, accountB, 100)`
- Thread 2 executes `transfer(accountB, accountA, 50)`
- Both threads run simultaneously

## Constraints

- Do not change the `Account` class
- Transfers must remain atomic (withdraw + deposit must happen together)
- The total balance across all accounts must always be preserved
- All existing tests must continue to pass
