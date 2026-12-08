# Screenshots to take

Claude cannot take screenshots, so each student takes her own. Rules:

- Run the command in a terminal from the folder shown.
- Make the window wide enough that lines don't wrap.
- Save the image in this `screenshots/` folder with the exact file name below.
- Numbers will differ from run to run. In the report, quote the numbers from **your** screenshot, and write 1–2 sentences under each image explaining what it shows. Images alone are not accepted.
- Compile first: `javac *.java` in each scenario folder.

| ID | Owner | Folder | Command | What must be visible | Save as |
|---|---|---|---|---|---|
| R1 | Retaj Alsakhri | `scenario-a-evidence-locker` | `java EvidenceLockerV1` (top part) | the `Settings:` line and at least two `CONFLICT: <item> held by Inv-x and Inv-y at the same time` lines next to the matching `checked out` lines | `R1_A-V1_conflicts.png` |
| R2 | Retaj Alsakhri | `scenario-a-evidence-locker` | `java EvidenceLockerV1` (end of output) | the full `===== SUMMARY: EvidenceLockerV1 =====` block: conflicts > 0, the `first log entries: OUT Inv-a \| OUT Inv-b \| …` lines, `Lost custody entries`, the `RESULT: PROBLEMS FOUND` line | `R2_A-V1_summary.png` |
| SA1 | Salam Hariri | `scenario-a-evidence-locker` | `diff -w EvidenceLockerV1.java EvidenceLockerV2.java` | the added `private final Semaphore mutex = new Semaphore(1);`, `grab()`, `release()`, and `grab(); try { … } finally { release(); }` in `tryCheckOut` | `SA1_A_diff_V1_V2.png` |
| SA2 | Salam Hariri | `scenario-a-evidence-locker` | `java EvidenceLockerV2` (end of output) | the full SUMMARY block: `Conflicts … 0`, every item `lost 0`, logs alternating `OUT Inv-x \| IN Inv-x`, and the `RESULT: no problem appeared in this run` line | `SA2_A-V2_summary.png` |
| SA3 | Salam Hariri | `scenario-a-evidence-locker` | `for i in 1 2 3 4 5; do java EvidenceLockerV2 \| grep -E "^Conflicts\|^Lost"; done` | 5 runs, all showing 0 conflicts and 0 lost entries | `SA3_A-V2_5runs.png` |
| RA1 | Remas Alahmadi | `scenario-b-operating-rooms` | `java OperatingRoomsV1` (top part) | the `Settings:` line and several `DOUBLE BOOKING: OR-x used by Sa and Sb` lines next to the `booked` lines | `RA1_B-V1_double_booking.png` |
| RA2 | Remas Alahmadi | `scenario-b-operating-rooms` | `java OperatingRoomsV1` (end of output) | the SUMMARY: `Double bookings: rooms=…, surgeons=…, total=…` (> 0), `RESULT: PROBLEMS FOUND` and `Program finished normally.` | `RA2_B-V1_summary.png` |
| RF1 | Remas Alfageeh | `scenario-b-operating-rooms` | `diff -w OperatingRoomsV1.java OperatingRoomsV2.java` | the nested `synchronized (first) { … synchronized (second) {` in `book()` and the `naiveOrder && number % 2 == 0` order rule | `RF1_B_diff_V1_V2.png` |
| RF2 | Remas Alfageeh | `scenario-b-operating-rooms` | `java OperatingRoomsV2` (end of output) | the SUMMARY with `(synchronized, FIXED lock order)`, `Double bookings: rooms=0, surgeons=0, total=0` and `Program finished normally.` | `RF2_B-V2_fixed_summary.png` |
| RF3 | Remas Alfageeh | `scenario-b-operating-rooms` | `java OperatingRoomsV2 deadlock; echo "exit code: $?"` | the `DEADLOCK DETECTED: S1 holds OR-1 and waits for Dr. Ali; S2 holds Dr. Ali and waits for OR-1; …` line, the RESULT line and `exit code: 1` | `RF3_B-V2_deadlock.png` |
| RG1 | Raghad Alsharif | repo root | `bash tests/run_all_tests.sh \| tail -5` | the last `saved outputs/…` lines and `wrote outputs/test-summary.txt` | `RG1_tests_run.png` |
| RG2 | Raghad Alsharif | repo root | `grep -E "^A-" outputs/test-summary.txt` | the Scenario A lines: V1 cases with conflicts, V2 cases with 0 (include the no-sleep cases) | `RG2_tests_summary_A.png` |
| RG3 | Raghad Alsharif | repo root | `grep -E "^B-" outputs/test-summary.txt` | the Scenario B lines: V1 double bookings, V2 zero, deadlock runs with `exit=1` | `RG3_tests_summary_B.png` |

## Where each screenshot goes in `report/Final_Report.md`

| Placeholder in the report | Screenshot |
|---|---|
| 3.2, first placeholder (V1 conflicts) | R1 and R2 |
| 3.2, second placeholder (V2 summary) | SA2 (SA3 optional) |
| 3.3, first placeholder (V1 double bookings) | RA1 and RA2 |
| 3.3, second placeholder (V2 fixed order) | RF2 |
| 3.3, third placeholder (deadlock) | RF3 |
| 3.1 test-case table | RG1, RG2, RG3 |
| 2.2 / 2.4 code changes (or each student's evidence) | SA1, RF1 |
