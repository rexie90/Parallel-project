### Retaj Alsakhri

**My contribution.** I wrote EvidenceLockerV1.java. It has the Evidence class with tryCheckOut() and addLog() left unprotected on purpose, the Investigator thread, and the code in main that adds up conflicts and lost custody entries after join(). I also wrote the cover page, the Scenario A description and the Version 1 explanation. My evidence is Listing 1, my screenshots R1 and R2, and the outputs/A-V1-*.txt files. My own run found 18 conflicts.

**Synchronization concept.** Check-then-act must be atomic. In my code an investigator checks if the item is free and then takes it in a separate step, so two investigators can both see "free" and both take it. In Version 2, Salam's Semaphore makes the check, the change of holder and the custody entry one critical section, and V2 had 0 conflicts.

**Technical challenge.** With no sleep, the race was hard to see. The no-sleep runs showed 0 conflicts, but run 2 still lost one custody entry, so the bug was there. I kept a 2 ms sleep inside the gap between the check and the act. It does not create the race; it only makes the existing gap wider so the race can be measured.

---

اقرئيها، وغيّري أي جملة ما تحسين إنها بأسلوبك أو مو بالطريقة اللي بتقولينها فيها.
