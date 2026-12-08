/*
 * Scenario B: Operating Rooms & Surgeons
 * Version 2: WITH synchronization (synchronized blocks + a FIXED global lock order)
 * Author: Remas Alfageeh (Student 4), built on Version 1 by Remas Alahmadi (Student 3)
 *
 * What this program demonstrates:
 *   The same surgeries, rooms, surgeons, settings and detection as Version 1.
 *   Booking and freeing now happen inside synchronized blocks on the shared room
 *   and surgeon objects (the synchronized blocks of LAB11), so a check and its
 *   booking are one step and double booking is impossible.
 *
 *   A surgery needs TWO locks (room and surgeon). Taking two locks can deadlock,
 *   exactly like LAB10's philosophers who each hold one chopstick and wait for
 *   the next. Two modes show this:
 *
 *   java OperatingRoomsV2           FIXED ORDER (the fix): every surgery locks the
 *                                   room first, then the surgeon. No circular wait
 *                                   is possible, so no deadlock: 0 double bookings.
 *   java OperatingRoomsV2 deadlock  NAIVE ORDER (the problem): odd surgeries lock
 *                                   room -> surgeon, even surgeries lock surgeon ->
 *                                   room. S1 holds OR-1 and waits for Dr. Ali while
 *                                   S2 holds Dr. Ali and waits for OR-1: DEADLOCK.
 *                                   Like LAB10's main loop, main checks every second,
 *                                   reports the deadlock and exits. It never hangs.
 *
 *   Deadlock needs all four Coffman conditions: (1) mutual exclusion: one thread per
 *   lock; (2) hold and wait: a surgery holds one lock while waiting for the other;
 *   (3) no preemption: Java cannot take a synchronized lock away; (4) circular wait:
 *   S1 waits for S2 and S2 waits for S1. The fixed order breaks condition (4).
 *
 * How to run:
 *   javac OperatingRoomsV2.java
 *   java OperatingRoomsV2                   fixed order, defaults: 4 surgeries, 2 ms window, 5 rounds
 *   java OperatingRoomsV2 8 20              fixed order, 8 surgeries, 20 ms window
 *   java OperatingRoomsV2 deadlock          naive order: deadlock demo
 *   java OperatingRoomsV2 deadlock 8 20     naive order with 8 surgeries, 20 ms window
 */
public class OperatingRoomsV2 {

    // ---------------- Settings (can be changed from the command line) ----------------
    static int surgeryCount = 4;      // number of surgery threads                       (argument 1)
    static int windowMs = 2;          // sleep between "are both free?" and "book them" (argument 2)
    static int rounds = 5;            // how many times each surgery tries to operate   (argument 3)
    static final int OPERATE_MS = 5;  // how long one operation takes
    static final int RETRY_MS = 2;    // pause before trying again when the room or surgeon is busy
    static final int LOCK_GAP_MS = 5; // sleep between taking the first and the second lock: makes the
                                      // deadlock demo reproducible; kept in both modes to show that
                                      // the fixed order, not timing, is what prevents deadlock
    static final int CHECK_EVERY_MS = 1000; // the deadlock monitor checks once per second (like LAB10)
    static boolean naiveOrder = false;      // true only with the "deadlock" argument

    // The shared hospital resources: every surgery thread uses these same objects.
    static Resource[] rooms;
    static Resource[] surgeons;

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
     * A room (OR-1, OR-2) or a surgeon (Dr. Ali, Dr. Sara).
     * ONE object per room/surgeon, SHARED by all surgery threads.
     * In V2 its fields are only read or written inside synchronized (room) + synchronized (surgeon).
     * The object itself is the lock: it is shared and final, so all surgeries lock the same thing.
     */
    static class Resource {
        final String name;              // never changes, so it is safe to read
        boolean busy = false;           // SHARED: true while a surgery is using it
        String currentSurgery = null;   // SHARED: which surgery the schedule says is using it

        Resource(String name) {
            this.name = name;
        }
    }

    /*
     * One surgery = one thread (extends Thread, like LAB8).
     * Each round: book its room + surgeon (retry until free) -> operate -> check nobody else
     * used them -> free them. Every surgery must really operate in every round, so a busy
     * room/surgeon means "wait and try again", not "skip".
     */
    static class Surgery extends Thread {
        final int number;
        final Resource room;      // the room this surgery needs
        final Resource surgeon;   // the surgeon this surgery needs
        final Resource first;     // lock taken first   (fixed order: always the room)
        final Resource second;    // lock taken second  (fixed order: always the surgeon)

        // Status for the deadlock monitor ONLY: which lock this surgery holds / waits for.
        // volatile so that main's monitor loop sees the latest value. These fields only
        // report what is happening; they do not protect any room or surgeon.
        volatile String holding = "nothing";
        volatile String waitingFor = "nothing";

        // Results of THIS thread only. Only this thread writes them, and main reads them
        // after join(). No other thread touches them, so the measurement itself has no race.
        int bookings = 0;               // operations it managed to book
        int waited = 0;                 // booking attempts that found its room or surgeon busy
        int roomDoubleBookings = 0;     // times another surgery was in "its" room
        int surgeonDoubleBookings = 0;  // times another surgery had "its" surgeon

        Surgery(int number) {
            super("S" + number);                          // thread name, read with getName() (LAB15/LAB16)
            this.number = number;
            // S1,S2 -> OR-1 + Dr. Ali;  S3,S4 -> OR-2 + Dr. Sara;  S5,S6 -> OR-1 + Dr. Ali ...
            // Two surgeries always need the SAME room and the SAME surgeon, so they compete.
            int pair = (number - 1) / 2;
            this.room = rooms[pair % rooms.length];
            this.surgeon = surgeons[pair % surgeons.length];

            if (naiveOrder && number % 2 == 0) {
                // NAIVE ORDER (deadlock demo only): even surgeries lock the surgeon first.
                this.first = surgeon;
                this.second = room;
            } else {
                // FIXED ORDER: one global rule for everyone, rooms before surgeons.
                this.first = room;
                this.second = surgeon;
            }
        }

        // Tries to book the room and the surgeon. Returns true if it got both.
        boolean book() {
            boolean booked = false;
            waitingFor = first.name;
            synchronized (first) {                       // lock 1: in fixed order always the ROOM
                holding = first.name;
                waitingFor = second.name;
                pause(LOCK_GAP_MS);                      // holding lock 1, about to ask for lock 2
                synchronized (second) {                  // lock 2: in fixed order always the SURGEON
                    waitingFor = "nothing";
                    // FIXED: we hold BOTH locks, so the CHECK and the ACT are one step. Any other
                    // surgery that needs this room or surgeon is waiting at a synchronized line.
                    if (!room.busy && !surgeon.busy) {
                        pause(windowMs);                 // same window as V1, now INSIDE the locks
                        room.busy = true;                // only one surgery can reach this line at a time
                        room.currentSurgery = getName();
                        surgeon.busy = true;
                        surgeon.currentSurgery = getName();
                        booked = true;
                    }
                }                                        // lock 2 released here
                holding = "nothing";
            }                                            // lock 1 released here
            return booked;
        }

        // Called at the end of the operation: checks that the room and the surgeon were
        // still ours (detection), then frees both.
        // Freeing uses the SAME locks in the SAME order as booking. (Freeing with the order
        // reversed would bring the circular wait back.)
        void finish() {
            waitingFor = first.name;
            synchronized (first) {
                holding = first.name;
                waitingFor = second.name;
                synchronized (second) {
                    waitingFor = "nothing";
                    String inRoom = room.currentSurgery;        // protected: nobody can change it now
                    if (!getName().equals(inRoom)) {
                        roomDoubleBookings++;
                        reportDoubleBooking(room, inRoom);
                    }
                    String withSurgeon = surgeon.currentSurgery;
                    if (!getName().equals(withSurgeon)) {
                        surgeonDoubleBookings++;
                        reportDoubleBooking(surgeon, withSurgeon);
                    }
                    room.busy = false;                          // protected: both freed in one step
                    room.currentSurgery = null;
                    surgeon.busy = false;
                    surgeon.currentSurgery = null;
                }
                holding = "nothing";
            }
        }

        void reportDoubleBooking(Resource r, String other) {
            if (other == null) {
                System.out.println("DOUBLE BOOKING: " + r.name + " was freed by another surgery while "
                        + getName() + " was still using it");
            } else {
                System.out.println("DOUBLE BOOKING: " + r.name + " used by " + getName() + " and " + other);
            }
        }

        public void run() {
            for (int round = 1; round <= rounds; round++) {
                while (!book()) {
                    // Room or surgeon busy: wait a little and try again. The wait happens OUTSIDE
                    // book(), so this surgery does not keep anything booked or locked while waiting.
                    waited++;
                    System.out.println(getName() + " waits: " + room.name + " or " + surgeon.name + " is busy");
                    pause(RETRY_MS);
                }
                bookings++;
                System.out.println(getName() + " booked " + room.name + " + " + surgeon.name
                        + " (round " + round + ")");
                pause(OPERATE_MS);               // the operation itself, done OUTSIDE any lock
                finish();
                System.out.println(getName() + " finished, freed " + room.name + " + " + surgeon.name);
            }
        }
    }

    // true if at least one surgery thread is still running
    static boolean anyAlive(Surgery[] surgeries) {
        for (Surgery s : surgeries) {
            if (s.isAlive()) return true;
        }
        return false;
    }

    // true if EVERY unfinished surgery is BLOCKED, i.e. waiting to enter a synchronized block.
    // (A surgery that is sleeping or working is not BLOCKED.)
    static boolean allAliveAreBlocked(Surgery[] surgeries) {
        for (Surgery s : surgeries) {
            if (s.isAlive() && s.getState() != Thread.State.BLOCKED) return false;
        }
        return true;
    }

    public static void main(String[] args) throws InterruptedException {
        int a = 0;                                                   // index of the first number argument
        if (args.length > 0 && args[0].equals("deadlock")) { naiveOrder = true; a = 1; }
        if (args.length > a) surgeryCount = Integer.parseInt(args[a]);
        if (args.length > a + 1) windowMs = Integer.parseInt(args[a + 1]);
        if (args.length > a + 2) rounds = Integer.parseInt(args[a + 2]);
        String mode = naiveOrder ? "NAIVE lock order - deadlock demo" : "synchronized, FIXED lock order";

        rooms = new Resource[] { new Resource("OR-1"), new Resource("OR-2") };
        surgeons = new Resource[] { new Resource("Dr. Ali"), new Resource("Dr. Sara") };

        System.out.println("=== OperatingRoomsV2 (" + mode + ") ===");
        System.out.println("Settings: surgeries=" + surgeryCount + ", rounds=" + rounds
                + ", window sleep=" + windowMs + " ms");

        Surgery[] surgeries = new Surgery[surgeryCount];
        for (int i = 0; i < surgeryCount; i++) {
            surgeries[i] = new Surgery(i + 1);
        }
        // Start ALL threads first, then join them all, so they really run at the same time.
        for (int i = 0; i < surgeryCount; i++) {
            surgeries[i].start();
        }

        // Deadlock monitor, like the main loop of LAB10: check once per second.
        // If every unfinished surgery is BLOCKED on two checks in a row, it is a deadlock and not
        // just a slow program: a normal booking holds a lock for only a few ms, and a blocked thread
        // only waits for a lock held by ANOTHER thread. If all of them are blocked, every lock holder
        // is itself waiting, so nobody can ever release anything, and a whole second has passed
        // with no change.
        int stuckChecks = 0;
        while (anyAlive(surgeries)) {
            pause(CHECK_EVERY_MS);
            if (allAliveAreBlocked(surgeries)) {
                stuckChecks++;
            } else {
                stuckChecks = 0;
            }
            if (stuckChecks >= 2) {
                String report = "";
                for (Surgery s : surgeries) {
                    if (s.isAlive()) {
                        if (!report.isEmpty()) report += "; ";
                        report += s.getName() + " holds " + s.holding + " and waits for " + s.waitingFor;
                    }
                }
                System.out.println();
                System.out.println("DEADLOCK DETECTED: " + report);
                System.out.println("Every unfinished surgery was BLOCKED on two checks " + CHECK_EVERY_MS
                        + " ms apart. Each one waits for a lock that another blocked surgery holds (circular wait),"
                        + " so none of them can ever continue.");
                System.out.println("RESULT: DEADLOCK - stopping with System.exit(1) so the program does not hang");
                System.exit(1);
            }
        }
        for (int i = 0; i < surgeryCount; i++) {
            surgeries[i].join();       // all finished already; join() makes their counters safe to read
        }

        // ---------------- Summary: add up each thread's own counters ----------------
        int bookings = 0, waited = 0, roomDouble = 0, surgeonDouble = 0;
        for (Surgery s : surgeries) {
            bookings += s.bookings;
            waited += s.waited;
            roomDouble += s.roomDoubleBookings;
            surgeonDouble += s.surgeonDoubleBookings;
        }
        int totalDouble = roomDouble + surgeonDouble;

        System.out.println();
        System.out.println("===== SUMMARY: OperatingRoomsV2 (" + mode + ") =====");
        System.out.println("Settings: surgeries=" + surgeryCount + ", rounds=" + rounds
                + ", window sleep=" + windowMs + " ms");
        System.out.println("Bookings: " + bookings + " successful (expected " + (surgeryCount * rounds) + "), " + waited
                + " waits (room or surgeon busy)");
        System.out.println("Double bookings: rooms=" + roomDouble + ", surgeons=" + surgeonDouble
                + ", total=" + totalDouble);
        if (totalDouble > 0) {
            System.out.println("RESULT: PROBLEMS FOUND - " + totalDouble + " double bookings");
        } else {
            System.out.println("RESULT: no problem appeared in this run");
        }
        System.out.println("Program finished normally.");
    }
}
