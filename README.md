# Parallel Computing Project — Java Multithreading & Synchronization

Course project for Parallel Computing (instructor: Dr. Ohoud Alzahrani).
Two scenarios, each with a version without synchronization (V1) and a version with synchronization (V2).

| Scenario | V1 (no sync) | V2 (sync) |
|---|---|---|
| A — Evidence Locker | race: same item checked out twice, custody log lost/wrong | one `ReentrantLock` per evidence item |
| B — Operating Rooms & Surgeons | race: double booking of a room/surgeon | `synchronized` with a fixed global lock order (plus a naive-order deadlock demo) |

## Folder structure

```
.
├── CLAUDE.md                       project rules and review checklist
├── README.md
├── scenario-a-evidence-locker/     EvidenceLockerV1.java, EvidenceLockerV2.java
├── scenario-b-operating-rooms/     OperatingRoomsV1.java, OperatingRoomsV2.java
├── outputs/                        real program outputs saved from test runs
├── report/                         report sections (Markdown) and screenshots
├── handoff/                        hand-off packages for teammates (not committed)
└── docs/                           instructor PDF, Arabic guide, approval email
```

## Requirements

- A JDK (17 or newer; the team agrees on one version). No external libraries, default package.

## Run commands

Scenario A — Evidence Locker:

```bash
cd scenario-a-evidence-locker
javac EvidenceLockerV1.java && java EvidenceLockerV1   # no synchronization: shows the race
javac EvidenceLockerV2.java && java EvidenceLockerV2   # ReentrantLock per item: 0 anomalies
```

Scenario B — Operating Rooms & Surgeons:

```bash
cd scenario-b-operating-rooms
javac OperatingRoomsV1.java && java OperatingRoomsV1            # no synchronization: double booking
javac OperatingRoomsV2.java && java OperatingRoomsV2            # synchronized, fixed lock order: correct
java OperatingRoomsV2 deadlock                                   # naive lock order: deadlock demo (detected, then exits)
```

Save a run's output: `java EvidenceLockerV1 | tee ../outputs/evidence-v1-run1.txt`
