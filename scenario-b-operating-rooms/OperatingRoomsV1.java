/*
 * Scenario B: Operating Rooms & Surgeons
 * Version 1: WITHOUT synchronization
 * Author: Remas Alahmadi (Student 3)
 *
 * What this program demonstrates:
 *   Several surgeries (threads) each need ONE specific operating room AND ONE
 *   specific surgeon at the same time. Nothing is synchronized, so two surgeries
 *   can both see "room free, surgeon free" and both book them: a DOUBLE BOOKING.
 *   The program detects double bookings and prints a summary.
 *   This version has no locks at all, so it CANNOT deadlock. Its problem is the
 *   race condition (double booking). Deadlock appears only when locks are added
 *   in the wrong order (see OperatingRoomsV2 deadlock).
 *
 * Threads are created the way we learned in LAB8 / LAB15: a class that
 * extends Thread, given a name, started with start(), and read with getName().
 *
 * How to run:
 *   javac OperatingRoomsV1.java
 *   java OperatingRoomsV1              defaults: 4 surgeries, 2 ms window, 5 rounds
 *   java OperatingRoomsV1 8 20         8 surgeries, 20 ms window
 *   java OperatingRoomsV1 8 20 10      8 surgeries, 20 ms window, 10 rounds
 */
public class OperatingRoomsV1 {

    // ---------------- Settings (can be changed from the command line) ----------------
    static int surgeryCount = 4;      // number of surgery threads                       (argument 1)
    static int windowMs = 2;          // sleep between "are both free?" and "book them" (argument 2)
    static int rounds = 5;            // how many times each surgery tries to operate   (argument 3)
    static final int OPERATE_MS = 5;  // how long one operation takes
    static final int RETRY_MS = 2;    // pause before trying again when the room or surgeon is busy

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
     * Its fields are read and written by many threads with no protection in V1.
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
        }

        // Tries to book the room and the surgeon. Returns true if it got both.
        boolean book() {
            boolean booked = false;
            // RACE: the CHECK (both free?) and the ACT (mark both busy) are separate steps.
            // Two surgeries can both see "free" before either one marks them busy.
            if (!room.busy && !surgeon.busy) {
                pause(windowMs);                     // widens the existing gap between check and act
                room.busy = true;                    // RACE: the second surgery overwrites the first one
                room.currentSurgery = getName();
                surgeon.busy = true;
                surgeon.currentSurgery = getName();
                booked = true;
            }
            return booked;
        }

        // Called at the end of the operation: checks that the room and the surgeon were
        // still ours (detection), then frees both.
        void finish() {
            String inRoom = room.currentSurgery;            // RACE: read without protection
            if (!getName().equals(inRoom)) {
                roomDoubleBookings++;
                reportDoubleBooking(room, inRoom);
            }
            String withSurgeon = surgeon.currentSurgery;
            if (!getName().equals(withSurgeon)) {
                surgeonDoubleBookings++;
                reportDoubleBooking(surgeon, withSurgeon);
            }
            room.busy = false;                // RACE: may free the room while another surgery is still in it
            room.currentSurgery = null;
            surgeon.busy = false;
            surgeon.currentSurgery = null;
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

    public static void main(String[] args) throws InterruptedException {
        if (args.length > 0) surgeryCount = Integer.parseInt(args[0]);
        if (args.length > 1) windowMs = Integer.parseInt(args[1]);
        if (args.length > 2) rounds = Integer.parseInt(args[2]);

        rooms = new Resource[] { new Resource("OR-1"), new Resource("OR-2") };
        surgeons = new Resource[] { new Resource("Dr. Ali"), new Resource("Dr. Sara") };

        System.out.println("=== OperatingRoomsV1 (no synchronization) ===");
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
        for (int i = 0; i < surgeryCount; i++) {
            surgeries[i].join();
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
        System.out.println("===== SUMMARY: OperatingRoomsV1 (no synchronization) =====");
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
