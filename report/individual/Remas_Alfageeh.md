# Individual section guide: Remas Alfageeh (Student 4)

You write the final ~150–200 words yourself, in your own words. This file gives you the facts and questions to help, not the text. The instructor grades it and may question you on any line of your code.

**Your task:** Operating Rooms V2 (`synchronized`, fixed lock order), the deadlock demo, the V2 explanation and the deadlock explanation (report 2.4).

## 1. My actual contribution, with evidence

Facts you can use:

- File: `scenario-b-operating-rooms/OperatingRoomsV2.java` (built on Remas Alahmadi's V1)
- `first` / `second` lock fields and the order rule (line 117): fixed = room → surgeon; `deadlock` mode = even surgeries surgeon → room
- `book()` (line 129): `synchronized (first) { … synchronized (second) { check + book } }`
- `finish()` (line 158): check and free under the same locks in the same order
- `allAliveAreBlocked()` (line 222) and the monitor loop in `main` (line 260): LAB10-style check every second, prints `DEADLOCK DETECTED: …`, then `System.exit(1)`
- Evidence of the change: run `diff -w OperatingRoomsV1.java OperatingRoomsV2.java`
- Outputs: `outputs/B-V2-default-run1..5.txt` (0 double bookings), `B-V2-deadlock-run1..5.txt` (deadlock in 5/5), `B-V2-deadlock-8surgeries-run1..3.txt`
- Screenshots: RF1, RF2, RF3 (see `screenshots/README.md`)

## 2. One synchronization concept and how it fixed the problem

For example: **fixed lock order breaks circular wait**, or **nested synchronized blocks make check + booking atomic**.

Guiding questions:

- What are the four Coffman conditions, and which one does the fixed order remove?
- Why does the naive order deadlock every time, and why does the fixed order never deadlock, even with the same sleep between the two locks?

## 3. One technical challenge and how I solved it

Use a real one. Examples:

- Making the deadlock demo reproducible (the sleep between the two locks).
- Making sure the demo never hangs (the monitor loop and `System.exit(1)`).
- How to tell a deadlock from a slow program (all threads `BLOCKED` on two checks one second apart).
- Freeing in the same order as booking.

## Questions the instructor might ask you

1. **How does V2 prevent double booking?**
   A surgery holds both the room's and the surgeon's lock (`synchronized`) while it checks "both free" and marks them busy. Any other surgery that needs that room or surgeon waits at the `synchronized` line, so the check and the booking are one step.
2. **What is a deadlock? Show it in your program.**
   Threads waiting for each other forever. In `deadlock` mode, S1 locks OR-1 and waits for Dr. Ali, while S2 locks Dr. Ali and waits for OR-1. Neither can continue. Our output: `S1 holds OR-1 and waits for Dr. Ali; S2 holds Dr. Ali and waits for OR-1`.
3. **What are the four Coffman conditions?**
   Mutual exclusion (one thread per lock), hold and wait (holding one lock while waiting for another), no preemption (a lock can't be taken away), and circular wait (S1 waits for S2, S2 waits for S1). All four are needed for a deadlock.
4. **Which condition does your fix break, and how?**
   Circular wait. Everyone locks a room before a surgeon, so a surgery waiting for a surgeon already holds its room, and the surgeon's holder never waits for a room. The waiting can't form a loop.
5. **Why not break another condition?**
   Mutual exclusion is what prevents double booking, so we need it. `synchronized` can't be preempted or time out. The alternative is `Semaphore.tryAcquire(timeout)`: give up the first resource if the second doesn't come in time, which breaks hold and wait. It is more complex and can make threads retry over and over (livelock).
6. **Why is there a sleep between the two locks?**
   It makes the deadlock demo reproducible: both surgeries surely take their first lock before asking for the second. We kept it in fixed mode too, and fixed mode still never deadlocks, which proves the order fixes it, not the timing.
7. **How does your program detect the deadlock without hanging?**
   Like LAB10's `main` loop, `main` checks every second. If every unfinished surgery is `BLOCKED` (waiting to enter a `synchronized` block) on two checks in a row, it prints who holds and waits for what and calls `System.exit(1)`.
8. **How do you know it's a deadlock and not just slow?**
   A booking holds a lock for a few milliseconds. A `BLOCKED` thread waits only for a lock another thread holds. If *all* of them are blocked, every lock holder is itself waiting, so nobody can ever release, and a whole second passed with no change.
9. **Why must `finish()` use the same order as `book()`?**
   If freeing took surgeon → room while booking took room → surgeon, a finishing surgery and a booking surgery could form the same circular wait.
10. **Why isn't the operation itself inside the locks?**
    The locks are held only for the short booking and freeing; the `busy` flags mark that the room is occupied. Holding a lock for the whole surgery would block other threads for no reason.
11. **Why `synchronized` and not a Semaphore here?**
    It is the technique of LAB11 (`synchronized (this)` blocks). It releases the lock automatically at the end of the block, even after an exception, so no `finally` is needed. Scenario A already uses a Semaphore.
12. **Why does V1 not deadlock but your naive mode does?**
    V1 has no locks, so no thread ever waits for a lock. The deadlock only appears once locks are added in an inconsistent order.
