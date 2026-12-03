# Individual section guide: Salam Hariri (Student 2)

You write the final ~150–200 words yourself, in your own words. This file gives you the facts and questions to help, not the text. The instructor grades it and may question you on any line of your code.

**Your task:** Evidence Locker V2 with a Semaphore (as in LAB10), V2 explanation, and why we chose a Semaphore (report 2.2).

## 1. My actual contribution, with evidence

Facts you can use:

- File: `scenario-a-evidence-locker/EvidenceLockerV2.java` (built on Retaj's V1; only the synchronization changed)
- `private final Semaphore mutex = new Semaphore(1);` (line 63): one per evidence item
- `grab()` (line 73) and `release()` (line 78): same names as LAB10's chopstick
- `tryCheckOut()` (line 84): `grab(); try { check + act + log } finally { release(); }`
- `returnItem()` (line 107) and `getHolder()` (line 119): protected the same way
- `addLog()` (line 129): only called while the permit is held
- Evidence of the change: run `diff -w EvidenceLockerV1.java EvidenceLockerV2.java`
- Outputs: `outputs/A-V2-default-run1..5.txt` (0 conflicts, 0 lost entries), `A-V2-nosleep`, `A-V2-sleep20`, `A-V2-12threads`
- Screenshots: SA1, SA2, SA3 (see `screenshots/README.md`)

Guiding questions:

- Which lines did you add to V1, and what does each one do?
- What did your V2 summary show compared with Retaj's V1 summary?

## 2. One synchronization concept and how it fixed the problem

For example: **a Semaphore with one permit as a mutex**, or **release in `finally`**.

Guiding questions:

- What does `Semaphore(1)` mean, and what happens to a second thread that calls `grab()`?
- Why must the check, the holder change and the log entry all be between `grab()` and `release()`?
- Why one semaphore per item and not one for the whole locker?

## 3. One technical challenge and how I solved it

Use a real one. Examples:

- Where to put `grab()` (before `try`) and `release()` (in `finally`), and why.
- Why `acquireUninterruptibly()` instead of LAB10's `acquire()` inside a `catch`.
- When the item is taken: why the investigator must not wait inside the lock.
- An earlier version let refused investigators skip their round, and some never got any item (starvation); it was changed to retry after a pause.

## Questions the instructor might ask you

1. **How does your Semaphore fix the race?**
   Each item has a semaphore with one permit. An investigator must `grab()` it before checking. A second investigator waits at `grab()` until the first one calls `release()`, and by then the item is marked checked out, so she is refused. The check and the act can no longer be separated.
2. **Why `new Semaphore(1)` and not `new Semaphore(3)`?**
   One permit means only one thread at a time: a mutex. With 3 permits, three investigators could be inside at once and the race would come back.
3. **Why is the semaphore a `private final` field and not created inside the method?**
   All threads must use the same semaphore object. A new semaphore inside the method would be a different one on every call, so nobody would ever wait. `final` means it can never be replaced.
4. **Why is `release()` in `finally`?**
   So the permit is always returned, also after `return true`, `return false` or an exception. Without it, one error would keep the permit forever and every investigator who needs that item would block.
5. **Why is `grab()` before `try`, not inside it?**
   If `grab()` failed inside `try`, `finally` would still call `release()` and add a permit we never took. That would give the semaphore 2 permits and two threads could enter.
6. **LAB10 uses `acquire()` in a try/catch. Why `acquireUninterruptibly()`?**
   In LAB10, if `acquire()` is interrupted, the `catch` just prints the error and the thread continues *without* the permit. Our `finally` would then release a permit we don't hold. `acquireUninterruptibly()` always really gets the permit.
7. **What does the investigator do if the item is taken? Why not wait for it?**
   She is refused, releases the permit, pauses 2 ms and tries again. If she waited while holding the permit, the holder could not `grab()` the permit to return the item, so nobody could ever continue.
8. **Why is the `Thread.sleep(windowMs)` still in V2?**
   To compare fairly: same window as V1. It is now inside the lock, so while one investigator sleeps there, the others wait at `grab()`. It is not the fix.
9. **Why are there so many "refused attempts" in V2 (61–78 per run)?**
   That is the lock working: the second investigator is correctly told the item is out. In V1 she wrongly got it, so V1 shows few refusals but many conflicts.
10. **Why a Semaphore and not `synchronized`?**
    `synchronized` would also work. We used the Semaphore because it is the mutual-exclusion technique of LAB10 and models "the one key to this item". It also offers `tryAcquire(timeout)` and can count several copies. Scenario B uses `synchronized`, so the project shows both lab techniques.
11. **Is the custody log protected even though it has no lock of its own?**
    Yes. Each item owns its log, and `addLog` is only called inside `tryCheckOut` and `returnItem` while the item's permit is held.
12. **Can V2 deadlock?**
    No. Each method takes only one permit (one item's) and never waits for a second permit while holding it, so there can be no circular wait.
