# Cover Page

**Course:** Parallel Computing
**Project title:** Java Multithreading & Synchronization: Evidence Locker and Operating Rooms
**Instructor:** Dr. Ohoud Alzahrani
**Section:** [SECTION NUMBER]
**Submission date:** [DATE]

| # | Name | University ID |
|---|------|---------------|
| 1 | Retaj [FULL NAME] | [ID] |
| 2 | [STUDENT 2 NAME] | [ID] |
| 3 | [STUDENT 3 NAME] | [ID] |
| 4 | [STUDENT 4 NAME] | [ID] |
| 5 | [STUDENT 5 NAME] | [ID] |

---

# Scenario A: Evidence Locker

## Problem description

A police evidence locker stores physical evidence for open cases. Investigators check items out for analysis (ballistics, lab work, fingerprint comparison) and return them afterwards. Each item has a **Chain of Custody**: a written record of every person who held it, in order. A court accepts the evidence only if that chain is complete and shows exactly one holder at any moment. A gap, a missing entry or two people "holding" the same item at once lets the defence argue the evidence could have been swapped or contaminated, and the evidence can be excluded.

In our program several investigators work at the same time, so the locker is a shared resource accessed concurrently.

**Threads.** 6 investigator threads, named `Investigator-1` to `Investigator-6`. Each one runs 5 rounds. In every round it:

1. checks out one evidence item (if the item is taken, it is refused, waits 2 ms and tries again),
2. uses the item for 3 ms,
3. returns it.

Each round, two investigators are assigned to the same item, so every item is contended.

**Shared resources.** Three evidence items: `E-01 Weapon`, `E-02 DNA sample`, `E-03 Fingerprint card`. Each item has:

| Field | Meaning |
|---|---|
| `status` | `AVAILABLE` or `CHECKED_OUT` |
| `holder` | the investigator the record says has the item |
| `custodyLog` | the item's own Chain of Custody: an ordered list of `OUT by X` / `IN by X` entries |

A correct chain for one item always alternates: `OUT by A, IN by A, OUT by B, IN by B, ...`.

---

# Implementation: Version 1 (without synchronization)

File: `scenario-a-evidence-locker/EvidenceLockerV1.java`. Run: `javac EvidenceLockerV1.java && java EvidenceLockerV1`.

## How it works

- `main` creates the 3 `Evidence` objects and 6 investigator threads. All threads first wait on a `CountDownLatch` start gate (line 147); `main` opens the gate with `countDown()` (line 200), so all investigators start at the same moment instead of one after another. This makes them compete for the items, as real investigators arriving together would.
- Each investigator calls `item.tryCheckOut(me)` in a loop until it succeeds (line 150), uses the item, then calls `item.returnItem(me)`.
- `main` calls `join()` on every thread (line 201) before it reads any result, so the summary counts the finished work of all threads.

## Where and why the race happens

The check-out method (lines 77–87) is a **check-then-act** sequence with no lock:

```java
if (status == Status.AVAILABLE) {        // CHECK
    Thread.sleep(CHECK_ACT_WINDOW_MS);   // check->act window
    status = Status.CHECKED_OUT;         // ACT
    holder = investigator;
    appendCustody(new CustodyEntry("OUT", investigator));
    ...
```

The check (line 78) and the act (lines 80–82) are separate steps. Between them, another thread can run the same check on the same item, also see `AVAILABLE`, and also take it. Both investigators now hold the item, both write an `OUT` entry, and the second write to `holder` overwrites the first. This is a **race condition**: the result depends on how the threads happen to be scheduled.

**About `Thread.sleep(2)` on line 79.** The sleep does not create the bug. The gap between check and act exists without it; it is just very short (nanoseconds), so the race shows up rarely. The sleep widens that existing window so the race appears reliably and can be studied. Version 2 keeps the same sleep, but inside the lock.

The race causes three kinds of damage, and the program detects each of them itself:

| Code | Anomaly | How it is detected | What it means for the evidence |
|---|---|---|---|
| A1 | Same item held by 2+ investigators at once | `recordRealCheckout` (line 108) counts who physically holds the item; a count above 1 is reported | two people had the weapon at once: custody is broken |
| A2 | Record shows the wrong holder at return | `recordRealReturn` (line 119) compares `holder` with the investigator returning the item | the record names the wrong person or nobody (`holder=null`) |
| A3 | Lost custody entries | expected entries (6 × 5 × 2 = 60) compared with the entries actually stored | an `OUT` or `IN` was lost: the chain has a gap |
| A4 | Chain-of-custody breaks | `countChainBreaks` (line 167) walks each log and checks that every `OUT` is followed by an `IN` from the same person | the log reads `OUT A, OUT B, IN B, IN A`: two people at once |

A3 has a second cause. Each item's `custodyLog` is a plain `ArrayList`, and `ArrayList.add` is not thread-safe: it reads the size, writes the element, then increments the size. When two threads add at the same instant, both can write into the same slot, and one entry disappears.

**Instrumentation is not the fix.** The detection code uses `AtomicInteger` and a concurrent set so that the *counts* are reliable. These counters only observe the problem. They do not protect `status`, `holder` or `custodyLog`, and atomic counters cannot make a check-then-act sequence safe.

## Observed results (5 saved runs)

Real outputs are in `outputs/evidence-v1-run1.txt` … `run5.txt`.

| Run | A1 double checkouts | A2 wrong holder | A3 lost entries (of 60) | A4 chain breaks | Refused checkouts |
|---|---|---|---|---|---|
| 1 | 14 | 20 | 0 | 35 | 7 |
| 2 | 15 | 17 | 0 | 35 | 0 |
| 3 | 15 | 22 | 0 | 37 | 3 |
| 4 | 15 | 23 | 0 | 39 | 2 |
| 5 | 14 | 19 | 0 | 34 | 9 |

The four categories overlap: one double checkout also produces wrong-holder and chain-break entries. They show different symptoms of the same race and should not be added up as independent bugs.

Example from run 1 (`outputs/evidence-v1-run1.txt`): Investigator-6 and Investigator-3 both checked out `E-01 Weapon`. The log reads `OUT by Investigator-6, OUT by Investigator-3, IN by Investigator-3, IN by Investigator-6`, and when Investigator-6 returned the weapon the record said `holder=Investigator-3`.

**A3 did not appear in these 5 runs.** It still exists: in 20 additional runs it appeared in 7 (1, 1, 1, 1, 1, 2 and 3 lost entries; 0 in the other 13). It is rarer than A1 because the sleep widens only the check→act window, not the much shorter window inside `ArrayList.add`. Two threads must call `add` on the same list at almost the same nanosecond. Scheduling, the number of CPU cores and the slow, synchronized `System.out.println` calls (which spread the threads out in time) all make that less likely, but nothing in V1 prevents it.
