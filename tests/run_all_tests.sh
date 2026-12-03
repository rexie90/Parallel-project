#!/bin/bash
# Test script for the Parallel Computing project (Student 5: Raghad Alsharif).
# Compiles all 4 programs, runs every test case, and saves every REAL output to outputs/.
# Usage (from the repo root):   bash tests/run_all_tests.sh
# Each output file ends with one extra line "### exit code: N" added by this script
# (0 = finished normally, 1 = stopped by the deadlock monitor, 142 = killed by the 60 s safety timeout).

cd "$(dirname "$0")/.." || exit 1
mkdir -p outputs

javac scenario-a-evidence-locker/EvidenceLockerV1.java scenario-a-evidence-locker/EvidenceLockerV2.java || exit 1
javac scenario-b-operating-rooms/OperatingRoomsV1.java scenario-b-operating-rooms/OperatingRoomsV2.java || exit 1

# run <folder> <output name> <number of runs> <java class and arguments...>
run() {
    folder=$1; name=$2; runs=$3; shift 3
    for n in $(seq 1 "$runs"); do
        out="outputs/$name-run$n.txt"
        # perl alarm = safety timeout of 60 s, so a hanging program can never block the tests
        perl -e 'alarm 60; exec @ARGV' java -cp "$folder" "$@" > "$out" 2>&1
        echo "### exit code: $? (added by tests/run_all_tests.sh)" >> "$out"
        echo "saved $out"
    done
}

A=scenario-a-evidence-locker
B=scenario-b-operating-rooms

# Scenario A: arguments = investigators, window sleep ms
run $A A-V1-default      5 EvidenceLockerV1
run $A A-V2-default      5 EvidenceLockerV2
run $A A-V1-nosleep      3 EvidenceLockerV1 6 0
run $A A-V2-nosleep      3 EvidenceLockerV2 6 0
run $A A-V1-sleep20      3 EvidenceLockerV1 6 20
run $A A-V2-sleep20      3 EvidenceLockerV2 6 20
run $A A-V1-12threads    3 EvidenceLockerV1 12 2
run $A A-V2-12threads    3 EvidenceLockerV2 12 2

# Scenario B: arguments = surgeries, window sleep ms
run $B B-V1-default      5 OperatingRoomsV1
run $B B-V2-default      5 OperatingRoomsV2
run $B B-V1-nosleep      3 OperatingRoomsV1 4 0
run $B B-V2-nosleep      3 OperatingRoomsV2 4 0
run $B B-V1-sleep20      3 OperatingRoomsV1 4 20
run $B B-V2-sleep20      3 OperatingRoomsV2 4 20
run $B B-V1-8surgeries   3 OperatingRoomsV1 8 2
run $B B-V2-8surgeries   3 OperatingRoomsV2 8 2
run $B B-V2-deadlock     5 OperatingRoomsV2 deadlock
run $B B-V2-deadlock-8surgeries 3 OperatingRoomsV2 deadlock 8 2

# One-line-per-run summary, built only from the saved files
{
    echo "Summary of every saved run (generated from outputs/*.txt by tests/run_all_tests.sh)"
    for f in outputs/A-*.txt outputs/B-*.txt; do
        result=$(grep -E "^RESULT:" "$f" | head -1)
        extra=$(grep -E "^(Conflicts|Lost custody entries|Double bookings|Checkouts|Bookings)" "$f" | tr '\n' ' ')
        code=$(grep "### exit code" "$f" | sed 's/### exit code: \([0-9]*\).*/\1/')
        echo "$(basename "$f" .txt) | exit=$code | $extra| $result"
    done
} > outputs/test-summary.txt
echo "wrote outputs/test-summary.txt"
