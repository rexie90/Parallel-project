# Java Multithreading & Synchronization: Evidence Locker and Operating Rooms

Parallel Computing course project. Instructor: Dr. Ohoud Alzahrani.

Two scenarios, each with a version without synchronization (V1) and a version with synchronization (V2), built with the thread and synchronization techniques from the course labs (`docs/labs/`).

| Scenario | V1: problem | V2: fix (lab) |
|---|---|---|
| A: Evidence Locker | two investigators hold the same item; custody log entries lost | one `Semaphore(1)` per item as a mutex (LAB10) |
| B: Operating Rooms & Surgeons | double booking of rooms and surgeons | `synchronized` blocks (LAB11) with a fixed lock order; `deadlock` mode shows the naive-order deadlock (LAB10's circular wait) |

## Team

| Student | Name | Role | Files |
|---|---|---|---|
| 1 | Retaj Alsakhri | Evidence Locker V1, cover page, Scenario A description, V1 explanation | `scenario-a-evidence-locker/EvidenceLockerV1.java` |
| 2 | Salam Hariri | Evidence Locker V2 (Semaphore, LAB10), V2 explanation, why Semaphore | `scenario-a-evidence-locker/EvidenceLockerV2.java` |
| 3 | Remas Alahmadi | Operating Rooms V1, Scenario B description, V1 explanation | `scenario-b-operating-rooms/OperatingRoomsV1.java` |
| 4 | Remas Alfageeh | Operating Rooms V2 (synchronized, fixed order), deadlock demo, V2 and deadlock explanation | `scenario-b-operating-rooms/OperatingRoomsV2.java` |
| 5 | Raghad Alsharif | Testing of both scenarios, results & comparison, conclusion, report integration, contribution table | `tests/run_all_tests.sh`, `outputs/`, `report/Final_Report.md` |

## Structure

```
.
├── CLAUDE.md                     project rules and review checklist
├── README.md
├── docs/labs/                    the course thread/synchronization labs (LAB8-11, LAB15-16)
├── scenario-a-evidence-locker/   EvidenceLockerV1.java, EvidenceLockerV2.java
├── scenario-b-operating-rooms/   OperatingRoomsV1.java, OperatingRoomsV2.java
├── tests/run_all_tests.sh        runs every test case and saves the outputs
├── outputs/                      real outputs of every run + test-summary.txt
├── report/Final_Report.md        the report (cover → scenarios → implementation → results → conclusion → contributions)
├── report/individual/            one guide per student for her individual section
└── screenshots/README.md         every screenshot needed, by student
```

## Compile and run

Requires a JDK (tested with JDK 23; any JDK 17+). No external libraries.

Scenario A: Evidence Locker

```bash
cd scenario-a-evidence-locker
javac EvidenceLockerV1.java EvidenceLockerV2.java
java EvidenceLockerV1            # no synchronization: conflicts and lost custody entries
java EvidenceLockerV2            # Semaphore per item: 0 conflicts, 0 lost entries
```

Scenario B: Operating Rooms & Surgeons

```bash
cd scenario-b-operating-rooms
javac OperatingRoomsV1.java OperatingRoomsV2.java
java OperatingRoomsV1            # no synchronization: double bookings
java OperatingRoomsV2            # synchronized, fixed lock order: 0 double bookings, no deadlock
java OperatingRoomsV2 deadlock   # naive lock order: deadlock detected, program exits (code 1)
```

### Test arguments

All programs accept optional arguments: `[threads] [window sleep ms] [rounds]`. For `OperatingRoomsV2`, put `deadlock` first.

```bash
java EvidenceLockerV1 12 2       # 12 investigators, 2 ms window
java EvidenceLockerV2 6 0        # 6 investigators, no sleep
java OperatingRoomsV1 8 20       # 8 surgeries, 20 ms window
java OperatingRoomsV2 deadlock 8 2
```

Run every test case and save all outputs (from the repo root):

```bash
bash tests/run_all_tests.sh      # writes outputs/*.txt and outputs/test-summary.txt
```
