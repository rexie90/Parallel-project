# Figure captions: Retaj Alsakhri (Student 1)

Both screenshots come from the same single run of `java EvidenceLockerV1` (default settings: 6 investigators, 5 rounds, 2 ms window), saved unchanged in `outputs/A-V1-retaj-run.txt`.

---

**Figure R1: EvidenceLockerV1 without synchronization, start of the run (conflicts detected).**

In round 1, Inv-4 and Inv-1 both checked out the Fingerprint Card, and the program reports "CONFLICT: Fingerprint Card held by Inv-1 and Inv-4 at the same time". Two more conflicts follow right after, where the record says nobody has the Weapon or the DNA Sample while Inv-5 and Inv-6 still hold them. This shows that two investigators passed the availability check before either one marked the item as checked out.

---

**Figure R2: EvidenceLockerV1 without synchronization, summary of the same run.**

The summary shows 18 conflicts and 0 lost custody entries out of 60 expected, so the run ends with "RESULT: PROBLEMS FOUND". The Weapon's chain of custody starts with "OUT Inv-5 | OUT Inv-2 | IN Inv-2 | IN Inv-5": two checkouts in a row with no return in between, which means two people held the weapon at once and the chain of custody is broken. No entry was lost in this run, but the race in `addLog()` can still lose entries in other runs.
