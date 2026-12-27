package unsa.st.com.system;

import java.util.*;

/** Deterministic, bounded ST programs. No process, network, host file or arbitrary command access. */
public final class RackVM {
    public static final int SLOTS = 16;
    public static final int MAX_SOURCE = 1024;
    public final Job[] jobs = new Job[SLOTS];
    public int gpu, ram, signal, ssd, modules = 1;
    public static final int MAX_CACHE = 8 + 12 * (1024 * 2 + 4 * 16);
    private int cursor;
    public int lanes() { return Math.min(SLOTS, 1 + 2 * gpu + tier()); }
    private int tier() { return ram < 1 ? 0 : 32 - Integer.numberOfLeadingZeros(ram); }
    public int ops() { return 2 + gpu * 4 + tier(); }
    public int cache() { return 8 + ram * 2 + gpu * 16; }
    int cursor() { return cursor; }
    void restoreCursor(int saved) { cursor = Math.floorMod(saved, SLOTS); }
    public int count() { int n = 0; for (Job j : jobs) if (j != null) n++; return n; }
    public void submit(int slot, String text, long now) {
        if (slot < 0 || slot >= SLOTS || text.length() > MAX_SOURCE) throw new IllegalArgumentException("size");
        Job fresh = new Job(text);
        fresh.next = now;
        jobs[slot] = fresh;
    }
    public void step(long now) {
        // A round-robin slot gets at most one slice even when it is the only job.
        int free = lanes();
        for (int n = 0; n < SLOTS && free > 0; n++) {
            Job j = jobs[cursor];
            cursor = (cursor + 1) % SLOTS;
            if (j == null || j.paused || j.next > now) continue;
            free--;
            j.run(this, now);
        }
    }
    public static final class Job {
        public final String source;
        private final String[][] code;
        public final int period;
        public long next, value, cycles;
        public boolean paused;
        public int pc, errors;
        public String last = "";
        long[] memory = new long[0];
        Job(String text) {
            source = text.strip();
            String[] lines = Arrays.stream(source.split("[;\\r\\n]+")).map(String::strip).filter(s -> !s.isEmpty()).toArray(String[]::new);
            if (lines.length < 2 || lines.length > 65) throw new IllegalArgumentException("lines");
            String[] header = lines[0].strip().split("\\s+");
            if (header.length != 2 || !header[0].equals("every")) throw new IllegalArgumentException("every");
            period = seconds(header[1]);
            code = new String[lines.length - 1][];
            for (int i = 0; i < code.length; i++) {
                var parts = lines[i+1].strip().split("\\s+", 2);
                if (parts.length != 2 || parts[1].length() > 90) throw new IllegalArgumentException("argument");
                switch (parts[0]) {
                    case "wait" -> seconds(parts[1]);
                    case "echo" -> { }
                    case "signal" -> { if (!parts[1].equals("$")) range(parts[1], 0, 15); }
                    case "load", "store" -> range(parts[1], 0, MAX_CACHE - 1);
                    case "set", "add", "sub", "mul", "div", "mod" -> Long.parseLong(parts[1]);
                    default -> throw new IllegalArgumentException("instruction");
                }
                code[i] = parts;
            }
        }
        private static int seconds(String v) { return range(v, 1, 86400); }
        private static int range(String v, int min, int max) {
            int i = Integer.parseInt(v);
            if (i < min || i > max) throw new IllegalArgumentException("range");
            return i;
        }
        /** A corrupt checkpoint must not run or replay previously completed instructions. */
        boolean restoreCheckpoint(int saved) {
            if (saved >= 0 && saved <= code.length) { pc = saved; return true; }
            pc = code.length; paused = true; last = "CHECKPOINT";
            return false;
        }
        public void resume(long now) { next = now; paused = false; errors = 0; }
        public void restart(long now) { pc = 0; value = 0; memory = new long[0]; resume(now); }
        private void run(RackVM vm, long now) {
            int budget = vm.ops();
            try {
                while (pc < code.length && budget-- > 0) {
                    var cmd = code[pc]; String arg = cmd[1];
                    switch (cmd[0]) {
                        case "set" -> value = Long.parseLong(arg);
                        case "add" -> value += Long.parseLong(arg);
                        case "sub" -> value -= Long.parseLong(arg);
                        case "mul" -> value *= Long.parseLong(arg);
                        case "div" -> value /= Long.parseLong(arg);
                        case "mod" -> value %= Long.parseLong(arg);
                        case "store", "load" -> {
                            int address = Integer.parseInt(arg);
                            if (address >= vm.cache()) throw new IllegalStateException("RAM");
                            if (memory.length <= address) memory = Arrays.copyOf(memory, address + 1);
                            if (cmd[0].equals("store")) memory[address] = value; else value = memory[address];
                        }
                        case "signal" -> vm.signal = arg.equals("$") ? Math.floorMod(value, 16) : Integer.parseInt(arg);
                        case "echo" -> last = arg.replace("$", Long.toString(value));
                        case "wait" -> { pc++; errors = 0; next = now + 20L * seconds(arg); return; }
                    }
                    pc++; errors = 0;
                }
                if (pc == code.length) { cycles++; pc = 0; next = now + period * 20L; }
            } catch (ArithmeticException | IllegalStateException fault) {
                // Retry only the failed instruction, never replay prior side effects.
                errors = Math.min(20, errors + 1);
                next = now + 20L * Math.min(300, 1 << Math.min(errors - 1, 9));
                last = "L" + (pc+2) + ": " + (fault instanceof ArithmeticException ? "DIV/0" : "RAM");
            }
        }
    }
}