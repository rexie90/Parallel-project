# Figure captions: Retaj Alsakhri (Student 1)

Both screenshots come from the same single run of `java EvidenceLockerV1` (default settings: 6 investigators, 5 rounds, 2 ms window), saved unchanged in `outputs/A-V1-retaj-run.txt`.

---

**Figure R1: EvidenceLockerV1 without synchronization, start of the run (conflicts detected).**

In round 1, Inv-4 and Inv-1 both checked out the Fingerprint Card, and the program reports "CONFLICT: Fingerprint Card held by Inv-1 and Inv-4 at the same time". Two more conflicts follow right after, where the record says nobody has the Weapon or the DNA Sample while Inv-5 and Inv-6 still hold them. This shows that two investigators passed the availability check before either one marked the item as checked out.

---

**Figure R2: EvidenceLockerV1 without synchronization, summary of the same run.**

The summary shows 18 conflicts and 0 lost custody entries out of 60 expected, so the run ends with "RESULT: PROBLEMS FOUND". The Weapon's chain of custody starts with "OUT Inv-5 | OUT Inv-2 | IN Inv-2 | IN Inv-5": two checkouts in a row with no return in between, which means two people held the weapon at once and the chain of custody is broken. No entry was lost in this run, but the race in `addLog()` can still lose entries in other runs.

---

# Code figures (C1–C3)

Screenshots of `scenario-a-evidence-locker/EvidenceLockerV1.java`, opened read-only in vim with line numbers.

**Figure C1: The shared `Evidence` class (lines 43–95).**

Each evidence item is one object shared by all investigator threads. Its fields `checkedOut`, `currentHolder`, `custodyLog` and `logCount` (lines 50–53) are read and written with no protection. In `tryCheckOut()` (lines 62–74), the check `if (!checkedOut)` (line 65) and the act (lines 68–70: set the holder, mark it checked out, write the OUT entry) are separate steps, with the 2 ms `pause(windowMs)` between them (line 66), so two investigators can both pass the check. `addLog()` (lines 89–94) writes `custodyLog[logCount] = entry; logCount++;` in two steps, so two threads can write into the same slot and one entry is lost.

**Figure C2: The investigator thread and conflict detection (lines 119–156).**

In `run()`, each round the investigator picks an item so that two investigators want the same one (lines 121–123). She retries if it is taken (lines 125–132), then uses it for 5 ms (line 137). Lines 139–150 are the detection: she reads `getHolder()`, and if the record does not show her name she adds 1 to her own `conflicts` counter and prints a `CONFLICT` line. She then returns the item (line 152). Each thread keeps its own counters, so the counting itself has no race.

**Figure C3: Starting the threads and the summary in `main()` (lines 176–215).**

All investigator threads are created (lines 176–178), then all are started in one loop (lines 180–182) and joined in a second loop (lines 183–185), so they really run at the same time and `main` waits for all of them before counting. Lines 188–193 add up each thread's counters. For each item, lines 202–214 compare the expected custody entries (sum of each thread's `logWrites`) with the entries actually found in the log (non-null slots), print the lost entries and the first log entries, and line 215 prints the total lost custody entries.
