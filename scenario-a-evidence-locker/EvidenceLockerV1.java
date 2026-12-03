/*
 * Scenario A: Evidence Locker
 * Version 1: WITHOUT synchronization
 * Author: Retaj Alsakhri (Student 1)
 *
 * What this program demonstrates:
 *   Several investigators (threads) check evidence items out of a shared locker,
 *   use them, and return them. Nothing is synchronized, so two investigators can
 *   check out the SAME item at the same time, and the item's Chain of Custody log
 *   can lose entries. The program detects both problems and prints a summary.
 *
 * Threads are created the way we learned in LAB8 / LAB15: a class that
 * extends Thread, given a name, started with start(), and read with getName().
 *
 * How to run:
 *   javac EvidenceLockerV1.java
 *   java EvidenceLockerV1              defaults: 6 investigators, 2 ms window, 5 rounds
 *   java EvidenceLockerV1 8 20         8 investigators, 20 ms window
 *   java EvidenceLockerV1 8 20 10      8 investigators, 20 ms window, 10 rounds
 */
public class EvidenceLockerV1 {

    // ---------------- Settings (can be changed from the command line) ----------------
    static int investigatorCount = 6; // number of investigator threads          (argument 1)
    static int windowMs = 2;          // sleep between "is it free?" and "take it" (argument 2)
    static int rounds = 5;            // how many times each investigator works   (argument 3)
    static final int USE_MS = 5;      // how long an investigator keeps an item
    static final int RETRY_MS = 2;    // pause before trying again when the item is taken

    // The shared locker: every investigator thread uses these same objects.
    static Evidence[] items;

    // Sleeps for ms milliseconds (0 = no sleep at all). Same try/catch style as the labs.
    static void pause(int ms) {
        if (ms <= 0) return;
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
    }

    /*
     * One piece of evidence in the locker (Weapon, DNA Sample, Fingerprint Card).
     * ONE object per item, SHARED by all investigator threads.
     * Its fields are read and written by many threads with no protection in V1.
     */
    static class Evidence {
        final String name;            // item name; never changes, so it is safe to read
        boolean checkedOut = false;   // SHARED: true while an investigator has the item
        String currentHolder = null;  // SHARED: who the locker record says has the item
        final String[] custodyLog;    // SHARED: this item's own Chain of Custody ("OUT Inv-2", "IN  Inv-2", ...)
        int logCount = 0;             // SHARED: number of entries written into custodyLog

        Evidence(String name, int maxEntries) {
            this.name = name;
            this.custodyLog = new String[maxEntries];
        }

        // Tries to check the item out for one investigator.
        // Returns true if she got it, false if it was already checked out.
        boolean tryCheckOut(String investigator) {
            // RACE: the CHECK (is it free?) and the ACT (take it) below are separate steps.
            // Two investigators can both read checkedOut == false before either one sets it to true.
            if (!checkedOut) {
                pause(windowMs);              // widens the gap between check and act. The gap exists
                                              // without this sleep; it is just too short to see often.
                currentHolder = investigator; // RACE: a second investigator overwrites the first one's name
                checkedOut = true;
                addLog("OUT " + investigator);
                return true;
            }
            return false;
        }

        // Returns the item to the locker.
        void returnItem(String investigator) {
            checkedOut = false;           // RACE: if two people had the item, this frees it while the other still has it
            currentHolder = null;
            addLog("IN  " + investigator);
        }

        // Who the record says has the item right now.
        String getHolder() {
            return currentHolder;         // RACE: another thread may be changing it at this moment
        }

        // Adds one entry to the Chain of Custody.
        void addLog(String entry) {
            // RACE: "write slot, then count++" is not one step, and count++ itself is read-add-write.
            // Two threads can write into the SAME slot (one entry is overwritten and lost).
            custodyLog[logCount] = entry;
            logCount++;
        }
    }

    /*
     * One investigator = one thread (extends Thread, like LAB8).
     * Each round: check out an item (retry until she gets it) -> use it -> check that she
     * still holds it -> return it.
     */
    static class Investigator extends Thread {
        final int number;

        // Results of THIS thread only. Only this thread writes them, and main reads them
        // after join(). No other thread touches them, so the measurement itself has no race,
        // and we need no shared counter.
        int checkouts = 0;   // items she got
        int refused = 0;     // attempts where her item was already taken (she retried)
        int conflicts = 0;   // times she found that someone else held "her" item
        int[] logWrites;     // log entries she wrote per item (OUT + IN): the expected count

        Investigator(int number) {
            super("Inv-" + number);        // thread name, read later with getName() (LAB15/LAB16)
            this.number = number;
            this.logWrites = new int[items.length];
        }

        public void run() {
            for (int round = 1; round <= rounds; round++) {
                // Fixed plan: every round two investigators want the same item, so they compete.
                int k = (number + round) % items.length;
                Evidence item = items[k];

                while (!item.tryCheckOut(getName())) {
                    // Item taken: she is refused, waits a little OUTSIDE tryCheckOut() (holding nothing)
                    // and tries again. Skipping to the next round instead would let some investigators
                    // use up all their rounds in a few microseconds and never get any item (starvation).
                    refused++;
                    System.out.println(getName() + " refused: " + item.name + " is checked out, will try again");
                    pause(RETRY_MS);
                }
                checkouts++;
                logWrites[k]++;
                System.out.println(getName() + " checked out " + item.name + " (round " + round + ")");

                pause(USE_MS);               // she uses the item (lab analysis)

                // Detection: does the record still say SHE has it?
                String holder = item.getHolder();
                if (!getName().equals(holder)) {
                    conflicts++;
                    if (holder == null) {
                        System.out.println("CONFLICT: " + item.name + " record says nobody has it, but "
                                + getName() + " still has it");
                    } else {
                        System.out.println("CONFLICT: " + item.name + " held by " + getName() + " and "
                                + holder + " at the same time");
                    }
                }

                item.returnItem(getName());
                logWrites[k]++;
                System.out.println(getName() + " returned " + item.name);
            }
        }
    }

    public static void main(String[] args) throws InterruptedException {
        if (args.length > 0) investigatorCount = Integer.parseInt(args[0]);
        if (args.length > 1) windowMs = Integer.parseInt(args[1]);
        if (args.length > 2) rounds = Integer.parseInt(args[2]);

        int maxEntries = investigatorCount * rounds * 2;   // room for the worst case: every round on the same item
        items = new Evidence[] {
            new Evidence("Weapon", maxEntries),
            new Evidence("DNA Sample", maxEntries),
            new Evidence("Fingerprint Card", maxEntries)
        };

        System.out.println("=== EvidenceLockerV1 (no synchronization) ===");
        System.out.println("Settings: investigators=" + investigatorCount + ", rounds=" + rounds
                + ", window sleep=" + windowMs + " ms");

        Investigator[] investigators = new Investigator[investigatorCount];
        for (int i = 0; i < investigatorCount; i++) {
            investigators[i] = new Investigator(i + 1);
        }
        // Start ALL threads first, then join them all, so they really run at the same time.
        for (int i = 0; i < investigatorCount; i++) {
            investigators[i].start();
        }
        for (int i = 0; i < investigatorCount; i++) {
            investigators[i].join();       // wait until every investigator has finished
        }

        // ---------------- Summary: add up each thread's own counters ----------------
        int checkouts = 0, refused = 0, conflicts = 0, lostTotal = 0;
        for (Investigator inv : investigators) {
            checkouts += inv.checkouts;
            refused += inv.refused;
            conflicts += inv.conflicts;
        }

        System.out.println();
        System.out.println("===== SUMMARY: EvidenceLockerV1 (no synchronization) =====");
        System.out.println("Settings: investigators=" + investigatorCount + ", rounds=" + rounds
                + ", window sleep=" + windowMs + " ms");
        System.out.println("Checkouts: " + checkouts + " successful (expected " + (investigatorCount * rounds) + "), "
                + refused + " refused attempts (item was taken, retried)");
        System.out.println("Conflicts (same item held by 2 investigators): " + conflicts);
        for (int k = 0; k < items.length; k++) {
            int expected = 0;
            for (Investigator inv : investigators) expected += inv.logWrites[k];
            int found = 0;
            for (String entry : items[k].custodyLog) if (entry != null) found++;
            int lost = expected - found;
            lostTotal += lost;
            System.out.println(items[k].name + ": expected " + expected + " custody entries, found " + found
                    + ", lost " + lost);
            String firstEntries = "";
            for (int j = 0; j < 6 && j < items[k].custodyLog.length; j++) firstEntries += items[k].custodyLog[j] + " | ";
            System.out.println("   first log entries: " + firstEntries);
        }
        System.out.println("Lost custody entries: " + lostTotal);
        if (conflicts + lostTotal > 0) {
            System.out.println("RESULT: PROBLEMS FOUND - " + conflicts + " conflicts, " + lostTotal + " lost entries");
        } else {
            System.out.println("RESULT: no problem appeared in this run");
        }
    }
}
