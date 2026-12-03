# Evidence: Student 1 (Retaj), EvidenceLockerV1

Evidence types (section 2.3): **Coding** (my class and methods, with excerpts) and **Testing** (5 real runs with screenshots).

## 1. Code excerpts and what each does

All from `scenario-a-evidence-locker/EvidenceLockerV1.java`.

### 1.1 The shared resource: one evidence item (lines 57–64)

```java
static class Evidence {
    final String id;
    final String name;
    Status status = Status.AVAILABLE;
    String holder = null;
    final List<CustodyEntry> custodyLog = new ArrayList<>();
```

Every investigator thread reads and writes these fields. Each item owns its own custody log, so Version 2 can protect the item and its log with one lock per item.

### 1.2 The race: check-then-act without a lock (lines 77–87)

```java
boolean tryCheckOut(String investigator) throws InterruptedException {
    if (status == Status.AVAILABLE) {        // CHECK
        Thread.sleep(CHECK_ACT_WINDOW_MS);   // check->act window
        status = Status.CHECKED_OUT;         // ACT
        holder = investigator;               // last writer wins
        appendCustody(new CustodyEntry("OUT", investigator));
        recordRealCheckout(investigator);    // instrumentation
        return true;
    }
    return false;
}
```

Two threads can both pass the `if` before either of them sets `CHECKED_OUT`. The sleep widens this existing window so the race shows up reliably.

### 1.3 Start gate and join (lines 147, 200, 201)

```java
startGate.await();                 // in each investigator: wait for the signal
startGate.countDown();             // in main: release all investigators at once
for (Thread t : threads) t.join(); // in main: wait for all before the summary
```

Without the gate, threads start one by one and rarely overlap. Without `join()`, the summary could be printed while threads are still writing.

### 1.4 Detecting the anomaly in code (lines 108–117)

```java
void recordRealCheckout(String investigator) {
    realHolderNames.add(investigator);
    int holdersNow = realHolderCount.incrementAndGet();
    if (holdersNow > 1) {
        doubleCheckouts.incrementAndGet();
        System.out.println("!! ANOMALY [double checkout] " + id + ...);
    }
}
```

This counts who physically has the item. A count above 1 proves the same item was checked out twice. `AtomicInteger` keeps the count itself correct. It is instrumentation, not the fix.

### 1.5 Checking the chain of custody (lines 167–182)

`countChainBreaks` walks each item's log and counts every place where an `OUT` is not followed by an `IN` from the same investigator.

## 2. Screenshots to take

Take them in a terminal in `scenario-a-evidence-locker/`, with the window wide enough that lines don't wrap.

| # | Command | What must be visible |
|---|---|---|
| S1 | `javac EvidenceLockerV1.java && java EvidenceLockerV1` (top of the output) | the header line with the parameters, and at least one `!! ANOMALY [double checkout] E-0x ... held by 2 investigators at once: [Investigator-a, Investigator-b]` line next to the two matching `checked out E-0x` lines |
| S2 | same run, scroll a little | at least one `!! ANOMALY [wrong holder] ... record says holder=... but Investigator-x is returning it` line |
| S3 | same run, the end of the output | the full `===== SUMMARY =====` block: the 3 per-item lines, the `first log entries: [OUT by ..., OUT by ..., IN by ..., IN by ...]` lines, A1–A4, `TOTAL ANOMALIES` and `RESULT: RACE CONDITION DETECTED` |
| S4 | `for i in 1 2 3 4 5; do java EvidenceLockerV1 \| grep -E "A1\|A3\|TOTAL"; done` | 5 runs side by side, showing A1 > 0 every time (A3 may be 0) |
| S5 (optional) | run until a summary shows `lost 1` or more in the `[A3]` line | proof that custody entries can be lost |

Each screenshot needs one or two sentences of interpretation in the report (images alone are not accepted). Your screenshots will show different numbers from the saved runs, because every run is scheduled differently. Quote the numbers from your own screenshot.
