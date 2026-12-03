# Individual section guide: Retaj Alsakhri (Student 1)

You write the final ~150–200 words yourself, in your own words. This file gives you the facts and questions to help, not the text. The instructor grades it and may question you on any line of your code.

**Your task:** Evidence Locker V1 (no synchronization), cover page, Scenario A description (report 1.1), V1 explanation (report 2.1).

## 1. My actual contribution, with evidence

Facts you can use:

- File: `scenario-a-evidence-locker/EvidenceLockerV1.java`
- `Evidence` class (line 48): shared fields `checkedOut`, `currentHolder`, `custodyLog[]`, `logCount`
- `tryCheckOut()` (line 62): the check-then-act race
- `returnItem()` (line 77), `getHolder()` (line 84), `addLog()` (line 89): the unprotected log write
- `Investigator.run()` (line 119): rounds, retry, conflict detection
- `main()` (line 159): arguments, start-all / join-all, summary with expected vs found entries
- Outputs: `outputs/A-V1-default-run1..5.txt`, `A-V1-nosleep`, `A-V1-sleep20`, `A-V1-12threads`
- Report sections: cover page, 1.1, 2.1
- Screenshots: R1, R2 (see `screenshots/README.md`)

Guiding questions:

- Which method contains the race, and which two lines are the "check" and the "act"?
- What does your program print when it detects a problem? Quote one line from your own run.
- How does `main` know how many entries were lost?

## 2. One synchronization concept and how it fixed the problem

Pick one, for example **check-then-act must be atomic**, or **why each thread counts its own problems**.

Guiding questions:

- Why is `if (!checkedOut) { … checkedOut = true; }` unsafe when two threads run it?
- How does Salam's Semaphore in V2 make the check and the act one step?
- Why did you count conflicts in each thread's own fields instead of one shared counter?

## 3. One technical challenge and how I solved it

Use a real one you faced. Examples of what could have been hard:

- The race did not show up: with 0 ms window, conflicts were 0 (outputs `A-V1-nosleep`). How does the `Thread.sleep` window help, and why doesn't it *create* the bug?
- Seeing `null` inside a custody log (`A-V1-default-run1`: `OUT Inv-6 | null | IN  Inv-6`). What does it mean?
- Making the program always finish and print a summary (`join()` before counting).

## Questions the instructor might ask you

1. **What is a race condition in your program?**
   Two investigators run `tryCheckOut` on the same item at the same time. Both see `checkedOut == false` before either sets it to `true`, so both get the item. The result depends on thread timing.
2. **Why is there a `Thread.sleep` between the check and the act? Isn't that cheating?**
   No. The gap exists anyway but lasts only nanoseconds, so the race is rare. The sleep widens the existing gap so we can see it. V2 keeps the same sleep and has 0 conflicts, which shows the bug is in the missing lock, not in the sleep.
3. **How can a custody entry get lost?**
   `custodyLog[logCount] = entry; logCount++;` is two steps, and `logCount++` is itself read-add-write. Two threads can read the same `logCount`, write into the same slot (the second overwrites the first), and then both increment. That leaves a `null` slot.
4. **How do you detect a conflict?**
   After using the item, the investigator calls `getHolder()`. If the record shows another name, or nobody, someone else took or freed "her" item: a conflict.
5. **Why don't you use a shared counter for conflicts?**
   A shared `count++` from many threads would itself be a race and give wrong numbers. Each thread counts in its own fields, and `main` adds them after `join()`, when all threads are finished.
6. **Why do you call `start()` on all threads first and `join()` later?**
   If we started and joined one by one, only one thread would run at a time and there would be no race to observe.
7. **What does `join()` do?**
   `main` waits until that thread has finished. We need it before reading the threads' counters and the logs.
8. **Why does the chain of custody matter?**
   A court needs proof that exactly one person held the evidence at any time. A log like `OUT Inv-2, OUT Inv-5` shows two holders, so the evidence can be excluded.
9. **In one of your runs there were 0 conflicts. Does that mean V1 is correct?**
   No. The race is in the code; whether it shows up depends on scheduling, the number of cores and the window size. With no sleep it is rare, but run 2 of `A-V1-nosleep` still lost an entry.
10. **Which lab did you base the threads on?**
    LAB8 (`extends Thread`), LAB15/LAB16 (thread names and `getName()`), LAB11 (`join()`).
