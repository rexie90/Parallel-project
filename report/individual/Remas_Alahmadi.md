# Individual section guide: Remas Alahmadi (Student 3)

You write the final ~150–200 words yourself, in your own words. This file gives you the facts and questions to help, not the text. The instructor grades it and may question you on any line of your code.

**Your task:** Operating Rooms V1 (no synchronization), Scenario B description (report 1.2), V1 explanation (report 2.3).

## 1. My actual contribution, with evidence

Facts you can use:

- File: `scenario-b-operating-rooms/OperatingRoomsV1.java`
- `Resource` class (line 52): `busy`, `currentSurgery`
- `Surgery` class (line 68): the room/surgeon pairing (S1, S2 → OR-1 + Dr. Ali; S3, S4 → OR-2 + Dr. Sara)
- `book()` (line 91): the check-then-act race on two resources
- `finish()` (line 108): double-booking detection and the unprotected freeing
- `run()` (line 134): retry until booked, operate, finish
- `main()` (line 153): arguments, start-all / join-all, summary
- Outputs: `outputs/B-V1-default-run1..5.txt` (20–36 double bookings per run), `B-V1-nosleep`, `B-V1-sleep20`, `B-V1-8surgeries`
- Screenshots: RA1, RA2 (see `screenshots/README.md`)

Guiding questions:

- Which lines in `book()` are the check and which are the act?
- Quote one `DOUBLE BOOKING` line from your own run and explain it.

## 2. One synchronization concept and how it fixed the problem

For example: **check-then-act on two resources**, or **why V1 cannot deadlock**.

Guiding questions:

- Why do both surgeries of a pair "book" the same room?
- How does Remas Alfageeh's V2 make the check and the booking one step?
- Why is deadlock impossible in your V1?

## 3. One technical challenge and how I solved it

Use a real one. Examples:

- With 0 ms window, no double bookings appeared in 3 runs (`B-V1-nosleep`). Why, and why is the race still there?
- Choosing which room and surgeon each surgery needs so that they really compete.
- Detecting a double booking from inside the thread without a shared counter.

## Questions the instructor might ask you

1. **What is the problem in V1?**
   A race condition. `book()` checks "room free and surgeon free" and then marks them busy as a separate step. Two surgeries can both see "free" and both book: a double booking.
2. **Can V1 deadlock?**
   No. Deadlock needs threads waiting for locks held by each other. V1 has no locks at all, so no thread ever waits for a lock. Its only problem is double booking. Deadlock appears in V2's naive-order mode.
3. **How do you detect a double booking?**
   At the end of the operation, `finish()` checks `room.currentSurgery` and `surgeon.currentSurgery`. If either shows another surgery's name, or nobody, another surgery used or freed "our" room or surgeon.
4. **Why the message "was freed by another surgery while S3 was still using it"?**
   The other surgery of the pair finished first and set `busy = false` and `currentSurgery = null` while this one was still operating: another effect of the double booking.
5. **Why the `Thread.sleep(windowMs)` between check and act?**
   It widens a gap that already exists, so the race happens often enough to measure. Without it (0 ms) we saw 0 double bookings in 3 runs, but the code still allows it.
6. **Why do S1 and S2 need the same room and surgeon?**
   So they really compete for the same resources; otherwise there would be nothing to double-book.
7. **Why does each surgery count its own double bookings?**
   A shared counter updated by many threads would itself be a race. Each thread writes only its own fields, and `main` adds them after `join()`.
8. **Why 0 waits in V1 but 12 in V2?**
   In V1 both surgeries wrongly see "free" and both book, so nobody waits. In V2 the second one correctly sees "busy" and waits.
9. **Which lab did you base the threads on?**
   LAB8 (`extends Thread`), LAB15/LAB16 (names, `getName()`), LAB11 (`join()`).
