import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Scenario A - Evidence Locker, Version 1: WITHOUT synchronization.
 *
 * Threads: investigators. Each one does several rounds of
 *          check out an evidence item -> use it -> return it.
 * Shared:  each Evidence item (status, current holder) and its own
 *          Chain of Custody log (an ArrayList of OUT/IN entries).
 *
 * Problem shown: tryCheckOut() is check-then-act with no lock, so two
 * investigators can both see AVAILABLE and both take the same item.
 * The custody log then has OUT, OUT, IN, IN entries and the recorded
 * holder is overwritten, so the chain of custody is broken.
 *
 * Everything marked "instrumentation" only DETECTS and COUNTS problems.
 * It uses thread-safe counters so the counts are reliable; it is not
 * the fix and it does not protect the evidence state.
 */
public class EvidenceLockerV1 {

    static final String VERSION = "EvidenceLockerV1 (NO synchronization)";

    // ---- Parameters (V2 uses exactly the same values for a fair comparison) ----
    static final int INVESTIGATORS = 6;
    static final int ROUNDS = 5;
    static final int CHECK_ACT_WINDOW_MS = 2; // widens the EXISTING gap between check and act; it does not create the bug
    static final int USE_MS = 3;              // how long an investigator keeps the item (lab analysis)
    static final int RETRY_PAUSE_MS = 2;      // pause before retrying when the item is taken

    enum Status { AVAILABLE, CHECKED_OUT }

    /** One line of an item's Chain of Custody. Immutable. */
    static final class CustodyEntry {
        final String action;       // "OUT" or "IN"
        final String investigator;
        CustodyEntry(String action, String investigator) {
            this.action = action;
            this.investigator = investigator;
        }
        @Override public String toString() { return action + " by " + investigator; }
    }

    // ---- Instrumentation counters (detection only, NOT the fix) ----
    static final AtomicInteger successfulCheckouts = new AtomicInteger();
    static final AtomicInteger refusals = new AtomicInteger();
    static final AtomicInteger doubleCheckouts = new AtomicInteger();      // anomaly A1
    static final AtomicInteger wrongHolderOnReturn = new AtomicInteger();  // anomaly A2
    static final AtomicInteger logWriteFailures = new AtomicInteger();     // ArrayList.add threw under the race

    /** A shared evidence item. Every investigator thread reads and writes these fields. */
    static class Evidence {
        final String id;
        final String name;

        // Shared mutable state: NOT protected in V1.
        Status status = Status.AVAILABLE;
        String holder = null;                                    // who the record says has the item
        final List<CustodyEntry> custodyLog = new ArrayList<>(); // this item's own Chain of Custody (not thread-safe)

        // Instrumentation: who REALLY has the item right now, and how many log writes were attempted.
        final AtomicInteger realHolderCount = new AtomicInteger();
        final Set<String> realHolderNames = ConcurrentHashMap.newKeySet();
        final AtomicInteger attemptedLogWrites = new AtomicInteger();

        Evidence(String id, String name) {
            this.id = id;
            this.name = name;
        }

        /** Returns true if this investigator got the item, false if it was taken. */
        boolean tryCheckOut(String investigator) throws InterruptedException {
            if (status == Status.AVAILABLE) {        // CHECK
                Thread.sleep(CHECK_ACT_WINDOW_MS);   // check->act window: another thread can pass the same check here
                status = Status.CHECKED_OUT;         // ACT (based on a check that may already be stale)
                holder = investigator;               // last writer wins: an earlier holder is overwritten
                appendCustody(new CustodyEntry("OUT", investigator));
                recordRealCheckout(investigator);    // instrumentation
                return true;
            }
            return false;
        }

        void returnItem(String investigator) {
            recordRealReturn(investigator);          // instrumentation (reads the record before we change it)
            status = Status.AVAILABLE;
            holder = null;
            appendCustody(new CustodyEntry("IN", investigator));
        }

        void appendCustody(CustodyEntry entry) {
            attemptedLogWrites.incrementAndGet();    // instrumentation
            try {
                custodyLog.add(entry);               // unsynchronized ArrayList.add: concurrent adds can lose entries
            } catch (RuntimeException ex) {          // instrumentation: ArrayList can throw when corrupted by a race
                logWriteFailures.incrementAndGet();
                System.out.println("!! ANOMALY [log write failed] " + id + " by "
                        + Thread.currentThread().getName() + ": " + ex);
            }
        }

        // ---- Instrumentation: detects the problem, does not prevent it ----
        void recordRealCheckout(String investigator) {
            realHolderNames.add(investigator);
            int holdersNow = realHolderCount.incrementAndGet();
            if (holdersNow > 1) {
                doubleCheckouts.incrementAndGet();
                System.out.println("!! ANOMALY [double checkout] " + id + " (" + name + ") held by "
                        + holdersNow + " investigators at once: " + realHolderNames
                        + "  <- detected by " + investigator);
            }
        }

        void recordRealReturn(String investigator) {
            String recorded = holder;
            if (!investigator.equals(recorded)) {
                wrongHolderOnReturn.incrementAndGet();
                System.out.println("!! ANOMALY [wrong holder] " + id + " record says holder=" + recorded
                        + " but " + investigator + " is returning it");
            }
            realHolderNames.remove(investigator);
            realHolderCount.decrementAndGet();
        }
    }

    static final Evidence[] items = {
        new Evidence("E-01", "Weapon"),
        new Evidence("E-02", "DNA sample"),
        new Evidence("E-03", "Fingerprint card"),
    };

    static final CountDownLatch startGate = new CountDownLatch(1);

    static class Investigator implements Runnable {
        private final int index;
        Investigator(int index) { this.index = index; }

        @Override
        public void run() {
            String me = Thread.currentThread().getName();
            try {
                startGate.await();                                     // all investigators start together
                for (int round = 1; round <= ROUNDS; round++) {
                    Evidence item = items[(index + round) % items.length]; // fixed plan: 2 investigators per item per round
                    while (!item.tryCheckOut(me)) {                    // taken: refuse, pause, retry
                        refusals.incrementAndGet();
                        Thread.sleep(RETRY_PAUSE_MS);
                    }
                    successfulCheckouts.incrementAndGet();
                    System.out.println("[" + me + "] round " + round + ": checked out " + item.id + " (" + item.name + ")");
                    Thread.sleep(USE_MS);                              // using the item
                    item.returnItem(me);
                    System.out.println("[" + me + "] round " + round + ": returned " + item.id);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    /** Walks one custody log: every OUT must be followed by an IN from the same investigator. */
    static int countChainBreaks(Evidence e) {
        int breaks = 0;
        String current = null;
        for (CustodyEntry entry : e.custodyLog) {
            if (entry == null) { breaks++; continue; }                    // slot left empty by a racing add
            if (entry.action.equals("OUT")) {
                if (current != null) breaks++;                            // OUT while someone still holds it
                current = entry.investigator;
            } else {
                if (current == null || !current.equals(entry.investigator)) breaks++; // IN by someone who isn't the holder
                current = null;
            }
        }
        if (current != null) breaks++;                                    // chain ends with the item still out
        return breaks;
    }

    static int countEntries(Evidence e) {
        int n = 0;
        for (CustodyEntry entry : e.custodyLog) if (entry != null) n++;
        return n;
    }

    public static void main(String[] args) throws InterruptedException {
        System.out.println("=== " + VERSION + " ===");
        System.out.println("Investigators=" + INVESTIGATORS + ", rounds each=" + ROUNDS + ", items=" + items.length
                + ", check->act window=" + CHECK_ACT_WINDOW_MS + " ms, use=" + USE_MS + " ms");

        Thread[] threads = new Thread[INVESTIGATORS];
        for (int i = 0; i < INVESTIGATORS; i++) {
            threads[i] = new Thread(new Investigator(i), "Investigator-" + (i + 1));
            threads[i].start();
        }
        startGate.countDown();                       // release everyone at the same moment
        for (Thread t : threads) t.join();           // wait for all before reading results

        int expectedEntries = INVESTIGATORS * ROUNDS * 2;   // one OUT + one IN per round
        int foundEntries = 0, chainBreaks = 0;
        System.out.println();
        System.out.println("===== SUMMARY: " + VERSION + " =====");
        for (Evidence e : items) {
            int found = countEntries(e);
            int breaks = countChainBreaks(e);
            foundEntries += found;
            chainBreaks += breaks;
            CustodyEntry last = e.custodyLog.isEmpty() ? null : e.custodyLog.get(e.custodyLog.size() - 1);
            System.out.println(e.id + " " + e.name + ": custody entries written=" + e.attemptedLogWrites.get()
                    + ", found=" + found + ", chain breaks=" + breaks + ", last entry=" + last
                    + ", final status=" + e.status + ", holder=" + e.holder);
            System.out.println("     first log entries: " + e.custodyLog.subList(0, Math.min(6, e.custodyLog.size())));
        }
        int lostEntries = expectedEntries - foundEntries;

        System.out.println("Successful checkouts: " + successfulCheckouts.get() + " (expected " + (INVESTIGATORS * ROUNDS) + ")");
        System.out.println("Refused checkouts (item taken, retried): " + refusals.get());
        System.out.println("[A1] Same item held by 2+ investigators at once: " + doubleCheckouts.get());
        System.out.println("[A2] Custody record showed the wrong holder at return: " + wrongHolderOnReturn.get());
        System.out.println("[A3] Custody entries: expected " + expectedEntries + ", found " + foundEntries
                + " -> lost " + lostEntries + " (log write exceptions: " + logWriteFailures.get() + ")");
        System.out.println("[A4] Chain-of-custody breaks (OUT/IN out of order): " + chainBreaks);
        int total = doubleCheckouts.get() + wrongHolderOnReturn.get() + lostEntries + chainBreaks;
        System.out.println("TOTAL ANOMALIES: " + total + "  (A1-A4 overlap: one double checkout also causes A2/A4 entries)");
        System.out.println(total > 0
                ? "RESULT: RACE CONDITION DETECTED - chain of custody is not reliable."
                : "RESULT: 0 anomalies in this run.");
    }
}
