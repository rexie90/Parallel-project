# Individual section guide: Raghad Alsharif (Student 5)

You write the final ~150–200 words yourself, in your own words. This file gives you the facts and questions to help, not the text. The instructor grades it and may question you on any line of your code.

**Your task:** testing and analysis of both scenarios, Results & Comparison (report 3), Conclusion (report 4), report integration, and the contribution table (report 5). You integrate the other students' individual sections; you do not write them.

**Important:** the outputs now in `outputs/` were produced while the code was built. Run the test script **yourself** (step 1 below), check that your numbers show the same pattern, and update the tables in section 3 with **your** numbers. Every number in the report must come from a file in `outputs/`.

## 1. My actual contribution, with evidence

Facts you can use:

- Test script: `tests/run_all_tests.sh`. It compiles all 4 programs, runs 18 test cases (64 runs) and saves every output with its exit code.
- Run it: `bash tests/run_all_tests.sh`. Then read `outputs/test-summary.txt`.
- Test cases: default, no sleep (0 ms), larger window (20 ms), more threads (12 investigators / 8 surgeries), deadlock mode (4 and 8 surgeries).
- Report: test-case table (3.1), before/after tables (3.2, 3.3), the cases where the problem did not appear (3.4), Conclusion (4), contribution table (5).
- Screenshots: RG1, RG2, RG3 (see `screenshots/README.md`)

Guiding questions:

- Which settings did you vary, and why each one?
- In which cases did V1 not show the problem? What did you write about it?

## 2. One synchronization concept and how it fixed the problem

For example: **how the results prove V2 works**: the same threads and the same sleep window, the only difference is the lock, and the problems go from many to 0.

Guiding questions:

- Why does keeping the same sleep in V2 make the comparison fair?
- Why do V2 runs show *more* refused attempts and waits than V1, and why is that correct?

## 3. One technical challenge and how I solved it

Use a real one. Examples:

- The race did not appear with 0 ms window (A3, B3). How did you report that honestly?
- Making sure a deadlocking test could never block the whole test script (`perl -e 'alarm 60'` timeout plus the program's own monitor).
- Collecting 64 runs into one readable summary.

## Questions the instructor might ask you

1. **How did you test the programs?**
   With `tests/run_all_tests.sh`: each version runs 5 times with default settings and 3 times each with 0 ms window, 20 ms window and more threads; the deadlock mode runs 5 times. Every output is saved in `outputs/`.
2. **Why change the sleep time?**
   The sleep widens the gap between check and act. With 0 ms the race is rare; with 2 ms or 20 ms it appears in every run. This shows the race depends on the window, while V2 is correct with every window.
3. **Why change the number of threads?**
   More threads means more competition for the same items. With 12 investigators, V1 had 46–55 conflicts per run; V2 still had 0.
4. **In some V1 runs no problem appeared. Does that mean V1 is correct?**
   No. The check-then-act gap is in the code. Without the sleep it lasts nanoseconds, so it is rarely hit, depending on scheduling, the number of cores and `println` slowing threads down. One no-sleep run still lost a custody entry.
5. **What does exit code 1 mean in the deadlock outputs?**
   The deadlock monitor detected the deadlock and stopped the program with `System.exit(1)`. Exit code 0 means the program finished normally.
6. **Why does V2 have more refused attempts and waits than V1?**
   In V2 the second thread is correctly refused or waits because the item or room is taken. In V1 it wrongly got it, which produced conflicts and double bookings instead of waits.
7. **How do you know the numbers are real?**
   Each number in the report comes from a saved file in `outputs/`, and `outputs/test-summary.txt` lists every run. Anyone can re-run the script.
8. **What is the main result?**
   - V1 of both scenarios shows the race in every default run.
   - V2 fixes it with 0 problems in every run.
   - The naive lock order deadlocks every time, and the fixed order never does.
