# Java Multithreading & Synchronization: Evidence Locker and Operating Rooms

**Course:** Parallel Computing
**Instructor:** Dr. Ohoud Alzahrani
**Section:** [Section number]

| # | Student name | University ID |
|---|---|---|
| 1 | Retaj Alsakhri | [University ID] |
| 2 | Salam Hariri | [University ID] |
| 3 | Remas Alahmadi | [University ID] |
| 4 | Remas Alfageeh | [University ID] |
| 5 | Raghad Alsharif | [University ID] |

---

## 1. Scenario Descriptions

### 1.1 Scenario A: Evidence Locker

**Idea.** A police evidence locker stores evidence for open cases. Investigators check items out for analysis and return them. Every item has a **Chain of Custody**: an ordered record of everyone who held it. A court accepts evidence only if this chain shows exactly one holder at any time and no missing entries. If two people "held" the weapon at once, or an entry is missing, the defence can argue the evidence was swapped or contaminated, and it may be excluded.

**Threads and their tasks.** Investigator threads `Inv-1`, `Inv-2`, … (6 by default). Each investigator does 5 rounds. In each round she:

1. checks out one evidence item (if it is taken, she is refused, pauses 2 ms and tries again),
2. uses it for 5 ms,
3. checks that the record still says she holds it,
4. returns it.

In every round two investigators want the same item, so the items are contended.

**Shared resources.** Three evidence items, `Weapon`, `DNA Sample` and `Fingerprint Card`, one object each, shared by all threads. Each item has:

- `checkedOut`: available or checked out,
- `currentHolder`: who the record says has it,
- its own Chain of Custody log: an array of entries (`OUT Inv-2`, `IN  Inv-2`) plus a counter `logCount`.

**What goes wrong without synchronization.** Checking out is "if available → take it". Two investigators can both see "available" and both take the item. The second one overwrites the holder's name, so the record no longer matches reality. The log entry is written as `log[count] = entry; count++`, and two threads writing at once can overwrite each other's entry, so the chain loses entries.

### 1.2 Scenario B: Operating Rooms & Surgeons

**Idea.** A hospital schedules surgeries. Each surgery needs one operating room **and** one surgeon at the same time. A room or a surgeon can serve only one surgery at a time.

**Threads and their tasks.** Surgery threads `S1`, `S2`, … (4 by default). Each surgery does 5 rounds. In each round it:

1. books its room and its surgeon (if either is busy, it waits 2 ms and tries again),
2. operates for 5 ms,
3. checks that the room and the surgeon were still its own,
4. frees both.

S1 and S2 both need `OR-1` + `Dr. Ali`; S3 and S4 both need `OR-2` + `Dr. Sara`. With more surgeries, the pattern repeats (S5 and S6 → OR-1 + Dr. Ali …).

**Shared resources.** Rooms `OR-1`, `OR-2` and surgeons `Dr. Ali`, `Dr. Sara`. Each has a `busy` flag and `currentSurgery`.

**The full story: race → naive locking → deadlock → fixed order.**

1. **Race (Version 1).** Without synchronization, booking is "if room free and surgeon free → mark both busy". Two surgeries can both see "free" and both book: a **double booking** (two operations in one room, one surgeon in two operations). V1 has no locks, so it **cannot deadlock**; its problem is the race.
2. **Naive locking.** The obvious fix is to lock the room and the surgeon before checking. But a surgery needs **two** locks. If some surgeries lock room → surgeon and others lock surgeon → room, then S1 can hold `OR-1` and wait for `Dr. Ali` while S2 holds `Dr. Ali` and waits for `OR-1`.
3. **Deadlock.** Neither can continue and neither will let go: a **deadlock**. It is the same situation as LAB10's Dining Philosophers, where every philosopher holds one chopstick and waits for the next one.
4. **Fixed lock order (Version 2).** Every surgery takes the locks in one global order: **room first, then surgeon**. A cycle of waiting becomes impossible, so there is no deadlock, and the locks still prevent double booking.

---

## 2. Implementation

All four programs follow the style of the course labs. Threads are classes that `extend Thread` (LAB8), are given names (`super("Inv-1")`, LAB15/LAB16), are started with `start()` and are waited for with `join()` (LAB11). All threads are started in one loop and joined in a second loop, so they really run at the same time.

Settings are constants at the top and can be changed from the command line (`java EvidenceLockerV1 12 2` = 12 threads, 2 ms window).

**Detection without shared counters.** Each thread counts the problems it sees in its own fields, which no other thread writes. `main` adds them up after `join()`. The measurement itself therefore has no race, and we did not need any shared counter.

**About the `Thread.sleep` "window".** In V1 a short sleep (`windowMs`, 2 ms by default) sits between the check and the act. It does **not** create the bug: the gap between check and act exists anyway, it is just only nanoseconds long. The sleep widens it so the race shows up reliably. V2 keeps exactly the same sleep, but inside the lock, to prove that the lock, not timing, fixes the problem.

### 2.1 Scenario A, Version 1: no synchronization (`EvidenceLockerV1.java`, Retaj Alsakhri)

`Evidence.tryCheckOut()` is a **check-then-act** sequence with no protection:

```java
boolean tryCheckOut(String investigator) {
    if (!checkedOut) {                 // CHECK
        pause(windowMs);               // widens the existing gap
        currentHolder = investigator;  // ACT: a second investigator overwrites the first
        checkedOut = true;
        addLog("OUT " + investigator);
        return true;
    }
    return false;
}

void addLog(String entry) {
    custodyLog[logCount] = entry;      // two threads can write into the same slot
    logCount++;                        // read-add-write: an increment can be lost
}
```

**Where the race happens.**

- Two investigators can both pass `if (!checkedOut)` before either sets `checkedOut = true`. Both then "have" the item.
- In `addLog`, two threads can read the same `logCount`, write to the same slot (one entry is overwritten and lost), and both increment.
- `returnItem()` also writes without protection, so one investigator can free the item while another one still holds it.

**Detection.**

- After using the item, the investigator reads `getHolder()`. If it is not her name, she prints `CONFLICT: Weapon held by Inv-2 and Inv-5 at the same time` (or "record says nobody has it") and counts a conflict.
- Each investigator also counts the log entries she wrote per item. After `join()`, `main` compares this expected number with the entries actually found in each log and prints the lost entries.

### 2.2 Scenario A, Version 2: Semaphore per item (`EvidenceLockerV2.java`, Salam Hariri)

**Technique.** One `Semaphore` with a single permit per evidence item, used as a mutex, exactly like the `chopstick` class of LAB10:

```java
private final Semaphore mutex = new Semaphore(1);   // one per Evidence object
void grab()    { mutex.acquireUninterruptibly(); }  // LAB10: grab()    = acquire()
void release() { mutex.release(); }                 // LAB10: release() = release()

boolean tryCheckOut(String investigator) {
    grab();
    try {
        if (!checkedOut) {                 // CHECK ...
            pause(windowMs);               // same window as V1, now inside the lock
            currentHolder = investigator;  // ... and ACT in ONE critical section
            checkedOut = true;
            addLog("OUT " + investigator); // log entry written under the same lock
            return true;
        }
        return false;                      // taken: refuse, give the permit back, retry later
    } finally {
        release();                         // permit always returned
    }
}
```

**How it works.**

- **Check and act are one critical section.** While one investigator holds an item's permit, any other investigator who wants that item waits at `grab()`. When she gets in, she sees `checkedOut == true` and is refused. `returnItem()` and `getHolder()` use the same `grab()/try/finally release()` pattern, so every access to an item's shared fields is protected.
- **The status, the holder and the custody entry change together.** `addLog` is only called from inside these locked methods. Each item owns its own log, so the item's mutex also protects its log; there is no global log that per-item locks could not protect.
- **The `grab()` and `release()` placement.** `grab()` sits before `try` and `release()` sits in `finally`. The permit is returned on every path (`return true`, `return false`, an exception) and is never released without being taken. We used `acquireUninterruptibly()` rather than LAB10's `acquire()` inside a `catch`: if `acquire()` were interrupted, the `catch` would swallow the error, the thread would continue without the permit, and `finally` would then add a second permit, breaking mutual exclusion.
- **When the item is taken.** The investigator does **not** wait inside the lock: the holder needs the same permit to return the item, so waiting there would block everyone. She releases the permit, pauses 2 ms outside the lock and tries again. In an earlier version of our code a refused investigator skipped to her next round. We saw that some investigators then used up all their rounds in microseconds and never got any item (starvation), so we changed it to retry.

**Why a Semaphore, and why per item.**

- It is the mutual-exclusion tool of LAB10. A permit models "the key to this item's drawer": whoever holds it may look and change the record.
- One semaphore per item, rather than one for the whole locker, lets investigators work on different items in parallel.
- `Semaphore` also offers `tryAcquire(timeout)` (give up after a while) and can model several identical copies with more permits.
- `synchronized` would also be correct here. We used the Semaphore for Scenario A so the project shows both lab techniques, and `synchronized` for Scenario B.

### 2.3 Scenario B, Version 1: no synchronization (`OperatingRoomsV1.java`, Remas Alahmadi)

```java
boolean book() {
    boolean booked = false;
    if (!room.busy && !surgeon.busy) {       // CHECK both
        pause(windowMs);                     // widens the existing gap
        room.busy = true;    room.currentSurgery = getName();     // ACT
        surgeon.busy = true; surgeon.currentSurgery = getName();
        booked = true;
    }
    return booked;
}
```

- **Booking race.** Two surgeries that need the same room and surgeon can both pass the check and both book; the second overwrites `currentSurgery`.
- **Freeing race.** `finish()` frees both resources without protection, so a surgery can free a room while another surgery is still operating in it.
- **Detection.** At the end of its operation, `finish()` checks whether `room.currentSurgery` and `surgeon.currentSurgery` are still its own name. If not, it prints `DOUBLE BOOKING: OR-1 used by S2 and S1` and counts it.
- **No deadlock in V1.** V1 contains no locks, so it cannot deadlock; its problem is only the race.

### 2.4 Scenario B, Version 2: synchronized + fixed lock order (`OperatingRoomsV2.java`, Remas Alfageeh)

**Technique.** `synchronized` blocks on the shared objects, as in LAB11 (`synchronized (this) { … }`), with a fixed global lock order.

Each surgery has `first` and `second` lock fields. In the default mode they are always `room` then `surgeon`:

```java
synchronized (first) {               // always the ROOM first
    pause(LOCK_GAP_MS);              // holding lock 1, about to ask for lock 2
    synchronized (second) {          // then the SURGEON
        if (!room.busy && !surgeon.busy) {
            pause(windowMs);         // same window as V1, inside both locks
            room.busy = true;    room.currentSurgery = getName();
            surgeon.busy = true; surgeon.currentSurgery = getName();
            booked = true;
        }
    }
}
```

- **Check and booking are one step.** While a surgery holds both locks, no other surgery that needs that room or surgeon can check or book them, so double booking is impossible.
- **Freeing uses the same locks in the same order.** `finish()` checks and frees under both locks, in the same order as booking.
- **The operation runs outside the locks.** The 5 ms operation runs with no lock held. The `busy` flags mark occupancy, so the critical sections stay short.
- **No `finally` needed.** A `synchronized` block releases its lock automatically when the block ends, even after an exception.

**Deadlock demo (`java OperatingRoomsV2 deadlock`).**

- **Naive order.** Odd surgeries lock room → surgeon and even surgeries lock surgeon → room. There is a 5 ms sleep between the first and the second lock.
- **The deadlock.** S1 takes `OR-1`, S2 takes `Dr. Ali`, and each then waits forever for the other's lock: the circular wait of LAB10's philosophers.
- **Detection.** Like LAB10's `main` loop, our `main` checks once per second. If every unfinished surgery is `BLOCKED` (waiting to enter a `synchronized` block) on two checks in a row, it prints who holds what and who waits for what, then calls `System.exit(1)`. The program never hangs.
- **Why this is a deadlock and not a slow program.** A normal booking holds a lock for a few milliseconds, and a `BLOCKED` thread only waits for a lock that *another* thread holds. If all of them are blocked, every lock holder is itself waiting, so nothing can ever be released. A full second with no change confirms it.

The same sleep between the two locks is also present in the fixed-order mode. Fixed mode still never deadlocks, which shows that the **order**, not the timing, prevents the deadlock.

**Deadlock and the four Coffman conditions.** A deadlock needs all four at once:

| Condition | In our program | Present? |
|---|---|---|
| Mutual exclusion | only one thread can hold a room's or surgeon's lock | yes (needed to prevent double booking) |
| Hold and wait | a surgery holds its first lock while waiting for the second | yes |
| No preemption | Java cannot take a `synchronized` lock away from a thread | yes |
| Circular wait | S1 waits for S2's lock and S2 waits for S1's lock | **naive order: yes; fixed order: no** |

The fixed order breaks **circular wait**. Every surgery takes a room before a surgeon, so a surgery waiting for a surgeon already holds a room, and the surgeon's holder never waits for a room. Waiting can only go "forward" in the order and can never loop back, so a cycle is impossible.

**Alternative: `Semaphore.tryAcquire(timeout)`.** With a semaphore per resource, a surgery could try to get the second resource for, say, 50 ms. If it fails, it releases the first one and tries again later. This breaks **hold and wait** instead of circular wait. `synchronized` cannot time out, so with `synchronized` the fix must be ordering.

**Why we chose a fixed order.**

- It is simple: one rule for all threads and no timeouts.
- No work is thrown away, and there is no risk of threads repeatedly giving up together (livelock).
- It provably removes the cycle.
- It fits `synchronized`, the technique of LAB11.

**Why two different techniques.** Scenario A needs one resource per operation, so a per-item Semaphore mutex (LAB10) is enough. Scenario B needs two resources at once, which brings the deadlock risk; nested `synchronized` blocks (LAB11) with a fixed order show both the problem (LAB10's circular wait) and its fix. Using both techniques shows each lab mechanism where it fits.

---

## 3. Results & Comparison

**Testing method.**

- **Machine.** All results come from real runs on one Mac with 8 CPU cores and JDK 23.
- **Automation.** All tests were run with `tests/run_all_tests.sh` (Raghad Alsharif). Every output is saved in `outputs/`, and `outputs/test-summary.txt` lists one line per run.
- **What we varied.** The number of threads and the window sleep (0 ms, 2 ms and 20 ms).

### 3.1 Test cases

| Case | Program | Settings (threads, window) | Runs | Problems found per run | Finished |
|---|---|---|---|---|---|
| A1 | EvidenceLockerV1 | 6, 2 ms (default) | 5 | conflicts 23, 17, 24, 17, 24; lost entries 1, 0, 0, 0, 0 | 5/5 |
| A2 | EvidenceLockerV2 | 6, 2 ms (default) | 5 | conflicts 0; lost 0 (all runs) | 5/5 |
| A3 | EvidenceLockerV1 | 6, 0 ms (no sleep) | 3 | conflicts 0, 0, 0; lost 0, 1, 0 | 3/3 |
| A4 | EvidenceLockerV2 | 6, 0 ms | 3 | conflicts 0; lost 0 | 3/3 |
| A5 | EvidenceLockerV1 | 6, 20 ms | 3 | conflicts 24, 23, 18; lost 0, 1, 1 | 3/3 |
| A6 | EvidenceLockerV2 | 6, 20 ms | 3 | conflicts 0; lost 0 | 3/3 |
| A7 | EvidenceLockerV1 | 12, 2 ms | 3 | conflicts 55, 53, 46; lost 1, 2, 1 | 3/3 |
| A8 | EvidenceLockerV2 | 12, 2 ms | 3 | conflicts 0; lost 0 | 3/3 |
| B1 | OperatingRoomsV1 | 4, 2 ms (default) | 5 | double bookings 22, 36, 24, 20, 20 | 5/5 |
| B2 | OperatingRoomsV2 | 4, 2 ms (default, fixed order) | 5 | 0 double bookings | 5/5 |
| B3 | OperatingRoomsV1 | 4, 0 ms | 3 | double bookings 0, 0, 0 | 3/3 |
| B4 | OperatingRoomsV2 | 4, 0 ms | 3 | 0 | 3/3 |
| B5 | OperatingRoomsV1 | 4, 20 ms | 3 | double bookings 24, 22, 30 | 3/3 |
| B6 | OperatingRoomsV2 | 4, 20 ms | 3 | 0 | 3/3 |
| B7 | OperatingRoomsV1 | 8, 2 ms | 3 | double bookings 76, 72, 62 | 3/3 |
| B8 | OperatingRoomsV2 | 8, 2 ms | 3 | 0 | 3/3 |
| B9 | OperatingRoomsV2 `deadlock` | 4, 2 ms (naive order) | 5 | deadlock detected in 5/5 | stopped by monitor, exit code 1, 5/5 |
| B10 | OperatingRoomsV2 `deadlock` | 8, 2 ms (naive order) | 3 | deadlock detected in 3/3 | stopped by monitor, exit code 1, 3/3 |

In every case all expected work was done: 30 checkouts (60 with 12 investigators), 20 bookings (40 with 8 surgeries).

### 3.2 Scenario A: before vs after (default settings, 5 runs each)

| Measure | V1 (no sync) | V2 (Semaphore) |
|---|---|---|
| Conflicts (same item held by 2 investigators) | 17–24 per run, every run | 0 in every run |
| Lost custody entries (of 60) | 1 in run 1, 0 in runs 2–5 | 0 in every run |
| Chain of custody (first entries of one log) | `OUT Inv-2 \| OUT Inv-5 \| IN Inv-5 \| IN Inv-2` | `OUT Inv-2 \| IN Inv-2 \| OUT Inv-1 \| IN Inv-1` |
| Refused attempts (item taken, retried) | 0–4 | 61–78 |
| Checkouts completed | 30/30 | 30/30 |

[Screenshot: `java EvidenceLockerV1`: several `CONFLICT: … held by Inv-x and Inv-y at the same time` lines and the full SUMMARY block with conflicts > 0]

[Screenshot: `java EvidenceLockerV2`: the full SUMMARY block with `Conflicts … 0`, `Lost custody entries: 0` and logs alternating OUT/IN]

**Interpretation.**

- **V1 fails in every default run.** Every one of the 5 runs had 17–24 conflicts: two investigators held the same item at the same time.
- **The custody log is visibly broken.** It reads `OUT Inv-2, OUT Inv-5, IN Inv-5, IN Inv-2`: the record says two people checked the weapon out with no return in between, which would make it inadmissible.
- **Lost entries.** `outputs/A-V1-default-run1.txt` shows a lost entry in the DNA Sample log: `OUT Inv-6 | null | IN  Inv-6 | IN  Inv-3`. Inv-3's `OUT` entry was overwritten by another thread writing to the same slot.
- **V2 fixes all of it.** With the same threads and the same 2 ms window, V2 had 0 conflicts and 0 lost entries in all runs, and every log strictly alternates `OUT X, IN X`.
- **What it cost.** V2 shows many more refused attempts (61–78). That is the lock working: the second investigator is correctly told "the item is out" and tries again, instead of wrongly taking it as in V1.

### 3.3 Scenario B: before vs after (default settings, 5 runs each)

| Measure | V1 (no sync) | V2 fixed order | V2 `deadlock` (naive order) |
|---|---|---|---|
| Double bookings | 20–36 per run, every run | 0 in every run | — (stopped before finishing) |
| Waits (resource busy, retried) | 0 | 12 per run | — |
| Bookings completed | 20/20 | 20/20 | — |
| Deadlock | impossible (no locks) | none in any run | 5/5 runs |
| Program ends | normally | normally | monitor detects deadlock, `System.exit(1)` |

[Screenshot: `java OperatingRoomsV1`: `DOUBLE BOOKING: OR-1 used by S2 and S1` lines and the SUMMARY with total > 0]

[Screenshot: `java OperatingRoomsV2`: the SUMMARY with `Double bookings: rooms=0, surgeons=0, total=0` and `Program finished normally.`]

[Screenshot: `java OperatingRoomsV2 deadlock`: the `DEADLOCK DETECTED: S1 holds OR-1 and waits for Dr. Ali; S2 holds Dr. Ali and waits for OR-1; …` line and the RESULT line]

**Interpretation.**

- **V1 double-books in every default run.** Each of the 5 runs had 20–36 double bookings and 0 waits. Both surgeries of each pair always "got" the same room and surgeon, which in a real hospital means two operations scheduled in one room with one surgeon.
- **The naive order deadlocks every time.** It deadlocked in 5/5 runs. The monitor's report shows the circular wait exactly: `S1 holds OR-1 and waits for Dr. Ali; S2 holds Dr. Ali and waits for OR-1`, and the same for S3/S4 on OR-2/Dr. Sara.
- **More threads do not unblock it.** With 8 surgeries, S5–S8 hold nothing and wait for locks held by the deadlocked surgeries (`outputs/B-V2-deadlock-8surgeries-run1.txt`), so the whole system stops.
- **The fixed order solves both problems.** It has the same 5 ms sleep between the two locks and still never deadlocked. It had 0 double bookings in every run and finished all 20 bookings. The 12 waits per run are the second surgery of each pair correctly waiting for the first.

### 3.4 When the problem did not appear

- **A3, Scenario A V1 with 0 ms window.** There were **no conflicts** in 3 runs, but run 2 still **lost one custody entry**.
- **B3, Scenario B V1 with 0 ms window.** There were **no double bookings** in 3 runs.

We do not claim the problem appeared in these runs. It still exists, for these reasons:

- **The window is tiny.** Without the sleep, the gap between the check and the act is a few nanoseconds, while each thread spends milliseconds using the item or printing. A second thread must reach the check within those nanoseconds, which is rare.
- **Scheduling and cores.** With 8 cores the threads really run in parallel, but the operating system decides when each one runs. Small timing differences at start-up often keep them apart.
- **Printing hides it.** `System.out.println` is synchronized and slow, so threads that print line up behind each other and are spread out in time.
- **It did happen.** The lost entry in A3 run 2 proves the race is still in the code even without the sleep. The code itself (check and act as separate, unprotected steps) allows it every time; the sleep only makes it happen often enough to measure.
- **More threads make it worse.** With 12 investigators (A7), V1 had 46–55 conflicts and lost entries in all 3 runs.

---

## 4. Conclusion

- **Scenario A.** Without synchronization, the Evidence Locker failed in every default run: 17–24 conflicts per run, two investigators holding the same item, and custody logs with entries out of order or lost. A **Semaphore(1) per item** (LAB10) made the availability check, the holder change and the custody entry one critical section. Result: 0 conflicts and 0 lost entries in every run, with the same threads and the same timing window.
- **Scenario B.** Without synchronization, the hospital double-booked rooms and surgeons in every default run (20–36 per run). Adding locks to protect two resources introduced a new problem: with an inconsistent lock order the program **deadlocked in every run** (5/5), the circular wait of LAB10's Dining Philosophers. Using `synchronized` blocks (LAB11) with **one fixed global order** (room before surgeon) removed circular wait. Result: 0 double bookings and no deadlock in any run.

**Concepts learned.**

- **Race conditions come from check-then-act.** The check and the action must happen in one critical section; protecting only the write is not enough.
- **The lock must be shared.** It must be a field of the shared resource (a `final` semaphore, or the shared object itself for `synchronized`); a lock created per call protects nothing.
- **Always release.** `release()` belongs in `finally`; `synchronized` releases automatically.
- **Two locks bring a deadlock risk.** Deadlock needs four Coffman conditions; breaking one (circular wait, through a fixed order) prevents it.
- **Absence is not proof.** A race that did not show up in one run is still a bug; we widened the window and measured many runs to show it.
- **Correct code waits more.** Synchronized code is correct but waits more: refused attempts and waits went up in V2, and that is the price of correctness.

---

## 5. Individual Contribution & Understanding

| Name | Assigned task | Work completed | Evidence |
|---|---|---|---|
| Retaj Alsakhri | Evidence Locker V1, cover page, Scenario A description, V1 explanation | `EvidenceLockerV1.java` (Evidence, Investigator, detection of conflicts and lost entries); cover page; sections 1.1 and 2.1 | Code excerpts of `tryCheckOut()` and `addLog()`; screenshots of `CONFLICT` lines and the V1 summary; `outputs/A-V1-*.txt` |
| Salam Hariri | Evidence Locker V2 (Semaphore, LAB10), V2 explanation, why Semaphore | `EvidenceLockerV2.java` (`mutex`, `grab()`, `release()`, protected `tryCheckOut()`, `returnItem()`, `getHolder()`); section 2.2 | Before/after code (`diff -w EvidenceLockerV1.java EvidenceLockerV2.java`) with changes explained; screenshot of the V2 summary with 0 conflicts |
| Remas Alahmadi | Operating Rooms V1, Scenario B description, V1 explanation | `OperatingRoomsV1.java` (Resource, Surgery, `book()`, `finish()`, double-booking detection); sections 1.2 and 2.3 | Code excerpt of `book()`; screenshots of `DOUBLE BOOKING` lines and the V1 summary; `outputs/B-V1-*.txt` |
| Remas Alfageeh | Operating Rooms V2 (synchronized, fixed order), deadlock demo, V2 and deadlock explanation | `OperatingRoomsV2.java` (nested `synchronized` in fixed order, naive-order mode, deadlock monitor); section 2.4 with Coffman conditions | Before/after code (`diff -w OperatingRoomsV1.java OperatingRoomsV2.java`); deadlock screenshot and explanation; `outputs/B-V2-deadlock-*.txt` |
| Raghad Alsharif | Testing and analysis of both scenarios, results & comparison, conclusion, report integration, contribution table | `tests/run_all_tests.sh`; 64 saved runs in `outputs/`; sections 3 and 4; integration of the report and this table | Test-case table (3.1); before/after tables (3.2, 3.3); `outputs/test-summary.txt`; screenshots of the test runs |

### 5.1 Retaj Alsakhri

[~150–200 words written by Retaj Alsakhri: (1) my actual contribution with evidence, (2) one synchronization concept and how it fixed the problem, (3) one technical challenge and how I solved it]

### 5.2 Salam Hariri

[~150–200 words written by Salam Hariri: (1) my actual contribution with evidence, (2) one synchronization concept and how it fixed the problem, (3) one technical challenge and how I solved it]

### 5.3 Remas Alahmadi

[~150–200 words written by Remas Alahmadi: (1) my actual contribution with evidence, (2) one synchronization concept and how it fixed the problem, (3) one technical challenge and how I solved it]

### 5.4 Remas Alfageeh

[~150–200 words written by Remas Alfageeh: (1) my actual contribution with evidence, (2) one synchronization concept and how it fixed the problem, (3) one technical challenge and how I solved it]

### 5.5 Raghad Alsharif

[~150–200 words written by Raghad Alsharif: (1) my actual contribution with evidence, (2) one synchronization concept and how it fixed the problem, (3) one technical challenge and how I solved it]
